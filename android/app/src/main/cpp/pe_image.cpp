#include "pes/pe_image.hpp"

#include <algorithm>
#include <limits>
#include <utility>

namespace pes::pe {
namespace {

bool range_fits(std::size_t offset, std::size_t length, std::size_t total) {
    return offset <= total && length <= total - offset;
}

std::uint16_t read_u16(std::span<const std::uint8_t> bytes, std::size_t offset) {
    return static_cast<std::uint16_t>(bytes[offset]) |
           static_cast<std::uint16_t>(static_cast<std::uint16_t>(bytes[offset + 1U]) << 8U);
}

std::uint32_t read_u32(std::span<const std::uint8_t> bytes, std::size_t offset) {
    return static_cast<std::uint32_t>(bytes[offset]) |
           (static_cast<std::uint32_t>(bytes[offset + 1U]) << 8U) |
           (static_cast<std::uint32_t>(bytes[offset + 2U]) << 16U) |
           (static_cast<std::uint32_t>(bytes[offset + 3U]) << 24U);
}

std::uint64_t read_u64(std::span<const std::uint8_t> bytes, std::size_t offset) {
    return static_cast<std::uint64_t>(read_u32(bytes, offset)) |
           (static_cast<std::uint64_t>(read_u32(bytes, offset + 4U)) << 32U);
}

ParseResult failure(Error error, std::string detail) {
    ParseResult result;
    result.error = error;
    result.detail = std::move(detail);
    return result;
}

std::optional<std::size_t> rva_to_offset(
    std::span<const std::uint8_t> file,
    const ImageInfo& image,
    std::uint32_t size_of_headers,
    std::uint32_t rva,
    std::size_t required_size) {
    if (rva < size_of_headers && range_fits(rva, required_size, file.size())) {
        return static_cast<std::size_t>(rva);
    }
    for (const Section& section : image.sections) {
        if (rva < section.virtual_address) {
            continue;
        }
        const std::uint64_t delta =
            static_cast<std::uint64_t>(rva) - section.virtual_address;
        if (delta <= section.raw_size &&
            required_size <= static_cast<std::size_t>(section.raw_size - delta)) {
            const std::size_t offset =
                static_cast<std::size_t>(section.raw_offset) + static_cast<std::size_t>(delta);
            if (range_fits(offset, required_size, file.size())) {
                return offset;
            }
        }
    }
    return std::nullopt;
}

bool read_rva_string(
    std::span<const std::uint8_t> file,
    const ImageInfo& image,
    std::uint32_t size_of_headers,
    std::uint32_t rva,
    std::string& output) {
    constexpr std::size_t kMaximumStringLength = 4096U;
    output.clear();
    for (std::size_t i = 0; i < kMaximumStringLength; ++i) {
        const std::uint64_t current = static_cast<std::uint64_t>(rva) + i;
        if (current > std::numeric_limits<std::uint32_t>::max()) {
            return false;
        }
        const auto offset = rva_to_offset(
            file, image, size_of_headers, static_cast<std::uint32_t>(current), 1U);
        if (!offset.has_value()) {
            return false;
        }
        const std::uint8_t value = file[*offset];
        if (value == 0U) {
            return true;
        }
        output.push_back(static_cast<char>(value));
    }
    return false;
}

bool read_imports(
    std::span<const std::uint8_t> file,
    ImageInfo& image,
    std::uint32_t size_of_headers,
    std::uint32_t import_rva,
    std::uint32_t import_size,
    ParseResult& error_result) {
    constexpr std::size_t kImportDescriptorSize = 20U;
    if (import_rva == 0U && import_size == 0U) {
        return true;
    }
    if (import_rva == 0U || import_size < kImportDescriptorSize) {
        error_result = failure(Error::invalid_import_directory,
                               "Import directory has an invalid RVA or size");
        return false;
    }

    const std::size_t descriptor_count = import_size / kImportDescriptorSize;
    bool found_terminator = false;
    for (std::size_t i = 0; i < descriptor_count; ++i) {
        const std::uint64_t descriptor_rva =
            static_cast<std::uint64_t>(import_rva) + i * kImportDescriptorSize;
        if (descriptor_rva > std::numeric_limits<std::uint32_t>::max()) {
            break;
        }
        const auto descriptor_offset = rva_to_offset(
            file, image, size_of_headers, static_cast<std::uint32_t>(descriptor_rva),
            kImportDescriptorSize);
        if (!descriptor_offset.has_value()) {
            error_result = failure(Error::invalid_import_descriptor,
                                   "Import descriptor is outside mapped file data");
            return false;
        }

        const std::size_t offset = *descriptor_offset;
        const std::uint32_t original_thunk = read_u32(file, offset);
        const std::uint32_t timestamp = read_u32(file, offset + 4U);
        const std::uint32_t forwarder_chain = read_u32(file, offset + 8U);
        const std::uint32_t name_rva = read_u32(file, offset + 12U);
        const std::uint32_t first_thunk = read_u32(file, offset + 16U);
        if (original_thunk == 0U && timestamp == 0U && forwarder_chain == 0U &&
            name_rva == 0U && first_thunk == 0U) {
            found_terminator = true;
            break;
        }
        if (name_rva == 0U || (original_thunk == 0U && first_thunk == 0U)) {
            error_result = failure(Error::invalid_import_descriptor,
                                   "Import descriptor is missing a required RVA");
            return false;
        }

        ImportModule module;
        if (!read_rva_string(file, image, size_of_headers, name_rva, module.name)) {
            error_result = failure(Error::invalid_import_name,
                                   "Import module name is invalid or unterminated");
            return false;
        }

        const std::uint32_t thunk_rva =
            original_thunk != 0U ? original_thunk : first_thunk;
        const std::size_t thunk_width = image.pe32_plus ? 8U : 4U;
        const std::size_t maximum_thunks = file.size() / thunk_width;
        bool thunk_terminator = false;
        for (std::size_t thunk_index = 0; thunk_index < maximum_thunks; ++thunk_index) {
            const std::uint64_t current_rva =
                static_cast<std::uint64_t>(thunk_rva) + thunk_index * thunk_width;
            if (current_rva > std::numeric_limits<std::uint32_t>::max()) {
                break;
            }
            const auto thunk_offset = rva_to_offset(
                file, image, size_of_headers, static_cast<std::uint32_t>(current_rva),
                thunk_width);
            if (!thunk_offset.has_value()) {
                break;
            }

            const std::uint64_t value = image.pe32_plus
                ? read_u64(file, *thunk_offset)
                : read_u32(file, *thunk_offset);
            if (value == 0U) {
                thunk_terminator = true;
                break;
            }

            const std::uint64_t ordinal_flag =
                image.pe32_plus ? (1ULL << 63U) : (1ULL << 31U);
            ImportSymbol symbol;
            if ((value & ordinal_flag) != 0U) {
                symbol.ordinal = static_cast<std::uint16_t>(value & 0xFFFFU);
            } else {
                if (value > std::numeric_limits<std::uint32_t>::max()) {
                    error_result = failure(Error::invalid_import_name,
                                           "Import-by-name RVA exceeds PE address range");
                    return false;
                }
                const std::uint32_t import_name_rva = static_cast<std::uint32_t>(value);
                const auto hint_offset = rva_to_offset(
                    file, image, size_of_headers, import_name_rva, 2U);
                if (!hint_offset.has_value() ||
                    import_name_rva > std::numeric_limits<std::uint32_t>::max() - 2U ||
                    !read_rva_string(file, image, size_of_headers,
                                     import_name_rva + 2U, symbol.name)) {
                    error_result = failure(Error::invalid_import_name,
                                           "Import-by-name record is invalid or unterminated");
                    return false;
                }
            }
            module.symbols.push_back(std::move(symbol));
        }
        if (!thunk_terminator) {
            error_result = failure(Error::invalid_import_thunk_table,
                                   "Import thunk table is invalid or unterminated");
            return false;
        }
        image.imports.push_back(std::move(module));
    }

    if (!found_terminator) {
        error_result = failure(Error::invalid_import_directory,
                               "Import descriptor table has no null terminator");
        return false;
    }
    return true;
}


bool read_relocations(
    std::span<const std::uint8_t> file,
    ImageInfo& image,
    std::uint32_t size_of_headers,
    std::uint32_t relocation_rva,
    std::uint32_t relocation_size,
    ParseResult& error_result) {
    if (relocation_rva == 0U && relocation_size == 0U) {
        return true;
    }
    if (relocation_rva == 0U || relocation_size < 8U) {
        error_result = failure(Error::invalid_relocation_directory,
                               "Relocation directory has an invalid RVA or size");
        return false;
    }

    std::size_t cursor = 0U;
    while (cursor < relocation_size) {
        if (static_cast<std::size_t>(relocation_size) - cursor < 8U) {
            error_result = failure(Error::invalid_relocation_block,
                                   "Relocation directory ends inside a block header");
            return false;
        }
        const std::uint64_t block_rva =
            static_cast<std::uint64_t>(relocation_rva) + cursor;
        if (block_rva > std::numeric_limits<std::uint32_t>::max()) {
            error_result = failure(Error::invalid_relocation_block,
                                   "Relocation block RVA overflows");
            return false;
        }
        const auto block_header_offset = rva_to_offset(
            file, image, size_of_headers, static_cast<std::uint32_t>(block_rva), 8U);
        if (!block_header_offset.has_value()) {
            error_result = failure(Error::invalid_relocation_block,
                                   "Relocation block header is outside file data");
            return false;
        }

        const std::uint32_t page_rva = read_u32(file, *block_header_offset);
        const std::uint32_t block_size = read_u32(file, *block_header_offset + 4U);
        if (block_size < 8U || (block_size % 2U) != 0U ||
            block_size > relocation_size - cursor) {
            error_result = failure(Error::invalid_relocation_block,
                                   "Relocation block size is invalid");
            return false;
        }
        const auto block_offset = rva_to_offset(
            file, image, size_of_headers, static_cast<std::uint32_t>(block_rva),
            block_size);
        if (!block_offset.has_value()) {
            error_result = failure(Error::invalid_relocation_block,
                                   "Relocation block exceeds raw section data");
            return false;
        }

        const std::size_t entry_count = (block_size - 8U) / 2U;
        for (std::size_t i = 0; i < entry_count; ++i) {
            const std::uint16_t encoded = read_u16(file, *block_offset + 8U + i * 2U);
            const std::uint16_t type = static_cast<std::uint16_t>(encoded >> 12U);
            if (type == 0U) {  // IMAGE_REL_BASED_ABSOLUTE is padding.
                continue;
            }
            const std::uint32_t offset = encoded & 0x0FFFU;
            const std::uint64_t target =
                static_cast<std::uint64_t>(page_rva) + offset;
            if (target > std::numeric_limits<std::uint32_t>::max()) {
                error_result = failure(Error::invalid_relocation_block,
                                       "Relocation target RVA overflows");
                return false;
            }
            image.relocations.push_back(
                Relocation{static_cast<std::uint32_t>(target), type});
        }
        cursor += block_size;
    }
    return true;
}

}  // namespace

ParseResult parse(std::span<const std::uint8_t> file) {
    if (file.size() < 0x40U) {
        return failure(Error::file_too_small, "File is too small for a DOS header");
    }
    if (file[0] != static_cast<std::uint8_t>('M') ||
        file[1] != static_cast<std::uint8_t>('Z')) {
        return failure(Error::missing_dos_signature, "Missing MZ signature");
    }

    const std::size_t pe_offset = read_u32(file, 0x3CU);
    if (!range_fits(pe_offset, 4U + 20U, file.size())) {
        return failure(Error::invalid_pe_offset, "PE header offset is outside the file");
    }
    if (file[pe_offset] != static_cast<std::uint8_t>('P') ||
        file[pe_offset + 1U] != static_cast<std::uint8_t>('E') ||
        file[pe_offset + 2U] != 0U || file[pe_offset + 3U] != 0U) {
        return failure(Error::missing_pe_signature, "Missing PE signature");
    }

    const std::size_t coff = pe_offset + 4U;
    const std::uint16_t section_count = read_u16(file, coff + 2U);
    const std::uint16_t optional_size = read_u16(file, coff + 16U);
    const std::size_t optional = coff + 20U;
    if (!range_fits(optional, optional_size, file.size())) {
        return failure(Error::truncated_optional_header, "Optional header exceeds file bounds");
    }
    if (optional_size < 70U) {
        return failure(Error::truncated_optional_header, "Optional header is too short");
    }

    const std::uint16_t magic = read_u16(file, optional);
    const bool pe32_plus = magic == 0x20BU;
    if (!pe32_plus && magic != 0x10BU) {
        return failure(Error::unsupported_optional_header, "Unsupported optional-header magic");
    }
    if (pe32_plus && optional_size < 112U) {
        return failure(Error::truncated_optional_header, "PE32+ optional header is incomplete");
    }
    if (!pe32_plus && optional_size < 96U) {
        return failure(Error::truncated_optional_header, "PE32 optional header is incomplete");
    }

    ImageInfo image;
    image.machine = read_u16(file, coff);
    image.pe32_plus = pe32_plus;
    image.entry_point_rva = read_u32(file, optional + 16U);
    image.image_base = pe32_plus ? read_u64(file, optional + 24U)
                                 : read_u32(file, optional + 28U);
    image.size_of_image = read_u32(file, optional + 56U);
    image.subsystem = read_u16(file, optional + 68U);
    const std::uint32_t size_of_headers = read_u32(file, optional + 60U);

    const std::size_t section_table = optional + optional_size;
    if (section_count > (std::numeric_limits<std::size_t>::max() / 40U) ||
        !range_fits(section_table, static_cast<std::size_t>(section_count) * 40U, file.size())) {
        return failure(Error::truncated_section_table, "Section table exceeds file bounds");
    }

    image.sections.reserve(section_count);
    for (std::size_t index = 0; index < section_count; ++index) {
        const std::size_t offset = section_table + index * 40U;
        Section section;
        for (std::size_t i = 0; i < 8U && file[offset + i] != 0U; ++i) {
            section.name.push_back(static_cast<char>(file[offset + i]));
        }
        section.virtual_size = read_u32(file, offset + 8U);
        section.virtual_address = read_u32(file, offset + 12U);
        section.raw_size = read_u32(file, offset + 16U);
        section.raw_offset = read_u32(file, offset + 20U);
        section.characteristics = read_u32(file, offset + 36U);

        if (section.raw_size != 0U &&
            !range_fits(section.raw_offset, section.raw_size, file.size())) {
            return failure(Error::invalid_raw_section_range,
                           "Section raw data exceeds file bounds: " + section.name);
        }

        const std::uint64_t virtual_end =
            static_cast<std::uint64_t>(section.virtual_address) +
            std::max(section.virtual_size, section.raw_size);
        if (virtual_end > std::numeric_limits<std::uint32_t>::max()) {
            return failure(Error::invalid_virtual_section_range,
                           "Section virtual range overflows RVA space: " + section.name);
        }
        image.sections.push_back(std::move(section));
    }

    const std::size_t directory_count_offset = pe32_plus ? 108U : 92U;
    const std::size_t directories_offset = pe32_plus ? 112U : 96U;
    const std::uint32_t directory_count = read_u32(file, optional + directory_count_offset);
    if (directory_count > 1U) {
        if (optional_size < directories_offset + 16U) {
            return failure(Error::truncated_optional_header,
                           "Import data-directory entry is truncated");
        }
        const std::uint32_t import_rva = read_u32(file, optional + directories_offset + 8U);
        const std::uint32_t import_size = read_u32(file, optional + directories_offset + 12U);
        ParseResult import_error;
        if (!read_imports(file, image, size_of_headers,
                          import_rva, import_size, import_error)) {
            return import_error;
        }
    }
    if (directory_count > 5U) {
        if (optional_size < directories_offset + 6U * 8U) {
            return failure(Error::truncated_optional_header,
                           "Base-relocation data-directory entry is truncated");
        }
        const std::uint32_t relocation_rva =
            read_u32(file, optional + directories_offset + 5U * 8U);
        const std::uint32_t relocation_size =
            read_u32(file, optional + directories_offset + 5U * 8U + 4U);
        ParseResult relocation_error;
        if (!read_relocations(file, image, size_of_headers,
                              relocation_rva, relocation_size, relocation_error)) {
            return relocation_error;
        }
    }

    ParseResult result;
    result.image = std::move(image);
    return result;
}

}  // namespace pes::pe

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
           static_cast<std::uint16_t>(static_cast<std::uint16_t>(bytes[offset + 1]) << 8U);
}

std::uint32_t read_u32(std::span<const std::uint8_t> bytes, std::size_t offset) {
    return static_cast<std::uint32_t>(bytes[offset]) |
           (static_cast<std::uint32_t>(bytes[offset + 1]) << 8U) |
           (static_cast<std::uint32_t>(bytes[offset + 2]) << 16U) |
           (static_cast<std::uint32_t>(bytes[offset + 3]) << 24U);
}

std::uint64_t read_u64(std::span<const std::uint8_t> bytes, std::size_t offset) {
    return static_cast<std::uint64_t>(read_u32(bytes, offset)) |
           (static_cast<std::uint64_t>(read_u32(bytes, offset + 4)) << 32U);
}

ParseResult failure(Error error, std::string detail) {
    ParseResult result;
    result.error = error;
    result.detail = std::move(detail);
    return result;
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

    ParseResult result;
    result.image = std::move(image);
    return result;
}

}  // namespace pes::pe

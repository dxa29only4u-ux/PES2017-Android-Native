#pragma once

#include <cstdint>
#include <optional>
#include <span>
#include <string>
#include <vector>

namespace pes::pe {

enum class Error {
    none,
    file_too_small,
    missing_dos_signature,
    invalid_pe_offset,
    missing_pe_signature,
    truncated_coff_header,
    unsupported_optional_header,
    truncated_optional_header,
    truncated_section_table,
    invalid_raw_section_range,
    invalid_virtual_section_range,
    invalid_import_directory,
    invalid_import_descriptor,
    invalid_import_name,
    invalid_import_thunk_table
};

struct Section {
    std::string name;
    std::uint32_t virtual_address{};
    std::uint32_t virtual_size{};
    std::uint32_t raw_offset{};
    std::uint32_t raw_size{};
    std::uint32_t characteristics{};
};

struct ImportSymbol {
    std::string name;
    std::optional<std::uint16_t> ordinal;
};

struct ImportModule {
    std::string name;
    std::vector<ImportSymbol> symbols;
};

struct ImageInfo {
    std::uint16_t machine{};
    bool pe32_plus{};
    std::uint64_t image_base{};
    std::uint32_t entry_point_rva{};
    std::uint32_t size_of_image{};
    std::uint16_t subsystem{};
    std::vector<Section> sections;
    std::vector<ImportModule> imports;
};

struct ParseResult {
    Error error{Error::none};
    std::string detail;
    ImageInfo image;

    [[nodiscard]] explicit operator bool() const noexcept {
        return error == Error::none;
    }
};

// Inspects PE headers, sections, and ordinary imports. It does not map or execute code.
[[nodiscard]] ParseResult parse(std::span<const std::uint8_t> file);

}  // namespace pes::pe

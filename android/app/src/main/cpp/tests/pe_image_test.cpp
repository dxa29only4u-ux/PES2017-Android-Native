#include "pes/pe_image.hpp"

#include <cassert>
#include <cstdint>
#include <vector>

namespace {

void put16(std::vector<std::uint8_t>& data, std::size_t offset, std::uint16_t value) {
    data[offset] = static_cast<std::uint8_t>(value & 0xFFU);
    data[offset + 1U] = static_cast<std::uint8_t>((value >> 8U) & 0xFFU);
}

void put32(std::vector<std::uint8_t>& data, std::size_t offset, std::uint32_t value) {
    for (unsigned int i = 0; i < 4U; ++i) {
        data[offset + i] = static_cast<std::uint8_t>((value >> (i * 8U)) & 0xFFU);
    }
}

void put64(std::vector<std::uint8_t>& data, std::size_t offset, std::uint64_t value) {
    put32(data, offset, static_cast<std::uint32_t>(value & 0xFFFFFFFFULL));
    put32(data, offset + 4U, static_cast<std::uint32_t>(value >> 32U));
}

std::vector<std::uint8_t> make_pe(bool pe32_plus) {
    const std::size_t optional_size = pe32_plus ? 0xF0U : 0xE0U;
    const std::size_t optional = 0x98U;
    const std::size_t section = optional + optional_size;
    std::vector<std::uint8_t> data(0x400U, 0U);
    data[0] = 'M';
    data[1] = 'Z';
    put32(data, 0x3CU, 0x80U);
    data[0x80] = 'P';
    data[0x81] = 'E';

    put16(data, 0x84U, pe32_plus ? 0x8664U : 0x014CU);
    put16(data, 0x86U, 1U);
    put16(data, 0x94U, static_cast<std::uint16_t>(optional_size));
    put16(data, optional, pe32_plus ? 0x20BU : 0x10BU);
    put32(data, optional + 16U, 0x1000U);
    if (pe32_plus) {
        put64(data, optional + 24U, 0x140000000ULL);
        put32(data, optional + 108U, 16U);
    } else {
        put32(data, optional + 28U, 0x400000U);
        put32(data, optional + 92U, 16U);
    }
    put32(data, optional + 56U, 0x2000U);
    put32(data, optional + 60U, 0x200U);
    put16(data, optional + 68U, 3U);

    const char name[] = ".text";
    for (std::size_t i = 0; i < sizeof(name) - 1U; ++i) {
        data[section + i] = static_cast<std::uint8_t>(name[i]);
    }
    put32(data, section + 8U, 0x100U);
    put32(data, section + 12U, 0x1000U);
    put32(data, section + 16U, 0x200U);
    put32(data, section + 20U, 0x200U);
    put32(data, section + 36U, 0x60000020U);
    return data;
}

void test_import_table() {
    auto data = make_pe(true);
    constexpr std::size_t optional = 0x98U;
    constexpr std::size_t section_raw = 0x200U;

    // Import directory: one descriptor followed by its null terminator.
    put32(data, optional + 112U + 8U, 0x1100U);
    put32(data, optional + 112U + 12U, 40U);
    put32(data, section_raw + 0x100U, 0x1140U);  // OriginalFirstThunk
    put32(data, section_raw + 0x10CU, 0x1130U);  // DLL name RVA
    put32(data, section_raw + 0x110U, 0x1160U);  // FirstThunk

    const char dll_name[] = "KERNEL32.dll";
    for (std::size_t i = 0; i < sizeof(dll_name); ++i) {
        data[section_raw + 0x130U + i] = static_cast<std::uint8_t>(dll_name[i]);
    }

    put64(data, section_raw + 0x140U, 0x1180U);
    put64(data, section_raw + 0x148U, (1ULL << 63U) | 17ULL);
    put64(data, section_raw + 0x150U, 0U);

    put16(data, section_raw + 0x180U, 0U);  // Hint
    const char function_name[] = "ExitProcess";
    for (std::size_t i = 0; i < sizeof(function_name); ++i) {
        data[section_raw + 0x182U + i] = static_cast<std::uint8_t>(function_name[i]);
    }

    const auto result = pes::pe::parse(data);
    assert(result);
    assert(result.image.imports.size() == 1U);
    assert(result.image.imports[0].name == "KERNEL32.dll");
    assert(result.image.imports[0].symbols.size() == 2U);
    assert(result.image.imports[0].symbols[0].name == "ExitProcess");
    assert(!result.image.imports[0].symbols[0].ordinal.has_value());
    assert(result.image.imports[0].symbols[1].ordinal == 17U);
}


void test_relocation_directory() {
    auto data = make_pe(true);
    data.resize(0x600U, 0U);
    constexpr std::size_t optional = 0x98U;
    constexpr std::size_t section_header = optional + 0xF0U;
    constexpr std::size_t section_raw = 0x200U;

    put32(data, section_header + 16U, 0x400U);
    put32(data, optional + 112U + 5U * 8U, 0x1200U);
    put32(data, optional + 112U + 5U * 8U + 4U, 12U);

    put32(data, section_raw + 0x200U, 0x1000U);  // Page RVA
    put32(data, section_raw + 0x204U, 12U);      // Block size
    put16(data, section_raw + 0x208U, 0xA010U);  // DIR64 at RVA 0x1010
    put16(data, section_raw + 0x20AU, 0x0000U);  // ABSOLUTE padding

    const auto result = pes::pe::parse(data);
    assert(result);
    assert(result.image.relocations.size() == 1U);
    assert(result.image.relocations[0].target_rva == 0x1010U);
    assert(result.image.relocations[0].type == 10U);
}


}  // namespace

int main() {
    {
        const auto data = make_pe(true);
        const auto result = pes::pe::parse(data);
        assert(result);
        assert(result.image.machine == 0x8664U);
        assert(result.image.pe32_plus);
        assert(result.image.image_base == 0x140000000ULL);
        assert(result.image.entry_point_rva == 0x1000U);
        assert(result.image.subsystem == 3U);
        assert(result.image.sections.size() == 1U);
        assert(result.image.sections[0].name == ".text");
    }

    {
        const auto data = make_pe(false);
        const auto result = pes::pe::parse(data);
        assert(result);
        assert(result.image.machine == 0x014CU);
        assert(!result.image.pe32_plus);
        assert(result.image.image_base == 0x400000U);
    }

    {
        const std::vector<std::uint8_t> invalid{'n', 'o', 't', ' ', 'P', 'E'};
        const auto result = pes::pe::parse(invalid);
        assert(!result);
        assert(result.error == pes::pe::Error::file_too_small);
    }

    {
        auto data = make_pe(true);
        put32(data, 0x98U + 0xF0U + 20U, 0x3F0U);
        put32(data, 0x98U + 0xF0U + 16U, 0x200U);
        const auto result = pes::pe::parse(data);
        assert(!result);
        assert(result.error == pes::pe::Error::invalid_raw_section_range);
    }

    test_import_table();
    test_relocation_directory();
    return 0;
}

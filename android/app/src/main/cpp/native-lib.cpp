#include <jni.h>

#include "pes/pe_image.hpp"

#include <cstdint>
#include <iomanip>
#include <sstream>
#include <string>
#include <vector>

namespace {

const char* machine_name(std::uint16_t machine) {
    switch (machine) {
        case 0x014CU: return "x86";
        case 0x8664U: return "x86-64";
        case 0x01C0U: return "ARM";
        case 0x01C4U: return "ARMv7";
        case 0xAA64U: return "ARM64";
        default: return "unknown";
    }
}

jstring to_java_string(JNIEnv* env, const std::string& value) {
    return env->NewStringUTF(value.c_str());
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_org_dx29_pes2017native_MainActivity_nativeStatus(JNIEnv* env, jclass) {
    return to_java_string(
        env, "PES2017 Android Native — ARM64 shell and PE inspection module ready");
}

extern "C" JNIEXPORT jstring JNICALL
Java_org_dx29_pes2017native_MainActivity_nativeInspectPe(
    JNIEnv* env, jclass, jbyteArray input) {
    if (input == nullptr) {
        return to_java_string(env, "PE inspection error: no file data received");
    }

    const jsize length = env->GetArrayLength(input);
    if (length < 0) {
        return to_java_string(env, "PE inspection error: invalid input length");
    }

    std::vector<std::uint8_t> bytes(static_cast<std::size_t>(length));
    if (length > 0) {
        env->GetByteArrayRegion(
            input, 0, length, reinterpret_cast<jbyte*>(bytes.data()));
        if (env->ExceptionCheck()) {
            return nullptr;
        }
    }

    const pes::pe::ParseResult parsed = pes::pe::parse(bytes);
    if (!parsed) {
        return to_java_string(env, "PE inspection error: " + parsed.detail);
    }

    const auto& image = parsed.image;
    std::ostringstream report;
    report << "Format: " << (image.pe32_plus ? "PE32+" : "PE32") << '\n';
    report << "Machine: 0x" << std::hex << std::uppercase << image.machine
           << " (" << machine_name(image.machine) << ")\n";
    report << "Image base: 0x" << image.image_base << '\n';
    report << "Entry RVA: 0x" << image.entry_point_rva << '\n';
    report << "Image size: 0x" << image.size_of_image << '\n';
    report << std::dec << "Subsystem: " << image.subsystem << '\n';
    report << "Sections: " << image.sections.size() << '\n';
    for (const auto& section : image.sections) {
        report << "  " << section.name << " RVA=0x" << std::hex
               << section.virtual_address << " raw=0x" << section.raw_offset
               << "+0x" << section.raw_size << '\n';
    }

    report << std::dec << "Import modules: " << image.imports.size() << '\n';
    for (const auto& module : image.imports) {
        report << module.name << " (" << module.symbols.size() << ")\n";
        for (const auto& symbol : module.symbols) {
            report << "  ";
            if (symbol.ordinal.has_value()) {
                report << "ordinal #" << *symbol.ordinal;
            } else {
                report << symbol.name;
            }
            report << '\n';
            if (report.tellp() > 18000) {
                report << "... output truncated ...\n";
                break;
            }
        }
        if (report.tellp() > 18000) {
            break;
        }
    }

    report << std::dec << "Base relocations: " << image.relocations.size() << '\n';
    for (const auto& relocation : image.relocations) {
        report << "  type=" << relocation.type << " target RVA=0x"
               << std::hex << relocation.target_rva << '\n';
        if (report.tellp() > 18000) {
            report << "... output truncated ...\n";
            break;
        }
    }

    std::string text = report.str();
    if (text.size() > 20000U) {
        text.resize(20000U);
        text += "\n... output truncated ...";
    }
    return to_java_string(env, text);
}

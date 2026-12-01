#include <jni.h>

#include <cstdint>
#include <fstream>
#include <iomanip>
#include <sstream>
#include <string>
#include <vector>

namespace {

bool read_bytes(std::ifstream& file, std::uint64_t offset, void* out, std::size_t size) {
    file.clear();
    file.seekg(static_cast<std::streamoff>(offset), std::ios::beg);
    if (!file.good()) return false;
    file.read(static_cast<char*>(out), static_cast<std::streamsize>(size));
    return file.good() && static_cast<std::size_t>(file.gcount()) == size;
}

bool read_u16(std::ifstream& file, std::uint64_t offset, std::uint16_t& value) {
    unsigned char b[2]{};
    if (!read_bytes(file, offset, b, sizeof(b))) return false;
    value = static_cast<std::uint16_t>(b[0]) |
            static_cast<std::uint16_t>(static_cast<std::uint16_t>(b[1]) << 8U);
    return true;
}

bool read_u32(std::ifstream& file, std::uint64_t offset, std::uint32_t& value) {
    unsigned char b[4]{};
    if (!read_bytes(file, offset, b, sizeof(b))) return false;
    value = static_cast<std::uint32_t>(b[0]) |
            (static_cast<std::uint32_t>(b[1]) << 8U) |
            (static_cast<std::uint32_t>(b[2]) << 16U) |
            (static_cast<std::uint32_t>(b[3]) << 24U);
    return true;
}

std::string inspect_pe(const std::string& path) {
    std::ifstream file(path, std::ios::binary);
    if (!file) return "ERROR: Cannot open the selected file.";

    file.seekg(0, std::ios::end);
    const auto end = file.tellg();
    if (end < 64) return "ERROR: File is too small to be a valid PE executable.";
    const auto file_size = static_cast<std::uint64_t>(end);

    unsigned char mz[2]{};
    if (!read_bytes(file, 0, mz, sizeof(mz)) || mz[0] != 'M' || mz[1] != 'Z') {
        return "ERROR: Missing DOS MZ signature. This is not a Windows PE file.";
    }

    std::uint32_t pe_offset = 0;
    if (!read_u32(file, 0x3c, pe_offset) ||
        static_cast<std::uint64_t>(pe_offset) + 24U > file_size) {
        return "ERROR: Invalid PE header offset.";
    }

    unsigned char signature[4]{};
    if (!read_bytes(file, pe_offset, signature, sizeof(signature)) ||
        signature[0] != 'P' || signature[1] != 'E' ||
        signature[2] != 0 || signature[3] != 0) {
        return "ERROR: Missing PE signature.";
    }

    std::uint16_t machine = 0;
    std::uint16_t section_count = 0;
    std::uint16_t optional_size = 0;
    if (!read_u16(file, pe_offset + 4U, machine) ||
        !read_u16(file, pe_offset + 6U, section_count) ||
        !read_u16(file, pe_offset + 20U, optional_size)) {
        return "ERROR: Truncated COFF header.";
    }

    if (section_count > 96) return "ERROR: Section count exceeds the safe parser limit.";

    const std::uint64_t optional_offset = static_cast<std::uint64_t>(pe_offset) + 24U;
    if (optional_offset + optional_size > file_size || optional_size < 2) {
        return "ERROR: Optional header is truncated or invalid.";
    }

    std::uint16_t optional_magic = 0;
    if (!read_u16(file, optional_offset, optional_magic)) {
        return "ERROR: Cannot read optional header.";
    }

    std::string architecture;
    if (machine == 0x014c) architecture = "x86 (32-bit)";
    else if (machine == 0x8664) architecture = "x86-64";
    else if (machine == 0xAA64) architecture = "ARM64";
    else architecture = "Unknown machine (0x" + [&]() {
        std::ostringstream value;
        value << std::hex << machine;
        return value.str();
    }() + ")";

    std::string pe_kind;
    if (optional_magic == 0x010b) pe_kind = "PE32";
    else if (optional_magic == 0x020b) pe_kind = "PE32+";
    else return "ERROR: Unsupported PE optional-header format.";

    const std::uint64_t section_table = optional_offset + optional_size;
    const std::uint64_t section_table_end = section_table +
        static_cast<std::uint64_t>(section_count) * 40U;
    if (section_table_end > file_size) return "ERROR: Section table is truncated.";

    std::ostringstream report;
    report << "PE file parsed successfully\n"
           << "Format: " << pe_kind << "\n"
           << "CPU: " << architecture << "\n"
           << "Sections: " << section_count << "\n"
           << "File size: " << file_size << " bytes\n"
           << "Section names:\n";

    for (std::uint16_t i = 0; i < section_count; ++i) {
        unsigned char name[8]{};
        const std::uint64_t entry = section_table + static_cast<std::uint64_t>(i) * 40U;
        if (!read_bytes(file, entry, name, sizeof(name))) {
            return "ERROR: Could not read section table entry.";
        }
        std::string section_name;
        for (unsigned char c : name) {
            if (c == 0) break;
            section_name.push_back(static_cast<char>(c));
        }
        report << "  - " << (section_name.empty() ? "(unnamed)" : section_name) << "\n";
    }

    report << "\nInspection only. MyOS does not execute this Windows program yet.";
    return report.str();
}

jstring to_java(JNIEnv* env, const std::string& value) {
    return env->NewStringUTF(value.c_str());
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_myos_shell_MainActivity_nativeInspectExe(
    JNIEnv* env, jobject /*thiz*/, jstring java_path) {
    if (java_path == nullptr) return to_java(env, "ERROR: No file path supplied.");
    const char* raw_path = env->GetStringUTFChars(java_path, nullptr);
    if (raw_path == nullptr) return to_java(env, "ERROR: Could not read file path.");
    const std::string path(raw_path);
    env->ReleaseStringUTFChars(java_path, raw_path);
    return to_java(env, inspect_pe(path));
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_myos_shell_MainActivity_nativeMessageBoxDemo(
    JNIEnv* env, jobject /*thiz*/, jstring java_title, jstring java_message) {
    const char* title = java_title ? env->GetStringUTFChars(java_title, nullptr) : nullptr;
    const char* message = java_message ? env->GetStringUTFChars(java_message, nullptr) : nullptr;

    std::string response = "[Win32 compatibility demo]\n";
    response += "MessageBoxA title: ";
    response += title ? title : "(empty)";
    response += "\nMessage: ";
    response += message ? message : "(empty)";
    response += "\nThis is a native stub, not the Windows user32.dll implementation.";

    if (title && java_title) env->ReleaseStringUTFChars(java_title, title);
    if (message && java_message) env->ReleaseStringUTFChars(java_message, message);
    return to_java(env, response);
}

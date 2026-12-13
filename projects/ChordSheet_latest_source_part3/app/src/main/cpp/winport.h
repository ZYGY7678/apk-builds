// Portability helpers so the same native code builds for Android (bionic) and Windows (MSVC / MinGW).
// Android behaviour is unchanged: every helper is a pass-through there.
#pragma once
#include <chrono>
#include <cstdint>
#include <cstdio>
#include <string>
#ifdef _WIN32
#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#endif

namespace winport {

/** Monotonic clock in nanoseconds (replaces clock_gettime, which MSVC does not have). */
inline int64_t NowNs() {
    return std::chrono::duration_cast<std::chrono::nanoseconds>(
               std::chrono::steady_clock::now().time_since_epoch()).count();
}

#ifdef _WIN32
inline std::wstring Wide(const std::string& utf8) {
    if (utf8.empty()) return std::wstring();
    int n = MultiByteToWideChar(CP_UTF8, 0, utf8.c_str(), (int)utf8.size(), nullptr, 0);
    std::wstring w(n, L'\0');
    MultiByteToWideChar(CP_UTF8, 0, utf8.c_str(), (int)utf8.size(), &w[0], n);
    return w;
}
/** ONNX Runtime wants wchar_t paths on Windows. Keep the returned object alive during the call. */
inline std::wstring OrtPath(const std::string& utf8) { return Wide(utf8); }
/** fopen that understands UTF-8 paths (Hebrew folder names etc.). */
inline FILE* Fopen(const std::string& utf8, const char* mode) {
    return _wfopen(Wide(utf8).c_str(), Wide(mode).c_str());
}
inline int Remove(const std::string& utf8) { return _wremove(Wide(utf8).c_str()); }
#else
inline std::string OrtPath(const std::string& p) { return p; }
inline FILE* Fopen(const std::string& p, const char* mode) { return std::fopen(p.c_str(), mode); }
inline int Remove(const std::string& p) { return std::remove(p.c_str()); }
#endif

}  // namespace winport

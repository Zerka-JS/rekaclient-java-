#include "Files.hpp"

#include <chrono>
#include <fstream>
#include <iterator>
#include <stdexcept>
#include <system_error>
#include <thread>

#include <windows.h>
#include <shlobj.h>

namespace {
    std::filesystem::path knownFolder(const KNOWNFOLDERID& id) {
        wchar_t* path = nullptr;
        const HRESULT result = SHGetKnownFolderPath(id, KF_FLAG_DEFAULT, nullptr, &path);
        const std::filesystem::path folder = SUCCEEDED(result) ? path : L"";
        CoTaskMemFree(path);
        if (folder.empty()) throw std::system_error(result, std::system_category());
        return folder;
    }

    /// Nobody else lets us delete it, so nobody lets us replace it.
    bool isInUse(const std::filesystem::path& file) {
        const HANDLE handle = CreateFileW(file.c_str(), DELETE, FILE_SHARE_READ | FILE_SHARE_WRITE | FILE_SHARE_DELETE, nullptr, OPEN_EXISTING, 0, nullptr);
        if (handle == INVALID_HANDLE_VALUE) return GetLastError() == ERROR_SHARING_VIOLATION;
        CloseHandle(handle);
        return false;
    }
}

std::filesystem::path Files::localAppData() { return knownFolder(FOLDERID_LocalAppData); }
std::filesystem::path Files::roamingAppData() { return knownFolder(FOLDERID_RoamingAppData); }
std::filesystem::path Files::gameFolder() { return roamingAppData() / L".minecraft"; }
std::filesystem::path Files::dataFolder() { return gameFolder() / L"config" / L"rekaclient"; }

std::string Files::read(const std::filesystem::path& file) {
    std::ifstream input(file, std::ios::binary);
    if (!input) throw std::runtime_error("Cannot open " + file.string());
    return {std::istreambuf_iterator<char>(input), std::istreambuf_iterator<char>()};
}

void Files::write(const std::filesystem::path& file, const std::string_view content) {
    std::filesystem::create_directories(file.parent_path());
    std::filesystem::path temporary = file;
    temporary += L".tmp";
    {
        std::ofstream output(temporary, std::ios::binary | std::ios::trunc);
        output.write(content.data(), static_cast<std::streamsize>(content.size()));
        output.close();
        if (!output) throw std::runtime_error("Cannot write " + temporary.string());
    }
    std::error_code error;
    for (int i = 0; i < 15; i++) { // An antivirus may still be reading what was just written
        std::filesystem::rename(temporary, file, error); // Replaces the previous one in a single step
        if (!error) return;
        std::this_thread::sleep_for(std::chrono::milliseconds(100));
    }
    const std::string reason = "Cannot replace " + file.string() + ": " + error.message();
    const bool isBlocked = isInUse(file);
    std::filesystem::remove(temporary, error);
    if (isBlocked) throw Files::InUse(reason);
    throw std::runtime_error(reason);
}

std::string_view Files::resource(const int id) {
    const HRSRC resource = FindResourceW(nullptr, MAKEINTRESOURCEW(id), RT_RCDATA);
    const HGLOBAL data = resource ? LoadResource(nullptr, resource) : nullptr;
    if (data == nullptr) return {};
    return {static_cast<const char*>(LockResource(data)), SizeofResource(nullptr, resource)};
}

#include "Files.hpp"

#include <fstream>
#include <iterator>
#include <stdexcept>
#include <system_error>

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
    std::filesystem::rename(temporary, file); // Replaces the previous one in a single step
}

std::string_view Files::resource(const int id) {
    const HRSRC resource = FindResourceW(nullptr, MAKEINTRESOURCEW(id), RT_RCDATA);
    const HGLOBAL data = resource ? LoadResource(nullptr, resource) : nullptr;
    if (data == nullptr) return {};
    return {static_cast<const char*>(LockResource(data)), SizeofResource(nullptr, resource)};
}

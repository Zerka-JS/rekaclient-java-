#include "Updater.hpp"

#include <algorithm>
#include <array>
#include <charconv>
#include <format>
#include <string_view>
#include <system_error>

#include <windows.h>

#include <json/json.hpp>

#include "Files.hpp"
#include "Version.hpp"
#include "Web.hpp"

namespace {
    constexpr std::string_view pageAddress = CLIENT_SOURCE_URL; // See Version.hpp.in
    constexpr std::string_view website = "https://github.com/";
    constexpr std::string_view fileName = "RekaclientJava.exe";
    constexpr size_t largestList = 4 * 1024 * 1024;
    constexpr size_t largestProgram = 200 * 1024 * 1024;

    std::system_error lastError(const char* step) { return {static_cast<int>(GetLastError()), std::system_category(), step}; }

    // ---- Versions

    using Version = std::array<int, 3>;

    /// Reads "1.2.0" or "v1.2.0", and nothing else: "v1.2.0-test" is not offered to anybody.
    std::optional<Version> parseVersion(std::string_view text) {
        if (text.starts_with('v')) text.remove_prefix(1);
        Version version{};
        for (size_t i = 0; i < version.size(); i++) {
            const auto [end, error] = std::from_chars(text.data(), text.data() + text.size(), version[i]);
            if (error != std::errc{} || version[i] < 0) return std::nullopt;
            text.remove_prefix(static_cast<size_t>(end - text.data()));
            if (i + 1 == version.size()) break;
            if (!text.starts_with('.')) return std::nullopt;
            text.remove_prefix(1);
        }
        return text.empty() ? std::optional(version) : std::nullopt;
    }

    bool isHexadecimal(const std::string_view text) { return text.size() == 64 && text.find_first_not_of("0123456789abcdef") == std::string_view::npos; }

    // ---- Files

    std::filesystem::path thisProgram() {
        std::wstring path(32'768, L'\0'); // The longest that Windows allows
        path.resize(GetModuleFileNameW(nullptr, path.data(), static_cast<DWORD>(path.size())));
        return path;
    }
    std::filesystem::path besideProgram(const wchar_t* ending) {
        std::filesystem::path path = thisProgram();
        path += ending;
        return path;
    }
    std::filesystem::path previousProgram() { return besideProgram(L".old"); }
    std::filesystem::path nextProgram() { return besideProgram(L".new"); }

    bool move(const std::filesystem::path& from, const std::filesystem::path& to) {
        return MoveFileExW(from.c_str(), to.c_str(), MOVEFILE_REPLACE_EXISTING | MOVEFILE_WRITE_THROUGH) != FALSE;
    }

    std::filesystem::path refusal() { return Files::dataFolder() / L"no-updates.txt"; }
}

bool Updater::isAllowed() {
    std::error_code error;
    return !std::filesystem::exists(refusal(), error);
}

void Updater::allow(const bool isAllowed) {
    if (isAllowed) std::filesystem::remove(refusal());
    else Files::write(refusal(), "The launcher does not look for new versions while this file is here.\r\n");
}

std::optional<Updater::Release> Updater::findNewer() {
    if (!pageAddress.starts_with(website)) return std::nullopt;
    const std::string project(pageAddress.substr(website.size()));

    // "The latest release" of GitHub leaves out the beta versions: the whole list is needed
    const auto list = nlohmann::json::parse(Web::download("https://api.github.com/repos/" + project + "/releases?per_page=20", largestList));

    std::optional<Release> newest;
    Version newestVersion = parseVersion(CLIENT_VERSION).value_or(Version{});
    for (const auto& entry : list) {
        const std::string tag = entry.value("tag_name", "");
        const auto version = parseVersion(tag);
        if (!version || *version <= newestVersion || entry.value("draft", false)) continue;

        for (const auto& file : entry.value("assets", nlohmann::json::array())) {
            if (file.value("name", "") != fileName || file.value("state", "") != "uploaded") continue;
            // The digest is null for the files that were sent before GitHub computed them
            const std::string digest = file.contains("digest") && file["digest"].is_string() ? file["digest"].get<std::string>() : "";
            constexpr std::string_view algorithm = "sha256:";
            Release release{.version = std::format("{}.{}.{}", (*version)[0], (*version)[1], (*version)[2]),
                            .address = std::format("{}/releases/download/{}/{}", pageAddress, tag, fileName), // Never somewhere else
                            .sha256 = digest.starts_with(algorithm) ? digest.substr(algorithm.size()) : "",
                            .size = file.value("size", uint64_t{0})};
            if (!isHexadecimal(release.sha256) || release.size == 0 || release.size > largestProgram) continue;
            newest = std::move(release);
            newestVersion = *version;
        }
    }
    return newest;
}

void Updater::install(const Release& release, const std::function<void(int percent)>& progress) {
    int shown = -1;
    const std::string program = Web::download(release.address, largestProgram, [&](const size_t received) {
        const int percent = static_cast<int>(std::min<uint64_t>(received * 100 / release.size, 100));
        if (percent != shown) progress(shown = percent);
    });
    if (program.size() != release.size || Web::sha256(program) != release.sha256) throw std::runtime_error("The file is damaged: " + release.address);

    try {
        Files::write(nextProgram(), program);
    } catch (const std::exception& e) {
        std::error_code ignored;
        std::filesystem::remove(besideProgram(L".new.tmp"), ignored); // See Files::write()
        throw CannotReplace(e.what());
    }
    // Windows lets a running program change its name, but not disappear
    const std::filesystem::path current = thisProgram();
    if (!move(current, previousProgram())) {
        const std::string error = lastError("Cannot move the program").what();
        std::error_code ignored;
        std::filesystem::remove(nextProgram(), ignored);
        throw CannotReplace(error);
    }
    if (!move(nextProgram(), current)) {
        const std::string error = lastError("Cannot put the new program").what();
        move(previousProgram(), current);
        throw CannotReplace(error);
    }
}

bool Updater::startInstalled() {
    // Windows still gives the name that this program had when it started
    const std::filesystem::path program = thisProgram();
    std::wstring command = L"\"" + program.wstring() + L"\"";
    STARTUPINFOW start{.cb = sizeof(start)};
    PROCESS_INFORMATION process{};
    if (CreateProcessW(program.c_str(), command.data(), nullptr, nullptr, FALSE, 0, nullptr, nullptr, &start, &process)) {
        CloseHandle(process.hThread);
        CloseHandle(process.hProcess);
        return true;
    }
    move(previousProgram(), program);
    return false;
}

bool Updater::removePrevious() {
    std::error_code error;
    if (!std::filesystem::exists(previousProgram(), error)) return true;
    return std::filesystem::remove(previousProgram(), error);
}

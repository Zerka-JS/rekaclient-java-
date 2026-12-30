#include "Updater.hpp"

#include <algorithm>
#include <array>
#include <charconv>
#include <format>
#include <memory>
#include <string_view>
#include <system_error>

#include <windows.h>
#include <bcrypt.h>
#include <winhttp.h>

#include <json/json.hpp>

#include "Files.hpp"
#include "Version.hpp"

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

    // ---- Internet

    struct HandleCloser {
        using pointer = HINTERNET;
        void operator()(const HINTERNET handle) const { WinHttpCloseHandle(handle); }
    };
    using Handle = std::unique_ptr<void, HandleCloser>;

    /// Only secure addresses. Windows refuses the redirections that would leave them.
    std::string download(const std::string& address, const size_t largest, const std::function<void(size_t received)>& progress = {}) {
        const std::wstring wide(address.begin(), address.end()); // Checked before: only plain letters
        URL_COMPONENTS parts{.dwStructSize = sizeof(parts)};
        parts.dwHostNameLength = parts.dwUrlPathLength = parts.dwExtraInfoLength = static_cast<DWORD>(-1);
        if (!WinHttpCrackUrl(wide.c_str(), 0, 0, &parts)) throw lastError("WinHttpCrackUrl");
        if (parts.nScheme != INTERNET_SCHEME_HTTPS) throw std::runtime_error("Not a secure address: " + address);
        const std::wstring host(parts.lpszHostName, parts.dwHostNameLength);
        const std::wstring path = std::wstring(parts.lpszUrlPath, parts.dwUrlPathLength) + std::wstring(parts.lpszExtraInfo, parts.dwExtraInfoLength);

        const Handle session(WinHttpOpen(L"RekaclientJava/" CLIENT_VERSION, WINHTTP_ACCESS_TYPE_AUTOMATIC_PROXY, WINHTTP_NO_PROXY_NAME, WINHTTP_NO_PROXY_BYPASS, 0));
        if (!session) throw lastError("WinHttpOpen");
        WinHttpSetTimeouts(session.get(), 10'000, 10'000, 15'000, 30'000);
        const Handle connection(WinHttpConnect(session.get(), host.c_str(), parts.nPort, 0));
        if (!connection) throw lastError("WinHttpConnect");
        const Handle request(WinHttpOpenRequest(connection.get(), L"GET", path.c_str(), nullptr, WINHTTP_NO_REFERER, WINHTTP_DEFAULT_ACCEPT_TYPES, WINHTTP_FLAG_SECURE));
        if (!request) throw lastError("WinHttpOpenRequest");
        if (!WinHttpSendRequest(request.get(), WINHTTP_NO_ADDITIONAL_HEADERS, 0, WINHTTP_NO_REQUEST_DATA, 0, 0, 0)) throw lastError("WinHttpSendRequest");
        if (!WinHttpReceiveResponse(request.get(), nullptr)) throw lastError("WinHttpReceiveResponse");

        DWORD status = 0;
        DWORD size = sizeof(status);
        if (!WinHttpQueryHeaders(request.get(), WINHTTP_QUERY_STATUS_CODE | WINHTTP_QUERY_FLAG_NUMBER, WINHTTP_HEADER_NAME_BY_INDEX, &status, &size, WINHTTP_NO_HEADER_INDEX))
            throw lastError("WinHttpQueryHeaders");
        if (status != HTTP_STATUS_OK) throw std::runtime_error(std::format("{} answered {}", address, status));

        std::string content;
        std::string block(64 * 1024, '\0');
        while (true) {
            DWORD received = 0;
            if (!WinHttpReadData(request.get(), block.data(), static_cast<DWORD>(block.size()), &received)) throw lastError("WinHttpReadData");
            if (received == 0) return content;
            if (content.size() + received > largest) throw std::runtime_error("Too large: " + address);
            content.append(block, 0, received);
            if (progress) progress(content.size());
        }
    }

    const auto sha256Algorithm = reinterpret_cast<BCRYPT_ALG_HANDLE>(0x41); // BCRYPT_SHA256_ALG_HANDLE, which MinGW does not know

    std::string sha256(const std::string& content) {
        std::array<UCHAR, 32> digest{};
        const NTSTATUS result = BCryptHash(sha256Algorithm, nullptr, 0, reinterpret_cast<PUCHAR>(const_cast<char*>(content.data())),
                                           static_cast<ULONG>(content.size()), digest.data(), static_cast<ULONG>(digest.size()));
        if (result != 0) throw std::runtime_error("BCryptHash");
        std::string text;
        for (const UCHAR byte : digest) text += std::format("{:02x}", byte);
        return text;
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
    const auto list = nlohmann::json::parse(download("https://api.github.com/repos/" + project + "/releases?per_page=20", largestList));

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
    const std::string program = download(release.address, largestProgram, [&](const size_t received) {
        const int percent = static_cast<int>(std::min<uint64_t>(received * 100 / release.size, 100));
        if (percent != shown) progress(shown = percent);
    });
    if (program.size() != release.size || sha256(program) != release.sha256) throw std::runtime_error("The file is damaged: " + release.address);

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

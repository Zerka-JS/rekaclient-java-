#include "Web.hpp"

#include <array>
#include <charconv>
#include <format>
#include <memory>
#include <system_error>

#include <windows.h>
#include <bcrypt.h>
#include <winhttp.h>

#include "Version.hpp"

namespace {
    constexpr size_t largestAnswer = 4 * 1024 * 1024;

    struct HandleCloser {
        using pointer = HINTERNET;
        void operator()(const HINTERNET handle) const { WinHttpCloseHandle(handle); }
    };
    using Handle = std::unique_ptr<void, HandleCloser>;

    Web::Unreachable noAnswer(const std::string& address, const char* step) {
        const DWORD error = GetLastError();
        return Web::Unreachable(std::format("{}: {} failed ({})", address.substr(0, address.find('?')), step, error)); // What follows may be secret
    }

    /// Kept until the end: the connections are used again by the next requests.
    HINTERNET session() {
        static const Handle handle = [] {
            Handle opened(WinHttpOpen(L"RekaclientJava/" CLIENT_VERSION, WINHTTP_ACCESS_TYPE_AUTOMATIC_PROXY, WINHTTP_NO_PROXY_NAME, WINHTTP_NO_PROXY_BYPASS, 0));
            if (!opened) throw std::system_error(static_cast<int>(GetLastError()), std::system_category(), "WinHttpOpen");
            WinHttpSetTimeouts(opened.get(), 10'000, 10'000, 15'000, 30'000);
            return opened;
        }();
        return handle.get();
    }

    /// Only secure addresses. Windows refuses the redirections that would leave them.
    Web::Answer ask(const wchar_t* method, const std::string& address, const std::string& headers, const std::string& sent, const size_t largest, const Web::Progress& progress) {
        const std::wstring wide(address.begin(), address.end()), wideHeaders(headers.begin(), headers.end()); // Only plain letters
        URL_COMPONENTS parts{.dwStructSize = sizeof(parts)};
        parts.dwHostNameLength = parts.dwUrlPathLength = parts.dwExtraInfoLength = static_cast<DWORD>(-1);
        if (!WinHttpCrackUrl(wide.c_str(), 0, 0, &parts)) throw std::runtime_error("Not an address: " + address);
        if (parts.nScheme != INTERNET_SCHEME_HTTPS) throw std::runtime_error("Not a secure address: " + address);
        const std::wstring host(parts.lpszHostName, parts.dwHostNameLength);
        const std::wstring path = std::wstring(parts.lpszUrlPath, parts.dwUrlPathLength) + std::wstring(parts.lpszExtraInfo, parts.dwExtraInfoLength);

        const Handle connection(WinHttpConnect(session(), host.c_str(), parts.nPort, 0));
        if (!connection) throw noAnswer(address, "WinHttpConnect");
        const Handle request(WinHttpOpenRequest(connection.get(), method, path.c_str(), nullptr, WINHTTP_NO_REFERER, WINHTTP_DEFAULT_ACCEPT_TYPES, WINHTTP_FLAG_SECURE));
        if (!request) throw noAnswer(address, "WinHttpOpenRequest");
        if (!WinHttpSendRequest(request.get(), wideHeaders.empty() ? WINHTTP_NO_ADDITIONAL_HEADERS : wideHeaders.c_str(), static_cast<DWORD>(-1),
                                sent.empty() ? WINHTTP_NO_REQUEST_DATA : const_cast<char*>(sent.data()), static_cast<DWORD>(sent.size()), static_cast<DWORD>(sent.size()), 0))
            throw noAnswer(address, "WinHttpSendRequest");
        if (!WinHttpReceiveResponse(request.get(), nullptr)) throw noAnswer(address, "WinHttpReceiveResponse");

        DWORD status = 0;
        DWORD size = sizeof(status);
        if (!WinHttpQueryHeaders(request.get(), WINHTTP_QUERY_STATUS_CODE | WINHTTP_QUERY_FLAG_NUMBER, WINHTTP_HEADER_NAME_BY_INDEX, &status, &size, WINHTTP_NO_HEADER_INDEX))
            throw noAnswer(address, "WinHttpQueryHeaders");

        Web::Answer answer{.status = static_cast<int>(status)};
        std::string block(64 * 1024, '\0');
        while (true) {
            DWORD received = 0;
            if (!WinHttpReadData(request.get(), block.data(), static_cast<DWORD>(block.size()), &received)) throw noAnswer(address, "WinHttpReadData");
            if (received == 0) return answer;
            if (answer.content.size() + received > largest) throw std::runtime_error("Too large: " + address);
            answer.content.append(block, 0, received);
            if (progress) progress(answer.content.size());
        }
    }

    /// The handles that Windows gives to everybody, which MinGW does not know
    const auto sha1Algorithm = reinterpret_cast<BCRYPT_ALG_HANDLE>(0x31), sha256Algorithm = reinterpret_cast<BCRYPT_ALG_HANDLE>(0x41);

    std::string digest(const BCRYPT_ALG_HANDLE algorithm, const size_t size, const std::string_view content) {
        std::string result(size, '\0');
        if (BCryptHash(algorithm, nullptr, 0, reinterpret_cast<PUCHAR>(const_cast<char*>(content.data())), static_cast<ULONG>(content.size()),
                       reinterpret_cast<PUCHAR>(result.data()), static_cast<ULONG>(result.size())) != 0)
            throw std::runtime_error("BCryptHash");
        return result;
    }

    std::string hexadecimal(const std::string_view bytes) {
        std::string text;
        for (const char byte : bytes) text += std::format("{:02x}", static_cast<unsigned char>(byte));
        return text;
    }
}

Web::Answer Web::get(const std::string& address, const std::string& token) {
    return ask(L"GET", address, token.empty() ? "" : "Authorization: Bearer " + token + "\r\n", "", largestAnswer, {});
}

Web::Answer Web::post(const std::string& address, const std::string& type, const std::string& content) {
    return ask(L"POST", address, "Content-Type: " + type + "\r\nAccept: application/json\r\n", content, largestAnswer, {});
}

std::string Web::download(const std::string& address, const size_t largest, const Progress& progress) {
    Answer answer = ask(L"GET", address, "", "", largest, progress);
    if (answer.status != 200) throw Unreachable(std::format("{} answered {}", address, answer.status));
    return std::move(answer.content);
}

std::string Web::sha1(const std::string_view content) { return hexadecimal(digest(sha1Algorithm, 20, content)); }
std::string Web::sha256Bytes(const std::string_view content) { return digest(sha256Algorithm, 32, content); }
std::string Web::sha256(const std::string_view content) { return hexadecimal(sha256Bytes(content)); }

std::string Web::randomBytes(const size_t count) {
    std::string bytes(count, '\0');
    if (BCryptGenRandom(nullptr, reinterpret_cast<PUCHAR>(bytes.data()), static_cast<ULONG>(count), BCRYPT_USE_SYSTEM_PREFERRED_RNG) != 0) throw std::runtime_error("BCryptGenRandom");
    return bytes;
}

std::string Web::base64(const std::string_view bytes) {
    constexpr std::string_view letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    std::string text;
    for (size_t i = 0; i < bytes.size(); i += 3) {
        const auto byte = [&](const size_t at) { return at < bytes.size() ? static_cast<unsigned char>(bytes[at]) : 0u; };
        const unsigned group = byte(i) << 16 | byte(i + 1) << 8 | byte(i + 2);
        for (size_t part = 0; part < 4; part++) text += i + part > bytes.size() ? '=' : letters[group >> (18 - 6 * part) & 63];
    }
    return text;
}

std::string Web::base64ForAddress(const std::string_view bytes) {
    std::string text = base64(bytes);
    while (text.ends_with('=')) text.pop_back();
    for (char& letter : text) letter = letter == '+' ? '-' : letter == '/' ? '_' : letter;
    return text;
}

std::string Web::escape(const std::string_view text) {
    constexpr std::string_view plain = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~";
    std::string result;
    for (const char letter : text) {
        if (plain.contains(letter)) result += letter;
        else result += std::format("%{:02X}", static_cast<unsigned char>(letter));
    }
    return result;
}

std::string Web::unescape(const std::string_view text) {
    std::string result;
    for (size_t i = 0; i < text.size(); i++) {
        unsigned value = 0;
        if (text[i] == '%' && i + 3 <= text.size() && std::from_chars(text.data() + i + 1, text.data() + i + 3, value, 16).ptr == text.data() + i + 3) {
            result += static_cast<char>(value);
            i += 2;
        } else {
            result += text[i] == '+' ? ' ' : text[i];
        }
    }
    return result;
}

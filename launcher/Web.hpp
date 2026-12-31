#pragma once

#include <array>
#include <cstddef>
#include <functional>
#include <stdexcept>
#include <string>
#include <string_view>

/// Secure web requests, and what goes with them. Can be used by several threads at the same time.
namespace Web {
    /// There is no Internet, or the website is broken for now: the request may succeed later.
    struct Unreachable : std::runtime_error {
        using std::runtime_error::runtime_error;
    };

    struct Answer {
        int status = 0; ///< 200 when everything went well
        std::string content;
    };

    using Progress = std::function<void(size_t received)>; ///< It may throw, which stops the request

    /// All of them throw when there is no answer at all. The errors never contain what was sent.
    Answer get(const std::string& address, const std::string& token = "");
    Answer post(const std::string& address, const std::string& type, const std::string& content);

    /// Throws as well for any other answer than 200, and for a file that is too large.
    std::string download(const std::string& address, size_t largest, const Progress& progress = {});

    std::string sha1(std::string_view content); ///< In hexadecimal, like the next one
    std::string sha256(std::string_view content);
    std::string sha256Bytes(std::string_view content);
    std::string randomBytes(size_t count);

    std::string base64(std::string_view bytes);
    std::string base64ForAddress(std::string_view bytes);  ///< Only with letters that an address can contain
    std::string escape(std::string_view text);             ///< For a value in an address or in a form
    std::string unescape(std::string_view text);
}

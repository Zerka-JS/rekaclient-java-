#include "Account.hpp"

#include <chrono>
#include <filesystem>
#include <format>
#include <optional>
#include <string_view>
#include <utility>

#include <winsock2.h>
#include <ws2tcpip.h>
#include <windows.h>
#include <dpapi.h>
#include <shellapi.h>

#include <json/json.hpp>

#include "Files.hpp"
#include "Texts.hpp"
#include "Version.hpp"
#include "Web.hpp"

using namespace std::chrono_literals;
using Json = nlohmann::json;
using Account::Refusal;
using Account::Refused;

namespace {
    constexpr std::string_view application = CLIENT_MICROSOFT_ID; // See Version.hpp.in
    constexpr auto patience = 5min;                                ///< For the player, in the browser

    int64_t now() { return std::chrono::duration_cast<std::chrono::seconds>(std::chrono::system_clock::now().time_since_epoch()).count(); }

    // ---- What is kept between two starts

    struct Saved {
        std::string refresh; ///< Gives a new token without asking the player
        Account::Player player;
        int64_t end = 0;     ///< Of the token of the player, in seconds since 1970
    };

    std::filesystem::path file() { return Files::localAppData() / L"RekaclientJava" / L"account.bin"; }

    std::string protect(const std::string& content, const bool isReading) {
        DATA_BLOB before{static_cast<DWORD>(content.size()), reinterpret_cast<BYTE*>(const_cast<char*>(content.data()))}, after{};
        const BOOL isDone = isReading ? CryptUnprotectData(&before, nullptr, nullptr, nullptr, nullptr, CRYPTPROTECT_UI_FORBIDDEN, &after)
                                      : CryptProtectData(&before, L"Rekaclient", nullptr, nullptr, nullptr, CRYPTPROTECT_UI_FORBIDDEN, &after);
        if (!isDone) throw std::runtime_error("Windows cannot protect the account");
        std::string result(reinterpret_cast<const char*>(after.pbData), after.cbData);
        SecureZeroMemory(after.pbData, after.cbData);
        LocalFree(after.pbData);
        return result;
    }

    std::optional<Saved> load() {
        try {
            if (std::error_code error; !std::filesystem::exists(file(), error)) return std::nullopt;
            const Json json = Json::parse(protect(Files::read(file()), true));
            return Saved{json.at("refresh"), {json.at("name"), json.at("id"), json.at("token")}, json.at("end")};
        } catch (const std::exception&) {
            return std::nullopt; // From another computer, for example: the player signs in again
        }
    }

    void save(const Saved& saved) {
        const Account::Player& player = saved.player;
        Files::write(file(), protect(Json{{"refresh", saved.refresh}, {"name", player.name}, {"id", player.id}, {"token", player.token}, {"end", saved.end}}.dump(), false));
    }

    // ---- From Microsoft to Minecraft

    /// Never shows the answer in the error: it may contain something secret.
    Json read(const Web::Answer& answer, const char* step) {
        if (answer.status == 429 || answer.status >= 500) throw Web::Unreachable(std::format("{} answered {}", step, answer.status));
        if (answer.status != 200) throw Refused(Refusal::Failed, std::format("{} answered {}", step, answer.status));
        try {
            return Json::parse(answer.content);
        } catch (const std::exception&) {
            throw Web::Unreachable(std::format("{} did not answer as usual", step)); // The page of a hotel, for example
        }
    }

    Json postJson(const std::string& address, const Json& content, const char* step) { return read(Web::post(address, "application/json", content.dump()), step); }

    struct Microsoft {
        std::string token, refresh;
    };

    /// Empty when Microsoft wants the player to sign in again.
    std::optional<Microsoft> askMicrosoft(const std::string& form) {
        const Web::Answer answer = Web::post("https://login.microsoftonline.com/consumers/oauth2/v2.0/token", "application/x-www-form-urlencoded",
                                             "client_id=" + std::string(application) + "&scope=" + Web::escape("XboxLive.signin offline_access") + form);
        if (answer.status == 400 || answer.status == 401) return std::nullopt;
        const Json json = read(answer, "Microsoft");
        return Microsoft{json.at("access_token"), json.at("refresh_token")};
    }

    struct Profile {
        std::string id, name;
    };

    /// Empty when the token is not good any more.
    std::optional<Profile> askProfile(const std::string& token) {
        const Web::Answer answer = Web::get("https://api.minecraftservices.com/minecraft/profile", token);
        if (answer.status == 401) return std::nullopt;
        if (answer.status == 404) throw Refused(Refusal::NoGame, "This account has no profile of Minecraft Java");
        const Json json = read(answer, "Minecraft (profile)");
        return Profile{json.at("id"), json.at("name")};
    }

    /// Microsoft, then Xbox, then the security of Xbox, then Minecraft: each one gives what the next one wants.
    Saved askMinecraft(const Microsoft& microsoft) {
        const Json xbox = postJson("https://user.auth.xboxlive.com/user/authenticate",
                                   {{"Properties", {{"AuthMethod", "RPS"}, {"SiteName", "user.auth.xboxlive.com"}, {"RpsTicket", "d=" + microsoft.token}}},
                                    {"RelyingParty", "http://auth.xboxlive.com"}, {"TokenType", "JWT"}}, "Xbox");

        const Web::Answer answer = Web::post("https://xsts.auth.xboxlive.com/xsts/authorize", "application/json",
                                             Json{{"Properties", {{"SandboxId", "RETAIL"}, {"UserTokens", Json::array({xbox.at("Token")})}}},
                                                  {"RelyingParty", "rp://api.minecraftservices.com/"}, {"TokenType", "JWT"}}.dump());
        if (answer.status == 401) {
            const Json details = Json::parse(answer.content, nullptr, false);
            const int64_t reason = details.is_object() ? details.value("XErr", int64_t{0}) : 0;
            const bool isChild = reason == 2148916236 || reason == 2148916237 || reason == 2148916238;
            throw Refused(reason == 2148916233 ? Refusal::NoXbox : isChild ? Refusal::Child : Refusal::Failed, std::format("Xbox refused: {}", reason));
        }
        const Json security = read(answer, "Xbox (security)");
        const Json& person = security.at("DisplayClaims").at("xui").at(0);

        const Web::Answer game = Web::post("https://api.minecraftservices.com/authentication/login_with_xbox", "application/json",
                                           Json{{"identityToken", "XBL3.0 x=" + person.at("uhs").get<std::string>() + ";" + security.at("Token").get<std::string>()}}.dump());
        if (game.status == 403) throw Refused(Refusal::NotApproved, "Mojang has not approved this launcher");
        const Json minecraft = read(game, "Minecraft");

        Saved saved{.refresh = microsoft.refresh, .player = {.token = minecraft.at("access_token")}, .end = now() + minecraft.value("expires_in", int64_t{0})};
        const auto profile = askProfile(saved.player.token);
        if (!profile) throw Refused(Refusal::Failed, "Minecraft refused its own token");
        saved.player.id = profile->id;
        saved.player.name = profile->name;
        return saved;
    }

    // ---- The browser gives its answer to a page of this computer, which exists only during that time

    struct Socket {
        SOCKET handle = INVALID_SOCKET;
        Socket() = default;
        explicit Socket(const SOCKET handle) : handle(handle) {}
        Socket(Socket&& other) noexcept : handle(std::exchange(other.handle, INVALID_SOCKET)) {}
        Socket& operator=(Socket&& other) noexcept {
            std::swap(handle, other.handle);
            return *this;
        }
        ~Socket() { if (handle != INVALID_SOCKET) closesocket(handle); }
    };

    struct Network {
        Network() { WSADATA data; if (WSAStartup(MAKEWORD(2, 2), &data) != 0) throw std::runtime_error("WSAStartup"); }
        ~Network() { WSACleanup(); }
    };

    /// Only reachable from this computer. "localhost" is one address or the other, depending on the browser.
    Socket listenOn(const int family, uint16_t& port) {
        Socket result(socket(family, SOCK_STREAM, IPPROTO_TCP));
        sockaddr_in old{.sin_family = AF_INET, .sin_port = htons(port), .sin_addr = {.S_un = {.S_addr = htonl(INADDR_LOOPBACK)}}};
        sockaddr_in6 recent{.sin6_family = AF_INET6, .sin6_port = htons(port), .sin6_addr = in6addr_loopback};
        sockaddr* const place = family == AF_INET ? reinterpret_cast<sockaddr*>(&old) : reinterpret_cast<sockaddr*>(&recent);
        int size = family == AF_INET ? sizeof(old) : sizeof(recent);
        if (result.handle == INVALID_SOCKET || bind(result.handle, place, size) != 0 || listen(result.handle, 8) != 0) return Socket();
        if (port == 0 && getsockname(result.handle, place, &size) == 0) port = ntohs(old.sin_port);
        return result;
    }

    bool canRead(const SOCKET one, const SOCKET other, const timeval wait) {
        fd_set sockets;
        FD_ZERO(&sockets);
        for (const SOCKET each : {one, other}) if (each != INVALID_SOCKET) FD_SET(each, &sockets);
        return select(0, &sockets, nullptr, nullptr, &wait) > 0;
    }

    std::string parameter(const std::string& address, const std::string& name) {
        const size_t question = address.find('?');
        if (question == std::string::npos) return "";
        const std::string all = "&" + address.substr(question + 1);
        const size_t start = all.find("&" + name + "=");
        if (start == std::string::npos) return "";
        const size_t value = start + name.size() + 2;
        return Web::unescape(std::string_view(all).substr(value, all.find('&', value) - value));
    }

    std::string toUtf8(const std::wstring_view text) {
        std::string result(WideCharToMultiByte(CP_UTF8, 0, text.data(), static_cast<int>(text.size()), nullptr, 0, nullptr, nullptr), '\0');
        WideCharToMultiByte(CP_UTF8, 0, text.data(), static_cast<int>(text.size()), result.data(), static_cast<int>(result.size()), nullptr, nullptr);
        return result;
    }

    void answerBrowser(const SOCKET browser, const bool isKnown, const wchar_t* text) {
        const std::string page = !isKnown ? "" : "<!DOCTYPE html><meta charset=utf-8><title>Rekaclient</title><body style=\"margin:0;height:100vh;display:grid;place-items:center;"
            "background:#0f0d16;color:#fff;font:600 22px 'Segoe UI',sans-serif;text-align:center\"><div><p style=\"font-size:40px;color:#a56bff;margin:0 0 12px\">REKACLIENT</p>" + toUtf8(text) + "</div>";
        const std::string all = std::format("HTTP/1.1 {}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n{}",
                                            isKnown ? "200 OK" : "404 Not Found", page.size(), page);
        send(browser, all.data(), static_cast<int>(all.size()), 0);
        shutdown(browser, SD_SEND);
    }

    /// Waits for the page that Microsoft opens at the end, and returns its code.
    std::string waitForBrowser(const Socket& one, const Socket& other, const std::string& secret, const std::stop_token& stop) {
        const auto end = std::chrono::steady_clock::now() + patience;
        while (std::chrono::steady_clock::now() < end) {
            if (stop.stop_requested()) throw Refused(Refusal::Cancelled, "Cancelled");
            if (!canRead(one.handle, other.handle, {.tv_sec = 0, .tv_usec = 200'000})) continue;
            for (const SOCKET server : {one.handle, other.handle}) {
                if (server == INVALID_SOCKET || !canRead(server, INVALID_SOCKET, {})) continue;
                const Socket browser(accept(server, nullptr, nullptr));
                if (browser.handle == INVALID_SOCKET) continue;
                std::string request, block(4096, '\0');
                while (!request.contains("\r\n") && request.size() < 32'768 && canRead(browser.handle, INVALID_SOCKET, {.tv_sec = 2, .tv_usec = 0})) {
                    const int size = recv(browser.handle, block.data(), static_cast<int>(block.size()), 0);
                    if (size <= 0) break;
                    request.append(block, 0, static_cast<size_t>(size));
                }
                const std::string address = request.starts_with("GET ") ? request.substr(4, request.find(' ', 4) - 4) : "";
                if (parameter(address, "state") != secret) { // Its icon, or another page that tries something
                    answerBrowser(browser.handle, false, L"");
                    continue;
                }
                const std::string code = parameter(address, "code");
                answerBrowser(browser.handle, true, code.empty() ? Texts::get().browserRefused : Texts::get().browserDone);
                if (code.empty()) throw Refused(Refusal::Cancelled, "Microsoft: " + parameter(address, "error"));
                return code;
            }
        }
        throw Refused(Refusal::Cancelled, "Nobody signed in");
    }

    Microsoft askPlayer(const std::stop_token& stop, const std::function<void()>& onBrowser) {
        const Network network;
        uint16_t port = 0;
        const Socket one = listenOn(AF_INET, port);
        if (one.handle == INVALID_SOCKET) throw Refused(Refusal::Failed, "No port for the browser");
        const Socket other = listenOn(AF_INET6, port);

        // The code is useless for another program: it does not know what is behind the challenge
        const std::string verifier = Web::base64ForAddress(Web::randomBytes(48)), secret = Web::base64ForAddress(Web::randomBytes(24));
        const std::string back = Web::escape("http://localhost:" + std::to_string(port));
        const std::string address = "https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize?client_id=" + std::string(application) + "&response_type=code&redirect_uri=" + back
            + "&scope=" + Web::escape("XboxLive.signin offline_access") + "&state=" + secret + "&code_challenge=" + Web::base64ForAddress(Web::sha256Bytes(verifier))
            + "&code_challenge_method=S256&prompt=select_account";
        onBrowser();
        if (reinterpret_cast<INT_PTR>(ShellExecuteW(nullptr, L"open", std::wstring(address.begin(), address.end()).c_str(), nullptr, nullptr, SW_SHOWNORMAL)) <= 32)
            throw Refused(Refusal::Failed, "No browser");

        const std::string code = waitForBrowser(one, other, secret, stop);
        auto microsoft = askMicrosoft("&grant_type=authorization_code&code=" + Web::escape(code) + "&redirect_uri=" + back + "&code_verifier=" + verifier);
        if (!microsoft) throw Refused(Refusal::Failed, "Microsoft refused the code");
        return *microsoft;
    }
}

bool Account::isAvailable() { return !application.empty(); }

std::string Account::savedName() {
    const auto saved = load();
    return saved ? saved->player.name : "";
}

void Account::forget() {
    std::error_code ignored;
    std::filesystem::remove(file(), ignored);
}

Account::Player Account::signIn(const std::stop_token& stop, const std::function<void()>& onBrowser) {
    std::optional<Microsoft> microsoft;
    if (auto saved = load()) {
        try {
            if (saved->end > now() + 600) {
                if (const auto profile = askProfile(saved->player.token)) {
                    if (profile->name != saved->player.name) {
                        saved->player.name = profile->name;
                        save(*saved);
                    }
                    return saved->player;
                }
            }
            microsoft = askMicrosoft("&grant_type=refresh_token&refresh_token=" + Web::escape(saved->refresh));
            if (microsoft) {
                saved = askMinecraft(*microsoft);
                save(*saved);
                return saved->player;
            }
        } catch (const Web::Unreachable&) {
            return saved->player; // This account had the game: the worlds of the player still work without Internet
        }
    }
    if (stop.stop_requested()) throw Refused(Refusal::Cancelled, "Cancelled");
    const Saved saved = askMinecraft(askPlayer(stop, onBrowser));
    save(saved);
    return saved.player;
}

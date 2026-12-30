#include "Install.hpp"

#include <chrono>
#include <filesystem>
#include <format>
#include <stdexcept>
#include <string>

#include <json/json.hpp>

#include "Files.hpp"
#include "Game.hpp"

namespace {
    using Json = nlohmann::ordered_json; // Keeps the order of the file

    std::string toUtf8(const std::filesystem::path& path) {
        const std::u8string text = path.u8string();
        return {text.begin(), text.end()};
    }

    /// The game keeps its file open: nothing is written when nothing changes.
    void put(const std::filesystem::path& file, const std::string_view content) {
        std::error_code error;
        if (std::filesystem::file_size(file, error) == content.size() && !error && Files::read(file) == content) return;
        Files::write(file, content);
    }

    std::string base64(const std::string_view bytes) {
        constexpr std::string_view letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        std::string text;
        for (size_t i = 0; i < bytes.size(); i += 3) {
            const auto byte = [&](const size_t at) { return at < bytes.size() ? static_cast<unsigned char>(bytes[at]) : 0u; };
            const unsigned group = byte(i) << 16 | byte(i + 1) << 8 | byte(i + 2);
            for (size_t part = 0; part < 4; part++) text += i + part > bytes.size() ? '=' : letters[group >> (18 - 6 * part) & 63];
        }
        return text;
    }

    /// The launcher of Minecraft does not start the versions before 1.13 with "arguments": for them, the options are in the profile.
    bool hasArguments(const Json& version) { return version.contains("arguments"); }

    /// The description that Fabric gives, with our name and our folder of mods.
    std::string describe(Json version, const std::string& id, const std::filesystem::path& mods) {
        version["id"] = id;
        if (hasArguments(version)) {
            auto& options = version["arguments"]["jvm"];
            options.insert(options.begin(), "-Dfabric.modsFolder=" + toUtf8(mods));
        }
        return version.dump();
    }

    /// The options of Java in the profile. The usual ones of the launcher come first, as it forgets them when there are others.
    /// The folder starts from the one of the game, where the launcher starts Java: a path with spaces could be cut.
    void setOptions(Json& profile, const std::string& name) {
        const std::string known = profile.contains("javaArgs") && profile["javaArgs"].is_string() ? profile["javaArgs"].get<std::string>() : "";
        if (known.contains("-Dfabric.modsFolder=")) return;
        profile["javaArgs"] = (known.empty() ? "-Xmx2G -XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=32M" : known)
            + " -Dfabric.modsFolder=rekaclient/" + name + "/mods";
    }
}

bool Install::Version::isReady() const { return !Files::resource(client).empty() && !Files::resource(description).empty(); }

Install::Result Install::install(const Version& version) {
    const std::filesystem::path game = Files::gameFolder();
    // The launcher of the Microsoft Store has a file of its own
    const std::array lists{game / L"launcher_profiles.json", game / L"launcher_profiles_microsoft_store.json"};
    if (!std::filesystem::exists(lists[0]) && !std::filesystem::exists(lists[1])) return Result::NeverOpened;

    const std::wstring wideName = version.name;
    const std::string name(wideName.begin(), wideName.end()), id = "rekaclient-" + name;
    const std::filesystem::path mods = game / L"rekaclient" / wideName / L"mods"; // The mods of the other versions would stop the game
    put(mods / L"rekaclient.jar", Files::resource(version.client));
    const Json description = Json::parse(Files::resource(version.description));
    put(game / L"versions" / id / (id + ".json"), describe(description, id, mods));

    const bool isOpen = Game::isLauncherOpen(); // It would write its own list over ours
    bool isThere = false;
    for (const auto& list : lists) {
        if (!std::filesystem::exists(list)) continue;
        const std::string before = Files::read(list);
        Json content = Json::parse(before);
        if (!content.is_object()) throw std::runtime_error("Not a list: " + list.string());
        auto& profiles = content["profiles"];
        if (profiles.is_null()) profiles = Json::object();
        isThere = isThere || profiles.contains(id);
        if (isOpen) continue;

        const std::string now = std::format("{:%FT%T}Z", std::chrono::floor<std::chrono::milliseconds>(std::chrono::system_clock::now()));
        auto& profile = profiles[id]; // What the player changed there stays
        if (profile.is_null()) profile = {{"created", now}, {"icon", "data:image/png;base64," + base64(Files::resource(IDR_ICON))}, {"name", "RekaClient " + name}, {"type", "custom"}};
        if (!hasArguments(description)) setOptions(profile, name);
        profile["lastVersionId"] = id;
        profile["lastUsed"] = now; // The launcher shows the last one first
        std::filesystem::path copy = list;
        copy += L".before-rekaclient";
        if (!std::filesystem::exists(copy)) Files::write(copy, before);
        Files::write(list, content.dump(2));
    }
    return !isOpen ? Result::Ready : isThere ? Result::AlreadyThere : Result::LauncherOpen;
}

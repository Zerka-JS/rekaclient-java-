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

    /// The description that Fabric gives, with our name and our folder of mods.
    std::string describe(const std::string_view fabric, const std::string& id, const std::filesystem::path& mods) {
        Json version = Json::parse(fabric);
        version["id"] = id;
        auto& options = version.at("arguments")["jvm"];
        options.insert(options.begin(), "-Dfabric.modsFolder=" + toUtf8(mods));
        return version.dump();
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
    put(game / L"versions" / id / (id + ".json"), describe(Files::resource(version.description), id, mods));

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
        profile["lastVersionId"] = id;
        profile["lastUsed"] = now; // The launcher shows the last one first
        std::filesystem::path copy = list;
        copy += L".before-rekaclient";
        if (!std::filesystem::exists(copy)) Files::write(copy, before);
        Files::write(list, content.dump(2));
    }
    return !isOpen ? Result::Ready : isThere ? Result::AlreadyThere : Result::LauncherOpen;
}

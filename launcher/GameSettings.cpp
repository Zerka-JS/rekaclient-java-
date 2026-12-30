#include "GameSettings.hpp"

#include <algorithm>
#include <array>
#include <charconv>
#include <filesystem>
#include <fstream>
#include <map>
#include <optional>
#include <string>
#include <string_view>

#include "Files.hpp"
#include "Game.hpp"

namespace {
    struct Setting {
        std::string_view name;
        std::string_view light;
    };

    /// The old versions of the game and the new ones do not have the same settings. Only the ones that are in the file change.
    constexpr std::array lightSettings{
        Setting{"graphicsPreset", "custom"},
        Setting{"enableVsync", "false"},          // Waits for the screen before each frame
        Setting{"maxFps", "260"},                 // No limit
        Setting{"ao", "false"},                   // Smooth lighting
        Setting{"renderClouds", "false"},
        Setting{"entityShadows", "false"},
        Setting{"mipmapLevels", "0"},
        // New versions
        Setting{"cutoutLeaves", "false"},
        Setting{"improvedTransparency", "false"},
        Setting{"biomeBlendRadius", "0"},
        Setting{"chunkSectionFadeInTime", "0.0"},
        // 1.8.9
        Setting{"fancyGraphics", "false"},
        Setting{"useVbo", "true"},
    };
    constexpr std::string_view distanceSetting = "renderDistance"; ///< In chunks

    /// The same setting is "false", 0 or a text in quotes, depending on the version of the game that wrote the file.
    std::string like(const std::string_view original, const std::string_view wanted) {
        if (original.starts_with('"')) return "\"" + std::string(wanted) + "\"";
        const bool isNumber = !original.empty() && original.find_first_not_of("0123456789") == std::string_view::npos;
        return isNumber && wanted == "false" ? "0" : std::string(wanted);
    }

    using Values = std::map<std::string, std::string, std::less<>>;

    std::filesystem::path savedValues() { return Files::dataFolder() / L"game-settings.txt"; } ///< The ones of the player
    std::filesystem::path savedChoice() { return Files::dataFolder() / L"performance.txt"; }

    std::optional<int> toNumber(const std::string_view text) {
        int number = 0;
        const auto [end, error] = std::from_chars(text.data(), text.data() + text.size(), number);
        return error == std::errc{} && end == text.data() + text.size() ? std::optional(number) : std::nullopt;
    }

    std::string toText(const Values& values) {
        std::string text;
        for (const auto& [name, value] : values) text += name + ":" + value + "\n";
        return text;
    }

    /// Splits "name:value". The value of some settings contains the separator, so only the first one counts.
    bool parse(std::string_view line, std::string_view& name, std::string_view& value) {
        if (line.ends_with('\r')) line.remove_suffix(1);
        const size_t separator = line.find(':');
        if (separator == std::string_view::npos) return false;
        name = line.substr(0, separator);
        value = line.substr(separator + 1);
        return true;
    }

    Values readValues(const std::filesystem::path& file) {
        Values values;
        std::ifstream input(file, std::ios::binary);
        for (std::string line; std::getline(input, line);) {
            std::string_view name;
            std::string_view value;
            if (parse(line, name, value)) values.emplace(name, value);
        }
        return values;
    }

    /// Replaces the given values and leaves everything else of the file as it is, down to the ends of lines.
    void replaceValues(const std::filesystem::path& file, const Values& wanted) {
        const std::string before = Files::read(file);
        std::string after;
        after.reserve(before.size());
        bool isChanged = false;

        for (size_t start = 0; start < before.size();) {
            size_t end = before.find('\n', start);
            end = end == std::string::npos ? before.size() : end + 1;
            const std::string_view line(before.data() + start, end - start);
            start = end;

            std::string_view name;
            std::string_view value;
            const std::string_view text = line.substr(0, line.find_last_not_of("\r\n") + 1);
            const auto change = parse(text, name, value) ? wanted.find(name) : wanted.end();
            if (change == wanted.end() || change->second == value) {
                after += line;
                continue;
            }
            isChanged = true;
            after.append(name).append(":").append(change->second).append(line.substr(text.size()));
        }

        if (isChanged) Files::write(file, after);
    }

    template <typename Change>
    GameSettings::Result change(Change&& change) {
        using enum GameSettings::Result;
        if (Game::getState() != Game::State::Closed) return GameOpen;

        const std::filesystem::path options = GameSettings::findOptions();
        if (options.empty()) return NeverStarted;
        try {
            change(options);
            return Done;
        } catch (const std::exception&) {
            return Failed;
        }
    }
}

std::filesystem::path GameSettings::findOptions() {
    const std::filesystem::path file = Files::gameFolder() / L"options.txt";
    std::error_code error;
    return std::filesystem::exists(file, error) ? file : std::filesystem::path();
}

GameSettings::Wanted GameSettings::wanted() {
    Wanted wanted;
    const Values values = readValues(savedChoice());
    const auto read = [&](const std::string_view name) {
        const auto found = values.find(name);
        return found != values.end() ? toNumber(found->second) : std::nullopt;
    };
    wanted.light = read("light") == 1;
    if (const auto chunks = read("chunks"); chunks && *chunks > 0) wanted.chunks = std::clamp(*chunks, smallestDistance, largestDistance);
    return wanted;
}

GameSettings::Result GameSettings::apply(const Wanted& wanted) {
    return change([&](const std::filesystem::path& options) {
        const Values current = readValues(options);
        const Values before = readValues(savedValues()); // What the player had, for all that is changed already
        const auto ofPlayer = [&](const std::string_view name) -> const std::string* {
            if (const auto value = before.find(name); value != before.end()) return &value->second;
            const auto value = current.find(name);
            return value != current.end() ? &value->second : nullptr;
        };

        Values changes = before; // Everything goes back to what it was, except for what is wanted
        Values kept;
        const auto want = [&](const std::string_view name, const std::string& value) {
            const std::string* original = ofPlayer(name);
            if (original == nullptr) return; // This version of the game does not have it
            kept.insert_or_assign(std::string(name), *original);
            changes.insert_or_assign(std::string(name), value);
        };
        if (wanted.light) for (const Setting& setting : lightSettings) if (const std::string* original = ofPlayer(setting.name)) want(setting.name, like(*original, setting.light));
        if (wanted.chunks > 0) {
            // It is a limit: the player may already have less
            const std::string* original = ofPlayer(distanceSetting);
            const auto chunks = original ? toNumber(*original) : std::nullopt;
            if (chunks) want(distanceSetting, std::to_string(std::min(*chunks, wanted.chunks)));
        }

        // Written before anything is changed, so that the settings of the player are never lost
        Values all = kept;
        all.insert(before.begin(), before.end());
        if (!all.empty()) Files::write(savedValues(), toText(all));
        try {
            replaceValues(options, changes);
        } catch (...) {
            if (before.empty()) std::filesystem::remove(savedValues());
            else Files::write(savedValues(), toText(before));
            throw;
        }
        if (kept.empty()) std::filesystem::remove(savedValues());
        else Files::write(savedValues(), toText(kept));
        Files::write(savedChoice(), std::string("light:") + (wanted.light ? "1" : "0") + "\nchunks:" + std::to_string(wanted.chunks) + "\n");
    });
}

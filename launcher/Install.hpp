#pragma once

#include <array>
#include <filesystem>
#include <string_view>

#include "PlayButton.hpp"
#include "Resources.hpp"

/// Puts the client in the list of the launcher of Minecraft. The other versions, the worlds and the settings stay as they are.
namespace Install {
    struct Version {
        const wchar_t* name; ///< The one of Minecraft
        int client, description, icon; ///< See Resources.hpp
        PlayButton::Color color;       ///< Of the icon
        bool isInMaintenance;          ///< It does not work for the players: they see it, but cannot choose it
        [[nodiscard]] bool isReady() const; ///< This program contains it, and it works
    };
    constexpr std::array versions{Version{L"26.4.1", IDR_CLIENT_26_4_1, IDR_DESCRIPTION_26_4_1, IDR_ICON_26_4_1, PlayButton::icon26_4_1, true}, Version{L"1.8.9", IDR_CLIENT_1_8_9, IDR_DESCRIPTION_1_8_9, IDR_ICON_1_8_9, PlayButton::icon1_8_9, false}};

    /// The ones of the launcher of Minecraft, for the versions that do not come with their own.
    constexpr std::string_view usualJavaOptions = "-Xmx2G -XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=32M";

    /// Puts the client in a folder of mods that is only for this version, and returns the folder. Throws when it fails.
    std::filesystem::path putClient(const Version& version);

    enum class Result {
        Ready,        ///< And first in the list
        AlreadyThere, ///< The launcher of Minecraft is open: the player has to choose it in the list
        LauncherOpen, ///< The same, but it is not in the list, which nobody else can change for now
        NeverOpened   ///< The launcher of Minecraft has not made its list yet
    };
    /// Throws when it fails.
    Result install(const Version& version);
}

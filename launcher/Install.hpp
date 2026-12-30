#pragma once

#include <array>

#include "Resources.hpp"

/// Puts the client in the list of the launcher of Minecraft. The other versions, the worlds and the settings stay as they are.
namespace Install {
    struct Version {
        const wchar_t* name; ///< The one of Minecraft
        int client, description; ///< See Resources.hpp
        [[nodiscard]] bool isReady() const; ///< This program contains it
    };
    constexpr std::array versions{Version{L"26.4.1", IDR_CLIENT_26_4_1, IDR_DESCRIPTION_26_4_1}, Version{L"1.8.9", IDR_CLIENT_1_8_9, IDR_DESCRIPTION_1_8_9}};

    enum class Result {
        Ready,        ///< And first in the list
        AlreadyThere, ///< The launcher of Minecraft is open: the player has to choose it in the list
        LauncherOpen, ///< The same, but it is not in the list, which nobody else can change for now
        NeverOpened   ///< The launcher of Minecraft has not made its list yet
    };
    /// Throws when it fails.
    Result install(const Version& version);
}

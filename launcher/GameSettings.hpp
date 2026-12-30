#pragma once

#include <filesystem>

/// The graphics settings that the game keeps in options.txt.
/// The ones that cost the most can be replaced by light ones, and put back later.
namespace GameSettings {
    enum class Result {
        Done,
        GameOpen,    ///< The game writes this file when it closes: a change made before that would be lost
        NeverStarted, ///< The game has not created its settings yet
        Failed
    };

    /// options.txt, which all the versions of Minecraft share. Empty when the game has never been started.
    std::filesystem::path findOptions();

    /// What makes the game faster. Everything else keeps the settings of the player, which come back when nothing is wanted any more.
    struct Wanted {
        bool light = false;
        int chunks = 0; ///< No more than this distance. 0 for the one of the game

        bool operator==(const Wanted&) const = default;
    };
    constexpr int smallestDistance = 5, largestDistance = 32;

    Wanted wanted(); ///< What is in place
    Result apply(const Wanted& wanted);
}

#pragma once

#include <functional>
#include <stdexcept>
#include <stop_token>

#include <windows.h>

#include "Account.hpp"
#include "Install.hpp"

/// Starts Minecraft without its launcher, from the same folder and with the same files, which come from Mojang.
namespace Direct {
    struct Cancelled : std::runtime_error {
        Cancelled() : std::runtime_error("Cancelled") {}
    };

    /// Downloads what is missing, Java included: a lot the first time, and nothing the next ones, which work without Internet.
    /// Returns the process of the game, that the caller has to close. Throws when it fails, and Web::Unreachable without Internet.
    HANDLE start(const Install::Version& version, const Account::Player& player, const std::stop_token& stop, const std::function<void(int percent)>& progress);
}

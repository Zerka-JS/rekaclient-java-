#pragma once

#include <functional>
#include <stdexcept>
#include <stop_token>
#include <string>

/// The Microsoft account that owns Minecraft. The player signs in on the website of Microsoft, in their own browser: this program never sees
/// the password. What Microsoft gives back is encrypted by Windows, so that only this player can read it on this computer.
///
/// Mojang has to approve every launcher that does this. Without the number of an approved application (see CMakeLists.txt), nothing here is
/// used, and the launcher of Minecraft starts the game.
namespace Account {
    struct Player {
        std::string name, id, token;
    };

    enum class Refusal {
        Cancelled,
        NoGame,      ///< The account does not have Minecraft Java, or has not chosen a name yet
        NoXbox,      ///< It has no Xbox profile yet
        Child,       ///< A parent has to allow it
        NotApproved, ///< Mojang does not know this launcher
        Failed
    };
    struct Refused : std::runtime_error {
        Refusal refusal;
        Refused(const Refusal refusal, const std::string& details) : std::runtime_error(details), refusal(refusal) {}
    };

    /// This program may start the game itself.
    bool isAvailable();

    std::string savedName(); ///< Empty when nobody is signed in
    void forget();

    /// Uses the saved account, which also works without Internet, or asks the player in their browser. Throws Refused, or Web::Unreachable.
    Player signIn(const std::stop_token& stop, const std::function<void()>& onBrowser);
}

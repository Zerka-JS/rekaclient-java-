#pragma once

#include <vector>

#include <windows.h>

/// Minecraft and its own launcher, as seen from the outside.
namespace Game {
    enum class State {
        Closed,
        OtherOpen,   ///< Minecraft is open, without Rekaclient
        ClientInside ///< Its window has our name
    };
    State getState();

    /// The launcher of Minecraft: it knows the account of the player, and it is the one that starts the game.
    bool isLauncherOpen();
    /// Asks it to close and waits: it reads its list of versions only when it opens. Returns false when it stays open.
    bool closeLauncher();
    /// Opens it, whichever way it was installed, or brings it to the front. Returns false when it is not on this computer.
    bool openLauncher();

    std::vector<HWND> launcherWindows(); ///< The visible ones
    bool hasLauncherStartedJava();       ///< The game that it starts, before it has a window
}

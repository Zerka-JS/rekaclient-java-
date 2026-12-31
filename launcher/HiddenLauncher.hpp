#pragma once

#include <map>
#include <mutex>
#include <string>
#include <thread>

#include <windows.h>

/// The launcher of Minecraft, open but invisible: it still signs the player in and starts the game, and Rekaclient presses its button.
/// Apart from the page of the Java version, nothing else is ever pressed: when it asks something, it has to be shown to the player.
class HiddenLauncher {
public:
    HiddenLauncher(); ///< Hides its windows as soon as they appear, from now on
    ~HiddenLauncher(); ///< Shows them again
    HiddenLauncher(const HiddenLauncher&) = delete;
    HiddenLauncher& operator=(const HiddenLauncher&) = delete;

    /// Presses the button to play, once our version is the one that is chosen beside it. False when this did not happen in time.
    bool press(const std::wstring& version);
    /// What was in its window the last time, to understand why the button was not found.
    [[nodiscard]] const std::wstring& description() const { return seen; }

    void show();  ///< The player has to see it
    void close(); ///< The game is open: it is not needed any more

private:
    struct Window {
        LONG_PTR style;
    };
    std::mutex mutex;
    std::map<HWND, Window> windows;
    std::wstring seen;
    std::jthread hider; ///< The last one: it uses the others

    void hide();
};

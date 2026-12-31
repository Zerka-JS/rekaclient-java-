#pragma once

#include <map>
#include <mutex>
#include <string>
#include <thread>

#include <windows.h>

#include "PlayButton.hpp"

/// The launcher of Minecraft, open but invisible: it still signs the player in and starts the game, and Rekaclient clicks on its button.
/// Apart from the page of the Java version, nothing else is ever clicked: when it asks something, it has to be shown to the player.
class HiddenLauncher {
public:
    HiddenLauncher(); ///< Hides its windows as soon as they appear, from now on
    ~HiddenLauncher(); ///< Shows them again
    HiddenLauncher(const HiddenLauncher&) = delete;
    HiddenLauncher& operator=(const HiddenLauncher&) = delete;

    /// Clicks on the button to play, once the version with this icon is the one that is chosen beside it. False when this did not happen in time.
    bool press(PlayButton::Color icon);
    /// After that: there is now another button, the one of a question.
    bool asksSomething();
    /// What was in its window the last time, to understand what happened.
    [[nodiscard]] const std::wstring& description() const { return seen; }

    void show();  ///< The player has to see it
    void close(); ///< The game is open: it is not needed any more

private:
    std::mutex mutex;
    std::map<HWND, LONG_PTR> windows; ///< With the style that they had
    std::wstring seen;
    PlayButton::Place pressed;
    std::jthread hider; ///< The last one: it uses the others

    void hide();
    void stopHiding();
};

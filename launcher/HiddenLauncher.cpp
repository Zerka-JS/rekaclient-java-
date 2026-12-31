#include "HiddenLauncher.hpp"

#include <algorithm>
#include <chrono>
#include <format>
#include <optional>
#include <vector>

#include "Game.hpp"

using namespace std::chrono_literals;
using Clock = std::chrono::steady_clock;

namespace {
    /// Its main one, and not the small one of the updates.
    HWND findWindow() {
        HWND best = nullptr;
        LONG size = 600 * 400;
        for (const HWND window : Game::launcherWindows()) {
            RECT place{};
            if (IsIconic(window) || !GetWindowRect(window, &place)) continue;
            if (const LONG area = (place.right - place.left) * (place.bottom - place.top); area > size) {
                size = area;
                best = window;
            }
        }
        return best;
    }

    /// Windows draws it for us, even though it is invisible.
    PlayButton::Picture look(const HWND window) {
        PlayButton::Picture picture;
        RECT place{};
        if (!GetWindowRect(window, &place) || place.right <= place.left || place.bottom <= place.top) return picture;
        const int width = place.right - place.left, height = place.bottom - place.top;
        BITMAPINFO info{};
        info.bmiHeader = {.biSize = sizeof(BITMAPINFOHEADER), .biWidth = width, .biHeight = -height, .biPlanes = 1, .biBitCount = 32, .biCompression = BI_RGB};
        const HDC screen = GetDC(nullptr), memory = CreateCompatibleDC(screen);
        void* pixels = nullptr;
        if (const HBITMAP bitmap = CreateDIBSection(screen, &info, DIB_RGB_COLORS, &pixels, nullptr, 0)) {
            const HGDIOBJ before = SelectObject(memory, bitmap);
            constexpr UINT renderFullContent = 2; // Without it, the page is black
            if (PrintWindow(window, memory, renderFullContent)) {
                GdiFlush();
                const auto* first = static_cast<const std::uint32_t*>(pixels);
                picture = {width, height, {first, first + static_cast<std::size_t>(width) * height}};
            }
            SelectObject(memory, before);
            DeleteObject(bitmap);
        }
        DeleteDC(memory);
        ReleaseDC(nullptr, screen);
        return picture;
    }

    /// The page is in a window inside the window. A message goes only there, and the mouse of the player does not move.
    void click(const HWND window, const int x, const int y) {
        HWND page = nullptr;
        EnumChildWindows(window, [](const HWND child, const LPARAM parameter) -> BOOL {
            wchar_t type[64]{};
            GetClassNameW(child, type, 64);
            if (wcscmp(type, L"Chrome_RenderWidgetHostHWND") != 0 || !IsWindowVisible(child)) return TRUE;
            *reinterpret_cast<HWND*>(parameter) = child;
            return FALSE;
        }, reinterpret_cast<LPARAM>(&page));
        if (page == nullptr) page = window;
        RECT place{};
        GetWindowRect(window, &place);
        POINT point{place.left + x, place.top + y};
        ScreenToClient(page, &point);
        const LPARAM position = MAKELPARAM(point.x, point.y);
        PostMessageW(page, WM_MOUSEMOVE, 0, position);
        std::this_thread::sleep_for(60ms);
        PostMessageW(page, WM_LBUTTONDOWN, MK_LBUTTON, position);
        std::this_thread::sleep_for(60ms);
        PostMessageW(page, WM_LBUTTONUP, 0, position);
    }

    bool isSame(const PlayButton::Place& a, const PlayButton::Place& b) { return std::abs(a.x() - b.x()) < 30 && std::abs(a.y() - b.y()) < 30; }

    std::wstring describe(const HWND window, const PlayButton::Picture& picture) {
        std::wstring text = std::format(L"window {}x{} at {} dpi", picture.width, picture.height, GetDpiForWindow(window));
        for (const auto& place : PlayButton::findButtons(picture)) text += std::format(L", button {},{} {},{}", place.left, place.top, place.right, place.bottom);
        for (const auto& [name, icon] : {std::pair{L"1.8.9", PlayButton::icon1_8_9}, std::pair{L"26.4.1", PlayButton::icon26_4_1}}) {
            int count = 0;
            for (int y = 0; y < picture.height; y++)
                for (int x = 0; x < picture.width; x++) count += picture.has(x, y, icon, 14);
            text += std::format(L", icon {}: {}", name, count);
        }
        return text;
    }
}

HiddenLauncher::HiddenLauncher()
    : hider([this](const std::stop_token& stop) {
          while (!stop.stop_requested()) {
              hide();
              std::this_thread::sleep_for(30ms);
          }
      }) {}

HiddenLauncher::~HiddenLauncher() { show(); }

void HiddenLauncher::hide() {
    const std::scoped_lock lock(mutex);
    for (const HWND window : Game::launcherWindows()) {
        if (windows.contains(window)) continue;
        const LONG_PTR style = GetWindowLongPtrW(window, GWL_EXSTYLE);
        SetWindowLongPtrW(window, GWL_EXSTYLE, style | WS_EX_LAYERED | WS_EX_TRANSPARENT); // The mouse goes through it
        SetLayeredWindowAttributes(window, 0, 0, LWA_ALPHA);
        SetWindowPos(window, HWND_TOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOACTIVATE | SWP_ASYNCWINDOWPOS); // A page that is covered stops drawing itself
        windows[window] = style;
    }
}

void HiddenLauncher::stopHiding() {
    hider.request_stop();
    if (hider.joinable()) hider.join();
}

namespace {
    void restore(const HWND window, const LONG_PTR style) {
        SetLayeredWindowAttributes(window, 0, 255, LWA_ALPHA);
        SetWindowLongPtrW(window, GWL_EXSTYLE, style & ~WS_EX_TOPMOST);
        if ((style & WS_EX_TOPMOST) == 0) SetWindowPos(window, HWND_NOTOPMOST, 0, 0, 0, 0, SWP_NOMOVE | SWP_NOSIZE | SWP_NOACTIVATE | SWP_ASYNCWINDOWPOS);
        RedrawWindow(window, nullptr, nullptr, RDW_INVALIDATE | RDW_FRAME | RDW_ALLCHILDREN);
    }
}

void HiddenLauncher::show() {
    stopHiding();
    const std::scoped_lock lock(mutex);
    for (const auto& [window, style] : windows) {
        if (!IsWindow(window)) continue;
        restore(window, style);
        if (IsWindowVisible(window)) SetForegroundWindow(window);
    }
    windows.clear();
}

void HiddenLauncher::close() {
    stopHiding();
    const std::scoped_lock lock(mutex);
    for (const auto& [window, style] : windows) PostMessageW(window, WM_CLOSE, 0, 0);
    const auto end = Clock::now() + 3s;
    while (Clock::now() < end && std::ranges::any_of(windows, [](const auto& each) { return IsWindow(each.first) != FALSE; })) std::this_thread::sleep_for(100ms);
    for (const auto& [window, style] : windows) { // The one that stays must not remain invisible, nor cover the game
        if (!IsWindow(window)) continue;
        if (IsWindowVisible(window)) ShowWindowAsync(window, SW_SHOWMINNOACTIVE);
        restore(window, style);
    }
    windows.clear();
}

bool HiddenLauncher::press(const PlayButton::Color icon) {
    constexpr auto patience = 60s, patienceOnceDrawn = 20s;
    const auto start = Clock::now();
    std::optional<Clock::time_point> isDrawn; ///< Since then, its page has a button or its menu
    std::optional<PlayButton::Place> last;
    int visits = 0;
    seen = L"no window";
    while (Clock::now() - start < patience && !(isDrawn && Clock::now() - *isDrawn > patienceOnceDrawn)) {
        std::this_thread::sleep_for(300ms);
        const HWND window = findWindow();
        if (window == nullptr) continue;
        const PlayButton::Picture picture = look(window);
        if (picture.pixels.empty()) continue;
        seen = describe(window, picture);
        const auto button = PlayButton::find(picture, icon);
        if (button && last && isSame(*button, *last)) { // It appears slowly: the same twice, and it is ready
            click(window, button->x(), button->y());
            pressed = *button;
            return true;
        }
        last = button;
        if (button) continue;
        if (!isDrawn && !PlayButton::findButtons(picture).empty()) isDrawn = Clock::now();
        if (visits < 3 && Clock::now() - start > 6s + visits * 5s && picture.width > 0) {
            // It may open on the page of another game: the one of Java is the third of the menu, at the left
            const int dpi = static_cast<int>(GetDpiForWindow(window));
            click(window, MulDiv(97, dpi, 96), MulDiv(203, dpi, 96));
            visits++;
        }
    }
    return false;
}

bool HiddenLauncher::asksSomething() {
    const HWND window = findWindow();
    if (window == nullptr) return false;
    const PlayButton::Picture picture = look(window);
    if (picture.pixels.empty()) return false;
    const bool asks = std::ranges::any_of(PlayButton::findButtons(picture), [&](const PlayButton::Place& each) { return !isSame(each, pressed); });
    if (asks) seen = describe(window, picture);
    return asks;
}

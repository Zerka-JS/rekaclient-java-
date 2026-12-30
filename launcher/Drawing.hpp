#pragma once

#include <windows.h>

#include <cosmetics/Image.hpp>

/// The look of the launcher.
namespace Drawing {
    constexpr COLORREF background = RGB(15, 14, 18);
    constexpr COLORREF text = RGB(255, 255, 255);
    constexpr COLORREF faintText = RGB(160, 152, 178);

    /// Must exist for as long as something is drawn.
    class Library {
    public:
        Library();
        ~Library();
        Library(const Library&) = delete;
        Library& operator=(const Library&) = delete;

    private:
        ULONG_PTR token = 0;
    };

    /// A picture in memory. What is drawn there is shown in one go: this way nothing blinks.
    class Canvas {
    public:
        Canvas(HDC like, int width, int height);
        ~Canvas();
        Canvas(const Canvas&) = delete;
        Canvas& operator=(const Canvas&) = delete;

        HDC dc = nullptr;
        RECT area{};

    private:
        HBITMAP picture = nullptr;
        HGDIOBJ previous = nullptr;
    };

    struct ButtonState {
        bool hovered;
        bool pressed;
        bool disabled;
        bool focused; ///< And the player uses the keyboard
        bool chosen;
        float glow = 0; ///< From 0 to 1: how far the cursor has lit it
    };

    enum class Icon { None, Home, Hanger, Shirt, Bolt, Gear, Folder, Code, Dice, Cross, Play, Download, Plus };

    struct Fonts {
        HFONT title, heading, button, text, details;
    };

    constexpr int themeCount = 6; ///< Purple, blue, red, green, pink and orange
    void useTheme(int theme);

    /// Any picture that Windows can open. Empty when it cannot.
    Cosmetics::Image load(const wchar_t* file);

    /// Everything below draws on the whole area of the canvas, unless a place is given. The sizes are the ones of a screen at 100 %.
    void fill(const Canvas& canvas, const RECT& area, COLORREF color, int opacity = 255, float radius = 0);
    void fade(const Canvas& canvas, const RECT& area, COLORREF color, int opacityAtTop, int opacityAtBottom);
    /// Keeps the proportions, in the middle of the area. Smooth, or with square pixels.
    void picture(const Canvas& canvas, const RECT& area, const Cosmetics::Image& image, bool isPixelArt = false);
    void write(const Canvas& canvas, const wchar_t* text, RECT area, HFONT font, COLORREF color, UINT format);

    void logo(const Canvas& canvas, float x, float y, float size);
    void navigation(const Canvas& canvas, Icon icon, const wchar_t* label, HFONT font, const ButtonState& state, int dpi);
    /// A key of the keyboard, with its name.
    void key(const Canvas& canvas, const wchar_t* label, bool isWaiting, HFONT font, const ButtonState& state, int dpi);
    void playButton(const Canvas& canvas, const wchar_t* label, HFONT font, const ButtonState& state, int dpi);
    void button(const Canvas& canvas, Icon icon, const wchar_t* label, HFONT font, const ButtonState& state, int dpi);
    /// One of the versions of Minecraft: the chosen one is lit.
    void version(const Canvas& canvas, const wchar_t* label, HFONT font, const ButtonState& state, int dpi);
    /// The progress goes from 0 to 1, and fills the button.
    void updateButton(const Canvas& canvas, const wchar_t* label, float progress, HFONT font, const ButtonState& state, int dpi);
    void category(const Canvas& canvas, const wchar_t* label, bool isUsed, HFONT font, const ButtonState& state, int dpi);
    void card(const Canvas& canvas, const Cosmetics::Image* image, const wchar_t* label, const wchar_t* above, const Fonts& fonts, const ButtonState& state, int dpi);
    /// A place for an outfit. Without a picture, a cross says that something can be put there.
    void outfit(const Canvas& canvas, const Cosmetics::Image* image, const wchar_t* label, const Fonts& fonts, const ButtonState& state, int dpi);
    void option(const Canvas& canvas, const wchar_t* title, const wchar_t* details, const Fonts& fonts, bool hasSwitch, const ButtonState& state, int dpi);
    /// The position goes from 0 to 1.
    void slider(const Canvas& canvas, const wchar_t* title, const wchar_t* value, float position, const Fonts& fonts, const ButtonState& state, int dpi);
    constexpr int sliderMargin = 14; ///< On both sides of the line
    void scrollBar(const Canvas& canvas, const RECT& track, const RECT& thumb, bool isHeld);
}

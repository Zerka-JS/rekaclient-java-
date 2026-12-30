#include "Drawing.hpp"

#include <algorithm>
#include <array>
#include <cmath>
#include <memory>
#include <vector>

#include <objidl.h> // gdiplus.h needs it
#include <gdiplus.h>

namespace {
    using Gdiplus::Color;
    using Gdiplus::PointF;
    using Gdiplus::RectF;

    const Color white(255, 255, 255);
    // The ones of the theme: see Drawing::useTheme()
    Color light(168, 116, 255);
    Color accent(124, 77, 255);
    Color dark(84, 44, 184);
    const Color cardColor(27, 25, 34);
    const Color cardHovered(38, 34, 50);
    Color cardChosen(44, 32, 78);
    const Color off(74, 68, 88);
    const Color green(47, 191, 113);
    const Color greenDark(28, 143, 82);

    Color lit(const Color& from, const Color& to, const float glow) {
        const auto mix = [glow](const BYTE a, const BYTE b) { return static_cast<BYTE>(static_cast<float>(a) + (static_cast<float>(b) - static_cast<float>(a)) * glow); };
        return {mix(from.GetA(), to.GetA()), mix(from.GetR(), to.GetR()), mix(from.GetG(), to.GetG()), mix(from.GetB(), to.GetB())};
    }

    class Painter : public Gdiplus::Graphics {
    public:
        explicit Painter(const Drawing::Canvas& canvas) : Graphics(canvas.dc) {
            SetSmoothingMode(Gdiplus::SmoothingModeAntiAlias);
            SetPixelOffsetMode(Gdiplus::PixelOffsetModeHighQuality);
        }
    };

    Color toColor(const COLORREF color, const int opacity) {
        return {static_cast<BYTE>(opacity), GetRValue(color), GetGValue(color), GetBValue(color)};
    }

    RectF toRect(const RECT& area) {
        return {static_cast<float>(area.left), static_cast<float>(area.top), static_cast<float>(area.right - area.left), static_cast<float>(area.bottom - area.top)};
    }

    void roundedRectangle(Gdiplus::GraphicsPath& path, const RectF& area, const float radius) {
        const float size = std::min({2 * radius, area.Width, area.Height});
        if (size <= 0) {
            path.AddRectangle(area);
            return;
        }
        path.AddArc(area.X, area.Y, size, size, 180, 90);
        path.AddArc(area.GetRight() - size, area.Y, size, size, 270, 90);
        path.AddArc(area.GetRight() - size, area.GetBottom() - size, size, size, 0, 90);
        path.AddArc(area.X, area.GetBottom() - size, size, size, 90, 90);
        path.CloseFigure();
    }

    void fillRounded(Gdiplus::Graphics& graphics, const RectF& area, const float radius, const Gdiplus::Brush& brush) {
        Gdiplus::GraphicsPath path;
        roundedRectangle(path, area, radius);
        graphics.FillPath(&brush, &path);
    }

    void outline(Gdiplus::Graphics& graphics, RectF area, const float radius, const Color& color, const float thickness) {
        area.Inflate(-thickness / 2, -thickness / 2);
        Gdiplus::GraphicsPath path;
        roundedRectangle(path, area, radius);
        const Gdiplus::Pen pen(color, thickness);
        graphics.DrawPath(&pen, &path);
    }

    /// The icons are drawn on a grid of 24 by 24.
    void drawIcon(Gdiplus::Graphics& graphics, const Drawing::Icon icon, const PointF& corner, const float size, const Color& color) {
        const float scale = size / 24;
        const auto at = [&](const float x, const float y) { return PointF(corner.X + x * scale, corner.Y + y * scale); };
        Gdiplus::Pen pen(color, 2 * scale);
        pen.SetLineJoin(Gdiplus::LineJoinRound);
        pen.SetStartCap(Gdiplus::LineCapRound);
        pen.SetEndCap(Gdiplus::LineCapRound);
        const Gdiplus::SolidBrush brush(color);
        const auto lines = [&](const std::vector<PointF>& points, const bool isClosed = false) {
            if (isClosed) graphics.DrawPolygon(&pen, points.data(), static_cast<INT>(points.size()));
            else graphics.DrawLines(&pen, points.data(), static_cast<INT>(points.size()));
        };
        const auto dot = [&](const float x, const float y, const float radius) {
            const PointF place = at(x - radius, y - radius);
            graphics.FillEllipse(&brush, place.X, place.Y, 2 * radius * scale, 2 * radius * scale);
        };

        using enum Drawing::Icon;
        switch (icon) {
            case None: break;
            case Home:
                lines({at(3, 11), at(12, 3.5f), at(21, 11)});
                lines({at(5.5f, 10), at(5.5f, 20.5f), at(18.5f, 20.5f), at(18.5f, 10)});
                lines({at(10, 20), at(10, 14.5f), at(14, 14.5f), at(14, 20)});
                break;
            case Hanger: { // A coat hanger
                const PointF hook = at(9.3f, 3);
                graphics.DrawArc(&pen, hook.X, hook.Y, 5.4f * scale, 5.4f * scale, 180, 250);
                lines({at(12.6f, 8.4f), at(12, 11), at(21, 17), at(20, 19.5f), at(4, 19.5f), at(3, 17), at(12, 11)});
                break;
            }
            case Shirt: lines({at(8, 3.5f), at(2.5f, 7), at(5, 12), at(7, 11), at(7, 20.5f), at(17, 20.5f), at(17, 11), at(19, 12), at(21.5f, 7), at(16, 3.5f), at(12, 6.5f)}, true); break;
            case Plus: lines({at(12, 4), at(12, 20)}); lines({at(4, 12), at(20, 12)}); break;
            case Bolt: lines({at(13.5f, 2.5f), at(4.5f, 13.5f), at(11, 13.5f), at(9.5f, 21.5f), at(19, 10), at(12.5f, 10)}, true); break;
            case Gear: {
                std::vector<PointF> points;
                for (int i = 0; i < 32; i++) {
                    const float angle = (static_cast<float>(i) - 0.5f) * 3.14159265f / 16;
                    const float radius = i % 4 < 2 ? 9.8f : 7.4f;
                    points.push_back(at(12 + std::sin(angle) * radius, 12 - std::cos(angle) * radius));
                }
                lines(points, true);
                const PointF hole = at(8.8f, 8.8f);
                graphics.DrawEllipse(&pen, hole.X, hole.Y, 6.4f * scale, 6.4f * scale);
                break;
            }
            case Folder: lines({at(3, 6), at(3, 19), at(21, 19), at(21, 8), at(12, 8), at(10, 5), at(3, 5), at(3, 6)}); break;
            case Code:
                lines({at(8, 6), at(2.5f, 12), at(8, 18)});
                lines({at(16, 6), at(21.5f, 12), at(16, 18)});
                lines({at(13.6f, 4.5f), at(10.4f, 19.5f)});
                break;
            case Dice:
                lines({at(4, 4), at(20, 4), at(20, 20), at(4, 20)}, true);
                for (const auto& [x, y] : {std::pair(8.4f, 8.4f), std::pair(15.6f, 8.4f), std::pair(12.f, 12.f), std::pair(8.4f, 15.6f), std::pair(15.6f, 15.6f)}) dot(x, y, 1.5f);
                break;
            case Cross:
                lines({at(6, 6), at(18, 18)});
                lines({at(18, 6), at(6, 18)});
                break;
            case Download:
                lines({at(12, 3), at(12, 15)});
                lines({at(6.5f, 10), at(12, 15.5f), at(17.5f, 10)});
                lines({at(4, 20), at(20, 20)});
                break;
            case Play: {
                const std::array points{at(7, 4), at(20, 12), at(7, 20)};
                graphics.FillPolygon(&brush, points.data(), static_cast<INT>(points.size()));
                break;
            }
        }
    }

    /// The "R", drawn on a grid of 100 by 100.
    template <size_t count>
    void logoPart(Gdiplus::Graphics& graphics, const std::array<PointF, count>& points, const Color& color, const PointF& position, const float scale) {
        std::array<PointF, count> placed = points;
        for (PointF& point : placed) point = {position.X + point.X * scale, position.Y + point.Y * scale};
        const Gdiplus::SolidBrush brush(color);
        graphics.FillPolygon(&brush, placed.data(), static_cast<INT>(count));
    }

    float scaledBy(const int dpi, const float size) { return size * static_cast<float>(dpi) / USER_DEFAULT_SCREEN_DPI; }
}

void Drawing::useTheme(const int theme) {
    struct Colors {
        COLORREF light, accent, dark, chosen;
    };
    static constexpr std::array<Colors, themeCount> themes{{
        {RGB(168, 116, 255), RGB(124, 77, 255), RGB(84, 44, 184), RGB(44, 32, 78)},  // Purple
        {RGB(96, 178, 255), RGB(38, 132, 255), RGB(18, 78, 178), RGB(22, 42, 78)},   // Blue
        {RGB(255, 118, 128), RGB(236, 58, 76), RGB(158, 26, 44), RGB(74, 26, 36)},   // Red
        {RGB(104, 226, 150), RGB(34, 178, 98), RGB(18, 112, 62), RGB(22, 58, 40)},   // Green
        {RGB(255, 142, 206), RGB(240, 78, 164), RGB(166, 38, 108), RGB(76, 28, 56)}, // Pink
        {RGB(255, 180, 92), RGB(246, 134, 28), RGB(172, 82, 12), RGB(74, 46, 20)},   // Orange
    }};
    const Colors& colors = themes[static_cast<size_t>(std::clamp(theme, 0, themeCount - 1))];
    light = toColor(colors.light, 255);
    accent = toColor(colors.accent, 255);
    dark = toColor(colors.dark, 255);
    cardChosen = toColor(colors.chosen, 255);
}

Cosmetics::Image Drawing::load(const wchar_t* file) {
    const std::unique_ptr<Gdiplus::Bitmap> bitmap(Gdiplus::Bitmap::FromFile(file));
    if (!bitmap || bitmap->GetLastStatus() != Gdiplus::Ok) return {};
    const int width = static_cast<int>(bitmap->GetWidth()), height = static_cast<int>(bitmap->GetHeight());
    if (width <= 0 || height <= 0 || width > 8192 || height > 8192) return {};
    Gdiplus::BitmapData data{};
    const Gdiplus::Rect whole(0, 0, width, height);
    if (bitmap->LockBits(&whole, Gdiplus::ImageLockModeRead, PixelFormat32bppARGB, &data) != Gdiplus::Ok) return {};
    Cosmetics::Image image(width, height);
    for (int y = 0; y < height; y++) {
        const auto* line = static_cast<const BYTE*>(data.Scan0) + static_cast<ptrdiff_t>(y) * data.Stride;
        for (int x = 0; x < width; x++) image.pixels[static_cast<size_t>(y) * static_cast<size_t>(width) + static_cast<size_t>(x)] = {line[4 * x + 2], line[4 * x + 1], line[4 * x], line[4 * x + 3]};
    }
    bitmap->UnlockBits(&data);
    return image;
}

Drawing::Library::Library() {
    const Gdiplus::GdiplusStartupInput input;
    Gdiplus::GdiplusStartup(&token, &input, nullptr);
}

Drawing::Library::~Library() { Gdiplus::GdiplusShutdown(token); }

Drawing::Canvas::Canvas(const HDC like, const int width, const int height) : dc(CreateCompatibleDC(like)), area{0, 0, width, height} {
    picture = CreateCompatibleBitmap(like, std::max(width, 1), std::max(height, 1));
    previous = SelectObject(dc, picture);
}

Drawing::Canvas::~Canvas() {
    SelectObject(dc, previous);
    DeleteObject(picture);
    DeleteDC(dc);
}

void Drawing::fill(const Canvas& canvas, const RECT& area, const COLORREF color, const int opacity, const float radius) {
    Painter graphics(canvas);
    fillRounded(graphics, toRect(area), radius, Gdiplus::SolidBrush(toColor(color, opacity)));
}

void Drawing::fade(const Canvas& canvas, const RECT& area, const COLORREF color, const int opacityAtTop, const int opacityAtBottom) {
    Painter graphics(canvas);
    RectF place = toRect(area);
    // One pixel more on each side: GDI+ starts again from the first color at the edge
    const Gdiplus::LinearGradientBrush brush(PointF(0, place.Y - 1), PointF(0, place.GetBottom() + 1), toColor(color, opacityAtTop), toColor(color, opacityAtBottom));
    graphics.FillRectangle(&brush, place);
}

void Drawing::picture(const Canvas& canvas, const RECT& area, const Cosmetics::Image& image, const bool isPixelArt) {
    if (image.width == 0 || image.height == 0) return;
    std::vector<BYTE> pixels(image.pixels.size() * 4);
    for (size_t i = 0; i < image.pixels.size(); i++) {
        const Cosmetics::Rgba color = image.pixels[i];
        pixels[i * 4] = color.b;
        pixels[i * 4 + 1] = color.g;
        pixels[i * 4 + 2] = color.r;
        pixels[i * 4 + 3] = color.a;
    }
    Gdiplus::Bitmap bitmap(image.width, image.height, image.width * 4, PixelFormat32bppARGB, pixels.data());

    Painter graphics(canvas);
    graphics.SetInterpolationMode(isPixelArt ? Gdiplus::InterpolationModeNearestNeighbor : Gdiplus::InterpolationModeHighQualityBicubic);
    const RectF place = toRect(area);
    const float scale = std::min(place.Width / static_cast<float>(image.width), place.Height / static_cast<float>(image.height));
    const float width = static_cast<float>(image.width) * scale;
    const float height = static_cast<float>(image.height) * scale;
    graphics.DrawImage(&bitmap, RectF(place.X + (place.Width - width) / 2, place.Y + (place.Height - height) / 2, width, height), 0, 0,
                       static_cast<float>(image.width), static_cast<float>(image.height), Gdiplus::UnitPixel);
}

void Drawing::write(const Canvas& canvas, const wchar_t* text, RECT area, const HFONT font, const COLORREF color, const UINT format) {
    const HGDIOBJ previous = SelectObject(canvas.dc, font);
    SetBkMode(canvas.dc, TRANSPARENT);
    SetTextColor(canvas.dc, color);
    DrawTextW(canvas.dc, text, -1, &area, format | DT_NOPREFIX);
    SelectObject(canvas.dc, previous);
}

void Drawing::logo(const Canvas& canvas, const float x, const float y, const float size) {
    Painter graphics(canvas);
    const float scale = size / 100;
    static const std::array stem{PointF(18, 10), PointF(36, 10), PointF(36, 90), PointF(18, 90)};
    static const std::array bowl{PointF(42, 10), PointF(66, 10), PointF(82, 26), PointF(82, 42), PointF(66, 58), PointF(42, 58),
                                 PointF(42, 42), PointF(59, 42), PointF(65, 36), PointF(65, 32), PointF(59, 26), PointF(42, 26)};
    static const std::array leg{PointF(45, 63), PointF(64, 63), PointF(84, 90), PointF(63, 90)};
    logoPart(graphics, stem, accent, {x, y}, scale);
    logoPart(graphics, bowl, light, {x, y}, scale);
    logoPart(graphics, leg, accent, {x, y}, scale);
}

void Drawing::navigation(const Canvas& canvas, const Icon icon, const wchar_t* label, const HFONT font, const ButtonState& state, const int dpi) {
    {
        Painter graphics(canvas);
        const RectF area = toRect(canvas.area);
        const float radius = scaledBy(dpi, 10);
        if (state.chosen) {
            const Gdiplus::LinearGradientBrush brush(PointF(-1, 0), PointF(area.Width + 1, area.Height), accent, dark);
            fillRounded(graphics, area, radius, brush);
        } else if (state.glow > 0) fillRounded(graphics, area, radius, Gdiplus::SolidBrush(Color(static_cast<BYTE>(255 * state.glow), cardHovered.GetR(), cardHovered.GetG(), cardHovered.GetB())));
        const float size = scaledBy(dpi, 20);
        drawIcon(graphics, icon, {scaledBy(dpi, 13), (area.Height - size) / 2}, size, state.chosen ? white : lit(Color(150, 142, 166), white, state.glow));
        if (state.focused) outline(graphics, area, radius, white, scaledBy(dpi, 2));
    }
    RECT place = canvas.area;
    place.left += static_cast<LONG>(scaledBy(dpi, 46));
    write(canvas, label, place, font, state.chosen || state.hovered ? text : faintText, DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
}

void Drawing::key(const Canvas& canvas, const wchar_t* label, const bool isWaiting, const HFONT font, const ButtonState& state, const int dpi) {
    {
        Painter graphics(canvas);
        RectF area = toRect(canvas.area);
        const float radius = scaledBy(dpi, 9), edge = scaledBy(dpi, 4);
        fillRounded(graphics, area, radius, Gdiplus::SolidBrush(isWaiting ? dark : Color(16, 15, 20)));
        area.Height -= edge;
        fillRounded(graphics, area, radius, Gdiplus::SolidBrush(isWaiting ? accent : lit(Color(44, 40, 56), Color(58, 52, 76), state.glow)));
        if (state.focused) outline(graphics, toRect(canvas.area), radius, white, scaledBy(dpi, 2));
    }
    RECT place = canvas.area;
    place.bottom -= static_cast<LONG>(scaledBy(dpi, 4));
    InflateRect(&place, -static_cast<LONG>(scaledBy(dpi, 5)), 0);
    write(canvas, label, place, font, text, DT_CENTER | DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
}

void Drawing::playButton(const Canvas& canvas, const wchar_t* label, const HFONT font, const ButtonState& state, const int dpi) {
    const float radius = scaledBy(dpi, 10);
    {
        Painter graphics(canvas);
        RectF area = toRect(canvas.area);
        const float edge = scaledBy(dpi, 4); // The button has a thickness, which disappears when it is pressed
        if (state.disabled) {
            fillRounded(graphics, area, radius, Gdiplus::SolidBrush(Color(225, 38, 34, 50)));
        } else {
            fillRounded(graphics, area, radius, Gdiplus::SolidBrush(greenDark));
            RectF face = area;
            face.Height -= edge;
            if (state.pressed) face.Y += edge / 2;
            const Color top = lit(Color(64, 210, 130), Color(96, 236, 160), state.glow);
            const Gdiplus::LinearGradientBrush brush(PointF(0, face.Y - 1), PointF(0, face.GetBottom() + 1), top, lit(green, Color(60, 208, 130), state.glow));
            fillRounded(graphics, face, radius, brush);
        }
        if (state.focused) outline(graphics, area, radius, white, scaledBy(dpi, 2));
    }
    RECT place = canvas.area;
    if (!state.disabled) place.bottom -= static_cast<LONG>(scaledBy(dpi, 4));
    write(canvas, label, place, font, state.disabled ? faintText : text, DT_CENTER | DT_SINGLELINE | DT_VCENTER);
}

void Drawing::button(const Canvas& canvas, const Icon icon, const wchar_t* label, const HFONT font, const ButtonState& state, const int dpi) {
    {
        Painter graphics(canvas);
        const RectF area = toRect(canvas.area);
        const float radius = scaledBy(dpi, 8);
        fillRounded(graphics, area, radius, Gdiplus::SolidBrush(state.pressed ? cardChosen : lit(cardColor, cardHovered, state.glow)));
        const float size = scaledBy(dpi, 16);
        drawIcon(graphics, icon, {scaledBy(dpi, 12), (area.Height - size) / 2}, size, light);
        if (state.focused) outline(graphics, area, radius, white, scaledBy(dpi, 2));
    }
    RECT place = canvas.area;
    place.left += static_cast<LONG>(scaledBy(dpi, 36));
    write(canvas, label, place, font, text, DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
}

void Drawing::version(const Canvas& canvas, const wchar_t* label, const HFONT font, const ButtonState& state, const int dpi) {
    {
        Painter graphics(canvas);
        const RectF area = toRect(canvas.area);
        const float radius = area.Height / 2;
        const Color color = state.chosen ? cardChosen : state.disabled ? Color(24, 22, 32) : lit(cardColor, cardHovered, state.glow);
        fillRounded(graphics, area, radius, Gdiplus::SolidBrush(Color(225, color.GetR(), color.GetG(), color.GetB())));
        if (state.chosen) outline(graphics, area, radius, light, scaledBy(dpi, 2));
        if (state.focused) outline(graphics, area, radius, white, scaledBy(dpi, 2));
    }
    write(canvas, label, canvas.area, font, state.disabled || !(state.chosen || state.hovered) ? faintText : text, DT_CENTER | DT_SINGLELINE | DT_VCENTER);
}

void Drawing::updateButton(const Canvas& canvas, const wchar_t* label, const float progress, const HFONT font, const ButtonState& state, const int dpi) {
    const float size = state.disabled ? 0 : scaledBy(dpi, 16), gap = state.disabled ? 0 : scaledBy(dpi, 9);
    RECT place = canvas.area;
    {
        Painter graphics(canvas);
        const RectF area = toRect(canvas.area);
        const float radius = area.Height / 2;
        fillRounded(graphics, area, radius, Gdiplus::SolidBrush(state.disabled ? cardHovered : state.pressed ? dark : lit(accent, light, state.glow)));
        if (progress > 0) { // Drawn through its own shape, so that the end stays round
            Gdiplus::GraphicsPath path;
            roundedRectangle(path, area, radius);
            graphics.SetClip(RectF(0, 0, area.Width * std::min(progress, 1.f), area.Height));
            const Gdiplus::SolidBrush brush(accent);
            graphics.FillPath(&brush, &path);
            graphics.ResetClip();
        }
        // The icon and the text are in the middle together
        RectF text;
        const Gdiplus::Font measured(canvas.dc, font);
        graphics.MeasureString(label, -1, &measured, PointF(0, 0), Gdiplus::StringFormat::GenericTypographic(), &text);
        const float left = std::max((area.Width - text.Width - size - gap) / 2, 0.f);
        if (size > 0) drawIcon(graphics, Icon::Download, {left, (area.Height - size) / 2}, size, white);
        if (state.focused) outline(graphics, area, radius, white, scaledBy(dpi, 2));
        place.left = static_cast<LONG>(size + gap);
    }
    write(canvas, label, place, font, text, DT_CENTER | DT_SINGLELINE | DT_VCENTER);
}

void Drawing::category(const Canvas& canvas, const wchar_t* label, const bool isUsed, const HFONT font, const ButtonState& state, const int dpi) {
    {
        Painter graphics(canvas);
        const RectF area = toRect(canvas.area);
        const float radius = scaledBy(dpi, 8);
        if (state.chosen || state.glow > 0) fillRounded(graphics, area, radius, Gdiplus::SolidBrush(state.chosen ? cardChosen : Color(static_cast<BYTE>(255 * state.glow), cardHovered.GetR(), cardHovered.GetG(), cardHovered.GetB())));
        if (state.chosen) fillRounded(graphics, {0, area.Height / 4, scaledBy(dpi, 3), area.Height / 2}, scaledBy(dpi, 2), Gdiplus::SolidBrush(light));
        if (isUsed) {
            const float size = scaledBy(dpi, 7);
            const Gdiplus::SolidBrush brush(green);
            graphics.FillEllipse(&brush, area.Width - scaledBy(dpi, 12) - size, (area.Height - size) / 2, size, size);
        }
        if (state.focused) outline(graphics, area, radius, white, scaledBy(dpi, 2));
    }
    RECT place = canvas.area;
    place.left += static_cast<LONG>(scaledBy(dpi, 14));
    if (isUsed) place.right -= static_cast<LONG>(scaledBy(dpi, 21)); // The dot
    write(canvas, label, place, font, state.chosen || state.hovered ? text : faintText, DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
}

void Drawing::card(const Canvas& canvas, const Cosmetics::Image* image, const wchar_t* label, const wchar_t* above, const Fonts& fonts, const ButtonState& state, const int dpi) {
    const auto scaled = [dpi](const float size) { return static_cast<LONG>(scaledBy(dpi, size)); };
    const RECT& area = canvas.area;
    {
        Painter graphics(canvas);
        const RectF place = toRect(area);
        const float radius = scaledBy(dpi, 10);
        const Color color = state.chosen ? cardChosen : lit(cardColor, cardHovered, state.glow);
        fillRounded(graphics, place, radius, Gdiplus::SolidBrush(Color(238, color.GetR(), color.GetG(), color.GetB())));
        if (state.chosen) outline(graphics, place, radius, light, scaledBy(dpi, 2));
        if (state.focused) outline(graphics, place, radius, white, scaledBy(dpi, 2));
        if (image == nullptr) {
            const float size = scaledBy(dpi, 30);
            const float top = above ? scaledBy(dpi, 22) : 0;
            drawIcon(graphics, Icon::Cross, {(place.Width - size) / 2, top + (place.Height - top - scaledBy(dpi, 28) - size) / 2}, size, off);
        }
    }
    if (image) picture(canvas, {scaled(8), scaled(above ? 26 : 8), area.right - scaled(8), area.bottom - scaled(30)}, *image);
    if (above) write(canvas, above, {scaled(10), scaled(7), area.right - scaled(8), scaled(25)}, fonts.details, faintText, DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
    write(canvas, label, {scaled(6), area.bottom - scaled(28), area.right - scaled(6), area.bottom - scaled(5)}, above ? fonts.text : fonts.details, text,
          DT_CENTER | DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
}

void Drawing::outfit(const Canvas& canvas, const Cosmetics::Image* image, const wchar_t* label, const Fonts& fonts, const ButtonState& state, const int dpi) {
    const auto scaled = [dpi](const float size) { return static_cast<LONG>(scaledBy(dpi, size)); };
    {
        Painter graphics(canvas);
        const RectF place = toRect(canvas.area);
        const float radius = scaledBy(dpi, 10);
        fillRounded(graphics, place, radius, Gdiplus::SolidBrush(state.chosen ? cardChosen : lit(cardColor, cardHovered, state.glow)));
        if (state.chosen) outline(graphics, place, radius, light, scaledBy(dpi, 2));
        if (state.focused) outline(graphics, place, radius, white, scaledBy(dpi, 2));
        const float size = scaledBy(dpi, 24);
        if (!image) drawIcon(graphics, Icon::Plus, {(place.Width - size) / 2, (place.Height - size) / 2 - scaledBy(dpi, 8)}, size, off);
    }
    if (image) picture(canvas, {scaled(4), scaled(5), canvas.area.right - scaled(4), canvas.area.bottom - scaled(23)}, *image);
    write(canvas, label, {scaled(5), canvas.area.bottom - scaled(24), canvas.area.right - scaled(5), canvas.area.bottom - scaled(4)}, fonts.details, image ? text : faintText,
          DT_CENTER | DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
}

void Drawing::option(const Canvas& canvas, const wchar_t* title, const wchar_t* details, const Fonts& fonts, const bool hasSwitch, const ButtonState& state, const int dpi) {
    const auto scaled = [dpi](const float size) { return static_cast<LONG>(scaledBy(dpi, size)); };
    const LONG margin = scaled(14);
    LONG right = canvas.area.right - margin;
    {
        Painter graphics(canvas);
        const RectF area = toRect(canvas.area);
        const float radius = scaledBy(dpi, 10);
        fillRounded(graphics, area, radius, Gdiplus::SolidBrush(lit(cardColor, cardHovered, state.glow)));
        if (hasSwitch) {
            const RectF track(area.Width - scaledBy(dpi, 38) - static_cast<float>(margin), (area.Height - scaledBy(dpi, 21)) / 2, scaledBy(dpi, 38), scaledBy(dpi, 21));
            fillRounded(graphics, track, track.Height / 2, Gdiplus::SolidBrush(state.chosen ? green : off));
            const float gap = track.Height / 8;
            const float knob = track.Height - 2 * gap;
            const Gdiplus::SolidBrush brush(white);
            graphics.FillEllipse(&brush, state.chosen ? track.GetRight() - gap - knob : track.X + gap, track.Y + gap, knob, knob);
            right = static_cast<LONG>(track.X) - scaled(10);
        }
        if (state.focused) outline(graphics, area, radius, white, scaledBy(dpi, 2));
    }
    const LONG height = canvas.area.bottom;
    write(canvas, title, {margin, height / 2 - scaled(24), right, height / 2 - scaled(3)}, fonts.text, text, DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
    write(canvas, details, {margin, height / 2 - scaled(2), right, height - scaled(3)}, fonts.details, faintText, DT_WORDBREAK | DT_END_ELLIPSIS | DT_EDITCONTROL);
}

void Drawing::slider(const Canvas& canvas, const wchar_t* title, const wchar_t* value, const float position, const Fonts& fonts, const ButtonState& state, const int dpi) {
    const auto scaled = [dpi](const float size) { return static_cast<LONG>(scaledBy(dpi, size)); };
    const LONG margin = scaled(sliderMargin);
    {
        Painter graphics(canvas);
        const RectF area = toRect(canvas.area);
        fillRounded(graphics, area, scaledBy(dpi, 10), Gdiplus::SolidBrush(lit(cardColor, cardHovered, state.pressed ? 1 : state.glow)));
        const float thickness = scaledBy(dpi, 5), knob = scaledBy(dpi, 14);
        const RectF line(static_cast<float>(margin), area.Height - scaledBy(dpi, 16), area.Width - 2 * static_cast<float>(margin), thickness);
        const float middle = line.X + line.Width * position;
        fillRounded(graphics, line, thickness / 2, Gdiplus::SolidBrush(off));
        if (position > 0.02f) fillRounded(graphics, {line.X, line.Y, line.Width * position, thickness}, thickness / 2, Gdiplus::SolidBrush(accent));
        const Gdiplus::SolidBrush brush(white);
        graphics.FillEllipse(&brush, middle - knob / 2, line.Y + thickness / 2 - knob / 2, knob, knob);
        if (state.focused) outline(graphics, area, scaledBy(dpi, 10), white, scaledBy(dpi, 2));
    }
    const RECT top{margin, scaled(7), canvas.area.right - margin, scaled(27)};
    write(canvas, title, top, fonts.text, text, DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
    write(canvas, value, top, fonts.text, faintText, DT_SINGLELINE | DT_VCENTER | DT_RIGHT);
}

void Drawing::scrollBar(const Canvas& canvas, const RECT& track, const RECT& thumb, const bool isHeld) {
    Painter graphics(canvas);
    const RectF place = toRect(track);
    fillRounded(graphics, place, place.Width / 2, Gdiplus::SolidBrush(cardColor));
    fillRounded(graphics, toRect(thumb), place.Width / 2, Gdiplus::SolidBrush(isHeld ? light : off));
}

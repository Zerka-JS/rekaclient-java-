#pragma once

#include <algorithm>
#include <cstdint>
#include <cstdlib>
#include <optional>
#include <vector>

/// Finds the button to play in a picture of the window of the launcher of Minecraft, whose page does not describe itself to the other programs.
namespace PlayButton {
    struct Color {
        int red, green, blue;
    };
    constexpr Color button{60, 133, 38};
    /// Of our icons, which the launcher shows at the left of the button for the version that is chosen: they tell which one it is.
    constexpr Color icon1_8_9{124, 77, 255}, icon26_4_1{64, 110, 255};

    struct Picture {
        int width = 0, height = 0;
        std::vector<std::uint32_t> pixels; ///< 0xRRGGBB, line by line
        [[nodiscard]] bool has(const int x, const int y, const Color color, const int tolerance) const {
            const std::uint32_t pixel = pixels[static_cast<std::size_t>(y) * width + x];
            return std::abs(static_cast<int>(pixel >> 16 & 255) - color.red) <= tolerance && std::abs(static_cast<int>(pixel >> 8 & 255) - color.green) <= tolerance
                && std::abs(static_cast<int>(pixel & 255) - color.blue) <= tolerance;
        }
    };

    struct Place {
        int left = 0, top = 0, right = 0, bottom = 0; ///< Included
        [[nodiscard]] int x() const { return (left + right) / 2; }
        [[nodiscard]] int y() const { return (top + bottom) / 2; }
        [[nodiscard]] int height() const { return bottom - top + 1; }
    };

    /// The big green buttons: a rectangle of one color, except for the text in the middle.
    inline std::vector<Place> findButtons(const Picture& picture) {
        constexpr int minWidth = 90, minHeight = 20, maxHeight = 160;
        struct Band {
            Place place;
            int lines = 1;
        };
        std::vector<Band> bands;
        for (int y = 0; y < picture.height; y++)
            for (int x = 0; x < picture.width; x++) {
                const int left = x;
                while (x < picture.width && picture.has(x, y, button, 12)) x++;
                if (x - left < minWidth) continue;
                const auto same = std::ranges::find_if(bands, [&](const Band& each) { return std::abs(each.place.left - left) <= 4 && std::abs(each.place.right - (x - 1)) <= 4 && y - each.place.top <= maxHeight; });
                if (same == bands.end()) bands.push_back({{left, y, x - 1, y}});
                else {
                    same->place.bottom = y;
                    same->lines++;
                }
            }
        std::vector<Place> buttons;
        for (const auto& [place, lines] : bands) {
            const int width = place.right - place.left + 1, height = place.bottom - place.top + 1;
            if (height >= minHeight && lines * 5 >= height && width >= 2 * height && width <= 12 * height) buttons.push_back(place);
        }
        const std::vector<Place> all = buttons;
        std::erase_if(buttons, [&](const Place& each) { // The part beside the text
            return std::ranges::any_of(all, [&](const Place& other) { return other.left <= each.x() && other.right >= each.x() && other.top <= each.y() && other.bottom >= each.y() && other.right - other.left > each.right - each.left; });
        });
        return buttons;
    }

    /// The one that starts the version of this icon.
    inline std::optional<Place> find(const Picture& picture, const Color icon) {
        for (const Place& place : findButtons(picture)) {
            const int height = place.height(); // The icon is on the same line, far away in a wide window
            int count = 0;
            for (int y = std::max(0, place.top - height); y <= std::min(picture.height - 1, place.bottom + height); y++)
                for (int x = 0; x < place.left; x++) count += picture.has(x, y, icon, 14);
            if (count * 8 >= height * height) return place;
        }
        return std::nullopt;
    }

    inline bool isSame(const Place& a, const Place& b) { return std::abs(a.x() - b.x()) < 30 && std::abs(a.y() - b.y()) < 30; }

    /// A question has come in front of the button that was pressed: it is darker, and there is another one. The labels of the news are green too, but small.
    inline bool isQuestion(const Picture& picture, const Place& pressed) {
        const std::vector<Place> buttons = findButtons(picture);
        return std::ranges::none_of(buttons, [&](const Place& each) { return isSame(each, pressed); }) && std::ranges::any_of(buttons, [&](const Place& each) { return each.height() * 5 >= pressed.height() * 3; });
    }
}

#pragma once

#include <array>
#include <filesystem>
#include <optional>

#include <cosmetics/Catalog.hpp>

/// What the player chose to wear: read and saved. The game reads the same file, and follows its changes.
namespace Wardrobe {
    Cosmetics::Selection load();
    void save(const Cosmetics::Selection& selection); ///< Throws when it fails
    std::filesystem::file_time_type lastChange(); ///< The menu in the game changes the same file

    /// The outfits that the player keeps, each at its place.
    using Outfits = std::array<std::optional<Cosmetics::Selection>, 12>;
    Outfits loadOutfits();
    void saveOutfits(const Outfits& outfits); ///< Throws when it fails
}

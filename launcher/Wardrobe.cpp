#include "Wardrobe.hpp"

#include <sstream>

#include "Files.hpp"

namespace {
    std::filesystem::path savedChoice() { return Files::dataFolder() / L"cosmetics.txt"; }
}

Cosmetics::Selection Wardrobe::load() {
    std::error_code error;
    if (!std::filesystem::exists(savedChoice(), error)) return {};
    try {
        return Cosmetics::Selection::parse(Files::read(savedChoice()));
    } catch (const std::exception&) {
        return {};
    }
}

void Wardrobe::save(const Cosmetics::Selection& selection) { Files::write(savedChoice(), selection.toText()); }

std::filesystem::file_time_type Wardrobe::lastChange() {
    std::error_code error;
    const auto time = std::filesystem::last_write_time(savedChoice(), error);
    return error ? std::filesystem::file_time_type{} : time;
}

Wardrobe::Outfits Wardrobe::loadOutfits() {
    Outfits outfits;
    std::error_code error;
    const std::filesystem::path file = Files::dataFolder() / L"outfits.txt";
    if (!std::filesystem::exists(file, error)) return outfits;
    try {
        std::istringstream lines(Files::read(file)); // One line for each place, empty or not
        std::string line;
        for (size_t i = 0; i < outfits.size() && std::getline(lines, line); i++) {
            Cosmetics::Selection outfit;
            if (outfit.wear(line)) outfits[i] = outfit;
        }
    } catch (const std::exception&) {
        // Like a player who has not kept any
    }
    return outfits;
}

void Wardrobe::saveOutfits(const Outfits& outfits) {
    std::string text;
    for (const auto& outfit : outfits) text += (outfit ? outfit->toCode() : "") + "\n";
    Files::write(Files::dataFolder() / L"outfits.txt", text);
}

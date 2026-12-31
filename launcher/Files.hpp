#pragma once

#include <filesystem>
#include <stdexcept>
#include <string>
#include <string_view>

namespace Files {
    std::filesystem::path localAppData();
    std::filesystem::path roamingAppData();

    std::filesystem::path gameFolder(); ///< The one of Minecraft Java

    /// The folder that the client uses in the game as well: settings, cosmetics, logs.
    std::filesystem::path dataFolder();

    /// Another program keeps the file open: often a game that has lost its window, but still runs.
    struct InUse : std::runtime_error { using std::runtime_error::runtime_error; };

    /// Both throw when they fail, and write() throws InUse when it is for this reason.
    std::string read(const std::filesystem::path& file);
    void write(const std::filesystem::path& file, std::string_view content); ///< Never leaves half of a file

    /// What is stored inside of this program. Empty when there is no such thing.
    std::string_view resource(int id);
}

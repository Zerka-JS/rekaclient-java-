#pragma once

#include <cstdint>
#include <filesystem>
#include <functional>
#include <optional>
#include <stdexcept>
#include <string>

/// Newer versions of Rekaclient, from the releases of its page on GitHub.
///
/// A release is offered when its tag is a version ("v1.2.0") and when it has a file called RekaclientJava.exe. The others are ignored,
/// so that a release that is not finished never reaches the players. Nothing is sent, apart from what every web request contains.
namespace Updater {
    struct Release {
        std::string version; ///< "1.2.0"
        std::string address;
        std::string sha256;  ///< Given by GitHub, in hexadecimal
        uint64_t size = 0;
    };

    /// The program cannot be replaced where it is: the folder is protected, for example.
    struct CannotReplace : std::runtime_error {
        using std::runtime_error::runtime_error;
    };

    /// The player can choose not to be told about new versions.
    bool isAllowed();
    void allow(bool isAllowed); ///< Throws when it fails

    /// Empty when there is nothing newer than this program. Throws when GitHub cannot be reached.
    std::optional<Release> findNewer();

    /// Downloads the release, checks it, and puts it in the place of this program, which keeps running until it is closed.
    /// The progress goes from 0 to 100. Throws when it fails, and then nothing has changed.
    void install(const Release& release, const std::function<void(int percent)>& progress);

    /// Starts the version that has just been installed. Puts this one back and returns false when it does not start.
    bool startInstalled();

    /// Deletes the previous version. Returns false when it is still running: try again a little later.
    bool removePrevious();
}

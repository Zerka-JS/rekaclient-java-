#include "Direct.hpp"

#include <algorithm>
#include <atomic>
#include <exception>
#include <filesystem>
#include <format>
#include <map>
#include <memory>
#include <mutex>
#include <ranges>
#include <set>
#include <string>
#include <string_view>
#include <thread>
#include <utility>
#include <vector>

#include <json/json.hpp>
#include <miniz/miniz.h>

#include "Files.hpp"
#include "Version.hpp"
#include "Web.hpp"

namespace {
    using Json = nlohmann::json;
    using Path = std::filesystem::path;

    constexpr size_t largestFile = 1024 * 1024 * 1024;
    constexpr int threads = 8, attempts = 3;
    constexpr std::string_view versionsAddress = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    constexpr std::string_view javaAddress = "https://piston-meta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";

    std::string toUtf8(const Path& path) {
        const std::u8string text = path.u8string();
        return {text.begin(), text.end()};
    }
    std::wstring toWide(const std::string_view text) {
        std::wstring wide(MultiByteToWideChar(CP_UTF8, 0, text.data(), static_cast<int>(text.size()), nullptr, 0), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, text.data(), static_cast<int>(text.size()), wide.data(), static_cast<int>(wide.size()));
        return wide;
    }

    /// A list that comes from the Internet never writes outside of its folder.
    Path inside(const Path& folder, const std::string& name) {
        const Path path = toWide(name);
        bool isGood = !name.empty() && !name.contains(':') && path.is_relative() && !path.has_root_directory();
        for (const Path& part : path) isGood = isGood && part != L"..";
        if (!isGood) throw std::runtime_error("Not a name for a file: " + name);
        return (folder / path).make_preferred();
    }

    // ---- Downloads

    struct File {
        std::string address, sha1;
        uint64_t size = 0;
        Path path;
    };

    File describe(const Json& json, const Path& path) { return {json.at("url"), json.at("sha1"), json.at("size"), path}; }

    /// Files::write() never leaves half of a file: the right size is enough to know that it is the right one.
    bool isThere(const File& file) {
        std::error_code error;
        const uint64_t size = std::filesystem::file_size(file.path, error);
        return !error && size == file.size;
    }

    void downloadAll(std::vector<File> files, const std::stop_token& stop, const std::function<void(int percent)>& progress) {
        std::set<Path> known; // Two things can have the same content, and so the same file
        std::erase_if(files, [&](const File& file) { return !known.insert(file.path).second || isThere(file); });
        if (files.empty()) return;
        std::ranges::sort(files, std::ranges::greater{}, &File::size); // The large ones do not wait for the end

        uint64_t total = 0;
        for (const File& file : files) total += file.size;
        std::atomic<uint64_t> received = 0;
        std::atomic<size_t> next = 0;
        std::atomic<bool> hasFailed = false;
        std::atomic<int> shown = -1;
        std::mutex mutex;
        std::exception_ptr failure;

        const auto work = [&] {
            try {
                for (size_t i = next++; i < files.size(); i = next++) {
                    const File& file = files[i];
                    for (int attempt = 1;; attempt++) {
                        size_t counted = 0;
                        try {
                            const std::string content = Web::download(file.address, largestFile, [&](const size_t now) {
                                if (stop.stop_requested() || hasFailed) throw Direct::Cancelled();
                                received += now - counted;
                                counted = now;
                                const int percent = static_cast<int>(std::min<uint64_t>(received * 100 / std::max<uint64_t>(total, 1), 100));
                                if (shown.exchange(percent) != percent) progress(percent);
                            });
                            if (content.size() != file.size || Web::sha1(content) != file.sha1) throw Web::Unreachable("The file is damaged: " + file.address);
                            Files::write(file.path, content);
                            break;
                        } catch (const Web::Unreachable&) {
                            received -= counted;
                            if (attempt == attempts) throw;
                            std::this_thread::sleep_for(std::chrono::seconds(attempt));
                        }
                    }
                }
            } catch (...) {
                const std::scoped_lock lock(mutex);
                if (!failure) failure = std::current_exception();
                hasFailed = true;
            }
        };
        progress(0);
        {
            std::vector<std::jthread> workers;
            for (int i = 0; i < threads; i++) workers.emplace_back(work);
        }
        if (failure) std::rethrow_exception(failure);
    }

    /// One of the lists of Mojang, which is kept for the next time.
    Json readList(const File& file) {
        if (isThere(file)) return Json::parse(Files::read(file.path));
        const std::string content = Web::download(file.address, largestFile);
        if (Web::sha1(content) != file.sha1) throw Web::Unreachable("The file is damaged: " + file.address);
        Files::write(file.path, content);
        return Json::parse(content);
    }

    Json readVersion(const std::string& name, const Path& path) {
        if (std::error_code error; std::filesystem::exists(path, error)) {
            const Json known = Json::parse(Files::read(path), nullptr, false);
            if (known.is_object() && known.contains("libraries") && known.contains("downloads")) return known; // The launcher of Minecraft has the same
        }
        const Json all = Json::parse(Web::download(std::string(versionsAddress), largestFile));
        for (const Json& each : all.at("versions")) {
            if (each.at("id") != name) continue;
            const std::string content = Web::download(each.at("url"), largestFile);
            if (Web::sha1(content) != each.at("sha1").get<std::string>()) throw Web::Unreachable("The description of the version is damaged");
            Files::write(path, content);
            return Json::parse(content);
        }
        throw std::runtime_error("Mojang does not know Minecraft " + name);
    }

    // ---- Java, the one that Mojang chose for each version

    Path prepareJava(const std::string& name, const std::stop_token& stop, const std::function<void(int percent)>& progress) {
        const Path folder = inside(Files::localAppData() / L"RekaclientJava" / L"java", name), program = folder / L"bin" / L"javaw.exe";
        Path mark = folder;
        mark += L".ready"; // Written at the end
        if (std::error_code error; std::filesystem::exists(mark, error) && std::filesystem::exists(program, error)) return program;

        const Json all = Json::parse(Web::download(std::string(javaAddress), largestFile));
        const Json& found = all.at("windows-x64").at(name).at(0).at("manifest");
        const std::string content = Web::download(found.at("url"), largestFile);
        if (Web::sha1(content) != found.at("sha1").get<std::string>()) throw Web::Unreachable("The list of the files of Java is damaged");
        const Json list = Json::parse(content);
        std::vector<File> files;
        for (const auto& [path, file] : list.at("files").items())
            if (file.at("type") == "file") files.push_back(describe(file.at("downloads").at("raw"), inside(folder, path)));
        downloadAll(files, stop, progress);
        Files::write(mark, found.at("sha1").get<std::string>());
        return program;
    }

    // ---- What the version is made of

    bool isAtLeast(const DWORD build) {
        OSVERSIONINFOEXW wanted{.dwOSVersionInfoSize = sizeof(wanted), .dwMajorVersion = 10, .dwMinorVersion = 0, .dwBuildNumber = build};
        DWORDLONG conditions = 0;
        for (const DWORD part : {VER_MAJORVERSION, VER_MINORVERSION, VER_BUILDNUMBER}) conditions = VerSetConditionMask(conditions, part, VER_GREATER_EQUAL);
        return VerifyVersionInfoW(&wanted, VER_MAJORVERSION | VER_MINORVERSION | VER_BUILDNUMBER, conditions) != FALSE;
    }

    DWORD buildOf(const std::string& version) { return static_cast<DWORD>(std::strtoul(version.substr(version.rfind('.') + 1).c_str(), nullptr, 10)); }

    /// The last rule that is about this computer decides. The options that a player would ask for are never on.
    bool isAllowed(const Json& entry) {
        if (!entry.contains("rules")) return true;
        bool isAllowed = false;
        for (const Json& rule : entry["rules"]) {
            if (rule.contains("features")) continue;
            if (rule.contains("os")) {
                const Json& os = rule["os"];
                if (os.value("name", "windows") != "windows" || os.value("arch", "x86_64") != "x86_64" || os.contains("version")) continue; // Only old systems have a "version"
                if (os.contains("versionRange")) {
                    const Json& range = os["versionRange"];
                    if (range.contains("min") && !isAtLeast(buildOf(range["min"]))) continue;
                    if (range.contains("max") && isAtLeast(buildOf(range["max"]))) continue;
                }
            }
            isAllowed = rule.at("action") == "allow";
        }
        return isAllowed;
    }

    struct Libraries {
        std::vector<File> files;    ///< In the order of the class path
        std::vector<File> archives; ///< With the .dll of the old versions
    };

    /// The ones of Fabric come first, and replace the same ones of the game.
    Libraries listLibraries(const std::vector<const Json*>& versions, const Path& folder) {
        Libraries result;
        std::set<std::string> known;
        for (const Json* version : versions) {
            for (const Json& library : version->at("libraries")) {
                if (!isAllowed(library)) continue;
                std::vector<std::string> parts; // group:name:version, and sometimes a kind
                for (const auto part : std::views::split(library.at("name").get<std::string>(), ':')) parts.emplace_back(part.begin(), part.end());
                if (parts.size() < 3) throw std::runtime_error("Not a library");
                const Json downloads = library.value("downloads", Json::object());

                if (library.contains("natives") && library["natives"].contains("windows")) {
                    std::string kind = library["natives"]["windows"];
                    if (const size_t place = kind.find("${arch}"); place != std::string::npos) kind.replace(place, 7, "64");
                    const Json& archive = downloads.at("classifiers").at(kind);
                    result.archives.push_back(describe(archive, inside(folder, archive.at("path"))));
                }
                if (library.contains("natives") && !downloads.contains("artifact")) continue;
                if (!known.insert(parts[0] + ":" + parts[1] + (parts.size() > 3 ? ":" + parts[3] : "")).second) continue;

                if (downloads.contains("artifact")) {
                    result.files.push_back(describe(downloads["artifact"], inside(folder, downloads["artifact"].at("path"))));
                } else {
                    std::ranges::replace(parts[0], '.', '/');
                    const std::string path = std::format("{0}/{1}/{2}/{1}-{2}{3}.jar", parts[0], parts[1], parts[2], parts.size() > 3 ? "-" + parts[3] : "");
                    result.files.push_back({library.at("url").get<std::string>() + path, library.at("sha1"), library.at("size"), inside(folder, path)});
                }
            }
        }
        return result;
    }

    void extractLibraries(const std::vector<File>& archives, const Path& folder) {
        std::filesystem::create_directories(folder);
        for (const File& archive : archives) {
            const std::string content = Files::read(archive.path);
            mz_zip_archive zip{};
            if (!mz_zip_reader_init_mem(&zip, content.data(), content.size(), 0)) throw std::runtime_error("Not an archive: " + archive.address);
            const std::unique_ptr<mz_zip_archive, decltype([](mz_zip_archive* each) { mz_zip_reader_end(each); })> closer(&zip);
            for (mz_uint i = 0; i < mz_zip_reader_get_num_files(&zip); i++) {
                mz_zip_archive_file_stat entry;
                if (!mz_zip_reader_file_stat(&zip, i, &entry)) throw std::runtime_error("The archive is damaged: " + archive.address);
                const std::string name = entry.m_filename;
                if (!name.ends_with(".dll") || name.contains('/') || name.contains('\\')) continue;
                const Path target = inside(folder, name);
                std::error_code error;
                if (std::filesystem::file_size(target, error) == entry.m_uncomp_size && !error) continue; // Maybe used by a game that is open
                std::string library(static_cast<size_t>(entry.m_uncomp_size), '\0');
                if (!mz_zip_reader_extract_to_mem(&zip, i, library.data(), library.size(), 0)) throw std::runtime_error("The archive is damaged: " + archive.address);
                Files::write(target, library);
            }
        }
    }

    // ---- The command

    using Names = std::map<std::string, std::string, std::less<>>;

    std::string fill(std::string text, const Names& names) {
        for (size_t start = 0; (start = text.find("${", start)) != std::string::npos;) {
            const size_t end = text.find('}', start);
            const auto known = end == std::string::npos ? names.end() : names.find(text.substr(start + 2, end - start - 2));
            if (known == names.end()) throw std::runtime_error("Unknown option of Minecraft: " + text);
            text.replace(start, end - start + 1, known->second);
            start += known->second.size();
        }
        return text;
    }

    void add(std::vector<std::string>& options, const Json& list, const Names& names) {
        for (const Json& each : list) {
            if (each.is_string()) {
                options.push_back(fill(each, names));
            } else if (isAllowed(each)) {
                if (const Json& value = each.at("value"); value.is_string()) options.push_back(fill(value, names));
                else for (const Json& one : value) options.push_back(fill(one, names));
            }
        }
    }

    /// Cuts at the spaces, except between quotes.
    std::vector<std::string> split(const std::string_view text) {
        std::vector<std::string> parts;
        std::string part;
        bool isQuoted = false;
        for (const char letter : text) {
            if (letter == '"') isQuoted = !isQuoted;
            else if (letter != ' ' || isQuoted) part += letter;
            else if (!part.empty()) parts.push_back(std::exchange(part, {}));
        }
        if (!part.empty()) parts.push_back(part);
        return parts;
    }

    /// The options of Java that the player wrote in the launcher of Minecraft for our version. Empty when there are none.
    std::string chosenJavaOptions(const std::string& id) {
        for (const wchar_t* name : {L"launcher_profiles.json", L"launcher_profiles_microsoft_store.json"}) {
            const Path path = Files::gameFolder() / name;
            if (std::error_code error; !std::filesystem::exists(path, error)) continue;
            const Json list = Json::parse(Files::read(path), nullptr, false);
            if (list.is_object() && list.contains("profiles") && list["profiles"].contains(id) && list["profiles"][id].is_object())
                if (const Json options = list["profiles"][id].value("javaArgs", Json()); options.is_string() && !options.get<std::string>().empty()) return options;
        }
        return "";
    }

    /// So that Windows gives each option back as it is.
    std::wstring quote(const std::string& option) {
        const std::wstring wide = toWide(option);
        if (!wide.empty() && wide.find_first_of(L" \t\"") == std::wstring::npos) return wide;
        std::wstring result = L"\"";
        size_t slashes = 0;
        for (const wchar_t letter : wide) {
            if (letter == L'"') result.append(slashes + 1, L'\\');
            slashes = letter == L'\\' ? slashes + 1 : 0;
            result += letter;
        }
        return result.append(slashes, L'\\') + L'"';
    }

    HANDLE run(const Path& program, const std::vector<std::string>& options, const Path& folder) {
        std::wstring command = quote(toUtf8(program));
        for (const std::string& option : options) command += L" " + quote(option);
        STARTUPINFOW start{.cb = sizeof(start)};
        PROCESS_INFORMATION process{};
        if (!CreateProcessW(program.c_str(), command.data(), nullptr, nullptr, FALSE, CREATE_UNICODE_ENVIRONMENT, nullptr, folder.c_str(), &start, &process))
            throw std::runtime_error(std::format("Java does not start ({})", GetLastError()));
        AllowSetForegroundWindow(process.dwProcessId);
        CloseHandle(process.hThread);
        return process.hProcess;
    }
}

HANDLE Direct::start(const Install::Version& version, const Account::Player& player, const std::stop_token& stop, const std::function<void(int percent)>& progress) {
    const Path game = Files::gameFolder(), libraries = game / L"libraries", assets = game / L"assets";
    const std::wstring wideName = version.name;
    const std::string name(wideName.begin(), wideName.end()), id = "rekaclient-" + name;
    const Path mods = Install::putClient(version), natives = game / L"rekaclient" / wideName / L"natives";

    const Json ours = Json::parse(Files::resource(version.description)), theirs = readVersion(name, game / L"versions" / wideName / (wideName + L".json"));
    const File client = describe(theirs.at("downloads").at("client"), game / L"versions" / wideName / (wideName + L".jar"));
    const Json& index = theirs.at("assetIndex");
    const Libraries all = listLibraries({&ours, &theirs}, libraries);
    std::vector<File> files = all.files;
    files.insert(files.end(), all.archives.begin(), all.archives.end());
    files.push_back(client);
    const Json objects = readList(describe(index, assets / L"indexes" / toWide(index.at("id").get<std::string>() + ".json")));
    for (const Json& object : objects.at("objects")) {
        const std::string hash = object.at("hash"), place = hash.substr(0, 2) + "/" + hash;
        files.push_back({"https://resources.download.minecraft.net/" + place, hash, object.at("size"), inside(assets / L"objects", place)});
    }
    // How the game writes its messages. Without it, the one of 1.8.9 would obey to what other players write
    const Json& logging = theirs.at("logging").at("client");
    const File log = describe(logging.at("file"), inside(assets / L"log_configs", logging.at("file").at("id")));
    files.push_back(log);

    const Path java = prepareJava(theirs.at("javaVersion").at("component"), stop, progress);
    downloadAll(files, stop, progress);
    extractLibraries(all.archives, natives);
    if (stop.stop_requested()) throw Cancelled();

    std::string classPath;
    for (const File& file : all.files) classPath += toUtf8(file.path) + ";";
    classPath += toUtf8(client.path);
    const Names names{
        {"auth_player_name", player.name}, {"auth_uuid", player.id}, {"auth_access_token", player.token}, {"auth_xuid", ""}, {"clientid", ""}, {"user_type", "msa"},
        {"user_properties", "{}"}, {"version_name", id}, {"version_type", "release"}, {"game_directory", toUtf8(game)}, {"assets_root", toUtf8(assets)}, {"assets_index_name", index.at("id")},
        {"natives_directory", toUtf8(natives)}, {"launcher_name", "Rekaclient"}, {"launcher_version", CLIENT_VERSION}, {"classpath", classPath}, {"path", toUtf8(log.path)}};

    std::vector<std::string> options = split(chosenJavaOptions(id));
    std::erase_if(options, [](const std::string& option) { return option.starts_with("-Dfabric.modsFolder="); });
    const bool isRecent = theirs.contains("arguments");
    if (options.empty()) {
        if (isRecent && theirs["arguments"].contains("default-user-jvm")) add(options, theirs["arguments"]["default-user-jvm"], names);
        else options = split(Install::usualJavaOptions);
    }
    options.push_back("-Dfabric.modsFolder=" + toUtf8(mods));
    options.push_back(fill(logging.at("argument"), names));
    if (isRecent) {
        add(options, theirs["arguments"].at("jvm"), names);
        if (ours.contains("arguments")) add(options, ours["arguments"].value("jvm", Json::array()), names);
    } else {
        // Some graphics drivers know the game by this name, and are faster with it
        options.emplace_back("-XX:HeapDumpPath=MojangTricksIntelDriversForPerformance_javaw.exe_minecraft.exe.heapdump");
        add(options, {"-Djava.library.path=${natives_directory}", "-Dminecraft.launcher.brand=${launcher_name}", "-Dminecraft.launcher.version=${launcher_version}", "-cp", "${classpath}"}, names);
    }
    options.push_back(ours.at("mainClass"));
    if (isRecent) add(options, theirs["arguments"].at("game"), names);
    else for (const std::string& option : split(theirs.at("minecraftArguments").get<std::string>())) options.push_back(fill(option, names));
    return run(java, options, game);
}

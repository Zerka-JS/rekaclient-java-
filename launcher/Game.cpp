#include "Game.hpp"

#include <algorithm>
#include <chrono>
#include <filesystem>
#include <memory>
#include <string>
#include <string_view>
#include <thread>
#include <vector>

#include <objbase.h>
#include <shellapi.h>
#include <shlobj.h>
#include <tlhelp32.h>

#include "Files.hpp"

using namespace std::chrono_literals;

namespace {
    // The launcher of the Microsoft Store. Its program has the same name as the folder where Windows puts it
    constexpr const wchar_t* storePackage = L"Microsoft.4297127D64EC6_8wekyb3d8bbwe";
    constexpr const wchar_t* storeAddress = L"shell:AppsFolder\\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft";

    /// The names of the windows that Minecraft makes, from the oldest version to the newest one.
    bool isGameWindow(const std::wstring_view type) { return type == L"LWJGL" || type == L"GLFW30" || type == L"SDL_app"; }

    bool open(const std::wstring& file) {
        SHELLEXECUTEINFOW request{.cbSize = sizeof(request)};
        request.fMask = SEE_MASK_FLAG_NO_UI | SEE_MASK_NOASYNC;
        request.lpFile = file.c_str();
        request.nShow = SW_SHOWNORMAL;
        return ShellExecuteExW(&request) != FALSE;
    }

    std::filesystem::path folderOf(const KNOWNFOLDERID& id) {
        wchar_t* path = nullptr;
        const std::filesystem::path folder = SUCCEEDED(SHGetKnownFolderPath(id, KF_FLAG_DEFAULT, nullptr, &path)) ? path : L"";
        CoTaskMemFree(path);
        return folder;
    }

    std::vector<PROCESSENTRY32W> listProcesses() {
        std::vector<PROCESSENTRY32W> found;
        const HANDLE snapshot = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
        if (snapshot == INVALID_HANDLE_VALUE) return found;
        PROCESSENTRY32W process{.dwSize = sizeof(process)};
        for (BOOL more = Process32FirstW(snapshot, &process); more; more = Process32NextW(snapshot, &process)) found.push_back(process);
        CloseHandle(snapshot);
        return found;
    }

    std::vector<DWORD> findLaunchers() {
        std::vector<DWORD> found;
        for (const auto& process : listProcesses())
            if (_wcsicmp(process.szExeFile, L"MinecraftLauncher.exe") == 0 || _wcsicmp(process.szExeFile, L"Minecraft.exe") == 0) // Bedrock is Minecraft.Windows.exe
                found.push_back(process.th32ProcessID);
        return found;
    }

    struct Windows {
        std::vector<DWORD> processes;
        bool isClosing;
        bool isFound = false;
    };

    BOOL CALLBACK visitLauncher(const HWND window, const LPARAM parameter) {
        auto& windows = *reinterpret_cast<Windows*>(parameter);
        DWORD process = 0;
        GetWindowThreadProcessId(window, &process);
        if (!IsWindowVisible(window) || std::ranges::find(windows.processes, process) == windows.processes.end()) return TRUE;
        windows.isFound = true;
        if (windows.isClosing) PostMessageW(window, WM_CLOSE, 0, 0);
        return TRUE;
    }
}

Game::State Game::getState() {
    auto state = State::Closed;
    EnumWindows([](const HWND window, const LPARAM parameter) -> BOOL {
        auto& state = *reinterpret_cast<State*>(parameter);
        if (!IsWindowVisible(window)) return TRUE;
        wchar_t type[64]{}, title[128]{};
        GetClassNameW(window, type, static_cast<int>(std::size(type)));
        if (!isGameWindow(type)) return TRUE;
        GetWindowTextW(window, title, static_cast<int>(std::size(title)));
        const std::wstring_view name = title;
        if (name.starts_with(L"RekaClient ")) state = State::ClientInside; // See MinecraftMixin
        else if (name.starts_with(L"Minecraft")) state = State::OtherOpen;
        return state != State::ClientInside; // It says more than another game that is open too
    }, reinterpret_cast<LPARAM>(&state));
    return state;
}

bool Game::isLauncherOpen() { return !findLaunchers().empty(); }

std::vector<HWND> Game::launcherWindows() {
    struct Search {
        std::vector<DWORD> processes;
        std::vector<HWND> found;
    } search{findLaunchers(), {}};
    if (search.processes.empty()) return {};
    EnumWindows([](const HWND window, const LPARAM parameter) -> BOOL {
        auto& search = *reinterpret_cast<Search*>(parameter);
        DWORD process = 0;
        GetWindowThreadProcessId(window, &process);
        if (IsWindowVisible(window) && std::ranges::find(search.processes, process) != search.processes.end()) search.found.push_back(window);
        return TRUE;
    }, reinterpret_cast<LPARAM>(&search));
    return search.found;
}

bool Game::hasLauncherStartedJava() {
    const std::vector<DWORD> launchers = findLaunchers();
    return std::ranges::any_of(listProcesses(), [&](const PROCESSENTRY32W& process) {
        return (_wcsicmp(process.szExeFile, L"javaw.exe") == 0 || _wcsicmp(process.szExeFile, L"java.exe") == 0) && std::ranges::find(launchers, process.th32ParentProcessID) != launchers.end();
    });
}

bool Game::closeLauncher() {
    const auto hasWindow = [] {
        Windows open{findLaunchers(), false};
        EnumWindows(&visitLauncher, reinterpret_cast<LPARAM>(&open));
        return open.isFound;
    };
    Windows open{findLaunchers(), true};
    EnumWindows(&visitLauncher, reinterpret_cast<LPARAM>(&open));

    const auto end = std::chrono::steady_clock::now() + 6s;
    while (isLauncherOpen() && std::chrono::steady_clock::now() < end) std::this_thread::sleep_for(100ms);
    if (hasWindow()) return false; // It asks something to the player

    // Without any window, it only stays behind, and the next one that opens would show the old list
    for (const DWORD id : findLaunchers()) {
        const HANDLE process = OpenProcess(PROCESS_TERMINATE | SYNCHRONIZE, FALSE, id);
        if (process == nullptr) continue;
        if (TerminateProcess(process, 0)) WaitForSingleObject(process, 2000);
        CloseHandle(process);
    }
    return !isLauncherOpen();
}

bool Game::openLauncher() {
    const HRESULT library = CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED | COINIT_DISABLE_OLE1DDE);
    const auto tryAll = [] {
        std::error_code error;
        if (std::filesystem::exists(Files::localAppData() / L"Packages" / storePackage, error) && open(storeAddress)) return true;
        std::vector<std::filesystem::path> places;
        for (const auto& id : {FOLDERID_ProgramFilesX86, FOLDERID_ProgramFiles}) places.push_back(folderOf(id) / L"Minecraft Launcher/MinecraftLauncher.exe");
        for (const wchar_t drive : {L'C', L'D', L'E', L'F'}) places.push_back(std::wstring(1, drive) + L":/XboxGames/Minecraft Launcher/Content/Minecraft.exe");
        for (const auto& id : {FOLDERID_CommonPrograms, FOLDERID_Programs, FOLDERID_Desktop, FOLDERID_PublicDesktop})
            for (const wchar_t* name : {L"Minecraft Launcher/Minecraft Launcher.lnk", L"Minecraft Launcher.lnk"}) places.push_back(folderOf(id) / name);
        for (const auto& place : places) if (std::filesystem::exists(place, error) && open(place.wstring())) return true;
        return open(storeAddress);
    };
    const bool isOpen = tryAll();
    if (SUCCEEDED(library)) CoUninitialize();
    return isOpen;
}

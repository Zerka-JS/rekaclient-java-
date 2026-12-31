// Rekaclient is a modified version of Flarial Client (https://github.com/flarialmc/dll-oss).
// Both are free software under the GNU Affero General Public License v3.0, see the LICENSE file.
// This is the launcher of the Bedrock version, changed for Minecraft Java.

#include <algorithm>
#include <array>
#include <atomic>
#include <chrono>
#include <cmath>
#include <cstring>
#include <exception>
#include <filesystem>
#include <map>
#include <memory>
#include <optional>
#include <random>
#include <string>
#include <thread>
#include <tuple>
#include <utility>
#include <vector>

#include <windows.h>
#include <commctrl.h>
#include <commdlg.h>
#include <dwmapi.h>
#include <shellapi.h>
#include <windowsx.h>

#include <cosmetics/Preview.hpp>
#include <cosmetics/Scenery.hpp>

#include "Account.hpp"
#include "Direct.hpp"
#include "Drawing.hpp"
#include "Files.hpp"
#include "Game.hpp"
#include "GameSettings.hpp"
#include "HiddenLauncher.hpp"
#include "Install.hpp"
#include "Resources.hpp"
#include "Texts.hpp"
#include "Updater.hpp"
#include "Version.hpp"
#include "Wardrobe.hpp"
#include "Web.hpp"

using namespace std::chrono_literals;
using Clock = std::chrono::steady_clock;
using Cosmetics::Image;
using Cosmetics::Item;
using Cosmetics::Preview;
using Cosmetics::Slot;

namespace {
    constexpr const wchar_t* windowClass = L"RekaclientJavaLauncher";
    constexpr const wchar_t* gridClass = L"RekaclientJavaGrid";
    constexpr const wchar_t* instanceName = L"Rekaclient-Java-Launcher";
    constexpr UINT messagePrepared = WM_APP + 1;       ///< A Prepared in wParam: the launcher of Minecraft can be used, or not
    constexpr UINT messageStep = WM_APP + 2;           ///< A Step in wParam, and a percentage in lParam
    constexpr UINT messageSearchDone = WM_APP + 3;     ///< A Search in wParam, and maybe an Updater::Release in lParam, for the window to delete
    constexpr UINT messageUpdateProgress = WM_APP + 4; ///< From 0 to 100 (wParam)
    constexpr UINT messageUpdateDone = WM_APP + 5;     ///< An UpdateResult in wParam
    constexpr UINT_PTR refreshTimer = 1;
    constexpr UINT_PTR previewTimer = 2;
    constexpr const wchar_t* sourceUrl = L"" CLIENT_SOURCE_URL; // See Version.hpp.in

    // In pixels at 100 %, like every size below
    constexpr int windowWidth = 1072;
    constexpr int windowHeight = 600;
    constexpr int sideWidth = 188;
    constexpr int contentLeft = sideWidth - 76; ///< The places of the pages are counted from there
    constexpr UINT_PTR glowTimer = 3;

    enum class Page { Home, Cosmetics, Outfits, Performance, Settings }; ///< In the order of the bar on the side

    enum Control {
        PlayButton = 100, StatusLabel, NoticeLabel,
        NavigationHome, NavigationCosmetics, NavigationOutfits, NavigationPerformance, NavigationSettings,
        PreviewBox, HintLabel, Grid, RandomButton, ClearButton, EveryoneBox, HoldBox, InspectBox, InspectKey, SizeSlider, FovSlider,
        HomePreview, HomeRandom, HomeOutfits,
        MegaBox, LightBox, DistanceSlider, ParticlesBox, CardLink, MeasureLabel, TitleScreenBox, UpdatesBox, SearchLink, FolderLink, SourceLink, UpdateButton,
        ThemeLink, AccountLink, SearchEdit, CopyButton, PasteButton, ForgetButton, OutfitLabel,
        FirstVersion = 190, ///< The versions of Minecraft: see Install::versions
        FirstOutfit = 200,  ///< The four cards of the first page
        FirstCategory = 220,
        FirstKept = 240,    ///< The outfits of the player
        FirstReady = 260,   ///< Ours
        FirstCard = 1000    ///< "None", then the cosmetics of the category
    };

    /// The kinds that the first page shows.
    constexpr std::array outfitSlots{Slot::Knife, Slot::Wings, Slot::Orbit, Slot::Hat};

    /// There is one more line in the settings when this program signs the player in.
    constexpr int settingsStep = CLIENT_MICROSOFT_ID[0] ? 68 : 80, settingsHeight = CLIENT_MICROSOFT_ID[0] ? 60 : 70;
    constexpr int settingsLine(const int line) { return 90 + line * settingsStep; }

    struct Place {
        Control id;
        Page page;
        int x, y, width, height;
    };
    constexpr std::array places{
        Place{StatusLabel, Page::Home, 100, 154, 452, 26}, Place{PlayButton, Page::Home, 100, 186, 452, 70},
        Place{HomeRandom, Page::Home, 100, 312, 221, 40}, Place{HomeOutfits, Page::Home, 331, 312, 221, 40},
        Place{UpdateButton, Page::Home, 100, 362, 452, 36}, Place{NoticeLabel, Page::Home, 96, 572, 844, 20},
        Place{HomePreview, Page::Home, 576, 20, 360, 380},
        Place{PreviewBox, Page::Cosmetics, 676, 24, 260, 390}, Place{HintLabel, Page::Cosmetics, 676, 418, 260, 34},
        Place{Grid, Page::Cosmetics, 268, 84, 392, 492}, Place{RandomButton, Page::Cosmetics, 96, 492, 156, 38},
        Place{ClearButton, Page::Cosmetics, 96, 538, 156, 38}, Place{EveryoneBox, Page::Cosmetics, 676, 456, 260, 56},
        Place{InspectBox, Page::Cosmetics, 676, 520, 172, 56}, Place{InspectKey, Page::Cosmetics, 856, 524, 80, 48}, Place{HoldBox, Page::Cosmetics, 676, 456, 260, 56},
        Place{SizeSlider, Page::Cosmetics, 676, 298, 260, 54}, Place{FovSlider, Page::Cosmetics, 676, 360, 260, 54},
        Place{SearchEdit, Page::Cosmetics, 480, 37, 168, 20},
        Place{CopyButton, Page::Outfits, 100, 370, 170, 38}, Place{PasteButton, Page::Outfits, 280, 370, 170, 38},
        Place{ForgetButton, Page::Outfits, 460, 370, 130, 38}, Place{OutfitLabel, Page::Outfits, 604, 370, 332, 38},
        Place{MegaBox, Page::Performance, 100, 90, 836, 70}, Place{LightBox, Page::Performance, 100, 178, 836, 70},
        Place{DistanceSlider, Page::Performance, 100, 256, 836, 58}, Place{ParticlesBox, Page::Performance, 100, 322, 836, 70},
        Place{CardLink, Page::Performance, 100, 400, 836, 70}, Place{MeasureLabel, Page::Performance, 100, 482, 836, 44},
        Place{TitleScreenBox, Page::Settings, 100, settingsLine(0), 836, settingsHeight}, Place{UpdatesBox, Page::Settings, 100, settingsLine(1), 836, settingsHeight},
        Place{SearchLink, Page::Settings, 100, settingsLine(2), 836, settingsHeight}, Place{FolderLink, Page::Settings, 100, settingsLine(3), 836, settingsHeight},
        Place{ThemeLink, Page::Settings, 100, settingsLine(4), 836, settingsHeight}, Place{SourceLink, Page::Settings, 100, settingsLine(5), 836, settingsHeight},
        Place{AccountLink, Page::Settings, 100, settingsLine(6), 836, CLIENT_MICROSOFT_ID[0] ? settingsHeight : 0},
    };

    struct ReadyOutfit {
        Cosmetics::Text name;
        const char* code;
    };
    constexpr std::array readyOutfits{
        ReadyOutfit{{"Samurai", "Samouraï"}, "REKA|knife:karambit|finish:ruby|hat:samurai|face:oni|back:katanas|aura:petals|companion:fox|hold:cs2|end"},
        ReadyOutfit{{"Angel", "Ange"}, "REKA|knife:butterfly|finish:gold|wings:golden_angel|hat:halo|aura:holy|companion:owl|hold:cs2|end"},
        ReadyOutfit{{"Demon", "Démon"}, "REKA|knife:karambit|finish:lava|wings:demon|hat:horns|orbit:skulls|aura:infernal|companion:ghost|hold:cs2|end"},
        ReadyOutfit{{"Cyberpunk", "Cyberpunk"}, "REKA|knife:m9|finish:circuit|wings:neon|face:visor|orbit:bolts|aura:code|companion:robot|hold:cs2|end"},
        ReadyOutfit{{"Pirate", "Pirate"}, "REKA|knife:m9|finish:damascus|hat:pirate|face:eye_patch|cape:skull|orbit:coins|companion:parrot|hold:cs2|end"},
        ReadyOutfit{{"Candy", "Bonbon"}, "REKA|knife:butterfly|finish:candy|wings:cotton_candy|hat:unicorn|face:heart_glasses|orbit:candies|aura:hearts|companion:axolotl|hold:cs2|end"},
    };

    const Texts& texts = Texts::get();

    HWND window = nullptr;
    HWND grid = nullptr;
    int dpi = USER_DEFAULT_SCREEN_DPI;
    Drawing::Fonts fonts{};
    std::unique_ptr<Drawing::Canvas> backdrop; ///< What is behind the controls of the page

    // ---- What the player sees

    Page page = Page::Home;
    Cosmetics::Selection selection;
    Slot category = Slot::Knife;
    int theme = 0;                        ///< See Drawing::useTheme()
    int gridScroll = 0;
    int gridContent = 0;                  ///< Height of all the cards
    std::optional<int> gridGrab;          ///< The scroll bar is held there
    std::vector<std::pair<Slot, const Item*>> cards; ///< The ones of the category, or what the search found
    std::wstring searched;
    Wardrobe::Outfits kept;
    std::optional<size_t> keptChosen;     ///< The last one that was clicked
    float previewYaw = -28;
    std::optional<POINT> previewGrab;     ///< The preview is being turned
    bool isChoosingKey = false;           ///< The next key is the one that shows the knife
    std::map<HWND, float> glows;          ///< How lit each control is: see Drawing::ButtonState
    std::wstring hint;                    ///< Shown under the preview for a few seconds
    Clock::time_point hintEnd;

    // ---- The next version

    enum class UpdateResult { Installed, Failed, CannotReplace };
    enum class Search { NotYet, Running, Done, Failed };
    constexpr auto searchPause = 6h;

    Search search = Search::NotYet;
    Clock::time_point nextSearch; ///< The first one is when the window opens
    std::optional<Updater::Release> newVersion;
    std::optional<int> updateProgress; ///< In percent, while it is being installed
    bool previousRemains = true;       ///< The file of the last version may still have to be deleted
    HANDLE instanceMutex = nullptr;    ///< Tells the other launchers that this one is open

    // ---- What the game does

    enum class Prepared { Ready, LauncherOpen, NeverOpened, NoLauncher, Failed, StillRuns, Started, Cancelled, Stopped, Offline, NoGame, NoXbox, Child, NotApproved, SignInFailed, Asked };
    enum class Step { Installing, SigningIn, InBrowser, Downloading, Starting }; ///< The first one is with the launcher of Minecraft, the others without

    size_t version = 0;                      ///< In Install::versions
    std::jthread worker;
    bool preparing = false;                  ///< The client is being installed, and the launcher of Minecraft opened, or the game itself
    Step step = Step::Installing;
    int stepPercent = 0;
    std::wstring accountName;                ///< Empty when nobody is signed in
    std::optional<Clock::time_point> openedLauncher; ///< The player still has to press the button there
    std::filesystem::file_time_type knownChoice; ///< Of the file with the cosmetics: another time means that the game changed it
    const wchar_t* problem = nullptr;        ///< Shown until something changes
    Game::State gameState = Game::State::Closed;
    Game::State problemState{};
    const wchar_t* refusal = nullptr;        ///< Why the last change of the settings of the game was refused
    int refusedBy = MegaBox;                 ///< The control that says it
    Clock::time_point refusalEnd;
    constexpr int megaChunks = 8, noLimit = GameSettings::largestDistance + 1; ///< The last place of the slider

    int scaled(const int size) { return MulDiv(size, dpi, USER_DEFAULT_SCREEN_DPI); }
    /// In the page: the bar on the side is not counted.
    RECT pageRect(const int x, const int y, const int width, const int height) { return {scaled(contentLeft + x), scaled(y), scaled(contentLeft + x + width), scaled(y + height)}; }
    RECT scaledRect(const int x, const int y, const int width, const int height) { return {scaled(x), scaled(y), scaled(x + width), scaled(y + height)}; }
    HWND control(const int id) { return GetDlgItem(window, id); }
    void redraw(const int id) { InvalidateRect(control(id), nullptr, FALSE); }

    std::wstring toWide(const std::string_view text) {
        std::wstring wide(MultiByteToWideChar(CP_UTF8, 0, text.data(), static_cast<int>(text.size()), nullptr, 0), L'\0');
        MultiByteToWideChar(CP_UTF8, 0, text.data(), static_cast<int>(text.size()), wide.data(), static_cast<int>(wide.size()));
        return wide;
    }
    std::wstring nameOf(const Cosmetics::Text& name) { return toWide(name.in(texts.isFrench)); }

    /// What is written on the card of the thing that the player has, or does not have.
    std::wstring nameOf(const Slot slot, const Item* item) {
        if (item) return nameOf(item->name);
        return slot == Slot::Finish ? texts.swordColor : texts.nothing;
    }

    void setText(const HWND target, const std::wstring& text) {
        std::wstring current(GetWindowTextLengthW(target) + 1, L'\0');
        current.resize(GetWindowTextW(target, current.data(), static_cast<int>(current.size())));
        if (current == text) return; // Otherwise it would blink at each refresh
        SetWindowTextW(target, text.c_str());
        InvalidateRect(target, nullptr, FALSE);
    }

    void writeError(const std::wstring& error) {
        try {
            const int size = WideCharToMultiByte(CP_UTF8, 0, error.c_str(), -1, nullptr, 0, nullptr, nullptr);
            std::string text(size, '\0');
            WideCharToMultiByte(CP_UTF8, 0, error.c_str(), -1, text.data(), size, nullptr, nullptr);
            text.pop_back();
            Files::write(Files::dataFolder() / L"logs" / L"launcher.log", text + "\r\n");
        } catch (const std::exception&) {
            // The window already says that something failed
        }
    }

    // ---- The game

    /// The launcher of Minecraft starts the game, and the player does not see it. It appears when it wants something from them.
    Prepared useHiddenLauncher(const Install::Version& wanted) {
        HiddenLauncher launcher;
        if (!Game::openLauncher()) return Prepared::NoLauncher;
        if (!launcher.press(wanted.color)) {
            writeError(L"The button of the launcher was not pressed: " + launcher.description());
            return Prepared::Ready; // The player presses it
        }
        PostMessageW(window, messageStep, static_cast<WPARAM>(Step::Starting), 0);
        bool hasStarted = false;
        for (int i = 0; i < 720; i++) { // Three minutes at most
            if (Game::getState() == Game::State::ClientInside) {
                launcher.close();
                return Prepared::Started;
            }
            const bool isRunning = Game::hasLauncherStartedJava();
            if (hasStarted && !isRunning && Game::getState() == Game::State::Closed) return Prepared::Stopped;
            hasStarted = hasStarted || isRunning;
            if (!hasStarted && (i > 100 || (i % 4 == 3 && launcher.asksSomething()))) { // A warning to accept, or files that it has to download first
                writeError(L"The launcher asks something: " + launcher.description());
                return Prepared::Asked;
            }
            std::this_thread::sleep_for(250ms);
        }
        return Prepared::Asked;
    }

    /// In a thread of its own, because the disk and the other launcher may take a few seconds.
    void prepare(const Install::Version wanted) {
        auto result = Prepared::Failed;
        try {
            if (Game::getState() == Game::State::Closed && Game::isLauncherOpen()) Game::closeLauncher(); // Install::install says what remains when it stays open
            switch (Install::install(wanted)) {
                case Install::Result::Ready: result = useHiddenLauncher(wanted); break;
                case Install::Result::AlreadyThere: result = Game::openLauncher() ? Prepared::Ready : Prepared::NoLauncher; break;
                case Install::Result::LauncherOpen: result = Prepared::LauncherOpen; break;
                case Install::Result::NeverOpened: result = Game::openLauncher() ? Prepared::NeverOpened : Prepared::NoLauncher; break;
            }
        } catch (const Files::InUse& e) {
            writeError(toWide(e.what()));
            result = Prepared::StillRuns;
        } catch (const std::exception& e) {
            writeError(toWide(e.what()));
        }
        PostMessageW(window, messagePrepared, static_cast<WPARAM>(result), 0);
    }

    /// The game itself, without the launcher of Minecraft.
    Prepared startGame(const Install::Version& wanted, const std::stop_token& stop) {
        const auto tell = [](const Step step, const int percent = 0) { PostMessageW(window, messageStep, static_cast<WPARAM>(step), percent); };
        try {
            tell(Step::SigningIn);
            const Account::Player player = Account::signIn(stop, [&] { tell(Step::InBrowser); });
            tell(Step::SigningIn);
            const HANDLE game = Direct::start(wanted, player, stop, [&](const int percent) { tell(Step::Downloading, percent); });
            tell(Step::Starting);
            auto result = Prepared::Started;
            for (int i = 0; i < 360 && !stop.stop_requested() && Game::getState() != Game::State::ClientInside; i++) { // Three minutes at most
                if (WaitForSingleObject(game, 500) == WAIT_TIMEOUT) continue;
                DWORD code = 0;
                GetExitCodeProcess(game, &code);
                writeError(L"Minecraft stopped with the code " + std::to_wstring(code));
                result = Prepared::Stopped;
                break;
            }
            CloseHandle(game);
            return result;
        } catch (const Direct::Cancelled&) {
            return Prepared::Cancelled;
        } catch (const Account::Refused& e) {
            writeError(L"Account: " + toWide(e.what()));
            switch (e.refusal) {
                case Account::Refusal::Cancelled: return Prepared::Cancelled;
                case Account::Refusal::NoGame: return Prepared::NoGame;
                case Account::Refusal::NoXbox: return Prepared::NoXbox;
                case Account::Refusal::Child: return Prepared::Child;
                case Account::Refusal::NotApproved: return Prepared::NotApproved;
                default: return Prepared::SignInFailed;
            }
        } catch (const Web::Unreachable& e) {
            writeError(toWide(e.what()));
            return Prepared::Offline;
        } catch (const Files::InUse& e) {
            writeError(toWide(e.what()));
            return Prepared::StillRuns;
        } catch (const std::exception& e) {
            writeError(toWide(e.what()));
            return Prepared::Failed;
        }
    }

    void start(const std::stop_token& stop, const Install::Version wanted) {
        const Prepared result = startGame(wanted, stop);
        if (result != Prepared::NotApproved) {
            PostMessageW(window, messagePrepared, static_cast<WPARAM>(result), 0);
            return;
        }
        PostMessageW(window, messageStep, static_cast<WPARAM>(Step::Installing), 0); // The launcher of Minecraft always works
        prepare(wanted);
    }

    std::wstring describeStep() {
        switch (step) {
            case Step::SigningIn: return texts.signingIn;
            case Step::InBrowser: return texts.inBrowser;
            case Step::Downloading: return texts.downloadingGame + std::to_wstring(stepPercent) + L" %";
            case Step::Starting: return texts.starting;
            default: return texts.installing;
        }
    }
    bool canCancel() { return preparing && step != Step::Installing && step != Step::Starting && !worker.get_stop_token().stop_requested(); }

    void showProblem(const wchar_t* text, const Game::State state) {
        openedLauncher.reset();
        problem = text;
        problemState = state;
    }

    void showHint(const std::wstring& text) {
        hint = text;
        hintEnd = Clock::now() + 6s;
    }

    void lookForUpdates();
    void followGame();

    void refresh() {
        const Game::State state = gameState = Game::getState();
        const auto now = Clock::now();

        if (problem && state != problemState) problem = nullptr;
        if (openedLauncher && (state == Game::State::ClientInside || now - *openedLauncher > 5min)) openedLauncher.reset();

        const bool isInside = state == Game::State::ClientInside, canAct = canCancel() || (!preparing && !isInside);
        std::wstring status = problem ? problem : isInside ? texts.inside : state == Game::State::OtherOpen ? texts.open : texts.closed;
        if (preparing) status = describeStep();
        else if (openedLauncher && !problem) status = texts.chooseBefore + std::wstring(Install::versions[version].name) + texts.chooseAfter;
        setText(control(StatusLabel), status);
        setText(control(PlayButton), canCancel() ? texts.cancel : preparing ? texts.working : isInside ? texts.activated : texts.play);
        if ((IsWindowEnabled(control(PlayButton)) != FALSE) != canAct) {
            EnableWindow(control(PlayButton), canAct);
            redraw(PlayButton);
        }
        followGame();

        if (now > nextSearch) {
            nextSearch = now + searchPause;
            if (Updater::isAllowed()) lookForUpdates();
        }
        if (previousRemains) previousRemains = !Updater::removePrevious();
        const bool canUpdate = !updateProgress && !preparing;
        if ((IsWindowEnabled(control(UpdateButton)) != FALSE) != canUpdate) {
            EnableWindow(control(UpdateButton), canUpdate);
            redraw(UpdateButton);
        }

        if (now > hintEnd) hint = texts.dragToTurn;
        setText(control(HintLabel), hint);
        if (refusal && now > refusalEnd) {
            refusal = nullptr;
            redraw(refusedBy);
        }
    }

    void play() {
        if (preparing) {
            if (canCancel()) worker.request_stop();
            return refresh();
        }
        problem = nullptr;
        openedLauncher.reset();
        preparing = true;
        step = Account::isAvailable() ? Step::SigningIn : Step::Installing;
        if (Account::isAvailable()) worker = std::jthread(&start, Install::versions[version]);
        else worker = std::jthread(&prepare, Install::versions[version]);
        refresh();
    }

    void showStep(const Step now, const int percent) {
        // The player was in the browser
        if (step == Step::InBrowser && now != step) SetForegroundWindow(window);
        step = now;
        stepPercent = percent;
        refresh();
    }

    void showAccount() {
        accountName = toWide(Account::savedName());
        redraw(AccountLink);
    }

    void forgetAccount() {
        if (preparing) return;
        Account::forget();
        showAccount();
    }

    void finishPreparing(const Prepared result) {
        preparing = false;
        const Game::State state = Game::getState();
        switch (result) {
            case Prepared::Ready: openedLauncher = Clock::now(); break;
            case Prepared::LauncherOpen: showProblem(texts.closeLauncher, state); break;
            case Prepared::NeverOpened: showProblem(texts.neverOpened, state); break;
            case Prepared::NoLauncher: showProblem(texts.cannotStart, state); break;
            case Prepared::Failed: showProblem(texts.failed, state); break;
            case Prepared::StillRuns: showProblem(texts.stillRuns, state); break;
            case Prepared::Started:
            case Prepared::Cancelled: break;
            case Prepared::Stopped: showProblem(texts.gameStopped, state); break;
            case Prepared::Asked: showProblem(texts.launcherAsks, state); break;
            case Prepared::Offline: showProblem(texts.offline, state); break;
            case Prepared::NoGame: showProblem(texts.noGame, state); break;
            case Prepared::NoXbox: showProblem(texts.noXbox, state); break;
            case Prepared::Child: showProblem(texts.child, state); break;
            case Prepared::NotApproved:
            case Prepared::SignInFailed: showProblem(texts.signInFailed, state); break;
        }
        if (Account::isAvailable()) showAccount();
        refresh();
    }

    std::filesystem::path versionFile() { return Files::dataFolder() / L"version.txt"; }

    /// The last one that was chosen, or the first one that this program contains.
    void loadVersion() {
        std::string wanted;
        try {
            if (std::error_code error; std::filesystem::exists(versionFile(), error)) wanted = Files::read(versionFile());
        } catch (const std::exception&) {
            // The first one
        }
        bool isFound = false;
        for (size_t i = 0; i < Install::versions.size(); i++) {
            const bool isWanted = toWide(wanted) == Install::versions[i].name;
            if (!Install::versions[i].isReady() || (isFound && !isWanted)) continue;
            version = i;
            isFound = true;
        }
    }

    void chooseVersion(const size_t wanted) {
        version = wanted;
        problem = nullptr;
        openedLauncher.reset();
        try {
            const std::wstring name = Install::versions[version].name;
            Files::write(versionFile(), std::string(name.begin(), name.end()));
        } catch (const std::exception& e) {
            writeError(toWide(e.what()));
        }
        for (size_t i = 0; i < Install::versions.size(); i++) redraw(FirstVersion + static_cast<int>(i));
        refresh();
    }

    // ---- Updates. Their threads are left alone when the window closes: a web request may take a while, and nothing depends on them.

    void lookForUpdates() {
        if (search == Search::Running || updateProgress) return;
        search = Search::Running;
        nextSearch = Clock::now() + searchPause;
        redraw(SearchLink);
        std::thread([target = window] {
            auto result = Search::Done;
            std::unique_ptr<Updater::Release> found;
            try {
                if (auto release = Updater::findNewer()) found = std::make_unique<Updater::Release>(std::move(*release));
            } catch (const std::exception& e) {
                writeError(L"Updates: " + toWide(e.what())); // Without Internet, for example: the game does not need it
                result = Search::Failed;
            }
            if (PostMessageW(target, messageSearchDone, static_cast<WPARAM>(result), reinterpret_cast<LPARAM>(found.get()))) found.release();
        }).detach();
    }

    void drawBackdrop();

    void showUpdate() {
        const bool isVisible = page == Page::Home && newVersion.has_value();
        if (newVersion) {
            setText(control(UpdateButton), !updateProgress         ? texts.update + toWide(newVersion->version)
                                           : *updateProgress < 100 ? texts.downloading + std::to_wstring(*updateProgress) + L" %"
                                                                   : std::wstring(texts.working));
        }
        ShowWindow(control(UpdateButton), isVisible ? SW_SHOWNA : SW_HIDE);
        if (isVisible) redraw(UpdateButton);
    }

    void finishSearch(const Search result, const std::unique_ptr<Updater::Release> found) {
        search = result;
        redraw(SearchLink);
        if (updateProgress || result == Search::Failed) return;
        newVersion = found ? std::optional(*found) : std::nullopt; // Nothing any more when a version was withdrawn
        drawBackdrop(); // It says so on the side
        InvalidateRect(window, nullptr, FALSE);
        showUpdate();
    }

    std::wstring describeSearch() {
        if (search == Search::Running) return texts.searching;
        if (newVersion) return texts.searchFound + toWide(newVersion->version);
        if (search == Search::Failed) return texts.searchFailed;
        return (search == Search::Done ? texts.searchNothing : texts.searchInstalled) + toWide(CLIENT_VERSION);
    }

    void update() {
        if (!newVersion || updateProgress) return;
        problem = nullptr;
        updateProgress = 0;
        showUpdate();
        refresh();
        std::thread([target = window, release = *newVersion] {
            auto result = UpdateResult::Installed;
            try {
                Updater::install(release, [target](const int percent) { PostMessageW(target, messageUpdateProgress, static_cast<WPARAM>(percent), 0); });
            } catch (const std::exception& e) {
                writeError(L"Updates: " + toWide(e.what()));
                result = dynamic_cast<const Updater::CannotReplace*>(&e) ? UpdateResult::CannotReplace : UpdateResult::Failed;
            }
            PostMessageW(target, messageUpdateDone, static_cast<WPARAM>(result), 0);
        }).detach();
    }

    void finishUpdate(const UpdateResult result) {
        updateProgress.reset();
        if (result == UpdateResult::Installed) {
            // The new version must not find this one open
            CloseHandle(std::exchange(instanceMutex, nullptr));
            if (Updater::startInstalled()) {
                DestroyWindow(window);
                return;
            }
            instanceMutex = CreateMutexW(nullptr, FALSE, instanceName);
        }
        showProblem(result == UpdateResult::CannotReplace ? texts.cannotReplace : texts.updateFailed, gameState);
        showUpdate();
        refresh();
    }

    void toggleUpdates() {
        try {
            Updater::allow(!Updater::isAllowed());
        } catch (const std::exception& e) {
            writeError(toWide(e.what()));
        }
        const bool isAllowed = Updater::isAllowed();
        SendMessageW(control(UpdatesBox), BM_SETCHECK, isAllowed ? BST_CHECKED : BST_UNCHECKED, 0);
        redraw(UpdatesBox);
        if (isAllowed && !newVersion) lookForUpdates();
    }

    void drawBackdrop();

    std::filesystem::path themeFile() { return Files::dataFolder() / L"launcher.txt"; }

    void loadTheme() {
        std::error_code error;
        if (!std::filesystem::exists(themeFile(), error)) return;
        try {
            const std::string text = Files::read(themeFile());
            if (!text.empty() && text[0] >= '0' && text[0] < '0' + Drawing::themeCount) theme = text[0] - '0';
        } catch (const std::exception&) {
            // The usual colors
        }
        Drawing::useTheme(theme);
    }

    void changeTheme() {
        theme = (theme + 1) % Drawing::themeCount;
        Drawing::useTheme(theme);
        try {
            Files::write(themeFile(), std::to_string(theme));
        } catch (const std::exception& e) {
            writeError(toWide(e.what()));
        }
        drawBackdrop();
        RedrawWindow(window, nullptr, nullptr, RDW_INVALIDATE | RDW_ALLCHILDREN);
    }

    std::filesystem::path capeFile() { return Files::dataFolder() / L"cape.png"; }

    /// Returns false when the player closes the window without choosing anything.
    bool chooseCape() {
        std::wstring name(1024, L'\0');
        OPENFILENAMEW question{.lStructSize = sizeof(question)};
        question.hwndOwner = window;
        question.lpstrFilter = L"PNG, JPG, BMP, GIF\0*.png;*.jpg;*.jpeg;*.bmp;*.gif\0";
        question.lpstrFile = name.data();
        question.nMaxFile = static_cast<DWORD>(name.size());
        question.lpstrTitle = texts.chooseCape;
        question.Flags = OFN_FILEMUSTEXIST | OFN_PATHMUSTEXIST | OFN_NOCHANGEDIR | OFN_HIDEREADONLY;
        if (!GetOpenFileNameW(&question)) return false;
        const Image picture = Drawing::load(name.c_str());
        if (picture.pixels.empty()) {
            showHint(texts.capeFailed);
            return false;
        }
        Cosmetics::setCustomCape(picture);
        try {
            Files::write(capeFile(), Cosmetics::customCape().png()); // The player may move theirs
        } catch (const std::exception& e) {
            writeError(toWide(e.what()));
        }
        return true;
    }

    void openFolder() {
        std::error_code ignored;
        const std::filesystem::path folder = Files::dataFolder();
        std::filesystem::create_directories(folder, ignored);
        ShellExecuteW(window, L"open", folder.c_str(), nullptr, nullptr, SW_SHOWNORMAL);
    }

    // ---- Pictures

    /// The small picture of a cosmetic. A knife has its skin, and a skin is shown on the knife.
    const Image& thumbnail(const Slot slot, const Item& item, const int size) {
        static std::map<std::tuple<const Item*, const Item*, int, int>, Image> known;
        const Item* other = slot == Slot::Knife ? selection.get(Slot::Finish) : slot == Slot::Finish ? selection.get(Slot::Knife) : nullptr;
        const auto [place, isNew] = known.try_emplace({&item, other, size, Cosmetics::isCustomCape(item) ? Cosmetics::customCapeVersion() : 0});
        if (isNew) place->second = Preview::item(slot, item, selection, size, isBehind(slot) ? 160.f : -30.f);
        return place->second;
    }

    float animationTime() {
        static const auto start = Clock::now();
        return std::chrono::duration<float>(Clock::now() - start).count();
    }

    void drawPreview(const Drawing::Canvas& canvas) {
        Drawing::fill(canvas, canvas.area, RGB(23, 21, 30), 255, static_cast<float>(scaled(12)));
        RECT area = canvas.area;
        const int margin = scaled(8);
        if (category == Slot::Knife || category == Slot::Finish) {
            // As the player sees it in the game
            const RECT view{margin, margin, area.right - margin, margin + (area.right - 2 * margin) * 5 / 8};
            const int width = view.right - view.left, height = view.bottom - view.top;
            static Image scenery;
            if (scenery.width != width / 2) scenery = Cosmetics::landscape(width / 2, height / 2 + 1, -40, 0.52f);
            Drawing::picture(canvas, view, scenery, true);
            Drawing::picture(canvas, view, Preview::firstPerson(selection, width, height, animationTime()));
            const int middleX = (view.left + view.right) / 2, middleY = (view.top + view.bottom) / 2, arm = scaled(5), half = std::max(1, scaled(1));
            Drawing::fill(canvas, {middleX - arm, middleY - half, middleX + arm, middleY + half}, RGB(255, 255, 255), 210);
            Drawing::fill(canvas, {middleX - half, middleY - arm, middleX + half, middleY + arm}, RGB(255, 255, 255), 210);
            area.top = view.bottom;
        }
        Drawing::picture(canvas, area, Preview::player(selection, area.right, area.bottom - area.top, previewYaw, animationTime()));
    }

    /// What does not move: the bar on the side and the titles.
    void drawBackdrop() {
        const HDC screen = GetDC(window);
        backdrop = std::make_unique<Drawing::Canvas>(screen, scaled(windowWidth), scaled(windowHeight));
        ReleaseDC(window, screen);
        const Drawing::Canvas& canvas = *backdrop;
        Drawing::fill(canvas, canvas.area, Drawing::background);

        if (page == Page::Home) {
            const RECT area{scaled(sideWidth), 0, canvas.area.right, canvas.area.bottom};
            static Image scenery;
            const int width = (area.right - area.left) / 2 + 1, height = area.bottom / 2 + 1;
            if (scenery.width != width) scenery = Cosmetics::landscape(width, height, -17, 0.68f);
            Drawing::picture(canvas, {area.left, 0, area.left + 2 * width, 2 * height}, scenery, true);
            Drawing::fade(canvas, area, Drawing::background, 40, 225);

            static const Image name = Cosmetics::title();
            Drawing::picture(canvas, pageRect(100, 52, 452, 84), name);
        } else {
            if (page == Page::Cosmetics) Drawing::fill(canvas, pageRect(468, 29, 192, 36), RGB(28, 26, 36), 255, static_cast<float>(scaled(9)));
            if (page == Page::Outfits) Drawing::write(canvas, texts.readyOutfits, pageRect(100, 420, 500, 26), fonts.heading, Drawing::text, DT_SINGLELINE | DT_VCENTER);
            const wchar_t* title = page == Page::Cosmetics ? texts.cosmetics : page == Page::Outfits ? texts.outfits : page == Page::Performance ? texts.performance : texts.settings;
            Drawing::write(canvas, title, pageRect(100, 24, 500, 44), fonts.title, Drawing::text, DT_SINGLELINE | DT_VCENTER);
        }

        Drawing::fill(canvas, scaledRect(0, 0, sideWidth, windowHeight), RGB(18, 16, 23));
        Drawing::logo(canvas, static_cast<float>(scaled(16)), static_cast<float>(scaled(20)), static_cast<float>(scaled(40)));
        Drawing::write(canvas, L"Rekaclient", scaledRect(62, 20, sideWidth - 66, 40), fonts.heading, Drawing::text, DT_SINGLELINE | DT_VCENTER);
        Drawing::write(canvas, L"Version " CLIENT_VERSION, scaledRect(24, 548, sideWidth - 30, 18), fonts.details, Drawing::faintText, DT_SINGLELINE | DT_VCENTER);
        const bool isLate = newVersion.has_value();
        if (isLate || search == Search::Done) {
            Drawing::fill(canvas, scaledRect(24, 572, 8, 8), isLate ? RGB(255, 180, 60) : RGB(47, 191, 113), 255, static_cast<float>(scaled(4)));
            Drawing::write(canvas, isLate ? (texts.update + toWide(newVersion->version)).c_str() : texts.upToDate, scaledRect(38, 566, sideWidth - 42, 20), fonts.details, Drawing::faintText, DT_SINGLELINE | DT_VCENTER | DT_END_ELLIPSIS);
        }
    }

    // ---- The cards of the cosmetics

    int cardCount() { return static_cast<int>(cards.size()); }

    /// The capital letters and the accents do not matter.
    bool isNamed(const std::wstring& name, const std::wstring& part) {
        return FindNLSStringEx(LOCALE_NAME_INVARIANT, FIND_FROMSTART | NORM_IGNORECASE | NORM_IGNORENONSPACE, name.c_str(), static_cast<int>(name.size()), part.c_str(), static_cast<int>(part.size()), nullptr,
                               nullptr, nullptr, 0) >= 0;
    }

    void findCards() {
        cards.clear();
        if (searched.empty()) {
            cards.emplace_back(category, nullptr);
            for (const Item& item : info(category).items) cards.emplace_back(category, &item);
            return;
        }
        for (size_t i = 0; i < Cosmetics::slotCount; i++) {
            const Slot slot = static_cast<Slot>(i);
            const bool isWholeKind = isNamed(nameOf(info(slot).name), searched);
            for (const Item& item : info(slot).items) if (isWholeKind || isNamed(nameOf(item.name), searched)) cards.emplace_back(slot, &item);
        }
    }

    constexpr int cardWidth = 120, cardHeight = 118, cardGap = 9, cardColumns = 3;

    RECT scrollTrack() {
        RECT area;
        GetClientRect(grid, &area);
        return {area.right - scaled(6), 0, area.right, area.bottom};
    }
    int scrollLimit() { return std::max(0, gridContent - static_cast<int>(scrollTrack().bottom)); }
    RECT scrollThumb() {
        RECT thumb = scrollTrack();
        const int room = thumb.bottom;
        const int size = std::max(scaled(30), room * room / std::max(gridContent, 1));
        thumb.top = scrollLimit() > 0 ? (room - size) * gridScroll / scrollLimit() : 0;
        thumb.bottom = thumb.top + size;
        return thumb;
    }

    void placeCards() {
        gridScroll = std::clamp(gridScroll, 0, scrollLimit());
        HDWP moves = BeginDeferWindowPos(cardCount());
        for (int i = 0; i < cardCount() && moves; i++) {
            const int x = i % cardColumns * (cardWidth + cardGap), y = i / cardColumns * (cardHeight + cardGap);
            moves = DeferWindowPos(moves, GetDlgItem(grid, FirstCard + i), nullptr, scaled(x), scaled(y) - gridScroll, scaled(cardWidth), scaled(cardHeight), SWP_NOZORDER | SWP_NOACTIVATE);
        }
        if (moves) EndDeferWindowPos(moves);
        InvalidateRect(grid, nullptr, FALSE);
    }

    void scrollTo(const int position) {
        const int wanted = std::clamp(position, 0, scrollLimit());
        if (wanted == gridScroll) return;
        gridScroll = wanted;
        placeCards();
        UpdateWindow(grid);
    }

    void createCards() {
        SendMessageW(grid, WM_SETREDRAW, FALSE, 0);
        while (const HWND card = GetWindow(grid, GW_CHILD)) DestroyWindow(card);
        findCards();
        for (int i = 0; i < cardCount(); i++) {
            CreateWindowExW(0, L"BUTTON", nameOf(cards[static_cast<size_t>(i)].first, cards[static_cast<size_t>(i)].second).c_str(), WS_CHILD | WS_VISIBLE | (i == 0 ? WS_GROUP | WS_TABSTOP : 0) | BS_PUSHBUTTON | BS_NOTIFY, 0, 0, 0, 0, grid,
                            reinterpret_cast<HMENU>(static_cast<INT_PTR>(FirstCard + i)), GetModuleHandleW(nullptr), nullptr);
        }
        gridScroll = 0;
        const int rows = (cardCount() + cardColumns - 1) / cardColumns;
        gridContent = std::max(0, scaled(rows * (cardHeight + cardGap) - cardGap));
        placeCards();
        SendMessageW(grid, WM_SETREDRAW, TRUE, 0);
        RedrawWindow(grid, nullptr, nullptr, RDW_INVALIDATE | RDW_ALLCHILDREN);
    }

    void showPerformance();

    /// Called after each change of what the player wears.
    void saveSelection() {
        try {
            Wardrobe::save(selection);
        } catch (const std::exception& e) {
            writeError(toWide(e.what()));
            showHint(texts.cosmeticsFailed);
            return;
        }
        knownChoice = Wardrobe::lastChange();
        if (gameState == Game::State::ClientInside) showHint(texts.sentToGame);
        RedrawWindow(window, nullptr, nullptr, RDW_INVALIDATE | RDW_ALLCHILDREN);
        refresh();
    }

    void showChoices() {
        const auto check = [](const Control id, const bool isChecked) { SendMessageW(control(id), BM_SETCHECK, isChecked ? BST_CHECKED : BST_UNCHECKED, 0); };
        check(EveryoneBox, selection.onEveryone);
        check(InspectBox, selection.inspects);
        check(HoldBox, selection.holdsLikeCs);
        check(TitleScreenBox, selection.titleScreen);
        SendMessageW(control(SizeSlider), TBM_SETPOS, TRUE, selection.knifeSize);
        SendMessageW(control(FovSlider), TBM_SETPOS, TRUE, selection.handFov);
    }

    /// The player may also choose in the menu of the game.
    void followGame() {
        const auto time = Wardrobe::lastChange();
        if (time == knownChoice || GetCapture() != nullptr) return; // Not while a slider moves
        knownChoice = time;
        const Cosmetics::Selection before = std::exchange(selection, Wardrobe::load());
        if (selection == before) return;
        showChoices();
        showPerformance();
        RedrawWindow(window, nullptr, nullptr, RDW_INVALIDATE | RDW_ALLCHILDREN);
    }

    void chooseRandomly() {
        static std::mt19937 generator(std::random_device{}());
        selection.chooseRandomly(generator);
        saveSelection();
    }

    void removeAll() {
        for (size_t slot = 0; slot < Cosmetics::slotCount; slot++) selection.set(static_cast<Slot>(slot), nullptr);
        saveSelection();
    }

    // ---- The outfits

    void redrawOutfits() {
        for (size_t i = 0; i < kept.size(); i++) redraw(FirstKept + static_cast<int>(i));
        for (size_t i = 0; i < readyOutfits.size(); i++) redraw(FirstReady + static_cast<int>(i));
    }

    void sayAboutOutfits(const wchar_t* text) {
        setText(control(OutfitLabel), text);
        redrawOutfits();
    }

    bool saveKept() {
        try {
            Wardrobe::saveOutfits(kept);
            return true;
        } catch (const std::exception& e) {
            writeError(toWide(e.what()));
            sayAboutOutfits(texts.outfitFailed);
            return false;
        }
    }

    void wearCode(const std::string& code, const wchar_t* message) {
        if (!selection.wear(code)) return sayAboutOutfits(texts.codeWrong);
        saveSelection();
        showChoices();
        sayAboutOutfits(message);
    }

    /// Puts an outfit on, or keeps the current one when the place is free.
    void useKept(const size_t place) {
        keptChosen = place;
        if (kept[place]) return wearCode(kept[place]->toCode(), texts.outfitWorn);
        if (selection.isEmpty()) return sayAboutOutfits(texts.outfitEmpty);
        kept[place] = selection;
        if (saveKept()) sayAboutOutfits(texts.outfitKept);
        else kept[place].reset();
    }

    void forgetKept() {
        if (!keptChosen || !kept[*keptChosen]) return sayAboutOutfits(texts.outfitNotChosen);
        const auto before = std::exchange(kept[*keptChosen], std::nullopt);
        if (saveKept()) sayAboutOutfits(texts.outfitForgotten);
        else kept[*keptChosen] = before;
    }

    void copyCode() {
        if (selection.isEmpty()) return sayAboutOutfits(texts.outfitEmpty);
        const std::wstring code = toWide(selection.toCode());
        if (!OpenClipboard(window)) return;
        EmptyClipboard();
        const size_t size = (code.size() + 1) * sizeof(wchar_t);
        if (const HGLOBAL memory = GlobalAlloc(GMEM_MOVEABLE, size)) {
            std::memcpy(GlobalLock(memory), code.c_str(), size);
            GlobalUnlock(memory);
            if (SetClipboardData(CF_UNICODETEXT, memory)) sayAboutOutfits(texts.codeCopied);
            else GlobalFree(memory); // Otherwise it belongs to Windows
        }
        CloseClipboard();
    }

    void pasteCode() {
        std::string code;
        if (!OpenClipboard(window)) return;
        if (const HANDLE memory = GetClipboardData(CF_UNICODETEXT)) {
            if (const auto* text = static_cast<const wchar_t*>(GlobalLock(memory))) {
                const size_t length = std::min<size_t>(wcsnlen(text, GlobalSize(memory) / sizeof(wchar_t)), 4000);
                for (size_t i = 0; i < length; i++) code += text[i] < 128 ? static_cast<char>(text[i]) : '?';
                GlobalUnlock(memory);
            }
        }
        CloseClipboard();
        wearCode(code, texts.codeWorn);
    }

    void drawOutfit(const Drawing::Canvas& canvas, const std::optional<Cosmetics::Selection>& outfit, const wchar_t* name, Drawing::ButtonState state) {
        static std::map<std::pair<std::string, LONG>, Image> known;
        const Image* picture = nullptr;
        if (outfit) {
            const auto [place, isNew] = known.try_emplace({outfit->toCode() + std::to_string(Cosmetics::customCapeVersion()), canvas.area.bottom});
            if (isNew) place->second = Preview::player(*outfit, canvas.area.right - scaled(8), canvas.area.bottom - scaled(28), outfit->get(Slot::Back) || outfit->get(Slot::Cape) ? 150.f : -28.f, 0.6f);
            picture = &place->second;
        }
        state.chosen = outfit && outfit->looksLike(selection);
        Drawing::outfit(canvas, picture, outfit ? name : texts.keepOutfit, fonts, state, dpi);
    }

    // ---- What makes the game faster

    void showPerformance() {
        const GameSettings::Wanted wanted = GameSettings::wanted();
        const auto check = [](const Control id, const bool isChecked) {
            SendMessageW(control(id), BM_SETCHECK, isChecked ? BST_CHECKED : BST_UNCHECKED, 0);
            redraw(id);
        };
        const bool isShort = wanted.chunks > 0 && wanted.chunks <= megaChunks;
        check(MegaBox, wanted.light && isShort && selection.fewerParticles);
        check(LightBox, wanted.light);
        check(ParticlesBox, selection.fewerParticles);
        SendMessageW(control(DistanceSlider), TBM_SETPOS, TRUE, wanted.chunks > 0 ? wanted.chunks : noLimit);
        redraw(DistanceSlider);
    }

    /// Returns false when the settings of the game could not be changed.
    bool changePerformance(const GameSettings::Wanted& wanted, const Control by) {
        const GameSettings::Result result = GameSettings::apply(wanted);
        using enum GameSettings::Result;
        if (refusal) redraw(refusedBy);
        refusal = result == Done           ? nullptr
                  : result == GameOpen     ? texts.lightGameOpen
                  : result == NeverStarted ? texts.lightNeverStarted
                                           : texts.lightFailed;
        refusedBy = by;
        refusalEnd = Clock::now() + 6s;
        showPerformance();
        return result == Done;
    }

    void toggleMega() {
        const bool isOn = SendMessageW(control(MegaBox), BM_GETCHECK, 0, 0) == BST_CHECKED;
        GameSettings::Wanted wanted = GameSettings::wanted();
        if (isOn) wanted = {};
        else wanted = {.light = true, .chunks = wanted.chunks > 0 ? std::min(wanted.chunks, megaChunks) : megaChunks};
        if (!changePerformance(wanted, MegaBox)) return;
        selection.fewerParticles = !isOn;
        saveSelection();
        showPerformance();
    }

    void changeDistance() {
        const int chunks = static_cast<int>(SendMessageW(control(DistanceSlider), TBM_GETPOS, 0, 0));
        GameSettings::Wanted wanted = GameSettings::wanted();
        wanted.chunks = chunks == noLimit ? 0 : chunks;
        if (wanted != GameSettings::wanted()) changePerformance(wanted, MegaBox);
    }

    // ---- The window

    /// The knives have settings of their own, in place of the ones for the other cosmetics.
    void showSettingsOfCategory() {
        const bool isKnife = category == Slot::Knife || category == Slot::Finish, isVisible = page == Page::Cosmetics;
        const auto show = [&](const Control id, const bool isWanted) { ShowWindow(control(id), isVisible && isWanted ? SW_SHOWNA : SW_HIDE); };
        show(EveryoneBox, !isKnife);
        show(HoldBox, isKnife);
        show(SizeSlider, isKnife);
        show(FovSlider, isKnife);
        const auto place = std::ranges::find(places, PreviewBox, &Place::id);
        SetWindowPos(control(PreviewBox), nullptr, 0, 0, scaled(place->width), scaled(isKnife ? 266 : place->height), SWP_NOZORDER | SWP_NOACTIVATE | SWP_NOMOVE);
    }

    void showPage(const Page wanted) {
        page = wanted;
        drawBackdrop();
        const auto show = [](const int id, const bool isVisible) { ShowWindow(control(id), isVisible ? SW_SHOWNA : SW_HIDE); };
        for (const Place& place : places) show(place.id, place.page == page && (place.id != SourceLink || *sourceUrl));
        showSettingsOfCategory();
        showUpdate(); // Only when there is one
        for (size_t i = 0; i < Install::versions.size(); i++) show(FirstVersion + static_cast<int>(i), page == Page::Home);
        for (size_t i = 0; i < outfitSlots.size(); i++) show(FirstOutfit + static_cast<int>(i), page == Page::Home);
        for (size_t i = 0; i < Cosmetics::slotCount; i++) show(FirstCategory + static_cast<int>(i), page == Page::Cosmetics);
        for (size_t i = 0; i < kept.size(); i++) show(FirstKept + static_cast<int>(i), page == Page::Outfits);
        for (size_t i = 0; i < readyOutfits.size(); i++) show(FirstReady + static_cast<int>(i), page == Page::Outfits);
        if (page == Page::Outfits) setText(control(OutfitLabel), texts.outfitHelp);
        if (page == Page::Cosmetics || page == Page::Home) SetTimer(window, previewTimer, 40, nullptr);
        else KillTimer(window, previewTimer);
        // The keyboard must not stay on something that has disappeared
        if (const HWND focus = GetFocus(); IsWindowVisible(window) && (focus == window || !IsWindowVisible(focus))) SetFocus(control(NavigationHome + static_cast<int>(page)));
        RedrawWindow(window, nullptr, nullptr, RDW_INVALIDATE | RDW_ALLCHILDREN);
    }

    void showCategory(const Slot slot) {
        category = slot;
        searched.clear();
        SetWindowTextW(control(SearchEdit), L"");
        previewYaw = isBehind(slot) ? 155.f : -28.f;
        createCards();
        if (page != Page::Cosmetics) showPage(Page::Cosmetics);
        else {
            showSettingsOfCategory();
            RedrawWindow(window, nullptr, nullptr, RDW_INVALIDATE | RDW_ALLCHILDREN); // What was behind the settings that are gone
        }
        for (size_t i = 0; i < Cosmetics::slotCount; i++) redraw(FirstCategory + static_cast<int>(i));
        redraw(PreviewBox);
    }

    /// Copies what is behind a control, so that it seems transparent.
    void startFromBackdrop(const Drawing::Canvas& canvas, const HWND target) {
        POINT corner{};
        MapWindowPoints(target, window, &corner, 1);
        BitBlt(canvas.dc, 0, 0, canvas.area.right, canvas.area.bottom, backdrop->dc, corner.x, corner.y, SRCCOPY);
    }

    /// What is written on the key that shows the knife.
    std::wstring keyLabel() {
        if (isChoosingKey) return texts.inspectWait;
        if (selection.inspectKey == 0) return texts.inspectSneak;
        wchar_t name[32]{};
        const UINT code = MapVirtualKeyW(static_cast<UINT>(selection.inspectKey), MAPVK_VK_TO_VSC_EX);
        const LONG extended = (code & 0xFF00) != 0 ? 1 << 24 : 0;
        if (GetKeyNameTextW(static_cast<LONG>((code & 0xFF) << 16) | extended, name, static_cast<int>(std::size(name))) > 0) return name;
        return L"N° " + std::to_wstring(selection.inspectKey);
    }

    void drawButton(const Drawing::Canvas& canvas, const int id, const wchar_t* text, Drawing::ButtonState state) {
        using Drawing::Icon;
        switch (id) {
            case PlayButton: return Drawing::playButton(canvas, text, fonts.button, state, dpi);
            case UpdateButton: return Drawing::updateButton(canvas, text, static_cast<float>(updateProgress.value_or(0)) / 100, fonts.text, state, dpi);
            case NavigationHome: state.chosen = page == Page::Home; return Drawing::navigation(canvas, Icon::Home, text, fonts.text, state, dpi);
            case NavigationCosmetics: state.chosen = page == Page::Cosmetics; return Drawing::navigation(canvas, Icon::Hanger, text, fonts.text, state, dpi);
            case NavigationOutfits: state.chosen = page == Page::Outfits; return Drawing::navigation(canvas, Icon::Shirt, text, fonts.text, state, dpi);
            case NavigationPerformance: state.chosen = page == Page::Performance; return Drawing::navigation(canvas, Icon::Bolt, text, fonts.text, state, dpi);
            case NavigationSettings: state.chosen = page == Page::Settings; return Drawing::navigation(canvas, Icon::Gear, text, fonts.text, state, dpi);
            case HomeRandom: return Drawing::button(canvas, Icon::Dice, text, fonts.text, state, dpi);
            case HomeOutfits: return Drawing::button(canvas, Icon::Shirt, text, fonts.text, state, dpi);
            case InspectKey: return Drawing::key(canvas, keyLabel().c_str(), isChoosingKey, fonts.text, state, dpi);
            case RandomButton: return Drawing::button(canvas, Icon::Dice, text, fonts.text, state, dpi);
            case ClearButton: return Drawing::button(canvas, Icon::Cross, text, fonts.text, state, dpi);
            case CopyButton: return Drawing::button(canvas, Icon::Hanger, text, fonts.text, state, dpi);
            case PasteButton: return Drawing::button(canvas, Icon::Download, text, fonts.text, state, dpi);
            case ForgetButton: return Drawing::button(canvas, Icon::Cross, text, fonts.text, state, dpi);
            case MegaBox: return Drawing::option(canvas, text, refusal && refusedBy == id ? refusal : texts.megaDetails, fonts, true, state, dpi);
            case LightBox: return Drawing::option(canvas, text, refusal && refusedBy == id ? refusal : state.chosen ? texts.lightOn : texts.lightOff, fonts, true, state, dpi);
            case ParticlesBox: return Drawing::option(canvas, text, texts.particlesDetails, fonts, true, state, dpi);
            case CardLink: return Drawing::option(canvas, text, texts.cardDetails, fonts, false, state, dpi);
            case DistanceSlider: {
                const int chunks = static_cast<int>(SendMessageW(control(id), TBM_GETPOS, 0, 0));
                const std::wstring value = chunks == noLimit ? texts.distanceOfGame : std::to_wstring(chunks) + texts.chunks;
                return Drawing::slider(canvas, text, value.c_str(), static_cast<float>(chunks - GameSettings::smallestDistance) / (noLimit - GameSettings::smallestDistance), fonts, state, dpi);
            }
            case EveryoneBox: return Drawing::option(canvas, text, texts.everyoneDetails, fonts, true, state, dpi);
            case InspectBox: return Drawing::option(canvas, text, texts.inspectDetails, fonts, true, state, dpi);
            case HoldBox: return Drawing::option(canvas, text, texts.holdDetails, fonts, true, state, dpi);
            case SizeSlider: {
                constexpr float range = Cosmetics::Selection::largestKnifeSize - Cosmetics::Selection::smallestKnifeSize;
                const std::wstring value = std::to_wstring(selection.knifeSize) + L" %";
                return Drawing::slider(canvas, text, value.c_str(), static_cast<float>(selection.knifeSize - Cosmetics::Selection::smallestKnifeSize) / range, fonts, state, dpi);
            }
            case FovSlider: {
                constexpr float range = Cosmetics::Selection::largestHandFov - Cosmetics::Selection::smallestHandFov;
                const std::wstring value = std::to_wstring(selection.handFov) + L"°";
                return Drawing::slider(canvas, text, value.c_str(), static_cast<float>(selection.handFov - Cosmetics::Selection::smallestHandFov) / range, fonts, state, dpi);
            }
            case TitleScreenBox: return Drawing::option(canvas, text, texts.titleScreenDetails, fonts, true, state, dpi);
            case UpdatesBox: return Drawing::option(canvas, text, texts.updatesDetails, fonts, true, state, dpi);
            case SearchLink: return Drawing::option(canvas, text, describeSearch().c_str(), fonts, false, state, dpi);
            case ThemeLink: return Drawing::option(canvas, text, texts.themes[theme], fonts, false, state, dpi);
            case AccountLink: return Drawing::option(canvas, text, accountName.empty() ? texts.accountNone : (texts.accountKnown + accountName).c_str(), fonts, false, state, dpi);
            case FolderLink: return Drawing::option(canvas, text, texts.folderDetails, fonts, false, state, dpi);
            case SourceLink: return Drawing::option(canvas, text, texts.sourceDetails, fonts, false, state, dpi);
            default: break;
        }
        if (id >= FirstCard) {
            if (id - FirstCard >= cardCount()) return;
            const auto [slot, item] = cards[static_cast<size_t>(id - FirstCard)];
            state.chosen = selection.get(slot) == item;
            Drawing::card(canvas, item ? &thumbnail(slot, *item, scaled(84)) : nullptr, text, nullptr, fonts, state, dpi);
        } else if (id >= FirstReady) {
            const ReadyOutfit& ready = readyOutfits[static_cast<size_t>(id - FirstReady)];
            Cosmetics::Selection outfit;
            outfit.wear(ready.code);
            drawOutfit(canvas, outfit, text, state);
        } else if (id >= FirstKept) {
            drawOutfit(canvas, kept[static_cast<size_t>(id - FirstKept)], text, state);
        } else if (id >= FirstCategory) {
            const Slot slot = static_cast<Slot>(id - FirstCategory);
            state.chosen = slot == category && searched.empty();
            Drawing::category(canvas, text, selection.get(slot) != nullptr, fonts.text, state, dpi);
        } else if (id >= FirstVersion && id < FirstOutfit) {
            state.chosen = version == static_cast<size_t>(id - FirstVersion);
            Drawing::version(canvas, text, fonts.text, state, dpi);
        } else if (id >= FirstOutfit) {
            const Slot slot = outfitSlots[static_cast<size_t>(id - FirstOutfit)];
            const Item* item = selection.get(slot);
            Drawing::card(canvas, item ? &thumbnail(slot, *item, scaled(96)) : nullptr, nameOf(slot, item).c_str(), text, fonts, state, dpi);
        }
    }

    /// One step of the lights. The timer stops when all of them are where they must be.
    void moveGlows() {
        bool isMoving = false;
        for (auto light = glows.begin(); light != glows.end();) {
            auto& [target, glow] = *light;
            if (!IsWindow(target)) {
                light = glows.erase(light);
                continue;
            }
            POINT cursor{};
            GetCursorPos(&cursor);
            const float wanted = WindowFromPoint(cursor) == target && IsWindowEnabled(target) ? 1.f : 0.f;
            if (glow != wanted) {
                glow = wanted > glow ? std::min(wanted, glow + 0.17f) : std::max(wanted, glow - 0.1f);
                InvalidateRect(target, nullptr, FALSE);
                isMoving = isMoving || glow != wanted;
            }
            ++light;
        }
        if (!isMoving) KillTimer(window, glowTimer);
    }

    /// Everything is a control of Windows with our own look: the keyboard and the screen readers work with them.
    LRESULT drawControl(const NMCUSTOMDRAW& draw) {
        if (draw.dwDrawStage != CDDS_PREPAINT) return CDRF_DODEFAULT;

        const HWND target = draw.hdr.hwndFrom;
        // The light comes and goes softly
        const bool isHovered = (draw.uItemState & CDIS_HOT) != 0;
        float& glow = glows[target];
        const float wanted = isHovered ? 1.f : 0.f;
        if (glow != wanted) SetTimer(window, glowTimer, 15, nullptr);

        const Drawing::ButtonState state{
            .hovered = isHovered,
            .pressed = (draw.uItemState & CDIS_SELECTED) != 0,
            .disabled = (draw.uItemState & CDIS_DISABLED) != 0 || !IsWindowEnabled(target),
            .focused = GetFocus() == target && (SendMessageW(target, WM_QUERYUISTATE, 0, 0) & UISF_HIDEFOCUS) == 0,
            .chosen = SendMessageW(target, BM_GETCHECK, 0, 0) == BST_CHECKED,
            .glow = glow,
        };

        wchar_t text[128]{};
        GetWindowTextW(target, text, static_cast<int>(std::size(text)));

        RECT area;
        GetClientRect(target, &area);
        const Drawing::Canvas canvas(draw.hdc, area.right, area.bottom);
        startFromBackdrop(canvas, target);
        drawButton(canvas, static_cast<int>(draw.hdr.idFrom), text, state);
        BitBlt(draw.hdc, 0, 0, area.right, area.bottom, canvas.dc, 0, 0, SRCCOPY);
        return CDRF_SKIPDEFAULT;
    }

    void drawLabel(const DRAWITEMSTRUCT& draw) {
        const Drawing::Canvas canvas(draw.hDC, draw.rcItem.right, draw.rcItem.bottom);
        startFromBackdrop(canvas, draw.hwndItem);
        if (draw.CtlID == PreviewBox) {
            drawPreview(canvas);
        } else if (draw.CtlID == HomePreview) { // In front of the scenery
            Drawing::picture(canvas, canvas.area, Preview::player(selection, canvas.area.right, canvas.area.bottom, previewYaw, animationTime()));
        } else {
            wchar_t text[256]{};
            GetWindowTextW(draw.hwndItem, text, static_cast<int>(std::size(text)));
            const bool isStatus = draw.CtlID == StatusLabel;
            Drawing::write(canvas, text, canvas.area, isStatus ? fonts.text : fonts.details, isStatus ? Drawing::text : Drawing::faintText,
                           DT_CENTER | (draw.CtlID == HintLabel || draw.CtlID == MeasureLabel || draw.CtlID == OutfitLabel ? DT_WORDBREAK : DT_SINGLELINE | DT_VCENTER));
        }
        BitBlt(draw.hDC, 0, 0, canvas.area.right, canvas.area.bottom, canvas.dc, 0, 0, SRCCOPY);
    }

    void createFonts() {
        for (const HFONT font : {fonts.title, fonts.heading, fonts.button, fonts.text, fonts.details}) if (font) DeleteObject(font);
        const auto create = [](const int size, const int weight) {
            return CreateFontW(-scaled(size), 0, 0, 0, weight, FALSE, FALSE, FALSE, DEFAULT_CHARSET, OUT_DEFAULT_PRECIS,
                               CLIP_DEFAULT_PRECIS, CLEARTYPE_QUALITY, DEFAULT_PITCH, L"Segoe UI");
        };
        fonts = {.title = create(28, FW_BOLD), .heading = create(18, FW_SEMIBOLD), .button = create(24, FW_BOLD), .text = create(14, FW_SEMIBOLD), .details = create(12, FW_NORMAL)};
    }

    void layout() {
        createFonts();
        const auto place = [](const int id, const int x, const int y, const int width, const int height) {
            SetWindowPos(control(id), nullptr, scaled(x), scaled(y), scaled(width), scaled(height), SWP_NOZORDER | SWP_NOACTIVATE);
        };
        for (const Place& item : places) place(item.id, contentLeft + item.x, item.y, item.width, item.height);
        for (int i = 0; i < 5; i++) place(NavigationHome + i, 12, 92 + 52 * i, sideWidth - 24, 44);
        for (int i = 0; i < static_cast<int>(kept.size()); i++) place(FirstKept + i, contentLeft + 100 + 141 * (i % 6), 84 + 140 * (i / 6), 131, 132);
        for (int i = 0; i < static_cast<int>(readyOutfits.size()); i++) place(FirstReady + i, contentLeft + 100 + 141 * i, 450, 131, 132);
        SendMessageW(control(SearchEdit), WM_SETFONT, reinterpret_cast<WPARAM>(fonts.text), TRUE);
        for (int i = 0; i < static_cast<int>(Install::versions.size()); i++) place(FirstVersion + i, contentLeft + 100 + 231 * i, 268, 221, 32);
        for (int i = 0; i < static_cast<int>(outfitSlots.size()); i++) place(FirstOutfit + i, contentLeft + 100 + 213 * i, 412, 197, 148);
        for (int i = 0; i < static_cast<int>(Cosmetics::slotCount); i++) place(FirstCategory + i, contentLeft + 96, 84 + 40 * i, 156, 36);
        createCards();
        showPage(page);
    }

    /// The key that shows the knife: once it is clicked, the next press on the keyboard is the answer.
    LRESULT CALLBACK keyProcedure(const HWND target, const UINT message, const WPARAM wParam, const LPARAM lParam, UINT_PTR, DWORD_PTR) {
        if (message == WM_NCDESTROY) RemoveWindowSubclass(target, &keyProcedure, 0);
        if (isChoosingKey) {
            if (message == WM_GETDLGCODE) return DLGC_WANTALLKEYS | DLGC_WANTARROWS | DLGC_WANTTAB;
            if (message == WM_KILLFOCUS) isChoosingKey = false;
            if (message == WM_KEYUP || message == WM_CHAR || message == WM_SYSKEYUP) return 0;
            if (message == WM_KEYDOWN || message == WM_SYSKEYDOWN) {
                isChoosingKey = false;
                selection.inspectKey = wParam == VK_ESCAPE ? 0 : static_cast<int>(wParam);
                if (!selection.inspects) {
                    selection.inspects = true;
                    SendMessageW(control(InspectBox), BM_SETCHECK, BST_CHECKED, 0);
                }
                saveSelection();
                return 0;
            }
        }
        return DefSubclassProc(target, message, wParam, lParam);
    }

    /// Follows the mouse wherever the player clicks: a slider of Windows only moves by steps outside of its handle.
    LRESULT CALLBACK sliderProcedure(const HWND target, const UINT message, const WPARAM wParam, const LPARAM lParam, UINT_PTR, const DWORD_PTR usual) {
        const auto tell = [&](const int kind) { SendMessageW(window, WM_HSCROLL, MAKEWPARAM(kind, SendMessageW(target, TBM_GETPOS, 0, 0)), reinterpret_cast<LPARAM>(target)); };
        switch (message) {
            case WM_LBUTTONDOWN:
                SetFocus(target);
                SetCapture(target);
                [[fallthrough]];
            case WM_MOUSEMOVE:
                if (GetCapture() == target) {
                    RECT area;
                    GetClientRect(target, &area);
                    const int margin = scaled(Drawing::sliderMargin), low = static_cast<int>(SendMessageW(target, TBM_GETRANGEMIN, 0, 0)), high = static_cast<int>(SendMessageW(target, TBM_GETRANGEMAX, 0, 0));
                    const float part = std::clamp(static_cast<float>(GET_X_LPARAM(lParam) - margin) / static_cast<float>(area.right - 2 * margin), 0.f, 1.f);
                    SendMessageW(target, TBM_SETPOS, TRUE, low + std::lround(part * static_cast<float>(high - low)));
                    tell(TB_THUMBTRACK);
                }
                return 0;
            case WM_LBUTTONUP:
                if (GetCapture() == target) {
                    ReleaseCapture();
                    tell(TB_ENDTRACK);
                }
                return 0;
            case WM_LBUTTONDBLCLK: // Back to the one of the game
                SendMessageW(target, TBM_SETPOS, TRUE, static_cast<LPARAM>(usual));
                tell(TB_ENDTRACK);
                return 0;
            case WM_NCDESTROY:
                RemoveWindowSubclass(target, &sliderProcedure, 0);
                break;
            default:
                break;
        }
        return DefSubclassProc(target, message, wParam, lParam);
    }

    void createControls() {
        const auto create = [](const wchar_t* type, const wchar_t* text, const DWORD style, const int id) {
            return CreateWindowExW(type == gridClass ? WS_EX_CONTROLPARENT : 0, type, text, WS_CHILD | style, 0, 0, 0, 0, window,
                                   reinterpret_cast<HMENU>(static_cast<INT_PTR>(id)), GetModuleHandleW(nullptr), nullptr);
        };
        constexpr DWORD button = WS_TABSTOP | BS_PUSHBUTTON, box = WS_TABSTOP | BS_CHECKBOX, label = SS_OWNERDRAW | SS_NOPREFIX;
        create(L"BUTTON", texts.home, button | WS_VISIBLE, NavigationHome);
        create(L"BUTTON", texts.cosmetics, button | WS_VISIBLE, NavigationCosmetics);
        create(L"BUTTON", texts.outfits, button | WS_VISIBLE, NavigationOutfits);
        create(L"BUTTON", texts.performance, button | WS_VISIBLE, NavigationPerformance);
        create(L"BUTTON", texts.settings, button | WS_VISIBLE, NavigationSettings);

        create(L"STATIC", texts.closed, label, StatusLabel);
        create(L"BUTTON", texts.play, WS_TABSTOP | BS_DEFPUSHBUTTON, PlayButton);
        for (size_t i = 0; i < Install::versions.size(); i++) {
            const Install::Version& each = Install::versions[i];
            const HWND choice = create(L"BUTTON", (std::wstring(L"Minecraft ") + each.name + (each.isInMaintenance ? texts.maintenance : each.isReady() ? L"" : texts.soon)).c_str(), button, FirstVersion + static_cast<int>(i));
            EnableWindow(choice, each.isReady());
        }
        create(L"BUTTON", texts.update, button, UpdateButton);
        for (size_t i = 0; i < outfitSlots.size(); i++) create(L"BUTTON", nameOf(info(outfitSlots[i]).name).c_str(), button, FirstOutfit + static_cast<int>(i));
        create(L"STATIC", texts.notice, label, NoticeLabel);

        for (size_t i = 0; i < Cosmetics::slotCount; i++) create(L"BUTTON", nameOf(Cosmetics::allSlots()[i].name).c_str(), button, FirstCategory + static_cast<int>(i));
        create(L"BUTTON", texts.random, button, RandomButton);
        create(L"BUTTON", texts.removeAll, button, ClearButton);
        grid = create(gridClass, L"", WS_CLIPCHILDREN, Grid);
        create(L"STATIC", L"", label, PreviewBox);
        create(L"STATIC", L"", label, HomePreview);
        create(L"BUTTON", texts.random, button, HomeRandom);
        create(L"BUTTON", texts.outfits, button, HomeOutfits);
        create(L"STATIC", texts.dragToTurn, label, HintLabel);
        SendMessageW(create(L"EDIT", L"", WS_TABSTOP | ES_AUTOHSCROLL, SearchEdit), EM_SETCUEBANNER, TRUE, reinterpret_cast<LPARAM>(texts.search));
        SendMessageW(control(SearchEdit), EM_LIMITTEXT, 40, 0);
        for (size_t i = 0; i < kept.size(); i++) create(L"BUTTON", (texts.outfit + std::to_wstring(i + 1)).c_str(), button, FirstKept + static_cast<int>(i));
        create(L"BUTTON", texts.copyCode, button, CopyButton);
        create(L"BUTTON", texts.pasteCode, button, PasteButton);
        create(L"BUTTON", texts.forgetOutfit, button, ForgetButton);
        create(L"STATIC", texts.outfitHelp, label, OutfitLabel);
        for (size_t i = 0; i < readyOutfits.size(); i++) create(L"BUTTON", nameOf(readyOutfits[i].name).c_str(), button, FirstReady + static_cast<int>(i));
        create(L"BUTTON", texts.everyoneTitle, box, EveryoneBox);
        create(L"BUTTON", texts.holdTitle, box, HoldBox);
        create(L"BUTTON", texts.inspectTitle, box, InspectBox);
        SetWindowSubclass(create(L"BUTTON", texts.inspectSneak, button, InspectKey), &keyProcedure, 0, 0);
        const auto createSlider = [&](const Control id, const wchar_t* text, const int low, const int high, const int usual, const int step) {
            const HWND slider = create(TRACKBAR_CLASSW, text, WS_TABSTOP | TBS_NOTICKS | TBS_FIXEDLENGTH, id);
            SendMessageW(slider, TBM_SETRANGE, FALSE, MAKELPARAM(low, high));
            SendMessageW(slider, TBM_SETPAGESIZE, 0, step);
            SetWindowSubclass(slider, &sliderProcedure, 0, static_cast<DWORD_PTR>(usual));
            return slider;
        };
        SendMessageW(createSlider(SizeSlider, texts.knifeSize, Cosmetics::Selection::smallestKnifeSize, Cosmetics::Selection::largestKnifeSize, Cosmetics::Selection::usualKnifeSize, 5), TBM_SETPOS, TRUE, selection.knifeSize);
        SendMessageW(createSlider(FovSlider, texts.handFov, Cosmetics::Selection::smallestHandFov, Cosmetics::Selection::largestHandFov, Cosmetics::Selection::usualHandFov, 5), TBM_SETPOS, TRUE, selection.handFov);

        create(L"BUTTON", texts.megaTitle, box, MegaBox);
        create(L"BUTTON", texts.lightTitle, box, LightBox);
        createSlider(DistanceSlider, texts.distanceTitle, GameSettings::smallestDistance, noLimit, noLimit, 2);
        create(L"BUTTON", texts.particlesTitle, box, ParticlesBox);
        create(L"BUTTON", texts.cardTitle, button, CardLink);
        create(L"STATIC", texts.measure, label, MeasureLabel);
        create(L"BUTTON", texts.titleScreenTitle, box, TitleScreenBox);
        create(L"BUTTON", texts.updatesTitle, box, UpdatesBox);
        create(L"BUTTON", texts.searchTitle, button, SearchLink);
        create(L"BUTTON", texts.folder, button, FolderLink);
        create(L"BUTTON", texts.themeTitle, button, ThemeLink);
        if (Account::isAvailable()) {
            create(L"BUTTON", texts.accountTitle, button, AccountLink);
            showAccount();
        }
        create(L"BUTTON", texts.source, button, SourceLink);

        showChoices();
        SendMessageW(control(UpdatesBox), BM_SETCHECK, Updater::isAllowed() ? BST_CHECKED : BST_UNCHECKED, 0);
        showPerformance();
    }

    void searchOrUpdate() {
        if (!newVersion) return lookForUpdates();
        showPage(Page::Home); // Where the progress is
        if (IsWindowEnabled(control(UpdateButton))) update();
    }

    void onButton(const int id) {
        const auto toggle = [&](bool& value) {
            value = !value;
            SendMessageW(control(id), BM_SETCHECK, value ? BST_CHECKED : BST_UNCHECKED, 0);
            saveSelection();
        };
        switch (id) {
            case PlayButton: return play();
            case NavigationHome: return showPage(Page::Home);
            case NavigationCosmetics: return showPage(Page::Cosmetics);
            case NavigationOutfits: return showPage(Page::Outfits);
            case CopyButton: return copyCode();
            case PasteButton: return pasteCode();
            case ForgetButton: return forgetKept();
            case NavigationPerformance: return showPage(Page::Performance);
            case NavigationSettings: return showPage(Page::Settings);
            case HomeRandom:
            case RandomButton: return chooseRandomly();
            case HomeOutfits: return showPage(Page::Outfits);
            case InspectKey:
                isChoosingKey = !isChoosingKey;
                if (isChoosingKey) showHint(texts.inspectHelp);
                return redraw(InspectKey);
            case ClearButton: return removeAll();
            case EveryoneBox: return toggle(selection.onEveryone);
            case InspectBox: return toggle(selection.inspects);
            case HoldBox: return toggle(selection.holdsLikeCs);
            case TitleScreenBox: return toggle(selection.titleScreen);
            case MegaBox: return toggleMega();
            case LightBox: {
                GameSettings::Wanted wanted = GameSettings::wanted();
                wanted.light = !wanted.light;
                changePerformance(wanted, LightBox);
                return;
            }
            case ParticlesBox:
                selection.fewerParticles = !selection.fewerParticles;
                saveSelection();
                return showPerformance();
            case CardLink: ShellExecuteW(window, L"open", L"ms-settings:display-advancedgraphics", nullptr, nullptr, SW_SHOWNORMAL); return;
            case UpdatesBox: return toggleUpdates();
            case UpdateButton: return update();
            case SearchLink: return searchOrUpdate();
            case ThemeLink: return changeTheme();
            case AccountLink: return forgetAccount();
            case FolderLink: return openFolder();
            case SourceLink: ShellExecuteW(window, L"open", sourceUrl, nullptr, nullptr, SW_SHOWNORMAL); return;
            default: break;
        }
        if (id >= FirstCard) {
            if (id - FirstCard >= cardCount()) return;
            const auto [slot, item] = cards[static_cast<size_t>(id - FirstCard)];
            if (slot != category) { // Found with the search: the preview shows it
                category = slot;
                previewYaw = isBehind(slot) ? 155.f : -28.f;
                showSettingsOfCategory();
            }
            // The first click on the cape of the player asks for its picture, and so does a click when it is worn already
            if (item && Cosmetics::isCustomCape(*item)) {
                if ((!Cosmetics::hasCustomCape() || selection.get(slot) == item) && !chooseCape()) return;
                showHint(texts.capeAgain);
            }
            selection.set(slot, item);
            // A skin needs a knife to be seen
            if (slot == Slot::Finish && item && !selection.get(Slot::Knife)) selection.set(Slot::Knife, &info(Slot::Knife).items.front());
            saveSelection();
        } else if (id >= FirstReady) {
            wearCode(readyOutfits[static_cast<size_t>(id - FirstReady)].code, texts.outfitWorn);
        } else if (id >= FirstKept) {
            useKept(static_cast<size_t>(id - FirstKept));
        } else if (id >= FirstCategory) {
            showCategory(static_cast<Slot>(id - FirstCategory));
        } else if (id >= FirstVersion && id < FirstOutfit) {
            chooseVersion(static_cast<size_t>(id - FirstVersion));
        } else if (id >= FirstOutfit) {
            showCategory(outfitSlots[static_cast<size_t>(id - FirstOutfit)]);
        }
    }

    LRESULT CALLBACK gridProcedure(const HWND target, const UINT message, const WPARAM wParam, const LPARAM lParam) {
        switch (message) {
            case WM_COMMAND:
                if (HIWORD(wParam) == BN_CLICKED) onButton(LOWORD(wParam));
                if (HIWORD(wParam) == BN_SETFOCUS) { // Reached with the keyboard: it must be visible
                    const int row = (LOWORD(wParam) - FirstCard) / cardColumns * scaled(cardHeight + cardGap);
                    if (row < gridScroll) scrollTo(row);
                    else if (row + scaled(cardHeight) > gridScroll + scrollTrack().bottom) scrollTo(row + scaled(cardHeight) - scrollTrack().bottom);
                }
                return 0;

            case WM_NOTIFY:
                return SendMessageW(window, message, wParam, lParam);

            case WM_LBUTTONDOWN: {
                const POINT place{GET_X_LPARAM(lParam), GET_Y_LPARAM(lParam)};
                if (scrollLimit() == 0 || place.x < scrollTrack().left - scaled(4)) return 0;
                const RECT thumb = scrollThumb();
                gridGrab = place.y >= thumb.top && place.y < thumb.bottom ? place.y - thumb.top : (thumb.bottom - thumb.top) / 2;
                SetCapture(target);
                [[fallthrough]];
            }
            case WM_MOUSEMOVE:
                if (gridGrab) {
                    const RECT thumb = scrollThumb();
                    const int room = scrollTrack().bottom - (thumb.bottom - thumb.top);
                    scrollTo((GET_Y_LPARAM(lParam) - *gridGrab) * scrollLimit() / std::max(room, 1));
                }
                return 0;
            case WM_LBUTTONUP:
                ReleaseCapture();
                return 0;
            case WM_CAPTURECHANGED:
                gridGrab.reset();
                InvalidateRect(target, nullptr, FALSE);
                return 0;

            case WM_ERASEBKGND:
                return TRUE;
            case WM_PAINT: {
                PAINTSTRUCT paint;
                BeginPaint(target, &paint);
                {
                    RECT area;
                    GetClientRect(target, &area);
                    const Drawing::Canvas canvas(paint.hdc, area.right, area.bottom);
                    startFromBackdrop(canvas, target);
                    if (scrollLimit() > 0) Drawing::scrollBar(canvas, scrollTrack(), scrollThumb(), gridGrab.has_value());
                    BitBlt(paint.hdc, 0, 0, area.right, area.bottom, canvas.dc, 0, 0, SRCCOPY);
                }
                EndPaint(target, &paint);
                return 0;
            }
            default:
                return DefWindowProcW(target, message, wParam, lParam);
        }
    }

    LRESULT CALLBACK procedure(const HWND target, const UINT message, const WPARAM wParam, const LPARAM lParam) {
        switch (message) {
            case WM_CREATE:
                window = target;
                dpi = static_cast<int>(GetDpiForWindow(window));
                loadTheme();
                loadVersion();
                if (std::error_code error; std::filesystem::exists(capeFile(), error)) Cosmetics::setCustomCape(Drawing::load(capeFile().c_str()));
                selection = Wardrobe::load();
                knownChoice = Wardrobe::lastChange();
                kept = Wardrobe::loadOutfits();
                createControls();
                layout();
                refresh();
                SetTimer(window, refreshTimer, 500, nullptr);
                return 0;

            case WM_TIMER:
                if (wParam == refreshTimer) refresh();
                else if (wParam == glowTimer) moveGlows();
                else if (!IsIconic(window)) redraw(page == Page::Home ? HomePreview : PreviewBox);
                return 0;

            case messagePrepared:
                finishPreparing(static_cast<Prepared>(wParam));
                return 0;

            case messageStep:
                if (preparing) showStep(static_cast<Step>(wParam), static_cast<int>(lParam));
                return 0;

            case messageSearchDone:
                finishSearch(static_cast<Search>(wParam), std::unique_ptr<Updater::Release>(reinterpret_cast<Updater::Release*>(lParam)));
                return 0;

            case messageUpdateProgress:
                if (updateProgress) updateProgress = static_cast<int>(wParam);
                showUpdate();
                return 0;

            case messageUpdateDone:
                finishUpdate(static_cast<UpdateResult>(wParam));
                return 0;

            case WM_COMMAND:
                if (LOWORD(wParam) == SearchEdit) {
                    if (HIWORD(wParam) != EN_CHANGE) break;
                    std::wstring text(64, L'\0');
                    text.resize(static_cast<size_t>(GetWindowTextW(control(SearchEdit), text.data(), static_cast<int>(text.size()))));
                    if (text == searched) return 0;
                    searched = text;
                    createCards();
                    if (cards.empty()) showHint(texts.nothingFound);
                    else if (hint == texts.nothingFound) hintEnd = {};
                    for (size_t i = 0; i < Cosmetics::slotCount; i++) redraw(FirstCategory + static_cast<int>(i));
                    return 0;
                }
                if (HIWORD(wParam) != BN_CLICKED) break;
                onButton(LOWORD(wParam));
                return 0;

            case WM_NOTIFY:
                if (const auto* header = reinterpret_cast<const NMHDR*>(lParam); header->code == NM_CUSTOMDRAW)
                    return drawControl(*reinterpret_cast<const NMCUSTOMDRAW*>(lParam));
                break;

            case WM_CTLCOLOREDIT: { // The box behind it is drawn with the page
                static const HBRUSH brush = CreateSolidBrush(RGB(28, 26, 36));
                SetTextColor(reinterpret_cast<HDC>(wParam), Drawing::text);
                SetBkColor(reinterpret_cast<HDC>(wParam), RGB(28, 26, 36));
                return reinterpret_cast<LRESULT>(brush);
            }

            case WM_HSCROLL:
                if (reinterpret_cast<HWND>(lParam) == control(DistanceSlider)) {
                    redraw(DistanceSlider);
                    if (LOWORD(wParam) == TB_ENDTRACK) changeDistance();
                    return 0;
                }
                if (reinterpret_cast<HWND>(lParam) == control(SizeSlider)) {
                    selection.knifeSize = static_cast<int>(SendMessageW(control(SizeSlider), TBM_GETPOS, 0, 0));
                    redraw(SizeSlider);
                } else if (reinterpret_cast<HWND>(lParam) == control(FovSlider)) {
                    selection.handFov = static_cast<int>(SendMessageW(control(FovSlider), TBM_GETPOS, 0, 0));
                    redraw(FovSlider);
                } else break;
                redraw(PreviewBox);
                if (LOWORD(wParam) == TB_ENDTRACK) saveSelection(); // And not for each step
                return 0;

            case WM_DRAWITEM:
                drawLabel(*reinterpret_cast<const DRAWITEMSTRUCT*>(lParam));
                return TRUE;

            case WM_LBUTTONDOWN: {
                const POINT place{GET_X_LPARAM(lParam), GET_Y_LPARAM(lParam)};
                RECT area;
                GetWindowRect(control(page == Page::Home ? HomePreview : PreviewBox), &area);
                MapWindowPoints(nullptr, window, reinterpret_cast<POINT*>(&area), 2);
                if ((page == Page::Cosmetics || page == Page::Home) && PtInRect(&area, place)) {
                    previewGrab = place;
                    SetCapture(window);
                }
                return 0;
            }
            case WM_MOUSEMOVE:
                if (previewGrab) {
                    const int x = GET_X_LPARAM(lParam);
                    previewYaw = std::fmod(previewYaw + static_cast<float>(x - previewGrab->x) * 0.8f * USER_DEFAULT_SCREEN_DPI / static_cast<float>(dpi), 360.f);
                    previewGrab->x = x;
                    redraw(page == Page::Home ? HomePreview : PreviewBox);
                }
                return 0;
            case WM_LBUTTONUP:
                ReleaseCapture();
                return 0;
            case WM_CAPTURECHANGED:
                previewGrab.reset();
                return 0;

            case WM_MOUSEWHEEL:
                if (page == Page::Cosmetics) scrollTo(gridScroll - GET_WHEEL_DELTA_WPARAM(wParam) * scaled(cardHeight + cardGap) / WHEEL_DELTA / 2);
                return 0;

            case WM_ERASEBKGND:
                return TRUE;

            case WM_PAINT: {
                PAINTSTRUCT paint;
                BeginPaint(window, &paint);
                BitBlt(paint.hdc, 0, 0, backdrop->area.right, backdrop->area.bottom, backdrop->dc, 0, 0, SRCCOPY);
                EndPaint(window, &paint);
                return 0;
            }

            case WM_DPICHANGED: {
                dpi = HIWORD(wParam);
                const RECT& area = *reinterpret_cast<const RECT*>(lParam);
                SetWindowPos(window, nullptr, area.left, area.top, area.right - area.left, area.bottom - area.top,
                             SWP_NOZORDER | SWP_NOACTIVATE);
                layout();
                return 0;
            }

            case WM_DESTROY:
                PostQuitMessage(0);
                return 0;

            default:
                break;
        }
        return DefWindowProcW(target, message, wParam, lParam);
    }

    bool createWindow(const HINSTANCE instance, const int show) {
        WNDCLASSEXW type{.cbSize = sizeof(type)};
        type.lpfnWndProc = &procedure;
        type.hInstance = instance;
        type.hIcon = LoadIconW(instance, MAKEINTRESOURCEW(IDI_REKACLIENT));
        type.hCursor = LoadCursorW(nullptr, IDC_ARROW);
        type.lpszClassName = windowClass;
        RegisterClassExW(&type);
        type.lpfnWndProc = &gridProcedure;
        type.lpszClassName = gridClass;
        RegisterClassExW(&type);

        constexpr DWORD style = WS_OVERLAPPED | WS_CAPTION | WS_SYSMENU | WS_MINIMIZEBOX | WS_CLIPCHILDREN;
        const UINT screenDpi = GetDpiForSystem();
        RECT area{0, 0, MulDiv(windowWidth, screenDpi, USER_DEFAULT_SCREEN_DPI), MulDiv(windowHeight, screenDpi, USER_DEFAULT_SCREEN_DPI)};
        AdjustWindowRectExForDpi(&area, style, FALSE, 0, screenDpi);
        const int width = area.right - area.left;
        const int height = area.bottom - area.top;

        RECT screen{};
        SystemParametersInfoW(SPI_GETWORKAREA, 0, &screen, 0);
        if (!CreateWindowExW(0, windowClass, L"Rekaclient Java", style, (screen.left + screen.right - width) / 2,
                             (screen.top + screen.bottom - height) / 2, width, height, nullptr, nullptr, instance, nullptr))
            return false;

        constexpr DWORD darkMode = 20, captionColor = 35; // MinGW does not know their names, which start with DWMWA
        const BOOL dark = TRUE;
        const COLORREF caption = Drawing::background;
        DwmSetWindowAttribute(window, darkMode, &dark, sizeof(dark));
        DwmSetWindowAttribute(window, captionColor, &caption, sizeof(caption)); // From Windows 11
        ShowWindow(window, show);
        return true;
    }

    /// Returns true when the launcher was already open: its window comes to the front instead.
    bool isAlreadyOpen() {
        instanceMutex = CreateMutexW(nullptr, FALSE, instanceName); // Freed with the process
        if (GetLastError() != ERROR_ALREADY_EXISTS) return false;
        if (const HWND other = FindWindowW(windowClass, nullptr)) {
            ShowWindow(other, SW_RESTORE);
            SetForegroundWindow(other);
        }
        return true;
    }
}

int WINAPI wWinMain(const HINSTANCE instance, HINSTANCE, wchar_t*, const int show) {
    if (isAlreadyOpen()) return 0;

    const INITCOMMONCONTROLSEX controls{sizeof(controls), ICC_STANDARD_CLASSES | ICC_BAR_CLASSES};
    InitCommonControlsEx(&controls);
    const Drawing::Library drawing;
    if (!createWindow(instance, show)) return 1;

    MSG message;
    while (GetMessageW(&message, nullptr, 0, 0) > 0) {
        if (IsDialogMessageW(window, &message)) continue; // Tab, Enter and Space
        TranslateMessage(&message);
        DispatchMessageW(&message);
    }
    backdrop.reset();
    return 0;
}

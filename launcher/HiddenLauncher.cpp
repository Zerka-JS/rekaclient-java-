#include "HiddenLauncher.hpp"

#include <algorithm>
#include <chrono>
#include <format>
#include <optional>
#include <utility>
#include <vector>

#include <objbase.h>
#include <uiautomation.h>

#include "Game.hpp"

using namespace std::chrono_literals;
using Clock = std::chrono::steady_clock;

namespace {
    template <typename T>
    class Com { ///< Releases what it holds
    public:
        Com() = default;
        Com(Com&& other) noexcept : object(std::exchange(other.object, nullptr)) {}
        Com& operator=(Com&& other) noexcept {
            std::swap(object, other.object);
            return *this;
        }
        ~Com() { if (object) object->Release(); }
        T* operator->() const { return object; }
        T* get() const { return object; }
        T** put() { return &object; }
        explicit operator bool() const { return object != nullptr; }
    private:
        T* object = nullptr;
    };

    struct Element {
        Com<IUIAutomationElement> element;
        CONTROLTYPEID type = 0;
        std::wstring name;
        RECT place{};
        [[nodiscard]] LONG width() const { return place.right - place.left; }
        [[nodiscard]] LONG height() const { return place.bottom - place.top; }
    };

    /// Its page only describes itself once somebody asks for it. Chromium takes this question for the one of a screen reader.
    BOOL CALLBACK wake(const HWND window, LPARAM) {
        constexpr LPARAM screenReader = 1;
        DWORD_PTR ignored = 0;
        SendMessageTimeoutW(window, WM_GETOBJECT, 0, screenReader, SMTO_ABORTIFHUNG, 200, &ignored);
        return TRUE;
    }

    std::vector<Element> read(IUIAutomation* automation, const HWND window) {
        std::vector<Element> elements;
        Com<IUIAutomationElement> root;
        Com<IUIAutomationCacheRequest> request;
        Com<IUIAutomationCondition> all;
        Com<IUIAutomationElementArray> found;
        if (FAILED(automation->CreateCacheRequest(request.put())) || FAILED(automation->CreateTrueCondition(all.put()))) return elements;
        for (const PROPERTYID property : {UIA_NamePropertyId, UIA_ControlTypePropertyId, UIA_BoundingRectanglePropertyId}) request->AddProperty(property);
        if (FAILED(automation->ElementFromHandle(window, root.put())) || !root) return elements;
        if (FAILED(root->FindAllBuildCache(TreeScope_Descendants, all.get(), request.get(), found.put())) || !found) return elements;
        int count = 0;
        found->get_Length(&count);
        for (int i = 0; i < count; i++) {
            Element each;
            BSTR name = nullptr;
            if (FAILED(found->GetElement(i, each.element.put())) || !each.element) continue;
            each.element->get_CachedControlType(&each.type);
            each.element->get_CachedBoundingRectangle(&each.place);
            if (SUCCEEDED(each.element->get_CachedName(&name)) && name) each.name = name;
            SysFreeString(name);
            elements.push_back(std::move(each));
        }
        return elements;
    }

    bool contains(const std::wstring& text, const std::wstring& part) { return FindStringOrdinal(FIND_FROMSTART, text.c_str(), static_cast<int>(text.size()), part.c_str(), static_cast<int>(part.size()), TRUE) >= 0; }

    /// Our version is written at the left of the button. The languages change its name, but not its place: it is the widest one of the line.
    const Element* findButton(const std::vector<Element>& elements, const std::wstring& version) {
        const Element* label = nullptr;
        for (const Element& each : elements) {
            if (each.width() <= 0 || each.height() <= 0 || !(contains(each.name, L"RekaClient " + version) || contains(each.name, L"rekaclient-" + version))) continue;
            if (label == nullptr || each.place.left < label->place.left || (each.place.left == label->place.left && each.width() < label->width())) label = &each;
        }
        if (label == nullptr) return nullptr;
        const LONG middle = (label->place.top + label->place.bottom) / 2;
        const Element* button = nullptr;
        for (const Element& each : elements) {
            if (each.type != UIA_ButtonControlTypeId || each.place.top > middle || each.place.bottom < middle || each.place.left < label->place.left + label->width() / 2) continue;
            if (&each == label || contains(each.name, L"RekaClient") || each.width() < 2 * each.height()) continue; // The small ones start the last worlds
            if (button == nullptr || each.width() > button->width()) button = &each;
        }
        return button;
    }

    bool press(const Element& button) {
        BOOL isEnabled = FALSE;
        if (FAILED(button.element->get_CurrentIsEnabled(&isEnabled)) || !isEnabled) return false;
        Com<IUIAutomationInvokePattern> invoke;
        return SUCCEEDED(button.element->GetCurrentPatternAs(UIA_InvokePatternId, IID_IUIAutomationInvokePattern, reinterpret_cast<void**>(invoke.put()))) && invoke && SUCCEEDED(invoke->Invoke());
    }

    std::wstring describe(const std::vector<Element>& elements) {
        std::wstring text = std::format(L"{} elements", elements.size());
        int count = 0;
        for (const Element& each : elements) {
            if (each.name.empty() || (each.type != UIA_ButtonControlTypeId && !contains(each.name, L"rekaclient")) || ++count > 60) continue;
            text += std::format(L"\r\n{} \"{}\" {},{} {}x{}", each.type, each.name.substr(0, 60), each.place.left, each.place.top, each.width(), each.height());
        }
        return text;
    }
}

HiddenLauncher::HiddenLauncher()
    : hider([this](const std::stop_token& stop) {
          while (!stop.stop_requested()) {
              hide();
              std::this_thread::sleep_for(30ms);
          }
      }) {}

HiddenLauncher::~HiddenLauncher() { show(); }

void HiddenLauncher::hide() {
    const std::scoped_lock lock(mutex);
    for (const HWND window : Game::launcherWindows()) {
        if (windows.contains(window)) continue;
        const LONG_PTR style = GetWindowLongPtrW(window, GWL_EXSTYLE);
        SetWindowLongPtrW(window, GWL_EXSTYLE, style | WS_EX_LAYERED | WS_EX_TRANSPARENT); // The mouse goes through it
        SetLayeredWindowAttributes(window, 0, 0, LWA_ALPHA);
        windows[window] = {style};
    }
}

void HiddenLauncher::show() {
    hider.request_stop();
    if (hider.joinable()) hider.join();
    const std::scoped_lock lock(mutex);
    for (const auto& [window, before] : windows) {
        if (!IsWindow(window)) continue;
        SetLayeredWindowAttributes(window, 0, 255, LWA_ALPHA);
        SetWindowLongPtrW(window, GWL_EXSTYLE, before.style);
        RedrawWindow(window, nullptr, nullptr, RDW_INVALIDATE | RDW_FRAME | RDW_ALLCHILDREN);
        if (IsWindowVisible(window)) SetForegroundWindow(window);
    }
    windows.clear();
}

void HiddenLauncher::close() {
    hider.request_stop();
    if (hider.joinable()) hider.join();
    {
        const std::scoped_lock lock(mutex);
        for (const auto& [window, before] : windows) PostMessageW(window, WM_CLOSE, 0, 0);
        const auto end = Clock::now() + 3s;
        while (Clock::now() < end && std::ranges::any_of(windows, [](const auto& each) { return IsWindow(each.first) != FALSE; })) std::this_thread::sleep_for(100ms);
        // The one that stays must not remain invisible
        std::erase_if(windows, [](const auto& each) { return !IsWindow(each.first); });
        for (const auto& [window, before] : windows) if (IsWindowVisible(window)) ShowWindowAsync(window, SW_SHOWMINNOACTIVE);
        for (const auto& [window, before] : windows) {
            SetLayeredWindowAttributes(window, 0, 255, LWA_ALPHA);
            SetWindowLongPtrW(window, GWL_EXSTYLE, before.style);
        }
        windows.clear();
    }
}

bool HiddenLauncher::press(const std::wstring& version) {
    constexpr auto patience = 45s, patienceOnceFull = 15s;
    const HRESULT library = CoInitializeEx(nullptr, COINIT_MULTITHREADED);
    const bool isPressed = [&] {
        Com<IUIAutomation> automation;
        if (FAILED(CoCreateInstance(CLSID_CUIAutomation, nullptr, CLSCTX_INPROC_SERVER, IID_IUIAutomation, reinterpret_cast<void**>(automation.put()))) || !automation) {
            seen = L"No UI Automation";
            return false;
        }
        const auto start = Clock::now();
        std::optional<Clock::time_point> isFull; ///< Since then, its page is there
        bool hasChosenGame = false;
        while (Clock::now() - start < patience && !(isFull && Clock::now() - *isFull > patienceOnceFull)) {
            for (const HWND window : Game::launcherWindows()) {
                wake(window, 0);
                EnumChildWindows(window, &wake, 0);
                const std::vector<Element> elements = read(automation.get(), window);
                if (elements.size() < 20) continue; // It is only starting
                if (!isFull) isFull = Clock::now();
                seen = describe(elements);
                if (const Element* button = findButton(elements, version)) {
                    if (::press(*button)) return true;
                } else if (!hasChosenGame && Clock::now() - *isFull > 3s) {
                    // It opens on the last game of the player, maybe not this one
                    for (const Element& each : elements)
                        if (contains(each.name, L"java edition") && !hasChosenGame) hasChosenGame = ::press(each);
                }
            }
            std::this_thread::sleep_for(300ms);
        }
        return false;
    }();
    if (SUCCEEDED(library)) CoUninitialize();
    return isPressed;
}

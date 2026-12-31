// Stands for the game: after a few seconds, a window with the name that the client gives
#include <windows.h>

int WINAPI wWinMain(HINSTANCE instance, HINSTANCE, wchar_t*, int) {
    Sleep(3000);
    WNDCLASSW type{};
    type.lpfnWndProc = &DefWindowProcW;
    type.hInstance = instance;
    type.lpszClassName = L"GLFW30";
    RegisterClassW(&type);
    CreateWindowExW(0, L"GLFW30", L"RekaClient 1.8.9", WS_OVERLAPPEDWINDOW | WS_VISIBLE, 600, 500, 300, 200, nullptr, nullptr, instance, nullptr);
    const UINT_PTR end = SetTimer(nullptr, 0, 60'000, nullptr);
    for (MSG message; GetMessageW(&message, nullptr, 0, 0) > 0; DispatchMessageW(&message))
        if (message.message == WM_TIMER && message.wParam == end) break;
    return 0;
}

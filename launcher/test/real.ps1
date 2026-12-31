# Opens the real launcher of Minecraft, without an account, and checks that its window can be hidden, read and clicked.
param([string]$program)
$ErrorActionPreference = 'Continue'
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System; using System.Drawing; using System.Collections.Generic; using System.Runtime.InteropServices; using System.Text;
public static class Look {
    delegate bool Each(IntPtr window, IntPtr p);
    [StructLayout(LayoutKind.Sequential)] struct Rect { public int l, t, r, b; }
    [DllImport("user32.dll")] static extern bool EnumWindows(Each each, IntPtr p);
    [DllImport("user32.dll")] static extern bool EnumChildWindows(IntPtr window, Each each, IntPtr p);
    [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr window, out int process);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int GetClassName(IntPtr window, StringBuilder text, int size);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int GetWindowText(IntPtr window, StringBuilder text, int size);
    [DllImport("user32.dll")] static extern bool GetWindowRect(IntPtr window, out Rect r);
    [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr window);
    [DllImport("user32.dll")] static extern int GetWindowLong(IntPtr window, int index);
    [DllImport("user32.dll")] static extern IntPtr SendMessageTimeout(IntPtr window, int message, IntPtr w, IntPtr l, int flags, int time, out IntPtr result);
    [DllImport("user32.dll")] static extern int SetWindowLong(IntPtr window, int index, int value);
    [DllImport("user32.dll")] static extern bool SetLayeredWindowAttributes(IntPtr window, int color, byte alpha, int flags);
    [DllImport("user32.dll")] static extern bool SetWindowPos(IntPtr window, IntPtr after, int x, int y, int w, int h, int flags);
    [DllImport("user32.dll")] static extern bool PrintWindow(IntPtr window, IntPtr dc, int flags);
    [DllImport("user32.dll")] static extern bool PostMessage(IntPtr window, int message, IntPtr w, IntPtr l);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] public static extern IntPtr FindWindow(string type, IntPtr anyName);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern IntPtr FindWindowEx(IntPtr parent, IntPtr after, string type, IntPtr anyName);
    public static void Hide(IntPtr window) { SetWindowLong(window, -20, GetWindowLong(window, -20) | 0x80020); SetLayeredWindowAttributes(window, 0, 0, 2); SetWindowPos(window, (IntPtr)(-1), 0, 0, 0, 0, 0x13); }
    public static Bitmap Print(IntPtr window) {
        Rect r; GetWindowRect(window, out r); var picture = new Bitmap(r.r - r.l, r.b - r.t);
        using (var g = Graphics.FromImage(picture)) { var dc = g.GetHdc(); PrintWindow(window, dc, 2); g.ReleaseHdc(dc); }
        return picture;
    }
    public static Bitmap Shot() { var picture = new Bitmap(1024, 768); using (var g = Graphics.FromImage(picture)) g.CopyFromScreen(0, 0, 0, 0, picture.Size); return picture; }
    public static string Text(Bitmap picture) { using (var small = new Bitmap(picture, 512, 380)) using (var stream = new System.IO.MemoryStream()) { small.Save(stream, System.Drawing.Imaging.ImageFormat.Jpeg); return Convert.ToBase64String(stream.ToArray()); } }
    public static Point Green(Bitmap p) { long n = 0, x = 0, y = 0; for (int i = 0; i < p.Width; i++) for (int j = 0; j < p.Height; j++) { var c = p.GetPixel(i, j); if (Math.Abs(c.R - 60) < 15 && Math.Abs(c.G - 133) < 15 && Math.Abs(c.B - 38) < 15) { n++; x += i; y += j; } } Console.WriteLine("green " + n); return n < 500 ? Point.Empty : new Point((int)(x / n), (int)(y / n)); }
    public static IntPtr Child(IntPtr window, string[] path) { foreach (var type in path) window = FindWindowEx(window, IntPtr.Zero, type, IntPtr.Zero); return window; }
    public static void Click(IntPtr window, IntPtr child, Point at) {
        Rect a, b; GetWindowRect(window, out a); GetWindowRect(child, out b); var place = (IntPtr)(((at.Y + a.t - b.t) << 16) | (at.X + a.l - b.l));
        PostMessage(child, 0x200, IntPtr.Zero, place); System.Threading.Thread.Sleep(60); PostMessage(child, 0x201, (IntPtr)1, place); System.Threading.Thread.Sleep(60); PostMessage(child, 0x202, IntPtr.Zero, place);
    }
    [DllImport("user32.dll")] static extern IntPtr GetDlgItem(IntPtr window, int id);
    public static void Command(IntPtr window, int id) { PostMessage(window, 0x111, (IntPtr)id, GetDlgItem(window, id)); }
    static string Tell(IntPtr window) {
        var type = new StringBuilder(200); var name = new StringBuilder(200); int process; Rect r;
        GetClassName(window, type, 200); GetWindowText(window, name, 200); GetWindowThreadProcessId(window, out process); GetWindowRect(window, out r);
        return string.Format("{0:x} process {1} [{2}] '{3}' {4},{5} {6}x{7} visible {8} style {9:x} ex {10:x}", window.ToInt64(), process, type, name, r.l, r.t, r.r - r.l, r.b - r.t, IsWindowVisible(window), GetWindowLong(window, -16), GetWindowLong(window, -20));
    }
    public static List<IntPtr> Windows(int[] processes, bool print) {
        var found = new List<IntPtr>();
        EnumWindows((window, p) => { int process; GetWindowThreadProcessId(window, out process); if (Array.IndexOf(processes, process) >= 0) {
            if (print) Console.WriteLine(Tell(window));
            if (IsWindowVisible(window)) { found.Add(window); EnumChildWindows(window, (child, q) => { if (print) Console.WriteLine("    " + Tell(child)); IntPtr ignored; SendMessageTimeout(child, 0x3D, IntPtr.Zero, (IntPtr)1, 2, 200, out ignored); return true; }, IntPtr.Zero); }
        } return true; }, IntPtr.Zero);
        return found;
    }
}
'@
function Processes { @(Get-CimInstance Win32_Process | Where-Object { $_.Name -match '^Minecraft' }) }
$list = Invoke-RestMethod https://piston-meta.mojang.com/v1/products/launcher/d03cf0cf95cce259fa9ea3ab54b65bd28bb0ae82/windows-x86.json
$files = Invoke-RestMethod $list.'launcher-bootstrap-ado'[0].manifest.url
$folder = "${env:ProgramFiles(x86)}\Minecraft Launcher"
New-Item $folder -ItemType Directory -Force | Out-Null
$raw = @($files.files.PSObject.Properties)[0].Value.downloads.raw
Invoke-WebRequest ($raw.url -replace 'launcher\.mojang\.com', 'piston-data.mojang.com') -OutFile "$folder\MinecraftLauncher.exe" -UseBasicParsing
if ((Get-FileHash "$folder\MinecraftLauncher.exe" -Algorithm SHA1).Hash -ne $raw.sha1) { throw 'Not the expected file' }

Start-Process "$folder\MinecraftLauncher.exe"
$window = [IntPtr]::Zero
$hidden = @{}
$clock = [Diagnostics.Stopwatch]::StartNew()
$at = [Drawing.Point]::Empty
while ($clock.Elapsed.TotalSeconds -lt 70 -and $at.IsEmpty) {
    foreach ($each in [Look]::Windows(@(Processes | ForEach-Object { [int]$_.ProcessId }), $false)) { if (-not $hidden[$each]) { $hidden[$each] = $true; [Look]::Hide($each) } }
    $window = [Look]::FindWindow('MCLWindow', [IntPtr]::Zero)
    if ($window -ne [IntPtr]::Zero) { $picture = [Look]::Print($window); $at = [Look]::Green($picture) }
    Start-Sleep -Milliseconds 500
}
Write-Host "$($clock.Elapsed.TotalSeconds) s: button at $at"
Write-Host "PICTURE $([Look]::Text($picture))"
Write-Host "PICTURE $([Look]::Text([Look]::Shot()))"
Start-Sleep 3 # It appears slowly
$child = [Look]::Child($window, [string[]]@('CefBrowserWindow', 'Chrome_WidgetWin_1', 'Chrome_RenderWidgetHostHWND'))
foreach ($place in (New-Object Drawing.Point 110, 72), (New-Object Drawing.Point 600, 600), $at) { # The list of the languages, nothing, the button
    [Look]::Click($window, $child, $place)
    Start-Sleep 4
    Write-Host "PICTURE $([Look]::Text([Look]::Print($window)))"
}
[void][Look]::Windows(@(Processes | ForEach-Object { [int]$_.ProcessId }), $true)
Get-ChildItem $env:APPDATA\.minecraft -Filter '*.json' | ForEach-Object { Write-Host "--- $($_.Name) $($_.Length)" }
Get-Content $env:APPDATA\.minecraft\launcher_ui_state.json -ErrorAction SilentlyContinue | Write-Host
Processes | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }

# Now Rekaclient does it. Without an account there is no button to play: it must see the one to sign in, leave it alone, then show the launcher
Start-Sleep 2
Start-Process $program
for ($i = 0; $i -lt 60 -and ($ours = [Look]::FindWindow('RekaclientJavaLauncher', [IntPtr]::Zero)) -eq [IntPtr]::Zero; $i++) { Start-Sleep -Milliseconds 250 }
Start-Sleep 2
[Look]::Command($ours, 100)
Start-Sleep 14
Write-Host "PICTURE $([Look]::Text([Look]::Shot()))"
Start-Sleep 25
Write-Host "PICTURE $([Look]::Text([Look]::Shot()))"
Write-Host 'FROM REKACLIENT:'
Get-Content "$env:APPDATA\.minecraft\config\rekaclient\logs\launcher.log" | Write-Host
exit 0

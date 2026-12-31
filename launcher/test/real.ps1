# Opens the real launcher of Minecraft twice, without and with the option that makes its page describe itself, and prints what can be seen of it.
$ErrorActionPreference = 'Continue'
Add-Type -AssemblyName UIAutomationClient, UIAutomationTypes, System.Drawing
Add-Type -TypeDefinition @'
using System; using System.Collections.Generic; using System.Runtime.InteropServices; using System.Text;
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

foreach ($options in '', '--force-renderer-accessibility') {
    Write-Host "===== options: '$options'"
    if ($options) { Start-Process "$folder\MinecraftLauncher.exe" $options } else { Start-Process "$folder\MinecraftLauncher.exe" }
    $last = 0
    for ($i = 0; $i -lt 18; $i++) {
        Start-Sleep 5
        $ids = @(Processes | ForEach-Object { [int]$_.ProcessId })
        $line = foreach ($window in [Look]::Windows($ids, $false)) {
            $all = [Windows.Automation.AutomationElement]::FromHandle($window).FindAll('Descendants', [Windows.Automation.Condition]::TrueCondition)
            "$($all.Count)"; $last = $all.Count
        }
        Write-Host "$(5 * ($i + 1)) s: processes $($ids.Count), elements $($line -join ' ')"
        if ($last -ge 25) { Start-Sleep 5; break }
    }
    Processes | ForEach-Object { Write-Host "$($_.ProcessId) < $($_.ParentProcessId) $($_.ExecutablePath) :: $($_.CommandLine)".Substring(0, [math]::Min(700, "$($_.ProcessId) < $($_.ParentProcessId) $($_.ExecutablePath) :: $($_.CommandLine)".Length)) }
    foreach ($window in [Look]::Windows(@(Processes | ForEach-Object { [int]$_.ProcessId }), $true)) {
        [Windows.Automation.AutomationElement]::FromHandle($window).FindAll('Descendants', [Windows.Automation.Condition]::TrueCondition) | Select-Object -First 80 | ForEach-Object { $c = $_.Current; Write-Host "  $($c.ControlType.ProgrammaticName) '$($c.Name)' $($c.BoundingRectangle) enabled $($c.IsEnabled)" }
    }
    $bounds = New-Object Drawing.Bitmap 1024, 768; $g = [Drawing.Graphics]::FromImage($bounds); $g.CopyFromScreen(0, 0, 0, 0, $bounds.Size)
    $small = New-Object Drawing.Bitmap $bounds, 640, 480; $stream = New-Object IO.MemoryStream; $small.Save($stream, [Drawing.Imaging.ImageFormat]::Jpeg)
    Write-Host "PICTURE $([Convert]::ToBase64String($stream.ToArray()))"
    Get-ChildItem $env:APPDATA\.minecraft, "$env:LOCALAPPDATA\Packages" -Recurse -Filter '*launcher*log*' -ErrorAction SilentlyContinue | ForEach-Object { Write-Host "--- $($_.FullName)"; Get-Content $_.FullName | Where-Object { $_ -match 'ommand line|ersion|rror|CEF|Chrom' } | Select-Object -Last 25 | ForEach-Object { Write-Host $_.Substring(0, [math]::Min(500, $_.Length)) } }
    Processes | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
    Start-Sleep 3
}
exit 0

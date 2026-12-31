# run.ps1 <RekaclientJava.exe>: clicks on Play on a real Windows, where a program of our own takes the place of the launcher of Minecraft.
# Its page is pink: the pixels of the screen tell whether the player sees it.
param([string]$program)
$ErrorActionPreference = 'Stop'
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System; using System.Drawing; using System.Runtime.InteropServices; using System.Text;
public static class Screen2 {
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] public static extern IntPtr FindWindow(string type, IntPtr anyName);
    [DllImport("user32.dll")] public static extern IntPtr GetDlgItem(IntPtr window, int id);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern IntPtr SendMessage(IntPtr window, int message, IntPtr w, StringBuilder text);
    [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr window, int message, IntPtr w, IntPtr l);
    public static string Text(IntPtr window) { var text = new StringBuilder(500); SendMessage(window, 13, (IntPtr)500, text); return text.ToString(); }
    public static int Pink() {
        using (var picture = new Bitmap(1024, 700)) {
            using (var graphics = Graphics.FromImage(picture)) graphics.CopyFromScreen(0, 0, 0, 0, picture.Size);
            int count = 0;
            for (int x = 4; x < 1024; x += 12) for (int y = 4; y < 700; y += 12) { var c = picture.GetPixel(x, y); if (c.R > 70 && c.G < 30 && Math.Abs(c.R - c.B) < 8) count++; /* Darker behind a question */ }
            return count;
        }
    }
}
'@
$folder = "${env:ProgramFiles(x86)}\Minecraft Launcher"
$data = "$env:APPDATA\.minecraft"
$env:FAKE_LOG = "$env:TEMP\fake.log"
$env:FAKE_GAME = "$env:TEMP\game\javaw.exe"
$failed = 0

function Stop-All { foreach ($name in 'RekaclientJava', 'MinecraftLauncher', 'javaw') { Get-Process $name -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue }; Start-Sleep 1 }

$icon = 'data:image/png;base64,' + [Convert]::ToBase64String([IO.File]::ReadAllBytes("$PSScriptRoot\..\icon-26.4.1.png"))
$java = 'click MINECRAFT: JAVA EDITION'

foreach ($mode in 'ok', 'wide', 'large', 'bedrock', 'keep', 'warning', 'other', 'login', 'locked') {
    Stop-All
    Remove-Item $data, $env:FAKE_LOG -Recurse -Force -ErrorAction SilentlyContinue
    New-Item "$data\config\rekaclient" -ItemType Directory | Out-Null
    ('{"profiles":{"a":{"name":"RekaClient 26.4.1","type":"custom","lastVersionId":"rekaclient-26.4.1","lastUsed":"2020-01-01T00:00:00.000Z","icon":"' + $icon + '"}},"version":3}') | Set-Content "$data\launcher_profiles.json" -Encoding ascii
    Set-Content "$data\config\rekaclient\version.txt" '1.8.9' -NoNewline -Encoding ascii
    $env:FAKE_MODE = $mode
    $lock = $null
    if ($mode -eq 'locked') { # As the Java of an old game that lost its window
        $mods = "$data\rekaclient\1.8.9\mods"
        New-Item $mods -ItemType Directory | Out-Null
        Set-Content "$mods\rekaclient.jar" 'old' -Encoding ascii
        $lock = [IO.File]::Open("$mods\rekaclient.jar", 'Open', 'Read', 'ReadWrite')
    }
    Start-Process $program
    for ($i = 0; $i -lt 60; $i++) { $window = [Screen2]::FindWindow('RekaclientJavaLauncher', [IntPtr]::Zero); if ($window -ne [IntPtr]::Zero) { break }; Start-Sleep -Milliseconds 250 }
    if ($window -eq [IntPtr]::Zero) { Get-Process | Where-Object MainWindowTitle | Format-Table Name, MainWindowTitle | Out-String | Write-Host; throw 'Rekaclient has no window' }
    Start-Sleep 2
    [Screen2]::PostMessage($window, 0x111, [IntPtr]100, [Screen2]::GetDlgItem($window, 100)) | Out-Null # Play

    $clock = [Diagnostics.Stopwatch]::StartNew(); $pink = 0; $firstPink = $null; $samples = 0; $game = $null; $said = ''
    while ($clock.Elapsed.TotalSeconds -lt 50) {
        $now = [math]::Round($clock.Elapsed.TotalSeconds, 1)
        $samples++
        if ([Screen2]::Pink() -gt 20) { $pink++; if ($null -eq $firstPink) { $firstPink = $now } }
        $status = [Screen2]::Text([Screen2]::GetDlgItem($window, 101))
        if ($status -ne $said) { Write-Host "  $now s: $status"; $said = $status }
        if ($null -eq $game -and [Screen2]::FindWindow('GLFW30', [IntPtr]::Zero) -ne [IntPtr]::Zero) { $game = $now }
        if ($null -ne $game -and $now -gt $game + 6) { break }
        if ($null -ne $firstPink -and $mode -in 'warning', 'other', 'login' -and $now -gt $firstPink + 3) { break }
        if ($mode -eq 'locked' -and $now -gt 8) { break }
        Start-Sleep -Milliseconds 40
    }
    $log = if (Test-Path $env:FAKE_LOG) { Get-Content $env:FAKE_LOG } else { @() }
    $clicks = @($log | Where-Object { $_ -like 'click *' }) -join ', '
    if ($null -ne $lock) { $lock.Close() }
    $isLeft = $null -ne (Get-Process MinecraftLauncher -ErrorAction SilentlyContinue)
    $good = switch ($mode) {
        'warning' { $null -eq $game -and $clicks -eq 'click JOUER' -and $null -ne $firstPink }
        'other' { $null -eq $game -and -not ($clicks -replace "(, )?$java") -and $null -ne $firstPink }
        'login' { $null -eq $game -and $clicks -eq '' -and $null -ne $firstPink }
        'locked' { $null -eq $game -and $clicks -eq '' -and $said -match 'old Minecraft|vieux Minecraft' }
        'bedrock' { $null -ne $game -and $clicks -eq "$java, click JOUER" -and $pink -le 1 -and -not $isLeft }
        default { $null -ne $game -and $clicks -eq 'click JOUER' -and $pink -le 1 -and -not $isLeft }
    }
    Write-Host "$(if ($good) { 'GOOD' } else { 'BAD ' }) ${mode}: game after '$game' s, launcher seen in $pink of $samples pictures, first after '$firstPink' s, still open: $isLeft, [$clicks]"
    if (-not $good) {
        $failed++
        $log | Write-Host
        Get-Content "$data\config\rekaclient\logs\launcher.log" -ErrorAction SilentlyContinue | Write-Host
    }
}
Stop-All
exit $failed

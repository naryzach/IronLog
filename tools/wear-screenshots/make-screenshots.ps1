# Makes the Wear OS Play Store screenshots from a running Wear OS emulator, using invented workout data.
#
#   powershell -File tools\wear-screenshots\make-screenshots.ps1 [-Serial emulator-5560] [-OutDir store\screenshots\wear] [-SkipBuild]
#
# It builds the watch DEBUG app with HarnessReceiver (see README.md), installs it, then for each shot: restarts the app,
# has the harness hand it a mock phone snapshot, injects a heart rate through the emulator console, pins the clock so
# every frame shows the same time, and saves a 24-bit PNG (Play does not accept an alpha channel).
param(
    [string]$Serial = "emulator-5560",
    [string]$OutDir = (Join-Path $PSScriptRoot "..\..\store\screenshots\wear"),
    [switch]$SkipBuild
)
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$root = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
$pkg = "com.naryzach.ironlog.debug"
$receiver = "$pkg/com.naryzach.ironlog.wear.HarnessReceiver"
function A { & $adb -s $Serial @args }

# name, harness kind, heart rate to inject, optional rest seconds. Consecutive heart rates must differ (the sensor only
# reports changes). The weight-and-reps screens are shot WITHOUT a heart rate on purpose: the extra chip pushes the
# Done button off the bottom of the round screen and clips the reps stepper. The all-done screen is too: the chip is
# the last item and the screen edge cuts it in half. Don't add scrolled frames either: the clock is drawn over
# whatever scrolls under it.
$shots = @(
    @{ Name = "1-set";          Kind = "bench" },
    @{ Name = "2-rest";         Kind = "rest";   Hr = 118; Sec = 106 },
    @{ Name = "3-bodyweight";   Kind = "pullup" },
    @{ Name = "4-timed";        Kind = "plank";  Hr = 136 },
    @{ Name = "5-all-done";     Kind = "done" },
    @{ Name = "6-idle";         Kind = "idle";   Hr = 74 }
)

if (-not $SkipBuild) {
    if (-not $env:JAVA_HOME) { $env:JAVA_HOME = Join-Path $env:USERPROFILE ".jdks\jbr-21.0.11" }
    Push-Location $root
    try {
        & .\gradlew.bat -I (Join-Path $PSScriptRoot "screenshots.init.gradle") :wear:assembleDebug
        if ($LASTEXITCODE -ne 0) { throw "gradle build failed" }
    } finally { Pop-Location }
}

A install -r (Join-Path $root "wear\build\outputs\apk\debug\wear-debug.apk") | Out-Null
foreach ($p in "android.permission.health.READ_HEART_RATE", "android.permission.BODY_SENSORS") { A shell pm grant $pkg $p 2>$null | Out-Null }

# skip the first-boot pairing wizard, no animations, native size, a fixed clock
A shell settings put global device_provisioned 1 | Out-Null
A shell settings put secure user_setup_complete 1 | Out-Null
foreach ($k in "window_animation_scale", "transition_animation_scale", "animator_duration_scale") { A shell settings put global $k 0 | Out-Null }
A shell settings put global hide_error_dialogs 1 | Out-Null
A shell settings put global auto_time 0 | Out-Null
A shell wm size reset | Out-Null
A shell wm density reset | Out-Null
$clock = [DateTimeOffset]::new(2026, 10, 30, 10, 9, 0, [TimeZoneInfo]::Local.GetUtcOffset([DateTime]::new(2026, 10, 30))).ToUnixTimeMilliseconds()

New-Item -ItemType Directory -Force $OutDir | Out-Null
$raw = Join-Path ([IO.Path]::GetTempPath()) "wear-shot-raw.png"

foreach ($s in $shots) {
    A shell am force-stop $pkg | Out-Null
    A shell cmd alarm set-time $clock | Out-Null
    $sec = if ($s.Sec) { $s.Sec } else { 120 }
    A shell am broadcast -n $receiver --es kind $s.Kind --ei sec $sec | Out-Null
    Start-Sleep -Seconds 1
    A shell am start -n "$pkg/com.naryzach.ironlog.wear.MainActivity" | Out-Null
    Start-Sleep -Seconds 6
    if ($s.Hr) { A emu sensor set heart-rate $s.Hr | Out-Null }
    Start-Sleep -Seconds 3
    Start-Sleep -Seconds 4   # let the headless emulator catch up (and the scroll indicator fade) before the frame is taken

    cmd /c "`"$adb`" -s $Serial exec-out screencap -p > `"$raw`""
    $src = [System.Drawing.Image]::FromFile($raw)
    $bmp = New-Object System.Drawing.Bitmap $src.Width, $src.Height, ([System.Drawing.Imaging.PixelFormat]::Format24bppRgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.DrawImage($src, 0, 0, $src.Width, $src.Height)
    $g.Dispose()
    $path = Join-Path $OutDir "$($s.Name).png"
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose(); $src.Dispose()
    Write-Host "saved $path"
}
Remove-Item $raw -Force -ErrorAction SilentlyContinue
A shell am force-stop $pkg | Out-Null
A shell settings put global auto_time 1 | Out-Null

# check what Play checks: square, at least 384 px, 24-bit PNG without alpha
foreach ($f in Get-ChildItem $OutDir -Filter *.png) {
    $img = [System.Drawing.Image]::FromFile($f.FullName)
    $colorType = [IO.File]::ReadAllBytes($f.FullName)[25]   # PNG IHDR colour type: 2 = RGB, 6 = RGBA
    $ok = ($img.Width -eq $img.Height) -and ($img.Width -ge 384) -and ($colorType -eq 2)
    "{0,-20} {1}x{2}  colour type {3}  {4}" -f $f.Name, $img.Width, $img.Height, $colorType, $(if ($ok) { "OK" } else { "NOT OK" })
    $img.Dispose()
}

# Sets the name and password of the TV box's hotspot. It asks for them here; nothing is kept on the PC.
# Usage: powershell -ExecutionPolicy Bypass -File mylists\bigdroid-xh728\hotspot\set-hotspot.ps1 [-TvHost 192.168.2.163]
#        Add -Band 5 (faster, shorter reach) or -Band 2 (slower, reaches further, for older devices) to change only that.
#        Add -WhenUnused keep (stays on) or -WhenUnused off (off after ten minutes without a device) to change only that.
# USB debugging must be on. Afterwards switch the hotspot on from Home: network button > Hotspot.
param([string]$TvHost = '192.168.2.163', [ValidateSet('5', '2')][string]$Band,
    [ValidateSet('keep', 'off')][string]$WhenUnused)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..')).Path
$py = Join-Path $repo 'tools\venv\Scripts\python.exe'; $tv = Join-Path $repo 'tools\tv.py'
$env:TV_HOST = $TvHost

function Stop-Here([string]$why) { Write-Host ''; Write-Host $why -ForegroundColor Yellow; exit 1 }

# Look for the TV before asking anything.
$probe = New-Object Net.Sockets.TcpClient
try { $found = $probe.ConnectAsync($TvHost, 5555).Wait(4000) } catch { $found = $false } finally { $probe.Close() }
if (-not $found) {
    Stop-Here ("The TV box was not found at $TvHost. Nothing was changed.`n" +
        "- Is the box on, and this PC on the same Starlink network?`n" +
        "- Is USB debugging on? Settings > System > Developer options.`n" +
        "- Has the box's address changed? If so, put the new one at the top of set-hotspot.ps1.")
}

if ($Band -and $WhenUnused) { Stop-Here 'Use -Band or -WhenUnused, one at a time. Nothing was changed.' }
if ($Band -or $WhenUnused) {
    $change = if ($Band) { "band $Band" } else { "unused $WhenUnused" }
    $ErrorActionPreference = 'Continue'
    & $py -I $tv --push (Join-Path $PSScriptRoot 'hotspot-setup.jar') /data/local/tmp/hotspot-setup.jar 2>$null | Out-Null
    $out = & $py -I $tv "CLASSPATH=/data/local/tmp/hotspot-setup.jar app_process / HotspotSetup $change; rm -f /data/local/tmp/hotspot-setup.jar" 2>$null
    $line = @($out) -match '^HOTSPOT ' | Select-Object -First 1
    if ($line) { Write-Host "Saved on the TV: $($line.Substring(8))"; Write-Host 'If the hotspot is on now, switch it off and on again.'; exit 0 }
    Write-Host 'Not saved. Is the TV on, with USB debugging on?'; $out; exit 1
}

$name = (Read-Host 'Hotspot name').Trim()
$size = [Text.Encoding]::UTF8.GetByteCount($name)
if ($size -lt 1 -or $size -gt 32) { Stop-Here 'The name must have 1 to 32 letters. Nothing was changed.' }
$secret = Read-Host 'Hotspot password (8 letters or more)' -AsSecureString
$again = Read-Host 'The same password again' -AsSecureString
$pass = (New-Object Net.NetworkCredential('', $secret)).Password
if ($pass -cne (New-Object Net.NetworkCredential('', $again)).Password) { Stop-Here 'The two passwords differ. Nothing was changed.' }
if ($pass -cnotmatch '^[\x20-\x7e]{8,63}$') { Stop-Here 'The password must have 8 to 63 plain letters, digits or signs. Nothing was changed.' }
$keep = Read-Host 'Keep the hotspot on even when no device is connected? (y/n)'
$mode = if ($keep -match '^\s*y') { 'keep' } else { 'auto' }

$file = [IO.Path]::GetTempFileName()
$ErrorActionPreference = 'Continue'
try {
    [IO.File]::WriteAllText($file, "$name`n$pass`n$mode`n", (New-Object Text.UTF8Encoding $false))
    & $py -I $tv --push (Join-Path $PSScriptRoot 'hotspot-setup.jar') /data/local/tmp/hotspot-setup.jar 2>$null | Out-Null
    & $py -I $tv --push $file /data/local/tmp/hotspot.txt 2>$null | Out-Null
    $out = & $py -I $tv 'CLASSPATH=/data/local/tmp/hotspot-setup.jar app_process / HotspotSetup /data/local/tmp/hotspot.txt; rm -f /data/local/tmp/hotspot.txt /data/local/tmp/hotspot-setup.jar' 2>$null
} finally {
    Remove-Item -LiteralPath $file -Force
}
$line = @($out) -match '^HOTSPOT ' | Select-Object -First 1
if ($line) { Write-Host "Saved on the TV: $($line.Substring(8))"; Write-Host 'If the hotspot is on now, switch it off and on again.' }
else { Write-Host 'Not saved. Is the TV on, with USB debugging on?'; $out; exit 1 }

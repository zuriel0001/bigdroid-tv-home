# Bring my TV box back (saved 28 December 2026)

Everything here is for the BigdroidOS box (Allwinner XH728, Android TV 14). Keep this folder private: it holds the
box's settings and the key that signs our apps.

## What is in this backup

| What | Where |
|---|---|
| The four apps exactly as they run on the TV | `backups\bigdroid-xh728-2026-12-29\apks\` |
| The key that signs them (needed to update them without uninstalling) | `backups\bigdroid-xh728-2026-12-29\signing\debug.keystore` |
| The TV's settings, app list, disabled list and permissions that day | `backups\bigdroid-xh728-2026-12-29\tv-state\` |
| The TV before any change (20 December) and all screenshots | `backups\bigdroid-xh728-2026-12-20\` |
| The lists of disabled apps, the theme and all notes | `mylists\bigdroid-xh728\` |
| Records for undoing the disabling | `undo-records\` |
| The source code with its whole history (branch `my-box`) | this folder |

Not in it: the streaming apps themselves (SportzX, Netfly, Parky...), their sign-ins and watch history. Install those
again from where you got them; their names are in `tv-state\apps-installed.txt`.

## A. The PC was lost or changed

1. Unzip to `Desktop\bigdroid-tv-home`, install Python 3, open PowerShell in the folder and run
   `py -3 -m venv tools\venv` and then `tools\venv\Scripts\python.exe -m pip install -r tools\requirements.txt`.
2. Only to change and rebuild our apps: install JDK 17 and the Android SDK (platform 34, build-tools 34), and copy
   `debug.keystore` from the `signing` folder to `C:\Users\<you>\.android\`. With another key the TV refuses the
   update until the old app is uninstalled.

The TV itself needs nothing.

## B. The TV was reset to factory

Turn on USB debugging (Settings > System > About > press Build 7 times, then Developer options). Find the TV's address in
its network settings. In PowerShell, in this folder:

```powershell
$env:TV_HOST = '192.168.2.163'      # the TV's address now
$tv = { tools\venv\Scripts\python.exe -I tools\tv.py @args }
$a = 'backups\bigdroid-xh728-2026-12-29\apks'

# 1. our four apps
foreach ($f in '1-home-launcher','2-tv-posters','3-game-day','4-weather') {
  & $tv --push "$a\$f.apk" /data/local/tmp/app.apk
  & $tv 'pm install -r /data/local/tmp/app.apk; rm -f /data/local/tmp/app.apk'
}

# 2. what Home may do (the second line again after every new install of Home)
& $tv 'pm grant com.gathin.tvhome android.permission.READ_TV_LISTINGS; pm grant com.gathin.tvhome android.permission.ACCESS_FINE_LOCATION; appops set com.gathin.tvhome WRITE_SETTINGS allow'
& $tv 'pm grant com.gathin.tvhome android.permission.WRITE_SECURE_SETTINGS'
& $tv 'dumpsys deviceidle whitelist +com.gathin.tvhome'   # the hotspot stays on while the TV sleeps

# 3. make it Home. Check that it shows on the TV before the next line, which switches the old one off
& $tv 'cmd package set-home-activity --user 0 com.gathin.tvhome/.MainActivity; input keyevent KEYCODE_HOME'
& $tv 'pm disable-user --user 0 com.google.android.tvlauncher'

# 4. theme, and the league calendars for the matches
powershell -ExecutionPolicy Bypass -File tools\theme.ps1 -TvHost $env:TV_HOST mylists\bigdroid-xh728\my-glass-theme
powershell -ExecutionPolicy Bypass -File addons\game-day\setup.ps1 -TvHost $env:TV_HOST

# 5. time zone, screensaver after 5 minutes, no click sounds
& $tv 'cmd alarm set-timezone Africa/Accra; settings put system screen_off_timeout 300000; settings put secure sleep_timeout 2147483646; settings put secure screensaver_enabled 1; settings put secure screensaver_components com.gathin.tvhome/.PosterDream; settings put system sound_effects_enabled 0'

# 6. switch off the unwanted apps (nothing is deleted)
foreach ($l in '1-telemetry-ads','2-factory-test','3-unused-preloads','4-vendor-and-owner-choice') {
  powershell -ExecutionPolicy Bypass -File tools\disable.ps1 -TvHost $env:TV_HOST "mylists\bigdroid-xh728\$l.txt"
}
```

For the hotspot, set its name and password again with
`Change TV hotspot.cmd` in this folder (double-click it; answer y to keep it on), then run
`powershell -ExecutionPolicy Bypass -File mylists\bigdroid-xh728\hotspot\set-hotspot.ps1 -Band 5` for 5 GHz.

By hand afterwards: install Gboard from the Play Store and make it the keyboard, choose New Abirem in the Weather app,
and put the dock in order (hold OK on a tile): Netfly, Parky, MovieBox, SportzX, Bloomberg. The voice settings are in
`mylists\bigdroid-xh728\README.md`. Switch USB debugging off when done.

These steps were put together from what was done on this box; the whole list has not been tried on a freshly reset one.

## C. Only undo something

`mylists\bigdroid-xh728\README.md` has the steps for the old home screen, one app, or one list of apps.

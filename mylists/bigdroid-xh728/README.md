# My Android TV box (BigdroidOS 3.0.3, Allwinner, Android TV 14) - CleanYourTV notes

To bring the box or the PC back from the backup, see RESTORE-MY-TV.md in the main folder.

Set up on 2026-12-20. Box IP at the time: 192.168.2.163 (check Settings > Network if it changed).
Run every command below from this folder: C:\Users\zuriel\Desktop\bigdroid-tv-home
Network debugging must be ON on the box for any of them (Settings > Device Preferences > About > Build x7, then Developer options).

## What was changed
- 35 apps DISABLED (not deleted), in four lists in this folder:
  1-telemetry-ads.txt, 2-factory-test.txt, 3-unused-preloads.txt, 4-vendor-and-owner-choice.txt
- New home screen: com.gathin.tvhome. The stock launcher (com.google.android.tvlauncher) is disabled.
- Keyboard: Gboard installed and set as default (voice typing via its mic key). Old keyboard still installed.
- Kept on purpose: voice search (katniss), the three firmware updaters, remote pairing helpers, Play Store/Services.
- Undo records (needed by restore): undo-records\ in this folder (keep them!). The restore tool looks for them at
  C:\Users\zuriel\.cleanyourtv, which is a link to undo-records\. Each record's name is tied to this folder's path,
  so if you move the cleanyourtv folder again, restore falls back to turning on every app in the list (still safe here,
  none were off before). Copies of the original records: backups\bigdroid-xh728-2026-12-20\undo-records-original\
- Full backup taken before any change: backups\bigdroid-xh728-2026-12-20\

## Undo one batch (example: get Aptoide, APKPure, AirScreen, Miracast back)
powershell -ExecutionPolicy Bypass -File tools\restore.ps1 -TvHost 192.168.2.163 mylists\bigdroid-xh728\4-vendor-and-owner-choice.txt

## Get the old home screen back
powershell -ExecutionPolicy Bypass -File tools\restore.ps1 -TvHost 192.168.2.163 -Stock com.google.android.tvlauncher mylists\bigdroid-xh728\1-telemetry-ads.txt

## Re-enable a single app
$env:TV_HOST='192.168.2.163'; tools\venv\Scripts\python.exe -I tools\tv.py 'pm enable <package.name>'

## Change the dock
On the TV: hold OK on any app tile > Add to dock / Move. Or edit dock_apps in
launcher\app\src\main\res\values\config.xml, then:
powershell -ExecutionPolicy Bypass -File launcher\build-and-install.ps1 -TvHost 192.168.2.163

## Wallpaper / colours (no rebuild)
powershell -ExecutionPolicy Bypass -File tools\theme.ps1 -TvHost 192.168.2.163 themes\aurora     (see themes\ for more)

## Security note
This box accepts debugging connections WITHOUT asking (ro.adb.secure=0). Leave USB/Network debugging OFF
except while making changes, then reboot and check: tools\venv\Scripts\python.exe -I tools\adb-closed.py 192.168.2.163
## Voice typing fix (2026-12-21)
Android was silencing the mic for Google's voice service (katniss) when Gboard called it. Fixed with:
  appops set --uid com.google.android.katniss RECORD_AUDIO allow
  appops set --uid com.google.android.inputmethod.latin RECORD_AUDIO allow
Undo: same commands with "foreground" instead of "allow". Offline speech can't load on this box, so voice typing needs internet.

## Debugging was switched OFF on 2026-12-21 (port 5555 checked closed after reboot)
To make changes again: Settings > Device Preferences > About > press OK on Build 7 times,
then Developer options > USB debugging ON. Switch it off again when done and reboot.

## Theme: Glass with movie backdrops (2026-12-21)
Theme folder: mylists\bigdroid-xh728\my-glass-theme (10 TMDB movie backdrops in wallpapers\, one every 30 min, titles in captions.txt).
Originals: backups\movie-backdrops-originals. Source links: movie-backdrops-sources.txt. Personal use only.
Change movies: replace the originals, rerun tools\wallpaper_prep.py ... --brightness 0.55, edit captions.txt, push with tools\theme.ps1.
Back to the plain look: tools\theme.ps1 -TvHost 192.168.2.163 -Reset   (debugging must be on)

## Continue watching row + poster background (2026-12-21)
Launcher code is on the local git branch my-box (git log my-box): the tested row from burnhamrobertp/feature/continue-watching-row
(gwiersma's row + fixes + TV Posters add-on), plus continue_backdrop (focused card's poster fills the screen).
Apps seen publishing: Netfly (org.drive_hunter), Parky. Theme sets dock_title false so the row has room.
Add-on: com.gathin.tvhome.posters (no icon, INTERNET only to fetch the posters the rows link to). Remove: pm uninstall com.gathin.tvhome.posters
Rows off again: set continue_watching false in launcher config.xml and run launcher\build-and-install.ps1.

## Update 2026-12-21 (later)
- Movie wallpapers removed (theme back to Glass's own wallpaper); the downloaded photos went to the Recycle Bin.
  The "Theme: Glass with movie backdrops" section above no longer applies.
- No Continue watching row: continue_on_dock is on. A dock app with a title in progress shows that title's poster
  behind Home and a "Continue watching" button above the dock (Up to reach it, OK to resume). Apps without one keep the wallpaper.

## Voice switched OFF (2026-12-21) - it was killing the sound
This box's sound driver loses the HDMI output after the microphone is used (log: "no mPlaybackDevices is active").
Sound then stays dead and movies freeze until a restart. So nothing may open the mic:
  pm disable-user --user 0 com.google.android.katniss            (Google voice search; remote mic + Gboard mic use it)
  pm revoke com.google.android.inputmethod.latin android.permission.RECORD_AUDIO
  appops set --uid com.google.android.katniss RECORD_AUDIO foreground      (undoes the voice fix above)
  appops set --uid com.google.android.inputmethod.latin RECORD_AUDIO foreground
Undo (voice back, sound bug back): pm enable com.google.android.katniss ; pm grant com.google.android.inputmethod.latin android.permission.RECORD_AUDIO
If sound ever dies again: restart the box. Also leave SportzX with Back, not Home (it leaks sound channels in the background).

## Dock: Continue watching for any app (2026-12-21)
Any app you put on the dock shows its last-watched poster and a Continue button when focused, as long as the app
writes Android TV's Watch Next list (Netfly and Parky do; NetMirror and SportzX don't, so they keep the wallpaper).
Each app keeps its own newest title, up to 30 days old. Swap dock apps freely: nothing to set up per app.

## Voice ON again, sound-safe (2026-12-21, replaces "Voice switched OFF" above)
Real cause: Android TV Remote Service (com.google.android.tv.remote.service) carries the remote's voice through a
virtual "remote submix" audio device; this box's sound driver then drops HDMI and the sound jams until a restart.
Fix: that service is switched off, so the remote's mic goes through the box's own driver path instead:
  pm disable-user --user 0 com.google.android.tv.remote.service   (also rolled back to factory 5.2 with uninstall-system-updates)
  pm enable com.google.android.katniss ; pm grant com.google.android.inputmethod.latin android.permission.RECORD_AUDIO
  appops set --uid com.google.android.katniss RECORD_AUDIO allow ; appops set --uid com.google.android.inputmethod.latin RECORD_AUDIO allow
Works: hold the remote's mic button = voice search, sound keeps playing. Remote buttons work as before.
Does not work: voice TYPING into the on-screen keyboard (only the Remote Service could start the remote's mic for it).
May not work: controlling the TV from the Google TV phone app.
Undo (voice typing back, sound bug back): pm enable com.google.android.tv.remote.service

## Voice typing helper tried and removed (2026-12-21)
The launcher's voice_typing_key helper (remote mic button presses the keyboard's mic) cannot run on this firmware:
BigdroidOS switches off every accessibility helper each time an app starts ("enableNfxAccessibility false").
It is off again in this box's build. Voice search with the remote still works with the sound safe.

## FINAL voice setup (2026-12-21, replaces the voice sections above)
Android TV Remote Service is ON again (factory 5.2, Play Store update removed): voice typing into the keyboard and
in-app voice search work. System sounds (menu clicks) are OFF: settings put system sound_effects_enabled 0
Why: while the remote's mic is in use and for ~30-60 s after, the Allwinner sound driver has no HDMI output
(Remote Service's virtual mic device). A sound that starts in that window can get stuck and jam all sound until a
restart. Menu clicks were what jammed it; with them off, Test 2 (voice typing, wait, then a movie) kept its sound.
RULE: after using the mic, wait about a minute before starting a video. If sound ever dies: restart the box.
Tried and failed: sleep/wake, pausing, surround-format toggle (made the driver drop HDMI until restart),
accessibility voice-typing helper (firmware switches helpers off on every app start).
Undo: settings put system sound_effects_enabled 1 ; sound-safe-but-no-typing: pm disable-user --user 0 com.google.android.tv.remote.service

## How to voice-type in apps (2026-12-21)
Works in every app tested: with the on-screen keyboard open, press Up to the round mic key at the top of the
keyboard, press OK once (no holding), speak. Tested in Parky; the remote's own mic button also types in Netfly,
but in Parky it opens Google search instead. One tap or a hold makes no difference. Still wait about a minute
after speaking before starting a video (see FINAL voice setup above).
Test 3 (2026-12-21): movie started inside the mic window = no sound; pausing/playing does not revive it (the stuck
output never processes the pause). The wait cannot be removed on this firmware; only a restart revives it.
Click sounds: this firmware has no System sounds switch in Settings and turns sound_effects_enabled back to 1 at
every startup (written by "android"). The Home-app fix to switch it off at startup was offered and declined.
After a restart, re-run over ADB if wanted: settings put system sound_effects_enabled 0

### Click sounds: now switched off by Home (2026-12-21)

The launcher's `sound_effects_off` switch is on for this box. Home turns `sound_effects_enabled` back to 0 every
time it comes to the front, so the firmware's reset at boot no longer sticks. It needs "Modify system settings",
granted once over ADB with `appops set com.gathin.tvhome WRITE_SETTINGS allow`. That grant survives reinstalls
of the same signed build; after a factory reset, run it again. Checked after a restart: value 0, set by
com.gathin.tvhome.

Closing SportzX from Home (`home_stops_apps`) does not work on this box. Android 14 lets an app close only its own
background processes, and SportzX also keeps a foreground service running. Leave SportzX with Back, not Home.

### Time zone and weather (2026-12-21)

- The box came set to Asia/Shanghai (UTC+8). Set to Africa/Accra over ADB (`cmd alarm set-timezone Africa/Accra`);
  automatic network time stays on.
- Weather under the clock: the Weather add-on (`addons/weather`, io.github.sumyabazar1.weather) is installed and
  the launcher's `weather_line` names it. City: New Abirem, Eastern Region (Open-Meteo spells it so; "New Abiem"
  finds nothing). Change it in the Weather app with Change city.

### Screensaver (2026-12-21)

- Koi Pond (`addons/koi-pond`) is the screensaver, starting after 10 minutes without the remote
  (`screen_off_timeout` 600000, `screensaver_activate_on_sleep` 1; the box came with never). Sleep stays never.
  Undo: `addons\koi-pond\build-and-install.ps1 -Uninstall`. Its Home card was kept hidden.
- Game Day was tried for Manchester United and removed at the owner's ask; Scoreboard (app-usage ranking) skipped.

- Later the same day the screensaver became **Posters** (`com.gathin.tvhome/.PosterDream`, the launcher's
  `poster_dream`, limited to Netfly by `poster_dream_apps`): Netfly's Continue watching posters, 12 s each with a slow
  zoom. Koi Pond stays installed; to go back: `settings put secure screensaver_components
  io.github.nottoobright.koipond/.PondDream`.

- Koi Pond was uninstalled once Posters was the screensaver. Home got a round music button (`music_button`) between
  the network and settings buttons. It stays a music note (the user's choice): OK lists the players, last used first.
  On this box the list is IPTV Smarters Pro, Kodi, VLC and YouTube until a music app is installed.

- 2026-12-28: the screensaver starts after 5 minutes (`screen_off_timeout` 300000), at the user's request; it was 10.
- MovieBox (`com.community.mbox.tv` 1.2.4.1214.03) cannot be added to Posters: it has no WRITE_EPG_DATA permission, so
  it puts nothing in Watch Next, and its media session has no title or artwork (seen while paused, not while playing).
- Same day: Posters shows every app that shares posters in Watch Next (`poster_dream_apps` empty), not only Netfly.
- Same day, later: MovieBox does show on Home and in Posters after all (`moviebox_history` true). Home reads the titles off
  MovieBox's own pages, and the TV Posters add-on (1.1) looks the pictures up by title at Cinemeta. The user agreed to
  the reading permission, to the lookup, and to `WRITE_SECURE_SETTINGS` for Home.
- This firmware empties `enabled_accessibility_services` on every change of screen (`enableNfxAccessibility` in the log),
  so Home puts the reader back while MovieBox is open. **After every install of Home, grant it again** (the installer
  takes it back): `pm grant com.gathin.tvhome android.permission.WRITE_SECURE_SETTINGS`. To undo it all: `pm revoke` the
  same, and set `moviebox_history` to false.
- Wake the TV before installing Home: replacing it while its own screensaver shows puts the box to sleep, it drops off
  the network, and the installer reports that the launcher did not start.
- 2026-12-28: Parky publishes only tall posters (about 500 px wide), which Home cropped and stretched. It is in
  `poster_wide_apps` now: the TV Posters add-on (1.4) sends the title to Cinemeta for a wide picture, which the user agreed
  to for Parky; without a match Parky's own poster is shown whole. A black bar saved into a picture is faded into.
  Parky has landscape pictures but publishes only the tall one, and its own picture server wants its private key. Its
  links carry the TMDB number, so the add-on takes the picture of exactly that film or series.
- 2026-12-28: sport apps show the day's top matches (`sport_matches`): SportzX on the dock lists three above it, a sport app
  in the rows below shows the top one beside the weather. Apps: SportzX, CRICFy, LivXow, MaxLIV, RBLive77, RBTV+, DAZN
  (`sport_matches_apps`). The Game Day add-on (1.1) is back for this, hidden from Home (`hidden_apps`), with ten league
  calendars from fixtur.es (England, Spain, Italy, Germany, France, the European cups), read once a day. The matches are the
  leagues' own, not a list of what an app carries. The calendars' list is `addons/game-day/calendars.txt` (not in git);
  send it again with `addons\game-day\setup.ps1 -TvHost 192.168.2.163`. Off: empty `sport_matches` and install Home.
  For one app, new ones included: hold OK on its tile, Show matches or Hide matches.

## Hotspot from Home (2026-12-28)
- The box can share its cable internet as Wi-Fi (up to 16 devices); the maker hid the switch in Settings.
  Home has it now: network button (top right) > Hotspot. Holding OK on that button still opens the network settings.
- Name and password are set from the PC, because the box's own pages for them do not save outside the hidden page:
  powershell -ExecutionPolicy Bypass -File mylists\bigdroid-xh728\hotspot\set-hotspot.ps1
  It asks for both and keeps nothing on the PC. USB debugging must be on for it, not for using the hotspot.
- After a restart Home puts it back when it had been left on (about 40 s), and leaves it off when it was switched off
  by hand. Both seen on the box on 2026-12-29. hotspot-setup.jar is built from HotspotSetup.java (javac, then d8).
- 5 GHz since 2026-12-28 (it was slow on 2.4): fixed to channel 40, the channel the box's own Starlink Wi-Fi uses, so the
  one radio does not jump between bands; never left to choose, as it could pick a radar channel. If Starlink moves to
  another channel and it gets slow, switch the box's own Wi-Fi off (it is on the cable anyway).
  Back to 2.4 GHz (reaches further, older devices): the same script with -Band 2. To 5 GHz again: -Band 5.
- Easiest way to change the name or password: double-click "Change TV hotspot.cmd" in the main folder (a Desktop shortcut
  points to it). It cannot be done on the TV: only the maker's hidden page saves them, and Android lets no added app do it.
- Stays on with no device connected since 2026-12-29 (the user's choice): set-hotspot.ps1 -WhenUnused keep. To have it switch
  off after ten unused minutes again: -WhenUnused off. "Change TV hotspot" also asks this: answer y to keep it on.
- On whenever the box is on, also with the TV off (hotspot_stays_on, 2026-12-29): the firmware turns Android's data saver on
  30 minutes into standby (alarm QUICK_DOZE, then the setting device_idle_quick_doze), which stops every hotspot. Home starts
  it again within seconds and keeps the box from suspending while the hotspot is switched on. Needed once over ADB, kept over
  restarts and updates of Home: dumpsys deviceidle whitelist +com.gathin.tvhome
  Quick test without waiting: with the TV asleep, settings put system device_idle_quick_doze 1 (waking puts it back to 0).
- Click sounds: the firmware turned them back on just after Home had switched them off at a start. Home now answers that
  change itself within a second or so (HomeChores.watchSoundEffects); checked after a restart on 2026-12-29.

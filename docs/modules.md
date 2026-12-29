# Making a module

A module is a normal Android TV app that declares a card for this launcher. Your repo, your
licence, your signing key, released as an APK wherever you like, for example on your GitHub
Releases page with its SHA-256. The TV owner sideloads it like any other app. The launcher finds the
card and asks the owner once; if they answer Show, your app appears as a card from then on: your
label, an optional caption, and your colour in the ambient glow, placed ahead of the alphabetical
grid.

The contract is [`docs/specs/card.md`](specs/card.md). This page is the short version.

## 1. Declare the card

On the activity that already has the `LEANBACK_LAUNCHER` filter, add a second filter and a
`meta-data` entry:

```xml
<activity android:name=".LibraryActivity" android:exported="true">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
    </intent-filter>
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="com.gathin.tvhome.category.DOCK_CARD" />
    </intent-filter>
    <meta-data android:name="com.gathin.tvhome.card" android:resource="@xml/module_card" />
</activity>
```

Then create `res/xml/module_card.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<card spec="1" label="Retro" caption="NES games" accent="#E8A33D" />
```

- `label`: 1 to 24 characters, letters, digits, space and `. & + ' -`, with no space at either end and
  at least one letter or digit. Keep it short; it is the
  name on the tile and in the top shelf. Words like "verified" or "official", the launcher's own UI
  names and input names such as HDMI are refused, and so is a new card whose label (or whose app
  label) is the name of another app installed on the TV (the full list is in the spec). Changing
  the label in an update makes the owner decide again, so pick it once.
- `caption`: optional, up to 32 characters from the same set as `label` — letters, digits, space and
  `. & + ' -`, so a `/`, a comma or a colon is not read. A character outside the set drops the whole
  card rather than showing it without the caption (`logcat -s TvHomeCards` says `caption has
  characters outside A-Z a-z 0-9 space . & + ' -`), and so does a space at either end (`caption starts
  or ends with a space`), which is the rule a label follows too. The
  endorsement words refused in labels are refused here too. The
  name line under the tile is one line; label and caption together show about 26 characters on a
  4 column grid, so keep the caption to a few words. `tests/test_addon_module_cards.py` holds every
  card under `addons/` to these rules.
- `accent`: optional `#RRGGBB`, the glow colour behind the card while it is focused in the dock.
- Write the values as literal text. `@string` references are not resolved in spec 1.

The card must sit on the same activity as your `LEANBACK_LAUNCHER` filter, and that activity must
be exported and enabled. Otherwise the card is dropped.

## 2. Keep it light

The launcher targets TVs with 1 GB of RAM, and the owners trust what they put on their home screen.

- No background services unless the feature needs one, and say so in your README.
- No telemetry without an opt-in. No ads.
- Do not bundle content you have no right to redistribute.
- Use your own art. Do not use other companies' logos as your banner or icon.
- Describe every permission you request in your README.

## 3. Test on a TV

Install over ADB, press Home, and the prompt appears:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell input keyevent KEYCODE_HOME
```

(This repo's `tools/tv.py` works where the `adb` binary is blocked; see the README.)

Useful checks:

```bash
# Did the card filter and the meta-data land on the right activity?
adb shell pm dump io.github.udhaykumarbala.retro | grep -B2 -A6 DOCK_CARD

# Why was a card rejected? One line per reason.
adb logcat -s TvHomeCards
```

Then: answer Keep hidden and check the app keeps its ordinary tile; hold OK on Settings, open the
Module cards list, set it to Shown, and check the card takes the tile's place; press OK on the card
and check your app opens; uninstall and check the card is gone. Take a screenshot of the card
focused in the grid for your README.

## 4. Release and keep your key

The owner's answer is pinned to your signing certificate. Publish the certificate digest with every
release so people can check what they install:

```bash
apksigner verify -print-certs app-release.apk | grep 'SHA-256'
```

(`apksigner` accepts its options with one dash as well as two.)

The line "Signer #1 certificate SHA-256 digest" is what the launcher computes on the TV. Sign every
update with the same key: a different key makes every TV ask again, and the card stays hidden
until the owner answers. Sign with one certificate; the launcher rejects APKs with several signers.
Keep the keystore out of your repo.

Publish the APK's own SHA-256 next to it as well.

## Reference module

Retro, an NES library for the TV, declares a card exactly as above:
<https://github.com/udhaykumarbala/tv-vibehack-retro>.

A launcher that wants other apps' Continue watching rows can read them, see
[`docs/watch-next.md`](watch-next.md).

## Each team's next game on Home (game_day)

An app can hand Home a short list of upcoming events, which the launcher shows in the F1 panel's place under the
clock and rotates through, with the theme's F1 weekend as one more turn. The launcher only reads; it never writes
to the app and never goes online, so the app does the fetching. The owner opts in by naming the app's package in
the `game_day` key (`config.xml` or a theme); there is no card prompt for it.

1. Name a read-only content provider in a `meta-data` on your `<application>`:

   ```xml
   <meta-data android:name="com.gathin.tvhome.games" android:value="com.example.games" />
   <provider android:name=".GamesProvider" android:authorities="com.example.games" android:exported="true" />
   ```

   The provider must belong to the package the owner named; the launcher ignores an authority another app holds.
2. Answer a query on `content://<authority>/turns` with these columns, one row per turn, sorted by start:

   | Column | Type | What |
   |---|---|---|
   | `top_line` | text | The small top line, for example "Minnesota Wild at Dallas Stars". Rows without it are skipped. |
   | `word` | text | The word before the countdown: "Puck drop" shows "Puck drop in 2h 18m". Empty shows the countdown alone. |
   | `start_ms`, `end_ms` | integer | Epoch milliseconds. The start shows under the top line as its day and time, in the clock's date order and 12 or 24 hours. Between them the panel says "Live now"; after `end_ms` the row is dropped. |
   | `colour` | integer | ARGB of the short bar. |
   | `calendar` | text | Where the row came from; not shown. |
   | `turn_seconds` | integer | Seconds per turn, 10 to 120; anything else means 30. Read from the first row. |

   An empty cursor hides the panel. Keep it to what Home shows anyway: the provider is exported without a
   permission, so it must hold no links, accounts or other private data.
3. Call `notifyChange` on that URI when the rows change. The launcher queries when Home comes back, when Home is
   pressed on Home, right after a row ends, and on each change, and watches only while Home is on screen.

The [Game Day](../addons/README.md) add-on implements this from calendar links the person adds.

With `game_day_line` (`config.xml`) the games show on one quiet line under the clock block instead of the panel:
a dot in the team's colour, then the game and when ("Manchester United v Nottingham Forest · Sun 27 Dec · 4:30
PM"); within a day a countdown ("Kickoff in 3h 20m · ..."); "Live now" during the game. The F1 turn is left out.

## The day's top matches on sport apps (sport_matches)

While the tile of a sport app has focus, Home can show the day's top matches: from the dock a heading and up to three of
them above it ("TOMORROW · TOP MATCHES", then time, teams and competition), from the grid the top one on a line beside
the weather. Nothing is shown on other tiles. The owner opts in with two keys (`config.xml`): `sport_matches`, the
add-on's package, and `sport_matches_apps`, the packages of the apps whose tiles show them. On the TV, hold OK on any tile
and choose **Show matches** or **Hide matches**; that choice is kept for the app and goes before the list. The matches are
the add-on's; whether an app carries a match is not known to Home.

1. Name a read-only content provider of your own in a `meta-data` on your `<application>`, as for `game_day`, with the
   name `com.gathin.tvhome.matches`.
2. Answer a query on that authority's `/matches` path with one row per match of one day, the most important first:
   `title` (text, "Everton v Manchester City"), `competition` (text), `start_ms` and `end_ms` (integers, epoch
   milliseconds; between them the row says "Live now", after `end_ms` it is dropped). An empty cursor shows nothing.
3. Call `notifyChange` on that URI when the rows change. The launcher queries when Home comes back, when Home is pressed
   on Home, after a match ends, and on each change, and watches only while Home is on screen.

The [Game Day](../addons/README.md) add-on implements this from whole-league soccer calendars the person adds.

## The weather under the clock (weather_line)

An app can hand Home the weather now, which the launcher shows on one line under the clock: "31°C  Partly
cloudy · Accra". The launcher only reads and never goes online. The owner opts in by naming the app's package in
the `weather_line` key (`config.xml`).

1. Name a read-only content provider in a `meta-data` on your `<application>`:

   ```xml
   <meta-data android:name="com.gathin.tvhome.weather" android:value="com.example.weather.now" />
   <provider android:name=".NowProvider" android:authorities="com.example.weather.now" android:exported="true" />
   ```

   The provider must belong to the package the owner named; the launcher ignores an authority another app holds.
2. Answer a query on `content://<authority>/now` with one row: `temperature` (integer, already in the unit
   shown), `unit` (text, "C" or "F"), `sky` (text, in the TV's language), `place` (text) and `updated_ms`
   (integer, epoch milliseconds of the reading). An empty cursor, or a reading over three hours old, hides the line.
3. Call `notifyChange` on that URI when the reading changes. The launcher queries when Home comes back, when Home
   is pressed on Home, every 15 minutes while it stays on screen, and on each change; it watches only while Home
   is on screen. Fetch when asked and the reading has aged, rather than in a background service.

The [Weather](../addons/weather/README.md) add-on implements this.

## Posters for the Continue watching row (com.gathin.tvhome.posters)

Most apps give their Watch Next rows `https://` posters, which the launcher cannot fetch without `INTERNET`. An app
can fetch them for it, so the row (`continue_watching`, see [watch-next.md](watch-next.md)) shows real artwork
while the launcher stays offline.

1. Hold the `com.gathin.tvhome.posters` authority with an exported provider, and sign the app with the same key as
   the launcher. Build both the same way (both in Docker, or both natively): the launcher ignores the authority
   when the keys differ, as a poster's address names what was watched.
2. Answer `openFile` on `content://com.gathin.tvhome.posters/poster?url=<https url>` with the image, read only.
   The launcher asks for at most the ten posters on the row, twice each (size, then pixels), from a background
   thread, so the second ask should come from a cache.
3. Refuse callers that are not signed like you, and fetch only what the row would show: `https://`, public
   addresses, images.
4. Optional: answer `poster?title=<title>&year=<year>` (the year may be missing) with a picture found by title. The
   launcher asks this way only for `moviebox_history` titles; without an answer they show without a poster.
5. Optional: with both (`poster?url=<https url>&title=<title>&year=<year>`, asked only for apps in `poster_wide_apps`),
   answer with a wide picture found by title when the one at the url is taller than wide. Otherwise answer with the url's.
   `&kind=series` or `&kind=movie` says which of the two it is, and `&tmdb=<number>` is its number at The Movie
   Database, when the app's own link names it (Parky): then only that title's picture will do.

The [TV Posters](../addons/README.md) add-on implements this.

## Hotspot (`hotspot_menu`)

Some boxes can share their connection over Wi-Fi but hide the page for it in Settings. With `hotspot_menu` on (config.xml,
off by default) OK on the network button opens a small menu: network settings, and the hotspot with its
state, which OK switches. Home cannot read or change its name and password: Android keeps those for system apps, so they
are the box's own until set over ADB. Holding OK opens Wi-Fi settings as before. It needs Android 11 or newer and "Modify system
settings" (`appops set com.gathin.tvhome WRITE_SETTINGS allow`). Android switches an unused hotspot off after about ten
minutes, unless the box is told not to. A restart switches it off as well; Home puts it back once, about a minute after the
start, only when it had been left on.

With `hotspot_stays_on` on as well (off by default) the hotspot is on until it is switched off by hand, whether the TV is on or
asleep. Some boxes turn Android's data saver on half an hour into standby, and that stops every hotspot; Home then starts it
again within seconds, so connected devices drop briefly. While the hotspot is switched on the box does not suspend, which uses
a little more power. Deep standby ignores Home's request unless it is on the exception list, once over ADB:
`dumpsys deviceidle whitelist +com.gathin.tvhome` (`-` instead of `+` takes it off). An unused hotspot that Android switches off
after ten minutes is started again too.

## Music button (`music_button`)

With `music_button` on (config.xml, off by default) the top bar gets one more round button, just before the round
ones, a music note. OK lists the players, the one used last first and already highlighted, so a second OK plays
it; holding OK opens that one without the list. The list holds every app that says it plays music (the music category,
MediaStore's music player action, or opening an audio file), the well-known streaming apps (Spotify, YouTube Music,
Audiomack, Boomplay, Deezer, TIDAL, SoundCloud, TuneIn and more) and YouTube, the last used marked. A player opened from a tile or the app library becomes the last used too, so the
list follows what is actually played.

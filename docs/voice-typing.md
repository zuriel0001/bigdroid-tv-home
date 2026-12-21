# Voice typing with the remote (`voice_typing_key`)

On some Allwinner boxes (seen on BigdroidOS 3.0.3, Android 14, HAL 1.0.6) the Android TV Remote Service carries the
remote's voice through an "ad hoc" audio policy: a remote-submix device. The primary audio HAL is told about that
device and drops HDMI from its active outputs (`start_output_stream: no mPlaybackDevices is active`); playback then
jams until a restart, and players that time against the audio clock freeze.

With `com.google.android.tv.remote.service` disabled the remote's voice takes the firmware's own path instead
(`audio_ble_default` reads it from hidraw while the voice button is held), and the sound survives. Voice search keeps
working. The on-screen keyboard's mic does not: nothing tells the remote to stream, and the voice button opens the
assistant instead of typing.

`voice_typing_key` (config.xml, off by default) adds `VoiceTypingService`, an accessibility helper. While an input
method window is on screen, a voice key (`KEYCODE_SEARCH`, `KEYCODE_VOICE_ASSIST`, `KEYCODE_ASSIST`) presses that
keyboard's mic button, found by its accessibility label or view id, and the key goes no further; held, the remote
streams to the firmware path while the keyboard listens. With no keyboard showing every key passes on untouched.

It is a separate service so `InputKeyService` and `HomeKeyService` keep their narrow, key-only permissions: this one
also reads window content, but only the input method's window and only when a voice key arrives, and it never reads a
node's text. Switch it on in Settings > Accessibility after installing a build with the switch on.

Some firmware does not let it run: BigdroidOS 3.0.3 (Allwinner, XH728 build) clears
`enabled_accessibility_services` every time an app starts (`WindowManager: enableNfxAccessibility false`, then
`BatterySaverPolicy: accessibility changed to false`), so the helper is switched off before a keyboard can show.
`restore_key_services` cannot help there: it puts helpers back when Home starts, and the next app start clears them.

## Keeping the sound driver out of trouble (`sound_effects_off`, `home_stops_apps`)

On that firmware a sound that starts while the remote-voice audio device is connected can jam the HDMI output until
a restart, and menu click sounds are the usual culprit. BigdroidOS turns `sound_effects_enabled` back on at every
start, so `sound_effects_off` (config.xml, off by default) has Home switch it off whenever it comes to the front.
It needs "Modify system settings": `adb shell appops set com.gathin.tvhome WRITE_SETTINGS allow`; without it the
switch does nothing.

`home_stops_apps` (a config.xml list, empty by default) names apps Home closes about three seconds after it comes
back, with `ActivityManager.killBackgroundProcesses`: for an app that keeps playing hidden audio after Home and
holds the decoders. Android only closes background processes, so an app on screen or with a foreground service
(a visible notification) is left alone. Android 14 and later let an app close only its own background processes,
so there the list has no effect (seen on BigdroidOS 3.0.3).

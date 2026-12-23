# Lock Clock

**An always-on-display style clock for Android phones that don't have one.**
When you lock the phone, a dark AMOLED clock fades in over the lock wallpaper, with widgets, a music
player and a charging display underneath.

[![License: MIT No-AI](https://img.shields.io/badge/license-MIT%20No--AI-blue.svg)](LICENSE)
![Android 11+](https://img.shields.io/badge/Android-11%2B-3DDC84.svg)
![No ads, no tracking](https://img.shields.io/badge/ads%20%26%20tracking-none-lightgrey.svg)

Version 1.3. Built and tested on a Samsung Galaxy A26 (Android 17, One UI). It should work on other Android 11+
phones, but that is untested; see [Known limitations](#known-limitations).

## Download

Get the latest APK from the **[Releases page](https://github.com/Zohaib8090/lock-clock/releases/latest)**
and install it. You can also track the releases with an updater such as
[Obtainium](https://github.com/ImranR98/Obtainium) by adding this repository's URL.

The app also tells you by itself when a newer release is out (see [Updates](#updates)).

## Features

**88 clock styles**, scrolled through on a looping wheel with a live preview:

| Group | Styles |
| --- | --- |
| Classics | Lock screen, Glow, Stacked, Flip, Analog, Outline, Pulse, Words, Ring, Dots, Big hour, Orbit |
| Still designs | Segment, Dot matrix, Roman, Bento, Blueprint, Typewriter, Subway, Pill, Slash, Grid, Arc, Fade, Knot, Brutal |
| Animated | Breath, Scan, Drift, Morph, Rain, Pendulum, Tide, Constellation, Fluid, Eclipse, Glitch, Ripple, Spin, Neon sign, Compass, Binary, Smoke, Prism, Heartbeat |
| More looks | Tiles, Tall outline, Sticker, Ransom, Bubble, Condensed, Card, Stadium, Lens, Wide thin, Mono stack, Tall fade, Pixel, Twin clocks, Serif, Sun dot, Info list, Bold numerals, Dial ring, Thin stack, Spiral, Techno, Vertical line, Quote, Arc date, Letters, Watch, Two tone, Eyes, Cut analog, Heart, Scallop, Sideways, Bold stack, Boxed, Check hands, Panel, Bracket, Chalk, Didone, Stencil, World clock, City tiles |

**Customize** (per style, only the options that style can use):
- Colours for the clock, the accent (seconds, pills, highlights) and the date text
- Hour, minute and seconds **hand colours** for clocks with hands
- **Size**, and **position**: sliders, or drag the clock directly on screen
- **World clocks**: up to three cities, shown by Twin clocks, World clock and City tiles
- 12 / 24-hour time and an optional seconds display

**Around the clock**
- Any installed widget, freely resizable
- Music card with custom controls, scrub bar, wavy progress and album-art colours, plus a mini pill
- Charging capsule with percentage, time to full and charger speed
- Effects for charging, calls and notifications; pocket mode (proximity) and hold-to-brighten
- Brightness, optional Extra Dim, stay-awake time, schedule and only-while-charging modes

**New in 1.3**:
- **Lower refresh rate while idle**: a few seconds after the last touch the clock asks for 60 Hz
  instead of 120 Hz, which saves battery; touching brings the normal rate back. Works on Samsung
  phones with Motion smoothness set to High too
- **Swipe preview**: a faint preview of the next item rises from below while you swipe between the
  player, the torch and live cards
- The **torch capsule** grows and shrinks smoothly when you tap it
- Options that need `adb` (Extra Dim) show the exact command, with a **Copy command** button

**New in 1.2**, all under the clock and each with its own switch:
- **Notification icons**: a row of small app icons for notifications waiting
- **Next calendar event** under the date, such as "Meeting at 14:00"
- **Weather**: temperature and a line-drawn icon, by approximate location or a city you type (°C or °F)
- **Next alarm** with a small alarm icon, and a **Next alarm** test chip in Settings that shows a sample
- **Live cards** in the player's slot: timers and stopwatches (Samsung Clock too, with a countdown and a progress bar that stops while paused), navigation, calls and rides. Swipe up or down to switch between music and live items, tap a card for its buttons (Pause, Mute, Hang up)
- **Torch capsule**: appears while the torch is on; tap it for a brightness slider and an Off button
- **Lift to peek**: pick the phone up with the screen off and the clock shows (not in a pocket or face down)
- **Automatic dimming** in a dark room, with an adjustable strength
- **Double-tap to wake** and a **touch-safe margin** around the player so stray taps do not close the clock
- **Settings export and import** to a JSON file

## Setup

1. Install the APK and open **Lock Clock**.
2. Allow **Draw over other apps**. This is how the clock appears when the screen turns off.
3. Pick a style with **Lock style**, then **Customize** to taste.
4. Turn the clock **on**.

Optional, for extra features, run these once with the phone connected over `adb`:

```bash
# Music card: lets the app see the current player
adb shell cmd notification allow_listener com.zohaib.lockclock/com.zohaib.lockclock.MediaNotificationListener

# Extra Dim while the clock shows
adb shell pm grant com.zohaib.lockclock android.permission.WRITE_SECURE_SETTINGS
```

### Permissions

| Permission | Why |
| --- | --- |
| Draw over other apps | Show the clock when the screen turns off |
| Foreground service, boot completed, ignore battery optimisations | Keep the clock available after a restart |
| Notifications | The service notification, and notification effects |
| Phone state | Call effect |
| Calendar (optional) | The next event under the clock; read on the phone, never sent anywhere |
| Approximate location (optional) | Weather for where you are; rounded to about 1 km and sent only to Open-Meteo |
| Write secure settings (optional, via `adb`) | Extra Dim; the app shows the command with a Copy command button |
| Internet | The update check, and the weather (your typed city or rough location) if you turn weather on |

## Updates

Lock Clock checks the GitHub releases of this repository at most every 12 hours. If a newer version
exists, a card at the top of the app offers a **Download** button that opens the release page. You
install the new APK over the old one and your settings are kept. **Check now** and a switch to turn
the automatic check off are under **About** at the bottom of the app.

## Privacy

No ads, no analytics, no accounts, and nothing leaves your phone, with one exception: the update check
makes a single anonymous request to `api.github.com` and sends no information about you or your
device. Turn it off in the app if you prefer. Everything else, including widgets and music info,
stays on the device.

## Build from source

No Gradle. You need the Android SDK (build-tools 35.0.0, platform `android-35`) and JDK 17 or newer.

```bash
./build.sh   # finds the SDK in ../android-sdk or ~/Android/Sdk; else set ANDROID_SDK=/path/to/sdk
adb install -r app.apk
```

The version comes from the [`VERSION`](VERSION) file. `build.sh` signs with `debug.keystore` and
creates one on first run; point `KEYSTORE=` at your own to use another. **Never commit a keystore**
(they are git-ignored). Releases are signed with the maintainer's key, so an APK you build yourself
can't be installed over a release APK: uninstall first.

## Known limitations

- Tested on one phone. Charger wording ("Super fast charging") is calibrated on a single 25 W charger.
- Widgets are listed through a hidden `AppWidgetManager` API via reflection, which may break on future Android versions.
- Some designs rely on the system font, so spacing can vary between phones.
- Not built yet: the camera-notch charging animation.

## Contributing

Bug reports, ideas and new clock styles are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md); security
issues go through [SECURITY.md](SECURITY.md). Version history is in [CHANGELOG.md](CHANGELOG.md).

## License

Copyright (c) 2026 Zohaib Baig. Released under the [MIT No-AI License](LICENSE): the MIT terms plus one restriction.
You may use, copy, change and share this project, but you may not train AI models on it or feed its code to AI tools.
Because of that restriction it is not the standard MIT License and not open source by the usual definition.

Versions released before this change stay under their earlier license (GPL-3.0-or-later).

Not affiliated with Samsung, Spotify or any other company; product names appear
only to describe compatibility or the look being matched.

# Lock Clock

An always-on-display style clock for Android phones that have no AOD. When you lock the phone, a dark
AMOLED clock fades in over the lock wallpaper. Built and tested on a Samsung Galaxy A26 (Android 17, One UI).

## Features
- 7 clock styles, 12/24 h, adjustable brightness and Extra Dim, stay-awake time up to "Always"
- Any installed widget, freely resizable (any aspect ratio)
- Music card: custom player buttons, scrub bar, wavy progress, album-art colours, mini pill that expands
- Charging capsule (swipe up from the player) showing percentage, time to full and charger speed
- Effects for charging, calls and notifications; pocket mode (proximity) and hold-to-brighten
- Schedule / only-while-charging modes

## Build
No Gradle. You need the Android SDK (build-tools 35.0.0, platform android-35) and a JDK 17+.

```bash
ANDROID_SDK=/path/to/android-sdk ./build.sh
adb install -r app.apk
```

`build.sh` creates a debug keystore on first run. Do not commit it.

## Permissions
- Draw over other apps (start the clock when the screen turns off)
- Notification access (music card): `adb shell cmd notification allow_listener com.zohaib.lockclock/com.zohaib.lockclock.MediaNotificationListener`
- Extra Dim (optional): `adb shell pm grant com.zohaib.lockclock android.permission.WRITE_SECURE_SETTINGS`

## Caveats
- Only tested on one phone. Charger wording ("Super fast charging") is calibrated on a single 25 W charger.
- Lists all widgets through a hidden `AppWidgetManager` API via reflection, which may break on future Android versions.
- Not yet built: the camera-notch charging animation.
- Not affiliated with Samsung or Spotify. "One UI" is mentioned only to describe the look.

## License
GPL-3.0-or-later. See [LICENSE](LICENSE).

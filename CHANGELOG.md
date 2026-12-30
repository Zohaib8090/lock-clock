# Changelog

All notable changes to this project. Versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.3.1] - 2026-12-29

### Fixed
- Play, pause, next and previous on the music card now reach Apple Music, which ignores the usual
  controls from other apps
- The player's extra buttons (shuffle, repeat, favourite and so on) now have a way to reach players
  that ignore other apps, such as Apple Music. A button the player does not allow is taken off the card
- Dragging the seek bar reaches Apple Music again. If a player refuses it, the bar becomes a plain progress bar
- Live cards: the progress bar now moves for apps that are busy but give no percentage; it used to
  stay empty, or not show at all

## [1.3] - 2026-12-15

### Added
- Lower refresh rate: a few seconds after the last touch the clock asks for the screen's lowest
  refresh rate (60 Hz on most phones), and touching brings the normal rate back. This also works on
  Samsung phones with Motion smoothness set to High, which hide the 60 Hz mode from apps
- Swipe preview: while you swipe between the player, the torch and live cards, a faint preview of
  the next item rises from below
- Extra Dim shows the one-time `adb` command it needs, with a Copy command button, until the
  permission is granted

### Changed
- The torch capsule grows and shrinks smoothly when you tap it, instead of jumping

### Fixed
- The clock no longer redraws twice a second when something else redraws it

## [1.2] - 2026-12-12

### Added
- Notification icons: a row of small icons, one per app with a notification waiting, under the clock
- Next calendar event under the clock, for example "Meeting at 14:00" (asks for the calendar permission)
- Weather: temperature and a line-drawn icon, for your approximate location (optional, rounded to about 1 km) or a city you type, in °C or °F (Open-Meteo)
- Double-tap to wake: tap the clock twice to go to the lock screen at normal brightness
- Live notifications: notifications that keep changing (navigation, a call, a ride, a timer, a
  progress bar) show in the player's spot, one at a time, swipe or tap to go to the next; fixed
  ongoing ones are left out, and apps can be hidden; can be turned off
- Torch capsule: shows while the torch is on, tap it for a brightness slider and an Off button
- Next alarm: the time of the next alarm under the clock, with a small alarm icon
- Lift to peek: pick the phone up while the screen is off and the clock shows (not in a pocket or face down)
- Automatic dimming: the clock gets dimmer in a dark room (light sensor), or at night without one; strength is adjustable
- Timers and stopwatches from One UI (Samsung Clock) show as live cards, with a countdown, a progress bar that freezes while paused, and Pause and Cancel buttons
- Live cards: the notification's own buttons (Mute, Hang up...) appear when you tap the card
- Touch-safe margin around the player and live area, so stray taps do not close the clock
- Backup: export every setting to a JSON file and import it on a fresh install (the Show on lock
  switch and home-screen widgets are not included)

## [1.0.1] - 2026-11-04

### Fixed
- World clock: the left ring now shows the real battery level (green while charging, red when low)
  and the right ring shows storage use, instead of day and year progress

## [1.0.0] - 2026-11-04

First public release.

### Added
- 88 clock styles, chosen on a looping wheel with a live full-screen preview
- Customize panel: clock, accent and text colours; hour, minute and seconds hand colours;
  size and position (sliders or drag on screen); options shown only for styles that support them
- World clocks: up to three cities for Twin clocks, World clock and City tiles
- Show seconds, 12 / 24-hour time
- Widgets, music card with mini pill, charging capsule, effects, pocket mode, Extra Dim, schedule
- In-app update check against GitHub releases, with an off switch

# Contributing

Thanks for helping out. Bug reports, ideas and new clock styles are all welcome.

## Reporting a bug

Open an issue with your phone model, Android version, the Lock Clock version (see **About** in the app),
what you expected and what happened. A screenshot helps for visual problems.

## Building

See [Build from source](README.md#build-from-source) in the README. There is no Gradle and no test
suite; changes are checked by installing the app and looking at it.

## Code layout

All code is in `src/com/zohaib/lockclock/`:

| File | What it is |
| --- | --- |
| `ClockView.java` | The clock view; the first 12 styles, and the dispatch to the others |
| `MoreStyles.java`, `Looks.java` | The remaining styles, plus the shared colour and hand-colour helpers |
| `StyleActivity.java`, `StyleWheel.java`, `ColorPanel.java` | The style picker, its wheel, and the Customize panel |
| `ClockActivity.java`, `ClockService.java` | The lock-time clock screen and the service that starts it |
| `MainActivity.java` | Settings, including the update card and About |
| `UpdateChecker.java` | The GitHub release check |

## Adding a clock style

1. Add the name to `NAMES` in `Looks.java` and a `case` in `Looks.draw` that calls your method.
2. Draw with the `T` state (`s.w`, `s.h`, `s.dp`, `s.hh`, `s.mm`, `s.second` ...) and the shared
   colours (`WHITE` for the clock, `TEXTC` for text, `acc(default)` for accents) so the user's
   colour settings apply. Measure text with `getTextBounds` rather than assuming font metrics, because
   system fonts differ.
3. Return `true` from `Looks.animated` for your index if it moves every frame.
4. If it draws hands, or shows other cities, add its index to `hasHands` / `hasCities` in `ClockView.java`
   so the matching Customize tabs appear. Use `hourCol`, `minCol` and `secCol` for the hands.
5. Check it at 12 and 24 hours, with seconds on and off, and at a few sizes.

## Pull requests

Keep changes focused, match the surrounding style, and describe what you checked and on which
phone. By contributing you agree your work is released under the MIT No-AI License (see LICENSE).

# Continue 1: Geo Tracker ride card

Date: 2026-11-30. This follows `session1.md` and `geotracker-card-spec.md`.

## What was done

### 1. The card was rebuilt from the spec

The card from `geotracker-card-spec.md` is back in the app. It shows the ride that Geo Tracker is recording.

- **Position:** a square card in the right half of the third row, under the music card.
- **Values:** ride time, distance and elevation. Each has an icon in front (a clock, a winding route, mountains) and no text label.
- **Units** are copied exactly from Geo Tracker. The "±2" margin of error is dropped from elevation.
- **States:**

| State | Card shows |
|---|---|
| No notification access | "Tap to allow notification access" |
| Not recording | "Not recording" and "Tap to open Geo Tracker" |
| Recording | The time ticks about 4 times a second, and the button shows pause |
| Paused | The time holds and dims, and the button shows play |

- **Hard rule:** the card only ever presses Geo Tracker's **Pause**, **Go**, **Resume** or **Continue** button. Stop, Start, Record and Marker are never pressed, and a unit test checks this.
- **Data source:** Android 17's metric list in Geo Tracker's notification (`android.metrics`), plus the status line for elevation.
  - On older Android, time falls back to the notification's own timer.
  - Distance has no fallback there and would show "- -". This hasn't been checked on a real phone.

### 2. The look was made liquid glass

- **Background:** the same frosted glass as the speedometer, with the blurred wallpaper. The grey from the spec was dropped at your request.
- **Values and icons:** drawn like the speedometer digits, with a shaded glass body, a bevelled lit edge and a soft shadow.
- **Orange button:** two layers of glass.
  - Underneath is a disc of orange glass. It has a shadow, a body that deepens towards the edge, a sheen, light gathering at the bottom, an inner glow and a lit rim.
  - On top is the play/pause symbol as clear glass.
- **Button feel:** the symbol morphs between pause and play like the music card's button. It sinks under your finger and gives a haptic tick.

### 3. Pause and continue were tested

Both were tested on the emulator with a real Geo Tracker recording, and both work.

- **Pause:** Geo Tracker comes to the front and asks "Are you sure you want to pause recording?". After OK, the ride is paused and the card shows play.
- **Continue:** the ride resumes at once, and you stay on the dashboard.
- **Stop** was never pressed. The recording is still running on the emulator.

### 4. Size and position changes

| Item | Change |
|---|---|
| Time | 40sp, then 48, then 44, now **42sp**. Moved **7dp down** and **6dp right**. |
| Distance | 26sp, then 31, now **37sp**. It may be at most 85% of the time's size. |
| Elevation | 18sp, now **22sp**. It may be at most 80% of the distance's size. |
| Rows | Packed closer together: each row is 1.05 times its font size. |
| Orange button | **10dp** in from the bottom-right corner, towards the centre. About 46% of the card's shorter side. Elevation stays level with it. |
| Icons | Grow with the digits beside them. The play/pause symbol grows with the disc. |

- Every value still shrinks to fit if it's too wide, so text never goes under the button.
- Time stays the biggest value, then distance, then elevation.

## Where things stand

- **Time size:** the change to **42sp** is saved in the code.
- **Build:** the APK was built after that change, so the debug build should include it.
- **Install:** you said "stop" before I could confirm that the build was installed on the emulator. I also didn't see the 42sp version.
- **Emulator:** it was last seen in the recent-apps view. Geo Tracker is still recording.

## To continue

1. Install the current build and open the dashboard. With the emulator as `emulator-5556`:
   ```
   adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
   adb -s emulator-5556 shell am start -n com.example.s24/.MainActivity
   ```
2. Take a screenshot and check:
   - the time at 42sp in its new position (down and right)
   - that it isn't too near the top any more
3. Adjust as you like, all in `app/src/main/java/com/example/s24/ui/RideCard.kt`:
   - `TimeSize`: the time's size
   - `TimeDown` and `TimeRight`: how far the time is moved
   - `DistanceSize` and `ElevationSize`
   - `ButtonInset`: how far the button sits in from the corner
   - the `0.46f` in `RideContent`: the button's size
4. **Still open from the spec:** after pausing, you're left in Geo Tracker's dialog. There are two options:
   - Look for a Geo Tracker setting that turns off the confirmation.
   - Have the dashboard come back to the front once the ride shows as paused. This needs the "Display over other apps" permission.
5. **Never press Stop** in Geo Tracker. Use pause and continue only.

## Files

| Path | What it holds |
|---|---|
| `tracker/GeoTracker.kt` | Reads Geo Tracker's notification and presses Pause / Go |
| `tracker/RideText.kt` | The button allow-list, status line, margin removal and time format |
| `ui/RideCard.kt` | The card's layout, sizes, glass icons and orange glass button |
| `ui/GlassShape.kt` | The shared glass drawing (`glassShape`, `glassDisc`, `strokeOutline`); the speed digits use it too |
| `ui/MusicCard.kt` | Now shares the play/pause morph shape (`playPauseOutline`) |
| `nav/MapsNavigation.kt` | The notification listener; it passes Geo Tracker's notifications on |
| `MainActivity.kt` | The third row holding the card |
| `AndroidManifest.xml` | Lets the app see Geo Tracker, so it can open it |
| `test/.../tracker/RideTextTest.kt` | Tests, including "never press Stop" |

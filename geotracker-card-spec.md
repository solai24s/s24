# Geo Tracker card: functional spec

Status: **rebuilt from this spec** (2026-11-30): `tracker/`, `ui/RideCard.kt`. It was deleted earlier the same day.

## Purpose

Show the ride that Geo Tracker is recording, and let you **pause and continue** it from the dashboard.

## Hard rules

1. **It must never stop a ride.**
   - Only these notification buttons may ever be pressed: **Pause**, **Go**, **Resume** and **Continue**.
   - Anything else, such as "Stop", "Start", "Record" or "Marker", is never pressed.
2. **Units are copied exactly as Geo Tracker shows them.** Nothing is converted, so km shows as km and ft as ft.
3. **Size order:**
   - **Ride time** is the biggest.
   - **Distance** is next.
   - **Elevation** is the least important and the smallest. It must always be smaller than distance.
4. **Text never goes under the button.** If a value is too wide for its space, its font shrinks until it fits, with no minimum size.

## Placement and look

- **Size:** a **square** card, the same size as the speedometer and navigation cards: 25% of the screen tall, half the width.
- **Position:** the right half of the row under the music card.
- **Background:** solid grey for now. Function comes first and looks later.
- **Layout** (your sketch):
  - Top: **ride time**, large.
  - Below it: **distance**.
  - Below that: **elevation**, smaller, and level with the button.
  - Bottom right: a large **orange round button** for pause and continue.
- **No text labels.** Each value has an **icon** in front of it:
  - a clock for time
  - a winding route for distance
  - mountains for elevation
- All values are left-aligned and **clear of the left edge**.
- All text uses the same liquid glass style as the rest of the app, with subtle shadows.

## Data source

Geo Tracker's ongoing recording notification (package `com.ilyabogdanovich.geotracker`), read through the app's notification access. Checked on Geo Tracker 5.7.2 on the emulator (Android 17):

| State | Title | Buttons |
|---|---|---|
| Recording | "Recording" | Pause, Stop, Marker |
| Paused | "Paused" | **Go**, Stop, Marker |

| Field | Where it comes from |
|---|---|
| Speed (not used) | Metric `V`, for example value "25±1", unit "mph" |
| **Distance** | Metric `D`: value plus unit, for example "0" and "ft" |
| **Ride time, running** | Metric `T` with `zeroElapsedRealtime`. Ride time is now minus that, on the elapsed-realtime clock. |
| **Ride time, paused** | Metric `T` with `pausedDuration` in milliseconds |
| **Elevation** | The text line `S: 0/6 \| A: 16 ft \| V: 25±1 mph \| E: 33±2 ft`, part `E` |

In that text line, S is satellites, A is accuracy, V is speed and E is elevation.

- **Margin of error:** drop the "±2" from elevation, so "33±2 ft" shows as **33 ft**.
- **Updates without buttons:** a brief notification with no buttons ("Track recording") appears during changes. Ignore any update that has neither Pause nor Go.
- **Ride ended:** when the notification is removed, the card shows the idle state.
- **Older Android versions:** the `V`, `D` and `T` metrics may not exist, for example on an Android 16 phone. Fall back to the text line. This hasn't been checked on the real phone.

## States

| State | Card shows |
|---|---|
| No notification access | "Tap to allow notification access". Tapping opens the setting. |
| Not recording | "Not recording" and "Tap to open Geo Tracker". Tapping opens Geo Tracker. |
| Recording | The time ticks live, about 4 times a second. The button shows **pause**. |
| Paused | The time is held and dimmed. The button shows **play**. |

## Button behaviour

- **One orange button:**
  - Pause while recording.
  - Continue while paused.
- **Feel:** the same as the music card: play and pause morph, it sinks under your finger, it gives a haptic tick, and there's no grey highlight.
- **How it presses:** it sends Geo Tracker's own notification button, as if you'd tapped it in the notification shade.
- **Pause, as observed:** Geo Tracker comes to the front and asks **"Are you sure you want to pause recording?"** (OK / Cancel). After OK you're left in Geo Tracker.
- **Continue ("Go"), as observed:** it resumes at once, and you stay in the dashboard.
- **Unresolved:** being left in Geo Tracker after pausing. Two options:
  - Look for a Geo Tracker setting that turns off the confirmation.
  - Have the dashboard come back to the front once the ride shows as paused. This needs the "Display over other apps" permission.

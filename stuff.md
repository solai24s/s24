# S24 — stuff.md

A riding dashboard for Android. You put the phone on the bike, tap the app, and it shows everything you need on one dark, always-on screen. This is **release 1.1**, with the **liquid-glass** look. The newer, battery-saving redesign is [s24-effeciency-101](https://github.com/solai24s/s24-effeciency-101).

- App name on the phone: **S24** (`com.example.s24`), version 1.1
- Made for: OnePlus Nord 5 (works on any Android 8+ phone)
- Written in: Kotlin + Jetpack Compose

## What's on the screen

Every item sits in its own rounded card (40dp corners) of dark frosted glass over your blurred, darkened wallpaper.

| Card | What it does |
|---|---|
| **Speedometer** (top left) | Speed from GPS, 0–100 km/h, with an orange marker. Ticks above 75 turn red. Stay over the limit too long and the liquid-glass number turns red. |
| **Navigation** (top right, green glass) | Reads Google Maps' notification: "In", distance, instruction, and the turn arrow. |
| **Music** (full width) | Made for YouTube Music: art, title, artist, times, progress, like, rewind, play, forward, shuffle. The background blends the album art's colours with the blurred art. |
| **Ride** | Ride tracker (reads the Geo Tracker app's notification). |
| **Brightness + volume** | Two thick glass pills. |
| **Clock strip** | Clock and weather in the OnePlus lock-screen style, battery and headphone chips, icons of apps with notifications. |
| **Dock** | Phone, Beeper, Google Pay and Camera, drawn like "clear" glass icons. |

Swipe up from the middle of the screen for settings. The **light bulb** switches liquid glass on and off; with it off you get a plain, battery-saving black look.

## Good to know

- Screen stays on. Burn-in protection gently moves the card contents after 35 s without a touch.
- Weather comes from **OnePlus Weather**. S24 hosts its widget out of sight and reads the temperature and icon.
- Buttons are springy with haptics.

## Where things are in the code

`app/src/main/java/com/example/s24/`

| Folder | What's in it |
|---|---|
| `MainActivity.kt` | The screen layout |
| `speed/` | GPS speed |
| `nav/` | Google Maps notification, turn arrows, notification icons |
| `music/` | Media session, art colours, player buttons |
| `tracker/` | Geo Tracker notification |
| `status/` | Battery, headphones |
| `weather/` | OnePlus Weather widget |
| `ui/` | Cards, glass drawing, dock, sliders, settings |

## Building it

Open the folder in Android Studio, or run `gradlew.bat assembleDebug`. Release builds need the signing key in `keystore/`, which is **not** in this repo on purpose.

## Other apps by me

- [ben](https://github.com/solai24s/ben): private Android web browser on Firefox's engine
- [s24-effeciency-101](https://github.com/solai24s/s24-effeciency-101): S24 Design 2.0, the dot-matrix, battery-first redesign
- [standbysolai](https://github.com/solai24s/standbysolai): bedside clock and music screen

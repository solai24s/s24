# Session 1: Riding dashboard (S24)

Dates: 2026-11-29 to 2026-11-30.
Project folder: `S24`, an Android app (Kotlin, Jetpack Compose). It is not under version control.

## What the app is

A dashboard for riding. It stays on screen while you ride, and every item sits in its own card.
The look and the screen-protection behaviour come from the earlier stand-by app in `../Standbysolai`.

## Your preferences

### How we work

- Build **one feature at a time** and perfect it before moving on.
- Talk through a feature first, then code it.
- Get the **function working first**, then do the looks. For example, "keep a solid grey background for now".
- You judge things by screenshots and give corrections in quick, small steps.
- When you send a sketch or reference, match it closely. Green boxes in your sketches are guides only and are not drawn.
- When you're unsure between two designs, keep both behind a switch so you can go back.
- Keep testing short. Don't run long tests while you're sending changes, and stop at once when asked.
- Never press **Stop** on a recording. Pause and continue only.

### App behaviour

- The app opens **only when you tap its icon**: never on charging and never as a screen saver.
- The screen stays **always on** while the app is open.
- The app also shows over the lock screen.
- **No** night tint and **no** brightness drop in the dark.
- **OLED burn-in protection:**
  - Everything shifts slightly, starting only after **35 seconds with no touch**.
  - It moves once at 35 seconds, then once a minute.
  - A touch puts everything back and restarts the wait.
  - The shift goes at most 2dp sideways, 2dp up (so the cards stay below the status bar) and 8dp down.
- **Portrait only.** It's designed for a Samsung S24, so it's checked at 1080×2340 and 480 dpi.

### Layout

- **Gutters:**
  - 3dp between each card and the screen edge.
  - 6dp between cards, which is 3dp each side of the centre line.
  - 4dp felt too small and 8dp far too big. The final rule is 3, 6, 3.
- **Top:** cards start **3dp below where the status bar ends**. The status bar itself stays hidden.
- **Rows:** each row is about **25% of the screen tall**.
  - Row 1: the speedometer square on the left and the navigation square on the right.
  - Row 2: the full-width music card.
- You prefer **squares** to tall rectangles.

### Visual style

- **Liquid glass / frosted glass** cards:
  - a lit rim, a soft inner glow, a sheen and fine frost grain
  - the darkened home wallpaper behind everything, blurred inside each card
  - a blue glow behind the cards if the wallpaper can't be read
- **Type** should be classy, clean and readable. No rounded, cartoonish ("loony tunes") digits.
- **All text** uses the speedometer's liquid glass style: shaded white and a bright edge on big digits.
- **Text shadows** must be very subtle. Heavy drop shadows looked off.
- **Buttons** should feel satisfying:
  - springy motion and a haptic tick
  - **no grey ripple circle** or highlight box behind anything

## What was built

### 1. Speedometer card (top-left square)

- **Speed source:** GPS speed in km/h.
  - It reads `0` when stopped, ignoring readings under 2 km/h.
  - It shows `– –` when there's no signal for 3 seconds.
  - The number glides between readings.
- **Ticks:**
  - 23 ticks run around the left, top and right edges, with the bottom left open.
  - Each tick runs between two invisible rounded rectangles, so all outer ends and all inner ends line up and follow the card's corners.
  - They're 4.5dp thick.
- **Scale:** 0 to 100 km/h, with no labels. Ticks light up as far as the current speed.
- **Marker:** an **orange** tick, 6.5dp thick and 3dp longer than the others, inward.
- **Red zone:** the ticks above **75 km/h** deepen step by step to full red. The zone is **always shown**, at any speed.
- **Number:**
  - Liquid glass digits, drawn as clean shapes so there are no stray lines in Roboto's 6 and 8.
  - Medium weight, with a subtle shadow.
- **Overspeed:** after more than **20 seconds above 65 km/h**, the number slowly turns red over about 10 seconds. It returns to white as soon as you're at 65 or below.
- **Not wanted, now gone:**
  - a red tint over the whole card, since only the ticks should redden
  - the first stroke-drawn digits, which looked cartoonish

### 2. Navigation card (top-right square)

- **Source:** Google Maps' navigation notification, using notification access.
  - It reads the normal text fields, or Maps' own custom layout if that's what Maps uses.
- **Colour:** green-tinted glass.
- **Layout:**
  - Left: "In", the distance in glass digits, then the instruction (up to 3 lines).
  - Right: the turn arrow, side by side with the words, not stacked.
- **Arrows:**
  - Maps' own arrow picture comes first.
  - Drawn arrows are the backup, chosen from the instruction text: left, right, slight, sharp, U-turn, exit, roundabout and straight.
  - A bare road name gives no arrow.
  - Exit and roundabout direction follows the phone's country (left-hand traffic in India).
- **Idle states:** "No navigation" or "Tap to allow notification access".
- **Status: not verified against a real Maps route.** Debug builds log what Maps sends (tag `MapsNav`).

### 3. Music card (row 2, full width)

- **Layout** (after your reference #12, with the album art from #11):
  - Album art, with the title and artist **scrolling** when too long.
  - Play times above a thin progress line. The times are 14sp and grow upward without moving anything.
  - The played part of the line **glows**.
  - Controls: **thumbs-up (like)**, rewind, play/pause, forward and **shuffle**.
- **Animations:**
  - Play and pause **morph** into each other.
  - Rewind and forward kick left or right.
  - Like and shuffle pop.
  - Every button sinks under your finger and gives a haptic tick.
  - Faded buttons don't respond.
- **Background:** a **50/50 blend** of a blurred gradient made from the cover's main colours and the zoomed, blurred cover itself.
  - You went from gradient, to art, to gradient, and then chose the blend.
  - The balance is `ART_SHARE` in `MusicCard.kt`.
- **YouTube Music first:**
  - It's preferred when nothing else is playing.
  - With nothing loaded, tapping the card opens it.
  - Tapping the art or title opens whichever player is playing.
- **Verified on the emulator with real YouTube Music 9.47:**
  - Like and undo-like work, and the thumb fills and empties.
  - Shuffle works.
  - Play, pause and forward work.
  - Previous restarts the song first.
- **YT Music button names** describe the *current state*:
  - "Shuffle off" means shuffle is off.
  - "Undo like" means the song is liked.
  - There's a test covering this, using YT Music's exact names.

### 4. Background and permissions

- The **wallpaper** needs "All files access", which you switch on. It's the only way Android lets an app read the wallpaper, and Google Play would reject it.
- **Location** must be precise, and is used only while the app is open.
- **Notification access** is shared by navigation and music.

### 5. Geo Tracker card: built, then deleted

- **What it was:** ride time, distance, elevation and an orange pause/continue button.
- **What happened:** it went from a rectangle, to a square, to your sketched layout. Then you asked for it to be **deleted**, and its code is removed.
- **Spec:** the functional spec is in `geotracker-card-spec.md`, in case you want it rebuilt later.

## Things tried and reversed

| Tried | Outcome |
|---|---|
| Flat dark grey card with a border | Replaced by liquid glass |
| Gutter of 12dp, then 6dp, 4dp, 8dp and 6dp | Final: 3dp edges, 6dp between cards |
| Red tint over the whole speed card | Moved to the ticks only |
| Blurred art only, then gradient only | Final: 50/50 blend |
| Geo Tracker card as a 30% tall rectangle | Changed to a square, then deleted |

## Open items

- **Real-phone check:** nothing has been tried on the S24 itself yet.
  - Real GPS speed on a ride
  - Real Google Maps turn data and arrows
  - Haptics and animation feel
  - Readability in sunlight
  - How the camera hole sits near the card corners
- **Version control:** none. A local git checkpoint was offered but not set up.
- **Emulator state at the end of the session:**
  - It had stopped responding.
  - It may still have an old build with the deleted card, possibly showing made-up test values ("128.4 km", "1,204 ft").
  - A screen-size override may still be active (`adb shell wm size reset` and `adb shell wm density reset` fix it).
  - Notification access for the app was left on there.

## Things done on the emulator during testing

- **YouTube Music:**
  - Played "Stop The Wedding!" and "My Moon My Man".
  - Liked the first one, then removed the like.
  - Toggled shuffle on and back off.
  - Left YouTube Music paused.
- **Geo Tracker:** paused the recording once and resumed it. Stop was never pressed.
- **The emulator itself:** restarted it once, to fix a display glitch where every app window showed black.

## Main files

| Path | What it holds |
|---|---|
| `MainActivity.kt` | Layout of the rows, permissions, always-on screen |
| `speed/` | GPS speed and speed maths |
| `nav/` | Maps notification reading, turn text and arrow choice |
| `music/` | Media session, colours from the art, like and shuffle matching |
| `ui/DashCard.kt` | The glass card |
| `ui/Backdrop.kt`, `ui/Blur.kt` | The wallpaper background and blur |
| `ui/BurnInShift.kt` | The idle shift |
| `ui/Speedometer.kt`, `ui/GlassNumber.kt` | The speedometer and its glass digits |
| `ui/GlassText.kt` | Glass text for everything else |
| `ui/NavCard.kt`, `ui/TurnSymbol.kt` | The navigation card and drawn arrows |
| `ui/MusicCard.kt` | The music card |

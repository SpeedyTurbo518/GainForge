# GainForge: offline training and meal tracker

**By STG Studios** · [License](LICENSE) · [Terms of Service](TERMS.md)

A native Android app (Kotlin + Jetpack Compose) with a matching **Galaxy Watch (Wear OS)** app. Everything works offline: data lives only on the phone, and the watch syncs over Bluetooth.

Download the official APKs from the **[Releases](../../releases)** page:

| File | Install on |
|---|---|
| `GainForge-phone.apk` | Android phone (Android 8.0+) |
| `GainForge-watch.apk` | Galaxy Watch4 or newer (Wear OS 3+) |

## What's inside (2.2)
A dead-simple tracker for one fixed bodyweight program and meal plan. Edit `app/.../data/Plan.kt` to change it.

**Look:** black and white with bright baby-blue → aqua accents and frosted-glass panels. The floating tab bar and rest bar use a real backdrop blur ([Haze](https://github.com/chrisbanes/haze)).

**Phone: three tabs**
- **Workout**: Monday = Day A, Tuesday = Day B (7:00–8:15 AM, Gold's Gym LaGrange). Other days are rest days, and you can start either day by hand. Tap an exercise to see its easier and harder versions. Log reps and added weight for each set. Ticking a set starts a 2-minute rest timer that vibrates when it's done. When every set hits the top of the range, the card shows **Go harder**. A **checklist** at the top tracks each exercise; tap a circle to tick off a whole exercise, or tap a name to jump to it. Finishing the last set of Day A or Day B plays a **completion animation** (a ring closes, a check draws in).
  - Day A: pull-ups 4×5–8, push-ups 4×8–12, Bulgarian split squats 3×8–10/leg, inverted rows 3×8–12, hanging knee raises 3×10.
  - Day B: dips 4×6–10, chin-ups 3×6–10, box pistol squats 3×5–8/leg, pike push-ups 3×8–12, single-leg glute bridges 3×10/leg, L-sit hold 3 × max time (30 s counts as the top).
- **Meals**: Shake 1, Shake 2, beef-pasta dinner and Shake 3, each with a checkbox, plus "Creatine taken". Calories and protein add up against ~2,780 cal / ~150 g.
- **Shopping**: a weekly checklist grouped into Supplements, Dairy, Meat, Pantry and Produce.
- **Reset**: each tab has a Reset button at the top right (today's sets, today's meal checks, or the shopping list). It asks before clearing anything.

**Wear OS watch: four swipe pages, no scrolling lists**
1. **Workout**: set number, a short exercise name, one big rep count with − / +, the goal, and **LOG SET**. Logging a set jumps to the rest timer. The last set plays the completion animation with a success buzz.
2. **Rest**: a 2:00 ring countdown that says what's next and vibrates when it's done.
3. **Checklist**: every exercise for the day on one screen; tap one to jump to it.
4. **Next meal**: the next shake, meal or creatine, with one big check button.

Everything is offline. The phone holds the data, and the watch syncs over Bluetooth. Taps made on the watch while the phone is away are queued and sent later.

## Install on the phone
Copy `GainForge-phone.apk` to the phone and open it. Allow "Install unknown apps" for your file manager.

> **Upgrading from 1.0:** 2.0 is signed with a new key, so uninstall 1.0 first on both the phone and the watch.

## Install on the Galaxy Watch
The watch app has to be sideloaded once over Wi-Fi:
1. On the watch: **Settings → About watch → Software info** → tap **Software version** 5 times to turn on Developer options.
2. **Settings → Developer options** → turn on **ADB debugging** and **Wireless debugging**. Tap **Wireless debugging → Pair new device** to see a pairing code and IP:port. The watch and PC must be on the same Wi-Fi.
3. On the PC, using `adb` from the [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools):
   ```
   adb pair <watch-ip>:<pair-port>        (enter the 6-digit code)
   adb connect <watch-ip>:<debug-port>
   adb -s <watch-ip>:<debug-port> install GainForge-watch.apk
   ```
4. Open GainForge on the phone once, then on the watch. With the phone nearby (paired through the Galaxy Wearable app), today's plan syncs automatically.

> Both APKs must keep the same package name (`com.gainforge.app`) and be signed with the same key, or the phone and watch can't talk to each other. Build them together as shown below.

## Build from source
For STG Studios and authorized contributors only. The [License](LICENSE) doesn't allow publishing or sharing your own builds.

Requirements: JDK 17 and the Android SDK (platform 36, build-tools 35). Create `local.properties` with your SDK location, for example `sdk.dir=/path/to/Android/Sdk`. Then run:
```
export JAVA_HOME=/path/to/jdk-17
./gradlew assembleRelease
```
On Windows, use `set JAVA_HOME=C:\path\to\jdk-17` and `gradlew assembleRelease`.

The outputs are `app/build/outputs/apk/release/app-release.apk` and `wear/build/outputs/apk/release/wear-release.apk`.

## Code map
- `app/.../data/Plan.kt`: the workouts, meals, targets and shopping list
- `app/.../data/Store.kt`: offline storage, set logging and the "Go harder" rule
- `app/.../data/RestTimer.kt`: the 2-minute rest timer
- `app/.../ui/Glass.kt`: colors, frosted-glass surfaces and controls
- `app/.../ui/Complete.kt`: the day-complete animation
- `app/.../ui/*`: the Workout, Meals and Shopping tabs
- `app/.../wear/WatchSync.kt`: phone ↔ watch Data Layer sync
- `wear/...`: Wear OS app

## License and Terms
GainForge is **proprietary software**. You may view the code and install the official release APKs for personal, non-commercial use. Copying, modifying, redistributing or rebranding it is not allowed without written permission. See [LICENSE](LICENSE).

Using the app means you agree to the [Terms of Service](TERMS.md). GainForge gives general fitness and nutrition guidance, **not medical advice**. Talk to a doctor before starting a new diet or exercise program.

© 2026 STG Studios. All rights reserved.

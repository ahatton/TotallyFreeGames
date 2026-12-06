# TotallyFreeGames

One Android app with lots of free games inside. Launch it, pick a game from the neon game picker, and play. No ads, no accounts, no in-app purchases.

## Games

| Game | What it is |
|---|---|
| **Neon Noodle** | Steer a glowing snake around an endless neon world, eat orbs to grow, and bite chunks out of smaller snakes. NPC snakes do the same, just less cleverly. Landscape, two-handed, with boost, speed pads, difficulty levels, and synthesised music. [Design spec](docs/neon-noodle-spec.md) |

More games coming.

## Building

Requirements: Android SDK (platform 35, build-tools 36) and a JDK 21 installed. Gradle finds JDK 21 automatically (`gradle/gradle-daemon-jvm.properties`).

1. Create `local.properties` with your SDK path, e.g. `sdk.dir=C:/Users/<you>/AppData/Local/Android/Sdk`.
2. Build the APK:
   ```
   ./gradlew assembleDebug
   ```
3. Install on a phone with USB debugging on:
   ```
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

## Project layout

```
app/src/main/java/com/totallyfreegames/
  launcher/      game picker (LauncherActivity, LauncherView, GameCatalog)
  neonnoodle/    Neon Noodle game (its own Activity + engine)
docs/            one design spec per game
```

### Adding a game

1. Put its code in its own package, e.g. `com.totallyfreegames.mygame`, with an `Activity` as its entry point.
2. Register the Activity in `app/src/main/AndroidManifest.xml` (pick its `screenOrientation` there).
3. Add a `GameEntry` to `GameCatalog.games` (title, tagline, accent colour, animated preview).
4. Add `docs/<game>-spec.md`.

Everything (graphics and sound) is generated in code — no downloaded assets.

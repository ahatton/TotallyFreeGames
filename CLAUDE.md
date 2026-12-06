# TotallyFreeGames (Android)

One Android app containing many games. It opens to a game picker; each game is its own Activity in its own package. See [README.md](README.md) for layout and how to add a game.

## Specs
- Each game has a design spec in `docs/` — currently [docs/neon-noodle-spec.md](docs/neon-noodle-spec.md). Read the relevant spec before building or changing a game's gameplay, and keep it up to date when the user changes a design decision.

## Key points
- Native Kotlin Android app, no game engine, no androidx; `Canvas` rendering. Graphics and audio are generated in code (no downloaded assets).
- App id / namespace: `com.totallyfreegames`. Launcher: `launcher/LauncherActivity`. Register new games in `AndroidManifest.xml` and `launcher/GameCatalog.kt`.
- Output: debug APK via `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.

## Code map (`app/src/main/java/com/totallyfreegames/`)
- `launcher/` — `LauncherActivity`, `LauncherView` (neon card grid), `GameCatalog` (list of games + previews).
- `neonnoodle/` — Neon Noodle:
  - `Game.kt` — state machine, rules (eating, biting, death, spawning), input. Called under `synchronized(game)`.
  - `Snake.kt` — path-following body; `Brain.kt` — NPC AI personalities.
  - `Renderer.kt` — sprites + all drawing incl. HUD; `Hud.kt` — HUD/menu layout and hit tests.
  - `Audio.kt` — synthesised SFX (SoundPool) and streamed music loop.
  - `Skin.kt` — player customisation data (colours, patterns, presets, saved `SkinConfig`), skin sprites, trail particles.
  - `FaceArt.kt` — vector-drawn eyes, hats and trail shapes; `Customize.kt` — the Customise screen.
  - `Util.kt` — tuning constants (`Cfg`), `Difficulty` presets, palette, names, spatial `Grid`, speed `Pads`.

## Environment
- Windows; Android SDK at `%LOCALAPPDATA%\Android\Sdk` (no ANDROID_HOME set). `local.properties` (gitignored) uses forward slashes: `sdk.dir=C:/Users/<you>/AppData/Local/Android/Sdk`.
- JDK on PATH is Corretto 25 (too new for AGP). `gradle/gradle-daemon-jvm.properties` asks Gradle for JDK 21, which it auto-detects (Corretto 21 is installed). No JAVA_HOME needed.
- No emulator image installed; test on the user's USB-connected Pixel 9 Pro XL with `adb` (`platform-tools/adb.exe install -r ...`, screenshots via `adb exec-out screencap -p`).

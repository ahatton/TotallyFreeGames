# TotallyFreeGames (Android)

One Android app containing many games. It opens to a game picker; each game is its own Activity in its own package. See [README.md](README.md) for layout and how to add a game.

## Specs
- Each game has a design spec at `games/<name>/SPEC.md` — currently [games/neonnoodle/SPEC.md](games/neonnoodle/SPEC.md). Read the relevant spec before building or changing a game's gameplay, and keep it up to date when the user changes a design decision.

## Key points
- Native Kotlin Android app, no game engine, no androidx; `Canvas` rendering. Graphics and audio are generated in code (no downloaded assets).
- App id / namespace: `com.totallyfreegames`. Modules: `:app` (launcher), `:core` (shared `GameInfo` contract + helpers), and one module per game under `games/` (auto-included by `settings.gradle.kts`, auto-added as app dependencies). Shared Android config lives in the root `build.gradle.kts`.
- Games must stay independent: a game depends only on `:core`, declares its own Activity in its own manifest, uses its own SharedPreferences file, and is registered with one line in `app/.../launcher/GameCatalog.kt`. See README "Adding a game".
- Output: debug APK via `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.

## Code map
- `app/src/main/java/com/totallyfreegames/launcher/` — `LauncherActivity`, `LauncherView` (neon card grid), `GameCatalog` (list of `GameInfo`s).
- `core/src/main/java/com/totallyfreegames/core/` — `GameInfo` (card title/tagline/accent/preview/Activity), `Immersive.kt` (`hideSystemBars`).
- `games/neonnoodle/src/main/java/com/totallyfreegames/neonnoodle/` — Neon Noodle:
  - `NeonNoodleGame.kt` — its `GameInfo` (launcher card + preview); `NeonNoodleActivity.kt` — entry point.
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

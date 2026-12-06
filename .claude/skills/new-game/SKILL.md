---
name: new-game
description: Add a new game to the TotallyFreeGames collection. Covers the spec Q&A, scaffolding a games/<x> module, registering it on the picker, and testing on the phone. Use when the user wants to make, start or plan a new game in this app.
---

# Adding a new game to TotallyFreeGames

Each game is its own Gradle module in `games/<x>/`, where `<x>` is a short lowercase name such as `neonnoodle`. Use Neon Noodle (`games/neonnoodle/`) as the reference for structure and code style. Don't copy its gameplay.

## 1. Design the game with the user (before any code)

Ask questions in small batches until the design is clear. Cover:
- the core loop and goal
- controls (touch, one or two hands, orientation)
- win/lose or endless with a high score
- difficulty, including a very easy option for young kids
- look (neon theme to match the app)
- sound
- kid-friendly extras

When the user has to choose between looks, show small visual mockups rather than describing them.

Write the result to `games/<x>/SPEC.md`, in the same shape as `games/neonnoodle/SPEC.md`. Build only when the user says to.

The game must be original. It can share a genre or mechanics with existing games, but must not recreate a specific game's name, characters, art, music or levels.

## 2. Scaffold the module

```
games/<x>/
  build.gradle.kts                 copy of games/neonnoodle/build.gradle.kts, namespace "com.totallyfreegames.<x>"
  CLAUDE.md                        short summary + code map (like games/neonnoodle/CLAUDE.md)
  SPEC.md
  src/main/AndroidManifest.xml     declares the Activity (exported="false", screenOrientation, configChanges)
  src/main/java/com/totallyfreegames/<x>/
    <Name>Game.kt                  object <Name>Game : GameInfo  (title, tagline, accent, activity, drawPreview)
    <Name>Activity.kt              entry point; call hideSystemBars() in onCreate/onResume/onWindowFocusChanged
    ...                            the game itself (SurfaceView loop, state, renderer, audio)
```

Rules:
- **Dependencies:** depend only on `project(":core")`. Never import another game's package.
- **Saved data:** use the game's own SharedPreferences file, `getSharedPreferences("<x>", MODE_PRIVATE)`.
- **Assets:** draw graphics and synthesise audio in code. No downloaded assets, no androidx, no game engine.
- **Leaving the game:** include a way back to the picker (a "Games" button and/or back), and handle pause and resume.
- **Shared code:** move code into `core/` only if another game already needs it.

There's no need to touch `settings.gradle.kts` or `app/build.gradle.kts`. Any `games/*` folder that has a `build.gradle.kts` is picked up automatically.

## 3. Register it on the picker

Add `<Name>Game` to the list in `app/src/main/java/com/totallyfreegames/launcher/GameCatalog.kt`. The list order is the card order. This is the only change in `app/`.

## 4. Document

- Add a row for the game to the Games table in `README.md`.
- If the new game changes anything general, update the root `CLAUDE.md`.

## 5. Build and test

1. Run `./gradlew assembleDebug`.
2. Install on the phone: `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe install -r app/build/outputs/apk/debug/app-debug.apk`.
3. Start `com.totallyfreegames/.launcher.LauncherActivity`.
4. Screenshot the picker. Check that the new card and its preview look right.
5. Tap the card and play-test with taps and swipes. Take screenshots to check layout, and run `logcat -d -b crash` to check for crashes.
6. Confirm the existing games still open.

Commit and push only when the user asks.

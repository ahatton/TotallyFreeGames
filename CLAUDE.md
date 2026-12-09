# TotallyFreeGames (Android)

**The aim:** one Android app that holds a growing collection of free games. No ads, accounts or purchases. It opens to a neon game picker, and each card launches a game. Neon Noodle (a snake game) is the first. More games will be added over time, each built and changed on its own.

Players include young kids, so keep menus simple and big, offer an easy mode, and add kid-friendly fun such as customisation.

## How the code is organised

```
app/        the installable app: game picker (launcher/) + GameCatalog (the list of games)
core/       shared by all games: GameInfo (what a card shows) + small helpers (hideSystemBars)
games/<x>/  one Gradle module per game: its code, AndroidManifest.xml, SPEC.md, CLAUDE.md
```

- **Games are independent.**
  - A game module depends only on `:core`, never on another game.
  - It declares its own Activity in its own manifest.
  - It saves to its own SharedPreferences file.
  - Shared code goes in `core/` only when two or more games really need it.
- **Gradle wiring is automatic.** `settings.gradle.kts` includes every `games/*` folder that has a `build.gradle.kts`. `app` depends on all of them. Shared Android settings (SDK levels, Java 17) live in the root `build.gradle.kts`, so a game's build file only sets its namespace.
- **Each game has its own `games/<x>/CLAUDE.md`** with a code map. Read it before working on that game.

## Adding a new game (high level)

Use the `new-game` skill (`.claude/skills/new-game/SKILL.md`) for the full workflow. In short:
1. **Spec first.** Ask the user questions about the design, then write `games/<x>/SPEC.md`. Show visual options when there's a look or feel choice to make. Build only when the user says so.
2. **Scaffold.**
   - Create `games/<x>/build.gradle.kts`, copied from Neon Noodle with namespace `com.totallyfreegames.<x>`.
   - Add `src/main/AndroidManifest.xml` with the Activity, `exported="false"`, and its orientation.
   - Write an `object` implementing `GameInfo`: title, tagline, accent, animated card preview and Activity.
3. **Register.** Add that object to `GameCatalog.games` in `app/src/main/java/com/totallyfreegames/launcher/GameCatalog.kt`. This is the only change needed in `app/`.
4. **Document and test.**
   - Add `games/<x>/CLAUDE.md` (code map) and a row in the README games table.
   - Build and test on the phone.

## Conventions

- Native Kotlin, no game engine, no androidx. Draw with `Canvas` on a custom `SurfaceView` loop. Graphics and sound are generated in code; no downloaded or copyrighted assets.
- Visual style across the app is neon glow on dark navy. New games should fit in.
- Keep each game's `SPEC.md` up to date when the user changes a design decision.
- Commit or push only when the user asks.

## Build and test

- Build with `./gradlew assembleDebug`. The APK is at `app/build/outputs/apk/debug/app-debug.apk`.
- **Release builds for sharing** (`./gradlew assembleRelease`, APK at `app/build/outputs/apk/release/app-release.apk`):
  - They are signed with the user's own key. `keystore.properties` at the repo root (gitignored) points to the keystore and holds its passwords. Never commit either file or print the passwords.
  - Without `keystore.properties` the release APK comes out unsigned. Never fall back to the debug key: friends' installed copies only accept updates signed with the release key.
  - Raise `versionCode` (and `versionName`) in `app/build.gradle.kts` for every shared release.
  - Debug and release builds have different signatures, so one can't install over the other. Uninstall first; that wipes saved scores.
  - Friends download from GitHub Releases on `ahatton/TotallyFreeGames` (public).
- **Environment:**
  - Windows; the Android SDK is at `%LOCALAPPDATA%\Android\Sdk` (no ANDROID_HOME set).
  - `local.properties` is gitignored and uses forward slashes: `sdk.dir=C:/Users/<you>/AppData/Local/Android/Sdk`.
  - The JDK on PATH is Corretto 25, which is too new for AGP. `gradle/gradle-daemon-jvm.properties` asks Gradle for JDK 21, which it finds automatically. No JAVA_HOME needed.
- **Testing:**
  - No emulator is installed. Test on the user's USB-connected Pixel 9 Pro XL with `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe`.
    - Install with `install -r`; screenshot with `exec-out screencap -p > file.png`.
    - Tap with `shell input tap x y`.
    - Check for crashes with `logcat -d -b crash`.
  - Game Activities aren't exported, so start `com.totallyfreegames/.launcher.LauncherActivity` and tap a card. In portrait, the first card is at about (500, 600) and the second at about (500, 1100).

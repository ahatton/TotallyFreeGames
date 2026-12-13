# TotallyFreeGames

One Android app with lots of free games inside. Launch it, pick a game from the neon game picker, and play. No ads, no accounts, no in-app purchases.

## Games

| Game | What it is |
|---|---|
| **Neon Noodle** | Steer a glowing snake around an endless neon world, eat orbs to grow, and bite chunks out of smaller snakes. NPC snakes do the same, just less cleverly. Landscape, two-handed, with boost, speed pads, difficulty levels, and synthesised music. [Design spec](games/neonnoodle/SPEC.md) |
| **Neon Scribbles** | A drawing game for young kids: pens, crayon, neon, rainbow and sparkle brushes, mirror drawing, fill bucket, stamps and a rubber, on a blank page or one of 10 colouring pages. Saves pictures to Photos. Landscape. [Design spec](games/neonscribbles/SPEC.md) |
| **Neon Whiskers** | An endless runner for young kids: a glowing plush cat jumps over puddles, sleeping dogs and cactuses and collects fish. Hearts on Cat and Tiger; on Kitten you can't lose and the run ends with a nap. Power-ups, four changing scenes, colours and unlockable hats. Landscape, one tap. [Design spec](games/neonwhiskers/SPEC.md) |
| **Neon Racers** | A racing game for young kids with no computer opponents: drive a glowing toy vehicle down a pseudo-3D neon road, beat the clock for 1-3 stars, and spend coins on speed, turbo and grip upgrades and new vehicles (scooter, ice-cream van, monster truck, unicorn cart, rocket car). Four worlds of four races, animal drivers, paint colours, horns, and a Helper mode that steers for you. Landscape. [Design spec](games/neonracers/SPEC.md) |
| **Neon Links** | A puzzle game: drag glowing lines to join pairs of matching coloured nodes without crossing. Join every pair to solve the level, and fill every square for a bonus star. Six packs from an easy 4x4 to 9x9, 30 levels each, with undo, hints, smiley nodes, colour themes and a musical note for each colour. Portrait. [Design spec](games/neonlinks/SPEC.md) |
| **Neon Plop** | A silly flinging game for kids: pull back on a glowing poop like a slingshot and fling it into the toilet. It bounces off rubber ducks and shower curtains, dodges fans, towels and a snapping lid, and grabs golden sweetcorn. 20 levels in 4 bathrooms, 1-3 stars each, Easy and Normal modes, and Poop Pal dress-up (hats, eyes, colours, six fart sounds, trails) unlocked with stars. Landscape. [Design spec](games/neonplop/SPEC.md) |
| **Glow Mirrors** | A light-beam puzzle game: tap mirrors to turn them so neon laser beams bounce into every sleepy crystal, which wakes up, smiles and plays a note. 75 levels in 5 packs (Basics, Colours, Splitters, Portals, Mix), with colour filters, beam splitters and portals, 1-3 stars for using the fewest taps, free undo and hints, and beam colours and board themes unlocked with stars. Landscape. [Design spec](games/glowmirrors/SPEC.md) |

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

Each game is its own Gradle module, so games are built separately and can't depend on each other.

```
app/                 the installable app: the game picker (launcher/) and the list of games
core/                shared by all games: GameInfo (what the picker shows) and small helpers
games/
  neonnoodle/        Neon Noodle: its code, its AndroidManifest.xml (its Activity) and SPEC.md
  neonscribbles/     Neon Scribbles, the drawing game
  neonwhiskers/      Neon Whiskers, the cat runner
  neonlinks/         Neon Links, the connect-the-colours puzzle
  neonplop/          Neon Plop, the poop-flinging game
  glowmirrors/       Glow Mirrors, the light-beam puzzle game
  neonracers/        Neon Racers, the racing game
build.gradle.kts     shared Android settings for core and every game module
```

### Adding a game

1. Create `games/<name>/` with a `build.gradle.kts` (copy `games/neonnoodle/build.gradle.kts` and change the namespace to `com.totallyfreegames.<name>`). Gradle picks up any folder in `games/` automatically, and the app depends on it.
2. Add `src/main/AndroidManifest.xml` declaring the game's `Activity` (with `exported="false"` and its `screenOrientation`).
3. Add an `object` implementing `com.totallyfreegames.core.GameInfo` (title, tagline, accent colour, animated card preview, Activity class).
4. Add that object to `GameCatalog.games` in `app/` (the list order is the card order).
5. Write `games/<name>/SPEC.md`.

A game should keep its own saved data in its own `SharedPreferences` file (e.g. `getSharedPreferences("<name>", ...)`) and only use `core` for shared code.

Everything (graphics and sound) is generated in code — no downloaded assets.

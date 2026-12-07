# Neon Whiskers

A landscape endless runner for young kids: a soft glowing plush cat runs through a neon world. Tap to jump (hold for higher) over puddles, sleeping dogs and prickly plants, and collect fish. Hearts on Cat/Tiger; on Kitten you can't lose, and the run ends with a nap on a cushion bed at 500 m. The design spec is [SPEC.md](SPEC.md). Read it before changing gameplay, and update it when a design decision changes.

## Code map (`src/main/java/com/totallyfreegames/neonwhiskers/`)

**App wiring**
- `NeonWhiskersGame.kt`: the game's `GameInfo`, i.e. its launcher card and animated preview.
- `NeonWhiskersActivity.kt`: entry point; also handles lifecycle and back.
- `GameView.kt`: the `SurfaceView` game loop (fixed 60 Hz sub-steps).

**Rules and simulation**
- `Game.kt`: the state machine (TITLE, PLAYING, PAUSED, ENDING, RESULTS, DRESSUP), jump physics, bumps, hearts, pickups, the Kitten nap ending, saving, and all input.
  - The game loop and the UI thread both call it inside `synchronized(game)`.
  - World x is in px; `camX` is the distance run. The cat stays at a fixed screen x; `catY` is its height above the ground.
- `World.kt`: obstacles, fish and pickups (`Thing`), particles, and the spawner. `World.timeAbove` simulates a full jump so every obstacle it spawns can be cleared at the current speed.

**Drawing and sound**
- `Critter.kt`: `Pose`, the `Critter` interface, `CatCritter` (the plush cat in all its poses) and `HatArt`.
  - **New critters** (bunny, puppy...) go here as new `Critter` implementations; the rules don't need to change.
- `WorldArt.kt`: fish, hearts, power-up bubbles, obstacles and the nap bed.
- `Scenery.kt`: the four parallax backgrounds (Night city, Park, Beach, Space) and each scene's obstacle colours.
- `Renderer.kt`: draws every screen, the HUD and the menus. `Hud.kt`: button layout and hit tests.
- `Audio.kt`: synthesised sound effects (SoundPool) and a streamed chiptune loop. Sound and music toggle separately.

**Tuning**
- `Util.kt`: tuning constants (`Cfg`), `Difficulty` presets (Kitten, Cat, Tiger), colours (`Looks`), hat names and unlock costs (`Hats`).

## Notes
- Saved data goes in the `neon_whiskers` SharedPreferences file: `best_0..2` (per difficulty), `fish_total`, `difficulty`, `colour`, `hat`, `sound`, `music`.
- **Kitten** is the default and is for young kids: bumps only wobble the cat. Keep it gentle.
- **Reset progress** on the title screen (`Game.resetProgress`) clears `best_0..2` and `fish_total` after an are-you-sure box.
- **Phone tap points** (landscape, 2244x1008): title Play (1525, 630), Dress up (1525, 815), Kitten/Cat/Tiger (1143 / 1525 / 1907, 412), Reset progress (275, 924); reset box No (825, 725), Yes (1418, 725); in game pause (2140, 95); pause menu Resume/Restart/Home at x 1122, y 312 / 435 / 557.
- Lifetime fish are saved when a run ends, when leaving it from the pause menu, and when the app goes to the background.

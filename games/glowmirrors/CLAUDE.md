# Glow Mirrors

A landscape light-beam puzzle: tap mirrors to turn them (45° per tap) so laser beams bounce into every crystal. Five hand-picked packs of 15 levels. Stars come from using the fewest taps. The design spec is [SPEC.md](SPEC.md). Read it before changing gameplay, and update it when a design decision changes.

## Code map (`src/main/java/com/totallyfreegames/glowmirrors/`)

**App wiring**
- `GlowMirrorsGame.kt`: the game's `GameInfo` (launcher card). The preview turns one mirror step by step until the crystal wakes.
- `GlowMirrorsActivity.kt`: entry point; lifecycle and back.
- `GameView.kt`: the `SurfaceView` loop (60 Hz sub-steps) and touch. Only touch-downs matter; every action is a tap.

**Rules (plain Kotlin, no Android, so tests can use them)**
- `Model.kt`:
  - `Level` holds the pieces and parses a map.
  - `Tracer` follows every beam and records which crystals are lit, which are hit by the wrong colour, the beam segments (in half-cell units) and the sparks.
  - `Solver` tries every position of every turnable piece. It gives the solutions, par (fewest taps from the start) and stars.
- `Levels.kt` / `LevelData.kt`: the 75 level maps (tokens are explained in `Level.parse`).
- `Game.kt`:
  - Screens: PACKS, LEVELS, PLAY and STYLE, plus the reset box and solved overlay.
  - Layout, buttons, progress, saving, particles and all input.
  - Turning, undo, restart and hint.
  - It solves a level when the level opens (cached), for par and hints.
  - The loop and the UI thread both call it inside `synchronized(game)`.

**Drawing and sound**
- `BoardArt.kt`: draws a board in the "thin laser" look: walls, filters, portals, beams with flowing specks, mirrors, lasers, crystal faces and the hint ring. Shared by the play screen and the card preview.
- `Renderer.kt`: every screen, the pack icons, the side buttons, stars, the solved box and the reset box.
- `Themes.kt`: puzzle colours (the same in every theme), portal colours, board themes and beam styles with their star costs.
- `Audio.kt`: synthesised sounds (a note per crystal colour, tink, bonk, puzzled, whoosh, sparkle, hint, click) and a streamed 16 s ambient music loop. The music plays only on the play screen.

## Tests (`src/test/`)
- `LevelCheckTest`: every level can be solved, isn't solved at the start, is at most 10x6 and has at most 70,000 mirror combinations. It also prints par for each level. Run with `./gradlew :games:glowmirrors:testDebugUnitTest -i`.
- `LevelBuilderTest`: a design helper. It lays out random beam paths, scrambles them, keeps ones the solver likes and writes `build/level-candidates.txt`. It runs only with the environment variable `GEN_LEVELS=1`. The levels in `LevelData.kt` are a chosen copy, so rerunning the helper changes nothing in the game.

## Notes
- Every crystal must be lit at once, so a wrong-coloured "decoy" crystal makes a level impossible. Each crystal needs a beam that can reach it in its own colour (or it must be white).
- The beams re-trace once every mirror has finished turning (at least `Game.TURN_TIME` after a tap). Several quick taps spin a mirror faster so it catches up.
- The chosen beam style applies only on boards without puzzle colours (`Level.colourful`, `Game.beamStyle()`). Elsewhere white beams stay plain white, so Green, Gold or Rainbow can't be mistaken for a puzzle colour.
- Saved data goes in the `glowmirrors` SharedPreferences file:
  - `stars_<pack>` (15 digits, 0-3) and `open_<pack>` (levels open), with packs 0-4.
  - `current`: the unfinished board, as `"<pack>,<level>|<taps>|<turnable positions>|<undo cells>"`.
  - `theme`, `beam` and `sound`.
- Unlocks are worked out from total stars. Reset progress keeps the chosen theme and beam selected, even if they're locked again.
- Changing a level changes its par, so saved stars may no longer match. Avoid it once released.
- **Phone tap points** (landscape, 2244x1008):
  - On the picker (portrait, scrolled to the bottom), the Glow Mirrors card is at about (500, 1300).
  - Pack screen: Games (315, 80), the pack tiles across the middle (Basics 372, 520 … Mix 2020, 520), Style (1120, 925).
  - Level picker: level 1 is at (300, 300).
  - Play screen, right-hand column: Back (2090, 130), Undo (2090, 380), Restart (2090, 625), Hint (2090, 870).
  - Solved box buttons: Levels (725, 750), Try/Play again (1120, 750), Next level (1515, 750).
- Phone testing installs the signed **release** build over the existing app (`install -r`), which keeps all games' saved progress. A debug build can't install over it without uninstalling.

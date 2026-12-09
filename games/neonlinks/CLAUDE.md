# Neon Links

A portrait puzzle game: drag lines to join pairs of same-coloured nodes on a grid. Lines can't cross or share a square. Joining every pair solves the level (1 star); covering every square too gives a bonus star. Six packs (4x4 to 9x9) of 30 generated levels. The design spec is [SPEC.md](SPEC.md). Read it before changing gameplay, and update it when a design decision changes.

## Code map (`src/main/java/com/totallyfreegames/neonlinks/`)

**App wiring**
- `NeonLinksGame.kt`: the game's `GameInfo`, i.e. its launcher card; the preview draws a 5x5 solution in, pair by pair.
- `NeonLinksActivity.kt`: entry point; lifecycle and back.
- `GameView.kt`: the `SurfaceView` loop (60 Hz sub-steps) and touch. Move events replay their history so fast swipes don't skip squares.

**Rules**
- `Puzzle.kt`: the seeded level generator. `generate(n, level)` always gives the same puzzle: a random path through every cell ("backbite" shuffled zig-zag), cut into pieces of at least 3, reshaped by trading end cells between touching pieces. The pieces are a full-fill answer (kept for hints); their ends become the nodes. `colourCount` sets pairs per level.
- `Board.kt`: the player's lines. `touchDown` / `touchMove` / `touchUp` implement the drawing rules (start at a node or a line, back up over your own line, blocked by other colours), plus undo (one step per stroke), restart, hint and save/load (`encode`/`decode`, which drops any saved line that isn't valid). A tap that never leaves its square is undone in `touchUp`, so tapping a joined node doesn't erase it.
- `Game.kt`: screens (PACKS, LEVELS, PLAY, THEMES, plus the reset box and solved overlay), layout, buttons, progress, saving, particles and all input. The loop and the UI thread both call it inside `synchronized(game)`.

**Drawing and sound**
- `BoardArt.kt`: draws a board in the "tinted trail" look (tinted squares, neon line, glowing nodes with faces). Shared by the play screen and the card preview.
- `Renderer.kt`: every screen, the bottom bar icons, stars, the solved overlay and the reset box.
- `Themes.kt`: the four colour themes (9 colours each, one per pair).
- `Audio.kt`: synthesised sounds: one pentatonic note per colour (plus quiet tick versions), bonk, whoosh, sparkle, click, hint.

## Notes
- Saved data goes in the `neonlinks` SharedPreferences file: `stars_<n>` (30 digits, 0-2), `open_<n>` (levels open), `current` (`"<n>,<level>|<lines>"`, the unfinished board), `theme`, `sound`.
- Changing the generator (or `colourCount`) changes every level, so players' stars would no longer match the boards. Avoid it once released, or reset progress with it.
- After solving with 1 star, "Fill every square" closes the overlay and keeps the lines so the player can reroute for the bonus star. It sets `Game.fillMode`, so joining all pairs no longer ends the level until every square is covered (`Game.isFinished`).
- Reopening a level whose saved board is already solved (left mid-"Fill every square") turns `fillMode` back on.
- Panels and boxes use the theme background, lightened (`Renderer.surface`).
- The solved box waits `Game.SOLVED_BOX_DELAY` seconds so the finished board can be seen; its buttons ignore taps until just after it appears.

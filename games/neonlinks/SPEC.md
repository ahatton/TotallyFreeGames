# Neon Links — Spec

An original puzzle game: a grid holds pairs of coloured nodes. Drag a line from each node to its partner. Lines can't cross or share a square. Join every pair to solve the level; cover every square too for a bonus star.

Part of TotallyFreeGames: native Kotlin, `Canvas` on a `SurfaceView`, no assets, no androidx. Module `games/neonlinks`, package `com.totallyfreegames.neonlinks`, SharedPreferences file `neonlinks`.

---

## 1. Core loop

1. Pick a size pack, then a level.
2. Drag from a node to draw a line, square by square, to the node of the same colour.
3. When every pair is joined the level is solved: celebration, stars, "Next level".
4. Solved with every square covered → 2 stars; solved with gaps → 1 star. Replaying can raise a level's stars, never lower them.

## 2. Platform

- **Portrait only** (`sensorPortrait`), fullscreen, screen kept on while playing. One-handed.
- Same build setup as the other games (see root `CLAUDE.md`).

## 3. Controls

- **Start a line:** touch a node, or the loose end of a line that's already drawn.
  - Touching a node that already has a line clears that line and starts again from this node.
  - A plain tap (no drag) on a node or line changes nothing, so a stray touch can't wipe a line; the change happens once the finger moves to another square.
  - Touching the middle of a line cuts it back to that square and carries on drawing from there.
- **Drag:** the line follows the finger square by square (up/down/left/right only). A fast diagonal drag fills in the steps between.
- **Blocked:** the line can't enter a square used by another colour's line, or any node except its own partner. The finger can keep moving, but the line stops at the last allowed square.
- **Backing up:** dragging back over your own line shortens it to that square.
- **Joining:** reaching the partner node completes the line; it stays joined when the finger lifts. Dragging on past the partner is ignored.
- Lifting the finger keeps a half-drawn line where it is.
- Touch is forgiving: the touched square is the nearest one to the finger, and a touch just off a node still counts.

## 4. Levels

- **Six packs, one per size:** 4x4, 5x5, 6x6, 7x7, 8x8, 9x9. **30 levels each**, all packs open from the start. Inside a pack, levels unlock in order (solve level N to open N+1).
- **4x4 is the easy mode for young kids:** 2–3 colours, big squares.
- Colours per size (roughly): 4x4: 2–3, 5x5: 3–4, 6x6: 4–5, 7x7: 5–6, 8x8: 6–7, 9x9: 7–9. Later levels in a pack lean toward the higher count and longer, twistier lines.
- **Puzzles are generated in code from a fixed seed** (`size`, `level`), so level 5 of 6x6 is always the same puzzle on every phone. Nothing stored except progress.
- **Generator:** build a solution that covers every square (random non-crossing paths that tile the grid, each at least 3 squares long), then keep only the end points as nodes. So every level can be solved with a full fill and the bonus star is always reachable. The puzzle doesn't need to have only one answer. Reject boards where a path is trivially short or two nodes of one colour sit next to each other on sizes above 4x4.
- The solution is kept in memory for hints.

## 5. Helpers (all unlimited, no cost)

- **Undo:** steps back one finger-stroke (each touch-down to lift is one step).
- **Restart:** clears every line on the board.
- **Hint:** draws one pair's full solution path, picking a pair not already drawn correctly. Lines in its way are cleared. Hints never cost stars.

## 6. Screens

- **Pack picker** (game's first screen): six big tiles (4x4 … 9x9), each showing a mini grid and stars earned (out of 60). "Games" button back to the picker, sound toggle, "Colours" button (themes), small "Reset progress" button.
- **Level picker:** grid of 30 big numbered buttons per pack, each with 0–2 stars; locked ones dimmed with a lock. Back button.
- **Play screen:** level title ("6x6 · Level 12") at the top, the board in the middle (as big as fits), and a bottom bar of big buttons: Back, Undo, Restart, Hint. A small "pairs joined 3/5" and "filled 84%" readout under the title.
- **Solved overlay:** the finished board shimmers for about 1.5 s first, then the box comes up with confetti falling in front; 1 or 2 stars pop in, "Next level" (big), then "Levels". With 1 star there's a gentle note "Fill every square for a bonus star" and a "Fill every square" button that closes the overlay and keeps the lines so the player can reroute them (from then on the overlay only comes back once every square is covered; Back leaves as normal); with 2 stars that button is "Play again" (fresh board).
- **Reset progress:** are-you-sure box ("No, keep it" / "Yes, reset"), as in Neon Noodle and Neon Whiskers. Yes clears stars and unlocks; theme and sound settings are kept. While the box is open only its buttons work; back closes it.
- Back button: play → level picker → pack picker → app picker. Pause and resume keep the board as it was (current lines saved when leaving).

## 7. Look — chosen: **C, tinted trail**

Picked from mockups (A glow tubes, B chunky candy, C tinted trail).

- Dark navy background, faint grid lines.
- Each square a line passes through gets a **soft tint of the line's colour**, so empty squares stand out.
- On top, a **medium-thick neon line** with rounded ends and corners.
- **Nodes:** filled glowing dots (bright core, soft halo) with a **little face**: two eyes and a mouth.
  - Not joined: flat mouth, eyes look toward the finger while you draw its colour.
  - Joined: big smile and a happy bounce; the pair blinks now and then.
- The line being drawn is slightly brighter, and its node pulses.
- Solving: the whole board flashes, lines shimmer end to end, then confetti and fireworks in the line colours.
- Glow is pre-rendered to bitmaps where possible (no per-frame blur).

### Colour themes (kid extra)

Picked from the "Colours" screen, saved. Each theme is a set of 9 easy-to-tell-apart colours plus background tint:

- **Neon** (default): pink, green, cyan, yellow, orange, purple, red, blue, white.
- **Candy:** softer pastel brights on a deep purple background.
- **Ocean:** aqua, blue, sea green, kelp green, coral, sunny yellow and more on deep blue.
- **Jungle:** greens, yellow, orange, red and brown-gold on dark green.

Colours within a theme must stay clearly different from each other.

## 8. Sound (synthesised in code)

- **Each colour has its own musical note** (notes of a pentatonic scale, so any mix sounds nice).
- Soft tick as the line steps into each square (pitch of its colour's note, quiet).
- Joining a pair plays its note clearly; blocked move gives a soft low "bonk".
- Solving plays a chord built from the level's colours, plus a sparkle for the bonus star.
- Undo / restart: soft whoosh. Mute toggle on the pack picker and play screen, saved.

## 9. Saved data (`neonlinks` SharedPreferences)

- Stars per level (0–2) for each pack; highest unlocked level per pack.
- Current board (lines) of the level last being played, so leaving and coming back resumes it.
- Theme, sound on/off.

## 10. Out of scope (for now)

Timers, move counters, bridges or warp squares, hand-made levels, daily puzzles, hex grids. Could be added later.

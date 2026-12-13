# Glow Mirrors — Spec

An original light-beam puzzle game. Lasers shoot neon beams across a grid. Tap mirrors to turn them so the beams bounce into every crystal. When every crystal is lit at once, the level is solved. Fewer taps earn more stars.

It's part of TotallyFreeGames: native Kotlin, `Canvas` on a `SurfaceView`, no assets and no androidx. Module `games/glowmirrors`, package `com.totallyfreegames.glowmirrors`, SharedPreferences file `glowmirrors`.

---

## 1. Core loop

1. Pick a pack, then a level.
2. The beams are always drawn live. Tap a mirror to turn it, and the beams re-route straight away.
3. When every crystal is lit at the same time, the level is solved: crystals cheer, a tune plays, and stars appear.
4. Stars depend on how many taps you used (see 5). Replaying can raise a level's stars but never lowers them.

## 2. Platform

- **Landscape only** (`sensorLandscape`), fullscreen, and the screen stays on while playing.
- Same build setup as the other games (see root `CLAUDE.md`).

## 3. Board and pieces

The board is a grid of squares, from about 4x3 in the first levels up to about 10x6. Beams travel only up, down, left and right, square by square.

- **Laser:** fixed in place and points one way. It fires a beam in its colour (white by default, or a set colour in later packs). A level can have more than one laser.
- **Mirror (tappable):** each tap turns it 45° clockwise through four positions: `|` → `/` → `—` → `\` → `|`.
  - At a slant (`/` or `\`) it bounces the beam 90°.
  - **Edge-on** to the beam (`—` for a sideways beam, `|` for an up/down beam), the beam passes straight by.
  - **Face-on** to the beam, the beam stops there with a small spark.
- **Fixed mirror:** works the same way but can't be turned. It has no ring (see 7) and gives a soft "bonk" if tapped.
- **Tapping** a crystal makes it wiggle and play its note. Tapping a laser or fixed piece gives a soft "bonk".
- **Crystal:** the target. A crystal is lit when a beam of its colour reaches it. A **white crystal** accepts any colour. A beam always stops at a crystal. A wrong-coloured beam doesn't light it, and the crystal looks puzzled.
- **Wall:** blocks the beam.
- **Colour filter:** a tinted glass square. A beam passes through and takes the filter's colour.
- **Splitter:** a half-silvered mirror that is always at a slant. The beam both passes through and bounces 90°, so one beam becomes two. Splitters with a ring can be tapped to flip between `/` and `\`.
- **Portals:** come in matching pairs. A beam that enters one comes out of its partner still travelling the same way.

Beam tracing follows each beam until it stops, leaves the board, or repeats a square it has already crossed in the same direction and colour. That last rule stops loops running forever.

## 4. Levels

- **Five hand-made packs of 15 levels**, each bringing in one new idea:
  1. **Basics:** one laser, 1–4 mirrors, small boards. Walls and fixed mirrors appear late in the pack. This pack is the easy pack for young kids. Its first levels need only one or two taps.
  2. **Colours:** coloured lasers, coloured crystals, colour filters.
  3. **Splitters:** one beam has to light several crystals.
  4. **Portals.**
  5. **Mix:** everything together, on the biggest boards.
- All packs are open from the start. Inside a pack, levels unlock in order (solve level N to open N+1).
- Levels are stored as text maps in code (`LevelData.kt`), with each piece's starting position. The first levels of each pack were made by hand to teach its idea. The rest were laid out with a design helper (`LevelBuilderTest`) that suggests beam paths, then picked and stored as fixed maps.
- **Every crystal must be lit at once.** So each crystal needs a beam of its colour that can reach it (white crystals accept any colour). There are no "decoy" crystals.
- **A solver** finds the fewest taps that solve each level (its "par"). Turning a mirror from one position to another costs the number of 45° steps clockwise; flipping a splitter costs 1.
  - A unit test runs the solver on every level, so each level is proven solvable and isn't already solved at the start.
  - The game also solves a level when it opens (at most 8 turnable pieces, so this is instant). That gives par and the hints.

## 5. Stars and helpers

- **Stars from taps:** 3 stars at par or fewer taps, 2 stars within par + max(2, par / 2), and 1 star for any other solve.
- A tap counter in the top right shows "Taps 4", with "3 stars: 3" (par) under it.
- **Undo:** takes back the last tap and its count, so undo is free. It's unlimited.
- **Restart:** returns every piece to its starting position and resets the counter.
- **Hint:** unlimited. It makes one mirror that's in the wrong position pulse, and shows a faint arrow for the way it should turn. Hints don't cost stars, but the taps still count.

## 6. Screens

- **Pack picker** (the game's first screen): five big tiles in a row, each with a little picture of its idea and stars earned (out of 45). Basics is marked "Easy". It also has a "Games" button back to the app picker, a sound toggle, a "Style" button (beam colours and board themes, see 7) and a small "Reset progress" button.
- **Level picker:** 15 big numbered buttons per pack, each showing 0–3 stars. Locked levels are dimmed and show a lock. There's a Back button.
- **Play screen:** the board fills the left and middle of the screen, as big as fits. A slim column of big buttons runs down the right side: Back, Undo, Restart, Hint. At the top are the level title ("Colours · Level 6") and the tap counter.
- **Solved overlay:** first the board celebrates for about 1.5 s (crystals bounce and the beams brighten, with fireworks). Then a box appears with confetti in the crystal colours and 1–3 stars popping in. Below them is a row of buttons: "Levels", "Try again" ("Play again" with 3 stars) and "Next level". With fewer than 3 stars, a gentle note says "Solve it in N taps for 3 stars".
- **Reset progress:** an are-you-sure box ("No, keep it" / "Yes, reset"), as in the other games. "Yes, reset" clears stars and open levels. The chosen theme and beam colour stay selected (others lock again), and the sound setting is kept.
- The Back button goes play → level picker → pack picker → app picker. Pausing and resuming keep the board, the mirror positions and the tap count as they were.

## 7. Look — chosen: **A, thin laser**

Chosen from mockups A (thin laser), B (chunky toy) and C (starry sparkle).

- Dark navy background with faint grid lines.
- **Beam:** a thin, bright, almost-white core with a soft coloured halo. Faint light specks flow along it so you can see which way it's going.
- **Mirrors:** glassy, pale-cyan lines across the square. A tappable mirror sits inside a faint ring so kids can see what they're allowed to tap. A tapped mirror spins smoothly to its new position (about 0.15 s), and the beams update when the turn finishes.
- **Laser:** a small rounded block with a nozzle, in its beam colour.
- **Crystals: crystal creatures.** Diamond shapes with a little face.
  - Unlit: a dim outline with sleepy closed eyes, and a "z" drifts up now and then.
  - Lit: they fill with colour, open their eyes, smile and do a little bounce. They stay happy while lit.
  - Hit by the wrong colour: a puzzled face and a small wobble.
  - On solve, every crystal cheers together.
- Where a beam stops against a mirror face-on, a white spark flickers, so it shows on any beam colour.
- **Walls:** dark raised blocks with brick lines. **Filters:** tinted glass panes. **Splitters:** see-through mirror lines with a dashed edge. **Portals:** slowly swirling rings, with each pair in a matching shade.
- Glow is pre-drawn to bitmaps where possible, with no blur every frame.

### Themes and beam colours (kid extra, unlocked with stars)

- **Beam colour:** sets the colour of white lasers' beams, and white crystals glow to match. The options are White (default, a cool ice-white), then Pink, Green, Gold, Rainbow (the beam slowly cycles colours) and Sparkle, each unlocking at a set star count.
  - It applies only on boards where every laser, crystal and filter is white. On boards with puzzle colours, white beams stay white. Otherwise a Green or Gold beam could look like a green or yellow puzzle beam, and a white crystal lit by it would look wrong.
  - Coloured lasers always keep their real colours, because the puzzles depend on them.
- **Board themes:** Neon (default), then Deep Space (stars in the background), Ocean and Candy, unlocked by stars. They change the background, grid and wall colours only. Puzzle colours (red, green, blue, yellow, purple) stay clearly different from each other in every theme.
- Locked options show a lock and their star cost ("12 ★").

## 8. Sound (synthesised in code)

- **Musical crystals:** each crystal colour has its own note from a pentatonic scale (white has a bright bell note). A crystal plays its note when it lights up.
- On solve, a short tune plays, made from the level's crystal notes in order, ending on a chord.
- Mirror turn: a soft glassy "tink". Tapping a fixed piece: a soft "bonk". Undo and restart: a whoosh. Hint: a sparkle.
- **Calm music:** a gentle synthesised ambient loop on the play screen, quiet under the sound effects.
- One mute toggle on the pack picker and play screen covers both music and sound effects, and is saved.

## 9. Saved data (`glowmirrors` SharedPreferences)

- Stars for each level (0–3) per pack, and the highest unlocked level per pack.
- The current board: the mirror positions and tap count of the level last played, so leaving and coming back resumes it.
- The chosen theme, chosen beam colour and sound on/off. Unlocks are worked out from total stars, so they aren't saved separately.

## 10. Out of scope (for now)

Placing mirrors from a tray, a separate easy mode (pack 1 covers young kids), timers, generated or endless levels, a free-play sandbox, moving pieces and diagonal beams. Any of these could be added later.

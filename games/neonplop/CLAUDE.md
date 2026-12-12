# Neon Plop

A landscape flinging game for kids: pull back on a glowing poop like a slingshot and fling it into the toilet across a neon bathroom. 20 handmade levels in 4 rooms, 1-3 stars each, and Poop Pal dress-up (hats, eyes, colours, fart sounds, trails) unlocked with stars. The design spec is [SPEC.md](SPEC.md). Read it before changing gameplay, and update it when a design decision changes.

## Code map (`src/main/java/com/totallyfreegames/neonplop/`)

**App wiring**
- `NeonPlopGame.kt`: the game's `GameInfo`, i.e. its launcher card and animated preview.
- `NeonPlopActivity.kt`: entry point; also handles lifecycle and back.
- `GameView.kt`: the `SurfaceView` game loop and touch input.

**Rules and simulation**
- `Game.kt`: screens (TITLE, MAP, PLAY, PAL), play phases (ON_PAD, AIM, FLYING, PLOP, SPLAT, DROP_IN), aiming, stars, unlocks, saving, buttons and their layout.
  - The game loop and the UI thread both call it inside `synchronized(game)`.
- `World.kt`: the physics of one level. It's pure Kotlin with no Android code, so the level test can run it.
  - Every collision shape is a capsule (`Cap`), and `Mat` sets how bouncy and grippy it is.
  - It also covers moving props, the toilet and its lid, plop/miss detection, the Easy pull into the bowl, and `predict` for the aim guide.
- `Levels.kt`: the 20 levels as data (`Level`, `Prop`), the room names and the stars needed to open each room.
- `Pal.kt`: Poop Pal tabs, items and the star cost of each, and the saved `PalConfig`.

**Drawing and sound**
- `PoopArt.kt`: vector art in world units: the poop (faces, eyes, hats, extras), the toilet, props, corn and the slingshot.
- `Renderer.kt`: every screen, the HUD, overlays and particles.
- `Audio.kt`: synthesised sound effects (six farts, boing, plop, flush, and more) and an oom-pah music loop.

## Notes
- World is 1600 x 720 units with the floor at y = 650. It's scaled to fit the screen height and sits at the bottom of the screen (`Game.scale/offX/offY`).
- **Level check:** `./gradlew :games:neonplop:testDebugUnitTest -i` brute-forces every level on Easy and Normal. It checks each level can be flushed and every corn can be reached, and prints how forgiving each level is. Run it after changing levels or physics.
- Saved data goes in the `neonplop` SharedPreferences file: `stars` (20 digits), `easy`, `sound`, `pal`.
- **Easy** (the default) is for young kids: unlimited poops, a full aim path, a 1.6x wider bowl that gently pulls the poop in, and slower moving things.
- **Phone tap points** (landscape, 2244x1008):
  - Title screen: Games (330, 100), Sound (2145, 100), Play (1120, 530), Poop Pal (850, 770), Easy/Normal (1395, 770), Reset progress (1120, 955).
  - Reset box: No, keep it (840, 663), Yes, reset (1400, 663).
  - Level map: Back (330, 100). Room tabs are at y 100, x 690 / 1050 / 1410 / 1770. Levels are at y 625, x 330 / 727 / 1122 / 1517 / 1912.
  - In game: pause (2140, 100). Pause menu: Resume (816, 373), Retry (1430, 373), Levels (816, 547), Mode (1430, 547), Sound (1120, 725).
  - Poop Pal: tabs are at y 105, x 1040 / 1255 / 1470 / 1680 / 1895 / 2110. Item tiles are at x 1090 / 1410 / 1735 / 2060, row 1 y 360, row 2 y 685.
  - Aim by dragging from anywhere, e.g. `input swipe 1000 600 854 626 300`. Pull left/down to fling right/up; 160 world units (about 224 px) is full power.

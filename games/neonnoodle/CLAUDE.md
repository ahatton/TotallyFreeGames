# Neon Noodle

A landscape snake game: steer a glowing snake around an endless neon world, eat orbs to grow, and bite chunks off smaller NPC snakes. The design spec is [SPEC.md](SPEC.md). Read it before changing gameplay, and update it when a design decision changes.

## Code map (`src/main/java/com/totallyfreegames/neonnoodle/`)

**App wiring**
- `NeonNoodleGame.kt`: the game's `GameInfo`, i.e. its launcher card and animated preview.
- `NeonNoodleActivity.kt`: entry point; also handles lifecycle and back.
- `GameView.kt`: the `SurfaceView` game loop.

**Rules and simulation**
- `Game.kt`: the state machine (TITLE, PLAYING, PAUSED, DEAD, CUSTOMIZE), the rules (eating, biting, death, spawning) and input (the floating joystick is the only steering mode).
  - The game loop and the UI thread both call it inside `synchronized(game)`.
- `Snake.kt`: the snake body, which follows the head's path. `Brain.kt`: NPC AI personalities.
- `Pools.kt`: object pools for orbs, pellets and particles.

**Drawing and sound**
- `Renderer.kt`: sprites and all drawing, including the HUD. `Hud.kt`: HUD and menu layout and hit tests.
- `Audio.kt`: synthesised sound effects (SoundPool) and a streamed music loop.

**Player customisation**
- `Skin.kt`: colours, patterns and preset skins, the saved `SkinConfig`, skin sprites and trail particles.
- `FaceArt.kt`: vector-drawn eyes, hats and trail shapes. `Customize.kt`: the Customise screen.

**Tuning**
- `Util.kt`: tuning constants (`Cfg`), `Difficulty` presets (Very easy, Easy, Normal, Hard), the palette, names, the spatial `Grid` and speed `Pads`.

## Notes
- Saved data goes in the `neon_noodle` SharedPreferences file: best score, sound, difficulty (`difficulty_v2`) and skin.
- **Very easy** is for young kids: the player can't die. Keep it gentle when changing combat or NPC rules.
- **Phone tap points** (landscape, 2244x1008):
  - Title screen: Customise (1975, 90), Games (340, 90), Difficulty (about 870, 890), Reset progress (2008, 895).
  - Reset box: No, keep it (810, 685), Yes, reset (1434, 685).
  - In game: pause (2145, 95), boost (2020, 790).

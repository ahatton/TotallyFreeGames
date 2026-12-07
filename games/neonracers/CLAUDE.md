# Neon Racers

A landscape racing game for young kids with no computer opponents. A glowing toy vehicle drives down a pseudo-3D neon road; hold the left or right half of the screen to steer. Every race finishes, and the time earns 1-3 stars. Coins from races buy speed, turbo and grip upgrades and new vehicles in the garage. The design spec is [SPEC.md](SPEC.md). Read it before changing gameplay, and update it when a design decision changes.

## Code map (`src/main/java/com/totallyfreegames/neonracers/`)

**App wiring**
- `NeonRacersGame.kt`: the game's `GameInfo`, i.e. its launcher card and animated preview.
- `NeonRacersActivity.kt`: entry point; also handles lifecycle and back.
- `GameView.kt`: the `SurfaceView` game loop (fixed 60 Hz sub-steps). Same as Neon Whiskers'.

**Rules and simulation**
- `Game.kt`: the state machine (TITLE, MAP, GARAGE, RACE, PAUSED, RESULTS), progress and saving, the garage shop, results and unlock messages, and all input.
  - The game loop and the UI thread both call it inside `synchronized(game)`.
  - The title, map and garage screens show a silent demo race (`demo`) behind them.
- `Track.kt`: one race's road, built from a fixed seed per world and race: segments with a curve and a height, plus the `Thing`s on it (cones, stars, boost pads, ramps). `Track.targets` works out the silver and gold times from what the starting Bubble Car can do.
- `Race.kt`: one race in progress: countdown, speed, steering, bend push, the Helper pull, ramp hops, turbo, and hits. Screen-free; reports sounds through `RaceEvents`.

**Drawing and sound**
- `Road.kt`: the pseudo-3D road (project segments near-to-far, paint far-to-near so hills hide what's behind), each world's sky, roadside scenery, and the cones, stars, pads, ramps and finish arch.
- `VehicleArt.kt`: the six vehicles and six animal driver heads, seen from behind, in a 100-unit local space.
- `Renderer.kt`: every screen, the race HUD and the menus. `Hud.kt`: button layout and hit tests.
- `Audio.kt`: synthesised sound effects (SoundPool), a looping engine hum whose pitch follows speed, one horn per vehicle, and a streamed chiptune loop.

**Tuning**
- `Util.kt`: tuning constants (`Cfg`), coin rewards and upgrade prices (`Coins`), vehicles and their stats and prices (`Vehicles`), drivers, paint colours, worlds and the stars needed to open them (`Worlds`).

## Notes
- Units: the road's half-width is `Cfg.ROAD_W` world units; lateral positions (car, cones) are in road half-widths, so -1..1 is on the road. Speeds are in world units per second; a segment is `Cfg.SEG` long.
- Stats: top speed = `TOP_BASE + TOP_PER * speed stat` segments/s; stat = vehicle base + upgrade level (0-5).
- **Medal times** (`Track.targets`) are worked out from each track: a "perfect" Bubble Car run that catches every star and pad. If you change speeds, boosts or placement, the medals follow automatically.
- **Helper** (default on) weakens the bend push, pulls the car to the middle when no side is held, and hides every other cone (`Thing.easySkip`). Target times are the same with or without it.
- Saved data goes in the `neon_racers` SharedPreferences file: `coins`, `best_t_0..15`, `best_s_0..15`, `owned` (bitmask), `lvl_0..17` (vehicle × speed/turbo/grip), `paint_0..5`, `vehicle`, `driver`, `helper`, `sound`, `music`.
- **Reset progress** on the title screen clears coins, best times and stars, bought vehicles and upgrades. Paint, driver, Helper and sound settings stay.

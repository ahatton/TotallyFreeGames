# Snake Game — Spec

An original Android arcade game: steer a glowing snake around an endless neon world, eat orbs to grow, and bite chunks out of smaller snakes. NPC snakes do the same, but less cleverly.

Deliverable: an installable **APK** (debug-signed is fine) built from this repo.

---

## 1. Core loop

1. Start as a short snake in an endless world.
2. Eat orbs → grow longer → score goes up.
3. Bite smaller snakes to break off their tails, then eat the pellets that spill out.
4. Avoid running your head into anything bigger than you.
5. When you die: show score + best score, tap to play again.

## 2. Platform & tech

- **Android**, native **Kotlin**, single Activity, custom `SurfaceView` game loop on its own thread (fixed-timestep update, render as fast as vsync allows; target 60 fps).
- Rendering with Android `Canvas` (hardware accelerated). For glow, **pre-render glow sprites to bitmaps once** and blit them; avoid per-frame `BlurMaskFilter`.
- No game engine, no network, no ads, no permissions except `VIBRATE` (not needed for now — no haptics).
- **minSdk 26**, target latest stable SDK installed locally.
- Build with Gradle wrapper from the command line (`gradlew assembleDebug`) on Windows. Android SDK is at `%LOCALAPPDATA%\Android\Sdk`. Local JDK is Corretto 25 — if AGP/Gradle reject it, use a Gradle toolchain / a supported JDK (17 or 21).
- **Landscape only** (`sensorLandscape`), fullscreen/immersive, screen kept on while playing.

## 3. Controls (two-handed, landscape)

- **Steering — floating joystick (the only mode):** touching anywhere on the screen *except* the boost button puts a joystick where the thumb lands; dragging sets the heading (direction from stick centre to thumb). If the thumb drags past the stick radius, the centre follows it. The head turns toward that direction at a limited turn rate (smooth curves, no instant reversal). When no finger is down, keep the current heading. (An earlier "follow your finger" mode was removed — the user found the joystick much easier.)
- **Boost button:** large round button in the bottom-right corner (right thumb). Multi-touch must work: steer with left thumb while pressing boost with the right.

## 4. Movement

- Smooth, free-roaming, any angle. Constant base speed.
- Body follows the exact path of the head (segments placed at fixed spacing along a recorded path), so the body traces the head's curves.
- Snake **thickness grows slowly with length** (capped), so big snakes look big.
- Turn rate gets slightly slower as a snake gets bigger.
- **No self-collision:** a snake's head passes over its own body.

## 5. The world

- **Endless map** — no walls. The world is split into chunks generated procedurally around the player (seeded per chunk so revisiting looks consistent); far-away chunks are unloaded.
- Background: dark with a subtle glowing grid/hex pattern that scrolls with the camera (gives a sense of motion).
- Camera follows the player's head, and **zooms out gradually as the player grows** so big snakes still see enough around them (starts at 650 world units tall, up to 3.2x that for huge snakes).

### Food (varied orbs)

| Orb | Look | Value | Frequency |
|---|---|---|---|
| Small orb | small glowing dot, random neon colour | 1 | common |
| Big orb | larger, pulsing glow | 5 | rare |
| Pellet | snake-coloured dot dropped by bitten/dead/boosting snakes | ~1–3 | from events |

- Lots of orbs, spawning continuously around the player to keep density roughly constant; orbs a long way away are culled.
- Orbs get pulled toward a snake's mouth when very close (small magnet radius) so eating feels forgiving.
- Eating adds length proportional to value (score = total mass).

### Boost pickups and speed pads

- **Boost orbs:** distinct look (e.g. bright cyan lightning-bolt orb). Eating one instantly removes a chunk of the boost cooldown (refills faster). Less common than big orbs.
- **Speed pads:** glowing chevron-marked floor tiles placed procedurally in chunks. Any snake (player or NPC) whose head crosses one gets a short speed burst. They're permanent parts of the floor.

## 6. Boost

- Press the button → speed burst (≈2× speed) for a short duration (~1.5 s).
- Then a **cooldown** (~6 s) before it can be used again. The button shows cooldown as a radial fill and glows when ready.
- Boost orbs cut the remaining cooldown; speed pads give a free burst without using the button.
- Boost does **not** cost length.
- NPCs also have boost (used by aggressive ones when chasing, and cowardly ones when fleeing).

## 7. Combat — biting

Size comparison uses **length (mass)**.

- **Bigger snake's head touches a smaller snake's body** (any segment, including its head):
  - The smaller snake is **cut at the segment that was bitten**.
  - Everything from that point back to its tail **breaks off and turns into pellets** scattered along where the body was (lots of points fall off to be eaten — roughly 70–80% of the lost mass is dropped as pellets).
  - The attacker gains nothing directly — it has to eat the pellets.
  - The bitten snake keeps going with its front part, if it's still long enough.
  - Visual + sound: snap/crunch effect and a burst of particles at the cut.
- **Minimum length:** if a snake is left shorter than the minimum (e.g. 3 segments' worth), it **dies** and its remaining body becomes pellets too.
- **Head runs into the body of a snake that is the same size or bigger:** the attacker **dies**; its whole body turns into pellets.
- **Head-to-head:** the bigger one bites the smaller one's head → the smaller dies. Exactly equal: both bounce off/turn away, nobody dies.
- Short grace period after spawning (~2 s, shown as a flicker) when a snake can't be bitten or die.
- A bite is a single event per contact: after biting, the attacker can't bite the same snake again for ~0.3 s (stops instant multi-cuts in one frame).

## 8. NPC snakes

- A population of NPC snakes is kept around the player (≈15–25 within a large radius). New ones spawn off-screen; ones far away are removed. Spawn sizes vary, from smaller to somewhat bigger than the player, scaling a little with the player's size so there's always something to eat and something to fear.
- Each NPC has a generated name and a random neon colour scheme.
- NPCs are deliberately **"a bit dumb"**: slower reaction time (they re-decide only every ~0.3–0.6 s), limited sight radius, imperfect aim, occasional random wandering, and they sometimes miss threats.
- **Mix of personalities** (randomly assigned):
  - **Grazer** — wanders and eats nearby orbs; ignores other snakes except to avoid big ones at the last moment.
  - **Coward** — eats, but flees early from any bigger snake, boosts away when scared.
  - **Hunter** — eats, and chases smaller snakes (including the player) to bite them; boosts when close.
  - **Opportunist** — eats, swarms toward big pellet spills from bites/deaths.
- **Difficulty setting** (title + pause menu, saved; default Normal): Very easy / Easy / Normal / Hard. It changes NPC reaction time, how often they miss danger, how many are hunters, hunter sight range, aim and boosting, how often NPCs spawn much bigger than you, and NPC count (12 / 16 / 18 / 20). Hard is the original tuning. Values live in `Difficulty.LEVELS` in `Util.kt`.
- **Very easy (young kids):** the player can't die — running into a bigger snake bounces you off (brief flicker), and bites can shrink you but never below a small safe size. No hunters, NPCs 15% slower and always spawn smaller than you, and food is pulled in from 1.7x further away.
- NPCs follow the same rules as the player (biting, dying, speed pads, boost orbs, no self-collision).

## 9. Death & game over

- Player dies → body explodes into pellets, camera holds briefly, then a game-over overlay: score, best score, "NEW BEST!" if beaten, tap to restart.
- Best score saved on the device (`SharedPreferences`) — on death, and also when leaving a run via Restart / Main menu / back / closing the app (so Very easy runs, which never end in death, still count).

## 10. HUD

- Current length/score (top-left).
- Boost button with cooldown ring (bottom-right).
- Pause button (top-right) → pause overlay with resume / restart / sound on/off.
- Title screen: game title, best score, "Tap to play", sound toggle.
- **Reset progress** (small button, bottom-right of the title screen) opens an are-you-sure box: "No, keep it" / "Yes, reset". Yes sets the best length back to 0. Settings and the snake's look are kept. While the box is open, only its two buttons work; back closes it.

## 11. Graphics — neon glow

Chosen by the user from animated previews: **style C (neon outline) on a dot field**.

- Dark background (near-black navy) with a faint cyan **dot field**.
- Snakes: each segment is a **dark bead with a bright glowing neon rim** (Tron-like); every 3rd segment uses the snake's accent colour; head slightly larger with two eyes that look in the direction of travel (the player's head is drawn bigger, 1.4x body radius vs 1.15x for NPCs, so hats and eyes are easy to see). Extra glow while boosting.
- Orbs glow and gently pulse; big orbs pulse more.
- Particle effects: bites, deaths, eating sparkles, boost trail.
- Everything is drawn in code (no external art files needed) — but keep the drawing code organised so assets could be swapped later.

### Player customisation (kid-friendly)

"Customise snake" button (top-right of the title screen) opens a Customise screen: a live preview snake on the left, tabs on the right. Every change saves immediately (SharedPreferences) and applies to the player's snake in game. NPCs keep their random palette look.

- **Skins** — 12 ready-made looks that set everything at once: Classic, Unicorn, Dragon, Candy Cane, Ice Queen, Cool Dude, Watermelon, Galaxy, Royal, Ghost, Party, Tiger.
- **Colours** — main + second colour from 14 neon colours.
- **Pattern** — Stripes, Solid, Zebra, Bands, Rainbow (animated, flows along the body), Fade (main to second and back), Spots.
- **Face** — hat: None, Crown, Party hat, Cat ears, Horns, Unicorn horn, Halo, Shades, Bow; eyes: Normal, Googly (wobbly pupils), Angry, Happy.
- **Trail** — None, Sparkles, Hearts, Stars, Bubbles: shapes that drift off the body in the skin's colours (more while boosting).

Everything is drawn in code (`Skin.kt`, `FaceArt.kt`, `Customize.kt`). Ideas not built yet: unlocking items by reaching lengths, naming your snake.

## 12. Audio

- **Sound effects:** eat (soft blip, pitch varies), big orb, bite/crunch, being bitten, death, boost, boost ready, speed pad whoosh.
- **Background music:** a looping synth/electronic track.
- Audio is generated procedurally in code at start-up (synthesised into PCM buffers and played with `SoundPool`/`AudioTrack`), so no copyrighted or downloaded audio. Music and SFX can be muted from the pause/title screen; setting is saved.

## 13. Performance targets

- Smooth 60 fps on a mid-range phone with ~20 snakes and several hundred orbs on screen.
- Use spatial hashing / grid buckets for collision and food lookups (no O(n²) all-pairs checks).
- Only draw what's on screen.
- Avoid allocations in the game loop (object pools for orbs, pellets and particles).

## 14. Out of scope (for now)

Online multiplayer, accounts, ads, in-app purchases, skins shop, haptics, minimap, live leaderboard. (Minimap/leaderboard/haptics could be added later.)

## 15. Tuning defaults (adjust during playtesting)

| Setting | Default |
|---|---|
| Base speed | ~180 world units/s |
| Boost speed / duration / cooldown | 2× / 1.5 s / 6 s |
| Boost orb cooldown reduction | 2 s |
| Speed pad burst | 1× boost, 1 s |
| Starting length | 10 segments |
| Minimum length before death | 3 segments |
| Mass dropped as pellets when bitten / killed | ~75% |
| NPC population around player | 15–25 |
| NPC re-decision interval | 0.3–0.6 s |

# Neon Whiskers — Spec

An original endless runner for young kids. A cute, glowing plush cat runs through a neon world. Tap to jump over puddles, sleeping dogs and prickly plants, and collect fish treats. Gentle hearts instead of instant game over, and a Kitten mode where you can never lose.

Part of the TotallyFreeGames collection: module `games/neonwhiskers`, package `com.totallyfreegames.neonwhiskers`.

---

## 1. Core loop

1. The cat runs right automatically; the world scrolls left.
2. Tap anywhere to jump over obstacles. Collect fish treats in the air and on the ground.
3. Bumping an obstacle costs a heart (Cat/Tiger) or just a wobble (Kitten).
4. Speed creeps up slowly and the scenery changes every ~45 s.
5. The run ends when all hearts are gone (Cat/Tiger), or when the cat reaches its nap bed (Kitten, §7). Then show fish, distance, score and best, plus "Play again" and "Home".
6. Fish collected in every run add to a lifetime total that unlocks hats.

## 2. Platform & tech

- Same as the rest of the collection: native Kotlin, single Activity, custom `SurfaceView` loop on its own thread (fixed-timestep update, 60 fps target), `Canvas` drawing, no androidx, no engine, no assets.
- **Landscape only** (`sensorLandscape`), immersive (`hideSystemBars()`), screen kept on while playing.
- Glow is pre-rendered to bitmaps where possible (cat sprite frames per colour, fish, obstacles), not per-frame `BlurMaskFilter`.

## 3. Controls

- **Tap anywhere** to jump. **Hold** for a higher jump: rise continues while held, up to a cap (short tap ≈ small hop, full hold ≈ 1.6× height).
- **Forgiving input:** a tap up to ~0.12 s before landing is buffered and jumps on landing. (The ground is flat, so there are no ledges to run off.)
- Pause button top-right; menus use big buttons.
- Multi-touch doesn't matter: any new touch counts as a jump press.

## 4. The cat (and future critters)

- **Look: style C, "soft glow plush"** (chosen from animated mockups): filled pastel body with a soft glow halo of the same hue, round head with pointy ears, big dark eyes with white shines, little pink nose, whiskers, blush cheeks, curly tail.
- **Animation:** running legs cycle, body bobs, ears bounce; squash on landing, stretch on take-off; blinks every few seconds; happy face when a fish is eaten; dizzy swirl eyes + wobble when bumped.
- **Hats sit on the head** at an anchor point per animation frame.
- **Extension point:** the runner is a `Critter` (drawing + anchor points for hats + jump sounds). The cat is the only one for now. Later critters (e.g. bunny, puppy, dragon) are added as new `Critter` implementations and a picker tab, without touching game rules.

## 5. Obstacles

All friendly-looking, neon outlines with soft fills:

| Obstacle | Look | Notes |
|---|---|---|
| Puddle | flat glowing blue ellipse with ripples | low and wide; easy hop |
| Sleeping dog | curled-up neon dog, "Zzz" floating up | medium height; on a bump it wakes, says "woof!" (soft) and goes back to sleep |
| Prickly plant | glowing cactus/potted plant in 2 sizes | small = easy, tall = needs a held jump |

- Spawned procedurally with a minimum gap that keeps every pattern jumpable at the current speed (gap computed from jump airtime × speed, plus a margin per difficulty).
- Obstacle mix unlocks gradually: first only puddles and small plants, then dogs, then tall plants and doubles.
- Each scene recolours the obstacles to fit (e.g. space puddles are purple goo, beach cactuses are orange; same shapes) — same hitboxes.
- **Hitboxes are smaller than the art** (~70%), so near misses count as misses.

## 6. Fish treats & pickups

- **Fish treat:** glowing orange fish, gently bobbing. Placed in lines and arcs that teach jumping (an arc over an obstacle shows the jump path). Gentle magnet pull when very close.
- **Golden fish:** rare, worth 5.
- **Heart pickup** (Cat/Tiger only): rare, restores one heart (max 3).
- **Power-ups** (floating bubbles with an icon, one active at a time, timer ring shown in the HUD):
  - **Magnet** (8 s): fish fly to the cat from a wide radius.
  - **Bubble shield** (until hit or 10 s): the next bump pops the bubble instead of costing a heart.
  - **Super jump** (8 s): jumps go much higher, with sparkle trail; fish arcs are placed up high during it.

## 7. Hearts, bumping and game over

- **Cat / Tiger:** 3 hearts shown top-left. A bump: lose a heart, cat wobbles with dizzy eyes, short slowdown, then ~1.5 s blinking invulnerability. No knockback into other obstacles.
- At 0 hearts: the cat sits down and does a sleepy yawn, then the results screen shows (fish, distance, score, "NEW BEST!" when beaten, total fish towards the next unlock). Buttons: **Play again**, **Home**.
- **Kitten:** no hearts. A bump is just a wobble + "oops" sound and never ends the run. Instead, **each Kitten run has an end: nap time.**
  - The goal is **500 m** (about 2½ minutes at Kitten speed). A small progress bar along the top shows the cat icon moving towards a little bed icon.
  - Near the end, a glowing cushion bed scrolls in. The cat slows down, hops onto it, turns around, curls up and falls asleep: the eyes close, "Zzz" floats up, stars twinkle, and a soft lullaby jingle plays.
  - Then the results screen says **"Nap time!"** with the fish collected and the score. Reaching the bed is always a win, and there is no "game over" wording in Kitten.
  - The pause menu also has **Home**, for leaving early. Fish collected so far still count towards the lifetime total.

## 8. Difficulty (title screen, saved; default Kitten)

| | Kitten | Cat | Tiger |
|---|---|---|---|
| Hearts | none, can't lose | 3 | 3 |
| Run ends | nap bed at 500 m | 0 hearts | 0 hearts |
| Start speed | slow | normal | fast |
| Max speed | low cap | medium | high |
| Obstacle gaps | very wide | normal | tighter, more doubles |
| Tall plants | rare | sometimes | often |
| Heart pickups | — | sometimes | rare |

Values live in one `Difficulty` table so they're easy to tune.

## 9. Speed and scenery

- Speed ramps slowly with distance up to the difficulty's cap.
- **Scenes** cycle every ~45 s with a smooth cross-fade of background colours: **Night city** → **Park** → **Beach** → **Space** → back to city.
- Background: parallax layers (far skyline/hills/waves/planets, mid layer, faint dot field), all drawn in code, on dark navy. The ground is a glowing line with scrolling dashes.

## 10. Score

- **Score = distance (m) + 5 × fish** (golden fish count 5 fish).
- Best score saved **per difficulty**. Lifetime fish total saved too.

## 11. Customisation (kid-friendly)

"Dress up" button on the title screen opens a screen with a big live preview cat (idle animation) and two tabs. Every change saves immediately.

- **Colours:** 10 glow colours, all free — pink, peach, lemon, mint, sky, lilac, white, orange, aqua, rainbow (animated hue shift).
- **Hats:** some free, more unlocked by **lifetime fish**:
  - Free: None, Bow, Party hat, Sunglasses
  - 25 fish: Flower crown
  - 75: Crown
  - 150: Wizard hat
  - 300: Pirate hat
  - 500: Astronaut helmet
  - 800: Unicorn horn
- Locked hats show a padlock and "N more fish!" progress. Newly unlocked hats show a little celebration on the results screen.

## 12. Screens & HUD

- **Title:** game title, the cat running in place, big **Play** button, difficulty selector (Kitten / Cat / Tiger), **Dress up**, **Games** (back to picker), sound toggle, best score for the selected difficulty.
- **Reset progress** (small button, bottom-left of the title screen, under the ground line) opens an are-you-sure box: "No, keep it" / "Yes, reset". Yes sets every best score and the lifetime fish back to 0, so earned hats lock again (an earned hat being worn comes off). Sound, music, difficulty and colour are kept. While the box is open, only its two buttons work; back closes it.
- **HUD:** hearts (top-left; in Kitten, the nap-bed progress bar replaces them), fish count with fish icon (top-centre), distance, power-up timer ring, pause button (top-right).
- **Pause:** Resume, Restart, Home, sound and music toggles.
- Back button: from game → pause; from pause/title → previous screen; from title → picker.
- App going to the background pauses the game.

## 13. Audio (synthesised in code)

- **Effects:** jump (rising boop), land (soft pat), fish (sparkly blip, pitch climbs on streaks), golden fish (chime), bump (soft bonk + "oops"), heart lost, heart pickup, power-up start, shield pop, super-jump sparkle, tiny "mew" on start and on game over, unlock fanfare.
- **Music:** a looping, cheerful chiptune melody generated in code; a variation per scene if cheap.
- Separate sound and music toggles, saved.

## 14. Saved data

SharedPreferences file `neon_whiskers`: best score per difficulty, lifetime fish, difficulty, cat colour, hat, sound on, music on.

## 15. Out of scope (for now)

Other critters (planned; see §4), daily challenges, missions, online anything, haptics.

## 16. Tuning defaults (adjust in playtesting)

| Setting | Default |
|---|---|
| Kitten / Cat / Tiger start speed | 0.35 / 0.5 / 0.6 screen widths per second |
| Speed cap | 0.5 / 0.8 / 1.0 screen widths per second |
| Speed ramp | reaches cap after ~3 minutes |
| Hop / max jump height | ~0.22 / ~0.36 screen heights |
| Invulnerability after bump | 1.5 s |
| Kitten nap goal | 500 m (~2.5 min) |
| Scene length | 45 s |
| Fish magnet radius (normal / power-up) | 0.06 / 0.4 screen widths |

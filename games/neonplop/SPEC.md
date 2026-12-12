# Neon Plop — Spec

An original flinging game for kids. Pull back on a glowing poop like a slingshot and let go to fling it across a neon bathroom into the toilet. It can bounce off rubber ducks and shower curtains, dodge fans and grab golden sweetcorn on the way. A good shot lands with a big **PLOP!**, a splash and a swirly flush. Between levels, dress up your poop in **Poop Pal**: hats, eyes, colours and fart sounds.

Part of TotallyFreeGames: native Kotlin, `Canvas` on a `SurfaceView`, no assets, no androidx. Module `games/neonplop`, package `com.totallyfreegames.neonplop`, SharedPreferences file `neonplop`.

---

## 1. Core loop

1. Pick a room, then a level, on the level map.
2. The poop sits on a launch pad on one side of the bathroom; the toilet is somewhere else.
3. Drag back from the poop to aim (like a slingshot). An aim guide shows where it will go. Let go to fling it. It plays a fart sound.
4. The poop flies in an arc. It bounces off things and can collect golden sweetcorn on the way.
5. If it drops into the toilet bowl: **PLOP!**, splash, flush swirl and the level is done.
6. If it misses (it stops on the floor, or flies off-screen): it lands with a squashy *splat*, says "Oops!", and the next poop is put on the launch pad.
7. Level complete: 1 to 3 stars, then Next / Retry / Levels.

## 2. Platform

- **Landscape only** (`sensorLandscape`), fullscreen, screen kept on while playing. One finger.
- Same build setup as the other games (see root `CLAUDE.md`).

## 3. Controls

- **Aim:** touch anywhere and drag. The pull vector is from where you touched to where your finger is now; the poop launches the opposite way (pull back-left to fling up-right). Launch power grows with the pull distance, up to a cap.
- While pulling, the poop stretches back on the pad and wobbles. The launch pad's elastic band is drawn.
- **Cancel:** drag back to within a small distance of where you started, then let go → nothing happens.
- **Release** → fling. Only one poop is in the air at a time; input is ignored while it flies.
- Big buttons only: pause (top-right), and Games / Poop Pal / Play on the title screen.

## 4. Difficulty

A big **Easy / Normal** toggle on the title screen and pause menu. It's saved and defaults to Easy.

| | Easy | Normal |
|---|---|---|
| Poops per level | unlimited | 3 |
| Aim guide | the full flight path, including the first bounce | short dotted arc (first ~30% of the path), no bounces |
| Toilet opening | 1.6× wider, with a gentle pull into the bowl when close | normal |
| Moving things | 30% slower | normal speed |

- **Normal, out of poops:** "Out of poops!" with Retry and Levels. No harsh fail sound, just a sad trombone toot.

## 5. Stars and progress

Each level gives up to 3 stars:
- ★ Get the poop in the toilet.
- ★ Do it with your **first** poop.
- ★ Collect **all the golden sweetcorn** in the level. It can be across several poops, but only within one go at the level.

Levels with no corn give that star for any flush. Replaying can raise a level's stars, never lower them. Stars earned on Easy and Normal count the same.

- The next level unlocks when the level before it is flushed (≥1 star).
- Each room needs a total of stars to open: Room 1 free, Room 2 at 8★, Room 3 at 18★, Room 4 at 30★ (tune in testing).

## 6. Levels

20 handmade levels in 4 rooms, 5 each. Each room has its own colour and props:

| Room | Neon colour | Things in it |
|---|---|---|
| 1. Tiny Bathroom | cyan | Just the toilet, then a rubber duck, a sink to fling over, the first corn |
| 2. Duck Party | yellow | Lots of bouncy rubber ducks, shower-curtain bounce walls, sponges |
| 3. Windy Spa | magenta | Spinning ceiling fans, swinging towels, the toilet lid opening and closing |
| 4. Royal Loo | gold | A golden toilet that slides back and forth, mixes of everything; the last level is a long bank-shot finale |

- Levels are data (positions of the pad, toilet, props and corn) in a Kotlin list, easy to tweak. A unit test plays every level by brute force to check it can be won (see `CLAUDE.md`).
- Level 1 is impossible to miss on Easy: toilet close, straight shot.

### Things in levels

| Thing | What it does |
|---|---|
| **Rubber duck** | Very bouncy, squeaks, wobbles when hit |
| **Shower curtain / tiles** | Bouncy wall |
| **Sponge** | Soft: the poop sticks a little and loses most of its speed |
| **Sink, bathtub, shelf** | Solid; a normal bounce |
| **Spinning fan** | Rotating blades bat the poop away |
| **Swinging towel** | Swings on a rail and blocks the path some of the time |
| **Toilet lid** | Opens and closes on a timer; when shut, the poop bounces off the lid |
| **Sliding toilet** | The toilet moves left and right along the floor |
| **Golden sweetcorn** | Collected by touching it mid-flight: *ding* and a sparkle |

## 7. Physics

- The poop is a circle for collisions, drawn as a squishy swirl. Gravity pulls it down; there's a little air drag.
- Props are circles, line segments and rectangles, each with a bounce amount (duck high, sponge very low).
- Squash and stretch on impacts (drawing only).
- **Into the toilet:** the poop's centre enters the bowl's opening while moving downward. Hitting the rim from the side bounces off it.
- **Miss:** the poop has come to rest, has been in flight over ~6 s, or has left the screen (left, right or bottom; the top is open so high lobs come back down).
- Fixed-timestep update with substeps, so fast poops don't pass through thin things.

## 8. Look

Chosen by the user: **style A: neon outline**, matching Neon Noodle.

- Dark navy background. Each room has its own faint wall-tile grid in the room's colour, and a floor line.
- **The poop:** three stacked swirls with a curly tip, dark inside, with a bright glowing neon rim (default orange). Big cartoon eyes and a smile. Expressions: happy on the pad, scared "O" mouth in flight, dizzy after a bounce, grinning when it plops in, "oops" face when it misses.
- **The toilet:** glowing cyan outline (gold in Room 4) with a cistern, seat and bowl, dark inside. Water sloshes when the poop lands.
- Props are neon outlines in the room's colour (ducks in yellow).
- Glow uses `Paint.setShadowLayer` on strokes, as Neon Links does.
- **Effects:** splash droplets and a big "PLOP!" word on success, a swirl animation down the bowl on flush, a squash splat and "Oops!" on a miss, little stink-wiggle lines trailing the poop, corn sparkles and stars popping out on the result screen.

## 9. Poop Pal (customisation)

A **Poop Pal** button on the title screen opens the dress-up screen. On the left is a big preview poop that wiggles and toots when you change something; on the right are tabs with big tiles. Changes save immediately and show in game.

| Tab | Options |
|---|---|
| **Colour** (neon rim) | Orange, Pink, Green, Blue, Purple, Rainbow (animated), Gold |
| **Eyes** | Normal, Googly (wobbly), Sleepy, Angry, Hearts, Starry |
| **Hat** | None, Crown, Party hat, Cowboy hat, Propeller cap (spins in flight), Bow, Chef hat, Halo |
| **Face extras** | None, Moustache, Sunglasses, Bow tie, Tongue out |
| **Fart sound** | Squeaky, Trumpet, Tuba, Raspberry, Tiny toot, Silent but deadly (a whoosh and a green puff) |
| **Trail** | Stink lines, Sparkles, Bubbles, Hearts, Rainbow |

- **Unlocks:** about half the items are free from the start. The rest unlock at star totals (5, 10, 15, … up to 55★). A locked tile shows a padlock and "★ 15". A new unlock gives a "New for Poop Pal!" pop-up on the result screen.
- The sound tab plays the fart when you tap it.

## 10. Screens

- **Title:** game title with a bouncing poop, then big Play, Poop Pal and Easy/Normal buttons, a sound on/off button and a Games button (back to the picker). Reset progress is a small button in a corner with an are-you-sure box ("No, keep it" / "Yes, reset"). It clears stars, corn and unlocks but keeps the Poop Pal choices that are still unlocked (the rest go back to the defaults).
- **Level map:** 4 room tabs and 5 big level buttons per room, each showing its stars. Locked rooms show the stars needed.
- **In game:** poops left (Normal) as little poop icons top-left, corn collected (e.g. 1/2) next to it, level number top-centre and pause top-right.
- **Pause:** Resume, Retry, Levels, Easy/Normal toggle, sound toggle.
- **Result:** stars pop in one by one with chimes, then Next / Retry / Levels.
- **Back** goes up one screen: game → pause, map → title, title → picker.

## 11. Sound

All synthesised in code at start-up (PCM buffers into `SoundPool`), no downloaded audio.

- **Farts** (one per Poop Pal choice) on launch: noise and pitch-wobbled tones, a bit random each time.
- **Boing** on bounces (pitch by surface), **squeak** for ducks, **thup** for sponges.
- **PLOP** plus a splash on success, then a **flush** swirl (filtered noise sweep).
- **Splat** on a miss, **ding** for corn, rising **chimes** for stars, a sad trombone for out of poops.
- **Music:** a short, bouncy, silly loop, quiet under the effects. Music and sound effects share one mute toggle, which is saved.

## 12. Launcher card

- Title "Neon Plop", tagline "Fling the poop in the loo!", accent orange.
- Animated preview: a neon poop arcs across the card into a neon toilet, a splash and "PLOP!", then it loops.

## 13. Saved data (`neonplop` SharedPreferences)

Stars per level, difficulty, sound, Poop Pal choices.

## 14. Out of scope (for now)

Level editor, endless mode, online anything, haptics. An endless random mode could be added after the 20 levels.

## 15. Tuning defaults (adjust during playtesting)

| Setting | Default |
|---|---|
| Max pull distance | ~22% of screen height |
| Launch speed at full pull | enough to cross the whole screen in a high arc |
| Gravity | tuned so a full-power arc lasts ~1.5–2 s |
| Bounce: duck / curtain / solid / sponge | 0.85 / 0.7 / 0.5 / 0.1 |
| Miss timeout | 6 s or at rest for 0.5 s |
| Poops per level (Normal) | 3 |
| Easy bowl width / pull radius | 1.6× / 1.5 poop radii |

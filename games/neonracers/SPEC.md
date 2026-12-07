# Neon Racers — Spec

An original racing game for young kids, with no computer opponents. You drive a cute glowing toy vehicle down a neon road seen from behind the car. Steer round bends, bounce off cones, grab stars and cross the finish line. Every race finishes. Your time earns 1 to 3 stars, and coins from races buy speed, turbo and grip upgrades and new silly vehicles.

Part of the TotallyFreeGames collection: module `games/neonracers`, package `com.totallyfreegames.neonracers`.

---

## 1. Core loop

1. Pick a world and a race on the map, then pick your vehicle, driver and paint in the garage.
2. 3-2-1-GO! The vehicle speeds up on its own. Hold left or right to steer.
3. Follow the road round bends and over hills. Cones and barrels bounce away and slow you a little; grass at the side slows you more. You never crash or fail.
4. Collect stars on the road to fill the turbo meter. Boost pads and little ramps give a speed burst or a hop.
5. Cross the finish line: the driver waves, confetti, and the results show your time, 1-3 stars, coins earned and your best.
6. Spend coins in the garage on upgrades and new vehicles. A faster vehicle earns more stars on old races, and stars open new worlds.

## 2. Platform & tech

- Same as the rest of the collection: native Kotlin, single Activity, custom `SurfaceView` loop on its own thread (fixed-timestep update, 60 fps target), `Canvas` drawing, no androidx, no engine, no assets.
- **Landscape only** (`sensorLandscape`), immersive (`hideSystemBars()`), screen kept on while playing.
- **Pseudo-3D road** (classic segment projection): the track is a list of segments, each with a curve and a hill value. Each frame projects the segments ahead to screen space and draws them as trapezoids from far to near, with roadside objects (sprites) scaled by distance. No real 3D.
- The vehicle and driver are drawn directly each frame (only one is ever on screen), leaning smoothly with the steering.

## 3. Controls

- **Hold the left half** of the screen to steer left, **the right half** to steer right. Holding both = straight. Big faint arrow hints on each side for the first races.
- Accelerating is automatic. No brake.
- **Turbo button** (bottom-right, big round). It sits where a right thumb steers, so holding it also steers right; it fires the turbo when the meter is full.
- **Horn button** (top-left, under the star count, away from the steering thumbs).
- Multi-touch: each pointer is tracked so you can steer with one thumb and press turbo with the other.
- Pause button top-right; menus use big buttons.

## 4. Driving feel

- Speed rises to the vehicle's top speed over ~3 s. Bends push the car outwards a little in proportion to speed and curve; **grip** reduces that push.
- **Steering is forgiving:** lateral speed is capped and eases in and out, so a tap moves a little and a hold moves smoothly.
- **Off-road** (grass/sand/sprinkles beside the road): top speed drops to ~50%, with a bumpy wobble and rumble sound. The road edges glow so it's clear where the road is.
- **Cones and barrels:** bouncing one sends it tumbling off the screen with a "boing" and drops speed by ~25% (not during turbo). No spin-out, no damage.
- **Easy mode, "Helper" (default on):** the car gently pulls back toward the middle of the road, more strongly near the edges, so letting go still finishes the race. Fewer cones. Helper off = full control, normal cone count. A toggle on the map screen, saved.

## 5. Vehicles

Look: **style B, "soft glow toy"** (chosen from animated mockups): rounded pastel bodies with a soft glow halo of the same hue, chunky dark wheels, glowing red tail lights, and the driver's head peeking out of the window or seat. Seen from behind, slightly above. Each vehicle bobs on its suspension, leans when steering, puffs little exhaust sparkles and squashes when landing off a ramp.

| Vehicle | Look | Base stats (speed / turbo / grip, out of 5) | Cost (coins) | Horn |
|---|---|---|---|---|
| Bubble Car | tiny round car | 2 / 2 / 3 | free | "beep beep" |
| Scooter | small two-wheeler, driver sitting up | 2 / 3 / 2 | 150 | bicycle bell |
| Ice-Cream Van | boxy van, cone on the roof | 2 / 2 / 4 | 300 | ice-cream jingle |
| Monster Truck | big wheels, bounces more | 3 / 2 / 4 | 500 | deep "HONK" |
| Unicorn Cart | horse-free cart with a horn and rainbow tail | 3 / 4 / 3 | 800 | sparkly "neigh" chime |
| Rocket Car | fins and a flame jet | 4 / 4 / 2 | 1200 | "pew pew" |

- All vehicles drive the same way; stats only change numbers. Upgrades add to the base stat.
- **Extension point:** each vehicle is a `Vehicle` (drawing, stats, horn sound). More vehicles are added as new entries without touching race rules.

## 6. Garage (kid-friendly customisation)

"Garage" opens a screen with the chosen vehicle big in the middle (idling, bobbing) and big arrows to flip through vehicles. Every change saves immediately.

- **Vehicles:** locked ones show a padlock and their price; tap "Buy" when you have enough coins (no confirm box needed for buying, but it's never automatic).
- **Upgrades** (per vehicle): Speed, Turbo, Grip, each with 5 levels shown as pips. Prices: 40 / 80 / 120 / 180 / 250 coins. Big "+" button under each bar.
- **Paint** (free): 10 glow colours — pink, peach, lemon, mint, sky, lilac, white, orange, aqua, rainbow (animated hue shift). Per vehicle.
- **Driver** (free, shared across vehicles): cat, bunny, puppy, panda, fox, frog. The driver waves at the finish line and looks happy on a turbo.

## 7. Worlds and races

4 worlds × 4 races = 16 races. Each world has its own road colour, roadside objects and sky. Races get longer and twistier within a world.

| World | Look | Stars to open |
|---|---|---|
| Neon City | night city, glowing buildings, street lights, pink road edges | open |
| Candy Land | pink road, lollipop trees, gumdrop hills, sprinkle cones | 6 |
| Beach Jungle | sunset sea on one side, palm trees, sand verges, coconut "barrels" | 16 |
| Rainbow Space | glowing rainbow road in space, planets, stars, comet cones | 28 |

- Race length: ~45 s (race 1) to ~75 s (race 4) at the starting vehicle's speed.
- Tracks are built from sections (straight, gentle bend, sharp bend, hill, S-bend) with cones, stars, boost pads and ramps, generated from a fixed seed per race, so each race is the same every time and can be learned. Race 1 of each world has only gentle bends and no ramps; race 2 adds medium bends and ramps; races 3-4 add sharp bends and pairs of cones.
- The **map screen** shows the 4 worlds as big tiles; tap one to see its 4 races as numbered bubbles with stars earned under each. All races in an open world are playable in any order.

## 8. Stars, times and coins

- Each race has three target times: **1 star** for finishing (always), **2 stars** for beating the silver time, **3 stars** for beating the gold time.
- Target times come from a "perfect" run of the Bubble Car with no upgrades: driving at top speed and catching every star (turbos) and every boost pad on that track. Gold = 96% of perfect, so it needs an upgrade or two; silver = 106% of perfect, so it needs some stars, pads or turbos (letting go with Helper on gets 1 star).
- Helper mode doesn't change target times.
- **Coins per race:** 20 for finishing + 15 per star + 2 per star collected on the road. Replaying old races pays coins too, so she can always earn more.
- **Best time** saved per race; "NEW BEST!" on the results screen when beaten. The best number of stars is kept (never goes down).

## 9. Pickups and road features

- **Stars on the road:** glowing yellow stars in lines that show a good line through bends or sit on a lane. Each fills the turbo meter by 1/8, sparkles when caught, and gives coins at the end. The catch area is generous.
- **Turbo:** when the meter is full the button glows and pulses. Pressing gives a burst (~+40% speed) for 2 s, more seconds per Turbo level. Flame/sparkle trail, the driver cheers.
- **Boost pads:** glowing arrows on the road; driving over one gives a short burst (no meter needed).
- **Ramps** (from race 2 of each world): small glowing ramps in the middle of the road; the car hops (shadow stays on the road), "wheee!", soft squash on landing, and can hop over cones. Three stars float in the air after every ramp.
- Pads and ramps are placed on straight bits of road: every race has about 4-8 pads, and races 2-4 have about 2-6 ramps.

## 10. Screens & HUD

- **Title:** "Neon Racers", the chosen vehicle driving on a looping road, big **Play** (to the map), **Garage**, **Games** (back to picker), sound toggle, total coins, total stars.
- **Reset progress** (small button, bottom-left of the title screen) opens an are-you-sure box: "No, keep it" / "Yes, reset". Yes clears coins, stars, best times, bought vehicles and upgrades (back to the Bubble Car). Paint, driver, Helper and sound settings are kept. While the box is open only its two buttons work; back closes it.
- **Map:** world tiles, race bubbles, Helper toggle, Garage button, Back.
- **Race HUD:** race timer and the gold/silver target (top-centre, small medals that drop off when the time passes them), progress bar along the top showing the vehicle moving toward a flag, stars collected, turbo meter + button, horn button, pause (top-right).
- **Start:** 3-2-1-GO with big numbers and beeps.
- **Results:** finish time, best time, stars popping in one at a time, coins counting up, "Next race", "Again", "Garage", "Map". A "New world open!" or "You can buy X!" celebration when that just became true.
- **Pause:** Resume, Restart, Map, sound and music toggles.
- Back button: race → pause; pause/garage/map → previous screen; title → picker. App going to the background pauses the race.

## 11. Audio (synthesised in code)

- **Effects:** engine hum (pitch follows speed, per vehicle), star blip (pitch climbs on streaks), cone "boing", off-road rumble, boost pad whoosh, turbo roar, ramp "wheee" + landing pat, countdown beeps + GO chime, finish fanfare, coin tally ticks, unlock fanfare, the six horns.
- **Music:** a looping, cheerful chiptune per world if cheap (one tune with a world variation otherwise).
- Separate sound and music toggles, saved.

## 12. Saved data

SharedPreferences file `neon_racers`: coins, best time and best stars per race, owned vehicles, upgrade levels per vehicle, paint per vehicle, chosen vehicle, driver, Helper on, sound on, music on.

## 13. Out of scope (for now)

Racing against other cars (computer or ghosts), multiplayer, online anything, tilt steering, haptics, more worlds (planned: add a world = add 4 track definitions + a scenery set).

## 14. Tuning defaults (adjust in playtesting)

| Setting | Default |
|---|---|
| Bubble Car top speed | tuned so Neon City race 1 takes ~45 s |
| Speed per Speed level | +8% of base top speed |
| Turbo burst | +40% speed, 2 s + 0.4 s per Turbo level |
| Grip | each level cuts bend push by 12% |
| Off-road top speed | 50% |
| Cone hit | −25% current speed |
| Helper pull | gentle near centre, strong in the outer 25% of the road |
| Stars per full turbo meter | 8 |
| Upgrade prices | 40 / 80 / 120 / 180 / 250 |
| Coins per race | 20 + 15 per medal star + 2 per road star |

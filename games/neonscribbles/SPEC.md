# Neon Scribbles — Spec

An original free-drawing game for young kids: draw on a blank white page or colour in a cartoon colouring page, with pens, magic brushes, stamps, a fill bucket and a rubber. Save the picture to the phone's Photos.

Part of the TotallyFreeGames app (module `games/neonscribbles`, package `com.totallyfreegames.neonscribbles`).

---

## 1. Core loop

1. Open the game → a blank white page is ready, a pen and a colour already picked. Draw straight away.
2. Pick tools, colours and sizes from the bottom bar.
3. Optionally pick a colouring page instead of a blank one, and colour it in.
4. Save to Photos, start a new page, or go back to the game picker.

No score, no timer, no way to fail. Young kids first.

## 2. Platform & tech

- Native Kotlin, custom `SurfaceView` drawn with `Canvas`. No androidx, no game engine, no downloaded assets.
- Unlike Neon Noodle there is no constant game loop: redraw when something changes (touch, tool change, sparkle animation running). Animations (sparkles, rainbow, UI pops) run at 60 fps only while active.
- **Landscape only** (`sensorLandscape`), fullscreen/immersive (`hideSystemBars()`), screen kept on.
- minSdk 26 (shared). Saving to Photos uses `MediaStore`; no permission on Android 10+, and `WRITE_EXTERNAL_STORAGE` with `maxSdkVersion="28"` for Android 8–9.
- Saved settings in the game's own SharedPreferences file `neon_scribbles`.

## 3. Screen layout — option B, one bottom bar

Chosen by the user from three mockups.

- **Canvas** fills the screen above the bar: white page with rounded corners, framed by the app's dark navy.
- **Bottom bar** (one strip, neon glow on navy), left to right:
  - Tool buttons: Pen, Magic, Fill, Stamps, Rubber.
  - Size: 3 big buttons (small / medium / big), shown as dots of that size.
  - Colours: a row of big round colour swatches.
- **Top strip** (above the canvas, so it never covers the drawing): Games/back and the title (left); Undo, New page, Pages, Save, Sound as round buttons (right).
- All buttons big enough for small fingers (at least ~56 dp). Selected tool/colour/size has a bright glowing ring.

### Tool pop-outs

Tapping a tool that has variants (Pen, Magic, Stamps) selects it **and** pops up a big panel above the bar with its choices as large picture buttons. Tapping a choice picks it and closes the panel; tapping anywhere else closes it too. Tapping the tool again re-opens it.

## 4. Tools

| Tool | Variants (pop-out) | Notes |
|---|---|---|
| **Pen** | Pencil (thin, hard edge), Marker (smooth, round), Crayon (textured, slightly see-through, grainy edge), Neon (bright core + glow) | Uses the chosen colour and size. |
| **Magic** | Rainbow (colour cycles as you draw), Sparkle (line + twinkling stars), Mirror (draws a mirrored copy left/right) | Mirror uses the current pen type and colour. |
| **Fill** | — | Bucket flood-fill with the chosen colour. Stays inside colouring-page outlines and inside closed shapes the kid drew. Small gaps tolerated slightly (fills by similar colour). |
| **Stamps** | Star, Heart, Smiley, Flower, Sun, Cat, Fish, Rocket, Butterfly, Rainbow, Dinosaur, Car | Tap to place; size follows the size buttons; uses the chosen colour (multicolour ones keep their own colours). Little pop animation. Drawn in code. |
| **Rubber** | — | Erases only what the kid drew; never erases colouring-page outlines. Size follows the size buttons. |

- **Sizes:** 3 big buttons — small / medium / big. Applies to pens, magic, rubber and stamps.
- **Colours:** 12 swatches — red, orange, yellow, green, cyan, blue, purple, pink, brown, black, grey, white. Default: blue.
- **Multi-touch:** only the first finger draws (stops accidental palm scribbles).

## 5. Undo and new page

- **Undo:** big button; undoes the last stroke, fill or stamp. Keep at least 20 steps (snapshot the drawing layer, or replay strokes).
- **New page:** asks with a simple two-button confirm ("Start again?" with a big tick and a big cross, pictures not just words) so kids don't wipe by accident. Clears the drawing and keeps the current page type (blank or the same colouring page).

## 6. Colouring pages

- **Pages** button opens a grid picker: Blank white page first, then the colouring pages as thumbnails.
- Colouring pages are **black outline pictures drawn in code** (paths), scaled in proportion to fit the canvas. The frame and the ground/road/sand lines stretch to the full canvas width so the wide landscape canvas has no empty margins. Pages: House, Rocket, Fish, Dinosaur, Cat, Car, Flower garden, Castle, Butterfly, Under the sea. More can be added later.
- Outlines live on their own layer **above** the drawing layer, so kids colour "under" the lines and the lines always stay crisp. Fill treats the outlines as walls.
- Switching page asks the same confirm as New page if there's drawing on the current one.

## 7. Saving

- **Save** button flattens page + drawing + outlines into a PNG and saves it to Photos (`Pictures/Neon Scribbles`).
- Shows a happy "Saved!" animation (picture shrinks into a sparkly frame) and a sound.
- No in-app gallery; the current drawing is not kept when leaving the game.

## 8. Sound

- Generated in code (synthesised PCM, like Neon Noodle). No downloaded audio.
- Gentle scribble sound while drawing (volume follows stroke speed), "pop" for stamps, "splash" for fill, "boing" for undo, "swish" for rubber, chime for save, soft click for buttons.
- No background music. Sound on/off toggle, saved.

## 9. Graphics

- App style: neon glow on dark navy for the frame, bar and buttons. The page itself is plain white so colours look true.
- Tool icons drawn in code (pencil, sparkle wand, bucket, star, rubber).
- Launcher card preview: an animated neon squiggle drawing itself, with a star stamp popping in.

## 10. Leaving the game

- Games button (top-left) and system back return to the picker. Pause/resume keep the drawing while the app is in the background.

## 11. Out of scope (for now)

In-app gallery, reopening saved pictures, photo backdrops, text tool, shapes tool, zoom/pan, scenery backgrounds, sharing.

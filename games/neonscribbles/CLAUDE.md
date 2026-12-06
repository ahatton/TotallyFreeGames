# Neon Scribbles

A landscape drawing game for young kids: draw on a blank page or colour in a colouring page with pens, magic brushes, a fill bucket, stamps and a rubber, then save to Photos. No score and no way to fail. The design spec is [SPEC.md](SPEC.md). Read it before changing how the game works, and update it when a design decision changes.

## Code map (`src/main/java/com/totallyfreegames/neonscribbles/`)

**App wiring**
- `NeonScribblesGame.kt`: the game's `GameInfo`, i.e. its launcher card and animated preview.
- `NeonScribblesActivity.kt`: entry point; lifecycle, back, and saving PNGs to Photos (MediaStore on Android 10+, a storage permission on 8–9).
- `DrawView.kt`: the `SurfaceView` and render thread. It only draws when `Scribbles.needsFrame()` says something changed or is animating.

**State and input**
- `Scribbles.kt`: chosen tool, colour and size, the live stroke, pending stamp pop, pop-outs, page picker, the "Start again?" box and the save animation. Bar buttons act on touch-down; top buttons and dialogs act on lift. Only the first finger draws.
  - The render thread and the UI thread both call it inside `synchronized(scribbles)`.
- `Layout.kt`: where every button is (top strip, canvas, bottom bar, pop-out, picker, confirm box), button `Id`s and hit tests.

**The picture**
- `Model.kt`: colours (`Ink`), `Tool`/`PenType`/`MagicType`/`Brush` numbers, sizes, and the undoable ops (`StrokeOp`, `StampOp`, `FillOp`).
- `Paper.kt`: the drawing bitmap (opaque white), the colouring-page outline bitmap drawn on top of it, and undo (a checkpoint bitmap plus the last 30 ops, replayed on undo). Also `Flood`, the scanline bucket fill: it treats outlines as walls and returns spans so fills replay quickly.
- `Brushes.kt`: draws ops — pencil, marker, crayon (alpha-grain shader), neon, rainbow, sparkle stars, rubber, mirror (drawn twice, flipped), fills.
- `Stamps.kt`: the 12 stamps, drawn in code in a unit box.
- `Pages.kt`: the 10 colouring pages, drawn in code on a 1000 x 640 board. The frame and full-width ground lines use `d.L`/`d.R` so they stretch across wide canvases; keep every area closed so fill stays inside.

**Drawing the screen and sound**
- `Chrome.kt`: draws each frame — page, live stroke, top strip, bar, pop-outs (with live brush samples), picker thumbnails, confirm box, "Saved!" animation. `Icons.kt`: button icons.
- `Audio.kt`: synthesised sound effects (scribble, pop, splash, boing, swish, chime, click). No music.

## Notes
- Saved data goes in the `neon_scribbles` SharedPreferences file: just `sound`. The drawing itself isn't kept when leaving the game.
- Saved pictures go to `Pictures/Neon Scribbles`.
- **Phone tap points** (landscape, 2244x1008):
  - Top strip: Games (300, 65), Undo (1605, 65), New (1745, 65), Pages (1883, 65), Save (2023, 65), Sound (2160, 65).
  - Bar: tools at y 905, x = 270 (Pen), 455 (Magic), 635 (Fill), 820 (Stamps), 1005 (Rubber); sizes at x 1215 / 1358 / 1500; colours in two rows at y 855 and 950 from x 1675 in steps of ~96.
  - Pop-out choices sit just above the bar (y about 665 for one row).

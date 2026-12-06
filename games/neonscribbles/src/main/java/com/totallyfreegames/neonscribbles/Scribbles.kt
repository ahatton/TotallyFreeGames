package com.totallyfreegames.neonscribbles

import android.content.SharedPreferences
import android.graphics.Bitmap
import kotlin.math.hypot

/**
 * The game state and input: chosen tool, colour and size, the live stroke, pop-outs and dialogs.
 * The render thread and the UI thread both call it inside `synchronized(scribbles)`.
 */
class Scribbles(private val prefs: SharedPreferences, val audio: Audio, val dp: Float) {
    val paper = Paper()
    val layout = Layout()

    var tool = Tool.PEN
        private set
    var pen = PenType.MARKER
        private set
    var magic = MagicType.RAINBOW
        private set
    var stamp = Stamps.STAR
        private set
    var size = 1
        private set
    var colorIndex = Ink.DEFAULT
        private set
    val color get() = Ink.COLORS[colorIndex]

    /** Tool whose pop-out is open, or -1. */
    var popout = -1
        private set
    var pickerOpen = false
        private set
    /** What happens if the kid taps the tick on the "Start again?" box; null = box closed. */
    var confirmAction: (() -> Unit)? = null
        private set
    var soundOn = prefs.getBoolean("sound", true)
        private set

    /** Live stroke being drawn (page coordinates), or null. */
    var stroke: StrokeOp? = null
        private set
    /** A stamp that is still popping in; it's committed when the pop ends. */
    var pendingStamp: StampOp? = null
        private set
    var stampT = 0f
        private set

    var saving = false
        private set
    var saveAnim = 0f
        private set
    var saveOk = true
        private set

    var time = 0f
        private set
    @Volatile var dirty = true
    /** Button held down, waiting for the finger to lift. */
    var pressed = Id.NONE
        private set

    var onExit: () -> Unit = {}
    var onSave: (Bitmap) -> Unit = {}

    private var pointer = -1
    private var lastX = 0f
    private var lastY = 0f
    private var soundDist = 0f
    private var sparkDist = 0f
    private var lastSoundNs = 0L
    private val rnd = java.util.Random()

    init {
        audio.enabled = soundOn
    }

    fun setScreen(w: Int, h: Int, insetL: Float, insetR: Float) {
        layout.compute(w.toFloat(), h.toFloat(), dp, insetL, insetR)
        paper.setSize(layout.canvas.width().toInt(), layout.canvas.height().toInt())
        if (popout >= 0) layout.layoutPopout(popout)
        dirty = true
    }

    fun needsFrame() = dirty || stroke != null || pendingStamp != null || saveAnim > 0f

    fun update(dt: Float) {
        time += dt
        if (pendingStamp != null) {
            stampT += dt
            if (stampT >= STAMP_POP) commitStamp()
        }
        if (saveAnim > 0f) {
            saveAnim -= dt
            if (saveAnim <= 0f) {
                saveAnim = 0f
                dirty = true
            }
        }
    }

    // ---- input ----

    fun pointerDown(id: Int, x: Float, y: Float) {
        if (pointer != -1) return // only the first finger draws or presses
        pointer = id
        dirty = true
        commitStamp()
        pressed = Id.NONE
        if (confirmAction != null) {
            pressed = layout.hitConfirm(x, y)
            return
        }
        if (pickerOpen) {
            pressed = layout.hitPicker(x, y)
            return
        }
        if (popout >= 0) {
            if (layout.inPopout(x, y)) {
                pressed = layout.hitChoice(x, y)
                return
            }
            val was = popout
            popout = -1
            val b = layout.hitChrome(x, y)
            if (b == Id.TOOL + was) return // tapping the tool again just closes its pop-out
            if (b != Id.NONE) press(b)
            return // a tap outside the pop-out only closes it; it doesn't draw
        }
        val b = layout.hitChrome(x, y)
        if (b != Id.NONE) {
            press(b)
            return
        }
        val cr = layout.canvas
        if (cr.contains(x, y)) startOnPage(x - cr.left, y - cr.top)
    }

    fun pointerMove(id: Int, x: Float, y: Float) {
        if (id != pointer) return
        val s = stroke ?: return
        val px = x - layout.canvas.left
        val py = y - layout.canvas.top
        val d = hypot(px - lastX, py - lastY)
        if (d < 1.5f) return
        s.add(px, py)
        lastX = px
        lastY = py
        if (s.brush == Brush.SPARKLE) {
            sparkDist += d
            val every = 22f * dp + s.width * 1.5f
            if (sparkDist >= every) {
                sparkDist = 0f
                addStar(s, px, py)
            }
        }
        soundDist += d
        if (soundDist > 22f * dp) {
            val now = System.nanoTime()
            val secs = ((now - lastSoundNs) / 1e9f).coerceAtLeast(0.016f)
            val speed = soundDist / secs / dp
            lastSoundNs = now
            soundDist = 0f
            val vol = (0.25f + speed / 1500f).coerceIn(0.25f, 1f)
            val sfx = if (s.brush == Brush.RUBBER) Sfx.SWISH else Sfx.SCRIBBLE
            audio.play(sfx, vol, 0.9f + rnd.nextFloat() * 0.25f)
        }
        dirty = true
    }

    fun pointerUp(id: Int, x: Float, y: Float) {
        if (id != pointer) return
        pointer = -1
        dirty = true
        if (stroke != null) {
            finishStroke()
            return
        }
        val p = pressed
        pressed = Id.NONE
        if (p == Id.NONE) return
        val now = when {
            confirmAction != null -> layout.hitConfirm(x, y)
            pickerOpen -> layout.hitPicker(x, y)
            p >= Id.CHOICE && p < Id.PAGE -> layout.hitChoice(x, y)
            else -> layout.hitChrome(x, y)
        }
        if (now == p) activate(p)
    }

    fun cancelPointers() {
        pointer = -1
        pressed = Id.NONE
        finishStroke()
        dirty = true
    }

    /** Back button: closes whatever is open. Returns false when there's nothing to close. */
    fun onBack(): Boolean {
        dirty = true
        when {
            confirmAction != null -> confirmAction = null
            pickerOpen -> pickerOpen = false
            popout >= 0 -> popout = -1
            else -> return false
        }
        return true
    }

    fun onAppPause() {
        pointer = -1
        pressed = Id.NONE
        finishStroke()
        commitStamp()
    }

    fun saveDone(ok: Boolean) {
        saving = false
        saveOk = ok
        saveAnim = SAVE_ANIM
        audio.play(if (ok) Sfx.CHIME else Sfx.BOING)
        dirty = true
    }

    // ---- actions ----

    /** Bar buttons act as soon as they're touched; top buttons and dialogs act when the finger lifts. */
    private fun press(b: Int) {
        when {
            b >= Id.TOOL && b < Id.TOOL + Tool.COUNT -> {
                tool = b - Id.TOOL
                audio.play(Sfx.CLICK)
                if (Tool.choices(tool) > 0) {
                    popout = tool
                    layout.layoutPopout(tool)
                }
            }
            b >= Id.SIZE && b < Id.SIZE + 3 -> {
                size = b - Id.SIZE
                audio.play(Sfx.CLICK)
            }
            b >= Id.COLOR && b < Id.COLOR + Ink.COLORS.size -> {
                colorIndex = b - Id.COLOR
                audio.play(Sfx.CLICK)
                if (tool == Tool.RUBBER) tool = Tool.PEN // picking a colour means "I want to draw"
            }
            else -> pressed = b
        }
    }

    private fun activate(b: Int) {
        dirty = true
        when {
            b == Id.GAMES -> onExit()
            b == Id.UNDO -> {
                paper.undo()
                audio.play(Sfx.BOING)
            }
            b == Id.NEW -> {
                audio.play(Sfx.CLICK)
                askThen { paper.clear() }
            }
            b == Id.PAGES -> {
                audio.play(Sfx.CLICK)
                pickerOpen = true
            }
            b == Id.SAVE -> if (!saving) {
                audio.play(Sfx.CLICK)
                saving = true
                onSave(paper.composite())
            }
            b == Id.SOUND -> {
                soundOn = !soundOn
                audio.enabled = soundOn
                prefs.edit().putBoolean("sound", soundOn).apply()
                audio.play(Sfx.CLICK)
            }
            b == Id.YES -> {
                val a = confirmAction
                confirmAction = null
                audio.play(Sfx.SWISH)
                a?.invoke()
            }
            b == Id.NO -> {
                confirmAction = null
                audio.play(Sfx.CLICK)
            }
            b == Id.PICKER_CLOSE -> {
                pickerOpen = false
                audio.play(Sfx.CLICK)
            }
            b >= Id.PAGE -> {
                pickerOpen = false
                audio.play(Sfx.CLICK)
                val page = b - Id.PAGE - 1
                askThen { paper.setPage(page) }
            }
            b >= Id.CHOICE -> {
                val i = b - Id.CHOICE
                when (popout) {
                    Tool.PEN -> pen = i
                    Tool.MAGIC -> magic = i
                    Tool.STAMP -> stamp = i
                }
                popout = -1
                audio.play(Sfx.POP, 0.6f)
            }
        }
    }

    /** Runs [action] straight away on an empty page, otherwise asks "Start again?" first. */
    private fun askThen(action: () -> Unit) {
        if (paper.hasContent) confirmAction = action else action()
    }

    private fun startOnPage(px: Float, py: Float) {
        if (!paper.ready) return
        val base = Sizes.BRUSH_DP[size] * dp
        when (tool) {
            Tool.FILL -> {
                val op = paper.fill(px.toInt(), py.toInt(), color)
                if (op != null) {
                    paper.commit(op)
                    audio.play(Sfx.SPLASH)
                } else {
                    audio.play(Sfx.CLICK)
                }
            }
            Tool.STAMP -> {
                pendingStamp = StampOp(stamp, px, py, Sizes.STAMP_DP[size] * dp, color)
                stampT = 0f
                audio.play(Sfx.POP, 1f, 0.85f + rnd.nextFloat() * 0.3f)
            }
            else -> {
                var mirror = Float.NaN
                val brush = when (tool) {
                    Tool.RUBBER -> Brush.RUBBER
                    Tool.MAGIC -> when (magic) {
                        MagicType.RAINBOW -> Brush.RAINBOW
                        MagicType.SPARKLE -> Brush.SPARKLE
                        else -> {
                            mirror = paper.w / 2f
                            pen
                        }
                    }
                    else -> pen
                }
                val s = StrokeOp(brush, color, base * Brush.WIDTH[brush], mirror)
                s.add(px, py)
                if (brush == Brush.SPARKLE) addStar(s, px, py)
                stroke = s
                lastX = px
                lastY = py
                soundDist = 0f
                sparkDist = 0f
                lastSoundNs = System.nanoTime()
                audio.play(if (brush == Brush.RUBBER) Sfx.SWISH else Sfx.SCRIBBLE, 0.4f)
            }
        }
    }

    private fun addStar(s: StrokeOp, x: Float, y: Float) {
        val size = (s.width * 0.9f + 6f * dp) * (0.7f + rnd.nextFloat() * 0.6f)
        val jx = (rnd.nextFloat() - 0.5f) * s.width * 2f
        val jy = (rnd.nextFloat() - 0.5f) * s.width * 2f
        s.addStar(x + jx, y + jy, size, rnd.nextFloat() * 72f, rnd.nextInt(Ink.SPARKS.size))
    }

    private fun finishStroke() {
        val s = stroke ?: return
        stroke = null
        paper.commit(s)
    }

    private fun commitStamp() {
        val st = pendingStamp ?: return
        pendingStamp = null
        paper.commit(st)
        dirty = true
    }

    companion object {
        const val STAMP_POP = 0.28f
        const val SAVE_ANIM = 1.8f
    }
}

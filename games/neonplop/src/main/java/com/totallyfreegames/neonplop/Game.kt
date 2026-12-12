package com.totallyfreegames.neonplop

import android.content.SharedPreferences
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A tappable rectangle. */
class Btn(val id: Int, var label: String = "") {
    val r = RectF()
    fun hit(x: Float, y: Float, pad: Float = 0f) =
        x >= r.left - pad && x <= r.right + pad && y >= r.top - pad && y <= r.bottom + pad
}

class Particle {
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var life = 0f; var max = 1f; var size = 0f; var color = 0
    var kind = 0
    var grav = 0f
    /** Drawn in screen pixels rather than world units. */
    var ui = false

    companion object {
        const val DOT = 0
        const val DROP = 1
        const val SPARK = 2
        const val BUBBLE = 3
        const val HEART = 4
        const val STINK = 5
        const val PUFF = 6
        const val CONFETTI = 7
    }
}

/**
 * Screens, progress, saving, input and the play phases. The game loop and the UI thread both
 * call it inside `synchronized(game)`.
 */
class Game(private val prefs: SharedPreferences, private val audio: Audio) : World.Listener {
    enum class Screen { TITLE, MAP, PLAY, PAL }
    enum class Phase { ON_PAD, AIM, FLYING, PLOP, SPLAT, DROP_IN }

    companion object {
        const val POOPS_NORMAL = 3
        /** Pull distance (world units) for a full-power fling. */
        const val MAX_PULL = 160f
        const val CANCEL_PULL = 25f
        const val GUIDE_MAX = 80
    }

    var onExit: () -> Unit = {}

    // ---- screen ----
    var w = 1f; var h = 1f; var dp = 1f
    var safeL = 0f; var safeR = 0f
    /** World-to-screen: screen = world * scale + (offX, offY). */
    var scale = 1f; var offX = 0f; var offY = 0f

    var screen = Screen.TITLE
    var t = 0f

    // ---- progress and settings ----
    val stars = IntArray(Levels.COUNT)
    var easy = true
    var soundOn = true
    var pal = PalConfig()

    // ---- play ----
    var levelIdx = 0
    var world: World? = null
    var phase = Phase.ON_PAD
    var phaseT = 0f
    var poopsUsed = 0
    var paused = false
    var showResult = false
    var resultT = 0f
    var resultStars = 0
    var outOfPoops = false
    val unlockMsgs = ArrayList<String>()
    /** Pull vector (world units) while aiming. */
    var pullX = 0f; var pullY = 0f
    private var aimSX = 0f; private var aimSY = 0f
    private var stretchPlayed = false
    val guide = FloatArray(GUIDE_MAX * 2)
    var guideN = 0
    // looks
    var squash = 0f; private var squashV = 0f
    var lastBounceT = -10f
    var spin = 0f
    var plopX = 0f; var plopY = 0f
    var splatX = 0f; var splatY = 0f
    var bigText = ""
    var bigTextT = -10f
    var bigTextX = 0f; var bigTextY = 0f
    var propWobble = FloatArray(0)
    var toiletSplash = 0f
    private var trailT = 0f
    private val pending = ArrayList<Pair<Float, Int>>()

    // ---- other screens ----
    var mapRoom = 0
    var palTab = 0
    var palWiggleT = -10f
    var lockShakeT = -10f
    var lockShakeIdx = -1
    /** A hint on the level map after tapping a locked level. */
    var mapMsg = ""
    var mapMsgT = -10f
    var confirmReset = false

    val particles = ArrayList<Particle>()
    private val pool = ArrayList<Particle>()
    private val rnd = java.util.Random()

    // ---- input ----
    private var fid = -1
    private var aiming = false
    var pressed: Btn? = null
    var pressedT = 0f

    // ---- buttons ----
    val gamesBtn = Btn(1, "Games")
    val soundBtn = Btn(2)
    val playBtn = Btn(3, "Play")
    val palBtn = Btn(4, "Poop Pal")
    val modeBtn = Btn(5)
    val resetBtn = Btn(6, "Reset progress")
    val noBtn = Btn(7, "No, keep it")
    val yesBtn = Btn(8, "Yes, reset")
    val backBtn = Btn(10, "Back")
    val roomBtns = Array(Levels.ROOMS) { Btn(20 + it) }
    val levelBtns = Array(Levels.PER_ROOM) { Btn(30 + it) }
    val pauseBtn = Btn(40)
    val resumeBtn = Btn(41, "Resume")
    val retryBtn = Btn(42, "Retry")
    val levelsBtn = Btn(43, "Levels")
    val pModeBtn = Btn(44)
    val pSoundBtn = Btn(45)
    val nextBtn = Btn(46, "Next")
    val resLevelsBtn = Btn(47, "Levels")
    val resRetryBtn = Btn(48, "Retry")
    val tabBtns = Array(Pal.TAB_NAMES.size) { Btn(60 + it, Pal.TAB_NAMES[it]) }
    val itemBtns = Array(8) { Btn(70 + it) }

    init { load() }

    // ================= saving =================

    private fun load() {
        val s = prefs.getString("stars", "") ?: ""
        for (i in 0 until Levels.COUNT) stars[i] = (s.getOrNull(i)?.digitToIntOrNull() ?: 0).coerceIn(0, 3)
        easy = prefs.getBoolean("easy", true)
        soundOn = prefs.getBoolean("sound", true)
        audio.enabled = soundOn
        pal = PalConfig.load(prefs)
        pal.dropLocked(totalStars())
    }

    private fun saveStars() { prefs.edit().putString("stars", stars.joinToString("")).apply() }
    private fun savePal() { prefs.edit().also { pal.save(it) }.apply() }

    fun totalStars() = stars.sum()
    fun roomOpen(r: Int) = totalStars() >= Levels.ROOM_NEED[r]
    fun levelOpen(i: Int) = roomOpen(Levels.room(i)) && (i % Levels.PER_ROOM == 0 || stars[i - 1] > 0)

    fun onAppPause() {
        aiming = false
        fid = -1
        if (screen == Screen.PLAY && !showResult && !outOfPoops) {
            if (phase == Phase.AIM) phase = Phase.ON_PAD
            paused = true
        }
        audio.setMusicActive(false)
    }

    fun onAppResume() { audio.setMusicActive(true) }

    // ================= layout =================

    fun setScreen(width: Int, height: Int, density: Float, insetL: Float, insetR: Float) {
        w = width.toFloat(); h = height.toFloat(); dp = density
        safeL = insetL; safeR = insetR
        scale = min(h / World.H, w / World.W)
        offX = (w - World.W * scale) / 2f
        offY = h - World.H * scale
        layout()
    }

    private fun layout() {
        val d = dp
        val m = 16f * d
        val left = safeL + m
        val right = w - safeR - m
        // title
        gamesBtn.r.set(left, m, left + 130f * d, m + 56f * d)
        soundBtn.r.set(right - 56f * d, m, right, m + 56f * d)
        val pw = min(300f * d, w * 0.3f)
        playBtn.r.set(w / 2f - pw / 2f, h * 0.42f, w / 2f + pw / 2f, h * 0.42f + 96f * d)
        val bw = min(250f * d, w * 0.22f)
        val by = playBtn.r.bottom + 22f * d
        palBtn.r.set(w / 2f - 12f * d - bw, by, w / 2f - 12f * d, by + 72f * d)
        modeBtn.r.set(w / 2f + 12f * d, by, w / 2f + 12f * d + bw, by + 72f * d)
        // under the floor line, in the middle, out of the way of the title art
        resetBtn.r.set(w / 2f - 85f * d, h - 8f * d - 32f * d, w / 2f + 85f * d, h - 8f * d)
        noBtn.r.set(w / 2f - 230f * d, h * 0.58f, w / 2f - 20f * d, h * 0.58f + 70f * d)
        yesBtn.r.set(w / 2f + 20f * d, h * 0.58f, w / 2f + 230f * d, h * 0.58f + 70f * d)
        // map
        backBtn.r.set(left, m, left + 130f * d, m + 56f * d)
        // room tabs share the top row with Back and the star count
        val tabsL = backBtn.r.right + 20f * d
        val tabsR = right - 120f * d
        val tw = min(230f * d, (tabsR - tabsL - 3 * 12f * d) / 4f)
        val tx0 = (tabsL + tabsR) / 2f - (tw * 4 + 36f * d) / 2f
        for (i in roomBtns.indices) {
            val x = tx0 + i * (tw + 12f * d)
            roomBtns[i].r.set(x, m, x + tw, m + 56f * d)
        }
        val ls = min(130f * d, (right - left) / 6f)
        val gap = ls * 0.35f
        val lx0 = w / 2f - (ls * 5 + gap * 4) / 2f
        val ly = h * 0.62f - ls / 2f
        for (i in levelBtns.indices) {
            val x = lx0 + i * (ls + gap)
            levelBtns[i].r.set(x, ly, x + ls, ly + ls)
        }
        // play
        pauseBtn.r.set(right - 60f * d, m, right, m + 60f * d)
        val ow = 260f * d
        val oh = 64f * d
        val og = 14f * d
        val cx = w / 2f
        val oy = h * 0.3f
        resumeBtn.r.set(cx - ow - og / 2f, oy, cx - og / 2f, oy + oh)
        retryBtn.r.set(cx + og / 2f, oy, cx + ow + og / 2f, oy + oh)
        levelsBtn.r.set(cx - ow - og / 2f, oy + oh + og, cx - og / 2f, oy + 2 * oh + og)
        pModeBtn.r.set(cx + og / 2f, oy + oh + og, cx + ow + og / 2f, oy + 2 * oh + og)
        pSoundBtn.r.set(cx - ow / 2f, oy + 2 * (oh + og), cx + ow / 2f, oy + 3 * oh + 2 * og)
        // pal
        val px0 = w * 0.42f
        val tabW = (right - px0 - 5 * 8f * d) / 6f
        for (i in tabBtns.indices) {
            val x = px0 + i * (tabW + 8f * d)
            tabBtns[i].r.set(x, m, x + tabW, m + 60f * d)
        }
        val gy0 = m + 60f * d + 20f * d
        val tile = min((right - px0 - 3 * 14f * d) / 4f, (h - m - gy0 - 14f * d) / 2f)
        for (i in itemBtns.indices) {
            val col = i % 4; val row = i / 4
            val x = px0 + col * (tile + 14f * d)
            val y = gy0 + row * (tile + 14f * d)
            itemBtns[i].r.set(x, y, x + tile, y + tile)
        }
    }

    /** Result / out-of-poops buttons: Retry and Levels sit beside Next. */
    fun layoutResult(withNext: Boolean) {
        val d = dp
        val oh = 64f * d
        val og = 14f * d
        val rw = 200f * d
        val ry = h * 0.7f
        val n = if (withNext) 3 else 2
        val x0 = w / 2f - (n * rw + (n - 1) * og) / 2f
        resLevelsBtn.r.set(x0, ry, x0 + rw, ry + oh)
        resRetryBtn.r.set(x0 + rw + og, ry, x0 + 2 * rw + og, ry + oh)
        if (withNext) nextBtn.r.set(x0 + 2 * (rw + og), ry, x0 + 3 * rw + 2 * og, ry + oh)
    }

    // ================= world helpers =================

    fun toWorldX(x: Float) = (x - offX) / scale
    fun toWorldY(y: Float) = (y - offY) / scale

    fun level(): Level = Levels.ALL[levelIdx]

    // ================= flow =================

    fun startLevel(i: Int) {
        levelIdx = i
        val wd = World(Levels.ALL[i], easy)
        wd.listener = this
        world = wd
        propWobble = FloatArray(wd.props.size)
        poopsUsed = 0
        phase = Phase.DROP_IN; phaseT = 0f
        paused = false; showResult = false; outOfPoops = false
        unlockMsgs.clear()
        guideN = 0
        squash = 0f; squashV = 0f
        toiletSplash = 0f
        bigTextT = -10f
        pending.clear()
        particles.clear()
        screen = Screen.PLAY
        mapRoom = Levels.room(i)
    }

    private fun goMap() {
        screen = Screen.MAP
        paused = false; showResult = false; outOfPoops = false
        world = null
        particles.clear()
        pending.clear()
    }

    fun onBack(): Boolean {
        if (confirmReset) { confirmReset = false; return true }
        when (screen) {
            Screen.TITLE -> return false
            Screen.MAP, Screen.PAL -> { screen = Screen.TITLE; particles.clear() }
            Screen.PLAY -> when {
                showResult || outOfPoops -> goMap()
                paused -> paused = false
                else -> { if (phase == Phase.AIM) { phase = Phase.ON_PAD; aiming = false }; paused = true }
            }
        }
        audio.play(Sfx.CLICK)
        return true
    }

    // ================= update =================

    fun update(dt: Float) {
        t += dt
        for (i in pending.indices.reversed()) {
            val (at, id) = pending[i]
            if (t >= at) { audio.play(id); pending.removeAt(i) }
        }
        updateParticles(dt)
        if (screen == Screen.PAL) palPreviewTrail(dt)
        if (screen != Screen.PLAY || paused) return
        val wd = world ?: return
        phaseT += dt
        // squash spring
        squashV += (-180f * squash - 9f * squashV) * dt
        squash += squashV * dt
        squash = squash.coerceIn(-0.4f, 0.4f)
        for (i in propWobble.indices) propWobble[i] *= exp(-4f * dt)
        toiletSplash = (toiletSplash - dt * 0.8f).coerceAtLeast(0f)
        if (showResult || outOfPoops) { wd.tick(dt); return }

        when (phase) {
            Phase.DROP_IN -> {
                wd.tick(dt)
                if (phaseT > 0.45f) { phase = Phase.ON_PAD; phaseT = 0f }
            }
            Phase.ON_PAD -> wd.tick(dt)
            Phase.AIM -> {
                wd.tick(dt)
                updateGuide(wd)
            }
            Phase.FLYING -> {
                spin += dt * 25f
                val res = wd.step(dt)
                emitTrail(wd, dt)
                when (res) {
                    World.PLOP -> onPlop(wd)
                    World.MISS -> onMiss(wd)
                }
            }
            Phase.PLOP -> {
                wd.tick(dt)
                if (phaseT > 2.1f) showResults()
            }
            Phase.SPLAT -> {
                wd.tick(dt)
                if (phaseT > 1.2f) {
                    if (!easy && poopsUsed >= POOPS_NORMAL) {
                        outOfPoops = true
                        resultT = t
                        layoutResult(false)
                        audio.play(Sfx.TROMBONE)
                    } else {
                        wd.resetPoop()
                        phase = Phase.DROP_IN; phaseT = 0f
                    }
                }
            }
        }
    }

    private fun updateGuide(wd: World) {
        val (vx, vy) = launchVel()
        guideN = if (easy) wd.predict(vx, vy, guide, GUIDE_MAX, 12, 1, 3f)
        else wd.predict(vx, vy, guide, 10, 8, 0, 0.32f)
    }

    private fun launchVel(): Pair<Float, Float> {
        val len = sqrt(pullX * pullX + pullY * pullY)
        val k = (len / MAX_PULL).coerceAtMost(1f)
        if (len < 0.001f) return 0f to 0f
        return (pullX / len * k * World.VMAX) to (pullY / len * k * World.VMAX)
    }

    private fun launch() {
        val wd = world ?: return
        val (vx, vy) = launchVel()
        wd.resetPoop()
        wd.launch(vx, vy)
        poopsUsed++
        phase = Phase.FLYING; phaseT = 0f
        guideN = 0
        lastBounceT = -10f
        audio.fart(pal.fart)
        squash = -0.25f; squashV = 0f
        // a little puff out of the back
        val len = sqrt(vx * vx + vy * vy).coerceAtLeast(1f)
        val silent = pal.fart == Pal.F_SILENT
        repeat(if (silent) 14 else 8) {
            val p = spawn(wd.poop.x - vx / len * 30f, wd.poop.y + 20f, if (silent) Particle.PUFF else Particle.DOT)
            p.vx = -vx / len * (60f + rnd.nextFloat() * 120f) + rnd.nextFloat() * 60f - 30f
            p.vy = -vy / len * (60f + rnd.nextFloat() * 120f) + rnd.nextFloat() * 60f - 30f
            p.size = if (silent) 14f + rnd.nextFloat() * 14f else 5f + rnd.nextFloat() * 5f
            p.color = if (silent) PoopArt.GREEN else 0xFFB0FF80.toInt()
            p.max = if (silent) 1.4f else 0.5f; p.life = p.max
        }
    }

    private fun onPlop(wd: World) {
        phase = Phase.PLOP; phaseT = 0f
        plopX = wd.poop.x; plopY = wd.poop.y
        audio.play(Sfx.PLOP)
        pending.add(t + 0.7f to Sfx.FLUSH)
        toiletSplash = 1f
        bigText = "PLOP!"; bigTextT = t; bigTextX = wd.tx; bigTextY = wd.rimY - 170f
        repeat(26) {
            val p = spawn(wd.tx + (rnd.nextFloat() - 0.5f) * wd.hw, wd.rimY, Particle.DROP)
            p.vx = (rnd.nextFloat() - 0.5f) * 500f
            p.vy = -300f - rnd.nextFloat() * 500f
            p.grav = 1400f
            p.size = 5f + rnd.nextFloat() * 6f
            p.color = if (rnd.nextBoolean()) PoopArt.CYAN else 0xFFB0F0FF.toInt()
            p.max = 1.2f; p.life = p.max
        }
        // stars
        val before = totalStars()
        val allCorn = wd.cornGot.all { it }
        resultStars = 1 + (if (poopsUsed == 1) 1 else 0) + (if (allCorn) 1 else 0)
        val roomsBefore = (0 until Levels.ROOMS).count { roomOpen(it) }
        if (resultStars > stars[levelIdx]) {
            stars[levelIdx] = resultStars
            saveStars()
        }
        val after = totalStars()
        unlockMsgs.clear()
        val roomsAfter = (0 until Levels.ROOMS).count { roomOpen(it) }
        if (roomsAfter > roomsBefore) unlockMsgs.add("${Levels.ROOM_NAMES[roomsAfter - 1]} is open!")
        val items = Pal.newlyUnlocked(before, after)
        if (items.isNotEmpty()) unlockMsgs.add("New for Poop Pal: " + items.joinToString(", ") { it.name })
    }

    private fun showResults() {
        showResult = true
        resultT = t
        val hasNext = levelIdx + 1 < Levels.COUNT && levelOpen(levelIdx + 1)
        layoutResult(hasNext)
        nextBtn.label = if (hasNext) "Next" else ""
        for (k in 0 until resultStars) pending.add(t + 0.35f + k * 0.4f to Sfx.STAR)
        if (unlockMsgs.isNotEmpty()) pending.add(t + 0.45f + resultStars * 0.4f to Sfx.UNLOCK)
        confetti()
    }

    private fun onMiss(wd: World) {
        phase = Phase.SPLAT; phaseT = 0f
        val onScreen = wd.poop.x > -20f && wd.poop.x < World.W + 20f && wd.poop.y < World.H + 20f
        splatX = wd.poop.x.coerceIn(60f, World.W - 60f)
        splatY = min(wd.poop.y, World.FLOOR - World.R)
        if (onScreen) {
            audio.play(Sfx.SPLAT)
            squash = 0.35f; squashV = 0f
        } else {
            audio.play(Sfx.CLICK)
        }
        bigText = "Oops!"; bigTextT = t
        bigTextX = splatX; bigTextY = (splatY - 110f).coerceAtLeast(140f)
    }

    // ================= world events =================

    override fun bounce(mat: Mat, speed: Float, owner: Int) {
        val vol = (speed / 900f).coerceIn(0.25f, 1f)
        when (mat) {
            Mat.DUCK -> audio.play(Sfx.SQUEAK, vol, 0.9f + rnd.nextFloat() * 0.25f)
            Mat.SPONGE -> audio.play(Sfx.THUP, vol)
            Mat.FLOOR -> audio.play(Sfx.THUP, vol * 0.8f, 0.8f)
            Mat.CURTAIN -> audio.play(Sfx.BOING, vol, 0.8f)
            else -> audio.play(Sfx.BOING, vol, 0.9f + (speed / 2000f).coerceAtMost(0.4f))
        }
        if (owner >= 0 && owner < propWobble.size) propWobble[owner] = (speed / 600f).coerceIn(0.3f, 1.2f)
        lastBounceT = t
        squash = (speed / 2500f).coerceIn(0.1f, 0.35f); squashV = 0f
    }

    override fun corn(i: Int) {
        val (cx, cy) = level().corn[i]
        audio.play(Sfx.DING)
        repeat(12) {
            val p = spawn(cx, cy, Particle.SPARK)
            val a = rnd.nextFloat() * 6.283f
            val s = 80f + rnd.nextFloat() * 200f
            p.vx = cos(a) * s; p.vy = sin(a) * s
            p.size = 8f + rnd.nextFloat() * 6f
            p.color = PoopArt.GOLD
            p.max = 0.7f; p.life = p.max
        }
    }

    // ================= particles =================

    private fun spawn(x: Float, y: Float, kind: Int): Particle {
        val p = if (pool.isEmpty()) Particle() else pool.removeAt(pool.size - 1)
        p.x = x; p.y = y; p.vx = 0f; p.vy = 0f; p.kind = kind; p.grav = 0f; p.ui = false
        p.max = 1f; p.life = 1f; p.size = 6f; p.color = PoopArt.WHITE
        particles.add(p)
        return p
    }

    private fun updateParticles(dt: Float) {
        var i = 0
        while (i < particles.size) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles[i] = particles[particles.size - 1]
                particles.removeAt(particles.size - 1)
                pool.add(p)
                continue
            }
            p.vy += p.grav * dt
            p.x += p.vx * dt; p.y += p.vy * dt
            if (p.kind == Particle.BUBBLE || p.kind == Particle.STINK || p.kind == Particle.PUFF) {
                p.vx *= 1f - 2f * dt; p.vy *= 1f - 2f * dt
            }
            i++
        }
    }

    private fun emitTrail(wd: World, dt: Float) {
        trailT += dt
        val every = if (pal.trail == Pal.T_RAINBOW) 0.015f else 0.045f
        while (trailT > every) {
            trailT -= every
            emitTrailAt(wd.poop.x, wd.poop.y, false, t)
        }
    }

    /** One trail bit for the current Poop Pal trail at (x, y). */
    private fun emitTrailAt(x: Float, y: Float, ui: Boolean, time: Float) {
        val k = if (ui) scaleUi() else 1f
        val p = spawn(x + (rnd.nextFloat() - 0.5f) * 20f * k, y + (rnd.nextFloat() - 0.5f) * 20f * k, Particle.DOT)
        p.ui = ui
        when (pal.trail) {
            Pal.T_STINK -> { p.kind = Particle.STINK; p.vy = -40f * k; p.size = 1f * k; p.max = 0.9f; p.color = PoopArt.GREEN }
            Pal.T_SPARKLES -> {
                p.kind = Particle.SPARK; p.size = (7f + rnd.nextFloat() * 6f) * k; p.max = 0.6f
                p.color = if (rnd.nextBoolean()) PoopArt.WHITE else PoopArt.YELLOW
            }
            Pal.T_BUBBLES -> {
                p.kind = Particle.BUBBLE; p.vy = -50f * k; p.size = (6f + rnd.nextFloat() * 8f) * k; p.max = 1f
                p.color = 0xFF9EE7FF.toInt()
            }
            Pal.T_HEARTS -> { p.kind = Particle.HEART; p.vy = -30f * k; p.size = (8f + rnd.nextFloat() * 5f) * k; p.max = 0.9f; p.color = PoopArt.PINK }
            else -> {
                p.kind = Particle.DOT; p.x = x; p.y = y; p.size = 9f * k; p.max = 0.5f
                p.color = PoopArt.hue(time * 300f)
            }
        }
        p.life = p.max
    }

    private fun scaleUi() = h / 400f

    /** The hopping preview poop on the Poop Pal screen leaves its trail too. */
    private var palTrailT = 0f
    private fun palPreviewTrail(dt: Float) {
        palTrailT += dt
        val hop = palHop()
        if (hop < 0.05f) return
        if (palTrailT > 0.06f) {
            palTrailT = 0f
            val (x, y) = palPreviewPos()
            emitTrailAt(x, y + h * 0.05f, true, t)
        }
    }

    /** Hop height 0..1 of the Poop Pal preview. */
    fun palHop(): Float {
        val p = (t % 1.8f) / 1.8f
        return if (p < 0.4f) sin(p / 0.4f * Math.PI.toFloat()) else 0f
    }


    fun palPreviewPos(): Pair<Float, Float> {
        val cx = safeL + (w * 0.42f - safeL) / 2f
        val cy = h * 0.63f - palHop() * h * 0.07f
        return cx to cy
    }

    private fun confetti() {
        repeat(60) {
            val p = spawn(w * rnd.nextFloat(), -20f, Particle.CONFETTI)
            p.ui = true
            p.vx = (rnd.nextFloat() - 0.5f) * 200f * dp
            p.vy = (60f + rnd.nextFloat() * 200f) * dp
            p.grav = 120f * dp
            p.size = (5f + rnd.nextFloat() * 5f) * dp
            p.color = PoopArt.hue(rnd.nextFloat() * 360f)
            p.max = 3f; p.life = p.max
        }
    }

    // ================= input =================

    fun pointerDown(id: Int, x: Float, y: Float) {
        if (fid != -1) return
        fid = id
        val b = buttonAt(x, y)
        if (b != null) {
            pressed = b; pressedT = t
            return
        }
        pressed = null
        if (screen == Screen.PLAY && !paused && !showResult && !outOfPoops && phase == Phase.ON_PAD) {
            aiming = true
            aimSX = x; aimSY = y
            pullX = 0f; pullY = 0f
            stretchPlayed = false
            phase = Phase.AIM
        }
    }

    fun pointerMove(id: Int, x: Float, y: Float) {
        if (id != fid || !aiming) return
        pullX = (aimSX - x) / scale
        pullY = (aimSY - y) / scale
        val len = sqrt(pullX * pullX + pullY * pullY)
        if (len > MAX_PULL) { pullX *= MAX_PULL / len; pullY *= MAX_PULL / len }
        if (!stretchPlayed && len > MAX_PULL * 0.4f) { stretchPlayed = true; audio.play(Sfx.STRETCH, 0.7f) }
    }

    fun pointerUp(id: Int, x: Float, y: Float) {
        if (id != fid) return
        if (aiming) {
            // the lift-off point counts too: a quick flick may end without a last move event
            pointerMove(id, x, y)
            aiming = false
            fid = -1
            val len = sqrt(pullX * pullX + pullY * pullY)
            if (phase == Phase.AIM) {
                if (len < CANCEL_PULL) { phase = Phase.ON_PAD; guideN = 0 } else launch()
            }
            return
        }
        fid = -1
        val b = pressed ?: return
        pressed = null
        if (b.hit(x, y, 12f * dp) && buttonAt(x, y, 12f * dp) === b) tap(b)
    }

    fun cancelPointers() {
        fid = -1
        if (aiming) { aiming = false; if (phase == Phase.AIM) { phase = Phase.ON_PAD; guideN = 0 } }
        pressed = null
    }

    /** The button under (x, y) on the current screen, if any. */
    private fun buttonAt(x: Float, y: Float, pad: Float = 0f): Btn? {
        if (confirmReset) return listOf(noBtn, yesBtn).firstOrNull { it.hit(x, y, pad) }
        val list: List<Btn> = when (screen) {
            Screen.TITLE -> listOf(gamesBtn, soundBtn, playBtn, palBtn, modeBtn, resetBtn)
            Screen.MAP -> listOf(backBtn) + roomBtns + levelBtns.toList()
            Screen.PAL -> listOf(backBtn) + tabBtns + itemBtns.take(Pal.ITEMS[palTab].size)
            Screen.PLAY -> when {
                showResult -> listOfNotNull(resLevelsBtn, resRetryBtn, if (nextBtn.label.isNotEmpty()) nextBtn else null)
                outOfPoops -> listOf(resLevelsBtn, resRetryBtn)
                paused -> listOf(resumeBtn, retryBtn, levelsBtn, pModeBtn, pSoundBtn)
                else -> listOf(pauseBtn)
            }
        }
        return list.firstOrNull { it.hit(x, y, pad) }
    }

    private fun tap(b: Btn) {
        audio.play(Sfx.CLICK)
        when (b) {
            gamesBtn -> onExit()
            soundBtn, pSoundBtn -> {
                soundOn = !soundOn
                audio.enabled = soundOn
                prefs.edit().putBoolean("sound", soundOn).apply()
            }
            playBtn -> {
                // open the map on the newest room you can play
                mapRoom = (0 until Levels.ROOMS).last { roomOpen(it) }
                screen = Screen.MAP
            }
            palBtn -> { screen = Screen.PAL; palWiggleT = t }
            modeBtn, pModeBtn -> {
                easy = !easy
                prefs.edit().putBoolean("easy", easy).apply()
                if (b === pModeBtn) startLevel(levelIdx) // the toilet and rules change, so start again
            }
            resetBtn -> confirmReset = true
            noBtn -> confirmReset = false
            yesBtn -> {
                stars.fill(0)
                saveStars()
                pal.dropLocked(0)
                savePal()
                confirmReset = false
            }
            backBtn -> { screen = Screen.TITLE; particles.clear() }
            pauseBtn -> { paused = true; if (phase == Phase.AIM) phase = Phase.ON_PAD }
            resumeBtn -> paused = false
            retryBtn, resRetryBtn -> startLevel(levelIdx)
            levelsBtn, resLevelsBtn -> goMap()
            nextBtn -> startLevel(levelIdx + 1)
            else -> {
                val ri = roomBtns.indexOf(b)
                if (ri >= 0) { mapRoom = ri; return }
                val li = levelBtns.indexOf(b)
                if (li >= 0) {
                    val idx = mapRoom * Levels.PER_ROOM + li
                    if (levelOpen(idx)) startLevel(idx)
                    else {
                        // say why it's locked
                        mapMsg = if (!roomOpen(mapRoom)) "Collect ★ ${Levels.ROOM_NEED[mapRoom]} to open this room"
                        else "Flush level ${Levels.ALL[idx - 1].name} first!"
                        mapMsgT = t
                    }
                    return
                }
                val ti = tabBtns.indexOf(b)
                if (ti >= 0) { palTab = ti; return }
                val ii = itemBtns.indexOf(b)
                if (ii >= 0) pickItem(ii)
            }
        }
    }

    private fun pickItem(i: Int) {
        val item = Pal.ITEMS[palTab][i]
        if (item.cost > totalStars()) {
            lockShakeT = t; lockShakeIdx = i
            return
        }
        pal.pick[palTab] = i
        savePal()
        palWiggleT = t
        if (palTab == Pal.FART) audio.fart(i) else audio.fart(pal.fart, 0.5f)
    }
}

package com.totallyfreegames.neonnoodle

import android.content.SharedPreferences
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * All game state and rules. Every public method must be called while holding the lock on this object
 * (the game thread and the UI thread both touch it).
 */
class Game(private val prefs: SharedPreferences, val audio: Audio) {
    enum class State { TITLE, PLAYING, PAUSED, DEAD, CUSTOMIZE }

    var state = State.TITLE
        private set
    val snakes = ArrayList<Snake>()
    var player: Snake? = null
        private set
    val food = FoodPool(Cfg.FOOD_MAX)
    val particles = Particles(1000)
    val foodGrid = Grid(110f, 64, 4096)
    val segGrid = Grid(80f, 88, 8192)
    val hud = Hud()
    /** The player's snake look (colours, pattern, hat, eyes, trail). */
    val skin = SkinConfig().also { it.load(prefs) }
    val custom = CustomizeScreen(skin, prefs, audio)
    val trail = TrailPool(300)
    private val trailEmitter = TrailEmitter()

    var camX = 0f
    var camY = 0f
    var viewH = Cfg.BASE_VIEW_H
    var screenW = 1f
    var screenH = 1f
    var dp = 1f
    var time = 0f
    var deadTimer = 0f

    private var focusX = 0f
    private var focusY = 0f
    private var driftAngle = 0f
    private var npcSpawnTimer = 0f
    private var eatSoundCd = 0f
    private var wasBoostReady = true
    private var smallFoodCount = 0
    private val padBuf = FloatArray(6)

    var best = prefs.getInt("best", 0)
        private set
    var lastScore = 0
        private set
    var newBest = false
        private set
    /** The "Reset all progress?" box is open on the title screen. */
    var confirmReset = false
        private set
    /** Seconds left to show "Progress reset". */
    var resetMsgT = 0f
        private set
    var soundOn = prefs.getBoolean("sound", true)
        private set
    /** Index into Difficulty.LEVELS. Default Normal. */
    var difficulty = loadDifficulty()
        private set
    val diff: Difficulty get() = Difficulty.LEVELS[difficulty]

    // Touch state
    private var steerId = -1
    private var boostId = -1
    private var pauseId = -1
    private var tapId = -1
    var steerActive = false
        private set
    var stickOX = 0f
        private set
    var stickOY = 0f
        private set
    var stickX = 0f
        private set
    var stickY = 0f
        private set

    /** Called (under the game lock) when the player asks to leave for the game picker. */
    var onExit: (() -> Unit)? = null

    val score: Int get() = player?.let { if (it.alive) it.mass.toInt() else lastScore } ?: 0

    init {
        audio.enabled = soundOn
        resetWorld(false)
        updateLabels()
    }

    // ---------------------------------------------------------------- setup

    fun setScreen(w: Int, h: Int, density: Float, insetL: Float, insetR: Float) {
        screenW = w.toFloat()
        screenH = h.toFloat()
        dp = density
        hud.layout(screenW, screenH, dp, insetL, insetR)
        custom.layout(screenW, screenH, dp, insetL, insetR)
    }

    private fun resetWorld(withPlayer: Boolean) {
        snakes.clear()
        food.clear()
        particles.clear()
        trail.clear()
        player = null
        focusX = 0f
        focusY = 0f
        if (withPlayer) {
            val p = Snake(true, "You", 0, 7, Cfg.START_MASS, 0f, 0f, 0f)
            player = p
            snakes.add(p)
        }
        viewH = targetViewH()
        camX = focusX
        camY = focusY
        maintainFood(initial = true)
        repeat(diff.npcCount) { spawnNpc(initial = true) }
        wasBoostReady = true
    }

    /** Saves the current run's length as best if it beats it (also used when you never die, e.g. Very easy). */
    private fun saveBestFromLiveRun() {
        val p = player ?: return
        if (!p.alive) return
        val s = p.mass.toInt()
        if (s > best) {
            best = s
            prefs.edit().putInt("best", best).apply()
        }
    }

    private fun startGame() {
        saveBestFromLiveRun()
        resetWorld(true)
        state = State.PLAYING
        newBest = false
        lastScore = 0
        clearPointers()
    }

    private fun toTitle() {
        saveBestFromLiveRun()
        resetWorld(false)
        state = State.TITLE
        clearPointers()
    }

    private fun clearPointers() {
        steerId = -1; boostId = -1; pauseId = -1; tapId = -1
        steerActive = false
    }

    // ---------------------------------------------------------------- input

    fun pointerDown(id: Int, x: Float, y: Float) {
        if (state == State.PLAYING) {
            if (hud.inBoost(x, y)) {
                boostId = id
                pressBoost()
                return
            }
            if (hud.inPause(x, y)) {
                pauseId = id
                return
            }
            steerId = id
            stickOX = x; stickOY = y; stickX = x; stickY = y
            steerActive = true
            applySteer()
        } else {
            tapId = id
        }
    }

    fun pointerMove(id: Int, x: Float, y: Float) {
        if (id == steerId) {
            stickX = x
            stickY = y
            applySteer()
        }
    }

    fun pointerUp(id: Int, x: Float, y: Float) {
        if (id == steerId) {
            steerId = -1
            steerActive = false
        }
        if (id == boostId) boostId = -1
        if (id == pauseId) {
            pauseId = -1
            if (state == State.PLAYING && hud.inPause(x, y)) pause()
            return
        }
        if (id == tapId) {
            tapId = -1
            if (state != State.PLAYING) tap(x, y)
        }
    }

    fun cancelPointers() = clearPointers()

    /** Back button. Returns false if the app should close. */
    fun onBack(): Boolean {
        when (state) {
            State.PLAYING -> pause()
            State.PAUSED -> resume()
            State.DEAD -> toTitle()
            State.CUSTOMIZE -> state = State.TITLE
            State.TITLE -> {
                if (!confirmReset) return false
                confirmReset = false
            }
        }
        return true
    }

    fun onAppPause() {
        saveBestFromLiveRun()
        if (state == State.PLAYING) pause()
        clearPointers()
    }

    private fun pause() {
        state = State.PAUSED
        clearPointers()
        audio.play(Sfx.CLICK, 0.6f)
    }

    private fun resume() {
        state = State.PLAYING
        clearPointers()
        audio.play(Sfx.CLICK, 0.6f)
    }

    private fun pressBoost() {
        val p = player ?: return
        if (p.alive && p.tryBoost()) audio.play(Sfx.BOOST, 0.8f)
    }

    private fun applySteer() {
        if (!steerActive) return
        val p = player ?: return
        if (!p.alive) return
        // Floating joystick: where the thumb lands is the centre, drag direction is the heading.
        val dx = stickX - stickOX
        val dy = stickY - stickOY
        val len = sqrt(dx * dx + dy * dy)
        if (len > 10f * dp) p.targetAngle = atan2(dy, dx)
        val maxR = hud.stickR
        if (len > maxR) {
            stickOX = stickX - dx / len * maxR
            stickOY = stickY - dy / len * maxR
        }
    }

    private fun tap(x: Float, y: Float) {
        when (state) {
            State.CUSTOMIZE -> if (custom.tap(x, y)) state = State.TITLE
            State.TITLE -> {
                if (confirmReset) {
                    // only the two box buttons work while it's open
                    when (hud.hit(hud.confirmBtns, x, y)) {
                        Hud.B_KEEP -> { audio.play(Sfx.CLICK); confirmReset = false }
                        Hud.B_DO_RESET -> resetProgress()
                    }
                    return
                }
                if (hud.resetBtn.r.contains(x, y)) {
                    audio.play(Sfx.CLICK)
                    confirmReset = true
                    resetMsgT = 0f
                    return
                }
                if (hud.customBtn.r.contains(x, y)) {
                    audio.play(Sfx.CLICK)
                    custom.open()
                    state = State.CUSTOMIZE
                    return
                }
                if (hud.gamesBtn.r.contains(x, y)) {
                    audio.play(Sfx.CLICK)
                    onExit?.invoke()
                    return
                }
                when (hud.hit(hud.titleBtns, x, y)) {
                    Hud.B_SOUND -> toggleSound()
                    Hud.B_DIFF -> cycleDifficulty()
                    else -> {
                        audio.play(Sfx.CLICK)
                        startGame()
                    }
                }
            }
            State.PAUSED -> {
                when (hud.hit(hud.pauseBtns, x, y)) {
                    Hud.B_RESUME -> resume()
                    Hud.B_RESTART -> { audio.play(Sfx.CLICK); startGame() }
                    Hud.B_SOUND -> toggleSound()
                    Hud.B_DIFF -> cycleDifficulty()
                    Hud.B_MENU -> { audio.play(Sfx.CLICK); toTitle() }
                }
            }
            State.DEAD -> {
                if (deadTimer < 1.0f) return
                when (hud.hit(hud.deadBtns, x, y)) {
                    Hud.B_MENU -> { audio.play(Sfx.CLICK); toTitle() }
                    else -> { audio.play(Sfx.CLICK); startGame() }
                }
            }
            State.PLAYING -> {}
        }
    }

    /** Wipes progress (the best length). Keeps settings and looks: sound, difficulty and the snake's skin. */
    private fun resetProgress() {
        best = 0
        prefs.edit().remove("best").apply()
        confirmReset = false
        resetMsgT = 2.5f
        audio.play(Sfx.BIG)
    }

    private fun toggleSound() {
        soundOn = !soundOn
        audio.enabled = soundOn
        prefs.edit().putBoolean("sound", soundOn).apply()
        audio.play(Sfx.CLICK)
        updateLabels()
    }

    /** "difficulty" (old) indexed Easy/Normal/Hard; "difficulty_v2" adds Very easy at index 0. */
    private fun loadDifficulty(): Int {
        val v = if (prefs.contains("difficulty_v2")) prefs.getInt("difficulty_v2", Difficulty.NORMAL)
        else if (prefs.contains("difficulty")) prefs.getInt("difficulty", 1) + 1
        else Difficulty.NORMAL
        return v.coerceIn(0, Difficulty.LEVELS.size - 1)
    }

    private fun cycleDifficulty() {
        difficulty = (difficulty + 1) % Difficulty.LEVELS.size
        prefs.edit().putInt("difficulty_v2", difficulty).apply()
        audio.play(Sfx.CLICK)
        updateLabels()
    }

    private fun updateLabels() {
        hud.setLabel(Hud.B_DIFF, "Difficulty: " + diff.label)
        hud.setLabel(Hud.B_SOUND, if (soundOn) "Sound: on" else "Sound: off")
    }

    // ---------------------------------------------------------------- update

    fun update(dt: Float) {
        time += dt
        if (resetMsgT > 0f) resetMsgT -= dt
        if (state == State.PAUSED) return
        if (eatSoundCd > 0f) eatSoundCd -= dt
        if (state == State.DEAD) deadTimer += dt

        val p = player
        if (p != null && p.alive) {
            focusX = p.x
            focusY = p.y
        } else if (state == State.TITLE || state == State.CUSTOMIZE) {
            if (state == State.CUSTOMIZE) custom.update(dt)
            driftAngle += dt * 0.05f
            focusX += cos(driftAngle) * 60f * dt
            focusY += sin(driftAngle) * 60f * dt
        }

        cleanupSnakes()
        maintainNpcs(dt)
        maintainFood(initial = false)
        buildGrids(dt)

        applySteer()
        for (i in snakes.indices) {
            val s = snakes[i]
            if (s.alive) s.brain?.update(s, this, dt)
        }
        val npcSpeed = diff.npcSpeed
        for (i in snakes.indices) {
            val s = snakes[i]
            if (s.brain != null) s.speedMult = npcSpeed
            if (s.alive) s.update(dt)
        }

        if (p != null && p.alive) {
            val ready = p.boostReady
            if (ready && !wasBoostReady) audio.play(Sfx.READY, 0.5f)
            wasBoostReady = ready
        }

        checkPads()
        eatFood(dt)
        collide()
        particles.update(dt)
        if (p != null && p.alive) trailEmitter.update(trail, p, skin, time, dt) else trail.update(dt)
        updateCamera(dt)
    }

    private fun targetViewH(): Float {
        val m = player?.mass ?: 30f
        return Cfg.BASE_VIEW_H * (1f + min(2.2f, max(0f, (sqrt(m) - 3.16f) / 14f)))
    }

    private fun updateCamera(dt: Float) {
        val t = targetViewH()
        viewH += (t - viewH) * min(1f, dt * 1.5f)
        val k = min(1f, dt * 8f)
        camX += (focusX - camX) * k
        camY += (focusY - camY) * k
    }

    private fun cleanupSnakes() {
        val far = (Cfg.ACTIVE_R + 500f) * (Cfg.ACTIVE_R + 500f)
        var i = snakes.size - 1
        while (i >= 0) {
            val s = snakes[i]
            if (s !== player && (!s.alive || dist2(s.x, s.y, focusX, focusY) > far)) snakes.removeAt(i)
            i--
        }
    }

    private fun maintainNpcs(dt: Float) {
        npcSpawnTimer -= dt
        if (npcSpawnTimer > 0f) return
        var n = 0
        for (i in snakes.indices) if (snakes[i].brain != null) n++
        if (n < diff.npcCount) {
            spawnNpc(initial = false)
            npcSpawnTimer = 0.4f
        }
    }

    private fun viewHalfW(): Float = viewH * 0.5f * screenW / screenH

    private fun spawnNpc(initial: Boolean) {
        val viewR = sqrt(viewHalfW() * viewHalfW() + viewH * viewH * 0.25f)
        val minD = if (initial) 600f else viewR + 200f
        val maxD = Cfg.ACTIVE_R * 0.9f
        val a = rnd(0f, TWO_PI)
        val d = rnd(minD, max(minD + 100f, maxD))
        val x = focusX + cos(a) * d
        val y = focusY + sin(a) * d

        val base = player?.mass ?: 25f
        val r = rnd()
        var m = when {
            r < 0.45f -> base * rnd(0.3f, 0.9f)
            r < 1f - diff.bigShare -> base * rnd(0.8f, 1.4f)
            else -> base * rnd(1.4f, 2.5f)
        }
        if (rnd() < 0.3f) m = rnd(6f, 40f)
        if (diff.smallNpcsOnly) m = base * rnd(0.3f, 0.9f)
        m = clampf(m, 5f, 4000f)

        val pr = rnd()
        val pers = when {
            pr < 0.35f -> Personality.GRAZER
            pr < 0.6f -> Personality.COWARD
            pr < 0.6f + diff.hunterShare -> Personality.HUNTER
            pr < 0.8f -> Personality.GRAZER
            else -> Personality.OPPORTUNIST
        }
        val rim = rndInt(Palette.count)
        val accent = (rim + 1 + rndInt(Palette.count - 1)) % Palette.count
        val s = Snake(false, Names.random(), rim, accent, m, x, y, rnd(0f, TWO_PI))
        s.grace = 1f
        s.brain = Brain(pers)
        snakes.add(s)
    }

    private fun maintainFood(initial: Boolean) {
        var toSpawn = if (initial) Cfg.FOOD_TARGET else min(80, Cfg.FOOD_TARGET - smallFoodCount)
        val hw = viewHalfW() + 100f
        val hh = viewH * 0.5f + 100f
        var attempts = toSpawn * 2
        while (toSpawn > 0 && attempts-- > 0) {
            val a = rnd(0f, TWO_PI)
            val d = sqrt(rnd()) * Cfg.ACTIVE_R
            val x = focusX + cos(a) * d
            val y = focusY + sin(a) * d
            if (!initial && abs(x - camX) < hw && abs(y - camY) < hh) continue
            val r = rnd()
            if (r < 0.03f) food.spawn(x, y, FoodPool.BOOST, 1f, Palette.CYAN)
            else if (r < 0.10f) food.spawn(x, y, FoodPool.BIG, 5f, rndInt(Palette.count))
            else food.spawn(x, y, FoodPool.SMALL, 1f, rndInt(Palette.count))
            smallFoodCount++
            toSpawn--
        }
    }

    private fun buildGrids(dt: Float) {
        val far = (Cfg.ACTIVE_R + 300f) * (Cfg.ACTIVE_R + 300f)
        foodGrid.begin(focusX, focusY)
        smallFoodCount = 0
        for (i in 0 until food.max) {
            if (!food.alive[i]) continue
            if (food.type[i] == FoodPool.PELLET) {
                food.age[i] += dt
                if (food.age[i] > Cfg.PELLET_LIFE) {
                    food.kill(i); continue
                }
            } else {
                smallFoodCount++
            }
            if (dist2(food.x[i], food.y[i], focusX, focusY) > far) {
                food.kill(i); continue
            }
            foodGrid.add(i, food.x[i], food.y[i])
        }
        foodGrid.build()

        segGrid.begin(focusX, focusY)
        for (si in snakes.indices) {
            val s = snakes[si]
            if (!s.alive) continue
            for (k in 0 until s.segCount) segGrid.add((si shl 16) or k, s.segX[k], s.segY[k])
        }
        segGrid.build()
    }

    private fun checkPads() {
        for (i in snakes.indices) {
            val s = snakes[i]
            if (!s.alive) continue
            val cx = floor(s.x / Pads.CHUNK).toInt()
            val cy = floor(s.y / Pads.CHUNK).toInt()
            val n = Pads.padsInChunk(cx, cy, padBuf)
            for (j in 0 until n) {
                val dx = s.x - padBuf[j * 3]
                val dy = s.y - padBuf[j * 3 + 1]
                val a = padBuf[j * 3 + 2]
                val lx = dx * cos(a) + dy * sin(a)
                val ly = -dx * sin(a) + dy * cos(a)
                if (abs(lx) < Pads.HL && abs(ly) < Pads.HW) {
                    if (s.isPlayer && s.padTimer <= 0.1f) audio.play(Sfx.PAD, 0.7f)
                    s.padTimer = Cfg.PAD_BOOST
                }
            }
        }
    }

    private fun eatFood(dt: Float) {
        for (si in snakes.indices) {
            val s = snakes[si]
            if (!s.alive) continue
            val hr = s.radius
            val magnet = (hr * 2.2f + 30f) * (if (s.isPlayer) diff.magnet else 1f)
            foodGrid.query(s.x, s.y, magnet + 12f) { i ->
                if (food.alive[i]) {
                    val dx = s.x - food.x[i]
                    val dy = s.y - food.y[i]
                    val d2 = dx * dx + dy * dy
                    val eatR = hr + food.r[i] * 0.5f
                    if (d2 < eatR * eatR) {
                        eat(s, i)
                    } else if (d2 < magnet * magnet) {
                        val d = sqrt(d2)
                        val step = min(d, 320f * dt)
                        food.x[i] += dx / d * step
                        food.y[i] += dy / d * step
                    }
                }
            }
        }
    }

    private fun eat(s: Snake, i: Int) {
        val t = food.type[i]
        s.mass += food.value[i]
        s.recalc()
        if (t == FoodPool.BOOST) s.boostCd = max(0f, s.boostCd - Cfg.BOOST_ORB_REDUCTION)
        if (s.isPlayer) {
            when (t) {
                FoodPool.BOOST -> {
                    audio.play(Sfx.POWER, 0.8f)
                    particles.burst(food.x[i], food.y[i], Palette.CYAN, 10, 160f, 5f, 0.4f)
                }
                FoodPool.BIG -> {
                    audio.play(Sfx.BIG, 0.7f)
                    particles.burst(food.x[i], food.y[i], food.color[i], 8, 140f, 5f, 0.4f)
                }
                else -> if (eatSoundCd <= 0f) {
                    audio.play(Sfx.EAT, 0.45f, rnd(0.85f, 1.35f))
                    eatSoundCd = 0.05f
                }
            }
        }
        food.kill(i)
    }

    private fun collide() {
        for (ai in snakes.indices) {
            val a = snakes[ai]
            if (!a.alive || a.grace > 0f) continue
            var bestD = Float.MAX_VALUE
            var hitSnake = -1
            var hitSeg = -1
            val reach = a.radius + 34f
            segGrid.query(a.x, a.y, reach) { id ->
                val bi = id ushr 16
                if (bi != ai) {
                    val b = snakes[bi]
                    val k = id and 0xFFFF
                    if (b.alive && b.grace <= 0f && k < b.segCount) {
                        val d2 = dist2(a.x, a.y, b.segX[k], b.segY[k])
                        val rr = (a.radius + b.radius) * 0.8f
                        if (d2 < rr * rr && d2 < bestD) {
                            bestD = d2; hitSnake = bi; hitSeg = k
                        }
                    }
                }
            }
            if (hitSnake < 0) continue
            val b = snakes[hitSnake]
            val diff = a.mass - b.mass
            val tol = 0.5f + 0.02f * max(a.mass, b.mass)
            if (abs(diff) <= tol) {
                if (hitSeg <= 1) bounce(a, b) else crash(a, b)
            } else if (diff > 0f) {
                if (a.biteCd <= 0f) {
                    bite(b, hitSeg, a)
                    a.biteCd = Cfg.BITE_COOLDOWN
                }
            } else {
                crash(a, b)
            }
        }
    }

    private fun bounce(a: Snake, b: Snake) {
        val ang = atan2(a.y - b.y, a.x - b.x)
        a.angle = ang; a.targetAngle = ang
        b.angle = wrapAngle(ang + PI_F); b.targetAngle = b.angle
        a.grace = max(a.grace, 0.3f)
        b.grace = max(b.grace, 0.3f)
    }

    private fun isProtected(s: Snake) = s.isPlayer && diff.protectPlayer

    /** [a]'s head ran into [b], which is at least as big: [a] dies, unless it's a protected player. */
    private fun crash(a: Snake, b: Snake) {
        if (!isProtected(a)) {
            kill(a); return
        }
        // Very easy: bounce away from the other snake and flicker briefly instead of dying.
        val ang = atan2(a.y - b.y, a.x - b.x)
        a.angle = wrapAngle(a.angle + PI_F)
        a.targetAngle = ang
        a.grace = max(a.grace, 1f)
        audio.play(Sfx.BIG, 0.6f, 0.6f)
    }

    private fun isNearView(x: Float, y: Float): Boolean =
        abs(x - camX) < viewHalfW() + 200f && abs(y - camY) < viewH * 0.5f + 200f

    private fun bite(v: Snake, k0: Int, attacker: Snake) {
        var k = k0
        var newMass = if (k <= 1) 0f else Snake.massForSegs(k)
        if (isProtected(v)) {
            // Very easy: a bite can shrink you, but never below a small safe size.
            val floor = Cfg.START_MASS * 0.6f
            if (newMass < floor) {
                newMass = floor
                k = Snake.segsForMass(floor)
            }
            v.grace = max(v.grace, 1f)
            if (k >= v.segCount || newMass >= v.mass) {
                audio.play(Sfx.BIG, 0.6f, 0.6f)
                return
            }
        } else {
            if (k <= 1 || newMass < Cfg.MIN_MASS) {
                kill(v); return
            }
        }
        val lost = v.mass - newMass
        if (lost <= 0f) return
        val cx = v.segX[k]
        val cy = v.segY[k]
        dropPellets(v, k, v.segCount, lost * Cfg.DROP_FRACTION)
        v.mass = newMass
        v.recalc()
        particles.burst(cx, cy, v.rim, 24, 260f, 6f, 0.6f)
        particles.burst(cx, cy, v.accent, 10, 180f, 5f, 0.5f)
        when {
            attacker.isPlayer -> audio.play(Sfx.BITE, 0.9f)
            v.isPlayer -> audio.play(Sfx.BITTEN, 0.9f)
            isNearView(cx, cy) -> audio.play(Sfx.BITE, 0.3f)
        }
    }

    private fun kill(s: Snake) {
        if (!s.alive) return
        s.alive = false
        dropPellets(s, 0, s.segCount, s.mass * Cfg.DROP_FRACTION)
        particles.burst(s.x, s.y, s.rim, 40, 320f, 8f, 0.9f)
        particles.burst(s.x, s.y, s.accent, 20, 240f, 6f, 0.8f)
        if (s.isPlayer) {
            state = State.DEAD
            deadTimer = 0f
            lastScore = s.mass.toInt()
            if (lastScore > best) {
                best = lastScore
                newBest = true
                prefs.edit().putInt("best", best).apply()
            }
            clearPointers()
            audio.play(Sfx.DEATH, 1f)
        } else if (isNearView(s.x, s.y)) {
            audio.play(Sfx.DEATH, 0.35f, 1.3f)
        }
    }

    private fun dropPellets(s: Snake, from: Int, to: Int, total: Float) {
        val n = min(to, s.segCount) - from
        if (n <= 0 || total <= 0f) return
        val pellets = min(n, min(150, max(3, (total / 2.5f).toInt())))
        val v = total / pellets
        val step = n.toFloat() / pellets
        val jitter = s.radius * 0.7f
        for (j in 0 until pellets) {
            val k = min(from + (j * step).toInt(), s.segCount - 1)
            food.spawn(
                s.segX[k] + rnd(-jitter, jitter),
                s.segY[k] + rnd(-jitter, jitter),
                FoodPool.PELLET, v,
                if (j % 3 == 0) s.accent else s.rim
            )
        }
    }
}

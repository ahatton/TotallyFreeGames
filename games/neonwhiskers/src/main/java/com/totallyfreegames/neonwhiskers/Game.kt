package com.totallyfreegames.neonwhiskers

import android.content.SharedPreferences
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * All game state and rules. Every public method must be called while holding the lock on this object
 * (the game thread and the UI thread both touch it).
 *
 * World x is in px and grows to the right; camX is how far the world has scrolled (= distance run).
 * The cat stays at a fixed screen x; catY is the height of its feet above the ground.
 */
class Game(private val prefs: SharedPreferences, val audio: Audio) {
    enum class State { TITLE, PLAYING, PAUSED, ENDING, RESULTS, DRESSUP }

    var state = State.TITLE
        private set
    val hud = Hud()
    val world = World()
    val particles = Particles(400)
    val critter: Critter = CatCritter()
    val pose = Pose()
    var onExit: (() -> Unit)? = null

    var W = 1f; var H = 1f; var dp = 1f
    /** Seconds since start; drives idle animations. */
    var time = 0f
        private set
    /** Background scroll on the title and dress-up screens. */
    var idleScroll = 0f
        private set

    // ---- saved settings
    var difficulty = prefs.getInt("difficulty", Difficulty.KITTEN).coerceIn(0, 2)
        private set
    val diff: Difficulty get() = Difficulty.LEVELS[difficulty]
    var colour = prefs.getInt("colour", 0).coerceIn(0, Looks.COLORS.size - 1)
        private set
    var hat = prefs.getInt("hat", 0).coerceIn(0, Hats.COUNT - 1)
        private set
    var soundOn = prefs.getBoolean("sound", true)
        private set
    var musicOn = prefs.getBoolean("music", true)
        private set
    var fishTotal = prefs.getInt("fish_total", 0)
        private set
    fun best(d: Int = difficulty) = prefs.getInt("best_$d", 0)

    // ---- reset progress
    /** The "Reset all progress?" box is open on the title screen. */
    var confirmReset = false
        private set
    /** Seconds left to show "Progress reset". */
    var resetMsgT = 0f
        private set

    // ---- dress up
    var dressTab = 0
        private set
    var lockedIdx = -1
        private set
    var lockedT = 0f
        private set

    // ---- the run
    var camX = 0f
        private set
    var speed = 0f
        private set
    var runTime = 0f
        private set
    var catY = 0f
        private set
    private var vy = 0f
    var onGround = true
        private set
    private var holding = false
    private var holdT = 0f
    private var jumpId = -1
    private var buffer = 0f
    var invuln = 0f
        private set
    private var dizzy = 0f
    private var slow = 0f
    var hearts = 0
        private set
    var fish = 0
        private set
    private var squash = 0f
    private var happy = 0f
    private var blinkT = 2f
    private var streak = 0
    private var streakT = 0f
    /** 0 or Thing.MAGNET / SHIELD / SUPER. */
    var power = 0
        private set
    var powerT = 0f
        private set
    var powerMax = 1f
        private set
    var hurtFlash = 0f
        private set

    // ---- ending + results
    var napped = false
        private set
    var endT = 0f
        private set
    private var hopFrom = 0f
    var resultsT = 0f
        private set
    var lastScore = 0
        private set
    var lastMetres = 0
        private set
    var lastFish = 0
        private set
    var newBest = false
        private set
    var unlockedHat = -1
        private set
    private var committedFish = 0

    val catScreenX get() = W * Cfg.CAT_X_W
    val groundY get() = H * Cfg.GROUND_Y
    val catSize get() = H * Cfg.CAT_SIZE
    val metres get() = camX / (Cfg.METRE * H)
    /** camX at which a Kitten run reaches the nap bed. */
    val goalCam get() = Cfg.KITTEN_GOAL_M * Cfg.METRE * H
    private val hitScale get() = diff.hitScale
    private val catHitHalfW get() = catSize * 0.4f * hitScale

    private companion object {
        /** Run cycle wraps here so the phase never grows large enough to lose precision. */
        const val TWO_PI = (2.0 * Math.PI).toFloat()
    }

    init {
        audio.enabled = soundOn
        audio.musicOn = musicOn
    }

    fun setScreen(w: Int, h: Int, density: Float, insetL: Float, insetR: Float) {
        W = w.toFloat(); H = h.toFloat(); dp = density
        hud.layout(W, H, dp, insetL, insetR)
        world.W = W; world.H = H; world.catSize = catSize
    }

    // ------------------------------------------------------------------ update

    fun update(dt: Float) {
        time += dt
        if (lockedT > 0f) lockedT -= dt
        if (resetMsgT > 0f) resetMsgT -= dt
        blinkT -= dt
        if (blinkT < -0.12f) blinkT = 2f + (time * 7.13f % 3f)
        when (state) {
            State.TITLE, State.DRESSUP -> {
                idleScroll += dt * W * 0.18f
                if (state == State.TITLE) {
                    pose.set(Pose.RUN, eyesNow()); pose.phase = (pose.phase + dt * 11f) % TWO_PI
                } else {
                    pose.set(Pose.STAND, eyesNow())
                }
                pose.t = time
                if (happy > 0f) happy -= dt
            }
            State.PLAYING -> updateRun(dt)
            State.ENDING -> updateEnding(dt)
            State.RESULTS -> {
                resultsT += dt
                pose.set(if (napped) Pose.SLEEP else Pose.SIT, Pose.EYES_CLOSED); pose.t = time
            }
            State.PAUSED -> {}
        }
    }

    private fun eyesNow(): Int = when {
        dizzy > 0f -> Pose.EYES_DIZZY
        happy > 0f -> Pose.EYES_HAPPY
        blinkT < 0f -> Pose.EYES_BLINK
        else -> Pose.EYES_OPEN
    }

    private fun baseSpeed(): Float {
        val f = min(1f, runTime / Cfg.RAMP_TIME)
        return (diff.startSpeed + (diff.maxSpeed - diff.startSpeed) * f) * W
    }

    private fun updateRun(dt: Float) {
        runTime += dt
        world.tick(dt)
        val base = baseSpeed()
        var target = base
        if (slow > 0f) {
            target *= lerp(1f, Cfg.BUMP_SLOW, slow / 0.6f)
            slow -= dt
        }
        if (!diff.canLose) {
            val rem = goalCam - camX
            val brake = W * 0.6f
            if (rem < brake) target = min(target, max(W * 0.03f, base * sqrt(max(0f, rem) / brake)))
        }
        speed = target
        camX += speed * dt
        if (!diff.canLose && camX >= goalCam) {
            camX = goalCam
            startNap()
            return
        }

        physics(dt)

        // timers
        if (invuln > 0f) invuln -= dt
        if (dizzy > 0f) dizzy -= dt
        if (happy > 0f) happy -= dt
        if (hurtFlash > 0f) hurtFlash -= dt
        if (streakT > 0f) streakT -= dt else streak = 0
        if (power != 0) {
            powerT -= dt
            if (powerT <= 0f) power = 0
        }

        // pose
        val eyes = eyesNow()
        if (onGround) {
            pose.set(Pose.RUN, eyes)
            pose.phase = (pose.phase + dt * speed / (catSize * 0.28f)) % TWO_PI
            pose.sx = 1f + 0.16f * squash
            pose.sy = 1f - 0.16f * squash
        } else {
            pose.set(Pose.JUMP, eyes)
            if (vy > 0f) { pose.sx = 0.94f; pose.sy = 1.08f }
        }
        if (dizzy > 0f) pose.tilt = sin(time * 24f) * 9f * (dizzy / Cfg.DIZZY)
        pose.t = time
        if (squash > 0f) squash = max(0f, squash - dt * 5f)

        // spawn, collide, collect
        world.spawn(camX + W, metres, base, diff, catHitHalfW * 2f, hearts, goalCam + catScreenX)
        collide()
        collect(dt)
        for (o in world.obstacles) if (o.awake > 0f) o.awake -= dt
        particles.update(dt, 0f)
        world.cull(camX - W * 0.2f)
    }

    private fun physics(dt: Float) {
        if (buffer > 0f) {
            buffer -= dt
            if (onGround) { buffer = 0f; jump() }
        }
        if (onGround) return
        holdT += dt
        var g = Cfg.G * H
        if (holding && holdT < Cfg.HOLD_MAX && vy > 0f) g *= Cfg.HOLD_G
        vy -= g * dt
        catY += vy * dt
        if (catY <= 0f) {
            catY = 0f; vy = 0f; onGround = true; squash = 1f
            audio.play(Sfx.LAND, 0.5f)
            particles.burst(camX + catScreenX, groundY - 4f * dp, 5, alpha(glow(), 160), 120f * dp, 3f * dp)
        }
    }

    private fun jump() {
        vy = Cfg.JUMP_V * H * (if (power == Thing.SUPER) Cfg.SUPER_JUMP else 1f)
        onGround = false
        holdT = 0f
        squash = 0f
        audio.play(Sfx.JUMP, 0.7f, if (power == Thing.SUPER) 1.25f else 1f)
        if (power == Thing.SUPER) {
            particles.burst(camX + catScreenX, groundY - 6f * dp, 12, Pal.GOLD, 260f * dp, 4f * dp, 1)
        }
    }

    fun glow(): Int = Looks.glow(colour, time)

    private fun collide() {
        if (invuln > 0f) return
        val cx = camX + catScreenX + catSize * 0.06f
        val hs = hitScale
        for (o in world.obstacles) {
            val halfW = o.w * hs / 2f
            val top = max(o.h * hs, 0.02f * H)
            if (abs(o.x - cx) < halfW + catHitHalfW && catY < top) {
                bump(o)
                return
            }
        }
    }

    private fun bump(o: Thing) {
        if (o.kind == Thing.DOG) { o.awake = 1.4f; audio.play(Sfx.WOOF, 0.6f) }
        val px = camX + catScreenX
        val py = groundY - catY - catSize * 0.5f
        if (power == Thing.SHIELD) {
            power = 0
            invuln = 1f
            audio.play(Sfx.POP)
            particles.burst(px, py, 20, Pal.CYAN, 380f * dp, 4f * dp)
            return
        }
        invuln = Cfg.INVULN
        dizzy = Cfg.DIZZY
        slow = 0.6f
        hurtFlash = 0.3f
        streak = 0
        audio.play(Sfx.BUMP)
        particles.burst(px, py, 8, Pal.GOLD, 220f * dp, 5f * dp, 1)
        if (diff.canLose) {
            hearts--
            audio.play(Sfx.HEART_LOST, 0.7f)
            if (hearts <= 0) startSleepy()
        }
    }

    private fun collect(dt: Float) {
        val cx = camX + catScreenX + catSize * 0.06f
        val cy = catY + catSize * 0.35f
        val magnet = (if (power == Thing.MAGNET) Cfg.MAGNET_POWER_W else Cfg.MAGNET_W) * W
        val reach = catSize * 0.45f
        for (t in world.treats) {
            if (t.hit) continue
            t.t += dt
            val dx = cx - t.x
            val dy = cy - t.y
            val d = sqrt(dx * dx + dy * dy)
            val isFish = t.kind == Thing.FISH || t.kind == Thing.GOLD_FISH
            if (isFish && d < magnet) {
                val k = min(1f, dt * (if (power == Thing.MAGNET) 7f else 10f))
                t.x += dx * k; t.y += dy * k
            }
            if (d < reach) {
                t.hit = true
                gotTreat(t)
            }
        }
    }

    private fun gotTreat(t: Thing) {
        val sx = t.x
        val sy = groundY - t.y
        happy = 0.35f
        when (t.kind) {
            Thing.FISH -> {
                fish += 1
                streak = min(streak + 1, 12); streakT = 0.8f
                audio.play(Sfx.FISH, 0.6f, 1f + streak * 0.05f)
                particles.burst(sx, sy, 6, Pal.FISH, 200f * dp, 3f * dp)
            }
            Thing.GOLD_FISH -> {
                fish += 5
                audio.play(Sfx.GOLD)
                particles.burst(sx, sy, 16, Pal.GOLD, 300f * dp, 4f * dp, 1)
            }
            Thing.HEART -> {
                hearts = min(diff.hearts, hearts + 1)
                audio.play(Sfx.HEART_GET)
                particles.burst(sx, sy, 10, Pal.HEART, 240f * dp, 6f * dp, 2)
            }
            else -> {
                power = t.kind
                powerMax = if (t.kind == Thing.SHIELD) Cfg.SHIELD_TIME else Cfg.POWER_TIME
                powerT = powerMax
                audio.play(Sfx.POWER)
                particles.burst(sx, sy, 16, Pal.CYAN, 300f * dp, 4f * dp, 1)
            }
        }
    }

    // ------------------------------------------------------------------ run start / end

    private fun startRun() {
        camX = 0f; speed = 0f; runTime = 0f
        catY = 0f; vy = 0f; onGround = true; holding = false; jumpId = -1; buffer = 0f
        invuln = 0f; dizzy = 0f; slow = 0f; squash = 0f; happy = 0f; hurtFlash = 0f
        hearts = diff.hearts; fish = 0; streak = 0; power = 0; powerT = 0f
        committedFish = 0; newBest = false; unlockedHat = -1; napped = false
        world.W = W; world.H = H; world.catSize = catSize
        world.reset(catScreenX, diff)
        particles.clear()
        state = State.PLAYING
        audio.play(Sfx.MEW, 0.8f)
    }

    private fun startNap() {
        state = State.ENDING
        napped = true
        endT = 0f
        holding = false
        hopFrom = catY
        speed = 0f
        audio.play(Sfx.LULLABY)
    }

    private fun startSleepy() {
        state = State.ENDING
        napped = false
        endT = 0f
        holding = false
        audio.play(Sfx.MEW, 0.8f, 0.8f)
    }

    /** Height the cat lies at on the nap bed. */
    val bedTop get() = (world.bed?.h ?: 0f) * 0.55f

    private fun updateEnding(dt: Float) {
        endT += dt
        pose.t = time
        particles.update(dt, 0f)
        if (napped) {
            val hop = 0.5f
            if (endT < hop) {
                val f = endT / hop
                catY = lerp(hopFrom, bedTop, f) + sin(f * Math.PI.toFloat()) * 0.1f * H
                pose.set(Pose.JUMP, Pose.EYES_HAPPY)
            } else {
                catY = bedTop
                pose.set(Pose.SLEEP, Pose.EYES_CLOSED)
            }
            if (endT > 4.2f) finishRun()
        } else {
            speed *= max(0f, 1f - dt * 3f)
            camX += speed * dt
            if (!onGround) physics(dt)
            when {
                endT < 0.5f -> { pose.set(Pose.RUN, Pose.EYES_DIZZY); pose.tilt = sin(time * 24f) * 8f }
                endT < 1.7f -> pose.set(Pose.SIT, if (endT > 0.8f) Pose.EYES_YAWN else Pose.EYES_BLINK)
                else -> pose.set(Pose.SIT, Pose.EYES_CLOSED)
            }
            if (endT > 2.8f) finishRun()
        }
    }

    private fun finishRun() {
        lastMetres = metres.toInt()
        lastFish = fish
        lastScore = lastMetres + 5 * fish
        commitProgress()
        state = State.RESULTS
        resultsT = 0f
        if (unlockedHat >= 0) audio.play(Sfx.UNLOCK)
    }

    /** Adds this run's fish to the lifetime total and saves the best score. Safe to call more than once. */
    private fun commitProgress() {
        val before = fishTotal
        fishTotal += fish - committedFish
        committedFish = fish
        for (i in 0 until Hats.COUNT) {
            val c = Hats.COSTS[i]
            if (c in (before + 1)..fishTotal) unlockedHat = i
        }
        val score = metres.toInt() + 5 * fish
        val e = prefs.edit().putInt("fish_total", fishTotal)
        if (score > best()) {
            newBest = true
            e.putInt("best_$difficulty", score)
        }
        e.apply()
    }

    // ------------------------------------------------------------------ input

    fun pointerDown(id: Int, x: Float, y: Float) {
        when (state) {
            State.TITLE -> titleTap(x, y)
            State.PLAYING -> {
                if (hud.inPause(x, y)) { pauseGame(); return }
                jumpId = id
                holding = true
                if (onGround) jump() else buffer = Cfg.JUMP_BUFFER
            }
            State.PAUSED -> when (hud.hit(hud.pauseBtns, x, y)) {
                Hud.B_RESUME -> { click(); state = State.PLAYING }
                Hud.B_RESTART -> { click(); commitProgress(); startRun() }
                Hud.B_HOME -> { click(); commitProgress(); state = State.TITLE }
                Hud.B_SOUND -> toggleSound()
                Hud.B_MUSIC -> toggleMusic()
            }
            State.RESULTS -> if (resultsT > 0.8f) when (hud.hit(hud.resultBtns, x, y)) {
                Hud.B_AGAIN -> { click(); startRun() }
                Hud.B_HOME -> { click(); state = State.TITLE }
            }
            State.DRESSUP -> dressTap(x, y)
            State.ENDING -> {}
        }
    }

    fun pointerUp(id: Int) {
        if (id == jumpId) { holding = false; jumpId = -1 }
    }

    fun cancelPointers() { holding = false; jumpId = -1 }

    private val titleBtns get() = arrayOf(hud.games, hud.sound, hud.music, hud.diffs[0], hud.diffs[1], hud.diffs[2], hud.play, hud.dress)

    private fun titleTap(x: Float, y: Float) {
        if (confirmReset) {
            // only the two box buttons work while it's open
            when (hud.hit(hud.confirmBtns, x, y)) {
                Hud.B_KEEP -> { click(); confirmReset = false }
                Hud.B_DO_RESET -> resetProgress()
            }
            return
        }
        if (hud.hit(arrayOf(hud.reset), x, y) == Hud.B_RESET) {
            click(); confirmReset = true; resetMsgT = 0f
            return
        }
        when (val b = hud.hit(titleBtns, x, y)) {
            Hud.B_GAMES -> { click(); onExit?.invoke() }
            Hud.B_SOUND -> toggleSound()
            Hud.B_MUSIC -> toggleMusic()
            Hud.B_PLAY -> startRun()
            Hud.B_DRESS -> { click(); state = State.DRESSUP; lockedT = 0f }
            in Hud.B_DIFF0..Hud.B_DIFF0 + 2 -> {
                click()
                difficulty = b - Hud.B_DIFF0
                prefs.edit().putInt("difficulty", difficulty).apply()
            }
        }
    }

    /**
     * Wipes progress: best scores and lifetime fish (so earned hats lock again). Keeps settings and looks:
     * sound, music, difficulty and colour. An earned hat comes off, since it's locked again.
     */
    private fun resetProgress() {
        fishTotal = 0
        if (!Hats.unlocked(hat, fishTotal)) hat = 0
        val e = prefs.edit().putInt("fish_total", 0).putInt("hat", hat)
        for (d in Difficulty.LEVELS.indices) e.remove("best_$d")
        e.apply()
        confirmReset = false
        resetMsgT = 2.5f
        audio.play(Sfx.POP)
    }

    private fun dressTap(x: Float, y: Float) {
        if (hud.hit(arrayOf(hud.done), x, y) == Hud.B_DONE) { click(); state = State.TITLE; return }
        when (hud.hit(hud.tabs, x, y)) {
            Hud.B_TAB_COLOURS -> { click(); dressTab = 0; return }
            Hud.B_TAB_HATS -> { click(); dressTab = 1; return }
        }
        val s = hud.hit(hud.swatches, x, y)
        if (s < 0) return
        val i = s - Hud.B_SWATCH0
        if (dressTab == 0) {
            colour = i
            prefs.edit().putInt("colour", colour).apply()
            happy = 0.6f
            audio.play(Sfx.FISH, 0.6f, 1.2f)
        } else if (Hats.unlocked(i, fishTotal)) {
            hat = i
            prefs.edit().putInt("hat", hat).apply()
            happy = 0.6f
            audio.play(Sfx.FISH, 0.6f, 1.2f)
        } else {
            lockedIdx = i; lockedT = 2f
            audio.play(Sfx.BUMP, 0.5f)
        }
    }

    private fun click() = audio.play(Sfx.CLICK, 0.6f)

    private fun toggleSound() {
        soundOn = !soundOn
        audio.enabled = soundOn
        click()
        prefs.edit().putBoolean("sound", soundOn).apply()
    }

    private fun toggleMusic() {
        musicOn = !musicOn
        audio.musicOn = musicOn
        click()
        prefs.edit().putBoolean("music", musicOn).apply()
    }

    private fun pauseGame() {
        holding = false; jumpId = -1
        state = State.PAUSED
        click()
    }

    /** Returns true if handled (otherwise the Activity closes). */
    fun onBack(): Boolean {
        when (state) {
            State.TITLE -> {
                if (!confirmReset) return false
                confirmReset = false
            }
            State.PLAYING -> pauseGame()
            State.PAUSED -> state = State.PLAYING
            State.DRESSUP, State.RESULTS -> state = State.TITLE
            State.ENDING -> {}
        }
        return true
    }

    fun onAppPause() {
        if (state == State.PLAYING) pauseGame()
        if (state == State.PAUSED || state == State.ENDING) commitProgress()
    }
}

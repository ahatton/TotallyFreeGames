package com.totallyfreegames.neonracers

import android.content.SharedPreferences
import java.util.Random
import kotlin.math.min

/**
 * The game's state machine, progress (coins, stars, garage) and all input. The game loop and the
 * UI thread both call it inside `synchronized(game)`.
 */
class Game(private val prefs: SharedPreferences, private val audio: Audio) : RaceEvents {
    enum class State { TITLE, MAP, GARAGE, RACE, PAUSED, RESULTS }

    var state = State.TITLE; private set
    var W = 1f; private set
    var H = 1f; private set
    var dp = 1f; private set
    val hud = Hud()
    var time = 0f; private set
    var onExit: (() -> Unit)? = null
    var confirmReset = false; private set

    // ---- saved progress
    var coins = 0; private set
    private val bestTime = FloatArray(Worlds.TOTAL_RACES)
    private val bestStars = IntArray(Worlds.TOTAL_RACES)
    private var owned = 1
    private val levels = IntArray(Vehicles.COUNT * 3)
    private val paints = IntArray(Vehicles.COUNT) { Vehicles.ALL[it].paint }
    var vehicle = 0; private set
    var driver = 0; private set
    var helper = true; private set
    var soundOn = true; private set
    var musicOn = true; private set

    // ---- screens
    var selWorld = 0; private set
    var garageView = 0; private set
    private var garageFrom = State.TITLE
    /** Seconds since a "not enough coins" / "locked" nudge, for a little shake. */
    var nudgeT = 9f; private set
    var nudgeId = -1; private set

    // ---- racing
    var race: Race? = null; private set
    var demo: Race? = null; private set
    var raceIdx = 0; private set
    val targets = FloatArray(2)
    var lean = 0f; private set
    var goT = 9f; private set
    var hornT = 9f; private set
    var turboFlashT = 9f; private set
    val confetti = ArrayList<Particle>()
    private val rng = Random()
    private val roles = HashMap<Int, Int>()

    // ---- results
    var resT = 0f; private set
    var resStars = 0; private set
    var resCoins = 0; private set
    var resNewBest = false; private set
    var resRoadStars = 0; private set
    var resMsg = ""; private set
    var resTime = 0f; private set
    private var prevTotalStars = 0

    private val events = this
    private var honkLater = -1f

    // ------------------------------------------------------------ progress

    private fun load() {
        coins = prefs.getInt("coins", 0)
        for (i in 0 until Worlds.TOTAL_RACES) {
            bestTime[i] = prefs.getFloat("best_t_$i", 0f)
            bestStars[i] = prefs.getInt("best_s_$i", 0)
        }
        owned = prefs.getInt("owned", 1) or 1
        for (i in levels.indices) levels[i] = prefs.getInt("lvl_$i", 0)
        for (i in paints.indices) paints[i] = prefs.getInt("paint_$i", Vehicles.ALL[i].paint)
        vehicle = prefs.getInt("vehicle", 0).coerceIn(0, Vehicles.COUNT - 1)
        if (!owns(vehicle)) vehicle = 0
        driver = prefs.getInt("driver", 0).coerceIn(0, Drivers.COUNT - 1)
        helper = prefs.getBoolean("helper", true)
        soundOn = prefs.getBoolean("sound", true)
        musicOn = prefs.getBoolean("music", true)
        audio.enabled = soundOn
        audio.musicOn = musicOn
    }

    private fun save() {
        val e = prefs.edit()
        e.putInt("coins", coins)
        for (i in 0 until Worlds.TOTAL_RACES) { e.putFloat("best_t_$i", bestTime[i]); e.putInt("best_s_$i", bestStars[i]) }
        e.putInt("owned", owned)
        for (i in levels.indices) e.putInt("lvl_$i", levels[i])
        for (i in paints.indices) e.putInt("paint_$i", paints[i])
        e.putInt("vehicle", vehicle); e.putInt("driver", driver)
        e.putBoolean("helper", helper); e.putBoolean("sound", soundOn); e.putBoolean("music", musicOn)
        e.apply()
    }

    fun owns(v: Int) = (owned and (1 shl v)) != 0
    fun level(v: Int, stat: Int) = levels[v * 3 + stat]
    fun paintOf(v: Int) = paints[v]
    fun stat(v: Int, s: Int): Int {
        val d = Vehicles.ALL[v]
        val base = when (s) { 0 -> d.speed; 1 -> d.turbo; else -> d.grip }
        return base + level(v, s)
    }
    fun bestTimeOf(i: Int) = bestTime[i]
    fun bestStarsOf(i: Int) = bestStars[i]
    fun totalStars(): Int = bestStars.sum()
    fun worldOpen(w: Int) = totalStars() >= Worlds.ALL[w].starsToOpen
    fun glow(v: Int = vehicle): Int = Paints.glow(paints[v], time)

    private fun resetProgress() {
        coins = 0
        bestTime.fill(0f); bestStars.fill(0)
        owned = 1
        levels.fill(0)
        vehicle = 0
        selWorld = 0
        garageView = 0
        save()
        newDemo()
    }

    // ------------------------------------------------------------ screen + loop

    fun setScreen(w: Int, h: Int, density: Float, insetL: Float, insetR: Float) {
        W = w.toFloat(); H = h.toFloat(); dp = density
        hud.layout(W, H, dp, insetL, insetR)
        if (state == State.RESULTS) hud.layoutResults(nextRaceIdx() >= 0)
    }

    private fun newDemo() {
        demo = Race(Track(Worlds.CITY, 1), vehicle, stat(vehicle, 0), 2, 9, true, quiet)
    }

    fun update(dt: Float) {
        time += dt
        nudgeT += dt
        hornT += dt
        turboFlashT += dt
        goT += dt
        if (honkLater > 0f) { honkLater -= dt; if (honkLater <= 0f) honk(garageView) }
        when (state) {
            State.TITLE, State.MAP, State.GARAGE -> {
                val d = demo ?: return
                d.update(dt)
                if (d.progress >= 0.98f || d.phase == Race.Phase.FINISHED) newDemo()
                lean += (0f - lean) * min(1f, dt * 6f)
            }
            State.RACE -> {
                val r = race ?: return
                r.steer = steerNow()
                r.update(dt)
                lean += (r.steer - lean) * min(1f, dt * 8f)
                audio.engine(r.speedPct, if (r.phase == Race.Phase.COUNTDOWN) 0.25f else 0.4f)
                if (r.phase == Race.Phase.FINISHED && r.finishedFor > Cfg.FINISH_ROLL) showResults()
            }
            State.RESULTS -> {
                resT += dt
                val r = race
                if (r != null && r.finishedFor < 20f) r.update(dt)
                lean += (0f - lean) * min(1f, dt * 6f)
            }
            State.PAUSED -> {}
        }
        if (state != State.PAUSED) updateConfetti(dt)
    }

    private fun steerNow(): Int {
        var l = false; var rr = false
        for (v in roles.values) { if (v == -1) l = true; if (v == 1) rr = true }
        return (if (rr) 1 else 0) - (if (l) 1 else 0)
    }

    private fun updateConfetti(dt: Float) {
        val it = confetti.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life += dt
            if (p.life > p.max) { it.remove(); continue }
            p.vy += (if (p.kind == 1) 2.2f * H else if (p.kind == 2) 0f else 500f * dp) * dt
            p.vx *= if (p.kind == 2) 0.9f else 0.99f
            p.x += p.vx * dt; p.y += p.vy * dt
            p.spin += dt * 8f
        }
    }

    private fun burst(n: Int) {
        val cols = intArrayOf(Pal.PINK, Pal.CYAN, Pal.GOLD, Pal.MINT, Pal.LILAC, Pal.ORANGE)
        for (i in 0 until n) {
            val p = Particle()
            p.x = rng.nextFloat() * W
            p.y = -rng.nextFloat() * H * 0.2f
            p.vx = (rng.nextFloat() - 0.5f) * 200f * dp
            p.vy = rng.nextFloat() * 120f * dp
            p.max = 2.5f + rng.nextFloat() * 1.5f
            p.color = cols[rng.nextInt(cols.size)]
            p.size = (4f + rng.nextFloat() * 5f) * dp
            p.spin = rng.nextFloat() * 6f
            confetti.add(p)
        }
    }

    // ------------------------------------------------------------ racing

    private fun startRace(idx: Int) {
        raceIdx = idx
        val world = idx / Worlds.RACES
        val tr = Track(world, idx % Worlds.RACES)
        Track.targets(tr, targets)
        race = Race(tr, vehicle, stat(vehicle, 0), stat(vehicle, 1), stat(vehicle, 2), helper, events)
        roles.clear()
        confetti.clear()
        lean = 0f
        goT = 9f
        state = State.RACE
        audio.engineOff()
    }

    private fun showResults() {
        val r = race ?: return
        state = State.RESULTS
        resT = 0f
        hud.layoutResults(nextRaceIdx() >= 0)
        audio.engineOff()
        val t = r.time
        resTime = t
        resStars = 1 + (if (t <= targets[0]) 1 else 0) + (if (t <= targets[1]) 1 else 0)
        resRoadStars = r.stars
        resCoins = Coins.FINISH + Coins.PER_MEDAL * resStars + Coins.PER_STAR * r.stars
        prevTotalStars = totalStars()
        val coinsBefore = coins
        val old = bestTime[raceIdx]
        resNewBest = old > 0f && t < old - 0.05f
        if (old <= 0f || t < old) bestTime[raceIdx] = t
        if (resStars > bestStars[raceIdx]) bestStars[raceIdx] = resStars
        coins += resCoins
        // a celebration when something just became possible
        resMsg = ""
        for (w in 1 until Worlds.COUNT) {
            val need = Worlds.ALL[w].starsToOpen
            if (prevTotalStars < need && totalStars() >= need) resMsg = "New world open: ${Worlds.ALL[w].name}!"
        }
        if (resMsg.isEmpty()) {
            for (v in 0 until Vehicles.COUNT) {
                val cost = Vehicles.ALL[v].cost
                if (!owns(v) && coinsBefore < cost && coins >= cost) { resMsg = "You can buy the ${Vehicles.ALL[v].name}!"; break }
            }
        }
        save()
        hud.layoutResults(nextRaceIdx() >= 0)
        if (resMsg.isNotEmpty()) audio.play(Sfx.UNLOCK)
    }

    fun nextRaceIdx(): Int {
        val n = raceIdx + 1
        if (n >= Worlds.TOTAL_RACES) return -1
        return if (worldOpen(n / Worlds.RACES)) n else -1
    }

    // ---- race events (sounds)
    override fun onBeep(go: Boolean) {
        if (go) { audio.play(Sfx.GO); goT = 0f } else audio.play(Sfx.BEEP)
    }
    override fun onStar(streak: Int) {
        audio.play(Sfx.STAR, 0.7f, 1f + min(streak, 8) * 0.05f)
        for (i in 0 until 7) {
            val p = Particle()
            p.kind = 2
            p.x = W / 2f + (rng.nextFloat() - 0.5f) * W * 0.12f
            p.y = H * 0.62f
            val a = rng.nextFloat() * 6.283f
            val s = (150f + rng.nextFloat() * 250f) * dp
            p.vx = kotlin.math.cos(a) * s; p.vy = kotlin.math.sin(a) * s - 200f * dp
            p.max = 0.55f
            p.size = (10f + rng.nextFloat() * 10f) * dp
            p.color = Pal.GOLD
            confetti.add(p)
        }
    }
    override fun onCone(dir: Float) {
        audio.play(Sfx.BOING, 0.8f)
        // the cone tumbles off the road, away from the car
        val p = Particle()
        p.kind = 1
        p.x = W / 2f + dir * W * 0.06f; p.y = H * 0.82f
        p.vx = dir * W * (0.45f + rng.nextFloat() * 0.25f)
        p.vy = -H * (1.1f + rng.nextFloat() * 0.3f)
        p.max = 1.1f
        p.size = H * 0.16f / 260f // pixels per world unit for Road.cone
        p.spin = 0f
        p.color = dir.toInt()
        confetti.add(p)
    }
    override fun onPad() = audio.play(Sfx.PAD, 0.8f)
    override fun onRamp() = audio.play(Sfx.WHEE, 0.8f)
    override fun onLand() = audio.play(Sfx.LAND, 0.7f)
    override fun onTurbo() = audio.play(Sfx.TURBO, 0.9f)
    override fun onTurboReady() { audio.play(Sfx.READY, 0.7f); turboFlashT = 0f }
    override fun onBumpy() = audio.play(Sfx.BUMPY, 0.4f)
    override fun onFinish() { audio.play(Sfx.FANFARE); burst(90) }

    /** The title-screen demo makes no sound. */
    private val quiet = object : RaceEvents {
        override fun onBeep(go: Boolean) {}
        override fun onStar(streak: Int) {}
        override fun onCone(dir: Float) {}
        override fun onPad() {}
        override fun onRamp() {}
        override fun onLand() {}
        override fun onTurbo() {}
        override fun onTurboReady() {}
        override fun onBumpy() {}
        override fun onFinish() {}
    }

    // ------------------------------------------------------------ input

    fun pointerDown(id: Int, x: Float, y: Float) {
        if (confirmReset) {
            when (hud.hit(hud.confirmBtns, x, y)) {
                Hud.B_KEEP -> { click(); confirmReset = false }
                Hud.B_DO_RESET -> { click(); resetProgress(); confirmReset = false }
            }
            return
        }
        when (state) {
            State.TITLE -> titleTap(x, y)
            State.MAP -> mapTap(x, y)
            State.GARAGE -> garageTap(x, y)
            State.RACE -> raceDown(id, x, y)
            State.PAUSED -> pauseTap(x, y)
            State.RESULTS -> resultsTap(x, y)
        }
    }

    fun pointerUp(id: Int) { roles.remove(id) }

    fun cancelPointers() { roles.clear() }

    private fun titleTap(x: Float, y: Float) {
        when (hud.hit(arrayOf(hud.games, hud.sound, hud.music, hud.play, hud.garage, hud.reset), x, y)) {
            Hud.B_GAMES -> { click(); onExit?.invoke() }
            Hud.B_SOUND -> toggleSound()
            Hud.B_MUSIC -> toggleMusic()
            Hud.B_PLAY -> { click(); openMap() }
            Hud.B_GARAGE -> { click(); openGarage(State.TITLE) }
            Hud.B_RESET -> { click(); confirmReset = true }
        }
    }

    private fun openMap() {
        state = State.MAP
        if (!worldOpen(selWorld)) selWorld = 0
    }

    private fun openGarage(from: State) {
        garageFrom = from
        garageView = vehicle
        state = State.GARAGE
    }

    private fun mapTap(x: Float, y: Float) {
        val id = hud.hit(arrayOf(hud.mapBack, hud.helper, hud.mapGarage) + hud.worlds + hud.races, x, y)
        when {
            id == Hud.B_BACK -> { click(); state = State.TITLE }
            id == Hud.B_HELPER -> { click(); helper = !helper; save() }
            id == Hud.B_GARAGE -> { click(); openGarage(State.MAP) }
            id in Hud.B_WORLD0 until Hud.B_WORLD0 + Worlds.COUNT -> {
                val w = id - Hud.B_WORLD0
                if (worldOpen(w)) { click(); selWorld = w } else nudge(id)
            }
            id in Hud.B_RACE0 until Hud.B_RACE0 + Worlds.RACES -> {
                click()
                startRace(selWorld * Worlds.RACES + (id - Hud.B_RACE0))
            }
        }
    }

    private fun nudge(id: Int) {
        nudgeId = id; nudgeT = 0f
        audio.play(Sfx.BUMPY, 0.8f)
    }

    private fun garageTap(x: Float, y: Float) {
        val v = garageView
        if (hud.inRect(hud.carArea, x, y, 0f) && hud.hit(arrayOf(hud.prev, hud.next) + hud.drivers, x, y) < 0) {
            honk(v)
            return
        }
        val btns = arrayOf(hud.done, hud.prev, hud.next) + hud.drivers +
            (if (owns(v)) hud.upgrades + hud.swatches else arrayOf(hud.buy))
        val id = hud.hit(btns, x, y)
        when {
            id == Hud.B_BACK -> { click(); state = garageFrom; newDemo() }
            id == Hud.B_PREV -> { click(); view((v + Vehicles.COUNT - 1) % Vehicles.COUNT) }
            id == Hud.B_NEXT -> { click(); view((v + 1) % Vehicles.COUNT) }
            id in Hud.B_DRIVER0 until Hud.B_DRIVER0 + Drivers.COUNT -> { click(); driver = id - Hud.B_DRIVER0; save() }
            id in Hud.B_UP0..Hud.B_UP0 + 2 -> buyUpgrade(v, id - Hud.B_UP0, id)
            id in Hud.B_PAINT0 until Hud.B_PAINT0 + Paints.COUNT -> { click(); paints[v] = id - Hud.B_PAINT0; save() }
            id == Hud.B_BUY -> {
                val cost = Vehicles.ALL[v].cost
                if (coins >= cost) {
                    coins -= cost
                    owned = owned or (1 shl v)
                    vehicle = v
                    save()
                    audio.play(Sfx.UNLOCK)
                    honkLater = 0.6f
                } else nudge(id)
            }
        }
    }

    private fun view(v: Int) {
        garageView = v
        if (owns(v)) { vehicle = v; save() }
    }

    private fun buyUpgrade(v: Int, s: Int, id: Int) {
        val lvl = level(v, s)
        if (lvl >= Coins.MAX_LEVEL) { nudge(id); return }
        val cost = Coins.UPGRADE[lvl]
        if (coins < cost) { nudge(id); return }
        coins -= cost
        levels[v * 3 + s] = lvl + 1
        save()
        audio.play(Sfx.COIN); audio.play(Sfx.READY, 0.6f)
    }

    private fun honk(v: Int) {
        hornT = 0f
        audio.play(Sfx.HORN0 + v, 0.9f)
    }


    private fun raceDown(id: Int, x: Float, y: Float) {
        val r = race ?: return
        if (hud.inRect(hud.pause, x, y, 16f * dp)) { roles[id] = 2; pauseGame(); return }
        if (hud.inRect(hud.turbo, x, y, 6f * dp)) {
            // it sits where a right thumb steers, so it steers right too
            roles[id] = 1
            if (!r.pressTurbo() && r.phase == Race.Phase.RACING) { nudgeId = -2; nudgeT = 0f }
            return
        }
        if (hud.inRect(hud.horn, x, y, 6f * dp)) { roles[id] = 2; honk(vehicle); return }
        roles[id] = if (x < W / 2f) -1 else 1
    }

    private fun pauseTap(x: Float, y: Float) {
        when (hud.hit(hud.pauseBtns, x, y)) {
            Hud.B_RESUME -> { click(); state = State.RACE }
            Hud.B_RESTART -> { click(); startRace(raceIdx) }
            Hud.B_MAP -> { click(); race = null; state = State.MAP; newDemo() }
            Hud.B_SOUND -> toggleSound()
            Hud.B_MUSIC -> toggleMusic()
        }
    }

    private fun resultsTap(x: Float, y: Float) {
        if (resT < 1.2f) return
        val hasNext = nextRaceIdx() >= 0
        val btns = if (hasNext) arrayOf(hud.resNext, hud.resAgain, hud.resGarage, hud.resMap)
        else arrayOf(hud.resAgain, hud.resGarage, hud.resMap)
        when (hud.hit(btns, x, y)) {
            Hud.B_NEXT_RACE -> { click(); val n = nextRaceIdx(); selWorld = n / Worlds.RACES; startRace(n) }
            Hud.B_RESTART -> { click(); startRace(raceIdx) }
            Hud.B_GARAGE -> { click(); race = null; selWorld = raceIdx / Worlds.RACES; openGarage(State.MAP); newDemo() }
            Hud.B_MAP -> { click(); race = null; selWorld = raceIdx / Worlds.RACES; state = State.MAP; newDemo() }
        }
    }

    private fun click() = audio.play(Sfx.CLICK, 0.6f)

    private fun toggleSound() {
        soundOn = !soundOn
        audio.enabled = soundOn
        click()
        save()
    }

    private fun toggleMusic() {
        musicOn = !musicOn
        audio.musicOn = musicOn
        click()
        save()
    }

    private fun pauseGame() {
        if (state != State.RACE) return
        click()
        state = State.PAUSED
        roles.clear()
        audio.engineOff()
    }

    /** Back button. Returns false to let the Activity close (back to the picker). */
    fun onBack(): Boolean {
        if (confirmReset) { confirmReset = false; return true }
        when (state) {
            State.TITLE -> return false
            State.MAP -> state = State.TITLE
            State.GARAGE -> { state = garageFrom; newDemo() }
            State.RACE -> pauseGame()
            State.PAUSED -> state = State.RACE
            State.RESULTS -> { race = null; state = State.MAP; newDemo() }
        }
        return true
    }

    fun onAppPause() {
        if (state == State.RACE) pauseGame()
        audio.engineOff()
        roles.clear()
        save()
    }

    /** The vehicle shown driving on the title/map/garage background. */
    fun demoVehicle() = vehicle

    init {
        load()
        newDemo()
    }

}

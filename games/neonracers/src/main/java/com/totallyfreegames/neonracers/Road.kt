package com.totallyfreegames.neonracers

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Colours for one world's road and ground. */
class RoadLook(
    val ground1: Int, val ground2: Int,
    val road1: Int, val road2: Int,
    val edge1: Int, val edge2: Int,
    val lane: Int,
    val skyTop: Int, val skyBottom: Int,
)

/**
 * Draws the pseudo-3D road, its sky and everything beside and on it. Segments are projected
 * near-to-far, then painted far-to-near so hills hide what's behind them.
 */
class Road {
    val looks = arrayOf(
        RoadLook(0xFF0C1232.toInt(), 0xFF0F173C.toInt(), 0xFF1C1C44.toInt(), 0xFF202050.toInt(),
            0xFFFF5FD2.toInt(), 0xFF3CF0FF.toInt(), 0xCCFFFFFF.toInt(), 0xFF07091E.toInt(), 0xFF3A1460.toInt()),
        RoadLook(0xFF4A2052.toInt(), 0xFF55265E.toInt(), 0xFFB04884.toInt(), 0xFFBA5090.toInt(),
            0xFFFF4F7A.toInt(), 0xFFFFFFFF.toInt(), 0xEEFFFFFF.toInt(), 0xFF3A1250.toInt(), 0xFFFF9AC8.toInt()),
        RoadLook(0xFF5E3428.toInt(), 0xFF6A3C2E.toInt(), 0xFF262640.toInt(), 0xFF2C2C4A.toInt(),
            0xFFFFA43D.toInt(), 0xFFFFE45C.toInt(), 0xDDFFF0C0.toInt(), 0xFF2A0F4A.toInt(), 0xFFFF7A4A.toInt()),
        RoadLook(0xFF06041A.toInt(), 0xFF0A0722.toInt(), 0xFF1A1240.toInt(), 0xFF1E1648.toInt(),
            0xFFB98CFF.toInt(), 0xFF5CFFB0.toInt(), 0xCCFFFFFF.toInt(), 0xFF020210.toInt(), 0xFF2A1060.toInt()),
    )

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flat = Paint()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textAlign = Paint.Align.CENTER
    }
    private val path = Path()
    private val r = RectF()
    private val hsv = FloatArray(3)
    private var skyShader: LinearGradient? = null
    private var skyKey = -1

    // projected segments (index n = 0 nearest)
    private val N = Cfg.DRAW_DIST
    private val x1 = FloatArray(N); private val y1 = FloatArray(N); private val w1 = FloatArray(N)
    private val x2 = FloatArray(N); private val y2 = FloatArray(N); private val w2 = FloatArray(N)
    private val k1 = FloatArray(N)
    private val segI = IntArray(N)
    private val vis = BooleanArray(N)

    // ------------------------------------------------------------------ sky

    fun drawSky(c: Canvas, world: Int, w: Float, h: Float, skyX: Float, t: Float) {
        val lk = looks[world]
        val hz = h * Cfg.HORIZON
        val key = world * 100000 + h.toInt()
        if (skyKey != key) {
            skyShader = LinearGradient(0f, 0f, 0f, hz, lk.skyTop, lk.skyBottom, Shader.TileMode.CLAMP)
            skyKey = key
        }
        flat.shader = skyShader
        c.drawRect(0f, 0f, w, hz + 2f, flat)
        flat.shader = null
        flat.color = lk.ground1
        c.drawRect(0f, hz, w, h, flat)
        when (world) {
            Worlds.CITY -> citySky(c, w, hz, skyX, t)
            Worlds.CANDY -> candySky(c, w, hz, skyX, t)
            Worlds.BEACH -> beachSky(c, w, hz, skyX, t)
            else -> spaceSky(c, w, hz, skyX, t)
        }
    }

    /** Wraps a parallax x so a layer [span] wide repeats. */
    private fun wrap(x: Float, span: Float): Float { val m = x % span; return if (m < 0) m + span else m }

    private fun citySky(c: Canvas, w: Float, hz: Float, sx: Float, t: Float) {
        stars(c, w, hz * 0.7f, sx * 0.2f, 40, 7, t)
        for (layer in 0..1) {
            val span = w * 1.6f
            val off = wrap(-sx * w * (0.35f + layer * 0.35f), span)
            val count = 18
            val bw = span / count
            for (rep in -1..1) for (i in 0 until count) {
                val bx = off + rep * span + i * bw
                if (bx > w || bx + bw < 0) continue
                val bh = hz * (0.12f + hash01(i, 11 + layer) * (0.28f - layer * 0.08f))
                val col = if (layer == 0) 0xFF1A1048.toInt() else 0xFF120C34.toInt()
                flat.color = col
                c.drawRect(bx + bw * 0.06f, hz - bh, bx + bw * 0.94f, hz, flat)
                val neon = if (hash01(i, 3 + layer) > 0.5f) Pal.PINK else Pal.CYAN
                line.color = alpha(neon, if (layer == 0) 120 else 200); line.strokeWidth = 2f
                c.drawLine(bx + bw * 0.06f, hz - bh, bx + bw * 0.94f, hz - bh, line)
                if (layer == 1) {
                    flat.color = alpha(0xFFFFE45C.toInt(), 150)
                    val wsz = bw * 0.1f
                    for (j in 0 until 6) {
                        if (hash01(i * 7 + j, 5) < 0.45f) continue
                        val wx = bx + bw * (0.2f + (j % 3) * 0.25f)
                        val wy = hz - bh + bh * (0.15f + (j / 3) * 0.3f)
                        c.drawRect(wx, wy, wx + wsz, wy + wsz, flat)
                    }
                }
            }
        }
    }

    private fun candySky(c: Canvas, w: Float, hz: Float, sx: Float, t: Float) {
        // clouds
        val span = w * 1.5f
        for (i in 0 until 6) {
            val cx = wrap(i * span / 6f - sx * w * 0.25f + t * 8f, span) - w * 0.25f
            val cy = hz * (0.15f + hash01(i, 21) * 0.4f)
            val s = hz * (0.06f + hash01(i, 22) * 0.05f)
            flat.color = Color.argb(170, 255, 230, 245)
            fill.color = flat.color
            c.drawCircle(cx, cy, s, fill); c.drawCircle(cx + s, cy + s * 0.2f, s * 0.8f, fill)
            c.drawCircle(cx - s, cy + s * 0.25f, s * 0.7f, fill)
        }
        // gumdrop hills
        val hspan = w * 1.4f
        val off = wrap(-sx * w * 0.5f, hspan)
        val cols = intArrayOf(0xFFFF7AC0.toInt(), 0xFF7AE8C8.toInt(), 0xFFFFC46A.toInt(), 0xFFB08CFF.toInt())
        for (rep in -1..1) for (i in 0 until 7) {
            val cx = off + rep * hspan + i * hspan / 7f
            if (cx < -w * 0.3f || cx > w * 1.3f) continue
            val rr = hz * (0.14f + hash01(i, 23) * 0.12f)
            fill.color = mix(cols[i % 4], 0xFF3A1250.toInt(), 0.35f)
            r.set(cx - rr * 1.3f, hz - rr, cx + rr * 1.3f, hz + rr)
            c.drawArc(r, 180f, 180f, true, fill)
        }
    }

    private fun beachSky(c: Canvas, w: Float, hz: Float, sx: Float, t: Float) {
        // striped sunset sun
        val sunX = wrap(w * 0.6f - sx * w * 0.15f, w * 1.6f) - w * 0.3f
        val sr = hz * 0.32f
        fill.color = 0xFFFFC04A.toInt()
        fill.setShadowLayer(sr * 0.4f, 0f, 0f, 0xFFFF8A3A.toInt())
        c.drawCircle(sunX, hz - sr * 0.35f, sr, fill)
        fill.clearShadowLayer()
        flat.color = 0xFFFF7A4A.toInt()
        for (i in 0 until 4) {
            val yy = hz - sr * 0.35f + sr * (0.15f + i * 0.2f)
            c.drawRect(sunX - sr, yy, sunX + sr, yy + sr * (0.04f + i * 0.02f), flat)
        }
        // sea band
        flat.color = 0xFF3A2A7A.toInt()
        c.drawRect(0f, hz - hz * 0.05f, w, hz, flat)
        line.color = Color.argb(140, 255, 200, 140); line.strokeWidth = 2f
        for (i in 0 until 10) {
            val lx = wrap(i * w / 10f + t * 15f - sx * w * 0.3f, w)
            val ly = hz - hz * 0.035f + (i % 3) * hz * 0.012f
            c.drawLine(lx, ly, lx + w * 0.04f, ly, line)
        }
        // far palm silhouettes
        val span = w * 1.5f
        val off = wrap(-sx * w * 0.45f, span)
        for (rep in -1..1) for (i in 0 until 5) {
            val px = off + rep * span + i * span / 5f + hash01(i, 31) * w * 0.1f
            if (px < -w * 0.2f || px > w * 1.2f) continue
            palm(c, px, hz, hz * 0.3f, 0xFF2A0F3A.toInt(), 0xFF2A0F3A.toInt(), t)
        }
    }

    private fun spaceSky(c: Canvas, w: Float, hz: Float, sx: Float, t: Float) {
        // nebula
        for (i in 0 until 3) {
            val nx = wrap(i * w * 0.5f - sx * w * 0.1f, w * 1.5f) - w * 0.25f
            fill.color = alpha(if (i % 2 == 0) 0xFFB98CFF.toInt() else 0xFFFF5FD2.toInt(), 40)
            c.drawCircle(nx, hz * (0.3f + i * 0.15f), hz * 0.35f, fill)
        }
        stars(c, w, hz, sx * 0.3f, 90, 3, t)
        // ringed planet + moon
        val px = wrap(w * 0.75f - sx * w * 0.3f, w * 1.6f) - w * 0.3f
        val pr = hz * 0.2f
        fill.color = 0xFFFF9A5C.toInt(); fill.setShadowLayer(pr * 0.3f, 0f, 0f, 0xFFFF9A5C.toInt())
        c.drawCircle(px, hz * 0.4f, pr, fill); fill.clearShadowLayer()
        line.color = 0xCCFFE45C.toInt(); line.strokeWidth = pr * 0.12f
        r.set(px - pr * 1.8f, hz * 0.4f - pr * 0.35f, px + pr * 1.8f, hz * 0.4f + pr * 0.35f)
        c.drawOval(r, line)
        val mx = wrap(w * 0.2f - sx * w * 0.2f, w * 1.6f) - w * 0.3f
        fill.color = 0xFF9AE8FF.toInt(); c.drawCircle(mx, hz * 0.22f, hz * 0.07f, fill)
    }

    private fun stars(c: Canvas, w: Float, h: Float, sx: Float, count: Int, salt: Int, t: Float) {
        for (i in 0 until count) {
            val x = wrap(hash01(i, salt) * w - sx * w, w)
            val y = hash01(i, salt + 1) * h
            val tw = 0.5f + 0.5f * sin(t * 2f + i)
            fill.color = Color.argb((80 + 150 * tw).toInt(), 255, 255, 255)
            c.drawCircle(x, y, 1.2f + hash01(i, salt + 2) * 2f, fill)
        }
    }

    // ------------------------------------------------------------------ road

    fun drawRoad(c: Canvas, race: Race, w: Float, h: Float, t: Float) {
        val tr = race.track
        val lk = looks[tr.world]
        val pos = race.position
        val baseSeg = (pos / Cfg.SEG).toInt().coerceIn(0, tr.n - 1)
        val basePct = (pos / Cfg.SEG) - floor(pos / Cfg.SEG)
        val camX = race.x * Cfg.ROAD_W
        val camY = race.roadY() + Cfg.CAM_H
        val hw = w / 2f
        val hh = h / 2f
        val hz = h * Cfg.HORIZON
        var x = 0f
        var dx = -(tr.curve[baseSeg] * basePct)
        var count = 0
        for (n in 0 until N) {
            val i = baseSeg + n
            if (i >= tr.n) break
            val z1 = i * Cfg.SEG - pos
            val z2 = z1 + Cfg.SEG
            segI[n] = i
            count = n + 1
            if (z1 <= 1f) { vis[n] = false; x += dx; dx += tr.curve[i]; continue }
            val s1 = Cfg.DEPTH / z1
            val s2 = Cfg.DEPTH / z2
            x1[n] = hw + s1 * (x - camX) * hw
            y1[n] = hz - s1 * (tr.y[i] - camY) * hh
            w1[n] = s1 * Cfg.ROAD_W * hw
            x2[n] = hw + s2 * (x + dx - camX) * hw
            y2[n] = hz - s2 * (tr.y[i + 1] - camY) * hh
            w2[n] = s2 * Cfg.ROAD_W * hw
            k1[n] = s1 * hw
            vis[n] = y2[n] < y1[n]
            x += dx
            dx += tr.curve[i]
        }
        // paint far to near
        for (n in count - 1 downTo 0) {
            val i = segI[n]
            if (vis[n] && y1[n] > 0f) segment(c, tr, lk, n, i, w, t)
            if (z(n, i, pos)) things(c, race, n, i, w, h, t)
        }
    }

    private fun z(n: Int, i: Int, pos: Float) = i * Cfg.SEG - pos > 1f

    private fun quad(c: Canvas, p: Paint, ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float) {
        path.reset(); path.moveTo(ax, ay); path.lineTo(bx, by); path.lineTo(cx, cy); path.lineTo(dx, dy); path.close()
        c.drawPath(path, p)
    }

    private fun segment(c: Canvas, tr: Track, lk: RoadLook, n: Int, i: Int, w: Float, t: Float) {
        val alt = (i / Cfg.RUMBLE) % 2 == 0
        val X1 = x1[n]; val Y1 = y1[n]; val W1 = w1[n]
        val X2 = x2[n]; val Y2 = y2[n]; val W2 = w2[n]
        // ground band
        flat.color = if (alt) lk.ground1 else lk.ground2
        c.drawRect(0f, Y2, w, Y1 + 1f, flat)
        // glow beside the edges
        val g1 = W1 * 0.16f; val g2 = W2 * 0.16f
        val ec = if (tr.world == Worlds.CANDY) (if (alt) lk.edge1 else lk.edge2) else lk.edge1
        val ec2 = if (tr.world == Worlds.CANDY) (if (alt) lk.edge2 else lk.edge1) else lk.edge2
        fill.color = alpha(ec, 60)
        quad(c, fill, X1 - W1 - g1, Y1, X1 - W1, Y1, X2 - W2, Y2, X2 - W2 - g2, Y2)
        fill.color = alpha(ec2, 60)
        quad(c, fill, X1 + W1, Y1, X1 + W1 + g1, Y1, X2 + W2 + g2, Y2, X2 + W2, Y2)
        // road
        fill.color = if (tr.world == Worlds.SPACE) rainbow(i, alt) else if (alt) lk.road1 else lk.road2
        quad(c, fill, X1 - W1, Y1, X1 + W1, Y1, X2 + W2, Y2, X2 - W2, Y2)
        // bright edge strips
        val e1 = W1 * 0.06f; val e2 = W2 * 0.06f
        fill.color = ec
        quad(c, fill, X1 - W1, Y1, X1 - W1 + e1, Y1, X2 - W2 + e2, Y2, X2 - W2, Y2)
        fill.color = ec2
        quad(c, fill, X1 + W1 - e1, Y1, X1 + W1, Y1, X2 + W2, Y2, X2 + W2 - e2, Y2)
        // lane dashes
        if ((i / Cfg.RUMBLE) % 2 == 0) {
            fill.color = lk.lane
            val l1 = W1 * 0.025f; val l2 = W2 * 0.025f
            for (lx in floatArrayOf(-0.3f, 0.3f)) {
                val a = X1 + lx * W1; val b = X2 + lx * W2
                quad(c, fill, a - l1, Y1, a + l1, Y1, b + l2, Y2, b - l2, Y2)
            }
        }
        // start and finish lines: checkerboard
        if (i == Cfg.START_SEG || i == tr.finishSeg) {
            val cols = 10
            for (row in 0 until 2) for (col in 0 until cols) {
                fill.color = if ((row + col) % 2 == 0) Color.WHITE else Color.rgb(20, 20, 30)
                val fa = row / 2f; val fb = (row + 1) / 2f
                val ya = lerp(Y1, Y2, fa); val yb = lerp(Y1, Y2, fb)
                val xa = lerp(X1, X2, fa); val xb = lerp(X1, X2, fb)
                val wa = lerp(W1, W2, fa); val wb = lerp(W1, W2, fb)
                val u0 = -1f + 2f * col / cols; val u1 = -1f + 2f * (col + 1) / cols
                quad(c, fill, xa + u0 * wa, ya, xa + u1 * wa, ya, xb + u1 * wb, yb, xb + u0 * wb, yb)
            }
        }
    }

    private fun rainbow(i: Int, alt: Boolean): Int {
        hsv[0] = (i * 10f) % 360f; hsv[1] = 0.55f; hsv[2] = if (alt) 0.42f else 0.36f
        return Color.HSVToColor(hsv)
    }

    // ------------------------------------------------------------------ things and scenery

    private fun things(c: Canvas, race: Race, n: Int, i: Int, w: Float, h: Float, t: Float) {
        val tr = race.track
        val X = x1[n]; val Y = y1[n]; val W = w1[n]; val k = k1[n]
        if (Y < 0f || k <= 0f) return
        // roadside scenery, both sides
        if (i % 4 == 0) {
            for (side in intArrayOf(-1, 1)) {
                if (hash01(i, 40 + side) < 0.45f) continue
                val dist = 1.65f + hash01(i, 50 + side) * 1.4f
                val sxp = X + side * dist * W
                if (sxp < -w * 0.6f || sxp > w * 1.6f) continue
                scenery(c, tr.world, sxp, Y, k, hash01(i, 60 + side), side, t)
            }
        }
        if (i == tr.finishSeg) finishArch(c, X, Y, W, k, t)
        val list = tr.things[i] ?: return
        for (th in list) {
            if (!race.shows(th)) continue
            val tx = X + th.x * W
            when (th.kind) {
                Thing.STAR -> {
                    val lift = (if (th.air) 380f else 120f) + sin(t * 4f + i) * 30f
                    star(c, tx, Y - lift * k, 110f * k, t + i)
                }
                Thing.CONE -> {
                    var cx = tx; var cy = Y; var rot = 0f
                    if (th.hitT >= 0f) {
                        val f = th.hitT
                        cx += th.flyDir * f * 900f * k
                        cy -= (f * 1100f - f * f * 700f) * k
                        rot = th.flyDir * f * 540f
                    }
                    cone(c, tr.world, cx, cy, k, rot, t)
                }
                Thing.PAD -> if (n + 1 < N) pad(c, n, th.x, th.half, t)
                Thing.RAMP -> if (n + 1 < N) ramp(c, n, th.x, th.half, t)
            }
        }
    }

    fun star(c: Canvas, x: Float, y: Float, size: Float, t: Float) {
        val rr = size * 0.5f
        path.reset()
        val spin = sin(t * 2f) * 0.25f
        for (j in 0 until 10) {
            val a = -Math.PI.toFloat() / 2f + j * Math.PI.toFloat() / 5f + spin
            val rad = if (j % 2 == 0) rr else rr * 0.45f
            val px = x + cos(a) * rad; val py = y + sin(a) * rad
            if (j == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        fill.color = Pal.GOLD
        fill.setShadowLayer(max(2f, rr * 0.6f), 0f, 0f, Pal.GOLD)
        c.drawPath(path, fill)
        fill.clearShadowLayer()
        fill.color = Color.argb(200, 255, 255, 230)
        c.drawCircle(x - rr * 0.12f, y - rr * 0.12f, rr * 0.16f, fill)
    }

    private fun cone(c: Canvas, world: Int, x: Float, y: Float, k: Float, rot: Float, t: Float) {
        c.save()
        c.rotate(rot, x, y - 120f * k)
        when (world) {
            Worlds.BEACH -> { // coconut
                val rr = 120f * k
                fill.color = 0xFF7A4A2A.toInt(); c.drawCircle(x, y - rr, rr, fill)
                fill.color = 0xFF5A3018.toInt()
                c.drawCircle(x - rr * 0.3f, y - rr * 1.2f, rr * 0.15f, fill)
                c.drawCircle(x + rr * 0.3f, y - rr * 1.2f, rr * 0.15f, fill)
                c.drawCircle(x, y - rr * 0.85f, rr * 0.15f, fill)
            }
            Worlds.SPACE -> { // glowing space rock
                val rr = 125f * k
                path.reset()
                for (j in 0 until 7) {
                    val a = j * 0.897f
                    val rad = rr * (0.8f + 0.25f * hash01(j, 77))
                    val px = x + cos(a) * rad; val py = y - rr + sin(a) * rad
                    if (j == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                fill.color = 0xFF7A5AC8.toInt(); fill.setShadowLayer(max(2f, rr * 0.4f), 0f, 0f, 0xFFB98CFF.toInt())
                c.drawPath(path, fill); fill.clearShadowLayer()
                fill.color = 0xFF5A3AA0.toInt(); c.drawCircle(x - rr * 0.25f, y - rr * 1.1f, rr * 0.2f, fill)
            }
            else -> { // traffic cone (candy: pink with sprinkles)
                val ch = 260f * k; val cw = 110f * k
                val body = if (world == Worlds.CANDY) 0xFFFF7AC0.toInt() else 0xFFFF8A2E.toInt()
                fill.color = Color.rgb(40, 30, 60)
                c.drawRect(x - cw * 1.1f, y - ch * 0.1f, x + cw * 1.1f, y, fill)
                path.reset(); path.moveTo(x - cw, y - ch * 0.08f); path.lineTo(x + cw, y - ch * 0.08f)
                path.lineTo(x + cw * 0.2f, y - ch); path.lineTo(x - cw * 0.2f, y - ch); path.close()
                fill.color = body; fill.setShadowLayer(max(2f, cw * 0.4f), 0f, 0f, body)
                c.drawPath(path, fill); fill.clearShadowLayer()
                fill.color = Color.WHITE
                quad(c, fill, x - cw * 0.66f, y - ch * 0.4f, x + cw * 0.66f, y - ch * 0.4f, x + cw * 0.5f, y - ch * 0.55f, x - cw * 0.5f, y - ch * 0.55f)
                if (world == Worlds.CANDY) {
                    val sc = intArrayOf(0xFF5CFFB0.toInt(), 0xFFFFE45C.toInt(), 0xFF6CC0FF.toInt())
                    for (j in 0 until 6) {
                        fill.color = sc[j % 3]
                        c.drawCircle(x + (hash01(j, 9) - 0.5f) * cw * 0.9f, y - ch * (0.15f + hash01(j, 8) * 0.2f), cw * 0.07f, fill)
                    }
                }
            }
        }
        c.restore()
    }

    private fun pad(c: Canvas, n: Int, x: Float, half: Float, t: Float) {
        val m = n + 1
        val ax = x1[n] + (x - half) * w1[n]; val bx = x1[n] + (x + half) * w1[n]
        val cx = x2[m] + (x + half) * w2[m]; val dx = x2[m] + (x - half) * w2[m]
        val ya = y1[n]; val yc = y2[m]
        if (yc >= ya) return
        fill.color = alpha(Pal.CYAN, 110)
        quad(c, fill, ax, ya, bx, ya, cx, yc, dx, yc)
        // three chevrons, lit in turn
        for (j in 0 until 3) {
            val f0 = 0.15f + j * 0.27f; val f1 = f0 + 0.18f
            val on = ((t * 4f).toInt() % 3) == j
            line.color = if (on) Color.WHITE else Pal.CYAN
            line.strokeWidth = max(1.5f, w1[n] * 0.02f)
            val lx = lerp(ax, dx, f0); val rx = lerp(bx, cx, f0); val ly = lerp(ya, yc, f0)
            val tipx = (lerp(ax, dx, f1) + lerp(bx, cx, f1)) / 2f; val tipy = lerp(ya, yc, f1)
            c.drawLine(lx, ly, tipx, tipy, line); c.drawLine(rx, ly, tipx, tipy, line)
        }
    }

    private fun ramp(c: Canvas, n: Int, x: Float, half: Float, t: Float) {
        val m = n + 1
        val k2 = w2[m] / Cfg.ROAD_W
        val lift = 160f * k2
        val ax = x1[n] + (x - half) * w1[n]; val bx = x1[n] + (x + half) * w1[n]
        val cx = x2[m] + (x + half) * w2[m]; val dx = x2[m] + (x - half) * w2[m]
        val ya = y1[n]; val yc = y2[m] - lift
        if (yc >= ya) return
        fill.color = 0xFF5A2AA0.toInt()
        quad(c, fill, ax, ya, bx, ya, cx, yc, dx, yc)
        line.strokeWidth = max(1.5f, w1[n] * 0.025f)
        line.color = Pal.PINK
        c.drawLine(ax, ya, dx, yc, line); c.drawLine(bx, ya, cx, yc, line); c.drawLine(dx, yc, cx, yc, line)
        line.color = alpha(Color.WHITE, 180)
        for (j in 1..3) {
            val f = j / 4f
            c.drawLine(lerp(ax, dx, f), lerp(ya, yc, f), lerp(bx, cx, f), lerp(ya, yc, f), line)
        }
    }

    private fun finishArch(c: Canvas, X: Float, Y: Float, W: Float, k: Float, t: Float) {
        val ph = 1300f * k
        val lx = X - W * 1.15f; val rx = X + W * 1.15f
        line.color = Pal.CYAN; line.strokeWidth = max(2f, 50f * k)
        c.drawLine(lx, Y, lx, Y - ph, line); c.drawLine(rx, Y, rx, Y - ph, line)
        val bh = 260f * k
        fill.color = Color.rgb(30, 14, 60)
        r.set(lx, Y - ph - bh * 0.2f, rx, Y - ph + bh)
        c.drawRect(r, fill)
        line.color = Pal.PINK; line.strokeWidth = max(1.5f, 20f * k)
        c.drawRect(r, line)
        text.textSize = bh * 0.75f
        text.color = Color.WHITE
        text.setShadowLayer(max(1f, bh * 0.2f), 0f, 0f, Pal.PINK)
        c.drawText("FINISH", X, Y - ph + bh * 0.62f, text)
        text.clearShadowLayer()
    }

    private fun scenery(c: Canvas, world: Int, x: Float, y: Float, k: Float, pick: Float, side: Int, t: Float) {
        when (world) {
            Worlds.CITY -> if (pick < 0.6f) building(c, x, y, k, pick, side) else lamp(c, x, y, k, side)
            Worlds.CANDY -> when {
                pick < 0.4f -> lollipop(c, x, y, k, pick, t)
                pick < 0.7f -> gumdrop(c, x, y, k, pick)
                else -> cane(c, x, y, k, side)
            }
            Worlds.BEACH -> when {
                pick < 0.6f -> palm(c, x, y, 1500f * k, 0xFF8A5A3A.toInt(), 0xFF3AD07A.toInt(), t)
                pick < 0.8f -> umbrella(c, x, y, k, pick)
                else -> rock(c, x, y, k)
            }
            else -> when {
                pick < 0.5f -> crystal(c, x, y, k, pick)
                pick < 0.75f -> floatPlanet(c, x, y, k, pick, t)
                else -> rock(c, x, y, k)
            }
        }
    }

    private fun building(c: Canvas, x0: Float, y: Float, k: Float, pick: Float, side: Int) {
        val bw = (700f + pick * 600f) * k; val bh = (1600f + pick * 2600f) * k
        // anchored by its road-side edge so it never covers the road
        val x = x0 + side * (bw / 2f + 300f * k)
        flat.color = 0xFF16123E.toInt()
        c.drawRect(x - bw / 2, y - bh, x + bw / 2, y, flat)
        val neon = if (pick < 0.3f) Pal.PINK else Pal.CYAN
        line.color = neon; line.strokeWidth = max(1.5f, 30f * k)
        c.drawRect(x - bw / 2, y - bh, x + bw / 2, y, line)
        flat.color = alpha(0xFFFFE45C.toInt(), 170)
        val ws = 140f * k
        if (ws < 2f) return
        var wy = y - bh + ws
        var row = 0
        while (wy < y - ws * 2) {
            for (col in 0 until 3) {
                if (hash01(row * 3 + col, (pick * 100).toInt()) < 0.4f) continue
                val wx = x - bw / 2 + bw * (0.18f + col * 0.27f)
                c.drawRect(wx, wy, wx + ws, wy + ws, flat)
            }
            wy += ws * 2.2f; row++
        }
    }

    private fun lamp(c: Canvas, x: Float, y: Float, k: Float, side: Int) {
        val ph = 1100f * k
        line.color = Color.rgb(90, 90, 150); line.strokeWidth = max(1.5f, 40f * k)
        c.drawLine(x, y, x, y - ph, line)
        c.drawLine(x, y - ph, x - side * 250f * k, y - ph, line)
        fill.color = 0xFFFFF0A0.toInt(); fill.setShadowLayer(max(2f, 120f * k), 0f, 0f, 0xFFFFD84A.toInt())
        c.drawCircle(x - side * 250f * k, y - ph + 40f * k, 70f * k, fill)
        fill.clearShadowLayer()
    }

    private fun lollipop(c: Canvas, x: Float, y: Float, k: Float, pick: Float, t: Float) {
        val h = 1000f * k; val rr = 330f * k
        line.color = Color.WHITE; line.strokeWidth = max(1.5f, 50f * k)
        c.drawLine(x, y, x, y - h, line)
        val col = if (pick < 0.2f) 0xFFFF5FD2.toInt() else 0xFF5CFFB0.toInt()
        fill.color = col; c.drawCircle(x, y - h, rr, fill)
        line.color = Color.WHITE; line.strokeWidth = max(1f, 45f * k)
        for (j in 1..3) {
            val sr = rr * j / 3.5f
            r.set(x - sr, y - h - sr, x + sr, y - h + sr)
            c.drawArc(r, t * 40f + j * 60f, 200f, false, line)
        }
    }

    private fun gumdrop(c: Canvas, x: Float, y: Float, k: Float, pick: Float) {
        val gw = 650f * k; val gh = 520f * k
        val col = when ((pick * 10).toInt() % 3) { 0 -> 0xFFFFC46A.toInt(); 1 -> 0xFFB08CFF.toInt(); else -> 0xFF7AE8C8.toInt() }
        fill.color = col
        r.set(x - gw / 2, y - gh * 2, x + gw / 2, y); c.drawArc(r, 180f, 180f, true, fill)
        fill.color = Color.argb(160, 255, 255, 255)
        for (j in 0 until 5) c.drawCircle(x + (hash01(j, 3) - 0.5f) * gw * 0.7f, y - gh * (0.2f + hash01(j, 4) * 0.6f), 22f * k, fill)
    }

    private fun cane(c: Canvas, x: Float, y: Float, k: Float, side: Int) {
        val h = 1100f * k; val rr = 220f * k
        line.strokeWidth = max(2f, 90f * k)
        line.color = Color.WHITE
        c.drawLine(x, y, x, y - h, line)
        r.set(x - side * rr * 2, y - h - rr, x, y - h + rr)
        c.drawArc(r, if (side < 0) 180f else 0f, if (side < 0) 180f else -180f, false, line)
        line.color = 0xFFFF4F7A.toInt(); line.strokeWidth = max(1.5f, 40f * k)
        var yy = y - 60f * k
        while (yy > y - h) { c.drawLine(x - 45f * k, yy, x + 45f * k, yy - 80f * k, line); yy -= 200f * k }
    }

    fun palm(c: Canvas, x: Float, y: Float, h: Float, trunk: Int, leaf: Int, t: Float) {
        line.color = trunk; line.strokeWidth = max(1.5f, h * 0.06f)
        path.reset(); path.moveTo(x, y); path.quadTo(x + h * 0.1f, y - h * 0.5f, x + h * 0.05f, y - h)
        c.drawPath(path, line)
        fill.color = leaf
        val tx = x + h * 0.05f; val ty = y - h
        for (j in 0 until 5) {
            val a = -2.6f + j * 0.55f + sin(t * 1.5f + j) * 0.05f
            c.save(); c.rotate(Math.toDegrees(a.toDouble()).toFloat(), tx, ty)
            r.set(tx, ty - h * 0.06f, tx + h * 0.42f, ty + h * 0.06f)
            c.drawOval(r, fill); c.restore()
        }
    }

    private fun umbrella(c: Canvas, x: Float, y: Float, k: Float, pick: Float) {
        val h = 750f * k; val uw = 800f * k
        line.color = Color.WHITE; line.strokeWidth = max(1.5f, 30f * k)
        c.drawLine(x, y, x, y - h, line)
        val cols = intArrayOf(0xFFFF5FD2.toInt(), 0xFFFFE45C.toInt())
        for (j in 0 until 4) {
            fill.color = cols[j % 2]
            r.set(x - uw / 2, y - h - uw * 0.3f, x + uw / 2, y - h + uw * 0.3f)
            c.drawArc(r, 180f + j * 45f, 45f, true, fill)
        }
    }

    private fun rock(c: Canvas, x: Float, y: Float, k: Float) {
        fill.color = 0xFF3A2A5A.toInt()
        r.set(x - 320f * k, y - 300f * k, x + 320f * k, y + 40f * k); c.drawOval(r, fill)
        fill.color = 0xFF4E3A72.toInt()
        r.set(x - 200f * k, y - 260f * k, x + 60f * k, y - 120f * k); c.drawOval(r, fill)
    }

    private fun crystal(c: Canvas, x: Float, y: Float, k: Float, pick: Float) {
        val col = if (pick < 0.25f) 0xFF5CFFB0.toInt() else 0xFF6CC0FF.toInt()
        fill.color = alpha(col, 220); fill.setShadowLayer(max(2f, 120f * k), 0f, 0f, col)
        for (j in -1..1) {
            val hh = (700f + 300f * (1 - kotlin.math.abs(j))) * k
            val cx = x + j * 160f * k
            path.reset(); path.moveTo(cx - 90f * k, y); path.lineTo(cx + 90f * k, y); path.lineTo(cx, y - hh); path.close()
            c.drawPath(path, fill)
        }
        fill.clearShadowLayer()
    }

    private fun floatPlanet(c: Canvas, x: Float, y: Float, k: Float, pick: Float, t: Float) {
        val rr = 350f * k
        val py = y - 1100f * k + sin(t + pick * 10f) * 80f * k
        val col = if (pick < 0.62f) 0xFFFF7AD9.toInt() else 0xFFFFC46A.toInt()
        fill.color = col; fill.setShadowLayer(max(2f, rr * 0.3f), 0f, 0f, col)
        c.drawCircle(x, py, rr, fill); fill.clearShadowLayer()
        line.color = alpha(Color.WHITE, 180); line.strokeWidth = max(1f, 40f * k)
        r.set(x - rr * 1.6f, py - rr * 0.3f, x + rr * 1.6f, py + rr * 0.3f); c.drawOval(r, line)
        fill.color = Color.argb(70, 0, 0, 0)
        r.set(x - rr, y - 60f * k, x + rr, y + 60f * k); c.drawOval(r, fill)
    }

    /** The screen y of the road under the car. */
    fun carScreenY(h: Float) = h * Cfg.HORIZON + h / 2f * (Cfg.CAM_H / Cfg.PLAYER_Z) * Cfg.DEPTH

    /** Pixels per world unit at the car. */
    fun carScale(w: Float) = Cfg.DEPTH / Cfg.PLAYER_Z * w / 2f
}

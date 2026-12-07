package com.totallyfreegames.neonracers

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.sin

/**
 * The vehicles and their animal drivers, seen from behind, in the "soft glow toy" style:
 * rounded pastel bodies with a glow of the same hue, chunky dark wheels, red tail lights.
 * Everything is drawn in a 100-unit-wide local space with the origin at the bottom centre.
 */
class VehicleArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val r = RectF()

    private val wheel = Color.rgb(34, 30, 70)
    private val rim = Color.rgb(90, 90, 150)
    private val glass = Color.argb(200, 190, 245, 255)
    private val tail = 0xFFFF3E5E.toInt()

    /**
     * Draws a vehicle with its bottom centre at ([cx], [by]) and [w] pixels wide.
     * [lean] -1..1 tilts it into a turn; [squash] > 0 squashes it after a landing.
     */
    fun draw(
        c: Canvas, kind: Int, cx: Float, by: Float, w: Float, paint: Int, driver: Int,
        lean: Float, t: Float, happy: Boolean = false, wave: Boolean = false, turbo: Boolean = false,
        squash: Float = 0f, shadow: Boolean = true,
    ) {
        val k = w / 100f
        c.save()
        c.translate(cx, by)
        c.scale(k, k)
        if (shadow) {
            fill.color = Color.argb(110, 0, 0, 10)
            r.set(-56f, -6f, 56f, 6f); c.drawOval(r, fill)
        }
        c.rotate(lean * 5f)
        c.scale(1f + squash * 0.08f, 1f - squash * 0.12f)
        val bob = sin(t * 13f) * 0.9f
        if (turbo) exhaust(c, kind, t)
        when (kind) {
            Vehicles.BUBBLE -> bubble(c, paint, driver, t, bob, happy, wave)
            Vehicles.SCOOTER -> scooter(c, paint, driver, t, bob, happy, wave)
            Vehicles.VAN -> van(c, paint, driver, t, bob, happy, wave)
            Vehicles.MONSTER -> monster(c, paint, driver, t, bob, happy, wave)
            Vehicles.UNICORN -> unicorn(c, paint, driver, t, bob, happy, wave)
            else -> rocket(c, paint, driver, t, bob, happy, wave, turbo)
        }
        c.restore()
    }

    /** Height of a vehicle (with its driver) as a multiple of its width. */
    fun heightRatio(kind: Int): Float = when (kind) {
        Vehicles.BUBBLE -> 0.85f
        Vehicles.SCOOTER -> 1.25f
        Vehicles.VAN -> 1.4f
        Vehicles.MONSTER -> 1.2f
        Vehicles.UNICORN -> 1.3f
        else -> 0.9f
    }

    // ------------------------------------------------------------ helpers

    private fun body(c: Canvas, color: Int, p: Path) {
        glow.color = color
        glow.setShadowLayer(14f, 0f, 0f, color)
        c.drawPath(p, glow)
        glow.clearShadowLayer()
        // soft highlight along the top
        line.color = Color.argb(120, 255, 255, 255); line.strokeWidth = 2.5f
        c.drawPath(p, line)
    }

    private fun bodyRect(c: Canvas, color: Int, l: Float, t: Float, rr: Float, b: Float, rad: Float) {
        path.reset(); r.set(l, t, rr, b); path.addRoundRect(r, rad, rad, Path.Direction.CW)
        body(c, color, path)
    }

    private fun tyre(c: Canvas, l: Float, t: Float, rr: Float, b: Float) {
        fill.color = wheel
        r.set(l, t, rr, b); c.drawRoundRect(r, 6f, 6f, fill)
        line.color = rim; line.strokeWidth = 2f
        c.drawRoundRect(r, 6f, 6f, line)
        // tread
        line.color = Color.argb(90, 150, 150, 220); line.strokeWidth = 1.5f
        var y = t + 5f
        while (y < b - 3f) { c.drawLine(l + 3f, y, rr - 3f, y, line); y += 6f }
    }

    private fun light(c: Canvas, x: Float, y: Float, rad: Float, color: Int = tail) {
        fill.color = color
        fill.setShadowLayer(rad * 1.6f, 0f, 0f, color)
        c.drawCircle(x, y, rad, fill)
        fill.clearShadowLayer()
        fill.color = Color.argb(200, 255, 230, 235)
        c.drawCircle(x - rad * 0.3f, y - rad * 0.3f, rad * 0.35f, fill)
    }

    private fun darker(col: Int, f: Float = 0.72f) =
        Color.rgb((Color.red(col) * f).toInt(), (Color.green(col) * f).toInt(), (Color.blue(col) * f).toInt())

    private fun exhaust(c: Canvas, kind: Int, t: Float) {
        if (kind == Vehicles.ROCKET) return
        val xs = if (kind == Vehicles.SCOOTER) floatArrayOf(0f) else floatArrayOf(-22f, 22f)
        for (x in xs) for (i in 0 until 3) {
            val f = ((t * 6f + i / 3f) % 1f)
            val y = -12f + f * 26f
            val s = 5f + f * 9f
            fill.color = alpha(mix(0xFFFFE45C.toInt(), 0xFFFF5FD2.toInt(), f), (230 * (1f - f)).toInt())
            c.drawCircle(x + sin(t * 30f + i) * 3f, y, s, fill)
        }
    }

    // ------------------------------------------------------------ vehicles

    private fun bubble(c: Canvas, p: Int, d: Int, t: Float, bob: Float, happy: Boolean, wave: Boolean) {
        tyre(c, -48f, -26f, -28f, 0f); tyre(c, 28f, -26f, 48f, 0f)
        c.translate(0f, bob)
        // dome
        path.reset(); r.set(-31f, -84f, 31f, -24f); path.addArc(r, 180f, 180f); path.close()
        body(c, p, path)
        fill.color = glass; r.set(-23f, -76f, 23f, -34f); c.drawArc(r, 180f, 180f, true, fill)
        head(c, d, 0f, -60f, 13f, t, happy, wave)
        // main body
        path.reset(); r.set(-52f, -50f, 52f, -10f); path.addOval(r, Path.Direction.CW)
        body(c, p, path)
        fill.color = darker(p); r.set(-38f, -20f, 38f, -13f); c.drawRoundRect(r, 4f, 4f, fill)
        light(c, -34f, -32f, 5.5f); light(c, 34f, -32f, 5.5f)
    }

    private fun scooter(c: Canvas, p: Int, d: Int, t: Float, bob: Float, happy: Boolean, wave: Boolean) {
        tyre(c, -10f, -30f, 10f, 0f)
        c.translate(0f, bob)
        // handlebars and mirrors (behind the driver)
        line.color = rim; line.strokeWidth = 4f
        c.drawLine(-38f, -70f, 38f, -70f, line)
        line.strokeWidth = 2.5f
        c.drawLine(-36f, -70f, -40f, -84f, line); c.drawLine(36f, -70f, 40f, -84f, line)
        fill.color = glass; c.drawCircle(-41f, -88f, 5f, fill); c.drawCircle(41f, -88f, 5f, fill)
        fill.color = wheel
        r.set(-44f, -74f, -32f, -66f); c.drawRoundRect(r, 3f, 3f, fill)
        r.set(32f, -74f, 44f, -66f); c.drawRoundRect(r, 3f, 3f, fill)
        // driver's body and head
        val fur = furColor(d)
        fill.color = fur
        r.set(-17f, -80f, 17f, -38f); c.drawRoundRect(r, 14f, 14f, fill)
        head(c, d, 0f, -92f, 16f, t, happy, wave)
        // rear body over the wheel
        path.reset(); r.set(-26f, -52f, 26f, -22f); path.addRoundRect(r, 14f, 14f, Path.Direction.CW)
        body(c, p, path)
        light(c, 0f, -38f, 5.5f)
    }

    private fun van(c: Canvas, p: Int, d: Int, t: Float, bob: Float, happy: Boolean, wave: Boolean) {
        tyre(c, -48f, -24f, -28f, 0f); tyre(c, 28f, -24f, 48f, 0f)
        c.translate(0f, bob)
        // cone on the roof
        path.reset(); path.moveTo(-11f, -112f); path.lineTo(11f, -112f); path.lineTo(0f, -88f); path.close()
        fill.color = 0xFFE0A060.toInt(); c.drawPath(path, fill)
        line.color = 0xFFB07840.toInt(); line.strokeWidth = 1.5f
        c.drawLine(-7f, -106f, 4f, -96f, line); c.drawLine(7f, -106f, -4f, -96f, line)
        fill.color = 0xFFFF9AD6.toInt()
        fill.setShadowLayer(8f, 0f, 0f, 0xFFFF9AD6.toInt())
        c.drawCircle(0f, -118f, 13f, fill); fill.clearShadowLayer()
        fill.color = 0xFFFF3E5E.toInt(); c.drawCircle(3f, -132f, 4f, fill)
        bodyRect(c, p, -50f, -92f, 50f, -12f, 14f)
        // awning stripes
        for (i in 0 until 6) {
            fill.color = if (i % 2 == 0) Color.WHITE else 0xFFFF7AA8.toInt()
            r.set(-50f + i * 16.6f, -92f, -50f + (i + 1) * 16.6f, -84f); c.drawRect(r, fill)
        }
        // rear windows, driver in the left one
        fill.color = glass
        r.set(-40f, -78f, -4f, -54f); c.drawRoundRect(r, 5f, 5f, fill)
        r.set(4f, -78f, 40f, -54f); c.drawRoundRect(r, 5f, 5f, fill)
        c.save(); r.set(-40f, -84f, -4f, -54f); c.clipRect(r)
        head(c, d, -22f, -60f, 12f, t, happy, false)
        c.restore()
        line.color = darker(p, 0.6f); line.strokeWidth = 2f
        c.drawLine(0f, -80f, 0f, -18f, line)
        fill.color = darker(p); r.set(-52f, -22f, 52f, -14f); c.drawRoundRect(r, 4f, 4f, fill)
        light(c, -43f, -36f, 5f); light(c, 43f, -36f, 5f)
        if (wave) paw(c, d, -2f, -78f, 7f, t)
    }

    private fun monster(c: Canvas, p: Int, d: Int, t: Float, bob: Float, happy: Boolean, wave: Boolean) {
        fill.color = wheel; r.set(-30f, -32f, 30f, -24f); c.drawRect(r, fill)
        tyre(c, -58f, -46f, -26f, 0f); tyre(c, 26f, -46f, 58f, 0f)
        c.translate(0f, bob * 1.8f)
        bodyRect(c, p, -30f, -106f, 30f, -70f, 12f)
        fill.color = glass; r.set(-22f, -100f, 22f, -80f); c.drawRoundRect(r, 6f, 6f, fill)
        head(c, d, 0f, -86f, 12f, t, happy, wave)
        // roof lights
        for (i in -1..1) light(c, i * 14f, -110f, 3.5f, 0xFFFFE45C.toInt())
        bodyRect(c, p, -48f, -78f, 48f, -42f, 12f)
        fill.color = darker(p); r.set(-44f, -50f, 44f, -44f); c.drawRoundRect(r, 3f, 3f, fill)
        light(c, -40f, -64f, 5f); light(c, 40f, -64f, 5f)
    }

    private fun unicorn(c: Canvas, p: Int, d: Int, t: Float, bob: Float, happy: Boolean, wave: Boolean) {
        // spoked wheels
        for (sx in floatArrayOf(-38f, 38f)) {
            fill.color = wheel; c.drawCircle(sx, -16f, 16f, fill)
            line.color = 0xFFFFD84A.toInt(); line.strokeWidth = 2.5f
            c.drawCircle(sx, -16f, 13f, line)
            line.strokeWidth = 1.5f
            for (i in 0 until 4) {
                val a = t * 8f + i * 0.785f
                c.drawLine(sx - kotlin.math.cos(a) * 12f, -16f - sin(a) * 12f, sx + kotlin.math.cos(a) * 12f, -16f + sin(a) * 12f, line)
            }
        }
        c.translate(0f, bob)
        // horn at the front (furthest away), then the driver
        path.reset(); path.moveTo(-6f, -92f); path.lineTo(6f, -92f); path.lineTo(1f, -126f); path.close()
        fill.color = 0xFFFFD84A.toInt(); fill.setShadowLayer(8f, 0f, 0f, 0xFFFFD84A.toInt())
        c.drawPath(path, fill); fill.clearShadowLayer()
        line.color = 0xFFC89A20.toInt(); line.strokeWidth = 1.5f
        c.drawLine(-4f, -100f, 4f, -104f, line); c.drawLine(-3f, -110f, 3f, -114f, line)
        head(c, d, 0f, -72f, 14f, t, happy, wave)
        // cart bowl
        path.reset()
        path.moveTo(-50f, -62f); path.lineTo(50f, -62f)
        path.cubicTo(50f, -30f, 34f, -18f, 0f, -18f)
        path.cubicTo(-34f, -18f, -50f, -30f, -50f, -62f); path.close()
        body(c, p, path)
        line.color = 0xFFFFD84A.toInt(); line.strokeWidth = 3f
        c.drawLine(-48f, -60f, 48f, -60f, line)
        // rainbow tail
        val cols = intArrayOf(0xFFFF5F7A.toInt(), 0xFFFFC34A.toInt(), 0xFF6CFFB8.toInt(), 0xFF6CC0FF.toInt(), 0xFFC09CFF.toInt())
        line.strokeWidth = 4f
        for (i in cols.indices) {
            line.color = cols[i]
            path.reset()
            val x0 = -8f + i * 4f
            path.moveTo(x0, -40f)
            path.cubicTo(x0 + sin(t * 6f + i) * 8f, -26f, x0 - sin(t * 6f + i + 1f) * 10f, -12f, x0 + sin(t * 5f + i) * 6f, -2f)
            c.drawPath(path, line)
        }
        light(c, -36f, -44f, 5f, 0xFFFF5FD2.toInt()); light(c, 36f, -44f, 5f, 0xFFFF5FD2.toInt())
    }

    private fun rocket(c: Canvas, p: Int, d: Int, t: Float, bob: Float, happy: Boolean, wave: Boolean, turbo: Boolean) {
        tyre(c, -50f, -20f, -34f, 0f); tyre(c, 34f, -20f, 50f, 0f)
        c.translate(0f, bob * 0.6f)
        // top fins
        path.reset()
        path.moveTo(-36f, -48f); path.lineTo(-44f, -82f); path.lineTo(-22f, -48f); path.close()
        path.moveTo(36f, -48f); path.lineTo(44f, -82f); path.lineTo(22f, -48f); path.close()
        body(c, darker(p, 0.85f), path)
        // cockpit
        fill.color = glass; r.set(-21f, -74f, 21f, -40f); c.drawArc(r, 180f, 180f, true, fill)
        head(c, d, 0f, -58f, 12f, t, happy, wave)
        line.color = Color.argb(160, 255, 255, 255); line.strokeWidth = 2f
        c.drawArc(r, 180f, 180f, false, line)
        // wedge body + side fins
        path.reset()
        path.moveTo(-52f, -12f); path.lineTo(52f, -12f); path.lineTo(38f, -50f); path.lineTo(-38f, -50f); path.close()
        body(c, p, path)
        path.reset()
        path.moveTo(-50f, -34f); path.lineTo(-66f, -6f); path.lineTo(-46f, -14f); path.close()
        path.moveTo(50f, -34f); path.lineTo(66f, -6f); path.lineTo(46f, -14f); path.close()
        body(c, darker(p, 0.85f), path)
        // jet and flame
        fill.color = wheel; c.drawCircle(0f, -30f, 11f, fill)
        val fl = if (turbo) 1.8f else 1f
        val flick = 0.8f + 0.2f * sin(t * 40f)
        fill.color = 0xFFFF7A2E.toInt(); fill.setShadowLayer(12f, 0f, 0f, 0xFFFF7A2E.toInt())
        c.drawCircle(0f, -30f, 8f * fl * flick, fill); fill.clearShadowLayer()
        fill.color = 0xFFFFF08A.toInt(); c.drawCircle(0f, -30f, 4.5f * fl * flick, fill)
        light(c, -30f, -24f, 4f); light(c, 30f, -24f, 4f)
    }

    // ------------------------------------------------------------ drivers

    fun furColor(d: Int): Int = when (d) {
        0 -> 0xFFFFB86B.toInt()
        1 -> 0xFFF4F0FF.toInt()
        2 -> 0xFFD9A066.toInt()
        3 -> 0xFFF6F6FF.toInt()
        4 -> 0xFFFF8A3D.toInt()
        else -> 0xFF6CE07A.toInt()
    }

    private val ink = Color.rgb(30, 20, 50)
    private val blush = Color.argb(150, 255, 120, 160)

    /** An animal head centred at ([x], [y]) with radius [rad], facing the player. */
    fun head(c: Canvas, d: Int, x: Float, y: Float, rad: Float, t: Float, happy: Boolean, wave: Boolean) {
        val fur = furColor(d)
        val inner = 0xFFFFA8C8.toInt()
        // ears (behind the head)
        when (d) {
            0 -> { // cat
                ear(c, x - rad * 0.75f, y - rad * 0.45f, x - rad * 0.85f, y - rad * 1.35f, x - rad * 0.15f, y - rad * 0.85f, fur, inner)
                ear(c, x + rad * 0.75f, y - rad * 0.45f, x + rad * 0.85f, y - rad * 1.35f, x + rad * 0.15f, y - rad * 0.85f, fur, inner)
            }
            1 -> { // bunny
                val wob = sin(t * 3f) * 0.08f
                for (s in floatArrayOf(-1f, 1f)) {
                    c.save(); c.rotate((s * 12f + wob * 40f), x + s * rad * 0.4f, y - rad * 0.7f)
                    fill.color = fur; r.set(x + s * rad * 0.4f - rad * 0.28f, y - rad * 2.2f, x + s * rad * 0.4f + rad * 0.28f, y - rad * 0.5f)
                    c.drawOval(r, fill)
                    fill.color = inner; r.inset(rad * 0.12f, rad * 0.2f); c.drawOval(r, fill)
                    c.restore()
                }
            }
            2 -> { // puppy: floppy ears at the sides
                fill.color = darker(fur, 0.7f)
                for (s in floatArrayOf(-1f, 1f)) {
                    c.save(); c.rotate(s * -20f, x + s * rad * 0.85f, y - rad * 0.4f)
                    r.set(x + s * rad * 0.85f - rad * 0.3f, y - rad * 0.6f, x + s * rad * 0.85f + rad * 0.3f, y + rad * 0.5f)
                    c.drawOval(r, fill); c.restore()
                }
            }
            3 -> { // panda
                fill.color = ink
                c.drawCircle(x - rad * 0.72f, y - rad * 0.72f, rad * 0.36f, fill)
                c.drawCircle(x + rad * 0.72f, y - rad * 0.72f, rad * 0.36f, fill)
            }
            4 -> { // fox
                ear(c, x - rad * 0.8f, y - rad * 0.35f, x - rad * 0.95f, y - rad * 1.55f, x - rad * 0.1f, y - rad * 0.85f, fur, Color.rgb(60, 30, 30))
                ear(c, x + rad * 0.8f, y - rad * 0.35f, x + rad * 0.95f, y - rad * 1.55f, x + rad * 0.1f, y - rad * 0.85f, fur, Color.rgb(60, 30, 30))
            }
            else -> { // frog: eye bumps
                fill.color = fur
                c.drawCircle(x - rad * 0.5f, y - rad * 0.8f, rad * 0.42f, fill)
                c.drawCircle(x + rad * 0.5f, y - rad * 0.8f, rad * 0.42f, fill)
            }
        }
        // head
        fill.color = fur
        if (d == 5) { r.set(x - rad * 1.1f, y - rad * 0.85f, x + rad * 1.1f, y + rad * 0.85f); c.drawOval(r, fill) }
        else c.drawCircle(x, y, rad, fill)
        if (d == 4) { // fox white cheeks
            fill.color = Color.WHITE
            r.set(x - rad * 0.85f, y + rad * 0.05f, x + rad * 0.85f, y + rad * 0.95f); c.drawOval(r, fill)
        }
        // eyes
        val ex = rad * 0.38f
        val ey = if (d == 5) y - rad * 0.8f else y - rad * 0.08f
        val blink = (t % 3.7f) < 0.12f
        if (d == 3) { // panda patches
            fill.color = ink
            r.set(x - ex - rad * 0.24f, ey - rad * 0.22f, x - ex + rad * 0.2f, ey + rad * 0.3f); c.drawOval(r, fill)
            r.set(x + ex - rad * 0.2f, ey - rad * 0.22f, x + ex + rad * 0.24f, ey + rad * 0.3f); c.drawOval(r, fill)
        }
        if (d == 5) { fill.color = Color.WHITE; c.drawCircle(x - ex * 1.3f, ey, rad * 0.28f, fill); c.drawCircle(x + ex * 1.3f, ey, rad * 0.28f, fill) }
        val eyeX = if (d == 5) ex * 1.3f else ex
        val eyeCol = if (d == 3) Color.WHITE else ink
        if (happy || blink) {
            line.color = eyeCol; line.strokeWidth = rad * 0.12f
            r.set(x - eyeX - rad * 0.15f, ey - rad * 0.1f, x - eyeX + rad * 0.15f, ey + rad * 0.15f); c.drawArc(r, 200f, 140f, false, line)
            r.set(x + eyeX - rad * 0.15f, ey - rad * 0.1f, x + eyeX + rad * 0.15f, ey + rad * 0.15f); c.drawArc(r, 200f, 140f, false, line)
        } else {
            fill.color = eyeCol
            val er = if (d == 3) rad * 0.12f else rad * 0.16f
            c.drawCircle(x - eyeX, ey, er, fill); c.drawCircle(x + eyeX, ey, er, fill)
            if (d != 3) {
                fill.color = Color.WHITE
                c.drawCircle(x - eyeX - er * 0.35f, ey - er * 0.35f, er * 0.4f, fill)
                c.drawCircle(x + eyeX - er * 0.35f, ey - er * 0.35f, er * 0.4f, fill)
            }
        }
        // blush, nose, mouth
        fill.color = blush
        c.drawCircle(x - rad * 0.6f, y + rad * 0.3f, rad * 0.16f, fill)
        c.drawCircle(x + rad * 0.6f, y + rad * 0.3f, rad * 0.16f, fill)
        if (d != 5) {
            fill.color = if (d == 3 || d == 4) ink else 0xFFFF6A9A.toInt()
            c.drawCircle(x, y + rad * 0.2f, rad * 0.1f, fill)
        }
        line.color = ink; line.strokeWidth = rad * 0.08f
        val mw = if (d == 5) rad * 0.5f else rad * 0.22f
        r.set(x - mw, y + rad * 0.15f, x + mw, y + rad * (if (happy) 0.6f else 0.45f))
        c.drawArc(r, 20f, 140f, false, line)
        if (d == 0) { // whiskers
            line.color = Color.argb(150, 255, 255, 255); line.strokeWidth = rad * 0.05f
            for (s in floatArrayOf(-1f, 1f)) {
                c.drawLine(x + s * rad * 0.35f, y + rad * 0.25f, x + s * rad * 1.15f, y + rad * 0.1f, line)
                c.drawLine(x + s * rad * 0.35f, y + rad * 0.32f, x + s * rad * 1.15f, y + rad * 0.4f, line)
            }
        }
        if (wave) paw(c, d, x + rad * 1.25f, y - rad * 0.3f, rad * 0.42f, t)
    }

    private fun ear(c: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, col: Int, inner: Int) {
        path.reset(); path.moveTo(x0, y0); path.lineTo(x1, y1); path.lineTo(x2, y2); path.close()
        fill.color = col; c.drawPath(path, fill)
        val cx = (x0 + x1 + x2) / 3f; val cy = (y0 + y1 + y2) / 3f
        path.reset()
        path.moveTo(lerp(x0, cx, 0.4f), lerp(y0, cy, 0.4f))
        path.lineTo(lerp(x1, cx, 0.4f), lerp(y1, cy, 0.4f))
        path.lineTo(lerp(x2, cx, 0.4f), lerp(y2, cy, 0.4f)); path.close()
        fill.color = inner; c.drawPath(path, fill)
    }

    private fun paw(c: Canvas, d: Int, x: Float, y: Float, rad: Float, t: Float) {
        val a = sin(t * 9f) * 0.5f
        val px = x + sin(a) * rad * 1.2f
        val py = y - kotlin.math.cos(a) * rad * 1.2f
        line.color = furColor(d); line.strokeWidth = rad * 0.9f
        c.drawLine(x - rad, y + rad * 1.2f, px, py, line)
        fill.color = furColor(d); c.drawCircle(px, py, rad, fill)
        fill.color = 0xFFFFA8C8.toInt(); c.drawCircle(px, py + rad * 0.15f, rad * 0.4f, fill)
    }
}

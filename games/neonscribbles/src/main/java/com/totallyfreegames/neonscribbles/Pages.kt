package com.totallyfreegames.neonscribbles

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The colouring pages: black outline pictures drawn in code on a 1000 x 640 board, scaled to fit.
 * Every page has a frame, so each area is closed and the fill bucket stays inside it.
 */
object Pages {
    val NAMES = arrayOf(
        "House", "Rocket", "Fish", "Dinosaur", "Cat",
        "Car", "Flower garden", "Castle", "Butterfly", "Under the sea",
    )
    val COUNT = NAMES.size

    private const val W = 1000f
    private const val H = 640f

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = 0xFF111111.toInt()
    }

    /** Draws page [page] fitted into a [w] x [h] area at 0,0. */
    fun draw(c: Canvas, page: Int, w: Float, h: Float, lineScale: Float = 1f) {
        val s = min(w / W, h / H) * 0.96f
        c.save()
        c.translate((w - W * s) / 2f, (h - H * s) / 2f)
        c.scale(s, s)
        p.strokeWidth = 6f * lineScale
        val ox = (w - W * s) / 2f
        // The board is drawn in proportion in the middle; the frame and the ground/road/sand
        // lines stretch to the full width so wide screens don't leave empty margins.
        val d = Pen(c, -ox / s + 8f, (w - ox) / s - 8f)
        d.rect(d.L, 8f, d.R, 632f, 24f)
        when (page) {
            0 -> house(d)
            1 -> rocket(d)
            2 -> fish(d)
            3 -> dinosaur(d)
            4 -> cat(d)
            5 -> car(d)
            6 -> garden(d)
            7 -> castle(d)
            8 -> butterfly(d)
            9 -> sea(d)
        }
        c.restore()
    }

    private class Pen(val c: Canvas, val L: Float, val R: Float) {
        private val r = RectF()
        fun circle(x: Float, y: Float, rad: Float) = c.drawCircle(x, y, rad, p)
        fun oval(l: Float, t: Float, rr: Float, b: Float) {
            r.set(l, t, rr, b); c.drawOval(r, p)
        }
        fun rect(l: Float, t: Float, rr: Float, b: Float, round: Float = 0f) {
            r.set(l, t, rr, b)
            if (round > 0f) c.drawRoundRect(r, round, round, p) else c.drawRect(r, p)
        }
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = c.drawLine(x1, y1, x2, y2, p)
        fun arc(l: Float, t: Float, rr: Float, b: Float, start: Float, sweep: Float) {
            r.set(l, t, rr, b); c.drawArc(r, start, sweep, false, p)
        }
        /** Closed polygon. */
        fun poly(vararg v: Float) = c.drawPath(polyPath(v, true), p)
        /** Open polyline. */
        fun lines(vararg v: Float) = c.drawPath(polyPath(v, false), p)
        fun path(block: Path.() -> Unit) = c.drawPath(Path().apply(block), p)
        fun star(cx: Float, cy: Float, r1: Float, r2: Float = r1 * 0.45f, points: Int = 5) {
            val pa = Path()
            for (i in 0 until points * 2) {
                val rad = if (i % 2 == 0) r1 else r2
                val a = -Math.PI / 2 + i * Math.PI / points
                val x = cx + (cos(a) * rad).toFloat()
                val y = cy + (sin(a) * rad).toFloat()
                if (i == 0) pa.moveTo(x, y) else pa.lineTo(x, y)
            }
            pa.close()
            c.drawPath(pa, p)
        }
        fun flower(cx: Float, cy: Float, petals: Int, dist: Float, pr: Float, cr: Float) {
            for (i in 0 until petals) {
                val a = i * 2 * Math.PI / petals
                circle(cx + (cos(a) * dist).toFloat(), cy + (sin(a) * dist).toFloat(), pr)
            }
            circle(cx, cy, cr)
        }
        fun sun(cx: Float, cy: Float, rad: Float) {
            circle(cx, cy, rad)
            for (i in 0 until 8) {
                val a = i * Math.PI / 4
                line(
                    cx + (cos(a) * rad * 1.3).toFloat(), cy + (sin(a) * rad * 1.3).toFloat(),
                    cx + (cos(a) * rad * 1.75).toFloat(), cy + (sin(a) * rad * 1.75).toFloat()
                )
            }
        }
        fun cloud(cx: Float, cy: Float, s: Float) = path {
            moveTo(cx - 70 * s, cy + 25 * s)
            cubicTo(cx - 105 * s, cy + 25 * s, cx - 100 * s, cy - 25 * s, cx - 60 * s, cy - 20 * s)
            cubicTo(cx - 55 * s, cy - 60 * s, cx + 5 * s, cy - 65 * s, cx + 15 * s, cy - 30 * s)
            cubicTo(cx + 40 * s, cy - 55 * s, cx + 90 * s, cy - 35 * s, cx + 75 * s, cy)
            cubicTo(cx + 105 * s, cy + 5 * s, cx + 100 * s, cy + 30 * s, cx + 70 * s, cy + 25 * s)
            close()
        }
        fun leaf(x0: Float, y0: Float, x1: Float, y1: Float, bulge: Float) = path {
            val mx = (x0 + x1) / 2
            val my = (y0 + y1) / 2
            val dx = y1 - y0
            val dy = -(x1 - x0)
            val len = kotlin.math.hypot(dx, dy)
            val nx = dx / len * bulge
            val ny = dy / len * bulge
            moveTo(x0, y0)
            quadTo(mx + nx, my + ny, x1, y1)
            quadTo(mx - nx, my - ny, x0, y0)
            close()
        }

        private fun polyPath(v: FloatArray, close: Boolean): Path {
            val pa = Path()
            pa.moveTo(v[0], v[1])
            var i = 2
            while (i < v.size) {
                pa.lineTo(v[i], v[i + 1]); i += 2
            }
            if (close) pa.close()
            return pa
        }
    }

    private fun house(d: Pen) {
        d.line(d.L, 540f, d.R, 540f)
        d.rect(330f, 300f, 640f, 540f)
        d.lines(565f, 222f, 565f, 165f, 610f, 165f, 610f, 258f)
        d.poly(300f, 300f, 485f, 150f, 670f, 300f)
        d.circle(485f, 245f, 22f)
        d.rect(450f, 420f, 520f, 540f, 8f)
        d.circle(505f, 482f, 6f)
        for (x in floatArrayOf(360f, 540f)) {
            d.rect(x, 340f, x + 70f, 400f)
            d.line(x + 35f, 340f, x + 35f, 400f)
            d.line(x, 370f, x + 70f, 370f)
        }
        d.lines(470f, 540f, 440f, 632f)
        d.lines(500f, 540f, 540f, 632f)
        d.circle(167f, 345f, 80f)
        d.rect(150f, 423f, 185f, 540f)
        d.sun(860f, 110f, 50f)
        d.cloud(680f, 95f, 0.9f)
        for ((x, top) in listOf(260f to 490f, 800f to 485f, 880f to 495f)) {
            d.line(x, 540f, x, top)
            d.flower(x, top - 12f, 5, 13f, 9f, 7f)
        }
    }

    private fun rocket(d: Pen) {
        d.path {
            moveTo(455f, 410f); quadTo(470f, 480f, 500f, 535f); quadTo(530f, 480f, 545f, 410f); close()
        }
        d.path {
            moveTo(478f, 410f); quadTo(490f, 455f, 500f, 480f); quadTo(510f, 455f, 522f, 410f)
        }
        d.poly(424f, 290f, 350f, 420f, 425f, 380f)
        d.poly(576f, 290f, 650f, 420f, 575f, 380f)
        d.path {
            moveTo(500f, 70f); quadTo(590f, 150f, 578f, 380f); lineTo(422f, 380f); quadTo(410f, 150f, 500f, 70f); close()
        }
        d.rect(450f, 380f, 550f, 410f, 6f)
        d.circle(500f, 200f, 42f)
        d.circle(500f, 200f, 28f)
        d.line(424f, 300f, 576f, 300f)
        d.circle(180f, 470f, 80f)
        d.oval(70f, 445f, 290f, 500f)
        d.circle(840f, 130f, 55f)
        d.circle(820f, 115f, 12f)
        d.circle(862f, 150f, 9f)
        d.circle(830f, 480f, 35f)
        d.star(150f, 120f, 30f)
        d.star(300f, 260f, 22f)
        d.star(700f, 300f, 26f)
        d.star(660f, 100f, 18f)
        d.star(920f, 330f, 20f)
    }

    private fun fish(d: Pen) {
        d.path {
            moveTo(d.L, 580f); quadTo(250f, 550f, 500f, 580f); quadTo(750f, 610f, d.R, 575f)
        }
        d.poly(690f, 330f, 860f, 210f, 860f, 450f)
        d.poly(470f, 207f, 540f, 130f, 600f, 218f)
        d.oval(300f, 200f, 700f, 460f)
        d.path { moveTo(470f, 202f); quadTo(440f, 330f, 470f, 458f) }
        d.path { moveTo(560f, 206f); quadTo(530f, 330f, 560f, 454f) }
        d.poly(590f, 340f, 650f, 380f, 590f, 405f)
        d.circle(390f, 300f, 28f)
        d.circle(395f, 300f, 12f)
        d.arc(310f, 330f, 370f, 380f, 30f, 100f)
        d.circle(250f, 170f, 18f)
        d.circle(225f, 110f, 13f)
        d.circle(255f, 60f, 9f)
        d.leaf(110f, 600f, 110f, 400f, 45f)
        d.leaf(150f, 600f, 190f, 450f, 35f)
        d.leaf(900f, 600f, 900f, 420f, 45f)
        d.oval(120f, 470f, 230f, 530f)
        d.poly(226f, 500f, 266f, 475f, 266f, 525f)
        d.circle(147f, 493f, 6f)
        d.oval(760f, 70f, 850f, 120f)
        d.poly(846f, 95f, 880f, 75f, 880f, 115f)
        d.circle(780f, 92f, 5f)
    }

    private fun dinosaur(d: Pen) {
        d.line(d.L, 520f, d.R, 520f)
        d.sun(120f, 100f, 45f)
        d.lines(760f, 520f, 840f, 330f, 900f, 330f, 980f, 520f)
        d.path { moveTo(840f, 330f); quadTo(870f, 300f, 900f, 330f) }
        d.circle(880f, 265f, 25f)
        d.circle(910f, 220f, 32f)
        d.poly(380f, 288f, 400f, 238f, 425f, 282f)
        d.poly(430f, 280f, 455f, 226f, 482f, 280f)
        d.poly(490f, 284f, 515f, 232f, 542f, 290f)
        d.poly(345f, 340f, 150f, 450f, 350f, 405f)
        d.rect(380f, 410f, 430f, 520f, 10f)
        d.rect(530f, 410f, 580f, 520f, 10f)
        d.oval(330f, 280f, 640f, 450f)
        d.poly(560f, 305f, 628f, 150f, 675f, 165f, 625f, 330f)
        d.oval(620f, 90f, 765f, 175f)
        d.circle(712f, 120f, 9f)
        d.arc(690f, 120f, 750f, 160f, 20f, 120f)
        d.oval(190f, 455f, 240f, 520f)
        d.oval(245f, 465f, 290f, 520f)
    }

    private fun cat(d: Pen) {
        d.line(d.L, 570f, d.R, 570f)
        d.rect(770f, 70f, 940f, 240f, 6f)
        d.line(855f, 70f, 855f, 240f)
        d.line(770f, 155f, 940f, 155f)
        d.circle(895f, 110f, 22f)
        d.path {
            moveTo(600f, 480f); cubicTo(760f, 520f, 720f, 380f, 780f, 340f); lineTo(795f, 362f)
            cubicTo(750f, 400f, 790f, 550f, 605f, 520f); close()
        }
        d.oval(380f, 330f, 620f, 560f)
        d.oval(415f, 535f, 485f, 575f)
        d.oval(515f, 535f, 585f, 575f)
        d.poly(412f, 185f, 420f, 90f, 478f, 140f)
        d.poly(588f, 185f, 580f, 90f, 522f, 140f)
        d.circle(500f, 240f, 110f)
        d.oval(448f, 212f, 482f, 258f)
        d.oval(518f, 212f, 552f, 258f)
        d.poly(488f, 270f, 512f, 270f, 500f, 284f)
        d.arc(474f, 268f, 500f, 296f, 20f, 140f)
        d.arc(500f, 268f, 526f, 296f, 20f, 140f)
        d.line(440f, 280f, 370f, 268f)
        d.line(440f, 292f, 370f, 304f)
        d.line(560f, 280f, 630f, 268f)
        d.line(560f, 292f, 630f, 304f)
        d.circle(190f, 500f, 70f)
        d.arc(140f, 450f, 250f, 560f, 200f, 110f)
        d.arc(130f, 440f, 240f, 550f, 20f, 110f)
        d.path { moveTo(255f, 530f); quadTo(300f, 570f, 330f, 545f) }
    }

    private fun car(d: Pen) {
        d.line(d.L, 520f, d.R, 520f)
        d.line(d.L, 610f, d.R, 610f)
        var x = d.L + 32f
        while (x < d.R - 80f) {
            d.rect(x, 560f, x + 80f, 572f, 4f); x += 160f
        }
        d.sun(880f, 105f, 45f)
        d.cloud(200f, 110f, 1f)
        d.cloud(560f, 80f, 0.7f)
        d.path {
            moveTo(220f, 470f); lineTo(220f, 385f); quadTo(225f, 350f, 280f, 345f); lineTo(360f, 345f)
            lineTo(420f, 260f); lineTo(620f, 260f); lineTo(700f, 345f); lineTo(770f, 350f)
            quadTo(805f, 360f, 805f, 400f); lineTo(805f, 470f); close()
        }
        d.poly(378f, 345f, 432f, 280f, 510f, 280f, 510f, 345f)
        d.poly(530f, 345f, 530f, 280f, 608f, 280f, 665f, 345f)
        d.line(520f, 345f, 520f, 470f)
        d.line(540f, 372f, 570f, 372f)
        d.oval(770f, 375f, 797f, 408f)
        d.circle(320f, 480f, 55f)
        d.circle(320f, 480f, 22f)
        d.circle(690f, 480f, 55f)
        d.circle(690f, 480f, 22f)
    }

    private fun garden(d: Pen) {
        d.path {
            moveTo(d.L, 520f); quadTo(250f, 500f, 500f, 520f); quadTo(750f, 540f, d.R, 515f)
        }
        d.sun(900f, 95f, 45f)
        d.line(220f, 300f, 220f, 515f)
        d.leaf(220f, 430f, 310f, 400f, 25f)
        d.leaf(220f, 470f, 140f, 440f, 22f)
        d.flower(220f, 250f, 6, 52f, 36f, 32f)
        d.line(500f, 250f, 500f, 520f)
        d.leaf(500f, 400f, 590f, 360f, 25f)
        d.leaf(500f, 450f, 410f, 420f, 22f)
        d.flower(500f, 200f, 5, 55f, 40f, 34f)
        d.line(780f, 320f, 780f, 525f)
        d.leaf(780f, 440f, 860f, 410f, 22f)
        d.flower(780f, 280f, 8, 50f, 26f, 30f)
        // bee
        d.oval(640f, 100f, 720f, 150f)
        d.line(665f, 102f, 665f, 148f)
        d.line(690f, 101f, 690f, 149f)
        d.oval(655f, 65f, 690f, 108f)
        d.oval(685f, 68f, 720f, 108f)
        d.circle(712f, 120f, 5f)
        // grass tufts
        for (gx in floatArrayOf(80f, 360f, 640f, 920f)) {
            d.lines(gx - 25f, 600f, gx - 15f, 560f, gx, 600f, gx + 15f, 555f, gx + 25f, 600f)
        }
    }

    private fun castle(d: Pen) {
        d.line(d.L, 560f, d.R, 560f)
        d.cloud(130f, 90f, 0.9f)
        d.sun(890f, 90f, 40f)
        // main wall with battlements
        d.lines(
            320f, 300f, 320f, 270f, 360f, 270f, 360f, 300f, 400f, 300f, 400f, 270f, 440f, 270f,
            440f, 300f, 480f, 300f, 480f, 270f, 520f, 270f, 520f, 300f, 560f, 300f, 560f, 270f,
            600f, 270f, 600f, 300f, 640f, 300f, 640f, 270f, 680f, 270f, 680f, 300f
        )
        d.rect(320f, 300f, 680f, 560f)
        // towers
        d.rect(200f, 220f, 320f, 560f)
        d.rect(680f, 220f, 800f, 560f)
        d.poly(185f, 220f, 260f, 110f, 335f, 220f)
        d.poly(665f, 220f, 740f, 110f, 815f, 220f)
        d.line(260f, 110f, 260f, 55f)
        d.poly(260f, 55f, 305f, 68f, 260f, 82f)
        d.line(740f, 110f, 740f, 55f)
        d.poly(740f, 55f, 785f, 68f, 740f, 82f)
        d.rect(240f, 300f, 280f, 365f, 20f)
        d.rect(720f, 300f, 760f, 365f, 20f)
        d.rect(360f, 350f, 410f, 400f, 10f)
        d.rect(590f, 350f, 640f, 400f, 10f)
        d.path {
            moveTo(445f, 560f); lineTo(445f, 455f); quadTo(500f, 380f, 555f, 455f); lineTo(555f, 560f)
        }
        d.line(500f, 418f, 500f, 560f)
        d.circle(485f, 495f, 5f)
        d.circle(515f, 495f, 5f)
    }

    private fun butterfly(d: Pen) {
        d.line(120f, 632f, 120f, 520f)
        d.flower(120f, 495f, 6, 30f, 20f, 18f)
        d.line(880f, 632f, 880f, 530f)
        d.flower(880f, 505f, 5, 30f, 22f, 18f)
        d.path { moveTo(490f, 110f); quadTo(460f, 50f, 425f, 45f) }
        d.path { moveTo(510f, 110f); quadTo(540f, 50f, 575f, 45f) }
        d.circle(420f, 45f, 10f)
        d.circle(580f, 45f, 10f)
        d.oval(250f, 120f, 492f, 345f)
        d.oval(508f, 120f, 750f, 345f)
        d.oval(300f, 315f, 492f, 500f)
        d.oval(508f, 315f, 700f, 500f)
        d.circle(365f, 225f, 38f)
        d.circle(635f, 225f, 38f)
        d.circle(300f, 280f, 14f)
        d.circle(700f, 280f, 14f)
        d.circle(410f, 420f, 24f)
        d.circle(590f, 420f, 24f)
        d.oval(478f, 140f, 522f, 485f)
        d.circle(500f, 125f, 30f)
        d.circle(490f, 120f, 4f)
        d.circle(510f, 120f, 4f)
    }

    private fun sea(d: Pen) {
        d.path {
            moveTo(d.L, 560f); quadTo(250f, 530f, 500f, 560f); quadTo(750f, 590f, d.R, 555f)
        }
        // octopus
        d.path { moveTo(400f, 300f); quadTo(350f, 380f, 405f, 450f) }
        d.path { moveTo(455f, 305f); quadTo(430f, 400f, 465f, 465f) }
        d.path { moveTo(545f, 305f); quadTo(570f, 400f, 535f, 465f) }
        d.path { moveTo(600f, 300f); quadTo(650f, 380f, 595f, 450f) }
        d.path {
            moveTo(380f, 300f); quadTo(380f, 140f, 500f, 140f); quadTo(620f, 140f, 620f, 300f); close()
        }
        d.circle(460f, 230f, 20f)
        d.circle(540f, 230f, 20f)
        d.arc(470f, 240f, 530f, 280f, 20f, 140f)
        d.circle(640f, 160f, 14f)
        d.circle(665f, 110f, 10f)
        d.circle(650f, 70f, 7f)
        // starfish
        d.star(170f, 470f, 62f, 26f)
        // crab
        d.line(780f, 520f, 755f, 548f)
        d.line(800f, 528f, 790f, 552f)
        d.line(860f, 520f, 885f, 548f)
        d.line(840f, 528f, 850f, 552f)
        d.line(790f, 485f, 760f, 450f)
        d.line(850f, 485f, 880f, 450f)
        d.circle(748f, 438f, 24f)
        d.circle(892f, 438f, 24f)
        d.oval(760f, 470f, 880f, 535f)
        d.line(800f, 475f, 795f, 445f)
        d.line(840f, 475f, 845f, 445f)
        d.circle(795f, 438f, 9f)
        d.circle(845f, 438f, 9f)
        // shell
        d.path { moveTo(270f, 600f); quadTo(310f, 520f, 350f, 600f); close() }
        d.line(310f, 600f, 310f, 545f)
        d.line(290f, 600f, 296f, 560f)
        d.line(330f, 600f, 324f, 560f)
        // seaweed and a fish
        d.leaf(60f, 610f, 60f, 330f, 35f)
        d.leaf(950f, 610f, 950f, 360f, 35f)
        d.oval(140f, 130f, 260f, 195f)
        d.poly(256f, 162f, 300f, 135f, 300f, 190f)
        d.circle(170f, 155f, 7f)
    }
}

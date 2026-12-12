package com.totallyfreegames.neonplop

/**
 * The 20 handmade levels. World units: the bathroom is [World.W] x [World.H] (1600 x 720),
 * the floor is at [World.FLOOR], y grows downwards. The poop always starts on the left.
 * Pure Kotlin (no Android), so the level checker unit test can load it.
 */
sealed class Prop {
    /** A rubber duck sitting at (x, y) (its body centre). [shelf] adds a little wall bracket under it. */
    data class Duck(val x: Float, val y: Float, val shelf: Boolean = true) : Prop()
    /** A shower curtain hanging from a rail at [top] down to [bottom]. Bouncy. */
    data class Curtain(val x: Float, val top: Float, val bottom: Float) : Prop()
    /** A soggy sponge bar centred at (x, y), [w] wide. Kills the poop's speed. */
    data class Sponge(val x: Float, val y: Float, val w: Float) : Prop()
    /** A pedestal sink standing on the floor. */
    data class Sink(val x: Float) : Prop()
    /** A bathtub from [x1] to [x2]: poops that fall in are stuck. */
    data class Tub(val x1: Float, val x2: Float) : Prop()
    data class Shelf(val x1: Float, val x2: Float, val y: Float) : Prop()
    /** A floor-standing fan: three blades of [len] spinning at [speed] rad/s (negative = anticlockwise). */
    data class Fan(val x: Float, val y: Float, val len: Float, val speed: Float) : Prop()
    /** A towel hanging from a rail at (x, y), [len] long, swinging [swing] radians either way. */
    data class Towel(val x: Float, val y: Float, val len: Float, val swing: Float, val speed: Float) : Prop()
}

class Level(
    val toiletX: Float,
    val props: List<Prop> = emptyList(),
    val corn: List<Pair<Float, Float>> = emptyList(),
    /** The toilet slides this far either side of [toiletX]... */
    val slide: Float = 0f,
    /** ...at this speed (rad/s of a sine wave). */
    val slideSpeed: Float = 0f,
    /** The lid opens and closes on a timer. */
    val lid: Boolean = false,
    val padX: Float = 200f,
    val padY: Float = 470f,
) {
    lateinit var name: String
}

object Levels {
    const val ROOMS = 4
    const val PER_ROOM = 5
    const val COUNT = ROOMS * PER_ROOM

    val ROOM_NAMES = arrayOf("Tiny Bathroom", "Duck Party", "Windy Spa", "Royal Loo")
    /** Total stars needed to open each room. */
    val ROOM_NEED = intArrayOf(0, 8, 18, 30)

    private fun c(x: Int, y: Int) = x.toFloat() to y.toFloat()

    val ALL: List<Level> = listOf(
        // ---------- Room 1: Tiny Bathroom ----------
        Level(650f),
        Level(950f, corn = listOf(c(600, 260))),
        Level(1050f, listOf(Prop.Sink(620f)), listOf(c(620, 330))),
        Level(
            1250f,
            listOf(Prop.Shelf(700f, 950f, 380f), Prop.Duck(820f, 337f, shelf = false)),
            listOf(c(1050, 230), c(460, 300)),
        ),
        Level(
            1350f,
            listOf(Prop.Sink(650f), Prop.Shelf(1150f, 1560f, 300f)),
            listOf(c(900, 260)),
        ),
        // ---------- Room 2: Duck Party ----------
        Level(1300f, listOf(Prop.Duck(600f, 420f), Prop.Duck(880f, 330f)), listOf(c(880, 220))),
        Level(1150f, listOf(Prop.Curtain(850f, 200f, 650f)), listOf(c(700, 180))),
        Level(
            1250f,
            listOf(Prop.Duck(900f, 616f, false), Prop.Duck(900f, 548f, false), Prop.Duck(900f, 480f, false)),
            listOf(c(1250, 260)),
        ),
        Level(
            1150f,
            listOf(Prop.Sponge(750f, 430f, 300f), Prop.Shelf(1000f, 1300f, 290f), Prop.Duck(1150f, 247f, false)),
            listOf(c(850, 340)),
        ),
        Level(
            1330f,
            listOf(Prop.Curtain(1000f, 330f, 650f), Prop.Shelf(1150f, 1560f, 260f), Prop.Duck(650f, 300f)),
            listOf(c(1000, 230), c(1250, 400)),
        ),
        // ---------- Room 3: Windy Spa ----------
        Level(1200f, listOf(Prop.Fan(800f, 330f, 120f, 1.5f)), listOf(c(800, 150))),
        Level(1250f, listOf(Prop.Towel(900f, 100f, 330f, 0.7f, 1.6f)), listOf(c(900, 470))),
        Level(1000f, listOf(Prop.Sink(600f)), listOf(c(800, 250)), lid = true),
        Level(
            1350f,
            listOf(Prop.Fan(650f, 380f, 110f, 1.8f), Prop.Fan(1050f, 320f, 110f, -1.4f)),
            listOf(c(850, 250), c(1350, 300)),
        ),
        Level(
            1300f,
            listOf(Prop.Towel(1000f, 120f, 300f, 0.6f, 1.3f), Prop.Fan(650f, 400f, 100f, 2f)),
            listOf(c(650, 220), c(1000, 480)),
            lid = true,
        ),
        // ---------- Room 4: Royal Loo ----------
        Level(1100f, corn = listOf(c(800, 250)), slide = 200f, slideSpeed = 0.9f),
        Level(
            1150f,
            listOf(Prop.Duck(700f, 380f), Prop.Duck(950f, 300f)),
            listOf(c(950, 190), c(1300, 350)),
            slide = 180f, slideSpeed = 1.1f,
        ),
        Level(
            1200f,
            listOf(Prop.Fan(750f, 350f, 120f, 1.6f)),
            listOf(c(750, 170)),
            slide = 150f, slideSpeed = 0.8f, lid = true,
        ),
        Level(
            1300f,
            listOf(Prop.Curtain(900f, 300f, 650f), Prop.Shelf(1100f, 1560f, 250f)),
            listOf(c(900, 220), c(1150, 400)),
            lid = true,
        ),
        Level(
            1420f,
            listOf(
                Prop.Towel(600f, 100f, 280f, 0.6f, 1.2f),
                Prop.Fan(950f, 380f, 110f, 1.4f),
                Prop.Curtain(1150f, 320f, 650f),
            ),
            listOf(c(600, 430), c(950, 200), c(1300, 280)),
            slide = 60f, slideSpeed = 0.7f, padX = 150f, padY = 500f,
        ),
    ).also { list -> list.forEachIndexed { i, l -> l.name = "${i / PER_ROOM + 1}-${i % PER_ROOM + 1}" } }

    fun room(i: Int) = i / PER_ROOM
}

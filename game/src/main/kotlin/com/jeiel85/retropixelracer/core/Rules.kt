package com.jeiel85.retropixelracer.core

/** The numbers of the race. Lengths in metres, time in seconds. Changed only together with a look at the bots (RulesTest, `bots` on the desktop). */
object Rules {
    const val TICK = 1f / 60
    const val FIELD = 100
    const val LANE = 3.2f
    /** Beyond this the wheels are on the verge; at EDGE stands the rail. */
    const val PAVED = 5.1f
    const val EDGE = 5.9f
    const val LONG = 3.8f
    const val WIDE = 2.0f
    const val TRUCK_LONG = 8.4f
    const val TRUCK_WIDE = 2.5f

    /** The last car of the field goes this fast, the first FIELD_RISE faster. */
    const val FIELD_SLOW = 55f
    const val FIELD_RISE = 7f

    const val CRUISE = 67f
    /** Off the gas: this much slower. */
    const val LIFT = 14f
    /** What a full tow adds. */
    const val PULL = 7f
    const val TOW_RANGE = 25f
    const val TOW_WIDE = 1.25f
    /** Charge gathered in a second, far behind and right behind. */
    const val CHARGE_FAR = .75f
    const val CHARGE_NEAR = 1.9f
    /** The tow takes hold gradually: whoever only swings past behind a car gets nothing out of it. */
    const val HANG = .4f
    /** Less than this is not worth a launch. */
    const val LAUNCH_LEAST = .5f
    const val PERFECT_GAP = 5.5f
    const val BOOST = 30f
    const val HEAT_LEAST = .20f
    const val HEAT_MORE = .62f
    const val HEAT_PERFECT = 1.6f
    /** Every car thrown away keeps the heat going a little, each time less. */
    const val HEAT_HIT = .15f
    const val HEAT_FADE = .82f
    const val HEAT_MAX = 2.2f
    const val COOLING = .4f
    /** Bumping into a car slower than this only nudges. */
    const val NUDGE = 8.5f
    const val BODY = 3
    /** To be this far up, or better, when each part of the race ends. The last part ends with the race. */
    val CUTS = intArrayOf(86, 66, 44, 20)
    /** Gentler, for the very first round. */
    val FIRST_CUTS = intArrayOf(94, 80, 60, 34)
    const val SECTOR = 18f
    const val LAST = 22f
    const val CHAIN_GRACE = 1.3f
    /** Seconds on the grid before the lights go out. */
    const val GRID = 2.6f
}

/** Taken one at a time between the parts of a race. `most`: how many of it fit. */
enum class Part(val most: Int) {
    /** The tow reaches further back. */ INTAKE(2),
    /** Launches are faster and last longer. */ TURBO(3),
    /** Changes lanes faster. */ TIRES(2),
    /** Once in every part of the race a crash does no harm: the car in front flies instead. */ BUMPER(1),
    /** One more body, and one hurt repaired. */ PLATE(2),
    /** A launch blows away what is close by. */ BLAST(2),
    /** Cars that fly knock away more, and further. */ DOMINO(2),
    /** In the heat even trucks fly. */ PLOW(1),
    /** The tow holds from a lane's edge. */ MAGNET(2),
    /** More seconds before every cut. */ CLOCK(2),
    /** More money. */ PRIZE(2),
    /** Every car thrown keeps the heat longer. */ EMBER(2),
    /** Riding the kerb gathers charge. */ KERB(1),
    /** Passing close gathers charge. */ BRUSH(2),
}

/** What the player drives. */
class Ride(val shape: Shape, val price: Int, val cruise: Float = 0f, val boost: Float = 1f, val charge: Float = 1f, val side: Float = 1f, val body: Int = 0, val heat: Float = 1f, val prize: Float = 1f, val first: Part? = null)

object Garage {
    /** (Kept by their place in this list: new ones only at its end, none taken away.) */
    val RIDES = listOf(
        Ride(Shape.HATCH, 0),
        Ride(Shape.PICKUP, 900, body = 1, side = .92f),
        Ride(Shape.RALLY, 2200, side = 1.22f, first = Part.KERB),
        Ride(Shape.COUPE, 4200, charge = 1.18f, cruise = .6f),
        Ride(Shape.VAN, 6800, prize = 1.5f, body = 1, side = .9f),
        Ride(Shape.MUSCLE, 9800, boost = 1.14f, heat = 1.18f, side = .94f),
        Ride(Shape.WEDGE, 15000, cruise = 1.8f, charge = 1.12f, side = 1.15f, body = -1),
        Ride(Shape.TRUCK, 24000, cruise = -1f, body = 2, side = .72f, heat = 1.1f, first = Part.PLOW),
    )
    const val LEVELS = 6
    fun cost(level: Int) = intArrayOf(120, 280, 560, 1000, 1700, 2800)[level]
}

/** What is bought for good, each from 0 to 6. */
class Tune(var engine: Int = 0, var intake: Int = 0, var tires: Int = 0, var turbo: Int = 0)

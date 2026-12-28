package com.jeiel85.retropixelracer.core

import kotlin.random.Random

/** What a car looks like. Only the truck is another size. */
enum class Shape { HATCH, SEDAN, COUPE, MUSCLE, VAN, PICKUP, RALLY, TRUCK, WEDGE, CHIEF }

/** How a rival drives. Each has a look of its own, so that it can be told from behind. */
enum class Mind {
    /** Keeps its lane. */
    STEADY,
    /** Changes lanes, and blinks before it does. */
    WEAVER,
    /** Slides in front of whoever comes up behind it, a little late. */
    BLOCKER,
    /** Touches the brakes when somebody hangs on its tail. */
    BRAKER,
    /** A wall on wheels: a strong tow behind it, and nothing moves it. */
    TRUCK,
    /** The first one. It blocks, comes back past once, and has to be hit more than once. */
    CHIEF,
}

enum class State { DRIVE, LOOSE, OUT }

/** One of the ninety-nine. */
class Car(val id: Int) {
    var shape = Shape.HATCH
    var mind = Mind.STEADY
    var s = 0f
    var x = 0f
    var v = 0f
    var vx = 0f
    var lane = 0
    var cruise = 0f
    var state = State.DRIVE
    /** Time since the state (or, driving, the last decision) began. */
    var clock = 0f
    var spin = 0f
    var turn = 0f
    /** -1, 0, 1: which way it is about to go. */
    var blink = 0
    var wait = 0f
    var braking = 0f
    var armor = 0
    var paint = 0
    /** How many others it may still knock away while it is loose. */
    var reach = 0
    var ahead = true
    /** Seconds in which it cannot be touched again. */
    var safe = 0f
    val long get() = if (shape == Shape.TRUCK) Rules.TRUCK_LONG else Rules.LONG
    val wide get() = if (shape == Shape.TRUCK) Rules.TRUCK_WIDE else Rules.WIDE
}

/** Where a race is run and against whom. `pace`: metres a second added to the whole field. */
class Course(val theme: Theme, val pace: Float, val bends: Float, val weavers: Float, val blockers: Float, val brakers: Float, val trucks: Float, val grip: Float = 1f, val cuts: IntArray = Rules.CUTS)

enum class Theme { COAST, FIELDS, PASS, CITY, SNOW, SALT }

object Season {
    /** One league. The next league is the same ten roads, with a faster field. (Best places are kept by the place in this list: new rounds only at its end, none taken away.) */
    val ROUNDS = listOf(
        Course(Theme.COAST, -1f, .5f, .00f, .00f, .00f, .02f, cuts = Rules.FIRST_CUTS),
        Course(Theme.FIELDS, .5f, .5f, .16f, .00f, .00f, .05f),
        Course(Theme.PASS, 1.0f, 1.1f, .14f, .00f, .00f, .09f),
        Course(Theme.CITY, 1.5f, .7f, .12f, .14f, .00f, .07f),
        Course(Theme.SALT, 2.4f, .3f, .12f, .12f, .08f, .05f),
        Course(Theme.SNOW, 1.6f, .8f, .14f, .10f, .10f, .08f, .72f),
        Course(Theme.COAST, 2.6f, .9f, .22f, .12f, .10f, .09f),
        Course(Theme.FIELDS, 3.0f, .7f, .12f, .16f, .16f, .12f, .82f),
        Course(Theme.PASS, 3.3f, 1.3f, .20f, .16f, .12f, .10f),
        Course(Theme.CITY, 3.8f, .9f, .18f, .20f, .16f, .10f),
    )
    const val LEAGUES = 5
    val TOTAL = ROUNDS.size * LEAGUES
    fun course(round: Int): Course = ROUNDS[round % ROUNDS.size].let { val up = round / ROUNDS.size; if (up == 0) it else Course(it.theme, it.pace + up * 1.4f, it.bends, it.weavers + up * .03f, it.blockers + up * .03f, it.brakers + up * .03f, it.trucks + up * .01f, it.grip) }
    /** The race of one day (days since 1970): the same for everybody, in a car lent for it. */
    fun daily(day: Int): Daily { val r = Random(day * 7919 + 11); val ride = Garage.RIDES[1 + r.nextInt(Garage.RIDES.size - 1)]; val round = r.nextInt(2, ROUNDS.size); return Daily(round, ROUNDS[round], ride, r.nextInt(1, 1 shl 28)) }
    class Daily(val round: Int, val course: Course, val ride: Ride, val seed: Int)
}

/** The road's bends and hills, a value for every step of it. */
class Road(seed: Int, private val bends: Float) {
    val bend = FloatArray(COUNT)
    val rise = FloatArray(COUNT)
    init {
        val r = Random(seed * 31 + 7); var i = 20
        while (i < COUNT) {
            val straight = r.nextInt(12, 34); i += straight
            val long = r.nextInt(26, 60); val turn = (if (r.nextBoolean()) 1 else -1) * (.35f + .65f * r.nextFloat()) * bends / 260f
            for (k in 0 until long) if (i + k < COUNT) { val u = k / long.toFloat(); bend[i + k] = turn * ease(minOf(1f, minOf(u, 1 - u) * 3.2f)) }
            i += long
        }
        i = 10
        while (i < COUNT) {
            val long = r.nextInt(30, 70); val tall = (r.nextFloat() - .5f) * .11f
            for (k in 0 until long) if (i + k < COUNT) { val u = k / long.toFloat(); rise[i + k] = tall * ease(minOf(1f, minOf(u, 1 - u) * 2.6f)) }
            i += long
        }
    }
    fun bendAt(s: Float) = at(bend, s)
    fun riseAt(s: Float) = at(rise, s)
    private fun at(a: FloatArray, s: Float): Float { val f = (s / STEP).coerceIn(0f, COUNT - 2f); val i = f.toInt(); val u = f - i; return a[i] * (1 - u) + a[i + 1] * u }
    companion object { const val STEP = 5f; const val COUNT = 3600; fun ease(u: Float) = u * u * (3 - 2 * u) }
}

/** Lines up the ninety-nine: packs with air between them, slow ones at the back, the chief alone in front. Index 0 is the first of the race. */
fun lineUp(course: Course, seed: Int): Array<Car> {
    val r = Random(seed); val cars = Array(Rules.FIELD - 1) { Car(it) }
    var s = 32f; var left = Rules.FIELD - 2 // (from the last one forward)
    var first = true; val behind = arrayOfNulls<Car>(3)
    while (left >= 1) {
        // A pack: rows of one or two cars, never three abreast, so that there is always a way through.
        val size = minOf(left, if (first) 4 else r.nextInt(5, 13)); val speed = r.nextFloat() * 1.2f - .6f
        var open = r.nextInt(3) - 1; var n = 0
        while (n < size) {
            val row = if (size - n >= 2 && r.nextFloat() < .42f) 2 else 1
            if (r.nextFloat() < .45f) open = (open + (if (r.nextBoolean()) 1 else -1)).coerceIn(-1, 1)
            val lanes = intArrayOf(-1, 0, 1).filter { it != open }.shuffled(r).take(row)
            for (l in lanes) {
                val c = cars[left]; c.lane = l; c.x = l * Rules.LANE; c.s = s + r.nextFloat() * 1.6f
                val top = 1f - left / 98f // 0 at the back, 1 in front
                c.cruise = Rules.FIELD_SLOW + course.pace + top * Rules.FIELD_RISE + speed
                dress(c, course, r, top); left--; n++
                // (A truck is long: whoever stands in the same lane as another, further back, gives it room.)
                behind[l + 1]?.let { b -> val more = b.s + (b.long + c.long) / 2 + .8f - c.s; if (more > 0) { c.s += more; s += more } }; behind[l + 1] = c
                if (left < 1) break
            }
            if (left < 1) break
            s += if (cars[left + 1].shape == Shape.TRUCK) 13f else 6.4f + r.nextFloat() * 3f
        }
        s += (if (first) 20f else 15f + r.nextFloat() * 14f); first = false
    }
    val chief = cars[0]; chief.mind = Mind.CHIEF; chief.shape = Shape.CHIEF; chief.armor = 1; chief.s = s + 18f; chief.lane = 0; chief.x = 0f; chief.paint = 0
    chief.cruise = Rules.FIELD_SLOW + course.pace + Rules.FIELD_RISE + 1f
    cars.forEach { it.v = it.cruise; it.wait = r.nextFloat() * 3f }
    return cars
}

private fun dress(c: Car, course: Course, r: Random, top: Float) {
    var u = r.nextFloat(); val more = .5f + top
    c.mind = when {
        u < course.trucks -> Mind.TRUCK
        run { u -= course.trucks; u < course.weavers * more } -> Mind.WEAVER
        run { u -= course.weavers * more; u < course.blockers * more } -> Mind.BLOCKER
        run { u -= course.blockers * more; u < course.brakers * more } -> Mind.BRAKER
        else -> Mind.STEADY
    }
    c.shape = when (c.mind) {
        Mind.TRUCK -> Shape.TRUCK; Mind.WEAVER -> Shape.RALLY; Mind.BLOCKER -> Shape.MUSCLE; Mind.BRAKER -> Shape.VAN
        else -> arrayOf(Shape.HATCH, Shape.SEDAN, Shape.HATCH, Shape.COUPE, Shape.PICKUP, Shape.SEDAN)[r.nextInt(6)]
    }
    c.paint = r.nextInt(64)
}

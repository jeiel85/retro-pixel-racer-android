package com.jeiel85.retropixelracer.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/** Hands of different skill, to measure the race with. `late`: seconds until what is seen is acted on. */
enum class Bot(val late: Float) { ASLEEP(0f), SWINGER(0f), DODGER(.22f), NOVICE(.30f), OKAY(.20f), SKILLED(.10f) }

class Driver(private val bot: Bot, seed: Int) {
    private val rng = Random(seed); private var clock = 0f; private var to = 0f; private var swing = 1f; private var foot = true
    /** The last car that was hung on to, and how close this one is let come. */
    private var close = 6f; private var on: Car? = null

    fun drive(r: Race) {
        clock -= Rules.TICK; r.gas = foot
        when (bot) {
            Bot.ASLEEP -> return
            Bot.SWINGER -> { if (clock <= 0) { clock = .55f; swing = -swing }; r.aim = swing * 4f; return }
            else -> Unit
        }
        if (clock <= 0f) { clock = bot.late * (.7f + .6f * rng.nextFloat()) + .016f; foot = true; choose(r) }
        r.gas = foot; r.aim = to
    }

    /** Metres of free road in front, at x (things close behind count as none). */
    private fun room(r: Race, x: Float, look: Float): Float { var n = look; for (c in r.cars) if (c.state == State.DRIVE) { val d = c.s - r.s; val at = c.x + c.vx * .3f; if (d > -4.4f && d < n + 4 && abs(at - x) < (c.wide + 2f) / 2 + .15f) n = max(0f, d - (c.long + 3.8f) / 2) }; return n }

    private fun choose(r: Race) {
        val t = r.tow
        if (bot == Bot.DODGER) { to = lanes(r, 46f, false); return }
        if (r.hot) { to = prey(r); on = null; return }
        if (r.cooling > 0 && t == null) { to = lanes(r, 40f, false); return }
        if (t != null) {
            if (t !== on) { on = t; close = when (bot) { Bot.SKILLED -> 7.4f; Bot.OKAY -> 7f + rng.nextFloat() * 5f; else -> 8f + rng.nextFloat() * 9f } }
            val speed = r.v - t.v; val soon = r.gap - speed * bot.late * .8f
            val full = r.charge >= (when (bot) { Bot.SKILLED -> .999f; Bot.OKAY -> .85f; else -> .6f })
            // Out when the time has come, or when there is no more time; or off the gas, if both sides are taken.
            if (soon < close && full || soon < 2.4f + speed * .2f) { val out = aside(r, t); if (out == null) { foot = false; to = t.x } else to = out } else { to = t.x; if (bot == Bot.SKILLED && !full && soon < 5.5f) foot = false }
            return
        }
        // Nobody to hang on to: behind the nearest one that can be reached.
        var best: Car? = null; var score = 1e9f
        for (c in r.cars) if (c.state == State.DRIVE) { val d = c.s - r.s; if (d < 9f || d > 70f) continue; val k = d + abs(c.x - r.x) * 4f + (if (c.shape == Shape.TRUCK && bot != Bot.SKILLED) 12f else 0f); if (k < score) { score = k; best = c } }
        to = if (best != null && (best.s - r.s > abs(best.x - r.x) * 3f + 6f)) best.x else lanes(r, 40f, false)
        if (room(r, r.x, 30f) < 7f && abs(to - r.x) < 1f) to = lanes(r, 30f, true)
    }

    private fun aside(r: Race, t: Car): Float? {
        val a = t.x - 2.35f; val b = t.x + 2.35f; val ra = if (a < -4.7f) -1f else room(r, a, 60f); val rb = if (b > 4.7f) -1f else room(r, b, 60f)
        // With enough in hand a car alongside is no wall: it flies. Only a truck is one.
        if (r.charge >= Rules.LAUNCH_LEAST && (bot == Bot.SKILLED || bot == Bot.OKAY)) {
            val pa = if (a < -4.7f || wall(r, a, t)) -9f else worth(r, a); val pb = if (b > 4.7f || wall(r, b, t)) -9f else worth(r, b)
            if (max(pa, pb) > -9f) return if (pa > pb) a else b
        }
        if (max(ra, rb) < 2.5f) return null
        return if (ra > rb) a else b
    }
    private fun wall(r: Race, x: Float, but: Car): Boolean { for (c in r.cars) if (c !== but && c.shape == Shape.TRUCK && c.state == State.DRIVE && r.has(Part.PLOW) == 0) { val d = c.s - r.s; if (d > -6.5f && d < 16f && abs(c.x - x) < 2.4f) return true }; return false }
    private fun worth(r: Race, x: Float): Float { var n = 0f; for (c in r.cars) if (c.state == State.DRIVE) { val d = c.s - r.s; if (d > -2f && d < 45f && abs(c.x - x) < 2.6f) n += if (c.shape == Shape.TRUCK) -3f else 1f - d / 60f }; return n }

    /** In the heat: at the nearest car that can be hit, but never at a truck. */
    private fun prey(r: Race): Float {
        if (bot == Bot.NOVICE) return lanes(r, 50f, false)
        var best = r.x; var score = 1e9f
        for (c in r.cars) if (c.state == State.DRIVE && (c.shape != Shape.TRUCK || r.has(Part.PLOW) > 0)) { val d = c.s - r.s; if (d < 1f || d > 34f * r.heat + 6f) continue; val k = d + abs(c.x - r.x) * 5f; if (k < score) { score = k; best = c.x + (if (c.x > r.x) -.9f else .9f) } }
        // The heat is nearly out: into the open.
        if (r.heat < (if (bot == Bot.SKILLED) .30f else .2f)) return lanes(r, 50f, false)
        for (c in r.cars) if (c.shape == Shape.TRUCK && c.state == State.DRIVE && r.has(Part.PLOW) == 0) { val d = c.s - r.s; if (d > 0 && d < 34f && abs(c.x - best) < 2.5f) return lanes(r, 50f, false) }
        return best
    }

    private fun lanes(r: Race, look: Float, away: Boolean): Float { var best = r.x; var score = -1e9f; for (k in -3..3) { val x = k * 1.55f; val n = room(r, x, look) - abs(x - r.x) * (if (away) .6f else 1.6f); if (n > score) { score = n; best = x } }; return best }

    /** Which part these hands would take. */
    fun pick(r: Race): Part { val o = r.offers(); if (bot != Bot.SKILLED && bot != Bot.OKAY) return o[0]; val like = listOf(Part.TURBO, Part.EMBER, Part.DOMINO, Part.PLATE, Part.BUMPER, Part.CLOCK, Part.BLAST, Part.TIRES, Part.INTAKE); return o.minBy { like.indexOf(it).let { i -> if (i < 0) 99 else i } } }
}

/** What a hand made of a race. */
class Outcome(val phase: Phase, val rank: Int, val sector: Int, val time: Float, val money: Int, val longest: Int, val thrown: Int, val perfects: Int, val crashes: Int)

fun play(bot: Bot, round: Int, seed: Int, ride: Ride = Garage.RIDES[0], tune: Tune = Tune()): Outcome {
    val r = Race(Season.course(round), ride, tune, seed); val d = Driver(bot, seed); var t = 0f; var crashes = 0
    while (r.phase == Phase.GRID || r.phase == Phase.RUN || r.phase == Phase.PICK) { if (r.phase == Phase.PICK) r.take(d.pick(r)); d.drive(r); r.step(); if (r.phase != Phase.GRID) t += Rules.TICK; for (e in r.events) if (e is Event.Crash) crashes++; r.events.clear(); if (t > 400) error("a race without end") }
    return Outcome(r.phase, r.rank, r.sector, t, r.money, r.longest, r.thrown, r.perfects, crashes)
}

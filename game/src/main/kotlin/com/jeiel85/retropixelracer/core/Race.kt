package com.jeiel85.retropixelracer.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.random.Random

enum class Phase { GRID, RUN, PICK, WON, CUT, WRECK, DONE }

/** What happened in a step, for the eyes and ears. */
sealed interface Event {
    data object Go : Event
    /** The tow has taken hold of somebody. */
    data class Hooked(val car: Car) : Event
    data object Full : Event
    class Launch(val charge: Float, val perfect: Boolean, val side: Float) : Event
    /** A car was thrown away. `by` is null if the player did it, else the car that flew into it. */
    class Hit(val car: Car, val by: Car?, val chain: Int) : Event
    class Pass(val car: Car, val close: Boolean, val chain: Int) : Event
    class Bump(val car: Car, val hard: Float) : Event
    class Crash(val car: Car?, val body: Int) : Event
    class Saved(val car: Car) : Event
    class Rail(val side: Float, val hard: Float) : Event
    class Lost(val car: Car) : Event
    /** Through the gate in time: the next part begins after a part is chosen. */
    class Through(val sector: Int, val rank: Int) : Event
    class Chain(val cars: Int, val money: Int) : Event
    class Over(val phase: Phase, val rank: Int) : Event
}

/** One race, from the back of the field. Knows nothing of pictures: `step` moves it a sixtieth of a second on. */
class Race(val course: Course, val ride: Ride, tune: Tune, seed: Int) {
    val road = Road(seed, course.bends)
    val cars = lineUp(course, seed)
    private val rng = Random(seed * 17 + 3)
    val events = ArrayList<Event>()
    var phase = Phase.GRID; private set

    // The player.
    var s = 0f; private set
    var x = 0f; private set
    var v = 0f; private set
    var vx = 0f; private set
    var aim = 0f
    var gas = false
    var charge = 0f; private set
    var tow: Car? = null; private set
    private var hung = 0f
    /** How far its tail is from the nose. */
    var gap = 99f; private set
    var heat = 0f; private set
    var heatWhole = 1f; private set
    var spin = 0f; private set
    /** The heat has just gone out: for a moment longer whatever is touched only slows the car down. */
    var cooling = 0f; private set
    /** After a crash nothing can touch it for a while. */
    var ghost = 0f; private set
    var most = max(1, Rules.BODY + ride.body); private set
    var body = most; private set
    var rank = Rules.FIELD; private set
    var best = Rules.FIELD; private set

    var time = 0f; private set
    var sector = 0; private set
    var left = 0f; private set
    var gate = -1f; private set
    var chain = 0; private set
    var chainMoney = 0; private set
    private var grace = 0f
    private var hits = 0
    var money = 0; private set
    var thrown = 0; private set
    var perfects = 0; private set
    var longest = 0; private set
    var revived = false; private set
    private var bumper = false
    /** While somebody learns to drive: the clock stands, and a crash costs nothing. */
    var patient = false
    private var full = false

    val parts = IntArray(Part.entries.size)
    fun has(p: Part) = parts[p.ordinal]
    private val cruise = Rules.CRUISE + ride.cruise + tune.engine * .55f
    private val chargeRate = ride.charge * (1 + tune.intake * .05f)
    private val turns = 8.6f * ride.side * (1 + tune.tires * .035f) * (.55f + .45f * course.grip)
    private val side get() = turns * (1 + .16f * has(Part.TIRES))
    private val boost = ride.boost * (1 + tune.turbo * .035f)
    private val wide = if (ride.shape == Shape.TRUCK) Rules.TRUCK_WIDE else Rules.WIDE
    private val long = if (ride.shape == Shape.TRUCK) 6f else Rules.LONG

    init { ride.first?.let { parts[it.ordinal]++ }; left = sectorTime(); bumper = has(Part.BUMPER) > 0 }

    val last get() = sector >= course.cuts.size
    val cut get() = if (last) 1 else course.cuts[sector]
    private fun sectorTime() = (if (sector >= course.cuts.size) Rules.LAST else Rules.SECTOR) + has(Part.CLOCK) * 2.5f
    val towRange get() = Rules.TOW_RANGE * (1 + .35f * has(Part.INTAKE)) * (if (tow?.shape == Shape.TRUCK) 1.5f else 1f)
    val towWide get() = Rules.TOW_WIDE * (1 + .3f * has(Part.MAGNET))
    val hot get() = heat > 0f
    val ready get() = charge >= 1f && gap < Rules.PERFECT_GAP
    val top get() = cruise

    fun step() {
        val dt = Rules.TICK
        when (phase) {
            Phase.GRID -> { time += dt; roll(dt); if (time >= Rules.GRID) { phase = Phase.RUN; time = 0f; events += Event.Go } }
            Phase.RUN -> { time += dt; if (!patient) left -= dt; drive(dt); field(dt); pull(dt); touch(); count(dt); if (phase == Phase.RUN) gates() }
            Phase.PICK, Phase.WON, Phase.CUT, Phase.WRECK, Phase.DONE -> coast(dt)
        }
    }

    /** Before the start all roll in line at the same speed. */
    private fun roll(dt: Float) { v = 50f; s += v * dt; for (c in cars) { c.v = 50f; c.s += c.v * dt } }

    /** Over or waiting: things go on moving, but nothing counts. */
    private fun coast(dt: Float) {
        if (phase == Phase.PICK) return
        val go = if (phase == Phase.WRECK) 0f else cruise * .8f
        v += (go - v) * min(1f, 1.4f * dt); s += v * dt; vx *= 1 - 4 * dt; x += vx * dt; spin *= 1 - 1.5f * dt; heat = max(0f, heat - dt)
        for (c in cars) if (c.state != State.OUT) { if (c.state == State.LOOSE) fly(c, dt) else { c.s += c.v * dt } }
    }

    private fun drive(dt: Float) {
        if (ghost > 0) ghost -= dt
        val hurt = ghost > 1.2f
        var go = cruise - (if (gas) 0f else Rules.LIFT) + (if (tow != null && gas) charge * Rules.PULL else 0f)
        var how = if (v < go) 1.5f else if (gas) 1.9f else 3.4f
        if (hot) { go += Rules.BOOST * boost * (1 + .16f * has(Part.TURBO)); how = 7f; heat -= dt; if (heat <= 0f) { heat = 0f; cooling = Rules.COOLING } }
        else if (cooling > 0) { cooling -= dt; how = 6f }
        if (hurt) { go = 34f; how = 3f }
        if (abs(x) > Rules.PAVED - .5f && has(Part.KERB) == 0 && !hot) go -= 8f
        v += (go - v) * min(1f, how * dt)
        // A bend carries the car outward; whoever holds the finger still is carried along.
        val out = -road.bendAt(s) * v * v * .085f / (.4f + .6f * course.grip); aim = (aim + out * dt).coerceIn(-Rules.EDGE + .9f, Rules.EDGE - .9f)
        val want = if (hurt) 0f else ((aim - x) * 10f * (.6f + .4f * course.grip)).coerceIn(-side, side)
        vx += (want - vx) * min(1f, (if (hurt) 3f else 16f * course.grip) * dt); x += vx * dt; s += v * dt
        val rail = Rules.EDGE - wide / 2
        if (abs(x) > rail) { val hard = abs(vx); x = sign(x) * rail; if (hard > 3f) { events += Event.Rail(sign(x), hard); v -= hard * .8f }; vx = -vx * .3f }
        if (hurt) spin += dt * 9f else spin *= max(0f, 1 - 9 * dt)
    }

    // ---- the tow

    private fun pull(dt: Float) {
        var near: Car? = null; var best = 99f
        for (c in cars) {
            if (c.state != State.DRIVE) continue
            val g = c.s - s - (c.long + long) / 2; val reach = Rules.TOW_RANGE * (1 + .35f * has(Part.INTAKE)) * (if (c.shape == Shape.TRUCK) 1.5f else 1f)
            if (g > -.8f && g < reach && abs(c.x - x) < towWide + (if (c.shape == Shape.TRUCK) .3f else 0f) && g < best) { best = g; near = c }
        }
        val before = tow
        if (near != null && ghost <= 0f) {
            if (near !== before) events += Event.Hooked(near)
            hung = if (near === before) hung + dt else 0f; tow = near; gap = best
            val close = 1 - (best / towRange).coerceIn(0f, 1f)
            charge = min(1f, charge + (Rules.CHARGE_FAR + (Rules.CHARGE_NEAR - Rules.CHARGE_FAR) * close) * chargeRate * (if (near.shape == Shape.TRUCK) 1.5f else 1f) * min(1f, hung / Rules.HANG) * dt)
        } else {
            tow = null
            val still = before != null && before.state == State.DRIVE && before.s > s - 1f
            if (before != null && still && charge >= Rules.LAUNCH_LEAST && ghost <= 0f) launch(before) else if (!hot || charge < 1f) charge = max(0f, charge - (if (has(Part.BRUSH) > 0) .4f else 2.2f) * dt)
            gap = 99f
        }
        if (has(Part.KERB) > 0 && abs(x) > Rules.PAVED - 1.15f && ghost <= 0f) charge = min(1f, charge + .4f * dt)
        if (charge >= 1f && !full) { full = true; events += Event.Full } else if (charge < .9f) full = false
    }

    private fun launch(from: Car) {
        val perfect = charge >= .999f && gap < Rules.PERFECT_GAP; val turbo = has(Part.TURBO)
        val t = (Rules.HEAT_LEAST + Rules.HEAT_MORE * charge) * (if (perfect) Rules.HEAT_PERFECT else 1f) * ride.heat * (1 + .14f * turbo)
        heat = min(Rules.HEAT_MAX, max(heat * .5f, 0f) + t); heatWhole = heat; hits = 0
        if (perfect) { perfects++; pay(2) }
        events += Event.Launch(charge, perfect, sign(x - from.x)); charge = 0f; full = false; grace = Rules.CHAIN_GRACE
        val blast = has(Part.BLAST)
        if (blast > 0) for (c in cars) if (c.state == State.DRIVE && abs(c.s - s) < 5f + 2.5f * blast && abs(c.x - x) < 2.6f + 1.2f * blast && c.shape != Shape.TRUCK) throwAway(c, null, sign(c.x - x).let { if (it == 0f) 1f else it })
    }

    // ---- the others

    private fun field(dt: Float) {
        for (i in cars.indices) {
            val c = cars[i]
            when (c.state) { State.OUT -> continue; State.LOOSE -> { fly(c, dt); continue }; State.DRIVE -> Unit }
            if (c.safe > 0) c.safe -= dt
            val d = c.s - s
            if (d > 260f || d < -70f) { c.v += (c.cruise - c.v) * min(1f, dt); c.s += c.v * dt; continue }
            think(c, d, dt)
            var go = c.cruise; if (c.braking > 0) { c.braking -= dt; go -= 13f }
            // Whoever is slower in front, in the same lane, is not driven into. (That goes for the player too, once behind.)
            for (j in max(0, i - 6)..min(cars.size - 1, i + 6)) { val o = cars[j]; if (o === c || o.state != State.DRIVE) continue; val g = o.s - c.s - (o.long + c.long) / 2; if (g > -1f && g < 9f && abs(o.x - c.x) < 1.9f) go = min(go, o.v - (4f - g) * .9f) }
            val g = -d - (long + c.long) / 2
            if (d < 0 && g < 16f && abs(x - c.x) < 2.2f && ghost <= 0f) go = min(go, v - (6f - g) * .8f)
            c.v += (go - c.v) * min(1f, (if (go < c.v) 4.5f else 1.6f) * dt); c.s += c.v * dt
        }
    }

    private fun free(c: Car, lane: Int): Boolean { val at = lane * Rules.LANE; for (o in cars) if (o !== c && o.state == State.DRIVE && abs(o.s - c.s) < (o.long + c.long) / 2 + 2.5f && abs(o.x - at) < 2.4f) return false; return !(abs(s - c.s) < 6.5f && abs(x - at) < 2.4f) }

    private fun think(c: Car, d: Float, dt: Float) {
        c.wait -= dt; var to = c.lane * Rules.LANE; var speed = 3.4f
        when (c.mind) {
            Mind.WEAVER -> if (c.blink != 0) { if (c.wait <= 0f) { val l = c.lane + c.blink; if (l in -1..1 && free(c, l)) c.lane = l; c.blink = 0; c.wait = 1.4f + rng.nextFloat() * 2.4f } } else if (c.wait <= 0f && d < 130f) { val w = if (c.lane == 0) (if (rng.nextBoolean()) 1 else -1) else -c.lane; if (free(c, c.lane + w)) { c.blink = w; c.wait = .55f } else c.wait = .4f }
            Mind.BLOCKER, Mind.CHIEF -> if (d > 3f && d < 34f && !hot && ghost <= 0f) {
                // It looks into the mirror now and then, and only then moves.
                if (c.wait <= 0f) { c.wait = .42f; val l = (x / Rules.LANE).let { if (it > .5f) 1 else if (it < -.5f) -1 else 0 }; if (l != c.lane) { val n = c.lane + sign((l - c.lane).toFloat()).toInt(); if (free(c, n)) { c.blink = n - c.lane; c.lane = n } } else c.blink = 0 }; speed = if (c.mind == Mind.CHIEF) 5.2f else 4.4f; to = c.lane * Rules.LANE
            } else c.blink = 0
            Mind.BRAKER -> if (tow === c && charge > .55f && c.wait <= 0f && gap < 12f) { c.braking = .55f; c.wait = 3.2f }
            else -> Unit
        }
        val dx = to - c.x; c.vx += ((dx * 5f).coerceIn(-speed, speed) - c.vx) * min(1f, 8 * dt); c.x += c.vx * dt
        if (abs(dx) < .2f && c.mind != Mind.WEAVER) c.blink = 0
    }

    private fun fly(c: Car, dt: Float) {
        c.clock += dt; c.s += c.v * dt; c.x += c.vx * dt; c.turn += c.spin * dt; c.v = max(0f, c.v - 24f * dt); c.vx *= 1 - .7f * dt
        val rail = Rules.EDGE - .8f
        if (abs(c.x) > rail && sign(c.vx) == sign(c.x)) { c.x = sign(c.x) * rail; c.vx = -c.vx * .45f; c.spin *= -.7f; c.v *= .86f }
        if (c.s < s - 45f) { c.state = State.OUT; return }
        if (c.clock > .9f || c.reach <= 0) return
        for (o in cars) if (o.state == State.DRIVE && o.safe <= 0 && abs(o.s - c.s) < (o.long + c.long) / 2 && abs(o.x - c.x) < (o.wide + c.wide) / 2 + .15f) {
            if (o.shape == Shape.TRUCK && has(Part.PLOW) == 0) { c.vx = -c.vx * .5f; c.v *= .7f; c.reach = 0; return }
            c.reach--; c.v *= .92f; throwAway(o, c, sign(o.x - c.x).let { if (it == 0f) sign(c.vx) else it }); if (c.reach <= 0) return
        }
    }

    private fun throwAway(c: Car, by: Car?, way: Float) {
        val more = has(Part.DOMINO)
        if (c.armor > 0) { c.armor--; c.safe = .8f; c.v -= 7f; c.vx = way * 6f; c.lane = if (way > 0) 1 else -1; events += Event.Bump(c, 9f); return }
        c.state = State.LOOSE; c.clock = 0f; c.reach = 1 + more; c.blink = 0
        c.vx = way * (5.5f + rng.nextFloat() * 4f + 1.5f * more); c.v = max(c.v, min(v, c.v + 12f)) + 4f + rng.nextFloat() * 5f; c.spin = way * (5f + rng.nextFloat() * 7f)
        thrown++; if (hot) { heat = min(Rules.HEAT_MAX, heat + Rules.HEAT_HIT * (1 + .4f * has(Part.EMBER)) * pow(hits++)); heatWhole = max(heatWhole, heat) }
        gained(c, 2); events += Event.Hit(c, by, chain)
    }
    private fun pow(n: Int): Float { var p = 1f; repeat(n) { p *= Rules.HEAT_FADE }; return p }
    private fun pay(n: Int) { chainMoney += n }
    private fun gained(c: Car, worth: Int) { if (!c.ahead) return; c.ahead = false; chain++; longest = max(longest, chain); pay(worth); if (grace < Rules.CHAIN_GRACE) grace = Rules.CHAIN_GRACE }

    // ---- touching

    private fun touch() {
        if (ghost > 0f) return
        for (c in cars) {
            if (c.state == State.OUT || c.safe > 0) continue
            val ds = c.s - s; val dx = c.x - x; val l = (c.long + long) / 2; val w = (c.wide + wide) / 2 - .08f
            if (abs(ds) >= l || abs(dx) >= w) continue
            if (c.state == State.LOOSE) { if (!hot && c.clock > .15f) { c.vx += sign(dx) * 3f; v -= 1.2f; c.safe = .3f; events += Event.Bump(c, 3f) }; continue }
            val truck = c.shape == Shape.TRUCK
            // From behind, or from the side? What overlaps less tells.
            val behind = ds > 0 && l - ds < 2.2f && w - abs(dx) > .42f
            if (hot && (!truck || has(Part.PLOW) > 0)) { throwAway(c, null, sign(dx).let { if (it == 0f) (if (rng.nextBoolean()) 1f else -1f) else it }); if (behind && abs(dx) < .8f) heat *= .72f; continue }
            if (behind && hot) { // (a truck: the heat is gone, and most of the speed)
                heat = 0f; cooling = 0f; v = c.v - 7f; s = c.s - l - .05f; events += Event.Bump(c, 14f)
            } else if (behind) {
                val hard = v - c.v
                if (hard < Rules.NUDGE || cooling > 0) { v = c.v - 5f; s = c.s - l - .05f; charge *= .4f; events += Event.Bump(c, hard) }
                else if (bumper && !truck) { bumper = false; throwAway(c, null, sign(dx).let { if (it == 0f) 1f else it }); v = c.v - 2f; events += Event.Saved(c) }
                else { crash(c); return }
            } else {
                // Side by side: both are pushed apart.
                val push = w - abs(dx); val way = if (dx == 0f) 1f else sign(dx); x -= way * push * (if (truck) 1f else .6f); aim = (aim - way * push).coerceIn(-Rules.EDGE + .9f, Rules.EDGE - .9f); if (!truck) c.x += way * push * .4f
                val hard = abs(vx - c.vx); vx = -way * max(2.2f, hard * .45f); if (!truck) c.vx = way * 2f; v -= 1.5f; c.safe = .12f; events += Event.Bump(c, max(2f, hard))
            }
        }
    }

    private fun crash(c: Car?) {
        if (!patient) body--; closeChain(); charge = 0f; tow = null; heat = 0f; ghost = 2.3f; spin = 0f
        if (c != null) { v = min(v, c.v) * .62f; s = min(s, c.s - (c.long + long) / 2 - .4f); c.v += 5f; vx = (if (c.x > x) -1 else 1) * 3f }
        events += Event.Crash(c, body)
        if (body <= 0) over(Phase.WRECK)
    }

    // ---- places, gates, the end

    private fun count(dt: Float) {
        var n = 1
        for (c in cars) {
            if (c.state != State.DRIVE) continue
            val front = c.s > s
            if (front) { n++; if (!c.ahead && c.s > s + 2f) { c.ahead = true; events += Event.Lost(c) } }
            else if (c.ahead && c.s < s - 1f) {
                val close = abs(c.x - x) < (c.wide + wide) / 2 + .55f; if (close && has(Part.BRUSH) > 0) charge = min(1f, charge + .22f * has(Part.BRUSH))
                gained(c, if (close) 2 else 1); events += Event.Pass(c, close, chain)
            }
        }
        rank = n; best = min(best, n)
        if (chain > 0 && !hot) { grace -= dt; if (grace <= 0f && (tow == null || grace < -.9f)) closeChain() } else if (hot) grace = Rules.CHAIN_GRACE
        if (rank == 1 && phase == Phase.RUN) { over(Phase.WON) }
    }

    /** A chain is paid when it ends: every fifth car in it raises what the whole of it is worth. */
    private fun closeChain() {
        if (chain == 0) { chainMoney = 0; return }
        val got = (chainMoney * (1 + chain / 5 * .5f) * ride.prize * (1 + .4f * has(Part.PRIZE))).toInt(); money += got
        if (chain >= 3) events += Event.Chain(chain, got); chain = 0; chainMoney = 0; grace = 0f
    }

    private fun gates() {
        // The gate stands where the car will be when the time is up.
        if (gate < 0 && left <= 2.4f) gate = s + v * left
        if (gate < 0 || (s < gate && left > -2.2f)) return
        if (last) { over(Phase.DONE); return }
        if (rank > cut) { over(Phase.CUT); return }
        closeChain(); events += Event.Through(sector, rank); phase = Phase.PICK
    }

    private fun over(how: Phase) { closeChain(); phase = how; money += ((when (how) { Phase.WON -> 60 + 2 * max(0f, left).toInt(); Phase.DONE -> 45 - rank; else -> sector * 6 }) * ride.prize).toInt(); events += Event.Over(how, rank) }

    /** Three parts to choose from. The same until one is taken. */
    fun offers(turn: Int = 0): List<Part> { val r = Random(((time * 60).toInt() + turn * 977) * 13 + sector); return Part.entries.filter { has(it) < it.most }.shuffled(r).take(3) }

    fun take(p: Part?) {
        if (phase != Phase.PICK) return
        if (p != null) { parts[p.ordinal]++; if (p == Part.PLATE) { most++; body = min(most, body + 2) } }
        sector++; left = sectorTime(); gate = -1f; bumper = has(Part.BUMPER) > 0; phase = Phase.RUN; ghost = 0f
    }

    val canRevive get() = !revived && (phase == Phase.CUT || phase == Phase.WRECK)
    /** Goes on once: with eight more seconds, or with a repaired car. */
    fun revive() {
        if (!canRevive) return
        revived = true; if (phase == Phase.WRECK) { body = min(2, most); left = max(left, 6f) } else left = 8f
        gate = -1f; ghost = 1.1f; v = max(v, cruise * .85f); phase = Phase.RUN
        for (c in cars) if (c.state == State.DRIVE && abs(c.s - s) < 14f && c.s >= s) c.s += 14f
    }
}

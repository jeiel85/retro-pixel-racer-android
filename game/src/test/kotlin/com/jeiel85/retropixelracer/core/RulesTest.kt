package com.jeiel85.retropixelracer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The race measured with hands of different skill: whoever does nothing gets nowhere, and whoever does it better gets further. */
class RulesTest {
    private fun races(bot: Bot, round: Int, n: Int = 24, ride: Ride = Garage.RIDES[0], tune: Tune = Tune()) = (1..n).toList().parallelStream().map { play(bot, round, it * 101 + round, ride, tune) }.toList()
    private fun List<Outcome>.won() = count { it.phase == Phase.WON }
    private fun List<Outcome>.rank() = map { it.rank }.average()

    @Test fun `who does nothing, only swings, or only dodges never wins`() {
        for (bot in listOf(Bot.ASLEEP, Bot.SWINGER, Bot.DODGER)) for (round in listOf(0, 4)) assertEquals("$bot in round $round", 0, races(bot, round).won())
    }
    @Test fun `better hands get further`() {
        for (round in listOf(0, 3)) { val a = races(Bot.NOVICE, round); val b = races(Bot.OKAY, round); val c = races(Bot.SKILLED, round); assertTrue("round $round: ${a.rank()} ${b.rank()} ${c.rank()}", a.rank() > b.rank() + 3 && b.rank() > c.rank() - 4); assertTrue(b.won() >= a.won()) }
    }
    @Test fun `the first round is kind, and even a novice is through the first cut mostly`() {
        val a = races(Bot.NOVICE, 0, 40); assertTrue("${a.count { it.sector >= 1 }}", a.count { it.sector >= 1 } >= 24); assertTrue(races(Bot.SKILLED, 0, 40).won() >= 20)
    }
    @Test fun `later rounds are harder, and what is bought makes up for it`() {
        // (Counted by wins: in the later rounds the first one is out of reach, though not the next few, so that places alone would tell little.)
        val early = races(Bot.OKAY, 0, 40).won(); val late = races(Bot.OKAY, 7, 40).won(); val bought = races(Bot.OKAY, 7, 40, tune = Tune(6, 6, 6, 6)).won(); assertTrue("$early $late $bought", late < early - 8 && bought > late + 8)
    }
    @Test fun `the same seed is the same race`() {
        val a = play(Bot.SKILLED, 2, 77); val b = play(Bot.SKILLED, 2, 77); assertEquals(listOf<Any>(a.phase, a.rank, a.time, a.money, a.thrown), listOf<Any>(b.phase, b.rank, b.time, b.money, b.thrown))
    }
    @Test fun `every ride can be driven to an end in every league`() { for (ride in Garage.RIDES) for (round in listOf(0, 19, 49)) { val o = play(Bot.OKAY, round, 5, ride, Tune(3, 3, 3, 3)); assertTrue(o.phase > Phase.PICK && o.rank in 1..Rules.FIELD && o.money >= 0) } }

    /** What a race came to, with a part fitted from the start and a skilled hand that does not know of it. */
    private fun trace(part: Part?, seed: Int): String {
        val r = Race(Season.course(3), Garage.RIDES[0], Tune(), seed); if (part != null) r.parts[part.ordinal] = part.most; val d = Driver(Bot.SKILLED, seed)
        while (r.phase == Phase.GRID) r.step(); if (part != null) { while (r.phase == Phase.RUN) { d.drive(r); r.step(); r.events.clear() }; if (r.phase == Phase.PICK) r.take(null) }
        else { while (r.phase == Phase.RUN) { d.drive(r); r.step(); r.events.clear() }; if (r.phase == Phase.PICK) r.take(null) }
        val left = r.left; repeat(60 * 12) { if (r.phase == Phase.RUN) { d.drive(r); r.step(); r.events.clear() } }
        return "$left ${r.s} ${r.money} ${r.thrown} ${r.rank} ${r.body}"
    }
    @Test fun `every part does something`() { for (p in Part.entries) if (p != Part.PLATE) assertTrue("$p changes nothing", (1..12).any { trace(null, it) != trace(p, it) }) }
    @Test fun `a plate is one more body and a repair`() {
        val r = picking(); val most = r.most; r.take(Part.PLATE); assertEquals(most + 1, r.most); assertEquals(1, r.has(Part.PLATE))
    }

    /** A race that waits for a part to be taken. */
    private fun picking(): Race { for (seed in 1..60) { val r = Race(Season.course(0), Garage.RIDES[0], Tune(), seed); val d = Driver(Bot.SKILLED, seed); while (r.phase <= Phase.RUN) { d.drive(r); r.step(); r.events.clear() }; if (r.phase == Phase.PICK) return r }; error("nobody got through") }
    @Test fun `three different parts are offered, never one that is fitted already`() {
        val r = picking(); for (p in Part.entries) if (p.ordinal % 2 == 0) r.parts[p.ordinal] = p.most
        for (turn in 0..5) { val o = r.offers(turn); assertEquals(3, o.toSet().size); assertTrue(o.all { r.has(it) < it.most }); assertEquals(o, r.offers(turn)) }
        assertNotEquals(r.offers(0), r.offers(1))
    }
    @Test fun `a race goes on once, and only once`() {
        for (seed in 1..60) { val r = Race(Season.course(9), Garage.RIDES[0], Tune(), seed); while (r.phase <= Phase.PICK) { if (r.phase == Phase.PICK) r.take(null); r.gas = true; r.step(); r.events.clear() }
            assertTrue(r.phase == Phase.CUT || r.phase == Phase.WRECK); assertTrue(r.canRevive); r.revive(); assertEquals(Phase.RUN, r.phase); assertTrue(r.left > 0 && r.body > 0); while (r.phase <= Phase.PICK) { if (r.phase == Phase.PICK) r.take(null); r.step(); r.events.clear() }; if (r.phase == Phase.CUT || r.phase == Phase.WRECK) { assertFalse(r.canRevive); r.revive(); assertNotEquals(Phase.RUN, r.phase) } }
    }
    @Test fun `cuts get narrower`() { for (c in listOf(Rules.CUTS, Rules.FIRST_CUTS)) assertEquals(c.toList(), c.sortedDescending()); assertTrue(Rules.CUTS.indices.all { Rules.FIRST_CUTS[it] >= Rules.CUTS[it] }) }
    @Test fun `while somebody learns, the clock stands and a crash costs nothing`() {
        val r = Race(Season.course(0), Garage.RIDES[0], Tune(), 3); r.patient = true; var crashes = 0; while (r.phase == Phase.GRID) r.step(); val left = r.left; val body = r.body
        repeat(60 * 40) { r.gas = true; r.step(); crashes += r.events.count { it is Event.Crash }; r.events.clear() }; assertEquals(Phase.RUN, r.phase); assertEquals(left, r.left, 0f); assertEquals(body, r.body); assertTrue("$crashes", crashes > 0)
        r.patient = false; repeat(60 * 25) { r.step() }; assertNotEquals(Phase.RUN, r.phase)
    }
}

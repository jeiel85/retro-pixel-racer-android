package com.jeiel85.retropixelracer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonTest {
    @Test fun `each league is the same ten roads, faster`() { for (r in Season.ROUNDS.size until Season.TOTAL) { val a = Season.course(r - Season.ROUNDS.size); val b = Season.course(r); assertEquals(a.theme, b.theme); assertTrue(b.pace > a.pace) } }
    @Test fun `the race of a day is one for all, and another on another day`() {
        for (day in 20000..20200) { val a = Season.daily(day); val b = Season.daily(day); assertEquals(a.seed, b.seed); assertEquals(a.round, b.round); assertEquals(a.ride, b.ride); assertTrue(a.round >= 2 && a.ride !== Garage.RIDES[0]) }
        assertTrue((20000..20060).map { Season.daily(it).seed }.toSet().size == 61); assertTrue((20000..20060).map { Season.daily(it).ride.shape }.toSet().size >= 6)
    }
    @Test fun `ninety-nine line up, nobody inside another, and always with a way through`() {
        for (round in 0 until Season.TOTAL step 7) for (seed in 1..8) { val c = lineUp(Season.course(round), seed); assertEquals(99, c.size); for (i in c.indices) for (k in i + 1 until c.size) assertFalse("$round $seed: $i $k", kotlin.math.abs(c[i].s - c[k].s) < (c[i].long + c[k].long) / 2 && kotlin.math.abs(c[i].x - c[k].x) < (c[i].wide + c[k].wide) / 2)
            assertTrue(c.all { a -> c.filter { kotlin.math.abs(it.s - a.s) < 3f }.map { it.lane }.toSet().size < 3 }) }
    }
}

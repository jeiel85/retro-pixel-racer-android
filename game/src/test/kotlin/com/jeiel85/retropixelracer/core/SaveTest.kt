package com.jeiel85.retropixelracer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveTest {
    @Test fun `what is kept is read back`() {
        val s = Save(); s.earn(5000); assertTrue(s.buy(Gear.TURBO)); assertTrue(s.buy(Gear.TURBO)); assertTrue(s.buy(1)); s.note(0, 4, true, 12); s.noteDay(20815, 9, true, 3); s.move(750); val t = Save(s.line)
        assertEquals(s.line, t.line); assertEquals(5000 + 750 - Garage.cost(0) - Garage.cost(1) - Garage.RIDES[1].price, t.coins); assertEquals(2, t[Gear.TURBO]); assertEquals(1, t.ride); assertEquals(4, t.place(0)); assertEquals(9, t.today(20815)); assertEquals(0, t.today(20816)); assertEquals(12, t.chain); assertEquals(2, t.races)
    }
    @Test fun `a line that makes no sense is a new save`() {
        val good = Save().also { it.earn(100) }.line; val new = Save().line
        for (bad in listOf("", "x", "2;1;2", good.replace("3;100", "3;-5"), good.replace("3;100", "4;100"), good + ";1", good.replaceFirst("0,0,0,0", "0,0,0,9"), good.replaceFirst("0,0,0,0", "0,0,0"), good.replace("3;100", "3;99999999999"))) assertEquals(bad, new, Save(bad).line)
        assertEquals(100, Save(good).coins)
    }
    @Test fun `nothing is bought without the money, or twice`() {
        val s = Save(); assertFalse(s.buy(Gear.ENGINE)); assertFalse(s.buy(2)); assertFalse(s.use(2)); assertEquals(0, s.ride); s.earn(9_000_000); for (l in 0 until Garage.LEVELS) assertTrue(s.buy(Gear.ENGINE)); assertFalse(s.buy(Gear.ENGINE)); assertTrue(s.buy(2)); assertFalse(s.buy(2)); assertTrue(s.use(0)); assertEquals(0, s.ride)
    }
    @Test fun `a round is opened by a place among the ten`() {
        val s = Save(); assertTrue(s.open(0)); assertFalse(s.open(1)); s.note(0, 11, true, 0); assertFalse(s.open(1)); s.note(0, 1, false, 0); assertFalse(s.open(1)); s.note(0, 10, true, 0); assertTrue(s.open(1)); assertEquals(1, s.furthest); assertEquals(1, s.stars(0)); s.note(0, 40, true, 0); assertEquals(10, s.place(0)); assertTrue(s.note(0, 1, true, 0)); assertEquals(3, s.stars(0)); assertFalse(s.note(0, 1, true, 0))
        for (r in 0 until Season.TOTAL) s.note(r, 1, true, 0); assertEquals(Season.TOTAL - 1, s.furthest)
    }
    @Test fun `the race of the day keeps a place only when it was driven to its end`() {
        val s = Save(); assertFalse(s.noteDay(1, 2, false, 9)); assertEquals(0, s.today(1)); assertTrue(s.noteDay(1, 5, true, 0)); assertEquals(5, s.today(1)); assertFalse(s.noteDay(1, 1, false, 0)); assertEquals(5, s.today(1)); assertTrue(s.noteDay(1, 3, true, 0)); assertFalse(s.noteDay(1, 4, true, 0)); assertEquals(3, s.today(1)); assertTrue(s.noteDay(2, 60, true, 0)); assertEquals(60, s.today(2)); assertEquals(6, s.races); assertEquals(9, s.chain)
    }
    @Test fun `the old game's coins come over once`() { val s = Save(); s.move(300); s.move(300); assertEquals(300, s.coins); s.wipe(); assertEquals(0, s.coins); assertTrue(s.moved); s.move(300); assertEquals(0, s.coins); assertEquals(s.line, Save(s.line).line) }
    @Test fun `coins stay within bounds`() { val s = Save(); s.earn(Int.MAX_VALUE / 2); s.earn(9_999_999); assertEquals(9_999_999, s.coins); s.earn(-99_999_999); assertEquals(0, s.coins) }
}

package com.jeiel85.retropixelracer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveTest {
    /** A line as 2.0.0 wrote it: 4 kinds of gear, 8 rides, and the places of 5 leagues of 10 rounds in one row. Must be read for ever. */
    private val first = "3;4210;37;14;2,1,0,3;1,1,0,1,0,0,0,0;3;" + "1,2,3,4,5,6,7,8,9,10," + "3,1,8,40,0,0,0,0,0,0," + List(30) { 0 }.joinToString(",") + ";20815;9;1"
    @Test fun `a save of the first version is read whole`() {
        val s = Save(first); assertEquals(4210, s.coins); assertEquals(37, s.races); assertEquals(14, s.chain); assertEquals(listOf(2, 1, 0, 3), Gear.entries.take(4).map { s[it] }); assertEquals(listOf(0, 1, 3), Garage.RIDES.indices.filter { s.has(it) }); assertEquals(3, s.ride)
        val n = Season.ROUNDS.size; assertEquals((1..10).toList(), (0..9).map { s.place(it) }); assertEquals(listOf(3, 1, 8, 40, 0), (0..4).map { s.place(n + it) }); assertEquals(n + 3, s.furthest); assertEquals(9, s.today(20815)); assertTrue(s.moved)
        assertEquals(s.line, Save(s.line).line); assertEquals((0 until Season.TOTAL).map { s.place(it) }, Save(s.line).let { t -> (0 until Season.TOTAL).map { t.place(it) } })
    }
    @Test fun `places stay with their rounds when the season grows`() {
        val row = first.split(";")[7]; val new = Save(first).line.split(";")[7]; assertTrue('/' in new)
        for (s in listOf(row, new)) for ((leagues, rounds) in listOf(5 to 10, 5 to 12, 6 to 10, 7 to 13)) {
            val p = Save.readPlaces(s, leagues, rounds)!!; assertEquals(leagues * rounds, p.size); assertEquals((1..10).toList(), p.take(10)); assertEquals(listOf(3, 1, 8, 40), p.subList(rounds, rounds + 4)); assertEquals(55 + 52, p.sum())
        }
        assertEquals(null, Save.readPlaces(new, 4, 10)); assertEquals(null, Save.readPlaces(new, 5, 9))
        assertEquals(listOf(2, 1, 0, 0), Save.readNumbers("2,1", 4, 6)); assertEquals(null, Save.readNumbers("2,1,1", 2, 6)); assertEquals(null, Save.readNumbers("", 2, 6)); assertEquals(null, Save.readNumbers("7", 2, 6))
    }
    @Test fun `a save from when there was less is read, and the rest is new`() {
        val s = Save("3;500;4;6;1,2;1,0,1;2;1,5/9,3;0;0;1"); val n = Season.ROUNDS.size; assertEquals(500, s.coins); assertEquals(1, s[Gear.ENGINE]); assertEquals(2, s[Gear.INTAKE]); assertEquals(0, s[Gear.TIRES]); assertEquals(2, s.ride); assertTrue(s.has(2)); assertFalse(s.has(3))
        assertEquals(listOf(1, 5, 0), (0..2).map { s.place(it) }); assertEquals(listOf(9, 3, 0), (0..2).map { s.place(n + it) })
        // The new third round of the first league is open, the fourth is not, and what was driven in the second league still is.
        assertTrue(s.open(2)); assertFalse(s.open(3)); assertTrue(s.open(n)); assertTrue(s.open(n + 2)); assertFalse(s.open(n + 3)); assertEquals(n + 2, s.furthest)
    }
    @Test fun `what is kept is read back`() {
        val s = Save(); s.earn(5000); assertTrue(s.buy(Gear.TURBO)); assertTrue(s.buy(Gear.TURBO)); assertTrue(s.buy(1)); s.note(0, 4, true, 12); s.noteDay(20815, 9, true, 3); s.move(750); val t = Save(s.line)
        assertEquals(s.line, t.line); assertEquals(5000 + 750 - Garage.cost(0) - Garage.cost(1) - Garage.RIDES[1].price, t.coins); assertEquals(2, t[Gear.TURBO]); assertEquals(1, t.ride); assertEquals(4, t.place(0)); assertEquals(9, t.today(20815)); assertEquals(0, t.today(20816)); assertEquals(12, t.chain); assertEquals(2, t.races)
    }
    @Test fun `a line that makes no sense is a new save`() {
        val good = Save().also { it.earn(100) }.line; val new = Save().line; fun String.dropPlace() = split(";").toMutableList().also { it[7] = it[7].substringBeforeLast(",") }.joinToString(";")
        for (bad in listOf("", "x", "2;1;2", good.replace("3;100", "3;-5"), good.replace("3;100", "4;100"), good + ";1", good.replaceFirst("0,0,0,0", "0,0,0,9"), good.replaceFirst("0,0,0,0", "0,0,0,0,0"), good.replaceFirst("/", ","), good.replaceFirst("/", "/x,"), good.replace("/", "/0/"), first.dropPlace(), good.replace("3;100", "3;99999999999"))) assertEquals(bad, new, Save(bad).line)
        assertEquals(100, Save(good).coins)
    }
    @Test fun `a broken save is made good from the last one that was read`() {
        val a = Save().also { it.earn(100) }.line; val b = Save().also { it.earn(900) }.line; val new = Save().line
        for ((line, safe, right) in listOf(Triple(b, a, b), Triple("torn", a, a), Triple("", a, a), Triple(b, "torn", b), Triple("torn", first, Save(first).line))) { val s = Save.of(line, safe); assertEquals(right, s.line); assertTrue(s.whole) }
        for (safe in listOf("", "torn")) { val s = Save.of("torn", safe); assertEquals(new, s.line); assertFalse(s.whole) }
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

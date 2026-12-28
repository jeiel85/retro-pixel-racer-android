package com.jeiel85.retropixelracer.core

/** The four things that can be bettered for good. (Kept by their place in this list: new ones only at its end, none taken away.) */
enum class Gear { ENGINE, INTAKE, TIRES, TURBO }

/**
 * What is kept between races. Written as one line:
 * `3;coins;races;longest chain;gear,...;rides owned (0 or 1),...;the ride in use;best place of every round (0: not driven),... with a / between leagues;day of the last daily race;its best place;whether the old game's coins were taken over`.
 * A line of a version with fewer rides, gear, rounds or leagues is read too: what came later is not owned and not driven.
 */
class Save(line: String = "") {
    var coins = 0; private set
    var races = 0; private set
    var chain = 0; private set
    private val gear = IntArray(Gear.entries.size)
    private val own = IntArray(Garage.RIDES.size).also { it[0] = 1 }
    var ride = 0; private set
    private val places = IntArray(Season.TOTAL)
    var day = 0; private set
    var daily = 0; private set
    var moved = false; private set

    /** Whether the line could be read. (If not, this is a new save.) */
    var whole = false; private set
    init { read(line) }
    private fun read(line: String) {
        val p = line.split(";"); if (p.size != 11 || p[0] != "3") return
        val w = listOf(p[1], p[2], p[3], p[6], p[8], p[9], p[10]).map { it.toIntOrNull() ?: -1 }
        val g = readNumbers(p[4], gear.size, Garage.LEVELS) ?: return; val o = readNumbers(p[5], own.size, 1) ?: return; val r = readPlaces(p[7], Season.LEAGUES, Season.ROUNDS.size) ?: return
        // (All or nothing: a line that makes no sense is not half believed.)
        if (w.any { it < 0 } || w[3] >= own.size || (w[3] != 0 && o[w[3]] == 0)) return
        coins = w[0]; races = w[1]; chain = w[2]; ride = w[3]; day = w[4]; daily = w[5]; moved = w[6] == 1
        g.forEachIndexed { i, v -> gear[i] = v }; o.forEachIndexed { i, v -> if (v == 1) own[i] = 1 }; r.forEachIndexed { i, v -> places[i] = v }; whole = true
    }
    val line get() = "3;$coins;$races;$chain;${gear.joinToString(",")};${own.joinToString(",")};$ride;${places.toList().chunked(Season.ROUNDS.size).joinToString("/") { it.joinToString(",") }};$day;$daily;${if (moved) 1 else 0}"

    operator fun get(g: Gear) = gear[g.ordinal]
    fun has(r: Int) = own[r] == 1
    val tune get() = Tune(gear[0], gear[1], gear[2], gear[3])
    fun buy(g: Gear): Boolean { val l = this[g]; if (l >= Garage.LEVELS || coins < Garage.cost(l)) return false; coins -= Garage.cost(l); gear[g.ordinal]++; return true }
    fun buy(r: Int): Boolean { if (has(r) || coins < Garage.RIDES[r].price) return false; coins -= Garage.RIDES[r].price; own[r] = 1; ride = r; return true }
    fun use(r: Int): Boolean { if (!has(r)) return false; ride = r; return true }
    fun earn(n: Int) { coins = (coins + n).coerceIn(0, 9_999_999) }

    /** The best place in a round, 0 if it was not driven to an end that counts. */
    fun place(round: Int) = places[round]
    /** The first ten open the next round. One that was driven stays open, also when a later version puts new rounds before it. */
    fun open(round: Int) = round == 0 || places[round] > 0 || places[round - 1] in 1..PASS
    /** The furthest round that can be driven. */
    val furthest get() = (Season.TOTAL - 1 downTo 0).first { open(it) }
    fun stars(round: Int) = stars(places[round], places[round] in 1..PASS)

    /** A race is over. `through`: it was driven to its last gate. Says whether the place is better than any before in this round. */
    fun note(round: Int, rank: Int, through: Boolean, longest: Int): Boolean { races++; chain = maxOf(chain, longest); if (!through) return false; val before = places[round]; if (before == 0 || rank < before) places[round] = rank; return before == 0 || rank < before }
    /** The race of the day: like a round, only a race driven to its end leaves a place. */
    fun noteDay(today: Int, rank: Int, through: Boolean, longest: Int): Boolean { races++; chain = maxOf(chain, longest); if (!through) return false; val better = day != today || daily == 0 || rank < daily; if (better) { day = today; daily = rank }; return better }
    fun today(now: Int) = if (day == now) daily else 0
    /** What a player of the old game had is given once. */
    fun move(coins: Int) { if (moved) return; moved = true; earn(coins) }
    fun wipe() { val m = moved; own.fill(0); own[0] = 1; read(Save().line); moved = m }

    companion object {
        const val PASS = 10
        /** The save in `line`; or, if that cannot be read, the one in `safe`, which is the last line that could be. */
        fun of(line: String, safe: String) = Save(line).let { if (it.whole) it else Save(safe) }
        /** How 2.0.0 wrote the places: all of them in one row, ten rounds to a league, five leagues. */
        private const val ROW = 10
        private const val ROWS = 5
        /** Reads `n` numbers from 0 to `most`. Fewer are filled up with zeros (the table has grown since); more, or anything else, is null. */
        internal fun readNumbers(s: String, n: Int, most: Int): List<Int>? = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size <= n && it.all { v -> v in 0..most } }?.let { it + List(n - it.size) { 0 } }
        /** Reads the best places league by league, so that each stays with its own round when the leagues have become longer. */
        internal fun readPlaces(s: String, leagues: Int, rounds: Int): List<Int>? {
            val rows = if ('/' in s) s.split("/") else s.split(",").takeIf { it.size == ROW * ROWS }?.chunked(ROW) { it.joinToString(",") } ?: return null
            if (rows.size > leagues) return null
            return rows.flatMap { readNumbers(it, rounds, Rules.FIELD) ?: return null } + List((leagues - rows.size) * rounds) { 0 }
        }
        fun stars(rank: Int, through: Boolean) = if (!through) 0 else if (rank == 1) 3 else if (rank <= 3) 2 else if (rank <= PASS) 1 else 0
    }
}

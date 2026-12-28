package com.jeiel85.retropixelracer.core

/** The four things that can be bettered for good. */
enum class Gear { ENGINE, INTAKE, TIRES, TURBO }

/**
 * What is kept between races. Written as one line:
 * `3;coins;races;longest chain;gear,...;rides owned (0 or 1),...;the ride in use;best place of every round (0: not driven),...;day of the last daily race;its best place;whether the old game's coins were taken over`.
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

    init { read(line) }
    private fun read(line: String) {
        val p = line.split(";"); if (p.size != 11 || p[0] != "3") return
        fun numbers(s: String, n: Int, most: Int) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == n && it.all { v -> v in 0..most } }
        val w = listOf(p[1], p[2], p[3], p[6], p[8], p[9], p[10]).map { it.toIntOrNull() ?: -1 }
        val g = numbers(p[4], gear.size, Garage.LEVELS) ?: return; val o = numbers(p[5], own.size, 1) ?: return; val r = numbers(p[7], places.size, Rules.FIELD) ?: return
        // (All or nothing: a line that makes no sense is not half believed.)
        if (w.any { it < 0 } || w[3] >= own.size || (w[3] != 0 && o[w[3]] == 0)) return
        coins = w[0]; races = w[1]; chain = w[2]; ride = w[3]; day = w[4]; daily = w[5]; moved = w[6] == 1
        g.forEachIndexed { i, v -> gear[i] = v }; o.forEachIndexed { i, v -> if (v == 1) own[i] = 1 }; r.forEachIndexed { i, v -> places[i] = v }
    }
    val line get() = "3;$coins;$races;$chain;${gear.joinToString(",")};${own.joinToString(",")};$ride;${places.joinToString(",")};$day;$daily;${if (moved) 1 else 0}"

    operator fun get(g: Gear) = gear[g.ordinal]
    fun has(r: Int) = own[r] == 1
    val tune get() = Tune(gear[0], gear[1], gear[2], gear[3])
    fun buy(g: Gear): Boolean { val l = this[g]; if (l >= Garage.LEVELS || coins < Garage.cost(l)) return false; coins -= Garage.cost(l); gear[g.ordinal]++; return true }
    fun buy(r: Int): Boolean { if (has(r) || coins < Garage.RIDES[r].price) return false; coins -= Garage.RIDES[r].price; own[r] = 1; ride = r; return true }
    fun use(r: Int): Boolean { if (!has(r)) return false; ride = r; return true }
    fun earn(n: Int) { coins = (coins + n).coerceIn(0, 9_999_999) }

    /** The best place in a round, 0 if it was not driven to an end that counts. */
    fun place(round: Int) = places[round]
    /** The first ten open the next round. */
    fun open(round: Int) = round == 0 || places[round - 1] in 1..PASS
    /** The furthest round that can be driven. */
    val furthest: Int get() { var r = 0; while (r < Season.TOTAL - 1 && open(r + 1)) r++; return r }
    fun stars(round: Int) = stars(places[round], places[round] in 1..PASS)

    /** A race is over. `through`: it was driven to its last gate. Says whether the place is better than any before in this round. */
    fun note(round: Int, rank: Int, through: Boolean, longest: Int): Boolean { races++; chain = maxOf(chain, longest); if (!through) return false; val before = places[round]; if (before == 0 || rank < before) places[round] = rank; return before == 0 || rank < before }
    /** The race of the day: like a round, only a race driven to its end leaves a place. */
    fun noteDay(today: Int, rank: Int, through: Boolean, longest: Int): Boolean { races++; chain = maxOf(chain, longest); if (!through) return false; val better = day != today || daily == 0 || rank < daily; if (better) { day = today; daily = rank }; return better }
    fun today(now: Int) = if (day == now) daily else 0
    /** What a player of the old game had is given once. */
    fun move(coins: Int) { if (moved) return; moved = true; earn(coins) }
    fun wipe() { val m = moved; read("3;0;0;0;${List(gear.size) { 0 }.joinToString(",")};${List(own.size) { if (it == 0) 1 else 0 }.joinToString(",")};0;${List(places.size) { 0 }.joinToString(",")};0;0;${if (m) 1 else 0}"); own.fill(0); own[0] = 1 }

    companion object {
        const val PASS = 10
        fun stars(rank: Int, through: Boolean) = if (!through) 0 else if (rank == 1) 3 else if (rank <= 3) 2 else if (rank <= PASS) 1 else 0
    }
}

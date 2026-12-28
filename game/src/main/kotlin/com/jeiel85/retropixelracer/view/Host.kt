package com.jeiel85.retropixelracer.view

/** What the game asks of whatever it runs on. */
interface Host {
    val version: String
    val korean: Boolean
    val trade: Trade
    /** Days since 1970 where the player is. */
    val today: Int
    /** Coins a player of the old game (up to 1.5) is owed: what was left and what had been spent. */
    fun old(): Int = 0
    fun read(name: String): String
    fun write(name: String, value: String)
    fun open(url: String)
    fun knock(ms: Int, strength: Float)
    /** Leaves the game (the back key on the title). */
    fun leave()
    /** Told what happens, in a build that can be debugged (for tools/play.py). */
    fun tell(words: String) {}
}

/** Ads, and the one thing sold: having none. */
interface Trade {
    /** Whether the ads are bought off. */
    val free: Boolean
    /** Whether an ad that gives something can be shown now. */
    val ready: Boolean
    /** Shows one; `then` is told whether it was watched to its reward. */
    fun watch(then: (Boolean) -> Unit)
    /** A race was driven to its end. */
    fun finished()
    /** Between two races: an ad if one is due, then `then`. */
    fun between(then: () -> Unit)
    /** What taking the ads away costs ("" if it cannot be bought now). */
    val price: String
    fun buy()
    fun restore()
    /** Whether the player may change what was agreed to about ads, and the way there. */
    val asks: Boolean get() = false
    fun ask() {}
}

/** Where there is no shop and there are no ads. */
class Bare(override val version: String = "", private val quiet: Boolean = true, override val korean: Boolean = true, override val today: Int = 20815) : Host {
    private val kept = HashMap<String, String>()
    override val trade = object : Trade {
        override val free = false; override val ready = true
        override fun watch(then: (Boolean) -> Unit) = then(true)
        override fun finished() {}
        override fun between(then: () -> Unit) = then()
        override val price = if (korean) "₩4,400" else "$2.99"
        override fun buy() {}
        override fun restore() {}
    }
    override fun read(name: String) = kept[name].orEmpty()
    override fun write(name: String, value: String) { kept[name] = value }
    override fun open(url: String) { if (!quiet) println(url) }
    override fun knock(ms: Int, strength: Float) {}
    override fun leave() {}
}

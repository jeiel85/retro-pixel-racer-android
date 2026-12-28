package com.jeiel85.retropixelracer

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.jeiel85.retropixelracer.view.Bare
import com.jeiel85.retropixelracer.view.Game
import com.jeiel85.retropixelracer.view.Over
import com.jeiel85.retropixelracer.view.Place

/** The save of a player who has been about for a while. */
internal fun played(places: List<Int>, coins: Int = 4280) = "3;$coins;41;23;2,3,1,2;1,1,1,0,0,0,0,0;2;${(places + List(50) { 0 }).take(50).joinToString(",")};0;0;1"

/**
 * No words: the game in a window (hold and drag, or space and the arrows).
 * "film <folder> <round> <seed> <from> <until> <every> [new]": the game drives itself without a window; what is seen between two moments (seconds from the start) is saved every so many seconds. SIZE=1080x2400 in the environment: another screen. "new": as in the very first race.
 * "pages <folder> [en]": every screen once.
 * "look ..." (Look.kt): the road alone. "bots", "crashes", "trace" (Bench.kt): hands of different skill, in numbers. "monkey <seed> <minutes>" (Monkey.kt): everything pressed at random, for so many minutes of play.
 */
fun main(args: Array<String>) {
    if (args.isEmpty()) { val c = Lwjgl3ApplicationConfiguration(); c.setTitle("Retro Pixel Racer"); c.setWindowedMode(540, 1080); c.setForegroundFPS(60); Lwjgl3Application(Game(Bare("desktop", false)), c); return }
    val rest = args.drop(1)
    when (args[0]) { "bots" -> bench(rest); "trace" -> trace(rest); "crashes" -> crashes(rest); "look" -> look(rest); "film" -> film(rest); "pages" -> pages(rest); "monkey" -> monkey(rest); else -> error("what is ${args[0]}?") }
}

/** Takes one of the parts that are offered, after a look at them. */
internal class Chooser(private val game: Game) {
    private var wait = 0f; private var n = 0
    fun step(dt: Float) { if (game.over != Over.PICK) { wait = 0f; return }; wait += dt; if (wait > 1.4f) { wait = 0f; val at = game.ui.places.split("|").filter { it.startsWith("part ") }; if (at.isNotEmpty()) game.ui.tap(at[n++ % at.size].substringBeforeLast(":")) } }
}

private fun film(a: List<String>) {
    val fresh = "new" in a; val host = Bare("2.0.0").also { if (!fresh) { it.write("save", played(List(12) { 1 })); it.write("taught", "yes") } }; val game = Game(host).also { it.tick = 1f / 60; it.wide = SIZE[0]; it.tall = SIZE[1]; it.seed = a[2].toInt() }; val from = a[3].toFloat(); val until = a[4].toFloat(); val every = a[5].toFloat()
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            fun wait(p: () -> Boolean) { var k = 0; while (!p()) { game.render(); check(k++ < 900) { "stuck at ${game.place} ${game.over}" } } }
            wait { game.place == Place.TITLE }; repeat(30) { game.render() }; game.start(a[1].toInt()); wait { game.place == Place.RACE && game.run != null }; game.drives = true
            var t = 0f; var next = from; var n = 0; val hand = Chooser(game); val r = game.run!!.race
            while (t < until && game.over != Over.RESULT) { hand.step(1f / 60); game.render(); if (t >= next) { next += every; shoot(game.kit, "${a[0]}/%03d.png".format(n++)) }; t += 1f / 60 }
            if (game.over == Over.RESULT) { repeat(156) { game.render() }; shoot(game.kit, "${a[0]}/%03d.png".format(n++)) }
            println("$n pictures; %.0f s, ${r.phase}, place ${r.rank}, thrown ${r.thrown}, longest ${r.longest}, coins ${r.money}, gl ${Gdx.gl.glGetError()}".format(t)); Gdx.app.exit()
        }
    }, hidden())
}

private fun pages(a: List<String>) {
    val korean = "en" !in a; val host = Bare("2.0.0", korean = korean).also { it.write("save", played(listOf(1, 3, 8))); it.write("taught", "yes") }; val game = Game(host).also { it.tick = 1f / 60; it.wide = SIZE[0]; it.tall = SIZE[1]; it.seed = 5 }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            var n = 0; val hand = Chooser(game); fun wait(s: Float) { var t = 0f; while (t < s) { game.render(); t += 1f / 60 } }
            fun shot(name: String, after: Float) { wait(after); shoot(game.kit, "${a[0]}/%02d-$name.png".format(n++)) }
            fun until(s: Float, p: () -> Boolean) { var t = 0f; while (!p() && t < s) { game.render(); t += 1f / 60 } }
            shot("logo", .8f); until(9f) { game.place == Place.TITLE }; shot("title", 1.6f); game.ui.tap("after"); shot("locked", 1.4f); game.ui.tap("before"); wait(1f); game.ui.tap("garage"); shot("garage", 1.6f); game.ui.tap("after"); shot("garage2", 1f); game.back(); wait(1.5f)
            game.open(Over.SETTINGS); shot("settings", .3f); game.open(Over.CREDITS); shot("credits", .3f); game.open(Over.WIPE); shot("wipe", .3f); game.open(Over.NONE)
            game.start(1); until(3f) { game.run != null }; shot("grid", 1.2f); game.drives = true; until(60f) { game.over == Over.PICK || game.over == Over.LOST }; shot("pick", .7f); game.open(Over.PAUSE); shot("pause", .3f); game.open(Over.PICK)
            until(130f) { hand.step(1f / 60); game.over == Over.RESULT || game.over == Over.LOST }; if (game.over == Over.LOST) { shot("lost", 1.2f); game.ui.tap("end") }; shot("result", 2.6f)
            game.start(0); wait(4f); game.drives = false; until(40f) { game.over == Over.LOST || game.over == Over.RESULT }; if (game.over == Over.LOST) { shot("out", 1.2f); game.ui.tap("end"); shot("result2", 2.6f) }
            println("$n pages, gl ${Gdx.gl.glGetError()}"); Gdx.app.exit()
        }
    }, hidden())
}

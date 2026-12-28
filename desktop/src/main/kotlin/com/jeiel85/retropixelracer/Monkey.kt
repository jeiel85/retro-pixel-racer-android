package com.jeiel85.retropixelracer

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Audio
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.files.FileHandle
import com.jeiel85.retropixelracer.core.Phase
import com.jeiel85.retropixelracer.core.Save
import com.jeiel85.retropixelracer.view.Bare
import com.jeiel85.retropixelracer.view.Game
import com.jeiel85.retropixelracer.view.Host
import com.jeiel85.retropixelracer.view.Over
import com.jeiel85.retropixelracer.view.Place
import com.jeiel85.retropixelracer.view.Trade
import kotlin.random.Random

/** A phone whose ads end only some time after they were asked for, watched to the end or not, as they do on Android. */
private class Zoo(private val rng: Random, paid: Boolean, private val bare: Bare) : Host by bare {
    val due = ArrayDeque<() -> Unit>()
    override val trade = object : Trade by bare.trade {
        override val free = paid
        override val ready get() = rng.nextFloat() < .9f
        override fun watch(then: (Boolean) -> Unit) { val got = rng.nextFloat() < .8f; due += { then(got) } }
        override fun between(then: () -> Unit) { if (free) then() else due += then }
    }
}

/** "monkey <seed> <minutes>": presses every button there is and drags over the screen at random. Ends with an error (and what was done last) when the game breaks, asks for a sound that is not there, leaves nothing to press, or keeps a save that cannot be read back. */
internal fun monkey(a: List<String>) {
    val seed = a[0].toInt(); val minutes = a[1].toFloat(); val rng = Random(seed)
    val bare = Bare("0", korean = seed % 2 == 0).also { if (seed % 3 != 0) { it.write("save", played(List(20) { 1 + it % 9 }, 60_000)); it.write("taught", "yes") } }; val host = Zoo(rng, seed % 4 == 0, bare)
    val game = Game(host).also { it.tick = 1f / 60; it.wide = SIZE[0]; it.tall = SIZE[1]; it.seed = seed }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun create() { val real = Gdx.audio; Gdx.audio = object : Audio by real { override fun newSound(file: FileHandle): Sound { check(file.exists()) { "no sound $file" }; return real.newSound(file) } }; game.create() }
        override fun render() {
            val done = ArrayDeque<String>(); val pressed = java.util.TreeMap<String, Int>(); val seen = sortedSetOf<String>(); var t = 0f; var empty = 0f; var until = -1f; val ends = java.util.TreeMap<String, Int>(); var last: Any? = null
            fun frames(n: Int) = repeat(n) {
                game.render(); t += game.tick; seen += if (game.over == Over.NONE) "${game.place}" else "${game.place}/${game.over}"; val r = game.run?.race
                if (game.over == Over.RESULT && last !== r) { last = r; ends.merge("${r?.phase}", 1, Int::plus) }; if (game.over == Over.RESULT) check(r != null && r.phase > Phase.PICK) { "a result while ${r?.phase}" }
                if (r != null) check(r.rank in 1..100 && r.x.isFinite() && r.v.isFinite()) { "rank ${r.rank} x ${r.x} v ${r.v}" }
                empty = if (game.ui.places.isEmpty() && game.place != Place.LOGO && game.over != Over.NONE) empty + game.tick else 0f; check(empty < 5f) { "nothing to press for 5 seconds" }
            }
            fun say(s: String) { done += "%.1f ${game.place} ${game.over}: $s".format(t); if (done.size > 25) done.removeFirst() }
            fun x(f: Float) = (f * game.wide).toInt()
            fun y(f: Float) = (f * game.tall).toInt()
            val hand = Gdx.input.inputProcessor; var self = false
            fun press(fx: Float, fy: Float) { hand.touchDown(x(fx), y(fy), 0, 0); frames(rng.nextInt(1, 6)); hand.touchUp(x(fx), y(fy), 0, 0); frames(rng.nextInt(1, 20)) }
            fun drag() {
                val p = if (rng.nextFloat() < .1f) 1 else 0; var ax = rng.nextFloat(); var ay = rng.nextFloat(); say("drag %.2f,%.2f".format(ax, ay)); hand.touchDown(x(ax), y(ay), p, 0); frames(1)
                repeat(rng.nextInt(1, 6)) { val bx = (ax + rng.nextFloat() * .5f - .25f).coerceIn(0f, 1f); val by = rng.nextFloat(); val n = rng.nextInt(1, 50); for (k in 1..n) { hand.touchDragged(x(ax + (bx - ax) * k / n), y(ay + (by - ay) * k / n), p); frames(1) }; ax = bx; ay = by }
                if (rng.nextFloat() < .05f) hand.touchCancelled(x(ax), y(ay), p, 0) else hand.touchUp(x(ax), y(ay), p, 0); frames(rng.nextInt(1, 10))
            }
            try {
                while (t < minutes * 60) {
                    // (While an ad is shown the game is stopped; its answer comes when it goes on.)
                    if (host.due.isNotEmpty() && until < 0f) until = t + if (rng.nextFloat() < .1f) 6f else rng.nextFloat()
                    if (host.due.isNotEmpty() && t >= until) { until = -1f; say("ad"); game.pause(); game.resume(); host.due.removeFirst()(); frames(1); continue }
                    val r = rng.nextFloat(); val spots = game.ui.places.split("|").filter { ':' in it }; val racing = game.place == Place.RACE && game.over == Over.NONE
                    when {
                        r < .008f -> { say("back"); hand.keyDown(Input.Keys.BACK); frames(3) }
                        r < .012f -> { say("pause"); game.pause(); game.resume(); frames(3) }
                        r < .016f -> { val (w, h) = listOf(540 to 1200, 540 to 960, 800 to 1280, 1080 to 2400).random(rng); say("size $w x $h"); game.wide = w; game.tall = h; game.resize(w, h); frames(2) }
                        r < .020f -> { game.tick = if (game.tick > .02f) 1f / 60 else 1f / 20 }
                        // (Now and then somebody who can drive takes the wheel for a while: so that the late screens are seen too.)
                        racing && r < .05f -> { self = !self; game.drives = self; say("drives $self"); frames(rng.nextInt(60, 900)) }
                        racing && self && r < .8f -> frames(rng.nextInt(30, 300))
                        spots.isNotEmpty() && (!racing || r < .06f) -> { val s = spots.random(rng); val id = s.substringBeforeLast(":"); val (fx, fy) = s.substringAfterLast(":").split(",").map { it.toFloat() }; say("press $id"); pressed.merge(id, 1, Int::plus); press(fx, fy) }
                        r < .3f -> { val fx = rng.nextFloat(); val fy = rng.nextFloat(); say("tap %.2f,%.2f".format(fx, fy)); press(fx, fy) }
                        else -> drag()
                    }
                }
                val line = bare.read("save"); check(Save(line).line == line) { "a save that is not read back: $line" }
            } catch (e: Throwable) { println("BROKEN at %.1f s, seed $seed, ${game.place} ${game.over}: $e".format(t)); e.stackTrace.take(6).forEach { println("    at $it") }; done.forEach { println("  $it") }; Gdx.app.exit(); return }
            println("whole after ${minutes.toInt()} minutes, seed $seed, gl ${Gdx.gl.glGetError()}; seen ${seen.joinToString(" ")}; races ended $ends; pressed ${pressed.entries.joinToString(", ") { "${it.key} ${it.value}" }}"); Gdx.app.exit()
        }
    }, hidden())
}

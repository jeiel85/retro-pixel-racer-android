package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Align
import com.jeiel85.retropixelracer.core.Event
import com.jeiel85.retropixelracer.core.Phase
import com.jeiel85.retropixelracer.core.Race
import com.jeiel85.retropixelracer.core.Rules
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** What stands before the road while one drives: the place, the time to the next gate, the tow, the chain. */
class Hud(private val kit: Kit, private val ui: Ui, private val feel: Feel, private val scene: Scene) {
    private class Word(val text: String, val face: Face, val color: Color, var x: Float, var y: Float, val rise: Float, val life: Float) { var age = 0f }
    private val words = ArrayList<Word>()
    private val p = Vector3(); private var time = 0f
    private var shown = 100f; private var bump = 0f; private var pop = 0f; private var chain = 0; private var hold = 0f; private var paid = 0; private var beep = 9; private var hurt = 0f; private var body = scene.race.body
    /** The first races: what a hand can do is said once, when it matters. */
    var teach = false; private var launches = 0; private var moved = 0f; private var gassed = 0f
    /** Asked by the game: slow down, the player is to see the moment to pull out. */
    val wantsSlow get() = teach && launches == 0 && scene.race.tow != null && scene.race.charge > .6f && scene.race.gap < 8.5f
    val taught get() = launches >= 3 || lessons > 60f
    private var lessons = 0f
    /** The clock is not shown before it runs; then it drops in. */
    private var clock = 0f

    private fun say(s: String, f: Face, c: Color, x: Float, y: Float, rise: Float = 24f, life: Float = .8f) { words += Word(s, f, c, x, y, rise, life); if (words.size > 12) words.removeAt(0) }
    private fun me(up: Float = 1.6f) = scene.spot(scene.race.s, scene.race.x, up, p)
    fun happen(e: Event) {
        val r = scene.race
        when (e) {
            Event.Go -> say(Words.go, Face.BIG, Ink.GOLD, ui.w / 2, ui.h * .62f, 16f, .9f)
            is Event.Launch -> { launches++; if (e.perfect && me(3f)) say(Words.perfect, Face.BIG, Ink.WHITE, p.x, p.y, 40f, .7f) }
            is Event.Hit -> { pop = 1f; if (scene.spot(e.car.s, e.car.x, 2f, p)) say("${e.car.id + 1}", Face.MID, if (e.by == null) Ink.GOLD else Ink.ORANGE, p.x, p.y, 46f, .55f) }
            is Event.Pass -> pop = 1f
            is Event.Crash -> hurt = 1f
            is Event.Chain -> { hold = 1.5f; paid = e.money; chain = e.cars }
            is Event.Lost -> bump = -1f
            is Event.Through -> say(Words.cut(r.cut), Face.MID, Ink.WHITE, ui.w / 2, ui.h * .6f, 10f, 1f)
            else -> Unit
        }
    }
    fun step(dt: Float) {
        time += dt; val r = scene.race; for (w in words) w.age += dt; words.removeAll { it.age > it.life }; pop = max(0f, pop - dt * 5f); bump *= max(0f, 1 - dt * 6f); hold -= dt; hurt = max(0f, hurt - dt * 1.5f)
        val b = shown; shown += (r.rank - shown) * min(1f, dt * 18f); if (abs(r.rank - shown) < .5f) shown = r.rank.toFloat(); if (shown < b - .01f) bump = 1f
        if (r.chain > 0) { chain = r.chain; paid = 0; hold = max(hold, .35f) }; if (r.gas) gassed += dt; moved += abs(r.vx) * dt; if (r.body != body) body = r.body
        if (teach && r.phase == Phase.RUN) lessons += dt; if (r.patient) clock = 0f else { if (clock == 0f && lessons > 0f) feel.sound("gate", .7f); clock = min(1f, clock + dt * 4f) }
        if (r.phase == Phase.RUN && !r.patient) { val n = ceil(r.left).toInt(); if (n in 1..3 && n < beep) feel.sound("tick", .7f, if (n == 1) 1.3f else 1f); beep = n }
    }

    fun draw(show: Float) {
        val r = scene.race; val top = ui.high + (1 - show) * 90f; val go = r.phase != Phase.GRID
        // Around the car: how full the tow is, and the car it holds.
        if (r.phase == Phase.RUN) tow()
        // The place, as large as can be.
        val n = "${shown.toInt().coerceIn(1, 100)}"; val jump = bump * 3f; val c = if (bump > .25f) Ink.GOLD else Ink.WHITE; val w = kit.write(n, 8f, top - 23f + jump, Face.HUGE, c, Align.left, Ink.NIGHT); if (Words.korean) kit.write(Words.place, 11f + w, top - 34f + jump, Face.MID, c, Align.left, Ink.NIGHT) else kit.write("/100", 11f + w, top - 38f, Face.TEXT, Ink.CREAM, Align.left, Ink.NIGHT)
        for (i in 0 until r.most) kit.draw(kit.icon(if (i < r.body) "heart" else "noheart"), 15f + i * 15f, top - 59f + (if (hurt > 0f) sin(time * 50f) * 2f * hurt else 0f))
        ladder(top - 76f)
        // The gate ahead: how long, and among how many one has to be.
        val x = ui.w - 36f; if (go && !r.patient) { val top = top + (1 - clock) * (1 - clock) * 70f
            val safe = r.rank <= r.cut; val hurry = !safe && r.left < 6f; val on = !hurry || (time * 6f).toInt() % 2 == 0; val label = if (r.last) Words.finish else Words.cut(r.cut); val wide = max(64f, kit.wide(label, Face.BOLD) + 14f)
            kit.plate(x - wide, top - 19f, wide, 19f, if (safe || r.last) Ink.GREEN else if (on) Ink.RED else Ink.DEEP, 2f); kit.write(label, x - wide / 2, top - 8.5f, Face.BOLD, Ink.WHITE)
            val s = max(0f, r.left); val t = if (s < 10f) "%.1f".format(java.util.Locale.ROOT, s) else "${s.toInt()}"; kit.write(t, x, top - 33f, Face.BIG, if (hurry && on) Ink.RED else if (s < 4f) Ink.GOLD else Ink.WHITE, Align.right, Ink.NIGHT)
        }
        // The chain.
        if (hold > 0f && chain >= 2) { val y = ui.h * .69f + pop * 4f; val k = if (chain >= 15) Ink.RED else if (chain >= 8) Ink.ORANGE else if (chain >= 4) Ink.GOLD else Ink.WHITE; kit.write(Words.cars(chain), ui.w / 2, y, Face.BIG, if (pop > .6f) Ink.WHITE else k, edge = Ink.NIGHT); if (paid > 0) { val q = kit.wide("+$paid", Face.BOLD) + 16f; kit.draw(kit.icon("coin"), ui.w / 2 - q / 2 + 6f, y - 23f); kit.write("+$paid", ui.w / 2 - q / 2 + 16f, y - 23f, Face.BOLD, Ink.GOLD, Align.left, Ink.NIGHT) } }
        for (q in words) { val u = q.age / q.life; val out = if (u > .7f) (1 - u) / .3f else 1f; kit.write(q.text, q.x.coerceIn(20f, ui.w - 20f), q.y + q.rise * (1 - (1 - u) * (1 - u)), q.face, q.color, edge = Ink.NIGHT, alpha = out) }
        if (teach) lesson()
    }
    /** All hundred places as a line from the bottom to the top, with the gates still to come. */
    private fun ladder(top: Float) {
        val r = scene.race; val tall = 118f; val x = 13f; fun y(place: Float) = top - tall * (place - 1) / 99f
        kit.box(x - 2, top - tall - 2, 5f, tall + 4, Ink.NIGHT, .75f); kit.box(x - 1, top - tall - 1, 3f, tall * (100 - shown) / 99f + 1, Ink.GOLD); for (c in r.course.cuts) kit.box(x - 3, y(c.toFloat()), 7f, 1f, if (r.rank <= c) Ink.GOLD else Ink.WHITE)
        kit.write("1", x + 8, top, Face.SMALL, Ink.CREAM, Align.left, Ink.NIGHT); val m = y(shown); kit.box(x + 4, m - 2, 2f, 5f, Ink.NIGHT); kit.box(x + 3, m - 1, 5f, 3f, Ink.RED); if (!r.last && r.rank > r.cut) kit.write("${r.cut}", x + 8, y(r.cut.toFloat()), Face.SMALL, Ink.WHITE, Align.left, Ink.NIGHT)
    }
    private fun tow() {
        val r = scene.race; val t = r.tow; val full = r.charge >= 1f; val blink = (time * 12f).toInt() % 2 == 0
        if (r.charge > .02f && scene.spot(r.s - 2.6f, r.x, 0f, p)) { // ten cells under the car
            val n = 10; val cw = 6f; val x0 = kotlin.math.floor(p.x - n * cw / 2); val y = kotlin.math.floor(p.y - 9f); kit.box(x0 - 2, y - 2, n * cw + 3, 10f, Ink.NIGHT); for (i in 0 until n) { val on = r.charge * n > i + .01f; kit.box(x0 + i * cw, y, cw - 1, 6f, if (!on) Ink.STEEL else if (full) (if (blink) Ink.WHITE else Ink.ORANGE) else if (i >= 5) Ink.GOLD else Ink.CREAM) }
        }
        if (r.hot && scene.spot(r.s - 2.6f, r.x, 0f, p)) { val wide = 60f; val u = (r.heat / max(.1f, r.heatWhole)).coerceIn(0f, 1f); val x0 = kotlin.math.floor(p.x - wide / 2); val y = kotlin.math.floor(p.y - 9f); kit.box(x0 - 2, y - 2, wide + 4, 10f, Ink.NIGHT); kit.box(x0, y, wide * u, 6f, if (u < .3f && blink) Ink.WHITE else Ink.RED); kit.box(x0, y + 3, wide * u, 3f, Ink.ORANGE) }
        if (t != null && r.charge > .15f && scene.spot(t.s - t.long / 2, t.x, .75f, p)) { // corners that close round the car in front
            val near = r.gap < Rules.PERFECT_GAP; val a = 15f + 400f / p.z + (1 - r.charge) * 12f; val b = a * .72f; val c = if (full && near) (if (blink) Ink.WHITE else Ink.RED) else if (full) Ink.GOLD else Ink.CREAM; val x = p.x; val y = p.y
            for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) { val cx = x + sx * a; val cy = y + sy * b; val l = 7f; val x0 = if (sx < 0) cx else cx - l; val y0 = if (sy < 0) cy else cy - l; kit.box(x0 - 1, cy - 1, l + 2, 4f, Ink.NIGHT, .8f); kit.box(cx - (if (sx < 0) 1 else 1), y0 - 1, 4f, l + 2, Ink.NIGHT, .8f); kit.box(x0, cy, l, 2f, c); kit.box(cx, y0, 2f, l + (if (sy < 0) 0f else 2f), c) }
            if (full && near) kit.write(Words.now, x, y + b + 14f, Face.BIG, if (blink) Ink.WHITE else Ink.GOLD, edge = Ink.NIGHT)
        }
    }
    private fun lesson() {
        val r = scene.race; if (r.phase != Phase.RUN && r.phase != Phase.GRID || r.ghost > 0f) return
        val s = when { !r.gas && gassed < 1.2f -> Words.hold; moved < 3f -> Words.drag; launches > 2 -> ""; r.tow != null && r.charge > .45f -> Words.pull; !r.gas && r.phase == Phase.RUN && gassed > 4f -> Words.hold; launches < 3 && r.tow == null && !r.hot -> Words.behind; else -> "" }
        if (s.isEmpty()) return; val y = ui.low + 46f; val wide = kit.wide(s, Face.BOLD) + 20f; kit.plate(ui.w / 2 - wide / 2, y - 12f, wide, 24f, Ink.NIGHT, 0f, light = false); kit.write(s, ui.w / 2, y, Face.BOLD, if (s == Words.pull && (time * 8f).toInt() % 2 == 0) Ink.GOLD else Ink.WHITE)
    }
}

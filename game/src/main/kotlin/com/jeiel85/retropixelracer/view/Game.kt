package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.utils.Align
import com.jeiel85.retropixelracer.core.Bot
import com.jeiel85.retropixelracer.core.Driver
import com.jeiel85.retropixelracer.core.Event
import com.jeiel85.retropixelracer.core.Garage
import com.jeiel85.retropixelracer.core.Gear
import com.jeiel85.retropixelracer.core.Part
import com.jeiel85.retropixelracer.core.Phase
import com.jeiel85.retropixelracer.core.Race
import com.jeiel85.retropixelracer.core.Rules
import com.jeiel85.retropixelracer.core.Save
import com.jeiel85.retropixelracer.core.Season
import com.jeiel85.retropixelracer.core.Shape
import com.jeiel85.retropixelracer.core.Tune
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Place { LOGO, TITLE, GARAGE, RACE }
/** What lies over the place. */
enum class Over { NONE, PAUSE, PICK, LOST, RESULT, SETTINGS, CREDITS, WIPE }

/** The whole game: which screen is up, what its buttons do, and what is remembered. The same on a phone and in the window that its pictures are taken from. */
class Game(private val host: Host) : ApplicationAdapter() {
    lateinit var kit: Kit; private set
    lateinit var ui: Ui; private set
    private lateinit var ears: Ears; private lateinit var stage: Stage; private lateinit var room: Room
    lateinit var save: Save; private set
    /** A race and all that shows it. `round` -1: the race of the day. */
    class Run(val race: Race, val scene: Scene, val hud: Hud, val round: Int)
    var run: Run? = null; private set
    private var show: Run? = null; private var showing = Driver(Bot.SKILLED, 1)
    var place = Place.LOGO; private set
    var over = Over.NONE; private set
    private var since = 0f; private var opened = 0f; private var time = 0f
    /** Set where time is given by hand (pictures): the length of a frame, and a size of its own. */
    var tick = 0f
    var wide = 0; var tall = 0
    /** A seed for every race (0: any). */
    var seed = 0
    /** Whether the car drives by itself (a debug build that is being tried by a script). */
    var drives = false
    private var driver = Driver(Bot.SKILLED, 1)
    private var round = 0; private var rest = 0f; private var still = 0f; private var ease = 1f; private var held = false
    private var turns = 0; private var offers = listOf<Part>(); private var result = 0f; private var record = false; private var doubled = false; private var counted = 0f; private var before = 0; private var after = -1f; private var asked = false
    private var car = 0; private var shownCoins = 0f; private var given = 0
    private var curtain = 1f; private var closing: (() -> Unit)? = null; private var told = ""; private var placed = ""

    override fun create() {
        Words.korean = host.korean; kit = Kit(); ears = Ears(host); ui = Ui(kit, ears); fit(); stage = Stage(kit); room = Room(stage); save = Save.of(host.read("save"), host.read("safe")); if (save.whole) { host.write("safe", save.line); keep() }
        ears.sounds = host.read("sound") != "off"; ears.music = host.read("music") != "off"; ears.shakes = host.read("feel") != "off"
        if (!save.moved) { given = host.old(); save.move(given); keep() }; round = save.furthest; car = save.ride; shownCoins = save.coins.toFloat(); Gdx.input.setCatchKey(Input.Keys.BACK, true); Gdx.input.inputProcessor = Hand()
    }
    private inner class Hand : InputAdapter() {
        private var from = 0f; private var last = 0f; private var slid = false; private var button = false
        private fun px(x: Int) = x / kit.scale.toFloat(); private fun py(y: Int) = kit.h - y / kit.scale.toFloat()
        override fun touchDown(x: Int, y: Int, pointer: Int, b: Int): Boolean {
            host.tell("touch $x,$y"); if (pointer != 0) return true; if (place == Place.LOGO) { since = max(since, 9f); return true }; if (closing != null) return true
            from = px(x); last = from; slid = false; button = ui.down(px(x), py(y)); if (!button && place == Place.RACE && over == Over.NONE) held = true; return true
        }
        override fun touchDragged(x: Int, y: Int, pointer: Int): Boolean {
            if (pointer != 0) return true; val a = px(x)
            if (held) { run?.race?.let { it.aim = (it.aim + (a - last) / min(kit.w, 300) * 17f).coerceIn(-Rules.EDGE + .9f, Rules.EDGE - .9f) } } else if (over == Over.NONE && !slid && abs(a - from) > 34f && (place == Place.TITLE || place == Place.GARAGE)) { slid = true; ui.forget(); if (place == Place.TITLE) turn(if (a < from) 1 else -1) else browse(if (a < from) 1 else -1) }
            last = a; return true
        }
        override fun touchUp(x: Int, y: Int, pointer: Int, b: Int): Boolean { if (pointer == 0) { if (!held && !slid) ui.up(px(x), py(y)); held = false; button = false }; return true }
        override fun touchCancelled(x: Int, y: Int, pointer: Int, b: Int): Boolean { if (pointer == 0) { held = false; ui.forget() }; return true }
        override fun keyDown(key: Int): Boolean { when (key) { Input.Keys.BACK, Input.Keys.ESCAPE -> if (closing == null) back(); Input.Keys.ENTER -> if (place == Place.TITLE && over == Over.NONE) start(round); else -> return false }; return true }
    }
    private fun fit() { val w = if (wide > 0) wide else Gdx.graphics.width; val h = if (tall > 0) tall else Gdx.graphics.height; if (w == 0 || h == 0) return; kit.resize(w, h); ui.fit(if (wide > 0) h / 24 else Gdx.graphics.safeInsetTop, if (wide > 0) h / 60 else Gdx.graphics.safeInsetBottom) }
    override fun resize(width: Int, height: Int) = fit()
    override fun pause() { if (place == Place.RACE && over == Over.NONE && run?.race?.phase.let { it == Phase.RUN || it == Phase.GRID }) open(Over.PAUSE); held = false; ears.hush(); keep() }
    private fun keep() { host.write("save", save.line) }
    fun open(o: Over) { over = o; opened = 0f; if (o != Over.NONE) { held = false; ears.hush() } }

    // ---- going from one place to another

    /** Black falls, something is done behind it, and it lifts again. */
    private fun behind(what: () -> Unit) { if (closing != null) return; closing = what }
    private fun go(to: Place) { place = to; since = 0f; open(Over.NONE) }
    private fun leave() { run?.scene?.dispose(); run = null }
    /** A race for the back of the title: it drives itself. */
    private fun parade() {
        show?.scene?.dispose(); val s = if (seed != 0) seed + round else Random.nextInt(1, 1 shl 28); val r = Race(Season.course(round), Garage.RIDES[save.ride], Tune(4, 4, 4, 4), s); showing = Driver(Bot.SKILLED, s); while (r.time < 6f || r.phase == Phase.GRID) { if (r.phase == Phase.RUN) showing.drive(r); r.step(); r.events.clear(); if (r.phase == Phase.PICK) r.take(showing.pick(r)); if (r.phase > Phase.PICK) break }
        val c = Scene(stage, Still, r, round, s).also { it.view = View.TITLE }; show = Run(r, c, Hud(kit, ui, Still, c), round)
    }
    private fun title() { leave(); parade(); go(Place.TITLE) }
    private fun turn(by: Int) { val to = (round + by).coerceIn(0, min(Season.TOTAL - 1, save.furthest + 1)); if (to == round || closing != null) return; ears.sound("button", .5f, 1.2f); behind { round = to; parade() } }
    private fun browse(by: Int) { car = Math.floorMod(car + by, Garage.RIDES.size); ears.sound("button", .5f, 1.2f) }
    /** The key that goes back: closes what is open, stops the race, and from the title leaves. */
    fun back() { when {
        place == Place.LOGO -> Unit
        over == Over.CREDITS || over == Over.WIPE -> open(Over.SETTINGS)
        over == Over.PAUSE -> open(Over.NONE)
        over == Over.LOST -> Unit
        over == Over.PICK -> Unit
        over == Over.RESULT -> home()
        over != Over.NONE -> open(Over.NONE)
        place == Place.RACE -> if (run?.race?.phase.let { it == Phase.RUN || it == Phase.GRID }) open(Over.PAUSE)
        place == Place.GARAGE -> behind { title() }
        else -> host.leave()
    } }
    /** Into a race: one of the season, or (-1) that of the day. */
    fun start(r: Int) {
        if (r >= 0 && !save.open(r)) { ears.sound("bump", .5f); return }
        behind {
            leave(); show?.scene?.dispose(); show = null; val day = if (r < 0) Season.daily(host.today) else null; val s = day?.seed ?: if (seed != 0) seed else Random.nextInt(1, 1 shl 28)
            val race = Race(day?.course ?: Season.course(r), day?.ride ?: Garage.RIDES[save.ride], if (day != null) Tune(3, 3, 3, 3) else save.tune, s); val scene = Scene(stage, ears, race, day?.round ?: r, s); val hud = Hud(kit, ui, ears, scene); hud.teach = host.read("taught") != "yes" && r >= 0
            run = Run(race, scene, hud, r); driver = Driver(Bot.SKILLED, s); rest = 0f; still = 0f; ease = 1f; held = false; after = -1f; asked = false; doubled = false; turns = 0; go(Place.RACE)
        }
    }
    private fun home() = host.trade.between { behind { title() } }
    private fun watch(then: () -> Unit) { if (host.trade.free) then() else host.trade.watch { if (it) then() } }

    // ---- the race

    private fun drive(dt: Float) {
        val u = run ?: return; val r = u.race; val c = u.scene
        if (over == Over.NONE || over == Over.PICK || over == Over.LOST || over == Over.RESULT) {
            if (drives && over == Over.NONE && r.phase == Phase.RUN) driver.drive(r) else { r.gas = held || Gdx.input.isKeyPressed(Input.Keys.SPACE) || Gdx.input.isKeyPressed(Input.Keys.UP); val k = (if (Gdx.input.isKeyPressed(Input.Keys.RIGHT)) 1 else 0) - (if (Gdx.input.isKeyPressed(Input.Keys.LEFT)) 1 else 0); if (k != 0) r.aim = (r.aim + k * dt * 13f).coerceIn(-Rules.EDGE + .9f, Rules.EDGE - .9f) }
            still = max(0f, still - dt); ease = min(1f, ease + dt * 1.6f); val want = if (still > 0f) .04f else if (u.hud.wantsSlow) .42f else ease; val flow = if (over == Over.PICK) 0f else want; val go = dt * flow
            rest += go; while (rest >= Rules.TICK) { rest -= Rules.TICK; r.step(); if (r.events.isNotEmpty()) { val list = r.events.toList(); r.events.clear(); list.forEach { happen(it, u) } } }
            if (u.hud.teach && u.hud.taught) { host.write("taught", "yes"); u.hud.teach = false }; r.patient = u.hud.teach
            c.step(go, rest); u.hud.step(dt * (if (over == Over.PICK) 0f else 1f)); if (after >= 0f) { after += dt; if (after > (if (r.phase == Phase.WON) 2.2f else 1.1f)) { after = -1f; if (r.canRevive && !asked && (host.trade.ready || host.trade.free)) { asked = true; open(Over.LOST) } else finish(u) } }
        }
        c.draw()
    }
    private fun happen(e: Event, u: Run) {
        u.scene.happen(e); u.hud.happen(e)
        when (e) {
            is Event.Launch -> still = max(still, if (e.perfect) .09f else .03f)
            is Event.Hit -> if (e.by == null) still = max(still, .035f)
            is Event.Crash -> { still = .12f; ease = .35f }
            is Event.Through -> { turns = 0; offers = u.race.offers(); open(Over.PICK) }
            is Event.Over -> { after = 0f; held = false; ears.hush(); if (e.phase == Phase.WON) { ease = .25f; u.scene.view = View.AFTER; u.scene.swing(0f) } else if (e.phase == Phase.CUT || e.phase == Phase.WRECK) { ease = .3f; u.scene.grey0 = .8f } }
            else -> Unit
        }
            }
    private fun take(p: Part?) { val u = run ?: return; ears.sound("part", .9f); u.race.take(p); ease = .25f; rest = 0f; open(Over.NONE) }
    private fun revive() { val u = run ?: return; u.race.revive(); u.scene.grey0 = 0f; ease = .3f; open(Over.NONE) }
    private fun finish(u: Run) {
        val r = u.race; val whole = r.phase == Phase.WON || r.phase == Phase.DONE; before = save.coins; record = if (u.round < 0) save.noteDay(host.today, r.rank, whole, r.longest) else save.note(u.round, r.rank, whole, r.longest)
        save.earn(r.money); keep(); host.trade.finished(); result = 0f; counted = 0f; u.scene.grey0 = 0f; if (whole && u.scene.view != View.AFTER) { u.scene.view = View.AFTER; u.scene.swing(0f) }; u.scene.covered = true; open(Over.RESULT)
    }

    // ---- every frame

    override fun render() {
        val dt = if (tick > 0f) tick else Gdx.graphics.deltaTime.coerceAtMost(1f / 20); since += dt; opened += dt; time += dt
        val end = closing; if (end != null) { curtain = min(1f, curtain + dt * 6f); if (curtain >= 1f) { closing = null; end() } } else if (place != Place.LOGO || since > .2f) curtain = max(0f, curtain - dt * 4f)
        val racing = place == Place.RACE && over != Over.RESULT; ears.play(when { place == Place.LOGO -> ""; racing -> "race"; else -> "menu" }, dt, racing && (over != Over.NONE || (run?.race?.phase ?: Phase.RUN) > Phase.PICK)); shownCoins += (save.coins - shownCoins) * min(1f, dt * 7f); if (abs(shownCoins - save.coins) < 1f) shownCoins = save.coins.toFloat()
        ui.begin(dt)
        when (place) { Place.TITLE -> behindTitle(dt); Place.RACE -> drive(dt); Place.GARAGE -> room.draw(dt, Garage.RIDES[car].shape, save.has(car), .66f); Place.LOGO -> Unit }
        kit.begin(); val u = run
        when (place) {
            Place.LOGO -> logo()
            Place.TITLE -> { lay { show?.scene?.compose() }; if (over == Over.NONE) title(dt) }
            Place.GARAGE -> { lay(room::compose); garage() }
            Place.RACE -> { lay { u?.scene?.compose() }; if (u != null) { if (over != Over.RESULT) u.hud.draw(if (u.race.phase == Phase.GRID) (u.race.time / 1.2f).coerceIn(0f, 1f) else 1f); if (over == Over.NONE && (u.race.phase == Phase.RUN || u.race.phase == Phase.GRID)) ui.sign("pause", "pause", ui.w - 20f, ui.high - 11f, 24f) { open(Over.PAUSE) } } }
        }
        when (over) { Over.NONE -> Unit; Over.PAUSE -> paused(); Over.PICK -> pick(); Over.LOST -> lost(); Over.RESULT -> results(dt); Over.SETTINGS -> settings(); Over.CREDITS -> credits(); Over.WIPE -> wipe() }
        if (curtain > 0f) { val n = 12; val cw = kit.w / n + 1f; for (i in 0 until n) for (k in 0..(kit.h / cw).toInt()) { val a = (curtain * 1.6f - (i + k) % 5 * .12f).coerceIn(0f, 1f); if (a > 0f) { val z = cw * a; kit.box(i * cw + (cw - z) / 2, k * cw + (cw - z) / 2, z + 1, z + 1, Ink.NIGHT) } } }
        kit.end(); report()
    }
    private inline fun lay(what: () -> Unit) { kit.batch.end(); what(); Gdx.gl.glEnable(com.badlogic.gdx.graphics.GL20.GL_BLEND); kit.batch.begin() }
    /** For tools/play.py. */
    private fun report() {
        val s = "screen $place $over"; if (s != told) { told = s; host.tell(s) }; val p = ui.places; if (p != placed) { placed = p; host.tell("places $p") }
        val r = run?.race; if (r != null && place == Place.RACE && over == Over.NONE && (time * 4).toInt() != ((time - (if (tick > 0) tick else Gdx.graphics.deltaTime)) * 4).toInt()) host.tell("run ${r.phase} rank ${r.rank} cut ${r.cut} left ${r.left.toInt()} body ${r.body} x ${"%.1f".format(java.util.Locale.ROOT, r.x)} v ${r.v.toInt()} thrown ${r.thrown} fps ${Gdx.graphics.framesPerSecond}")
    }

    private fun logo() { kit.box(0f, 0f, ui.w, ui.h, Ink.NIGHT); val a = (since * 3f).coerceIn(0f, 1f); kit.write("EL STUDIO", ui.w / 2, ui.h / 2, Face.BIG, Ink.CREAM, alpha = a); kit.box(ui.w / 2 - 60 * a, ui.h / 2 - 18, 120 * a, 2f, Ink.RED); if (since > 1.5f && closing == null) behind { title() } }
    private fun behindTitle(dt: Float) {
        val u = show ?: return; val r = u.race; if (r.phase == Phase.PICK) r.take(showing.pick(r)); if (r.phase > Phase.PICK && closing == null) { behind { parade() } }
        rest += dt; while (rest >= Rules.TICK) { rest -= Rules.TICK; if (r.phase == Phase.RUN) showing.drive(r); r.step(); val l = r.events.toList(); r.events.clear(); l.forEach(u.scene::happen) }; u.scene.step(dt, rest); u.scene.draw()
    }
    private fun title(dt: Float) {
        val w = ui.w; val m = w / 2; val open = save.open(round)
        ui.spot("start", 0f, 0f, w, ui.h) { start(round) }
        val p = kit.picture(if (Words.korean) "logo-ko" else "logo-en"); val fall = (1 - (since * 2.2f).coerceIn(0f, 1f)).let { it * it }; kit.draw(p, m, ui.high - 30f - p.regionHeight / 2 + fall * 160f)
        ui.coins(shownCoins.toInt(), w - 8f, ui.high - 8f)
        // The round to be driven.
        val y = ui.low + 78f; val wide = min(w - 16f, 264f); ui.panel(m, y, wide, 70f)
        kit.write("${Words.league(round)} · ${Words.number(round)}", m, y + 23f, Face.TEXT, Ink.SAND); kit.write(Words.round(round), m, y + 4f, Face.MID, if (open) Ink.WHITE else Ink.ASH)
        if (open) { ui.stars(save.stars(round), m - (if (save.place(round) > 0) 26f else 0f), y - 17f); if (save.place(round) > 0) kit.write("${Words.best} ${rankWord(save.place(round))}", m + 8f, y - 17f, Face.BOLD, Ink.GOLD, Align.left) } else { kit.draw(kit.icon("lock"), m - kit.wide(Words.need(Save.PASS), Face.TEXT) / 2 - 10f, y - 17f); kit.write(Words.need(Save.PASS), m, y - 17f, Face.TEXT, Ink.ASH) }
        if (round > 0) ui.sign("before", "back", m - wide / 2 + 17f, y + 2f, 24f, Ink.STEEL) { turn(-1) }; if (round < min(Season.TOTAL - 1, save.furthest + 1)) ui.sign("after", "more", m + wide / 2 - 17f, y + 2f, 24f, Ink.STEEL) { turn(1) }
        if (open && (since * 1.6f) % 1f < .72f) kit.write(Words.start, m, y + 58f, Face.BIG, Ink.WHITE, edge = Ink.NIGHT)
        // Below.
        val b = ui.low + 16f; val a = (wide - 32f - 12f) / 2; ui.button("garage", Words.garage, m - wide / 2 + a / 2, b, a, 30f, Ink.DARK, icon = "wrench") { behind { car = save.ride; go(Place.GARAGE) } }
        val best = save.today(host.today); ui.button("daily", if (best > 0) "${Words.today} ${rankWord(best)}" else Words.daily, m - wide / 2 + a * 1.5f + 6f, b, a, 30f, Ink.BLUE, icon = "day", face = if (Words.korean) Face.MID else Face.BOLD) { start(-1) }; ui.sign("settings", "cog", m + wide / 2 - 15f, b, 30f) { open(Over.SETTINGS) }
        if (given > 0 && since < 6f) { val s = "${Words.old} +$given"; val q = kit.wide(s, Face.BOLD) + 20f; kit.plate(m - q / 2, ui.high - 206f, q, 22f, Ink.GREEN, 2f); kit.write(s, m, ui.high - 194f, Face.BOLD) } else if (since > 6f) given = 0
    }
    private fun rankWord(n: Int) = if (Words.korean) "${n}위" else "P$n"

    private fun garage() {
        val w = ui.w; val m = w / 2; val r = Garage.RIDES[car]; val mine = save.has(car); val wide = min(w - 16f, 270f)
        ui.sign("back", "back", 20f, ui.high - 12f, 26f) { behind { title() } }; ui.coins(shownCoins.toInt(), w - 8f, ui.high - 11f)
        val top = ui.high - 44f; kit.write(Words.name(r.shape), m, top, Face.BIG, Ink.WHITE, edge = Ink.NIGHT); val about = Words.effect(r.shape); val aw = kit.wide(about, Face.TEXT) + 16f; if (about.isNotEmpty()) { kit.plate(m - aw / 2, top - 32f, aw, 19f, Ink.DARK, 0f, light = false); kit.write(about, m, top - 22f, Face.TEXT, Ink.GOLD) }
        val y0 = ui.low + 214f; ui.sign("before", "back", 20f, y0 + 90f, 28f) { browse(-1) }; ui.sign("after", "more", w - 20f, y0 + 90f, 28f) { browse(1) }
        for (i in Garage.RIDES.indices) kit.box(m - Garage.RIDES.size * 4f + i * 8f + 1, y0 + 30f, 5f, 3f, if (i == car) Ink.RED else if (save.has(i)) Ink.CREAM else Ink.STEEL)
        if (!mine) ui.button("buy", "%,d".format(java.util.Locale.ROOT, r.price), m, y0 + 6f, 150f, 34f, Ink.RED, icon = "coin", on = save.coins >= r.price) { if (save.buy(car)) { ears.sound("buy"); ears.knock(40, .6f); keep() } } else if (save.ride != car) ui.button("use", Words.use, m, y0 + 6f, 150f, 34f, Ink.GREEN) { save.use(car); ears.sound("part"); keep() } else { kit.plate(m - 60f, y0 - 8f, 120f, 24f, Ink.DARK, 0f); kit.write(Words.used, m, y0 + 4f, Face.BOLD, Ink.GOLD) }
        // Four things to better.
        ui.panel(m, ui.low + 92f, wide, 184f); for (g in Gear.entries) {
            val y = ui.low + 158f - g.ordinal * 44f; val l = save[g]; val x = m - wide / 2; kit.plate(x + 8f, y - 16f, 34f, 34f, Ink.STEEL, 0f, light = false); kit.draw(kit.icon(g.name.lowercase()), x + 25f, y + 1f); kit.write(Words.name(g), x + 50f, y + 9f, Face.BOLD, Ink.WHITE, Align.left); kit.write(Words.effect(g), x + 50f + kit.wide(Words.name(g), Face.BOLD) + 7f, y + 9f, Face.SMALL, Ink.ASH, Align.left)
            for (i in 0 until Garage.LEVELS) { kit.box(x + 50f + i * 15f, y - 9f, 13f, 7f, Ink.NIGHT); kit.box(x + 51f + i * 15f, y - 8f, 11f, 5f, if (i < l) Ink.GOLD else Ink.STEEL) }
            if (l < Garage.LEVELS) { val cost = Garage.cost(l); ui.button("gear ${g.name}", "%,d".format(java.util.Locale.ROOT, cost), x + wide - 42f, y + 1f, 70f, 30f, Ink.RED, icon = "coin", face = Face.BOLD, on = save.coins >= cost) { if (save.buy(g)) { ears.sound("buy"); ears.knock(25, .5f); keep() } } } else kit.write(Words.most, x + wide - 42f, y + 1f, Face.BOLD, Ink.GOLD)
        }
    }

    private fun paused() { ui.cover(); val m = ui.w / 2; val y = ui.h * .56f; kit.write(Words.pause, m, y + 64f, Face.BIG); ui.button("resume", Words.resume, m, y + 14f, 170f, 40f) { rest = 0f; ease = .3f; open(Over.NONE) }; ui.button("settings", Words.settings, m, y - 32f, 170f, 36f, Ink.DARK) { open(Over.SETTINGS) }; ui.button("quit", Words.quit, m, y - 76f, 170f, 36f, Ink.DARK) { behind { title() } } }

    private fun pick() {
        val u = run ?: return; val r = u.race; val w = ui.w; val m = w / 2; ui.cover(.58f); val wide = min(w - 20f, 250f); val y0 = ui.h * .5f + 74f
        kit.write(Words.choose, m, y0 + 66f, Face.BIG, Ink.GOLD, edge = Ink.NIGHT); kit.write("${rankWord(r.rank)}  ▶  ${if (r.sector + 1 >= r.course.cuts.size) Words.finish else Words.cut(r.course.cuts[r.sector + 1])}", m, y0 + 44f, Face.BOLD, Ink.CREAM, edge = Ink.NIGHT)
        offers.forEachIndexed { i, p ->
            val u0 = ((opened - i * .07f) * 5f).coerceIn(0f, 1f); val slide = (1 - u0) * (1 - u0) * w; val y = y0 - i * 66f; val x = m - wide / 2 + slide; val q = ui.spot("part ${p.name}", x, y - 28f, wide, 58f) { take(p) }; val had = r.parts[p.ordinal]; kit.plate(x, y - 28f, wide, 58f, Ink.DARK, 4f, q); val d = (q * 4).toInt()
            kit.plate(x + 9f, y - 16f - d, 38f, 38f, Ink.STEEL, 0f, light = false); kit.draw(kit.icon(p.name.lowercase()), x + 28f, y + 3f - d); kit.write(Words.name(p), x + 58f, y + 13f - d, Face.MID, Ink.WHITE, Align.left); kit.write(Words.effect(p), x + 58f, y - 7f - d, Face.TEXT, Ink.SAND, Align.left)
            if (p.most > 1) for (k in 0 until p.most) kit.box(x + wide - 12f - (p.most - k) * 9f, y + 10f - d, 7f, 7f, if (k < had) Ink.GOLD else if (k == had) (if ((time * 4f).toInt() % 2 == 0) Ink.RED else Ink.DEEP) else Ink.STEEL)
        }
        val b = y0 - 3 * 66f - 4f; if (turns < 2 && (host.trade.ready || host.trade.free)) ui.button("again", Words.again, m, b, 140f, 32f, Ink.BLUE, icon = if (host.trade.free) "" else "film") { watch { if (run !== u || over != Over.PICK) return@watch; turns++; offers = r.offers(turns); opened = 0f; ears.sound("hook") } }
        var x = m - r.parts.count { it > 0 } * 13f + 13f; for (p in Part.entries) if (r.parts[p.ordinal] > 0) { kit.draw(kit.icon(p.name.lowercase()), x, b - 38f); x += 26f }
    }
    private fun lost() {
        val u = run ?: return; val r = u.race; ui.cover(.55f); val m = ui.w / 2; val y = ui.h * .56f; kit.write(if (r.phase == Phase.WRECK) Words.wreck else Words.out, m, y + 92f, Face.BIG, Ink.RED, edge = Ink.NIGHT); val n = kit.write("${r.rank}", m, y + 48f, Face.HUGE, Ink.WHITE, edge = Ink.NIGHT); if (Words.korean) kit.write(Words.place, m + n / 2 + 4f, y + 36f, Face.MID, Ink.WHITE, Align.left, Ink.NIGHT)
        if (r.phase == Phase.CUT) kit.write(Words.cut(r.cut), m, y + 12f, Face.BOLD, Ink.GOLD, edge = Ink.NIGHT)
        ui.button("revive", Words.goOn, m, y - 30f, 190f, 46f, Ink.GREEN, icon = if (host.trade.free) "" else "film", face = Face.MID) { watch { if (run === u && over == Over.LOST) revive() } }; if (opened > .8f) ui.button("end", Words.end, m, y - 80f, 130f, 32f, Ink.DARK) { finish(u) }
    }
    private fun results(dt: Float) {
        val u = run ?: return; val r = u.race; val w = ui.w; val m = w / 2; val whole = r.phase == Phase.WON || r.phase == Phase.DONE; val rank = r.rank; result += dt; val wide = min(w - 16f, 264f)
        val title = if (!whole) (if (r.phase == Phase.WRECK) Words.wreck else Words.out) else if (rank == 1) Words.won else if (rank <= 3) Words.podium else Words.through; val top = ui.high - 34f; val drop = (1 - (result * 4f).coerceIn(0f, 1f)).let { it * it * 120f }
        kit.write(title, m, top + drop, Face.BIG, if (rank == 1) Ink.GOLD else if (whole) Ink.WHITE else Ink.RED, edge = Ink.NIGHT); val n = kit.write("$rank", m, top - 46f + drop, Face.HUGE, if (rank == 1) Ink.GOLD else Ink.WHITE, edge = Ink.NIGHT); if (Words.korean) kit.write(Words.place, m + n / 2 + 4f, top - 58f + drop, Face.MID, Ink.WHITE, Align.left, Ink.NIGHT)
        if (u.round >= 0) ui.stars(if (result > .6f) Save.stars(rank, whole) else 0, m, top - 86f + drop); if (record && result > .8f && (time * 5f).toInt() % 4 != 0) kit.write(Words.record, m, top - 106f, Face.BOLD, Ink.ORANGE, edge = Ink.NIGHT)
        val h = 206f; val y = ui.low + h / 2 - (1 - (result * 3f).coerceIn(0f, 1f)).let { it * it } * 260f; ui.panel(m, y, wide, h); val x = m - wide / 2 + 14f; val e = m + wide / 2 - 14f; val t = y + h / 2
        fun row(k: Int, a: String, b: String, c: com.badlogic.gdx.graphics.Color = Ink.WHITE) { kit.write(a, x, t - 20f - k * 19f, Face.TEXT, Ink.SAND, Align.left); kit.write(b, e, t - 20f - k * 19f, Face.BOLD, c, Align.right) }
        row(0, Words.thrown, "${r.thrown}"); row(1, Words.longest, "${r.longest}"); val all = r.money * (if (doubled) 2 else 1); if (result > .5f && counted < all) { val was = counted.toInt(); counted = min(all.toFloat(), counted + dt * max(60f, r.money * 1.1f)); if (counted.toInt() / 7 != was / 7) ears.sound("coin", .3f, 1f + counted / max(1, all) * .5f) }
        kit.box(x, t - 66f, wide - 28f, 1f, Ink.STEEL); ui.coins(counted.toInt(), e, t - 82f, false); if (r.money > 0 && !doubled && result > .8f && (host.trade.ready || host.trade.free)) ui.button("double", Words.twice, x + 61f, t - 82f, 122f, 24f, Ink.BLUE, icon = if (host.trade.free) "" else "film", face = Face.BOLD) { watch { if (run === u && over == Over.RESULT && !doubled) { doubled = true; save.earn(r.money); keep(); ears.sound("buy") } } }
        val further = u.round >= 0 && whole && rank <= Save.PASS && u.round + 1 < Season.TOTAL; val b = y - h / 2; if (result < .7f) return
        if (further) { ui.button("next", Words.next, m, b + 74f, wide - 24f, 40f, Ink.GREEN) { host.trade.between { round = u.round + 1; start(round) } }; ui.button("retry", Words.retry, m - (wide - 24f) / 4 - 2, b + 28f, (wide - 32f) / 2, 34f, Ink.STEEL) { host.trade.between { start(u.round) } } } else { ui.button("retry", Words.retry, m, b + 74f, wide - 24f, 40f, Ink.RED) { host.trade.between { start(u.round) } }; ui.button("garage", Words.garage, m - (wide - 24f) / 4 - 2, b + 28f, (wide - 32f) / 2, 34f, Ink.STEEL, icon = "wrench") { host.trade.between { behind { leave(); car = save.ride; go(Place.GARAGE) } } } }
        ui.button("home", Words.home, m + (wide - 24f) / 4 + 2, b + 28f, (wide - 32f) / 2, 34f, Ink.STEEL) { home() }
    }

    private fun settings() {
        ui.cover(.8f); val m = ui.w / 2; val wide = min(ui.w - 24f, 240f); var y = ui.h * .5f + 150f; kit.write(Words.settings, m, y + 34f, Face.BIG)
        fun flag(id: String, label: String, on: Boolean, act: (Boolean) -> Unit) { val q = ui.spot(id, m - wide / 2, y - 16f, wide, 32f) { act(!on) }; kit.plate(m - wide / 2, y - 16f, wide, 32f, Ink.DARK, 3f, q); val d = (q * 3).toInt(); kit.write(label, m - wide / 2 + 14f, y + 1f - d, Face.BOLD, Ink.WHITE, Align.left); kit.write(if (on) Words.on else Words.off, m + wide / 2 - 14f, y + 1f - d, Face.BOLD, if (on) Ink.GOLD else Ink.ASH, Align.right); y -= 38f }
        flag("sound", Words.sound, ears.sounds) { ears.sounds = it; host.write("sound", if (it) "on" else "off") }; flag("music", Words.music, ears.music) { ears.music = it; host.write("music", if (it) "on" else "off") }; flag("feel", Words.shake, ears.shakes) { ears.shakes = it; host.write("feel", if (it) "on" else "off"); if (it) host.knock(30, .6f) }
        y -= 6f; if (host.trade.free) { kit.write(Words.bought, m, y, Face.BOLD, Ink.GOLD); y -= 38f } else { ui.button("noads", Words.noAds, m, y, wide, 38f, Ink.RED, small = host.trade.price, face = Face.BOLD, on = host.trade.price.isNotEmpty()) { host.trade.buy() }; y -= 34f; ui.link("restore", Words.restore, m, y) { host.trade.restore() }; y -= 30f }
        ui.link("privacy", Words.privacy, m, y) { host.open("https://jeiel85.github.io/retro-pixel-racer-android/privacy.html") }; y -= 26f; if (host.trade.asks) { ui.link("consent", Words.consent, m, y) { host.trade.ask() }; y -= 26f }
        ui.link("credits", Words.credits, m, y) { open(Over.CREDITS) }; y -= 26f; if (place == Place.TITLE) { ui.link("wipe", Words.wipe, m, y, Ink.ASH) { open(Over.WIPE) }; y -= 26f }
        ui.button("close", Words.close, m, y - 12f, 120f, 34f, Ink.STEEL) { open(if (place == Place.RACE) Over.PAUSE else Over.NONE) }; kit.write(host.version, m, ui.low + 2f, Face.SMALL, Ink.STEEL)
    }
    private fun credits() { ui.cover(.86f); val m = ui.w / 2; var y = ui.h * .5f + 110f; kit.write(Words.credits, m, y + 40f, Face.BIG); for ((a, b) in Words.makers) { if (a.isNotEmpty()) { y -= 12f; kit.write(a, m, y, Face.TEXT, Ink.GOLD); y -= 17f }; kit.write(b, m, y, Face.TEXT, Ink.WHITE); y -= 17f }; ui.button("close", Words.close, m, y - 30f, 120f, 34f, Ink.STEEL) { open(Over.SETTINGS) } }
    private fun wipe() { ui.cover(.86f); val m = ui.w / 2; val y = ui.h * .54f; kit.write(Words.wipe, m, y + 46f, if (kit.wide(Words.wipe, Face.BIG) > ui.w - 24f) Face.MID else Face.BIG); kit.write(Words.sure, m, y + 14f, Face.TEXT, Ink.CREAM); ui.button("erase", Words.yes, m - 58f, y - 28f, 108f, 36f, Ink.RED) { save.wipe(); keep(); host.write("safe", save.line); host.write("taught", ""); shownCoins = 0f; car = 0; behind { round = 0; title() } }; ui.button("cancel", Words.no, m + 58f, y - 28f, 108f, 36f, Ink.STEEL) { open(Over.SETTINGS) } }

    override fun dispose() { leave(); show?.scene?.dispose(); room.dispose(); stage.dispose(); ears.dispose(); kit.dispose() }
}

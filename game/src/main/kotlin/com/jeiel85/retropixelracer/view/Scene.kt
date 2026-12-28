package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import com.jeiel85.retropixelracer.core.Car
import com.jeiel85.retropixelracer.core.Event
import com.jeiel85.retropixelracer.core.Phase
import com.jeiel85.retropixelracer.core.Race
import com.jeiel85.retropixelracer.core.Road
import com.jeiel85.retropixelracer.core.Rules
import com.jeiel85.retropixelracer.core.Shape
import com.jeiel85.retropixelracer.core.State
import com.jeiel85.retropixelracer.core.Theme
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

/** What every road is drawn with: made once. */
class Stage(val kit: Kit) : Disposable {
    val land = kit.shader("land", "land"); val car = kit.shader("car", "car"); val sky = kit.shader("sky", "sky"); val compose = kit.shader("flat", "compose"); val dots = kit.shader("dots", "dots", false)
    val signs = Signs(); val fleet = Fleet(); val digits = Texture(Gdx.files.internal("gfx/digits.png"))
    val pen = Pen(4200); val live = Mesh(false, 4200, 0, *Land.LAYOUT())
    /** Makes a shader ready: where the eye is, the light, the beams of the player's lamps. */
    fun bind(s: ShaderProgram, cam: PerspectiveCamera, light: Light, time: Float, beamAt: Vector3, beamDir: Vector3) {
        s.bind(); s.setUniformf("u_eye", cam.position); s.setUniformf("u_sunDir", light.dir); fun c(n: String, k: Color) = s.setUniformf(n, k.r, k.g, k.b)
        c("u_sun", light.sun); c("u_shade", light.shade); c("u_fog", light.fog); c("u_top", light.top); c("u_mid", light.mid); c("u_low", light.low); s.setUniformf("u_range", light.near, light.far); s.setUniformf("u_lamp", light.lamp); s.setUniformf("u_time", time % 300f); s.setUniformMatrix("u_all", cam.combined); s.setUniformf("u_beamAt", beamAt); s.setUniformf("u_beamDir", beamDir)
    }
    override fun dispose() { signs.dispose(); fleet.dispose(); digits.dispose(); live.dispose() }
}

/** From where the road is seen. */
enum class View { RACE, TITLE, AFTER }

/** One race as it is seen: the road, the light, the cars, what flies about. Reads the race, never changes it. */
class Scene(private val stage: Stage, private val feel: Feel, val race: Race, val round: Int, seed: Int) : Disposable {
    private val kit = stage.kit; val theme = race.course.theme
    val path = Path(race.road, when (theme) { Theme.COAST -> .35f; Theme.FIELDS -> .3f; Theme.CITY -> .5f; Theme.SALT -> .05f; Theme.PASS -> 1.3f; Theme.SNOW -> .9f })
    private val land = Land(path, theme, seed, stage.signs); private val bits = Bits(); private val rng = Random(seed)
    val cam = PerspectiveCamera(60f, 270f, 600f).also { it.near = .5f; it.far = 900f }
    private val light = Light.blank(); private val round0 = 55f + (seed % 5) * 22f
    var view = View.RACE; var time = 0f; private set
    private var hour = -1f; private var dark = 0f; private var dip = 0f; private var aged = 0f
    private var shake = 0f; private var kick = 0f; private var follow = 0f; private var lean = 0f; private var yaw = 0f; private var swing = 0f
    private val flash = Color(1f, 1f, 1f, 0f); private var grey = 0f; var grey0 = 0f
    private val eye = Vector3(); private val look = Vector3(); private val p = Vector3(); private val q = Vector3(); private val m = Matrix4()
    private var ring = 9f; private val ringAt = Vector3(); private var ringS = 0f; private var ringX = 0f
    private val trailS = FloatArray(28); private val trailX = FloatArray(28); private val trailH = FloatArray(28); private var trail = 0
    private var gate: Mesh? = null; private var gateAt = -1f; private var smoke = 0f; private var lag = 0f
    val wet = race.course.grip < .9f && theme != Theme.SNOW
    private val mine: Shape get() = race.ride.shape

    init { ShaderProgram.pedantic = false; land.meet(race.s, true); trailH.fill(0f); gate("start", race.s + 34f) }
    private fun gate(name: String, at: Float) { gate?.dispose(); gate = land.gate(at, name); gateAt = at }

    // ---- what happens

    private fun flash(c: Color, a: Float) { if (a >= flash.a) flash.set(c.r, c.g, c.b, a) }
    fun happen(e: Event) {
        when (e) {
            Event.Go -> { feel.sound("go", .9f); feel.knock(30, .5f); flash(Ink.WHITE, .25f) }
            is Event.Hooked -> feel.sound("hook", .35f, 1.1f)
            Event.Full -> { feel.sound("full", .7f); feel.knock(10, .3f) }
            is Event.Launch -> {
                feel.sound(if (e.perfect) "perfect" else "launch", if (e.perfect) 1f else .8f, .9f + e.charge * .15f); feel.knock(if (e.perfect) 45 else 25, .4f + .5f * e.charge); kick = 1f; shake = max(shake, if (e.perfect) .5f else .25f); ring = 0f; ringS = race.s; ringX = race.x
                flash(if (e.perfect) Ink.WHITE else Ink.GOLD, if (e.perfect) .3f else .14f)
                repeat(if (e.perfect) 40 else 18) { val a = rng.nextFloat() * 6.283f; spray(race.s - 1.6f, race.x + (rng.nextFloat() - .5f) * 1.6f, .4f, cos(a) * 9f, 1f + rng.nextFloat() * 5f, sin(a) * 9f + race.v * .6f, .35f + rng.nextFloat() * .3f, .28f, if (it % 3 == 0) Ink.WHITE else FLAME, 9f, Ink.RED) }
            }
            is Event.Hit -> {
                val c = e.car; val near = (1 - abs(c.s - race.s) / 60f).coerceIn(.15f, 1f); feel.sound("hit", .95f * near, (.86f + min(24, e.chain) * .035f), ((c.x - race.x) / 6f).coerceIn(-.7f, .7f)); if (e.by == null) { shake = max(shake, .55f); feel.knock(22, .7f); flash(Ink.WHITE, .12f) } else shake = max(shake, .22f * near)
                val coat = Fleet.of(c.shape, c.paint).body
                repeat(if (e.by == null) 22 else 12) { spray(c.s, c.x + (rng.nextFloat() - .5f) * 1.4f, .5f + rng.nextFloat() * .8f, (rng.nextFloat() - .5f) * 14f, 2f + rng.nextFloat() * 8f, c.v * .75f + (rng.nextFloat() - .3f) * 16f, .5f + rng.nextFloat() * .5f, .14f + rng.nextFloat() * .16f, when (it % 4) { 0 -> Ink.WHITE; 1 -> Ink.GOLD; else -> coat }, 17f) }
                repeat(5) { spray(c.s, c.x, .6f, (rng.nextFloat() - .5f) * 5f, 1f + rng.nextFloat() * 2f, c.v * .7f, .6f, .5f, Ink.SAND, -1f, Ink.STEEL, 2f, 1.5f) }
            }
            is Event.Pass -> if (e.close) feel.sound("pass", .5f, .95f + rng.nextFloat() * .15f, ((e.car.x - race.x) / 4f).coerceIn(-.8f, .8f))
            is Event.Bump -> { feel.sound("bump", (.3f + e.hard * .04f).coerceAtMost(.9f), .9f + rng.nextFloat() * .2f); if (e.hard > 4f) { shake = max(shake, .3f); feel.knock(18, .5f) }; repeat(6) { spray(race.s + (e.car.s - race.s) / 2, (race.x + e.car.x) / 2, .5f, (rng.nextFloat() - .5f) * 8f, 1f + rng.nextFloat() * 4f, race.v * .8f, .3f, .14f, if (it % 2 == 0) Ink.WHITE else Ink.GOLD, 14f) } }
            is Event.Crash -> { feel.sound("crash", 1f); feel.knock(180, 1f); shake = 1.4f; flash(Ink.RED, .55f); repeat(46) { spray(race.s + 1.5f, race.x + (rng.nextFloat() - .5f) * 2f, .6f, (rng.nextFloat() - .5f) * 16f, 3f + rng.nextFloat() * 9f, race.v * .6f + (rng.nextFloat() - .3f) * 18f, .6f + rng.nextFloat() * .7f, .14f + rng.nextFloat() * .22f, when (it % 4) { 0 -> Ink.WHITE; 1 -> Ink.STEEL; else -> Ink.RED }, 16f) } }
            is Event.Saved -> { feel.sound("perfect", .8f, 1.2f); feel.knock(40, .7f); shake = .5f; flash(Ink.WHITE, .4f) }
            is Event.Rail -> { feel.sound("rail", (.25f + e.hard * .05f).coerceAtMost(.8f)); feel.knock(14, .4f); shake = max(shake, .2f); repeat(10) { spray(race.s + (rng.nextFloat() - .5f) * 3f, race.x + e.side * 1.1f, .5f, -e.side * rng.nextFloat() * 5f, 1f + rng.nextFloat() * 5f, race.v * .8f, .35f, .13f, if (it % 2 == 0) Ink.WHITE else Ink.GOLD, 12f) } }
            is Event.Lost -> Unit
            is Event.Through -> { feel.sound("gate", .9f); feel.knock(30, .5f); flash(Ink.WHITE, .3f) }
            is Event.Chain -> feel.sound("chain", .8f, 1f + min(20, e.cars) * .02f)
            is Event.Over -> when (e.phase) { Phase.WON -> { feel.sound("win"); feel.knock(120, .8f); flash(Ink.WHITE, .7f); repeat(90) { confetti(rng.nextFloat() * 24f) } }; Phase.DONE -> feel.sound("done"); else -> feel.sound("lost") }
        }
    }
    private fun confetti(d: Float) = spray(race.s + d, (rng.nextFloat() - .5f) * 12f, 5f + rng.nextFloat() * 6f, (rng.nextFloat() - .5f) * 5f, rng.nextFloat() * 5f, race.v * .85f + (rng.nextFloat() - .5f) * 8f, 2.6f, .22f, listOf(Ink.RED, Ink.GOLD, Ink.WHITE, Ink.BLUE, Ink.GREEN)[rng.nextInt(5)], 3f, null, 0f, .3f)
    /** Something thrown up from a place on the road: `side`, `up` and `on` metres a second across, up and along it. */
    private fun spray(s: Float, x: Float, up: Float, side: Float, rise: Float, on: Float, life: Float, size: Float, c: Color, fall: Float, last: Color? = null, grow: Float = 0f, drag: Float = .6f) { path.place(s, x, up, p); val t = path.turn(s); bits.add(p.x, p.y, p.z, -cos(t) * side + sin(t) * on, rise, sin(t) * side + cos(t) * on, life, size, c, fall, drag, grow, p.y - up + .06f, last ?: c) }

    // ---- moving on

    /** `dt` as it passes on the road (nothing while the game is stopped), `lag`: how far the picture is ahead of the last step of the race. */
    fun step(dt: Float, lag: Float) {
        this.lag = lag; time += dt; aged += dt; val r = race; val hot = r.hot
        val goal = ((Rules.FIELD - r.best) / 99f).let { if (r.phase == Phase.GRID) 0f else it }; hour = if (hour < 0) goal else hour + (goal - hour) * min(1f, dt * .35f)
        dark += ((if (land.inTunnel(r.s + 6f)) 1f else 0f) - dark) * min(1f, dt * 5f)
        dip += ((if (land.inTunnel(r.s + 34f) || land.inTunnel(r.s - 16f)) 1f else 0f) - dip) * min(1f, dt * 4f)
        shake = max(0f, shake - dt * (1.6f + shake * 2f)); kick += ((if (hot) .55f else 0f) - kick) * min(1f, dt * 4f); flash.a = max(0f, flash.a - dt * 2.4f); ring += dt; grey += (grey0 - grey) * min(1f, dt * 6f)
        yaw += ((r.vx * .034f).coerceIn(-.42f, .42f) - yaw) * min(1f, dt * 14f); lean += ((-r.vx * .022f).coerceIn(-.2f, .2f) - lean) * min(1f, dt * 9f); follow += (r.x - follow) * min(1f, dt * 9f); swing += dt
        trail = (trail + 1) % trailS.size; trailS[trail] = r.s; trailX[trail] = r.x; trailH[trail] = if (hot) min(1f, r.heat * 2f) else 0f
        if (r.gate > 0 && abs(r.gate - gateAt) > 1f) gate(if (r.last) "finish" else "cut${r.cut}", r.gate)
        land.meet(if (r.phase == Phase.GRID && view == View.RACE) r.s + sweep() else r.s, false); breathe(dt); bits.step(dt)
        val loud = if (view == View.RACE && dt > 0f) 1f else 0f
        feel.hum("engine", loud * (.18f + (if (r.gas) .10f else 0f)), .62f + r.v / Rules.CRUISE * .5f + (if (hot) .22f else 0f) + r.charge * .10f); feel.hum("wind", loud * (if (r.tow != null) .10f + .32f * r.charge else 0f), .8f + r.charge * .6f); feel.hum("heat", loud * (if (hot) .42f else 0f), .9f + r.heat * .12f)
    }
    private fun breathe(dt: Float) {
        val r = race; smoke += dt * 60f
        while (smoke >= 1f) { smoke -= 1f
            if (r.hot) repeat(2) { spray(r.s - 2f, r.x + (if (it == 0) -.5f else .5f), .35f + rng.nextFloat() * .3f, (rng.nextFloat() - .5f) * 2f, rng.nextFloat() * 2f, r.v - 26f - rng.nextFloat() * 10f, .20f + rng.nextFloat() * .14f, .36f, if (rng.nextInt(3) == 0) Ink.WHITE else FLAME, -2f, if (rng.nextBoolean()) Ink.ORANGE else Ink.RED, -.7f) }
            if (abs(r.vx) > 5.5f && r.phase == Phase.RUN && rng.nextInt(2) == 0) spray(r.s - 1.4f, r.x - .8f * kotlin.math.sign(r.vx), .1f, -r.vx * .15f, .5f + rng.nextFloat(), r.v * .72f, .35f, .3f, if (theme == Theme.SNOW) Ink.WHITE else if (wet) Ink.ASH else Ink.SAND, -1f, null, 1.6f)
            if (r.body <= 1 && r.phase == Phase.RUN && rng.nextInt(3) == 0) spray(r.s + 1.2f, r.x, 1f, (rng.nextFloat() - .5f), 1.6f, r.v * .74f, .7f, .3f, Ink.STEEL, -1.5f, Ink.DARK, 1.2f)
            if (abs(r.x) > Rules.PAVED - .6f && r.phase == Phase.RUN && rng.nextInt(3) == 0) spray(r.s - 1.6f, r.x, .1f, (rng.nextFloat() - .5f) * 3f, 1f + rng.nextFloat() * 2f, r.v * .7f, .4f, .26f, Ink.SAND, 3f, null, .8f)
            when {
                theme == Theme.SNOW -> repeat(if (hour in .2f.. .85f) 3 else 1) { fleck((rng.nextFloat() - .5f) * 34f, 12f, 3f, 2.4f, .13f, Ink.WHITE, 0f) }
                theme == Theme.PASS && round % 10 != 8 -> if (rng.nextInt(3) == 0) fleck((rng.nextFloat() - .5f) * 26f, 9f, 2.2f, 2.6f, .2f, Land.MAPLE[rng.nextInt(4)], .2f)
                wet -> repeat(3) { fleck((rng.nextFloat() - .5f) * 26f, 13f, 26f, .6f, .10f, Ink.ASH, 0f) }
                theme == Theme.FIELDS -> if (rng.nextInt(5) == 0) fleck((rng.nextFloat() - .5f) * 24f, 1.5f, -.4f, 2.4f, .1f, Ink.GOLD, .4f)
            }
        }
    }
    /** Something small that drifts down ahead of the car. */
    private fun fleck(x: Float, up: Float, fall: Float, life: Float, size: Float, c: Color, wild: Float) { val s = race.s + 14f + rng.nextFloat() * 60f; path.place(s, x, up * (.4f + .6f * rng.nextFloat()), p); bits.add(p.x, p.y, p.z, (rng.nextFloat() - .5f) * 3f, -fall * (.7f + .6f * rng.nextFloat()), (rng.nextFloat() - .5f) * 3f, life, size, c, 0f, wild * .1f) }

    // ---- the camera

    /** On the grid the eye flies over the whole field, from the first car back to the last. */
    private fun sweep(): Float { val u = ((race.time - .1f) / (Rules.GRID - .75f)).coerceIn(0f, 1f); return (1 - Road.ease(Road.ease(u))) * (race.cars[0].s - race.s - 20f) }
    private fun aim() {
        val r = race; val s = r.s + r.v * lag; val x = follow; val aspect = kit.w / kit.h.toFloat(); val wide = (if (view == View.TITLE) 30f else 34.5f) + kick * 5.5f
        cam.viewportWidth = kit.w.toFloat(); cam.viewportHeight = kit.h.toFloat(); cam.fieldOfView = Math.toDegrees(2 * atan(tan(Math.toRadians(wide / 2.0)) / aspect)).toFloat().coerceIn(48f, 78f)
        val by = Math.toRadians(cam.fieldOfView / 2.0).let { tan(it).toFloat() * aspect } / tan(Math.toRadians(17.25)).toFloat() // (Where the screen is wide there is no need to stand so far off.)
        val back = 15.2f / by.coerceIn(1f, 1.35f)
        when (view) {
            View.RACE -> { val d = if (r.phase == Phase.GRID) sweep() else 0f; val more = min(1f, d / 120f); path.place(s + d - back - more * 9f + kick * 1.2f, x * .74f, 8.4f + more * 8f - dip * (1.9f + more * 7f), eye); path.place(s + d + 21f, x * .5f, .4f - more * 3f + dip * .5f, look) }
            View.TITLE -> { val a = sin(swing * .22f); path.place(s - 12f - 1.5f * a, r.x * .8f + 3.2f * a, 5.2f + .5f * cos(swing * .31f), eye); path.place(s + 16f, r.x * .7f - .8f * a, 1.6f, look) }
            View.AFTER -> { val a = .5f + swing * .16f; path.place(s - cos(a) * 9f, r.x + sin(a) * 8f, 3.0f, eye); path.place(s, r.x, 1.1f, look) }
        }
        if (shake > 0f) { val k = shake * shake * .55f; eye.add((noise(1f) - .5f) * k, (noise(2f) - .5f) * k, 0f); look.add((noise(3f) - .5f) * k * 2f, (noise(4f) - .5f) * k * 2f, 0f) }
        cam.position.set(eye); cam.up.set(Vector3.Y); cam.direction.set(look).sub(eye).nor()
        if (view == View.RACE) cam.up.rotate(cam.direction, r.vx * -.12f)
        cam.update(); lift += ((if (view == View.TITLE) .2f else if (covered && view == View.AFTER) 67f / kit.h + .1f else if (covered) 206f / kit.h + max(0f, kit.w / kit.h.toFloat() - .45f) * 1.1f else 0f) - lift) * (if (view == View.TITLE) 1f else .08f); if (lift != 0f) { cam.projection.`val`[Matrix4.M12] = -lift; cam.combined.set(cam.projection).mul(cam.view) }
    }
    /** The picture moved up the page, not the eye turned: where the lower part is covered by a menu. (The winner, seen from the side, stands between the words and the menu.) */
    private var lift = 0f
    /** A panel lies over the lower part of the page. */
    var covered = false
    fun swing(at: Float) { swing = at }
    private fun noise(k: Float) = (sin(time * 71f + k * 41f) * .5f + sin(time * 113f + k * 17f) * .5f) * .5f + .5f

    // ---- drawing

    private fun common(s: ShaderProgram) { path.place(race.s + 1.6f, race.x, .7f, p); val t = path.turn(race.s) + yaw; q.set(sin(t), path.slope(race.s) - .03f, cos(t)); stage.bind(s, cam, light, time, p, q) }
    fun draw() {
        val gl = Gdx.gl; aim(); Light.at(theme, hour.coerceIn(0f, 1f), light, round0 + (if (theme == Theme.PASS) 40f else 0f)); if (dark > .01f) { for ((k, to) in CAVE) (when (k) { 0 -> light.sun; 1 -> light.shade; else -> light.fog }).lerp(to, dark * .85f); light.lamp += (1f - light.lamp) * dark; light.near += (30f - light.near) * dark; light.far += (190f - light.far) * dark }
        kit.world.begin(); gl.glDisable(GL20.GL_BLEND); gl.glDepthMask(true); gl.glClearColor(light.fog.r, light.fog.g, light.fog.b, 0f); gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT); gl.glDisable(GL20.GL_CULL_FACE)
        // The sky.
        gl.glDisable(GL20.GL_DEPTH_TEST); gl.glDepthMask(false); val sky = stage.sky; common(sky); val th = tan(Math.toRadians(cam.fieldOfView / 2.0)).toFloat(); val tw = th * kit.w / kit.h
        p.set(cam.direction).crs(cam.up).nor(); sky.setUniformf("u_right", p.x * tw, p.y * tw, p.z * tw); q.set(p).crs(cam.direction).nor(); sky.setUniformf("u_up", q.x * th, q.y * th, q.z * th); sky.setUniformf("u_fwd", cam.direction.x - q.x * th * lift, cam.direction.y - q.y * th * lift, cam.direction.z - q.z * th * lift)
        kit.texture("clouds").bind(1); kit.texture("far-${theme.name.lowercase()}").bind(0); sky.setUniformi("u_far", 0); sky.setUniformi("u_clouds", 1); sky.setUniformf("u_land", light.land.r, light.land.g, light.land.b); sky.setUniformf("u_cloudy", if (wet) 1f else light.cloudy); sky.setUniformf("u_stars", light.stars); kit.quad.render(sky, GL20.GL_TRIANGLE_STRIP)
        gl.glEnable(GL20.GL_DEPTH_TEST); gl.glDepthFunc(GL20.GL_LEQUAL); gl.glDepthMask(true)
        // The ground and what stands on it.
        stage.signs.picture.bind(0); common(stage.land); stage.land.setUniformi("u_signs", 0); stage.land.setUniformf("u_wet", if (wet) 1f else 0f); land.draw(stage.land); gate?.render(stage.land, GL20.GL_TRIANGLES)
        marks(); stage.live.setVertices(stage.pen.data, 0, stage.pen.n * Pen.SIZE); if (stage.pen.n > 0) { gl.glEnable(GL20.GL_POLYGON_OFFSET_FILL); gl.glPolygonOffset(-1f, -2f); stage.live.render(stage.land, GL20.GL_TRIANGLES); gl.glDisable(GL20.GL_POLYGON_OFFSET_FILL) }
        // The cars.
        stage.digits.bind(0); common(stage.car); stage.car.setUniformi("u_digits", 0); var id = 0; for (c in race.cars) { id++; val d = c.s - race.s - (if (race.phase == Phase.GRID && view == View.RACE) sweep() else 0f); if (c.state == State.OUT || d < -24f || d > 240f) continue; other(c, id) }
        me(); if (Gdx.app.type == com.badlogic.gdx.Application.ApplicationType.Desktop) gl.glEnable(0x8642)
        val dots = stage.dots; dots.bind(); dots.setUniformMatrix("u_all", cam.combined); dots.setUniformf("u_scale", kit.h / 2f / th); bits.draw(dots); gl.glDisable(GL20.GL_DEPTH_TEST); kit.world.end()
    }
    /** Lays the road on the page, with lines round the cars and all. */
    fun compose() { val s = stage.compose; Gdx.gl.glDisable(GL20.GL_BLEND); kit.world.colorBufferTexture.bind(0); s.bind(); s.setUniformi("u_picture", 0); s.setUniformf("u_size", kit.w.toFloat(), kit.h.toFloat()); s.setUniformf("u_time", time % 300f); s.setUniformf("u_rush", if (view == View.RACE) (kick * 1.5f).coerceIn(0f, 1f) else 0f); s.setUniformf("u_flash", flash.r, flash.g, flash.b, flash.a); s.setUniformf("u_grey", grey); kit.quad.render(s, GL20.GL_TRIANGLE_STRIP) }

    private fun set(s: Float, x: Float, up: Float, turn: Float, pitch: Float, roll: Float) {
        path.place(s, x, up, p); val h = path.turn(s) + turn; val sh = sin(h); val ch = cos(h); val sp = sin(pitch); val cp = cos(pitch); val fx = sh * cp; val fy = sp; val fz = ch * cp; val ux = -sh * sp; val uy = cp; val uz = -ch * sp; val sr = sin(roll); val cr = cos(roll)
        val rx = -ch * cr + ux * sr; val ry = uy * sr; val rz = sh * cr + uz * sr; val wx = ux * cr + ch * sr; val wy = uy * cr; val wz = uz * cr - sh * sr; val v = m.`val`
        v[0] = rx; v[1] = ry; v[2] = rz; v[3] = 0f; v[4] = wx; v[5] = wy; v[6] = wz; v[7] = 0f; v[8] = fx; v[9] = fy; v[10] = fz; v[11] = 0f; v[12] = p.x; v[13] = p.y; v[14] = p.z; v[15] = 1f
    }
    private fun car(shape: Shape, coat: Fleet.Coat, number: Int, brake: Float, heat: Float, ghost: Boolean, white: Float, id: Float) {
        val s = stage.car; s.setUniformMatrix("u_model", m); s.setUniform3fv("u_mat", coat.mats, 0, 39); s.setUniformf("u_number", number.toFloat()); s.setUniformf("u_brake", brake); s.setUniformf("u_heat", heat); s.setUniformf("u_ghost", if (ghost) 1f else 0f); s.setUniformf("u_white", white); s.setUniformf("u_id", id); stage.fleet.meshes[shape.ordinal].render(s, GL20.GL_TRIANGLES)
    }
    /** How high a car that was hit is in the air, and how far it has rolled over. */
    private fun hop(c: Car): Float { val t = c.clock; val a = 3.6f + (c.id % 5) * .7f; val g = 7.5f; val t1 = a / g; if (t < t1) return a * t - g * t * t; val u = t - t1; val b = a * .45f; return if (u < b / g) b * u - g * u * u else 0f }
    private fun other(c: Car, number: Int) {
        val s = c.s + c.v * lag; val x = c.x + c.vx * lag; val id = .5f + (c.id * 37 % 100) * .0045f; val slope = atan(path.slope(s)); val coat = Fleet.of(c.shape, c.paint)
        if (c.state == State.LOOSE) { val t = (c.clock / ((3.6f + (c.id % 5) * .7f) / 7.5f)).coerceIn(0f, 1f); val way = if (c.vx < 0) -1f else 1f; val over = way * 6.283f * Road.ease(t); val flip = c.id % 3 == 0; set(s, x, hop(c) + (if (t < 1f) .5f * sin(t * 3.1416f) else 0f), c.turn + c.spin * lag, slope + if (flip) over * -way else 0f, if (flip) 0f else over); car(c.shape, coat, number, 1f, 0f, false, max(0f, 1f - c.clock * 9f), id) }
        else { val bob = sin(time * 23f + c.id * 1.7f) * .02f; set(s, x, bob, (c.vx * .045f).coerceIn(-.3f, .3f), slope + (if (c.braking > 0f) -.05f else 0f), -c.vx * .02f); val blink = c.blink != 0 && (time * 7f).toInt() % 2 == 0; car(c.shape, coat, number, if (c.braking > 0f) 1f else if (blink) .55f else 0f, 0f, false, 0f, id) }
    }
    private fun me() {
        val r = race; val s = r.s + r.v * lag; val x = r.x + r.vx * lag; val hurt = r.ghost > 1.2f; if (r.ghost > 0f && !hurt && (time * 12f).toInt() % 2 == 0) return
        val bob = sin(time * 27f) * .018f * r.v / 60f; val h = if (hurt) max(0f, sin((2.3f - r.ghost) * 3.4f)) * .7f else 0f
        set(s, x, bob + h, yaw + r.spin, atan(path.slope(s)) + (if (r.hot) .05f else if (!r.gas && r.phase == Phase.RUN) -.03f else 0f) + kick * .02f, lean); car(mine, Fleet.MINE, min(99, r.rank), if (r.gas || r.phase != Phase.RUN) 0f else 1f, if (r.hot) min(1f, .35f + r.heat) else if (r.cooling > 0f) .2f else 0f, false, if (r.charge >= 1f && (time * 14f).toInt() % 2 == 0) .16f else 0f, .98f)
    }

    /** Shadows, the wind of the tow, the trail of the heat, the ring of a launch: made anew every time. */
    private fun marks() {
        val pen = stage.pen; pen.clear(); val r = race
        for (c in r.cars) { val d = c.s - r.s; if (c.state == State.OUT || d < -20f || d > 150f) continue; val h = if (c.state == State.LOOSE) hop(c) else 0f; pen.ink(BLACK, Stuff.SHADOW, (.62f - h * .1f).coerceAtLeast(.2f)); patch(c.s + c.v * lag, c.x + c.vx * lag + .18f + h * .4f, c.wide * .54f, c.long * .53f, if (c.state == State.LOOSE) c.turn else 0f) }
        pen.ink(BLACK, Stuff.SHADOW, .66f); patch(r.s + r.v * lag, r.x + r.vx * lag + .18f, (if (mine == Shape.TRUCK) 1.32f else 1.08f), if (mine == Shape.TRUCK) 4.3f else 2.02f, yaw + r.spin)
        val t = r.tow
        if (t != null && r.phase == Phase.RUN) { // wind: dashes running from its tail over the nose of the player's car
            val from = t.s - t.long / 2 + t.v * lag; val to = r.s + 1.2f + r.v * lag; val n = 4; val c = if (r.charge >= 1f) Ink.GOLD else Ink.WHITE
            for (k in 0 until n) for (g in -1..1) { val u = ((k + g * .33f + time * (2.4f + r.charge * 3f)) / n).let { it - kotlin.math.floor(it) }; val s = from + (to - from) * u; val x = t.x + (r.x - t.x) * u + g * (.9f + .25f * sin(u * 3.14f)); val long = .5f + 1.3f * r.charge; pen.ink(c, Stuff.GLOW, 1f); streak(s, s - long, x, .05f + .04f * r.charge, .5f + .5f * u * (1 - u) * 4f) }
        }
        for (k in 0 until trailS.size - 1) { val a = (trail - k + trailS.size) % trailS.size; val b = (trail - k - 1 + trailS.size) % trailS.size; val h = min(trailH[a], trailH[b]); if (h <= 0f || trailS[a] - trailS[b] !in .01f..8f) continue; val f = h * (1 - k / (trailS.size - 1f)); for (g in intArrayOf(-1, 1)) { pen.ink(if (k < 7) Ink.GOLD else if (k < 15) Ink.ORANGE else Ink.RED, Stuff.GLOW, f); ribbon(trailS[a] - 1.4f, trailX[a] + g * .72f, trailS[b] - 1.4f, trailX[b] + g * .72f, .26f * (.4f + .6f * f)) } }
        if (ring < .42f) { val u = ring / .42f; val a = 1.5f + 9f * Road.ease(u); pen.ink(if (u < .5f) Ink.WHITE else Ink.GOLD, Stuff.GLOW, 1f - u * .7f); for (k in 0 until 20) { val b = k * .31416f; val e = b + .31416f; val i = a - 1.1f * (1 - u); arc(ringS + r.v * ring * .8f, ringX, b, e, i, a) } }
    }
    private fun patch(s: Float, x: Float, w: Float, l: Float, turn: Float) { val c = cos(turn); val n = sin(turn); fun at(a: Float, b: Float, o: Vector3) { path.place(s + b * c - a * n, x + a * c + b * n, .045f, o) }
        four({ at(-w, -l, it) }, { at(-w, l, it) }, { at(w, l, it) }, { at(w, -l, it) }) }
    private fun streak(s0: Float, s1: Float, x: Float, half: Float, up: Float) = four({ path.place(s0, x - half, up, it) }, { path.place(s1, x - half, up, it) }, { path.place(s1, x + half, up, it) }, { path.place(s0, x + half, up, it) })
    private fun ribbon(s0: Float, x0: Float, s1: Float, x1: Float, half: Float) = four({ path.place(s0, x0 - half, .06f, it) }, { path.place(s1, x1 - half, .06f, it) }, { path.place(s1, x1 + half, .06f, it) }, { path.place(s0, x0 + half, .06f, it) })
    private fun arc(s: Float, x: Float, a: Float, b: Float, i: Float, o: Float) = four({ path.place(s + cos(a) * i, x + sin(a) * i, .08f, it) }, { path.place(s + cos(a) * o, x + sin(a) * o, .08f, it) }, { path.place(s + cos(b) * o, x + sin(b) * o, .08f, it) }, { path.place(s + cos(b) * i, x + sin(b) * i, .08f, it) })
    private val f = Array(4) { Vector3() }
    private inline fun four(a: (Vector3) -> Unit, b: (Vector3) -> Unit, c: (Vector3) -> Unit, d: (Vector3) -> Unit) { a(f[0]); b(f[1]); c(f[2]); d(f[3]); stage.pen.world(f[0].x, f[0].y, f[0].z, f[1].x, f[1].y, f[1].z, f[2].x, f[2].y, f[2].z, 0f, 0f, 0f, 0f, 0f, 0f); stage.pen.world(f[0].x, f[0].y, f[0].z, f[2].x, f[2].y, f[2].z, f[3].x, f[3].y, f[3].z, 0f, 0f, 0f, 0f, 0f, 0f) }

    /** Where on the page something on the road is. False if it lies behind the eye. */
    fun spot(s: Float, x: Float, up: Float, out: Vector3): Boolean { path.place(s, x, up, out); val d = (out.x - eye.x) * cam.direction.x + (out.y - eye.y) * cam.direction.y + (out.z - eye.z) * cam.direction.z; if (d < 1f) return false; out.prj(cam.combined); out.set((out.x + 1) / 2 * kit.w, (out.y + 1) / 2 * kit.h, d); return true }
    val corners get() = land.most

    override fun dispose() { land.dispose(); bits.dispose(); gate?.dispose() }
    private companion object { val BLACK: Color = Color.valueOf("14121E"); val FLAME: Color = Color.valueOf("FFD84A"); val CAVE = listOf(0 to Color.valueOf("FFD9A0"), 1 to Color.valueOf("7A6450"), 2 to Color.valueOf("6A4E38")) }
}

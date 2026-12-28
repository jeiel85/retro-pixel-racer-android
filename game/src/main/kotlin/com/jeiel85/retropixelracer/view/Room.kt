package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import com.jeiel85.retropixelracer.core.Shape
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/** The garage: one car on a turning plate, tools on the wall, evening light through the window. */
class Room(private val stage: Stage) : Disposable {
    private val kit = stage.kit; private val pen = Pen(9000); private val mesh: Mesh; private val cam = PerspectiveCamera(40f, 270f, 600f).also { it.near = .5f; it.far = 60f }
    private val light = Light("2A2A40", "3A3A50", "5A5060", "2A2836", "FFDDA8", "5C5878", "3A3A50", 52f, .55f, near = 40f, far = 90f).also { it.dir.set(-.45f, .74f, -.5f).nor() }
    private val m = Matrix4(); private var turn = .6f; private var time = 0f; private var drop = 1f; private var shape = Shape.HATCH; private val at = Vector3(); private val dir = Vector3(0f, -1f, 0f)

    init {
        fun c(h: String): Color { return Color.valueOf(h) }
        val p = pen; p.at(0f, 0f, 0f, 0f); val floor = c("7A7884"); val tile = c("6C6A78"); val wall = c("8E7E74"); val low = c("4E6E72"); val dark = c("3A3844")
        for (i in -5..5) for (k in -3..4) { p.ink(if ((i + k) % 2 == 0) floor else tile); val x = i * 1.6f; val z = k * 1.6f; p.tri(x - .8f, 0f, z - .8f, x - .8f, 0f, z + .8f, x + .8f, 0f, z + .8f, x, -1f, z); p.tri(x - .8f, 0f, z - .8f, x + .8f, 0f, z + .8f, x + .8f, 0f, z - .8f, x, -1f, z) }
        p.ink(wall); p.box(0f, 1.5f, 7.4f, 18f, 7f, .4f); p.ink(low); p.box(0f, 0f, 7.3f, 18f, 1.5f, .4f); p.ink(Land.CURB_RED); p.box(0f, 1.5f, 7.24f, 18f, .14f, .4f)
        for (g in intArrayOf(-1, 1)) { p.ink(wall); p.box(g * 7.2f, 1.5f, 1f, .4f, 7f, 14f); p.ink(low); p.box(g * 7.1f, 0f, 1f, .4f, 1.5f, 14f) }
        // The window with evening in it, and a shutter.
        p.ink(dark); p.box(-3.4f, 2.5f, 7.1f, 3.6f, 2.6f, .3f); for (i in 0..2) for (k in 0..1) { p.ink(c(if (k == 0) "F6A65A" else "E8785A"), Stuff.BRIGHT); p.box(-4.5f + i * 1.1f, 2.7f + k * 1.15f, 6.94f, 1f, 1.05f, .1f) }
        for (i in 0..10) { p.ink(if (i % 2 == 0) c("9A9CA6") else c("868892")); p.box(2.8f, i * .42f, 7.05f, 5f, .42f, .3f) }; p.ink(dark); p.box(2.8f, 4.62f, 7.0f, 5.4f, .5f, .5f)
        // Tyres, drums, a bench with tools, a jack.
        for ((x, z, n) in listOf(Triple(-5.6f, 5.6f, 4), Triple(-4.2f, 6.0f, 3), Triple(-5.4f, 4.0f, 2))) for (i in 0 until n) { p.ink(c("2A2A32")); p.cone(x, i * .42f, z, .72f, .4f, 9, .72f, i * .3f, true); p.ink(c("6E7078")); p.cone(x, i * .42f + .3f, z, .34f, .12f, 7, .34f, 0f, true) }
        for ((x, z, k) in listOf(Triple(5.7f, 5.4f, "2F6FA8"), Triple(5.8f, 3.9f, "E8B23C"))) { p.ink(c(k)); p.cone(x, 0f, z, .55f, 1.5f, 9, .55f, 0f, true); p.ink(Land.LINE); p.cone(x, .6f, z, .57f, .3f, 9, .57f) }
        p.ink(Land.WOOD); p.box(6.2f, 1.2f, .4f, 1.4f, .16f, 4.6f); p.box(6.2f, 0f, 2.4f, 1.2f, 1.2f, .2f); p.box(6.2f, 0f, -1.6f, 1.2f, 1.2f, .2f); p.ink(Land.RED); p.box(6.1f, 1.36f, 1.4f, .7f, .5f, 1.1f); p.ink(Land.STEEL); p.box(6.0f, 1.36f, -.2f, .5f, .3f, .6f)
        p.ink(c("5C5048")); p.box(-.2f, 2.3f, 7.12f, 2.0f, 1.6f, .1f); for (i in 0..4) { p.ink(if (i == 2) Land.RED else Land.STEEL); p.box(-.9f + i * .34f, 2.5f + (i % 2) * .15f, 7.0f, .12f, 1.0f - (i % 3) * .2f, .08f) }
        val s = stage.signs.at("board6"); p.ink(Color.WHITE, Stuff.SIGN); p.face(-1.6f, 5.0f, 7.0f, -1.6f, 6.1f, 7.0f, 1.7f, 6.1f, 7.0f, 1.7f, 5.0f, 7.0f, s.u, s.v, s.u2, s.v2, 0f, 5f, 9f)
        // The plate.
        for (i in 0 until 20) { val a = i * .31416f; val b = a + .31416f; p.ink(if (i % 2 == 0) Land.CURB_RED else Land.LINE); p.tri(cos(a) * 2.95f, .26f, sin(a) * 2.95f, cos(b) * 2.95f, .26f, sin(b) * 2.95f, cos(a) * 2.6f, .26f, sin(a) * 2.6f, 0f, -2f, 0f); p.tri(cos(b) * 2.95f, .26f, sin(b) * 2.95f, cos(b) * 2.6f, .26f, sin(b) * 2.6f, cos(a) * 2.6f, .26f, sin(a) * 2.6f, 0f, -2f, 0f); p.tri(cos(a) * 2.95f, 0f, sin(a) * 2.95f, cos(b) * 2.95f, 0f, sin(b) * 2.95f, cos(b) * 2.95f, .26f, sin(b) * 2.95f, 0f, .1f, 0f); p.tri(cos(a) * 2.95f, 0f, sin(a) * 2.95f, cos(b) * 2.95f, .26f, sin(b) * 2.95f, cos(a) * 2.95f, .26f, sin(a) * 2.95f, 0f, .1f, 0f) }
        p.ink(c("565464")); p.cone(0f, .2f, 0f, 2.6f, .05f, 20, 2.6f, 0f, true); p.ink(c("3A3844"), Stuff.SHADOW, .7f); p.cone(0f, .27f, 0f, 1.7f, .01f, 12, 1.7f, 0f, true)
        mesh = Mesh(true, p.n, 0, *Land.LAYOUT()); mesh.setVertices(p.data, 0, p.n * Pen.SIZE)
    }
    /** `middle`: how far up the page (0 to 1) the car is to stand. */
    fun draw(dt: Float, want: Shape, mine: Boolean, middle: Float) {
        time += dt; if (want != shape) { shape = want; drop = 1f; turn = -.5f }; turn += dt * .55f; drop = max(0f, drop - dt * 3.4f)
        val gl = Gdx.gl; val aspect = kit.w / kit.h.toFloat(); cam.viewportWidth = kit.w.toFloat(); cam.viewportHeight = kit.h.toFloat(); val big = if (shape == Shape.TRUCK) 1.42f else 1f
        cam.fieldOfView = Math.toDegrees(2 * atan(tan(Math.toRadians(17.0)) / aspect)).toFloat().coerceIn(30f, 74f); val far = 11.2f * big; cam.position.set(0f, 4.6f * big, -far); cam.up.set(0f, 1f, 0f); cam.lookAt(0f, .8f * big, 0f)
        val th = tan(Math.toRadians(cam.fieldOfView / 2.0)).toFloat(); cam.update(); val down = (middle - .5f) * 2f // (The picture is shifted, not the eye turned: the walls stay upright.)
        cam.projection.`val`[Matrix4.M12] = -down; cam.combined.set(cam.projection).mul(cam.view)
        kit.world.begin(); gl.glDisable(GL20.GL_BLEND); gl.glDepthMask(true); gl.glEnable(GL20.GL_DEPTH_TEST); gl.glDepthFunc(GL20.GL_LEQUAL); gl.glClearColor(.12f, .11f, .17f, 0f); gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT); at.set(0f, 6f, 0f)
        stage.signs.picture.bind(0); stage.bind(stage.land, cam, light, time, at, dir); stage.land.setUniformi("u_signs", 0); stage.land.setUniformf("u_wet", 0f); mesh.render(stage.land, GL20.GL_TRIANGLES)
        val s = stage.car; stage.digits.bind(0); stage.bind(s, cam, light, time, at, dir); s.setUniformi("u_digits", 0); val c = cos(turn); val n = sin(turn); val y = .28f + drop * drop * 2.4f + (if (drop <= 0f) 0f else 0f); val v = m.`val`; java.util.Arrays.fill(v, 0f); v[0] = -c; v[2] = n; v[5] = 1f; v[8] = n; v[10] = c; v[13] = y; v[15] = 1f
        val coat = Fleet.MINE; s.setUniformMatrix("u_model", m); s.setUniform3fv("u_mat", coat.mats, 0, 39); s.setUniformf("u_number", 1f); s.setUniformf("u_brake", 0f); s.setUniformf("u_heat", 0f); s.setUniformf("u_ghost", if (mine) 0f else 0f); s.setUniformf("u_white", min(1f, drop * .5f)); s.setUniformf("u_id", .98f); stage.fleet.meshes[shape.ordinal].render(s, GL20.GL_TRIANGLES)
        gl.glDisable(GL20.GL_DEPTH_TEST); kit.world.end()
    }
    /** Lays the picture on the page (see Scene.compose). */
    fun compose() { val s = stage.compose; Gdx.gl.glDisable(GL20.GL_BLEND); kit.world.colorBufferTexture.bind(0); s.bind(); s.setUniformi("u_picture", 0); s.setUniformf("u_size", kit.w.toFloat(), kit.h.toFloat()); s.setUniformf("u_rush", 0f); s.setUniformf("u_flash", 0f, 0f, 0f, 0f); s.setUniformf("u_grey", 0f); kit.quad.render(s, GL20.GL_TRIANGLE_STRIP) }
    override fun dispose() = mesh.dispose()
}

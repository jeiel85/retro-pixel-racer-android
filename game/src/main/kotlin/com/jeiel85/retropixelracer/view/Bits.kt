package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.utils.Disposable
import kotlin.math.max

/** Small squares in the air: sparks, smoke, splinters, snow. */
class Bits : Disposable {
    private val a = FloatArray(MOST * N); private var n = 0; private val out = FloatArray(MOST * 5)
    private val mesh = Mesh(false, MOST, 0, VertexAttribute(Usage.Position, 3, "a_position"), VertexAttribute(Usage.ColorPacked, 4, "a_color"), VertexAttribute(Usage.Generic, 1, "a_size"))
    /** `fall`: how fast it falls faster; `drag`: how much of its speed it loses in a second; `grow`: metres a second; `floor`: where it bounces. */
    fun add(x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float, life: Float, size: Float, c: Color, fall: Float = 0f, drag: Float = 0f, grow: Float = 0f, floor: Float = -99f, last: Color = c) {
        val i = (if (n < MOST) n++ else (Math.floorMod((x * 977 + z * 131).toInt(), MOST))) * N
        a[i] = x; a[i + 1] = y; a[i + 2] = z; a[i + 3] = vx; a[i + 4] = vy; a[i + 5] = vz; a[i + 6] = life; a[i + 7] = life; a[i + 8] = size; a[i + 9] = fall; a[i + 10] = drag; a[i + 11] = grow; a[i + 12] = floor; a[i + 13] = c.r; a[i + 14] = c.g; a[i + 15] = c.b; a[i + 16] = last.r; a[i + 17] = last.g; a[i + 18] = last.b
    }
    fun step(dt: Float) {
        var k = 0
        while (k < n) {
            val i = k * N; a[i + 6] -= dt
            if (a[i + 6] <= 0f) { n--; System.arraycopy(a, n * N, a, i, N); continue }
            val d = max(0f, 1 - a[i + 10] * dt); a[i + 3] *= d; a[i + 4] = a[i + 4] * d - a[i + 9] * dt; a[i + 5] *= d; a[i] += a[i + 3] * dt; a[i + 1] += a[i + 4] * dt; a[i + 2] += a[i + 5] * dt; a[i + 8] = max(.02f, a[i + 8] + a[i + 11] * dt)
            if (a[i + 1] < a[i + 12]) { a[i + 1] = a[i + 12]; a[i + 4] = -a[i + 4] * .45f; a[i + 3] *= .7f; a[i + 5] *= .7f }
            k++
        }
    }
    fun draw(shader: ShaderProgram) {
        if (n == 0) return
        for (k in 0 until n) { val i = k * N; val o = k * 5; val u = 1 - a[i + 6] / a[i + 7]; out[o] = a[i]; out[o + 1] = a[i + 1]; out[o + 2] = a[i + 2]; out[o + 3] = Color.toFloatBits(a[i + 13] + (a[i + 16] - a[i + 13]) * u, a[i + 14] + (a[i + 17] - a[i + 14]) * u, a[i + 15] + (a[i + 18] - a[i + 15]) * u, .1f); out[o + 4] = a[i + 8] * (if (u > .7f) (1 - u) / .3f else 1f) }
        mesh.setVertices(out, 0, n * 5); mesh.render(shader, GL20.GL_POINTS, 0, n)
    }
    fun clear() { n = 0 }
    override fun dispose() = mesh.dispose()
    private companion object { const val MOST = 900; const val N = 19 }
}

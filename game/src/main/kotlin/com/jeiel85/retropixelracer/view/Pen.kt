package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** What the ground and the things beside the road are made of: tells the shader (land.frag) what to do with a face. */
object Stuff { const val PLAIN = 0f; const val ROAD = 1f; const val GRASS = 2f; const val WATER = 3f; const val LAMP = 4f; const val SIGN = 5f; const val LEAF = 6f; const val WINDOWS = 7f; const val SNOW = 8f; const val MIRROR = 9f; const val BRIGHT = 10f; const val POOL = 11f; const val SHADOW = 12f; const val GLOW = 13f }

/** Writes triangles in a place of its own: at (x, y, z), turned by `turn` about the upright. Right is -x of the world when one looks along +z, so a place's own x runs to the right. */
class Pen(corners: Int) {
    val data = FloatArray(corners * SIZE); var n = 0; private set
    var ox = 0f; var oy = 0f; var oz = 0f; private var rx = -1f; private var rz = 0f; private var fx = 0f; private var fz = 1f; private var paint = Color.WHITE.toFloatBits(); var kind = 0f; var grain = 1f
    fun clear() { n = 0 }
    fun at(x: Float, y: Float, z: Float, turn: Float) { ox = x; oy = y; oz = z; fx = sin(turn); fz = cos(turn); rx = -fz; rz = fx }
    fun ink(c: Color, k: Float = Stuff.PLAIN, alpha: Float = 1f) { paint = Color.toFloatBits(c.r, c.g, c.b, alpha); kind = k }
    private val space get() = (n + 3) * SIZE <= data.size
    private fun put(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float) { val i = n * SIZE; data[i] = x; data[i + 1] = y; data[i + 2] = z; data[i + 3] = nx; data[i + 4] = ny; data[i + 5] = nz; data[i + 6] = paint; data[i + 7] = u; data[i + 8] = v; data[i + 9] = kind; n++ }
    /** A triangle in the world's own measure. The normal is turned towards `up` (y) or, given a middle, away from it. */
    fun world(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, ua: Float, va: Float, ub: Float, vb: Float, uc: Float, vc: Float, mx: Float = Float.NaN, my: Float = 0f, mz: Float = 0f) {
        if (!space) return
        val e = bx - ax; val f = by - ay; val g = bz - az; val h = cx - ax; val i = cy - ay; val j = cz - az; var nx = f * j - g * i; var ny = g * h - e * j; var nz = e * i - f * h; val l = sqrt(nx * nx + ny * ny + nz * nz); if (l < 1e-7f) return
        nx /= l; ny /= l; nz /= l; val away = if (mx.isNaN()) ny else nx * ((ax + bx + cx) / 3 - mx) + ny * ((ay + by + cy) / 3 - my) + nz * ((az + bz + cz) / 3 - mz); if (away < 0) { nx = -nx; ny = -ny; nz = -nz }
        put(ax, ay, az, nx, ny, nz, ua, va); put(bx, by, bz, nx, ny, nz, ub, vb); put(cx, cy, cz, nx, ny, nz, uc, vc)
    }
    private fun wx(x: Float, z: Float) = ox + rx * x + fx * z
    private fun wz(x: Float, z: Float) = oz + rz * x + fz * z
    fun tri(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, mx: Float, my: Float, mz: Float) =
        world(wx(ax, az), oy + ay, wz(ax, az), wx(bx, bz), oy + by, wz(bx, bz), wx(cx, cz), oy + cy, wz(cx, cz), (ax + az) * grain, ay * grain, (bx + bz) * grain, by * grain, (cx + cz) * grain, cy * grain, wx(mx, mz), oy + my, wz(mx, mz))
    /** A face of four corners with a picture on it: left low, left high, right high, right low, as one sees it. */
    fun face(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, u0: Float, v0: Float, u1: Float, v1: Float, mx: Float, my: Float, mz: Float) {
        world(wx(ax, az), oy + ay, wz(ax, az), wx(bx, bz), oy + by, wz(bx, bz), wx(cx, cz), oy + cy, wz(cx, cz), u0, v1, u0, v0, u1, v0, wx(mx, mz), oy + my, wz(mx, mz)); world(wx(ax, az), oy + ay, wz(ax, az), wx(cx, cz), oy + cy, wz(cx, cz), wx(dx, dz), oy + dy, wz(dx, dz), u0, v1, u1, v0, u1, v1, wx(mx, mz), oy + my, wz(mx, mz))
    }
    /** A box, its foot in the middle at (x, y, z), smaller at the top by `taper` on every side. With windows: `across` and `up` of them on a face. */
    fun box(x: Float, y: Float, z: Float, w: Float, h: Float, d: Float, taper: Float = 0f, across: Float = 0f, up: Float = 0f, top: Color? = null) {
        val a = w / 2; val b = d / 2; val p = a - taper; val q = b - taper; val m = y + h / 2; val k = kind; val c = paint
        val ua = if (across > 0) across else w * grain; val ub = if (across > 0) (across * d / w).coerceAtLeast(1f).toInt().toFloat() else d * grain; val v = if (up > 0) up else h * grain
        face(x - a, y, z - b, x - p, y + h, z - q, x + p, y + h, z - q, x + a, y, z - b, 0f, v, ua, 0f, x, m, z); face(x + a, y, z + b, x + p, y + h, z + q, x - p, y + h, z + q, x - a, y, z + b, 0f, v, ua, 0f, x, m, z)
        face(x + a, y, z - b, x + p, y + h, z - q, x + p, y + h, z + q, x + a, y, z + b, 0f, v, ub, 0f, x, m, z); face(x - a, y, z + b, x - p, y + h, z + q, x - p, y + h, z - q, x - a, y, z - b, 0f, v, ub, 0f, x, m, z)
        if (across > 0) kind = Stuff.PLAIN; if (top != null) ink(top, kind)
        face(x - p, y + h, z - q, x - p, y + h, z + q, x + p, y + h, z + q, x + p, y + h, z - q, 0f, q, p, 0f, x, m, z); kind = k; paint = c
    }
    /** A cone or a drum with some sides. */
    fun cone(x: Float, y: Float, z: Float, r: Float, h: Float, sides: Int, r2: Float = 0f, turn: Float = 0f, cap: Boolean = false) {
        for (i in 0 until sides) { val a = turn + i * 6.2832f / sides; val b = turn + (i + 1) * 6.2832f / sides; val ax = x + r * cos(a); val az = z + r * sin(a); val bx = x + r * cos(b); val bz = z + r * sin(b)
            if (r2 <= 0f) tri(ax, y, az, bx, y, bz, x, y + h, z, x, y + h * .2f, z) else { val cx = x + r2 * cos(b); val cz = z + r2 * sin(b); val dx = x + r2 * cos(a); val dz = z + r2 * sin(a); tri(ax, y, az, bx, y, bz, cx, y + h, cz, x, y + h / 2, z); tri(ax, y, az, cx, y + h, cz, dx, y + h, dz, x, y + h / 2, z); if (cap) tri(dx, y + h, dz, cx, y + h, cz, x, y + h, z, x, y, z) } }
    }
    /** A lump of leaves: two drums and a lid. */
    fun lump(x: Float, y: Float, z: Float, r: Float, h: Float, turn: Float) { cone(x, y, z, r * .72f, h * .36f, 6, r, turn); cone(x, y + h * .36f, z, r, h * .36f, 6, r * .74f, turn + .3f); cone(x, y + h * .72f, z, r * .74f, h * .28f, 6, r * .1f, turn) }
    companion object { const val SIZE = 10 }
}

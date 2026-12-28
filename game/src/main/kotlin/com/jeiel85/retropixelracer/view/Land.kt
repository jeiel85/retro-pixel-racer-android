package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import com.jeiel85.retropixelracer.core.Road
import com.jeiel85.retropixelracer.core.Rules
import com.jeiel85.retropixelracer.core.Theme
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The road laid out in the world: a point and a heading for every step of it. */
class Path(road: Road, steep: Float) {
    private val x = FloatArray(N); private val y = FloatArray(N); private val z = FloatArray(N); private val h = FloatArray(N); val bend = road.bend
    init { for (i in 1 until N) { h[i] = h[i - 1] + road.bend[i - 1] * Road.STEP; x[i] = x[i - 1] + sin(h[i]) * Road.STEP; z[i] = z[i - 1] + cos(h[i]) * Road.STEP; y[i] = y[i - 1] + road.rise[i - 1] * steep * Road.STEP } }
    private fun at(a: FloatArray, s: Float): Float { val f = (s / Road.STEP).coerceIn(0f, N - 2f); val i = f.toInt(); val u = f - i; return a[i] * (1 - u) + a[i + 1] * u }
    fun turn(s: Float) = at(h, s)
    fun slope(s: Float) = (at(y, s + 3) - at(y, s - 3)) / 6
    fun place(s: Float, side: Float, up: Float, out: Vector3): Vector3 { val t = turn(s); return out.set(at(x, s) - cos(t) * side, at(y, s) + up, at(z, s) + sin(t) * side) }
    companion object { const val N = Road.COUNT }
}

/** What lies along one side of the road for a few hundred metres. */
enum class Bank { SEA, CLIFF, PINES, HARBOUR, PADDY, HOUSES, HOTHOUSES, POPLARS, AUTUMN, ROCK, VALLEY, BLOCKS, RIVER, FLATS, SNOWFIELD, SNOWPINES, PANS, SALTSHEDS, TUNNEL }

/** The world beside the road: built forty metres at a time, a good way ahead, and thrown away behind. */
class Land(private val path: Path, private val theme: Theme, private val seed: Int, private val signs: Signs) : Disposable {
    private class Block(val mesh: Mesh) { var number = -1 }
    private val blocks = Array(COUNT) { Block(Mesh(true, CORNERS, 0, *LAYOUT())) }
    private val pen = shared
    /** The most corners a block has had (of CORNERS). */
    var most = 0; private set
    private val v = Vector3(); private val w = Vector3()
    private val zones: List<Pair<Bank, Bank>> = when (theme) {
        Theme.COAST -> listOf(Bank.PINES to Bank.SEA, Bank.CLIFF to Bank.SEA, Bank.HARBOUR to Bank.SEA, Bank.SEA to Bank.SEA, Bank.CLIFF to Bank.SEA, Bank.TUNNEL to Bank.TUNNEL, Bank.PINES to Bank.SEA)
        Theme.FIELDS -> listOf(Bank.PADDY to Bank.PADDY, Bank.HOUSES to Bank.PADDY, Bank.POPLARS to Bank.POPLARS, Bank.PADDY to Bank.HOTHOUSES, Bank.PINES to Bank.PADDY, Bank.HOTHOUSES to Bank.HOUSES)
        Theme.PASS -> listOf(Bank.AUTUMN to Bank.AUTUMN, Bank.ROCK to Bank.VALLEY, Bank.AUTUMN to Bank.VALLEY, Bank.TUNNEL to Bank.TUNNEL, Bank.VALLEY to Bank.ROCK, Bank.AUTUMN to Bank.AUTUMN)
        Theme.CITY -> listOf(Bank.BLOCKS to Bank.BLOCKS, Bank.FLATS to Bank.RIVER, Bank.RIVER to Bank.RIVER, Bank.BLOCKS to Bank.FLATS, Bank.TUNNEL to Bank.TUNNEL, Bank.BLOCKS to Bank.RIVER)
        Theme.SNOW -> listOf(Bank.SNOWPINES to Bank.SNOWPINES, Bank.SNOWFIELD to Bank.SNOWFIELD, Bank.SNOWPINES to Bank.SNOWFIELD, Bank.ROCK to Bank.SNOWPINES, Bank.SNOWFIELD to Bank.SNOWFIELD)
        Theme.SALT -> listOf(Bank.PANS to Bank.PANS, Bank.SALTSHEDS to Bank.PANS, Bank.PANS to Bank.SEA, Bank.PANS to Bank.SALTSHEDS, Bank.SEA to Bank.PANS)
    }
    private fun zone(s: Float): Pair<Bank, Bank> { val k = (s / ZONE).toInt().coerceAtLeast(0); return zones[(k + seed % 3) % zones.size] }
    private fun bank(s: Float, right: Boolean) = zone(s).let { if (right) it.second else it.first }
    fun inTunnel(s: Float) = zone(s).first == Bank.TUNNEL
    private val snowy = theme == Theme.SNOW

    /** Builds what is missing around a place: one block at a time, unless all of it is wanted at once. */
    fun meet(s: Float, all: Boolean) {
        val first = ((s - 30f) / LONG).toInt().coerceAtLeast(0)
        for (k in first until first + COUNT) { val b = blocks[k % COUNT]; if (b.number == k) continue; build(k); b.mesh.setVertices(pen.data, 0, pen.n * Pen.SIZE); b.number = k; if (!all) return }
    }
    fun draw(shader: ShaderProgram) { for (b in blocks) if (b.number >= 0) b.mesh.render(shader, GL20.GL_TRIANGLES) }

    // ---- the ground

    private fun noise(i: Int, k: Int): Float { var n = i * 374761393 + k * 668265263 + seed * 1274126177; n = (n xor (n shr 13)) * 1274126177; return ((n xor (n shr 16)) and 0xffff) / 65535f }
    private fun rough(i: Int, k: Int, long: Int): Float { val a = Math.floorDiv(i, long); val u = Road.ease(Math.floorMod(i, long) / long.toFloat()); return noise(a, k) * (1 - u) + noise(a + 1, k) * u }
    private fun high(b: Bank, k: Int, i: Int, sg: Int): Float {
        if (k == 0) return 0f
        val r = rough(i, k * 7 + sg, 6); val f = noise(i, k * 13 + sg)
        fun of(a: Float, b: Float, c: Float, d: Float, e: Float, g: Float) = when (k) { 1 -> a; 2 -> b; 3 -> c; 4 -> d; 5 -> e; else -> g }
        return when (b) {
            Bank.SEA, Bank.RIVER -> of(0f, -2.4f, -6f, -6f, -6f, -6f)
            Bank.CLIFF -> of(.3f, 1.2f + f, 6f + 3 * f, 13f + 6 * r + f, 21f + 9 * r, 30f + 12 * r)
            Bank.PINES -> of(.1f, .5f, 1.2f + r, 3f + 2 * r, 7f + 5 * r, 16f + 12 * r)
            Bank.PADDY, Bank.HOTHOUSES -> of(-.2f, -1.1f, -1.2f, -1.2f, -1.2f, 2f + 12 * r)
            Bank.HARBOUR, Bank.HOUSES, Bank.BLOCKS, Bank.FLATS -> of(.05f, .1f, .1f, .1f, .3f, 5f + 14 * r * (if (theme == Theme.CITY) .1f else 1f))
            Bank.POPLARS -> of(-.1f, -.4f, -.9f, -1f, -1f, 3f + 10 * r)
            Bank.AUTUMN -> of(.2f, 1f, 3f + 1.5f * r, 7f + 4 * r, 15f + 8 * r, 30f + 16 * r)
            Bank.ROCK -> of(.5f, 3.4f + 1.6f * f, 8f + 3 * f, 15f + 5 * r + 2 * f, 26f + 9 * r, 40f + 14 * r)
            Bank.VALLEY -> of(-.4f, -2.5f, -7f - 2 * r, -15f - 4 * r, -24f - 6 * r, -12f + 26 * r)
            Bank.SNOWFIELD -> of(.25f, .5f + .3f * f, .4f + r, .6f + 2 * r, 2f + 4 * r, 8f + 14 * r)
            Bank.SNOWPINES -> of(.3f, .8f + .3f * f, 1.4f + r, 3f + 3 * r, 8f + 6 * r, 20f + 12 * r)
            Bank.PANS, Bank.SALTSHEDS -> of(-.1f, -.8f, -.8f, -.8f, -.8f, -.8f)
            Bank.TUNNEL -> of(.4f, 7f, 14f + 3 * r, 20f + 5 * r, 28f + 8 * r, 36f + 10 * r)
        }
    }
    private fun ground(b: Bank, k: Int, i: Int, sg: Int): Color {
        val f = noise(i, k * 5 + sg + 90)
        return when (b) {
            Bank.SEA -> if (k == 1) SAND else if (k == 0) KERB else SEA
            Bank.RIVER -> if (k <= 1) KERB else RIVER
            Bank.CLIFF -> if (k <= 1) GRASS_DRY else if (k == 2) (if (f > .4f) STONE else STONE2) else GRASS_DARK
            Bank.PINES -> if (k <= 1) GRASS_DRY else GRASS_DARK
            Bank.PADDY, Bank.HOTHOUSES -> if (k <= 1) GRASS else if (k == 5) GRASS_DARK else { val plot = noise(Math.floorDiv(i, 7), k * 3 + sg + 40); if (plot > .55f) RICE else if (plot > .22f) RICE2 else RICE3 }
            Bank.HARBOUR -> if (k <= 3) CONCRETE else GRASS_DARK
            Bank.HOUSES -> if (k <= 1) GRASS else if (k <= 3) SOIL else GRASS_DARK
            Bank.POPLARS -> if (k <= 1) GRASS_DRY else if (k == 5) GRASS_DARK else RICE2
            Bank.AUTUMN, Bank.VALLEY -> if (k <= 1) LEAVES else if (f > .5f) LEAVES2 else LEAVES
            Bank.ROCK -> if (k >= 4) (if (snowy) SNOW else LEAVES2) else if (snowy && f > .5f) SNOW2 else if (f > .4f) STONE else STONE2
            Bank.BLOCKS, Bank.FLATS -> if (k <= 1) CONCRETE else PAVE
            Bank.SNOWFIELD, Bank.SNOWPINES -> if (f > .7f) SNOW2 else SNOW
            Bank.PANS, Bank.SALTSHEDS -> if (k <= 1) SALT else PAN
            Bank.TUNNEL -> if (k <= 1) CONCRETE else if (snowy) SNOW else if (theme == Theme.PASS) LEAVES2 else GRASS_DARK
        }
    }
    private fun stuff(b: Bank, k: Int) = when (b) {
        Bank.SEA, Bank.RIVER -> if (k >= 2) Stuff.WATER else Stuff.GRASS
        Bank.PANS, Bank.SALTSHEDS -> if (k >= 2) Stuff.MIRROR else Stuff.SNOW
        Bank.SNOWFIELD, Bank.SNOWPINES -> Stuff.SNOW
        else -> Stuff.GRASS
    }
    private fun spot(i: Int, side: Float, up: Float, out: Vector3) = path.place(i * Road.STEP, side, up, out)
    /** How far out a line of the ground runs: less on the inside of a bend, where it would cross itself. */
    private fun out(i: Int, k: Int, sg: Int): Float { val b = path.bend[min(i, Path.N - 1)]; val d = OUT[k]; return if (b * sg > 0) min(d, .7f / abs(b)) else d }

    private fun build(number: Int) {
        pen.clear(); val first = number * STEPS; val r = Random(number * 7919 + seed)
        for (n in 0 until STEPS) {
            val i = first + n; val s = i * Road.STEP; val tunnel = inTunnel(s); val u = s % 960f
            strip(i, -Rules.PAVED, Rules.PAVED, 0f, if (snowy) ROAD_SNOW else if (theme == Theme.CITY) ROAD_CITY else ROAD, Stuff.ROAD)
            if (i % 2 == 0) { dash(s, -Rules.LANE / 2, 4.4f, .085f, LINE); dash(s, Rules.LANE / 2, 4.4f, .085f, LINE) }
            for (sg in SIDES) {
                val line = sg * (Rules.PAVED - .34f); strip(i, line - .07f, line + .07f, .012f, if (sg < 0) YELLOW else LINE, Stuff.PLAIN)
                if (abs(path.bend[min(i, Path.N - 1)]) > .0012f) { val a = sg * (Rules.PAVED - .16f); val b = sg * (Rules.PAVED + .16f); strip(i, min(a, b), maxOf(a, b), .03f, if (i % 2 == 0) CURB_RED else LINE, Stuff.PLAIN) }
                val b = bank(s, sg > 0); val b2 = bank(s + Road.STEP, sg > 0)
                for (k in 0 until OUT.size - 1) {
                    if (tunnel && k == 1) continue
                    val h00 = high(b, k, i, sg); val h01 = high(b, k + 1, i, sg); val h10 = high(b2, k, i + 1, sg); val h11 = high(b2, k + 1, i + 1, sg)
                    val d0 = out(i, k, sg); val d1 = out(i, k + 1, sg); val e0 = out(i + 1, k, sg); val e1 = out(i + 1, k + 1, sg); if (d1 - d0 < .01f && e1 - e0 < .01f) continue
                    spot(i, sg * d0, h00, v); val ax = v.x; val ay = v.y; val az = v.z; spot(i + 1, sg * e0, h10, v); val bx = v.x; val by = v.y; val bz = v.z; spot(i + 1, sg * e1, h11, v); val cx = v.x; val cy = v.y; val cz = v.z; spot(i, sg * d1, h01, v)
                    val what = stuff(b, k); pen.ink(ground(b, k, i, sg), what); pen.world(ax, ay, az, bx, by, bz, cx, cy, cz, u, sg * d0, u + Road.STEP, sg * e0, u + Road.STEP, sg * e1)
                    if (abs(h00 - h11) > 1f && what == Stuff.GRASS) pen.ink(ground(b, k, i * 2 + 1000, sg), what); pen.world(ax, ay, az, cx, cy, cz, v.x, v.y, v.z, u, sg * d0, u + Road.STEP, sg * e1, u, sg * d1)
                }
            }
        }
        // (The ground first: should there ever be too much beside the road, a tree is missing and not the ground.)
        for (n in 0 until STEPS) {
            val i = first + n; val s = i * Road.STEP; val tunnel = inTunnel(s)
            for (sg in SIDES) if (tunnel) wall(i, sg) else { val b = bank(s, sg > 0); rail(i, sg, b); things(i, sg, b, r) }
            if (tunnel) ceiling(i, inTunnel(s - Road.STEP), inTunnel(s + Road.STEP))
        }
        most = maxOf(most, pen.n)
    }
    /** A strip along the road, a step long. */
    private fun strip(i: Int, x0: Float, x1: Float, up: Float, c: Color, kind: Float) {
        pen.ink(c, kind); val u = (i * Road.STEP) % 960f; spot(i, x0, up, v); val ax = v.x; val ay = v.y; val az = v.z; spot(i + 1, x0, up, v); val bx = v.x; val by = v.y; val bz = v.z; spot(i + 1, x1, up, v); val cx = v.x; val cy = v.y; val cz = v.z; spot(i, x1, up, v)
        pen.world(ax, ay, az, bx, by, bz, cx, cy, cz, u, x0, u + Road.STEP, x0, u + Road.STEP, x1); pen.world(ax, ay, az, cx, cy, cz, v.x, v.y, v.z, u, x0, u + Road.STEP, x1, u, x1)
    }
    private fun flat(s0: Float, s1: Float, x0: Float, x1: Float, up: Float) {
        path.place(s0, x0, up, v); val ax = v.x; val ay = v.y; val az = v.z; path.place(s1, x0, up, v); val bx = v.x; val by = v.y; val bz = v.z; path.place(s1, x1, up, v); val cx = v.x; val cy = v.y; val cz = v.z; path.place(s0, x1, up, v)
        pen.world(ax, ay, az, bx, by, bz, cx, cy, cz, -1f, -1f, 1f, -1f, 1f, 1f); pen.world(ax, ay, az, cx, cy, cz, v.x, v.y, v.z, -1f, -1f, 1f, 1f, -1f, 1f)
    }
    private fun dash(s: Float, x: Float, long: Float, half: Float, c: Color) { pen.ink(c); flat(s, s + long, x - half, x + half, .014f) }
    private fun stand(s: Float, side: Float, up: Float, turn: Float = 0f) { path.place(s, side, up, v); pen.at(v.x, v.y, v.z, path.turn(s) + turn) }
    /** A long thin box between two places. */
    private fun beam(s0: Float, x0: Float, y0: Float, s1: Float, x1: Float, y1: Float, thick: Float, high: Float, c: Color, kind: Float = Stuff.PLAIN) {
        pen.ink(c, kind); path.place(s0, x0, y0, v); path.place(s1, x1, y1, w); val t = path.turn(s0); val rx = -cos(t) * thick / 2; val rz = sin(t) * thick / 2
        val mx = (v.x + w.x) / 2; val my = (v.y + w.y) / 2 + high / 2; val mz = (v.z + w.z) / 2
        for (g in SIDES) quad(v.x + rx * g, v.y, v.z + rz * g, w.x + rx * g, w.y, w.z + rz * g, w.x + rx * g, w.y + high, w.z + rz * g, v.x + rx * g, v.y + high, v.z + rz * g, mx, my, mz)
        quad(v.x - rx, v.y + high, v.z - rz, w.x - rx, w.y + high, w.z - rz, w.x + rx, w.y + high, w.z + rz, v.x + rx, v.y + high, v.z + rz, mx, my, mz)
    }
    private fun quad(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, mx: Float, my: Float, mz: Float) { pen.world(ax, ay, az, bx, by, bz, cx, cy, cz, 0f, 0f, 0f, 0f, 0f, 0f, mx, my, mz); pen.world(ax, ay, az, cx, cy, cz, dx, dy, dz, 0f, 0f, 0f, 0f, 0f, 0f, mx, my, mz) }

    private fun rail(i: Int, sg: Int, b: Bank) {
        val s = i * Road.STEP; val x = sg * (Rules.EDGE + .22f)
        if (b == Bank.PADDY && i % 40 < 14 || b == Bank.HOUSES && i % 30 < 12) return
        if (theme == Theme.CITY || b == Bank.HARBOUR) { beam(s, x, 0f, s + Road.STEP, x, 0f, .34f, .78f, CONCRETE); if (i % 2 == 0) beam(s, x, .78f, s + Road.STEP, x, .78f, .12f, .10f, if (theme == Theme.CITY) STEEL else LINE); return }
        beam(s, x, .46f, s + Road.STEP, x, .46f, .10f, .34f, if (b == Bank.PANS || b == Bank.SALTSHEDS) WOOD else STEEL)
        stand(s, x, 0f); pen.ink(if (snowy) CURB_RED else STEEL2); pen.box(0f, 0f, 0f, .14f, .62f, .14f)
        if (i % 4 == 0) { pen.ink(if (i % 8 == 0) AMBER else RED, Stuff.LAMP); pen.box(-sg * .10f, .58f, 0f, .10f, .16f, .12f) }
    }
    private fun wall(i: Int, sg: Int) {
        val s = i * Road.STEP; val x = sg * (Rules.EDGE + .3f); beam(s, x, 0f, s + Road.STEP, x, 0f, .3f, 1.1f, TILE_LOW); beam(s, x, 1.1f, s + Road.STEP, x, 1.1f, .2f, ARCH - 1.1f, if (i % 2 == 0) TILE else TILE2)
        beam(s + .8f, x * .985f, 4.4f, s + 3.6f, x * .985f, 4.4f, .18f, .2f, LAMPLIGHT, Stuff.BRIGHT)
        if (i % 3 == 0) { pen.ink(AMBER, Stuff.LAMP); stand(s, x * .965f, .6f); pen.box(0f, 0f, 0f, .1f, .16f, .16f) }
    }
    private fun ceiling(i: Int, before: Boolean, after: Boolean) {
        val s = i * Road.STEP; val x = Rules.EDGE + .3f
        for (k in 0 until 6) {
            val a = 3.1416f * k / 6; val b = 3.1416f * (k + 1) / 6; pen.ink(if (k == 2 || k == 3) TILE_LOW else TUNNEL, Stuff.PLAIN); path.place(s, 0f, 60f, w)
            path.place(s, -cos(a) * x, ARCH + sin(a) * 3.9f, v); val ax = v.x; val ay = v.y; val az = v.z; path.place(s + Road.STEP, -cos(a) * x, ARCH + sin(a) * 3.9f, v); val bx = v.x; val by = v.y; val bz = v.z; path.place(s + Road.STEP, -cos(b) * x, ARCH + sin(b) * 3.9f, v); val cx = v.x; val cy = v.y; val cz = v.z; path.place(s, -cos(b) * x, ARCH + sin(b) * 3.9f, v)
            quad(ax, ay, az, bx, by, bz, cx, cy, cz, v.x, v.y, v.z, w.x, w.y, w.z)
        }
        if (i % 2 == 0) for (g in SIDES) beam(s, g * 2.4f, 8.9f, s + 3f, g * 2.4f, 8.9f, .4f, .12f, LAMPLIGHT, Stuff.BRIGHT)
        if (!before || !after) { // the mouth: a frame of concrete, and earth above it
            val way = if (!before) 1f else -1f; val e = Rules.EDGE; stand(if (!before) s else s + Road.STEP, 0f, 0f); pen.ink(CONCRETE)
            pen.box(-e - 1.3f, 0f, 0f, 2.0f, 11f, 1f); pen.box(e + 1.3f, 0f, 0f, 2.0f, 11f, 1f); pen.box(0f, 9.4f, 0f, 2 * e + 4.6f, 2.6f, 1f); pen.box(-e - 6.6f, 0f, way, 9f, 12f, 1f); pen.box(e + 6.6f, 0f, way, 9f, 12f, 1f)
            pen.ink(if (snowy) SNOW else GRASS_DARK, Stuff.GRASS); pen.box(0f, 12f, 2.4f * way, 34f, 3.5f, 5f, 1f)
        }
    }

    // ---- the things beside the road

    private fun hill(b: Bank, i: Int, sg: Int, d: Float): Float { var k = 0; while (k < OUT.size - 2 && OUT[k + 1] < d) k++; val u = ((d - OUT[k]) / (OUT[k + 1] - OUT[k])).coerceIn(0f, 1f); return high(b, k, i, sg) * (1 - u) + high(b, k + 1, i, sg) * u }

    private fun things(i: Int, sg: Int, b: Bank, r: Random) {
        val s = i * Road.STEP; val e = Rules.EDGE; val bend = path.bend[min(i, Path.N - 1)]
        // Arrows on the outside of a bend; boards and signs now and then.
        if (abs(bend) > .0019f && i % 3 == 0 && bend * sg < 0) { stand(s, sg * (e + .7f), 0f); pen.ink(STEEL2); pen.box(0f, 0f, 0f, .12f, 1.1f, .12f); sign(if (bend > 0) "right" else "left", 0f, 1.0f, -.1f, 1.7f, 1.15f); return }
        if (i % 23 == 7 && r.nextInt(3) > 0) { board(s, sg * (e + 3.6f), hill(b, i, sg, e + 3.6f).coerceAtLeast(-1f), sg, r.nextInt(signs.boards)); return }
        if (i % 61 == 30 && sg > 0 && b != Bank.RIVER) { stand(s, e + 1.8f, 0f); pen.ink(STEEL2); pen.box(-1.2f, 0f, 0f, .16f, 4.4f, .16f); pen.box(1.2f, 0f, 0f, .16f, 4.4f, .16f); sign("way${r.nextInt(signs.ways)}", 0f, 3.1f, -.14f, 4.2f, 2.1f); return }
        when (b) {
            Bank.SEA -> {
                if (i % 9 == 4) lamp(s, sg)
                if (r.nextInt(16) == 0) { stand(s, sg * (e + 26f + r.nextFloat() * 40f), -6f, r.nextFloat() * 6f); boat(r) }
                if (i % 14 == 3) { stand(s, sg * (e + 6f + r.nextFloat() * 5), -6.2f, r.nextFloat() * 3f); pen.ink(STONE2, Stuff.LEAF); pen.box(0f, 0f, 0f, 3f, 2f + r.nextFloat() * 2, 2.4f, .7f) }
            }
            Bank.RIVER -> { if (i % 7 == 3) lamp(s, sg); if (i % 6 == 0) { stand(s, sg * (e + .22f), .8f); pen.ink(STEEL); pen.box(0f, 0f, 0f, .16f, 1.2f, .16f) } }
            Bank.CLIFF -> {
                for (n in 0 until 2) if (r.nextInt(3) == 0) { val d = e + 9f + r.nextFloat() * 34f; stand(s + r.nextFloat() * 5, sg * d, hill(b, i, sg, d) - .4f, r.nextFloat() * 6f); pine(3.5f + r.nextFloat() * 3f, r, false) }
                if (i % 5 == 2) { stand(s, sg * (e + 2.4f), .4f, r.nextFloat() * 3f); pen.ink(STONE, Stuff.LEAF); pen.box(0f, 0f, 0f, 1.4f + r.nextFloat(), .8f + r.nextFloat(), 1.2f, .3f) }
            }
            Bank.PINES -> { poles(i, sg); for (n in 0 until 3) if (r.nextInt(5) < 3) { val d = e + 5f + r.nextFloat() * r.nextFloat() * 46f; stand(s + r.nextFloat() * 5, sg * d, hill(b, i, sg, d) - .3f, r.nextFloat() * 6f); if (theme == Theme.COAST) seaPine(4.4f + r.nextFloat() * 2.6f, r) else pine(4f + r.nextFloat() * 4f, r, false) } }
            Bank.HARBOUR -> {
                if (i % 9 == 4) lamp(s, sg); if (i % 5 == 0) house(s, sg * (e + 11f + r.nextFloat() * 5f), .1f, r, true)
                if (i % 7 == 1) { stand(s, sg * (e + 4f), .1f, r.nextFloat() * 3f); pen.ink(CRATES[r.nextInt(3)]); for (n in 0..r.nextInt(3)) pen.box(n * .9f - 1f, 0f, 0f, .8f, .55f, .6f); if (r.nextBoolean()) pen.box(-.5f, .55f, 0f, .8f, .55f, .6f) }
            }
            Bank.PADDY -> {
                poles(i, sg); if (i % 7 == 0) levee(i, sg)
                if (r.nextInt(12) == 0) { stand(s, sg * (e + 9f + r.nextFloat() * 12f), -1.2f); scarecrow(r) }
                if (r.nextInt(40) == 0) { stand(s, sg * (e + 24f + r.nextFloat() * 20f), -1.2f, r.nextFloat() * 6f); broad(6f, r, GRASS_DARK, LEAF_GREEN) }
                if (r.nextInt(9) == 0) { stand(s, sg * (e + 7f + r.nextFloat() * 22f), -1.2f); pen.ink(STRAW, Stuff.LEAF); pen.cone(0f, 0f, 0f, .7f, 1.5f, 6) }
            }
            Bank.HOTHOUSES -> { poles(i, sg); if (i % 6 == 0) for (n in 0..2) hothouse(s, sg * (e + 6.5f + n * 7.6f), 24f) }
            Bank.HOUSES -> {
                poles(i, sg); if (i % 5 == 0) house(s, sg * (e + 9f + r.nextFloat() * 9f), .1f, r, false)
                if (r.nextInt(3) == 0) { val d = e + 4f + r.nextFloat() * 22f; stand(s + 2.5f, sg * d, hill(b, i, sg, d), r.nextFloat() * 6f); if (r.nextBoolean()) broad(3.6f + r.nextFloat() * 2, r, PERSIMMON, LEAF_GREEN) else broad(4f, r, LEAF_GREEN, GRASS_DARK) }
            }
            Bank.POPLARS -> if (i % 2 == 0) { stand(s, sg * (e + 2.4f), -.3f, r.nextFloat() * 6f); poplar(7.5f + r.nextFloat() * 1.6f) }
            Bank.AUTUMN, Bank.VALLEY -> for (n in 0 until 3) if (r.nextInt(4) < 3) { val d = e + 3f + r.nextFloat() * r.nextFloat() * 44f; stand(s + r.nextFloat() * 5, sg * d, hill(b, i, sg, d) - .4f, r.nextFloat() * 6f); val c = MAPLE[r.nextInt(MAPLE.size)]; if (r.nextInt(5) == 0) pine(5f + r.nextFloat() * 3f, r, false) else broad(3.8f + r.nextFloat() * 3f, r, c, c) }
            Bank.ROCK -> { if (i % 2 == 0) beam(s, sg * (e + 1.5f), 0f, s + 10f, sg * (e + 1.5f), 0f, .12f, 1.5f, NET); if (r.nextInt(3) == 0) { val d = e + 22f + r.nextFloat() * 26f; stand(s, sg * d, hill(b, i, sg, d) - .4f, r.nextFloat() * 6f); if (snowy) pine(5f, r, true) else broad(4.5f, r, MAPLE[r.nextInt(MAPLE.size)], LEAVES2) } }
            Bank.BLOCKS -> { if (i % 7 == 3) lamp(s, sg); if (i % 5 == 0) block(s, sg, r) }
            Bank.FLATS -> { if (i % 7 == 3) lamp(s, sg); if (i % 8 == 0) flats(s, sg, r); if (i % 3 == 0) { stand(s, sg * (e + 3.4f), .1f, r.nextFloat() * 6f); broad(3.6f, r, LEAF_GREEN, GRASS_DARK) } }
            Bank.SNOWFIELD -> {
                if (i % 3 == 0) { stand(s, sg * (e + .8f), .2f); pen.ink(CURB_RED); pen.box(0f, 0f, 0f, .12f, 1.0f, .12f); pen.ink(SNOW, Stuff.SNOW); pen.box(0f, 1.0f, 0f, .16f, .4f, .16f) }
                if (i % 26 == 9) mill(s, sg * (e + 30f + r.nextFloat() * 34f), hill(b, i, sg, e + 40f), r)
                if (r.nextInt(7) == 0) { val d = e + 10f + r.nextFloat() * 40f; stand(s, sg * d, hill(b, i, sg, d) - .3f, r.nextFloat() * 6f); pine(4f + r.nextFloat() * 3f, r, true) }
            }
            Bank.SNOWPINES -> for (n in 0 until 3) if (r.nextInt(5) < 3) { val d = e + 4f + r.nextFloat() * r.nextFloat() * 46f; stand(s + r.nextFloat() * 5, sg * d, hill(b, i, sg, d) - .4f, r.nextFloat() * 6f); pine(4.6f + r.nextFloat() * 4f, r, true) }
            Bank.PANS -> {
                if (i % 5 == 0) levee(i, sg)
                if (r.nextInt(3) == 0) { stand(s, sg * (e + 7f + r.nextFloat() * 34f), -.8f); pen.ink(SNOW, Stuff.SNOW); pen.cone(0f, 0f, 0f, 1.1f + r.nextFloat() * .7f, .9f + r.nextFloat() * .5f, 7) }
                if (i % 31 == 12) { stand(s, sg * (e + 30f), -.8f); wheel() }
            }
            Bank.SALTSHEDS -> { poles(i, sg); if (i % 7 == 0) shed(s, sg * (e + 9f), sg, r); if (i % 5 == 0) levee(i, sg) }
            Bank.TUNNEL -> Unit
        }
    }
    private fun sign(name: String, x: Float, y: Float, z: Float, w: Float, h: Float) { val g = signs.at(name); pen.ink(Color.WHITE, Stuff.SIGN); pen.face(x - w / 2, y, z, x - w / 2, y + h, z, x + w / 2, y + h, z, x + w / 2, y, z, g.u, g.v, g.u2, g.v2, x, y, z + 1f) }
    private fun board(s: Float, x: Float, y: Float, sg: Int, n: Int) { stand(s, x, y, -sg * .22f); pen.ink(STEEL2); pen.box(-2f, 0f, .1f, .18f, 2.2f, .18f); pen.box(2f, 0f, .1f, .18f, 2.2f, .18f); pen.ink(WOOD); pen.box(0f, 1.9f, .12f, 5.6f, 2.0f, .16f); sign("board$n", 0f, 2.0f, -.02f, 5.4f, 1.8f) }
    private fun lamp(s: Float, sg: Int) {
        stand(s, sg * (Rules.EDGE + .5f), 0f); pen.ink(STEEL2); pen.box(0f, 0f, 0f, .2f, 10.4f, .2f, .03f); pen.box(-sg * .9f, 10.3f, 0f, 2.0f, .14f, .14f); pen.ink(LAMPLIGHT, Stuff.LAMP); pen.box(-sg * 1.6f, 10.18f, 0f, .9f, .16f, .34f)
        pen.ink(LAMPLIGHT, Stuff.POOL); flat(s - 5f, s + 5f, if (sg < 0) -5.8f else .2f, if (sg < 0) -.2f else 5.8f, .02f)
    }
    /** Poles along the road with wires between them. */
    private fun poles(i: Int, sg: Int) {
        if (i % 7 != 0) return; val s = i * Road.STEP; val x = sg * (Rules.EDGE + 2.1f); val y = -.4f
        stand(s, x, y); pen.ink(POLE); pen.box(0f, 0f, 0f, .26f, 8f, .26f, .05f); pen.ink(STEEL2); pen.box(0f, 7.1f, 0f, 1.9f, .12f, .12f); pen.box(0f, 6.3f, 0f, 1.3f, .12f, .12f); pen.ink(STEEL); pen.box(.35f, 5.1f, 0f, .5f, .8f, .5f)
        for (k in SIDES) { val wx = x + k * .85f; val m = s + 17.5f; beam(s, wx, y + 7.25f, m, wx, y + 6.5f, .05f, .05f, WIRE); beam(m, wx, y + 6.5f, s + 35f, wx, y + 7.25f, .05f, .05f, WIRE) }
    }
    private fun levee(i: Int, sg: Int) {
        val s = i * Road.STEP; val y = high(bank(s, sg > 0), 3, i, sg); val salt = theme == Theme.SALT; val long = Road.STEP * (if (salt) 5 else 7)
        stand(s, sg * (Rules.EDGE + 26f), y); pen.ink(if (salt) WOOD else GRASS, Stuff.GRASS); pen.box(0f, 0f, 0f, 47f, .28f, .9f, .1f)
        beam(s, sg * 13f, y, s + long, sg * 13f, y, .7f, .26f, if (salt) WOOD else GRASS); beam(s, sg * 24f, y, s + long, sg * 24f, y, .7f, .26f, if (salt) WOOD else GRASS); beam(s, sg * 46f, y, s + long, sg * 46f, y, .7f, .26f, if (salt) WOOD else GRASS)
    }
    private fun pine(h: Float, r: Random, snow: Boolean) {
        pen.ink(TRUNK); pen.box(0f, 0f, 0f, .34f, h * .3f, .34f); val t = r.nextFloat(); val wide = h * .30f
        for (n in 0..2) { val white = snow && n != 0; pen.ink(if (white) SNOW2 else if (n == 1) PINE2 else PINE, if (white) Stuff.SNOW else Stuff.LEAF); pen.cone(0f, h * (.16f + .25f * n), 0f, wide * (1 - .26f * n), h * .42f, 6, 0f, t + n) }
    }
    /** The bent red pine of the east coast: a bare trunk, a flat crown. */
    private fun seaPine(h: Float, r: Random) { val lean = (r.nextFloat() - .5f) * 1.2f; pen.ink(REDTRUNK); pen.box(0f, 0f, 0f, .36f, h * .45f, .36f, .04f); pen.box(lean * .3f, h * .42f, 0f, .28f, h * .3f, .28f, .04f); for (n in 0..2) { pen.ink(if (n == 1) PINE2 else PINE, Stuff.LEAF); pen.lump(lean * (.4f + .3f * n), h * (.58f + .14f * n), (n - 1) * .8f, h * (.30f - .05f * n), h * .17f, r.nextFloat()) } }
    private fun broad(h: Float, r: Random, a: Color, b: Color) { pen.ink(TRUNK); pen.box(0f, 0f, 0f, .32f, h * .42f, .32f); pen.ink(a, Stuff.LEAF); pen.lump(0f, h * .3f, 0f, h * .34f, h * .66f, r.nextFloat()); pen.ink(b, Stuff.LEAF); pen.lump(h * .2f, h * .26f, -h * .1f, h * .2f, h * .36f, r.nextFloat()) }
    private fun poplar(h: Float) { pen.ink(TRUNK); pen.box(0f, 0f, 0f, .34f, h * .24f, .34f); pen.ink(POPLAR, Stuff.LEAF); pen.cone(0f, h * .16f, 0f, h * .07f, h * .3f, 6, h * .14f); pen.cone(0f, h * .46f, 0f, h * .14f, h * .54f, 6, h * .02f) }
    private fun scarecrow(r: Random) { pen.ink(WOOD); pen.box(0f, 0f, 0f, .12f, 1.6f, .12f); pen.ink(CRATES[r.nextInt(3)]); pen.box(0f, 1.0f, 0f, 1.7f, .5f, .22f); pen.ink(STRAW); pen.box(0f, 1.55f, 0f, .42f, .4f, .36f); pen.cone(0f, 1.9f, 0f, .5f, .4f, 6) }
    private fun boat(r: Random) { pen.ink(if (r.nextBoolean()) LINE else BLUE); pen.box(0f, 0f, 0f, 2.2f, 1.1f, 6f, -.25f); pen.ink(LINE); pen.box(0f, 1.1f, -1.2f, 1.6f, 1.4f, 1.8f, .1f); pen.ink(RED); pen.box(0f, 2.5f, -1.2f, .14f, 1.8f, .14f); pen.ink(LAMPLIGHT, Stuff.LAMP); for (n in 0..3) pen.box(0f, 2.6f, .2f + n * .7f, .36f, .3f, .3f) }
    private fun hothouse(s: Float, x: Float, long: Float) {
        for (k in 0 until 5) {
            val a = 3.1416f * k / 5; val b = 3.1416f * (k + 1) / 5; pen.ink(if (k == 2) FILM2 else FILM); path.place(s + long / 2, x, -1.2f, w)
            path.place(s, x - cos(a) * 3f, -1.2f + sin(a) * 2.5f, v); val ax = v.x; val ay = v.y; val az = v.z; path.place(s + long, x - cos(a) * 3f, -1.2f + sin(a) * 2.5f, v); val bx = v.x; val by = v.y; val bz = v.z; path.place(s + long, x - cos(b) * 3f, -1.2f + sin(b) * 2.5f, v); val cx = v.x; val cy = v.y; val cz = v.z; path.place(s, x - cos(b) * 3f, -1.2f + sin(b) * 2.5f, v)
            quad(ax, ay, az, bx, by, bz, cx, cy, cz, v.x, v.y, v.z, w.x, w.y, w.z)
            pen.ink(FILM2); val ux = v.x; val uy = v.y; val uz = v.z; path.place(s, x, -1.2f, v); pen.world(ax, ay, az, ux, uy, uz, v.x, v.y, v.z, 0f, 0f, 0f, 0f, 0f, 0f, w.x, w.y, w.z)
        }
    }
    private fun house(s: Float, x: Float, y: Float, r: Random, port: Boolean) {
        stand(s, x, y, (r.nextFloat() - .5f) * .3f); val w = 7f + r.nextFloat() * 2; val d = 6f; val h = if (port && r.nextInt(3) == 0) 5.6f else 2.9f
        pen.ink(WALLS[r.nextInt(4)], Stuff.WINDOWS, r.nextFloat()); pen.box(0f, 0f, 0f, w, h, d, 0f, 3f, if (h > 4) 2f else 1f)
        if (port && r.nextInt(3) == 0) { pen.ink(ROOF_BLUE); pen.box(0f, h, 0f, w + .5f, .3f, d + .5f); pen.box(w * .28f, h + .3f, 0f, 1.6f, 1.5f, 1.6f); return }
        pen.ink(ROOFS[r.nextInt(4)]); val a = w / 2 + .6f; val b = d / 2 + .6f; val t = h + 1.7f
        for (g in SIDES) { pen.tri(-a, h - .1f, g * b, a, h - .1f, g * b, a - 1.4f, t, 0f, 0f, h, 0f); pen.tri(-a, h - .1f, g * b, a - 1.4f, t, 0f, -a + 1.4f, t, 0f, 0f, h, 0f); pen.tri(g * a, h - .1f, -b, g * a, h - .1f, b, g * (a - 1.4f), t, 0f, 0f, h, 0f) }
    }
    private fun block(s: Float, sg: Int, r: Random) {
        val w = 12f + r.nextFloat() * 7; val far = r.nextInt(3) == 0; val d = Rules.EDGE + 7f + w / 2 + (if (far) 14f else 0f); val h = (if (far) 34f else 12f) + r.nextFloat() * r.nextFloat() * 34f; stand(s, sg * d, .1f)
        pen.ink(CITY[r.nextInt(CITY.size)], Stuff.WINDOWS, r.nextFloat()); pen.box(0f, 0f, 0f, w, h, 15f, 0f, (w / 2.6f).toInt().toFloat(), (h / 3.2f).toInt().toFloat(), PAVE)
        pen.ink(PAVE); pen.box(w * .2f, h, 0f, 3f, 2.2f, 3f); if (r.nextInt(3) == 0) { pen.ink(STEEL2); pen.box(-w * .2f, h, 0f, .3f, 7f, .3f); pen.ink(RED, Stuff.LAMP); pen.box(-w * .2f, h + 7f, 0f, .7f, .7f, .7f) }
        if (r.nextBoolean()) { val y = 4f + r.nextFloat() * 5f; val edge = -sg * (w / 2 + 1.1f); sign("shop${r.nextInt(signs.shops)}", edge, y, -5f, 2f, 5.4f) }
    }
    private fun flats(s: Float, sg: Int, r: Random) { for (n in 0..1) { stand(s + n * 12f, sg * (Rules.EDGE + 15f + n * 26f), .1f, sg * .5f); val h = 42f + r.nextInt(3) * 6f; pen.ink(if (n == 0) FLAT1 else FLAT2, Stuff.WINDOWS, r.nextFloat()); pen.box(0f, 0f, 0f, 26f, h, 10f, 0f, 10f, (h / 2.9f).toInt().toFloat(), PAVE); pen.ink(ROOFS[r.nextInt(4)]); pen.box(0f, h, 0f, 26.4f, 1f, 10.4f); pen.box(-9f, 0f, -5.05f, 1.6f, h, .2f) } }
    private fun mill(s: Float, x: Float, y: Float, r: Random) { stand(s, x, y); pen.ink(LINE); pen.cone(0f, 0f, 0f, 1.1f, 30f, 7, .5f); pen.box(0f, 29.6f, .4f, 1.4f, 1.3f, 3.2f); val t = r.nextFloat() * 2; for (n in 0..2) { val a = t + n * 2.0944f; val c = cos(a); val q = sin(a); pen.tri(-q * .5f, 30.2f + c * .5f, -1.4f, q * .5f, 30.2f - c * .5f, -1.4f, c * 14f, 30.2f + q * 14f, -1.4f, 0f, 30f, 3f) } }
    private fun wheel() { pen.ink(WOOD); pen.box(-1.2f, 0f, 0f, .2f, 3f, .2f); pen.box(1.2f, 0f, 0f, .2f, 3f, .2f); for (n in 0 until 8) { val a = n * .785f; pen.tri(0f, 2f, 0f, cos(a) * 2.2f, 2f + sin(a) * 2.2f, .3f, cos(a + .25f) * 2.2f, 2f + sin(a + .25f) * 2.2f, -.3f, 0f, 2f, 3f) } }
    private fun shed(s: Float, x: Float, sg: Int, r: Random) {
        stand(s, x, -.8f); val c = if (r.nextBoolean()) SHED else SHED2; pen.ink(c, Stuff.GRASS); pen.box(0f, 0f, 0f, 9f, 3.6f, 16f, -.4f); pen.ink(ROOF_GREY)
        for (g in SIDES) { pen.tri(-5.2f * g, 3.5f, -8.6f, -5.2f * g, 3.5f, 8.6f, 0f, 6.2f, 8.6f, 0f, 2f, 0f); pen.tri(-5.2f * g, 3.5f, -8.6f, 0f, 6.2f, 8.6f, 0f, 6.2f, -8.6f, 0f, 2f, 0f) }
        pen.ink(c); pen.tri(-5f, 3.5f, -8.2f, 5f, 3.5f, -8.2f, 0f, 6f, -8.2f, 0f, 3f, 0f); pen.ink(TRUNK); pen.box(0f, 0f, -8.35f, 2.8f, 2.8f, .3f); pen.ink(SNOW, Stuff.SNOW); pen.cone(-sg * 6.6f, 0f, -4f, 1.8f, 1.8f, 7)
    }

    /** The gate at the end of a part of the race (or at its start), written with a pen of its own. */
    fun gate(at: Float, name: String): Mesh {
        val p = Pen(1500); val e = Rules.EDGE; path.place(at, 0f, 0f, v); p.at(v.x, v.y, v.z, path.turn(at))
        for (g in SIDES) for (n in 0 until 10) { p.ink(if (n % 2 == 0) CURB_RED else LINE); p.box(g * (e + .9f), n * 1.05f, 0f, .9f, 1.05f, .9f) }
        p.ink(CURB_RED); p.box(0f, 9.8f, 0f, 2 * e + 2.8f, .22f, .9f); p.box(0f, 12.3f, 0f, 2 * e + 2.8f, .22f, .9f); p.ink(WOOD); p.box(0f, 10f, .1f, 2 * e + 2.6f, 2.3f, .5f)
        val g = signs.at(name); p.ink(Color.WHITE, Stuff.SIGN); p.face(-e - 1.2f, 10.02f, -.3f, -e - 1.2f, 12.3f, -.3f, e + 1.2f, 12.3f, -.3f, e + 1.2f, 10.02f, -.3f, g.u, g.v, g.u2, g.v2, 0f, 11f, 2f)
        for (n in 0 until 10) for (m in 0..1) { p.ink(if ((n + m) % 2 == 0) LINE else ROAD); val x = -Rules.PAVED + (n + .5f) * Rules.PAVED / 5; p.box(x, .01f, m * .9f, Rules.PAVED / 5, .02f, .9f) }
        for (k in SIDES) for (n in 0..4) { p.ink(CRATES[(n + (k + 1)) % 3]); p.tri(k * (e + 1.6f) + k * n * .9f, 9.2f - n * .9f, 0f, k * (e + 2.3f) + k * n * .9f, 8.8f - n * .9f, 0f, k * (e + 1.9f) + k * n * .9f, 8.2f - n * .9f, 0f, 0f, 5f, 4f) }
        return Mesh(true, p.n, 0, *LAYOUT()).also { it.setVertices(p.data, 0, p.n * Pen.SIZE) }
    }

    override fun dispose() { blocks.forEach { it.mesh.dispose() } }

    companion object {
        const val STEPS = 8; const val LONG = STEPS * Road.STEP; private const val COUNT = 10; private const val CORNERS = 15000; const val ZONE = 440f; private const val ARCH = 5.6f
        private val SIDES = intArrayOf(-1, 1)
        fun LAYOUT() = arrayOf(VertexAttribute(Usage.Position, 3, "a_position"), VertexAttribute(Usage.Normal, 3, "a_normal"), VertexAttribute(Usage.ColorPacked, 4, "a_color"), VertexAttribute(Usage.TextureCoordinates, 2, "a_texCoord0"), VertexAttribute(Usage.Generic, 1, "a_kind"))
        private val shared by lazy { Pen(CORNERS) }
        /** How far from the middle the lines of the ground run. */
        private val OUT = floatArrayOf(Rules.PAVED, 6.6f, 9f, 15f, 30f, 62f, 130f)
        private fun c(h: String) = Color.valueOf(h)
        val ROAD = c("5C5E66"); val ROAD_CITY = c("50535E"); val ROAD_SNOW = c("8A929A"); val LINE = c("EFE8D6"); val YELLOW = c("E8B23C"); val CURB_RED = c("C8442E")
        val SAND = c("D8BE8C"); val KERB = c("8E8C86"); val SEA = c("2E7C92"); val RIVER = c("2A4C68"); val GRASS = c("7C9A4C"); val GRASS_DRY = c("A09A58"); val GRASS_DARK = c("4E7448"); val STONE = c("8C8478"); val STONE2 = c("6E6A66"); val SOIL = c("A08860"); val CONCRETE = c("A6A49C"); val PAVE = c("6C6E74")
        val RICE = c("D8B23E"); val RICE2 = c("C2AA42"); val RICE3 = c("98A046"); val STRAW = c("DCC07A"); val LEAVES = c("A8743C"); val LEAVES2 = c("8E6A3A"); val SNOW = c("E8EEF0"); val SNOW2 = c("CCD8E0"); val SALT = c("D2CCBE"); val PAN = c("8CA0A4"); val WOOD = c("7A5C40")
        val STEEL = c("B4BABC"); val STEEL2 = c("7C8488"); val RED = c("E04430"); val AMBER = c("FFB43C"); val BLUE = c("2F6FA8"); val GREEN = c("3C8C64"); val POLE = c("9A958A"); val WIRE = c("3A3C42"); val NET = c("7C7A74"); val LAMPLIGHT = c("FFE2A0"); val CRATES = arrayOf(BLUE, RED, GREEN)
        val TILE = c("D8D0B8"); val TILE2 = c("C8C0A8"); val TILE_LOW = c("6E7478"); val TUNNEL = c("7E7C76")
        val TRUNK = c("5C4430"); val REDTRUNK = c("9A5A3C"); val PINE = c("2F5E48"); val PINE2 = c("3E7450"); val LEAF_GREEN = c("5E8E48"); val POPLAR = c("88A046"); val PERSIMMON = c("D87A34"); val MAPLE = arrayOf(c("C84A2C"), c("E08A2E"), c("D8AE3A"), c("A83E30"), c("B86A30"), c("8E8A3E"))
        val FILM = c("DDE6E4"); val FILM2 = c("C2D0D0"); val WALLS = arrayOf(LINE, c("E0CFA8"), c("B8C4BC"), c("D8A888")); val ROOF_BLUE = c("3E78A4"); val ROOF_GREY = c("5E646C"); val ROOFS = arrayOf(ROOF_BLUE, c("B8543C"), ROOF_GREY, c("4E8068")); val SHED = c("8A6A4C"); val SHED2 = c("705642")
        val CITY = arrayOf(c("8C8A92"), c("A89C90"), c("707888"), c("9C8478"), c("5E6878"), c("B4AEA4")); val FLAT1 = c("D8D2C4"); val FLAT2 = c("C4C4BE")
    }
}

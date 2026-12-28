package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.utils.Align
import kotlin.math.max
import kotlin.math.min

/** Buttons and panels, drawn anew every frame on the sheet of pixels (y up). `low` and `high` are its safe lower and upper edge. */
class Ui(val kit: Kit, private val feel: Feel) {
    val w get() = kit.w.toFloat(); val h get() = kit.h.toFloat()
    var low = 0f; private set
    var high = 600f; private set
    private class Spot(val id: String, val x: Float, val y: Float, val w: Float, val h: Float, val act: () -> Unit)
    private var spots = ArrayList<Spot>()
    private var before = ArrayList<Spot>()
    private var held = ""
    private val press = HashMap<String, Float>()
    private var dt = 0f
    /** Where the buttons are, for tools/play.py: name and middle in parts of the screen, y down. */
    val places get() = before.joinToString("|") { "${it.id}:%.3f,%.3f".format(java.util.Locale.ROOT, (it.x + it.w / 2) / w, 1 - (it.y + it.h / 2) / h) }

    fun fit(top: Int, bottom: Int) { low = (bottom + kit.scale - 1) / kit.scale + 6f; high = h - (top + kit.scale - 1) / kit.scale - 6f }
    fun begin(dt: Float) { this.dt = dt; before = spots; spots = ArrayList() }
    /** What was drawn under a panel cannot be pressed through it. */
    fun cover(alpha: Float = .66f) { spots.clear(); kit.box(0f, 0f, w, h, Ink.NIGHT, alpha) }

    fun down(x: Float, y: Float): Boolean { held = before.lastOrNull { hit(it, x, y) }?.id.orEmpty(); return held.isNotEmpty() }
    fun up(x: Float, y: Float): Boolean { val s = before.lastOrNull { it.id == held }; held = ""; if (s != null && hit(s, x, y)) { feel.sound("button", .6f); feel.knock(8, .25f); s.act(); return true }; return s != null }
    fun forget() { held = "" }
    /** Presses a button by its name. */
    fun tap(id: String): Boolean { val s = before.lastOrNull { it.id == id } ?: return false; s.act(); return true }
    // (A finger is some 40 pixels wide on this sheet: every button takes a little more than it shows.)
    private fun hit(s: Spot, x: Float, y: Float) = x >= s.x - 3 && x <= s.x + s.w + 3 && y >= s.y - 3 && y <= s.y + s.h + 3
    fun spot(id: String, x: Float, y: Float, w: Float, h: Float, act: () -> Unit): Float { spots += Spot(id, x, y, w, h, act); val p = press[id] ?: 0f; val q = if (held == id) min(1f, p + dt * 18f) else max(0f, p - dt * 9f); press[id] = q; return q }

    /** A button. (cx, cy) is its middle. `icon` stands on the left, `small` below the label. */
    fun button(id: String, label: String, cx: Float, cy: Float, wide: Float, tall: Float, color: Color = Ink.RED, ink: Color = Ink.WHITE, icon: String = "", small: String = "", face: Face = Face.MID, on: Boolean = true, act: () -> Unit) {
        val p = if (on) spot(id, cx - wide / 2, cy - tall / 2, wide, tall, act) else 0f; val a = if (on) 1f else .5f; val c = if (on) color else Ink.STEEL
        kit.plate(cx - wide / 2, cy - tall / 2, wide, tall, c, 3f, p); val y = cy + 1.5f - (p * 3f).toInt()
        val iw = if (icon.isEmpty()) 0f else 16f; val lw = min(kit.wide(label, face), wide - 8 - iw); val left = cx - (lw + iw) / 2
        if (icon.isNotEmpty()) kit.draw(kit.icon(icon), left + 6.5f, y + (if (small.isEmpty()) 0f else 6f), 1f, a)
        kit.write(label, left + iw, y + (if (small.isEmpty()) 0f else 6f), face, ink, Align.left, TMP.set(c).mul(.45f, .42f, .5f, 1f).cpy(), a)
        if (small.isNotEmpty()) kit.write(small, cx, y - 8f, Face.TEXT, ink, alpha = a)
    }
    /** A small square button with a sign on it. */
    fun sign(id: String, icon: String, cx: Float, cy: Float, size: Float = 24f, color: Color = Ink.DARK, on: Boolean = true, act: () -> Unit) { val p = if (on) spot(id, cx - size / 2, cy - size / 2, size, size, act) else 0f; kit.plate(cx - size / 2, cy - size / 2, size, size, if (on) color else Ink.STEEL, 3f, p); kit.draw(kit.icon(icon), cx, cy + 1.5f - (p * 3f).toInt(), 1f, if (on) 1f else .4f) }
    /** Words that can be pressed. */
    fun link(id: String, label: String, cx: Float, cy: Float, color: Color = Ink.CREAM, act: () -> Unit) { val wide = kit.wide(label, Face.TEXT) + 16; val p = spot(id, cx - wide / 2, cy - 11, wide, 22f, act); kit.write(label, cx, cy - p * 1.5f, Face.TEXT, color, edge = Ink.NIGHT); kit.box(cx - wide / 2 + 8, cy - 9 - p * 1.5f, wide - 16, 1f, color, .6f) }
    fun panel(cx: Float, cy: Float, wide: Float, tall: Float, color: Color = Ink.DARK) = kit.plate(cx - wide / 2, cy - tall / 2, wide, tall, color, 4f)
    fun coins(n: Int, right: Float, y: Float, edge: Boolean = true): Float { val s = "%,d".format(java.util.Locale.ROOT, n); val wide = kit.write(s, right, y, Face.BOLD, Ink.GOLD, Align.right, if (edge) Ink.NIGHT else null); kit.draw(kit.icon("coin"), right - wide - 9f, y); return wide + 17f }
    fun stars(n: Int, cx: Float, y: Float, k: Float = 1f) { for (i in 0..2) kit.draw(kit.icon(if (i < n) "star" else "nostar"), cx + (i - 1) * 15f * k, y, k) }
    private companion object { val TMP = Color() }
}

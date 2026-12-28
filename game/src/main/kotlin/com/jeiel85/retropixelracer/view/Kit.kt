package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** The colours of the game: see docs/STYLE.md. */
object Ink {
    val NIGHT: Color = Color.valueOf("1C1A2A"); val DARK: Color = Color.valueOf("2E2C40"); val CREAM: Color = Color.valueOf("F3E9D2"); val WHITE: Color = Color.valueOf("FFFBEC"); val RED: Color = Color.valueOf("D64226"); val DEEP: Color = Color.valueOf("8E2622"); val GOLD: Color = Color.valueOf("F6BE3E")
    val ORANGE: Color = Color.valueOf("EE8026"); val GREEN: Color = Color.valueOf("4E9A62"); val BLUE: Color = Color.valueOf("3A7AB0"); val ASH: Color = Color.valueOf("9AA0AC"); val STEEL: Color = Color.valueOf("5E6272"); val SAND: Color = Color.valueOf("D9C8A4")
}
enum class Face(val file: String) { SMALL("small"), TEXT("text"), BOLD("bold"), MID("mid"), BIG("big"), HUGE("huge") }

/**
 * The sheet of pixels everything is drawn on, and what is drawn with: letters, small pictures, boxes.
 * The sheet is about 270 x 600; at the very end it is laid over the screen, every pixel as large as `scale` of the screen's. Lengths are whole pixels, y up.
 */
class Kit : Disposable {
    val batch = SpriteBatch(3000)
    private val cam = OrthographicCamera()
    var w = 270; private set
    var h = 600; private set
    var scale = 1; private set
    private var sw = 270; private var sh = 600
    /** The road is drawn on `world` (its alpha tells cars from the rest), everything on `page`. */
    lateinit var world: FrameBuffer; private set
    lateinit var page: FrameBuffer; private set
    private val shaders = ArrayList<ShaderProgram>()
    val quad = Mesh(true, 4, 0, VertexAttribute(com.badlogic.gdx.graphics.VertexAttributes.Usage.Position, 2, "a_position")).also { it.setVertices(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)) }
    private val screen = shader("flat", "screen", false)
    private val fonts = Face.entries.associateWith { f -> BitmapFont(Gdx.files.internal("fonts/${f.file}.fnt"), TextureRegion(Texture(Gdx.files.internal("fonts/${f.file}.png")))).also { it.setUseIntegerPositions(true) } }
    private val layout = GlyphLayout()
    private val pictures = HashMap<String, TextureRegion>()
    private val icons = HashMap<String, TextureRegion>()
    val dot: TextureRegion

    init {
        val p = Pixmap(2, 2, Pixmap.Format.RGBA8888); p.setColor(Color.WHITE); p.fill(); dot = TextureRegion(Texture(p)); p.dispose()
        val t = Texture(Gdx.files.internal("gfx/icons.png")); for (l in Gdx.files.internal("gfx/icons.txt").readString().lines()) { val q = l.split(" "); if (q.size == 5) icons[q[0]] = TextureRegion(t, q[1].toInt(), q[2].toInt(), q[3].toInt(), q[4].toInt()) }
    }

    fun shader(vert: String, frag: String, common: Boolean = true): ShaderProgram {
        fun read(n: String) = Gdx.files.internal("shade/$n").readString()
        val s = ShaderProgram(read("$vert.vert"), (if (common) read("common.glsl") + "\n" else "") + read("$frag.frag")); check(s.isCompiled) { "$vert, $frag: ${s.log}" }; shaders += s; return s
    }

    /** Fits the sheet to a screen: whole pixels only, at least 250 across. */
    fun resize(width: Int, height: Int) {
        sw = width; sh = height; scale = max(1, floor(min(width / 250f, height / 440f)).toInt()); val a = ceil(width / scale.toFloat()).toInt(); val b = ceil(height / scale.toFloat()).toInt()
        if (this::page.isInitialized && a == w && b == h) return
        w = a; h = b; if (this::page.isInitialized) { page.dispose(); world.dispose() }
        fun sheet(depth: Boolean) = FrameBuffer(Pixmap.Format.RGBA8888, w, h, depth).also { it.colorBufferTexture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest) }
        world = sheet(true); page = sheet(false); cam.setToOrtho(false, w.toFloat(), h.toFloat())
    }
    fun begin() { page.begin(); cam.update(); batch.projectionMatrix = cam.combined; batch.begin() }
    /** Lays the sheet over the screen. */
    fun end() {
        batch.end(); page.end(); Gdx.gl.glViewport(0, 0, Gdx.graphics.backBufferWidth, Gdx.graphics.backBufferHeight); Gdx.gl.glDisable(GL20.GL_DEPTH_TEST); Gdx.gl.glDisable(GL20.GL_BLEND)
        page.colorBufferTexture.bind(0); screen.bind(); screen.setUniformi("u_picture", 0); screen.setUniformf("u_part", sw / (scale * w).toFloat(), sh / (scale * h).toFloat()); quad.render(screen, GL20.GL_TRIANGLE_STRIP)
    }

    fun picture(name: String): TextureRegion = pictures.getOrPut(name) { TextureRegion(Texture(Gdx.files.internal("gfx/$name.png"))) }
    fun texture(name: String): Texture = picture(name).texture.also { it.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.ClampToEdge) }
    fun icon(name: String): TextureRegion = icons.getValue(name)

    fun box(x: Float, y: Float, w: Float, h: Float, c: Color, alpha: Float = 1f) { batch.setColor(c.r, c.g, c.b, c.a * alpha); batch.draw(dot, floor(x), floor(y), floor(w), floor(h)) }
    /** A picture with its middle at (x, y), `k` times as large. */
    fun draw(p: TextureRegion, x: Float, y: Float, k: Float = 1f, alpha: Float = 1f, c: Color = Color.WHITE) { val a = p.regionWidth * k; val b = p.regionHeight * k; batch.setColor(c.r, c.g, c.b, alpha); batch.draw(p, floor(x - a / 2 + .5f), floor(y - b / 2 + .5f), a, b) }
    /** Every other pixel, as a veil. */
    fun veil(x: Float, y: Float, w: Float, h: Float, c: Color, alpha: Float) = box(x, y, w, h, c, alpha)

    fun wide(s: String, f: Face): Float { layout.setText(fonts.getValue(f), s); return layout.width }
    fun tall(f: Face) = fonts.getValue(f).capHeight
    /** Writes with the middle line at `y`. `edge`: a line of that colour all round, and one more below. Gives back how wide it is. */
    fun write(s: String, x: Float, y: Float, f: Face, c: Color = Ink.WHITE, align: Int = Align.center, edge: Color? = null, alpha: Float = 1f, lines: Boolean = false, within: Float = 0f): Float {
        if (s.isEmpty() || alpha <= 0f) return 0f; val font = fonts.getValue(f)
        fun set(color: Color) = if (within > 0) layout.setText(font, s, color, within, align and (Align.left or Align.right) or (if (align and Align.center != 0 || align == Align.top) 1 else 0), true) else layout.setText(font, s, color, 0f, Align.left, false)
        set(Color(c.r, c.g, c.b, c.a * alpha)); val wide = if (within > 0) within else layout.width
        val left = floor(when { align and Align.right != 0 -> x - wide; align and Align.left != 0 -> x; else -> x - wide / 2 } + .5f); val up = floor(y + (if (within > 0) layout.height else font.capHeight) / 2 + .5f)
        if (edge != null) { set(Color(edge.r, edge.g, edge.b, edge.a * alpha)); for (dx in -1..1) for (dy in -2..1) if (dx != 0 || dy != 0) font.draw(batch, layout, left + dx, up + dy); set(Color(c.r, c.g, c.b, c.a * alpha)) }
        font.draw(batch, layout, left, up); return wide
    }
    /** A plate with its corners cut off, a dark line round it, a light one on top and a thick foot: `press` lets it sink. */
    fun plate(x: Float, y: Float, w: Float, h: Float, c: Color, foot: Float = 3f, press: Float = 0f, alpha: Float = 1f, light: Boolean = true) {
        val d = floor(foot * press + .5f); val a = floor(x); val b = floor(y) - d + foot; val hh = h - foot
        fun body(px: Float, py: Float, pw: Float, ph: Float, q: Color, m: Float = alpha) { box(px + 2, py, pw - 4, ph, q, m); box(px + 1, py + 1, 1f, ph - 2, q, m); box(px + pw - 2, py + 1, 1f, ph - 2, q, m); box(px, py + 2, 1f, ph - 4, q, m); box(px + pw - 1, py + 2, 1f, ph - 4, q, m) }
        body(a - 1, b - foot + d - 1, w + 2, hh + foot - d + 2, Ink.NIGHT); if (foot - d > 0) body(a, b - foot + d, w, hh, TMP.set(c).mul(.55f, .52f, .58f, 1f)); body(a, b, w, hh, c)
        if (light) { box(a + 2, b + hh - 1, w - 4, 1f, TMP.set(c).lerp(Ink.WHITE, .45f), alpha); }
    }
    override fun dispose() { batch.dispose(); page.dispose(); world.dispose(); shaders.forEach { it.dispose() }; fonts.values.forEach { it.dispose() }; pictures.values.forEach { it.texture.dispose() }; icons.values.firstOrNull()?.texture?.dispose(); dot.texture.dispose(); quad.dispose() }
    private companion object { val TMP = Color() }
}

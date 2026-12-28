package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Disposable
import com.jeiel85.retropixelracer.core.Shape
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The picture with everything written along the road, and where on it each sign is (tools/signs.py). */
class Signs : Disposable {
    val picture = Texture(Gdx.files.internal("gfx/signs.png"))
    private val places = Gdx.files.internal("gfx/signs.txt").readString().lines().map { it.split(" ") }.filter { it.size == 5 }.associate { it[0] to TextureRegion(picture, it[1].toInt(), it[2].toInt(), it[3].toInt(), it[4].toInt()) }
    private fun count(s: String) = places.keys.count { it.startsWith(s) }
    val boards = count("board"); val ways = count("way"); val shops = count("shop")
    fun at(name: String): TextureRegion = places.getValue(name)
    override fun dispose() = picture.dispose()
}

/** The cars as tools/cars.py made them, and what they are painted with. */
class Fleet : Disposable {
    val meshes: Array<Mesh>
    init {
        val b = ByteBuffer.wrap(Gdx.files.internal("gfx/cars.bin").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        meshes = Array(b.int) { val n = b.int; val v = FloatArray(n * 9) { b.float }; Mesh(true, n, 0, VertexAttribute(Usage.Position, 3, "a_position"), VertexAttribute(Usage.Normal, 3, "a_normal"), VertexAttribute(Usage.TextureCoordinates, 3, "a_texCoord0")).also { it.setVertices(v) } }
    }
    override fun dispose() = meshes.forEach { it.dispose() }

    /** A coat of paint: all thirteen materials of a car (see tools/cars.py). */
    class Coat(paint: String, stripe: String, cream: String = "F3E9D2") {
        val mats = FloatArray(39); val body: Color = Color.valueOf(paint)
        init { listOf(paint, stripe, "263442", "222228", "E23022", "FFF0BE", "969EA4", cream, "1A1A1E", "AAAAAA", "F3E9D2", "AA7A46", "141212").forEachIndexed { i, h -> Color.valueOf(h).let { mats[i * 3] = it.r; mats[i * 3 + 1] = it.g; mats[i * 3 + 2] = it.b } } }
    }
    companion object {
        val MINE = Coat("D64226", "F3E9D2")
        private val PLAIN = listOf(Coat("E6DCC6", "3C6E84"), Coat("2F7A86", "F3E9D2"), Coat("E0A832", "2E2C40"), Coat("4A6A94", "F3E9D2"), Coat("7A9A6C", "F3E9D2"), Coat("D4D6D0", "4A6A94"), Coat("8A6248", "E6DCC6"), Coat("A8CCB4", "3C6E5C"), Coat("464C5C", "E0A832"), Coat("C89A5C", "F3E9D2"))
        private val WEAVE = listOf(Coat("EEF0EC", "2F6FA8"), Coat("3A84C4", "F6DE4C"), Coat("F2D24A", "2E6A52"))
        private val BLOCK = listOf(Coat("34343E", "F3E9D2"), Coat("22483E", "E0A832"), Coat("44342E", "E6893A"))
        private val BRAKE = listOf(Coat("A8D0C4", "F3E9D2"), Coat("EFE6CE", "E6893A"), Coat("BFD4E0", "4A6A94"))
        private val HAUL = listOf(Coat("3A6A8E", "F3E9D2", "DCDCD4"), Coat("E0A03A", "2E2C40", "E8E0CC"), Coat("5E7A58", "F3E9D2", "CFD6CC"), Coat("9A9EA4", "D64226", "E4E4DE"))
        val CHIEF = Coat("1E2028", "F0B43A")
        fun of(shape: Shape, n: Int): Coat = when (shape) { Shape.CHIEF -> CHIEF; Shape.TRUCK -> HAUL[n % HAUL.size]; Shape.RALLY -> WEAVE[n % WEAVE.size]; Shape.MUSCLE -> BLOCK[n % BLOCK.size]; Shape.VAN -> BRAKE[n % BRAKE.size]; else -> PLAIN[n % PLAIN.size] }
    }
}

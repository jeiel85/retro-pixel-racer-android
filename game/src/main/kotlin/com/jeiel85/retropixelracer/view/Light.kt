package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Vector3
import com.jeiel85.retropixelracer.core.Theme
import kotlin.math.cos
import kotlin.math.sin

/** The light at one moment: three colours of the sky, the haze, what the sun and what the shade do to a colour, and where the sun stands. */
class Light(top: String, mid: String, low: String, fog: String, sun: String, shade: String, land: String, var high: Float, var lamp: Float = 0f, var stars: Float = 0f, var cloudy: Float = .6f, var near: Float = 90f, var far: Float = 330f) {
    val top: Color = Color.valueOf(top); val mid: Color = Color.valueOf(mid); val low: Color = Color.valueOf(low); val fog: Color = Color.valueOf(fog)
    val sun: Color = Color.valueOf(sun); val shade: Color = Color.valueOf(shade); val land: Color = Color.valueOf(land)
    val dir = Vector3(0f, 1f, 0f)
    fun set(a: Light, b: Light, u: Float, round: Float) {
        for ((c, d, e) in listOf(Triple(top, a.top, b.top), Triple(mid, a.mid, b.mid), Triple(low, a.low, b.low), Triple(fog, a.fog, b.fog), Triple(sun, a.sun, b.sun), Triple(shade, a.shade, b.shade), Triple(land, a.land, b.land))) c.set(d).lerp(e, u)
        fun m(x: Float, y: Float) = x + (y - x) * u
        high = m(a.high, b.high); lamp = m(a.lamp, b.lamp); stars = m(a.stars, b.stars); cloudy = m(a.cloudy, b.cloudy); near = m(a.near, b.near); far = m(a.far, b.far)
        val h = Math.toRadians(high.toDouble()).toFloat(); val r = Math.toRadians(round.toDouble()).toFloat(); dir.set(sin(r) * cos(h), sin(h), cos(r) * cos(h))
    }
    companion object {
        fun blank() = Light("000000", "000000", "000000", "000000", "000000", "000000", "000000", 0f)
        /** Every road has its own hours, from the last place (0) to the first (1). */
        private val HOURS: Map<Theme, List<Pair<Float, Light>>> = mapOf(
            Theme.COAST to listOf(
                0f to Light("3478B0", "74B0CE", "F0DDB0", "E6D8B4", "FFF0CC", "7488B0", "5E8278", 34f, cloudy = .8f),
                .4f to Light("37629A", "C9A27C", "FFD07A", "F0BC7C", "FFD090", "6A6C98", "6A6A74", 13f, cloudy = .8f),
                .72f to Light("27396A", "B8645A", "FF9A4E", "DE7E50", "FFA060", "4E4C80", "5A4860", 4f, .75f, cloudy = .8f),
                1f to Light("0E1A3E", "2A4672", "7C8C98", "3E5A80", "8CA0CC", "2C3866", "2C3C5C", 26f, 1f, 1f, .6f)),
            Theme.FIELDS to listOf(
                0f to Light("4E7098", "A8B8B4", "F6DEB2", "DCD6BC", "FFDCA6", "6C7EA0", "6C8078", 8f, cloudy = .5f, near = 50f, far = 260f),
                .5f to Light("3A84C2", "88C2DE", "E8EED4", "D6E4D2", "FFF4D4", "7E92B4", "5E8C80", 32f, cloudy = .9f),
                1f to Light("2670BA", "68AEDC", "D6ECE8", "C4E0DE", "FFFAE2", "7E98BC", "548C86", 52f, cloudy = 1f)),
            Theme.PASS to listOf(
                0f to Light("4E78A4", "B4B8A2", "F4CC88", "DCBE8E", "FFD898", "6C6C90", "7C6858", 20f, cloudy = .7f),
                .38f to Light("2E3E6C", "A8644E", "F6964C", "BC704E", "FFA25E", "4C4A74", "5C4450", 5f, .7f, cloudy = .7f),
                .66f to Light("0A1130", "1C2E58", "40597E", "263A62", "8EA6D8", "28325E", "26365A", 32f, 1f, 1f, .4f),
                1f to Light("070C24", "142248", "2E4870", "1C2E54", "92AADC", "242E58", "202E50", 44f, 1f, 1f, .3f)),
            Theme.CITY to listOf(
                0f to Light("0E1330", "2A3056", "8E6C54", "504A5A", "94A0C8", "363E64", "3A3E58", 40f, 1f, .7f, .5f),
                .7f to Light("0A0F28", "1C284C", "545C74", "323A58", "8C9CCC", "303A60", "2E3856", 50f, 1f, 1f, .4f),
                1f to Light("1E3E70", "7890A6", "F4BE80", "BCA494", "FFCC94", "5A668E", "586078", 4f, .55f, 0f, .7f)),
            Theme.SNOW to listOf(
                0f to Light("8298AC", "A8B8C4", "CCD6DA", "C6D2D8", "F2F2EE", "8C9CB8", "8896A4", 40f, cloudy = 1f, near = 40f, far = 230f),
                .55f to Light("93A5B5", "B2C0C9", "CED8DC", "CCD6DB", "ECEEEE", "8E9EBA", "95A2AE", 36f, .3f, cloudy = 1f, near = 18f, far = 150f),
                1f to Light("2E5C98", "88AAC8", "FBD9AE", "DCD0C6", "FFE2B4", "6E82B2", "7C90AC", 9f, cloudy = .6f)),
            Theme.SALT to listOf(
                0f to Light("16264E", "46648C", "DE9C74", "9A8488", "D8A890", "485688", "4A5678", 1.5f, .8f, .3f, .7f),
                .45f to Light("2E5C98", "9CA8AC", "FFC878", "F2C28C", "FFD494", "66749E", "7C7C88", 7f, .1f, cloudy = .8f),
                1f to Light("2F80C4", "86C4E0", "F0F2E2", "E2ECE4", "FFFAE4", "8298BC", "7C9CA8", 30f, cloudy = .9f)),
        )
        fun at(theme: Theme, t: Float, into: Light, round: Float) { val l = HOURS.getValue(theme); var i = 0; while (i < l.size - 2 && t > l[i + 1].first) i++; into.set(l[i].second, l[i + 1].second, ((t - l[i].first) / (l[i + 1].first - l[i].first)).coerceIn(0f, 1f), round) }
    }
}

package com.jeiel85.retropixelracer.view

import com.jeiel85.retropixelracer.core.Gear
import com.jeiel85.retropixelracer.core.Garage
import com.jeiel85.retropixelracer.core.Part
import com.jeiel85.retropixelracer.core.Season
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What the code asks for by name is among the pictures and sounds that the tools have made. */
class PicturesTest {
    private val assets = File("../assets"); private fun names(file: String) = File(assets, file).readLines().map { it.substringBefore(" ") }.toSet()
    @Test fun `a gate for every place that is asked for`() { val have = names("gfx/signs.txt"); for (r in 0 until Season.TOTAL) for (c in Season.course(r).cuts) assertTrue("cut$c of round $r", "cut$c" in have); assertTrue("start" in have && "finish" in have) }
    @Test fun `an icon for every part and gear`() { val have = names("gfx/icons.txt"); for (n in Part.entries.map { it.name } + Gear.entries.map { it.name }) assertTrue(n, n.lowercase() in have) }
    @Test fun `every sound is there`() { for (n in SOUNDS + listOf("race", "menu", "engine", "wind", "heat")) assertTrue(n, File(assets, "sound/$n.ogg").length() > 1000) }
    @Test fun `everything has a name and a word about it, in both languages`() {
        for (k in listOf(true, false)) { Words.korean = k; for (p in Part.entries) assertTrue("$p", Words.name(p).isNotEmpty() && Words.effect(p).isNotEmpty()); for (g in Gear.entries) assertTrue("$g", Words.name(g).isNotEmpty() && Words.effect(g).isNotEmpty()); for (r in Garage.RIDES) assertTrue("${r.shape}", Words.name(r.shape).isNotEmpty() && Words.effect(r.shape).isNotEmpty()); for (r in 0 until Season.TOTAL) assertTrue(Words.round(r).isNotEmpty() && Words.league(r).isNotEmpty()) }
    }
}

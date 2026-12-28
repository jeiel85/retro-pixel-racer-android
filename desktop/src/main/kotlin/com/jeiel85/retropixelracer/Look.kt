package com.jeiel85.retropixelracer

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.jeiel85.retropixelracer.core.Bot
import com.jeiel85.retropixelracer.core.Driver
import com.jeiel85.retropixelracer.core.Phase
import com.jeiel85.retropixelracer.core.Race
import com.jeiel85.retropixelracer.core.Season
import com.jeiel85.retropixelracer.core.Garage
import com.jeiel85.retropixelracer.core.Tune
import com.jeiel85.retropixelracer.view.Feel
import com.jeiel85.retropixelracer.view.Kit
import com.jeiel85.retropixelracer.view.Scene
import com.jeiel85.retropixelracer.view.Stage
import com.jeiel85.retropixelracer.view.View
import java.util.zip.Deflater

internal val SIZE = (System.getenv("SIZE") ?: "540x1200").split("x").map { it.toInt() }
internal fun hidden() = Lwjgl3ApplicationConfiguration().also { it.setInitialVisible(false); it.setWindowedMode(64, 64); it.disableAudio(true) }
/** What is on the sheet now, as a picture. */
internal fun shoot(kit: Kit, path: String) { kit.page.begin(); val p = Pixmap.createFromFrameBuffer(0, 0, kit.w, kit.h); kit.page.end(); PixmapIO.writePNG(FileHandle(path), p, Deflater.BEST_SPEED, true); p.dispose() }
private object Mute : Feel { override fun sound(name: String, volume: Float, pitch: Float, pan: Float) {}; override fun knock(ms: Int, strength: Float) {}; override fun hum(name: String, volume: Float, pitch: Float) {} }

/** The road alone, without words: "look <folder> <round> <seed> <second> <second> ... [title]". A skilled hand drives. */
internal fun look(a: List<String>) {
    val round = a[1].toInt(); val seed = a[2].toInt(); val at = a.drop(3).mapNotNull { it.toFloatOrNull() }.sorted(); val title = "title" in a
    Lwjgl3Application(object : ApplicationAdapter() {
        override fun create() {
            val kit = Kit(); kit.resize(SIZE[0], SIZE[1]); val stage = Stage(kit); val race = Race(Season.course(round), Garage.RIDES[0], Tune(3, 3, 3, 3), seed); val scene = Scene(stage, Mute, race, round, seed); if (title) scene.view = View.TITLE; val d = Driver(Bot.SKILLED, seed); var t = 0f; var n = 0; var worst = 0L; var sum = 0L; var frames = 0
            while (n < at.size) {
                if (race.phase == Phase.PICK) race.take(d.pick(race)); if (race.phase == Phase.RUN) d.drive(race); race.step(); race.events.forEach(scene::happen); race.events.clear(); scene.step(1f / 60, 0f); t += 1f / 60
                if (t > at[n] - .1f) { val b = System.nanoTime(); scene.draw(); kit.begin(); kit.batch.end(); scene.compose(); kit.batch.begin(); kit.end(); Gdx.gl.glFinish(); val e = System.nanoTime() - b; worst = maxOf(worst, e); sum += e; frames++ }
                if (t >= at[n]) { shoot(kit, "${a[0]}/r$round-%02d.png".format(n)); println("%.1f s: %s, place %d, s %.0f v %.0f heat %.1f".format(t, race.phase, race.rank, race.s, race.v, race.heat)); n++ }
            }
            println("a picture takes %.1f ms, at worst %.1f; a block has ${scene.corners} corners at most; gl ${Gdx.gl.glGetError()}".format(sum / 1e6 / frames, worst / 1e6)); scene.dispose(); stage.dispose(); kit.dispose(); Gdx.app.exit()
        }
    }, hidden())
}

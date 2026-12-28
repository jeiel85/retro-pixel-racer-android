package com.jeiel85.retropixelracer.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable
import kotlin.math.max
import kotlin.math.min

/** Every sound but the music. (All are read at the start: Android reads them in the background, and one that is not read yet stays silent.) */
internal val SOUNDS = listOf("go", "hook", "full", "launch", "perfect", "hit", "pass", "bump", "crash", "rail", "gate", "chain", "win", "done", "lost", "tick", "button", "part", "coin", "buy", "engine", "wind", "heat")

/** Plays the sounds and the music, and shakes the hand, as far as the player wants them. */
class Ears(private val host: Host) : Feel, Disposable {
    var sounds = true
    var music = true
    var shakes = true
    private val loaded = HashMap<String, Sound>()
    private val last = HashMap<String, Long>()
    private var tune: Music? = null
    private var name = ""
    private var level = 0f

    init { SOUNDS.forEach(::get) }
    private fun get(n: String) = loaded.getOrPut(n) { Gdx.audio.newSound(Gdx.files.internal("sound/$n.ogg")) }

    override fun sound(name: String, volume: Float, pitch: Float, pan: Float) {
        if (!sounds) return
        // (Many cars may fly in one moment: the same sound again within a blink only makes noise.)
        val now = System.nanoTime(); if (now - (last[name] ?: 0L) < 28_000_000L) return
        last[name] = now; get(name).play(volume * .9f, pitch.coerceIn(.5f, 2f), pan)
    }
    private val loops = HashMap<String, Long>()
    override fun hum(name: String, volume: Float, pitch: Float) {
        val s = get(name); val id = loops[name]; val loud = if (sounds) volume else 0f
        if (loud <= .004f) { if (id != null) { s.stop(id); loops.remove(name) }; return }
        if (id == null || id == -1L) loops[name] = s.loop(loud, pitch.coerceIn(.5f, 2f), 0f) else { s.setVolume(id, loud); s.setPitch(id, pitch.coerceIn(.5f, 2f)) }
    }
    /** Nothing goes on humming when the game is stopped. */
    fun hush() { for ((n, id) in loops) get(n).stop(id); loops.clear() }
    override fun knock(ms: Int, strength: Float) { if (shakes) host.knock(ms, strength) }

    /** Which music there should be ("" for none); it comes and goes softly. */
    fun play(want: String, dt: Float, quiet: Boolean = false) {
        val goal = if (!music || want != name) 0f else if (quiet) .16f else .46f
        level = if (level < goal) min(goal, level + dt * .6f) else max(goal, level - dt * 1.4f); tune?.volume = level
        if (want != name && level <= 0f) { tune?.dispose(); tune = null; name = want; if (want.isNotEmpty()) tune = Gdx.audio.newMusic(Gdx.files.internal("sound/$want.ogg")).also { it.isLooping = true; it.volume = 0f; if (music) it.play() } }
        tune?.let { if (music && !it.isPlaying) it.play() else if (!music && it.isPlaying && level <= 0f) it.pause() }
    }
    override fun dispose() { loaded.values.forEach { it.dispose() }; tune?.dispose() }
}
/** Hears nothing: for the races that go on behind a menu. */
object Still : Feel { override fun sound(name: String, volume: Float, pitch: Float, pan: Float) {}; override fun knock(ms: Int, strength: Float) {}; override fun hum(name: String, volume: Float, pitch: Float) {} }

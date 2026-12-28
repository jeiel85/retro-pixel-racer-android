package com.jeiel85.retropixelracer.view

/** What is heard and felt. The road knows only this. */
interface Feel {
    /** A sound by its name (assets/sound), so loud, so high (1 as it was made), from the left (-1) or the right (1). */
    fun sound(name: String, volume: Float = 1f, pitch: Float = 1f, pan: Float = 0f)
    /** A shake of the hand: so many thousandths of a second, so strong (0 to 1). */
    fun knock(ms: Int, strength: Float)
    /** A sound that goes on without end (an engine, the wind): so loud now (0: silent), so high. */
    fun hum(name: String, volume: Float, pitch: Float)
}

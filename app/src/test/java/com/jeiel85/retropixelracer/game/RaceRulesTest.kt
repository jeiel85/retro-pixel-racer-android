package com.jeiel85.retropixelracer.game

import com.jeiel85.retropixelracer.data.entity.TrackState
import org.junit.Assert.assertEquals
import org.junit.Test

class RaceRulesTest {

    private val tracks = listOf(
        TrackState("track_forest", "Green Valley", "FOREST", "EASY", 1200, unlocked = true),
        TrackState("track_desert", "Dusty Ruins", "DESERT", "NORMAL", 1800, unlocked = true),
        TrackState("track_neon", "Pixel Neon Grid", "NEON", "HARD", 2400, unlocked = false)
    )

    @Test
    fun unlockedSelectionIsUsed() {
        assertEquals("track_desert", RaceRules.resolveRaceTrackId("track_desert", tracks))
    }

    @Test
    fun lockedSelectionFallsBackToDefaultTrack() {
        assertEquals("track_forest", RaceRules.resolveRaceTrackId("track_neon", tracks))
    }

    @Test
    fun missingSelectionFallsBackToDefaultTrack() {
        assertEquals("track_forest", RaceRules.resolveRaceTrackId(null, tracks))
        assertEquals("track_forest", RaceRules.resolveRaceTrackId("track_unknown", tracks))
        assertEquals("track_forest", RaceRules.resolveRaceTrackId("track_desert", emptyList()))
    }
}

package com.jeiel85.retropixelracer.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CarTuningTest {

    @Test
    fun idealRaceMillis_matchesAccelerateThenCruise() {
        // 레벨 1: 최고 160 km/h(44.44 m/s), 가속 35 km/h/s → 4.571초 동안 101.6 m, 남은 1098.4 m는 24.714초
        assertEquals(29286.0, CarTuning.idealRaceMillis(1200, speedLevel = 1, engineLevel = 1).toDouble(), 5.0)
    }

    @Test
    fun idealRaceMillis_shortTrackEndsWhileAccelerating() {
        // 50 m는 최고 속도에 닿기 전에 끝난다: t = sqrt(2d/a), a = 35/3.6 m/s²
        assertEquals(3207.0, CarTuning.idealRaceMillis(50, speedLevel = 1, engineLevel = 1).toDouble(), 5.0)
    }

    @Test
    fun upgradesMakeTheIdealTimeShorter() {
        val base = CarTuning.idealRaceMillis(2400, 1, 1)
        assertTrue(CarTuning.idealRaceMillis(2400, 2, 1) < base)
        assertTrue(CarTuning.idealRaceMillis(2400, 1, 2) < base)
    }
}

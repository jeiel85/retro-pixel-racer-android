package com.jeiel85.retropixelracer.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BotRecordsTest {

    private val trackLengths = listOf(1200, 1800, 2400, 3000, 4000, 5000)

    @Test
    fun botsAreListedFastestFirstAndDeterministic() {
        for (length in trackLengths) {
            val bots = BotRecords.forTrack(length)
            assertEquals(5, bots.size)
            assertEquals(bots.sortedBy { it.timeMillis }, bots)
            assertEquals(bots, BotRecords.forTrack(length))
        }
    }

    @Test
    fun newPlayerCanBeatTheLastBotButNotTheFirst() {
        for (length in trackLengths) {
            val bots = BotRecords.forTrack(length)
            val beginnerIdeal = CarTuning.idealRaceMillis(length, 1, 1)
            // 예전 봇 기록은 레벨 1의 이상 기록보다 두 배 가까이 느려 누구나 항상 1위였다.
            assertTrue("length=$length 1위 봇이 레벨 1보다 느림", bots.first().timeMillis < beginnerIdeal)
            // 충돌 몇 번(이상 기록의 +20%)까지는 꼴찌 봇을 이길 수 있다.
            assertTrue("length=$length 꼴찌 봇을 이길 수 없음", bots.last().timeMillis > beginnerIdeal * 1.2)
        }
    }

    @Test
    fun maxedCarCanTakeFirstPlace() {
        for (length in trackLengths) {
            val maxedIdeal = CarTuning.idealRaceMillis(length, CarTuning.MAX_LEVEL, CarTuning.MAX_LEVEL)
            assertTrue(BotRecords.forTrack(length).first().timeMillis > maxedIdeal * 1.1)
        }
    }
}

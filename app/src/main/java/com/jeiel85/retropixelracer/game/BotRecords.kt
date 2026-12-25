package com.jeiel85.retropixelracer.game

/**
 * 리더보드에 넣는 봇 기록. 트랙 길이와 차량 성능 식([CarTuning])에서 계산하므로 항상 같은 값이 나온다.
 *
 * 봇마다 튜닝 레벨과 "실수 여유"(충돌·감속으로 이상적인 기록보다 느려지는 비율)를 갖는다.
 * 처음 시작한 플레이어(레벨 1)는 깔끔하게 달리면 맨 아래 봇을 이기고, 업그레이드를 해야 위로 올라가며,
 * 최고 레벨에서는 1위를 할 수 있다.
 */
object BotRecords {

    data class BotRecord(val playerName: String, val carName: String, val timeMillis: Long)

    private data class Bot(val name: String, val car: String, val level: Int, val slack: Double)

    private val roster = listOf(
        Bot("RetroGamer", "Formula One", level = 8, slack = 1.12),
        Bot("NeonShifter", "Neon GT", level = 6, slack = 1.15),
        Bot("ApexViper", "Interceptor", level = 4, slack = 1.18),
        Bot("ChronoRider", "Classic RX", level = 2, slack = 1.22),
        Bot("SpeedyGons", "Classic RX", level = 1, slack = 1.35)
    )

    /** 빠른 순서. */
    fun forTrack(lengthMeters: Int): List<BotRecord> = roster.map { bot ->
        val ideal = CarTuning.idealRaceMillis(lengthMeters, speedLevel = bot.level, engineLevel = bot.level)
        BotRecord(bot.name, bot.car, Math.round(ideal * bot.slack))
    }
}

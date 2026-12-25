package com.jeiel85.retropixelracer.game

/**
 * 업그레이드 레벨이 차량 성능으로 바뀌는 식. 레이스 화면과 리더보드 봇 기록이 같은 식을 쓴다
 * (봇 기록이 실제로 낼 수 있는 기록과 동떨어지지 않게).
 */
object CarTuning {
    const val MAX_LEVEL = 10

    /** SPEED 레벨별 최고 속도(km/h). */
    fun maxSpeedKmph(speedLevel: Int): Float = 160f + (speedLevel - 1) * 20f

    /** ENGINE 레벨별 가속(km/h per second). */
    fun accelerationKmphPerSec(engineLevel: Int): Float = 35f + (engineLevel - 1) * 10f

    /** HANDLING 레벨별 조향 속도(도로 폭 단위 per second). */
    fun steeringPower(handlingLevel: Int): Float = 1.2f + (handlingLevel - 1) * 0.2f

    /**
     * 정지 상태에서 출발해 한 번도 부딪히거나 감속하지 않고 달렸을 때의 완주 시간(ms).
     * 그 레벨에서 낼 수 있는 기록의 하한이다.
     */
    fun idealRaceMillis(lengthMeters: Int, speedLevel: Int, engineLevel: Int): Long {
        val topMps = maxSpeedKmph(speedLevel) / 3.6
        val accelMps2 = accelerationKmphPerSec(engineLevel) / 3.6
        val accelSeconds = topMps / accelMps2
        val accelMeters = 0.5 * topMps * accelSeconds
        val seconds = if (lengthMeters <= accelMeters) {
            Math.sqrt(2.0 * lengthMeters / accelMps2)
        } else {
            accelSeconds + (lengthMeters - accelMeters) / topMps
        }
        return Math.round(seconds * 1000.0)
    }
}

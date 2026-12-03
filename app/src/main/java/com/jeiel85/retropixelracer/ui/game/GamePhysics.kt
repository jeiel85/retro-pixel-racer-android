package com.jeiel85.retropixelracer.ui.game

/**
 * 게임 루프의 시간·충돌 계산 중 Compose 상태와 무관한 순수 계산. JVM 단위 테스트로 검증한다.
 */
internal object GamePhysics {

    /**
     * 한 프레임에 반영할 최대 시간(초). 메인 스레드가 멈췄다 풀리면(GC, 무거운 프레임, 백그라운드 복귀)
     * 측정된 경과 시간이 수백 ms가 되고, 그대로 쓰면 차가 한 프레임에 수십 m를 건너뛰어 충돌 판정을 지나친다.
     */
    const val MAX_FRAME_SECONDS = 0.05f

    /** 충돌·코인 판정 거리(앞뒤 각각, m). */
    const val HIT_HALF_WINDOW_METERS = 3f

    fun clampFrameSeconds(elapsedSec: Float): Float {
        if (elapsedSec.isNaN() || elapsedSec <= 0f) return 0f
        return elapsedSec.coerceAtMost(MAX_FRAME_SECONDS)
    }

    /**
     * 이번 프레임 동안 요소와 플레이어의 상대 거리(요소 - 플레이어)가 [-halfWindow, halfWindow] 구간을 지났는지.
     * 프레임 끝 위치만 보면 한 프레임 이동량이 구간 폭(6 m)보다 클 때 요소를 통과해 버린다(터널링).
     */
    fun crossedHitWindow(
        previousRelative: Float,
        currentRelative: Float,
        halfWindow: Float = HIT_HALF_WINDOW_METERS
    ): Boolean {
        val low = minOf(previousRelative, currentRelative)
        val high = maxOf(previousRelative, currentRelative)
        return high >= -halfWindow && low <= halfWindow
    }
}

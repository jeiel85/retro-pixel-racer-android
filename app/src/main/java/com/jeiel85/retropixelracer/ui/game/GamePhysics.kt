package com.jeiel85.retropixelracer.ui.game

import kotlin.math.abs
import kotlin.math.sqrt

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

    // --- 화면 투영 (그리기와 판정이 같은 값을 쓴다) ---

    /** 지평선의 화면 세로 위치(0=위, 1=아래). */
    const val HORIZON_Y = 0.45f

    /** 플레이어 차가 그려지는 화면 세로 위치. */
    const val PLAYER_CAR_Y = 0.82f

    /** 도로 위 물체가 보이는 거리 범위(m). */
    const val VIEW_DISTANCE_METERS = 350f

    /** 플레이어가 좌우로 움직일 때 도로가 반대로 밀리는 비율(도로 폭 대비). */
    private const val ROAD_CAMERA_SHIFT = 0.35f

    /** 도로 위 물체의 roadX 1.0이 차지하는 폭(도로 폭 대비). */
    const val ROAD_ELEMENT_SPREAD = 0.5f

    /**
     * 플레이어와 같은 거리에 있는 물체가 플레이어 차 높이에 그려지게 하는 보정 거리(m).
     * 이 보정이 없으면 물체가 화면에서 차와 겹친 뒤 한참 더 내려가 화면 맨 아래에 닿을 때에야 판정이 난다.
     */
    val PLAYER_VIEW_OFFSET_METERS: Float =
        VIEW_DISTANCE_METERS * (1f - sqrt((PLAYER_CAR_Y - HORIZON_Y) / (1f - HORIZON_Y)))

    /** 지평선과 화면 맨 아래의 도로 폭(화면 폭 대비). */
    const val ROAD_WIDTH_HORIZON = 0.08f
    const val ROAD_WIDTH_BOTTOM = 0.85f

    /** 차 그림의 폭(배율 1일 때 px). */
    const val CAR_SPRITE_WIDTH = 22f

    /** 폭 1080 px 화면에서 플레이어 차를 그리는 배율. */
    private const val PLAYER_CAR_SCALE_AT_1080 = 3.6f

    /**
     * 장애물·차량과 부딪히는 좌우 거리(도로 좌표). 나란히 선 두 차의 그림이 맞닿는 간격(약 0.21)보다 조금 넓다.
     * 이보다 넓으면 화면에서 떨어져 있는 차와 부딪힌다.
     */
    const val CRASH_HALF_WIDTH = 0.22f

    /** 코인을 먹는 좌우 거리(도로 좌표). 충돌보다 조금 넉넉하다. */
    const val COIN_HALF_WIDTH = 0.35f

    /** 슬립스트림이 걸리는 좌우 거리(도로 좌표). */
    const val DRAFT_HALF_WIDTH = 0.35f

    /** 대전 상대가 출발하는 차선. 가운데에서 출발하는 플레이어와 겹치지 않는다. */
    const val RIVAL_START_LANE = 0.6f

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

    /**
     * 상대 거리(요소 - 플레이어, m)를 화면 깊이 비율로 바꾼다. 0 = 지평선, 1 = 화면 맨 아래.
     * 보이는 범위 밖이면 null.
     */
    fun depthPercent(relativeMeters: Float): Float? {
        val viewMeters = relativeMeters + PLAYER_VIEW_OFFSET_METERS
        if (viewMeters < 0f || viewMeters > VIEW_DISTANCE_METERS) return null
        return (VIEW_DISTANCE_METERS - viewMeters) / VIEW_DISTANCE_METERS
    }

    /** 깊이 비율의 화면 세로 위치(0=위, 1=아래). */
    fun screenYFraction(depthPercent: Float): Float =
        HORIZON_Y + depthPercent * depthPercent * (1f - HORIZON_Y)

    /**
     * 플레이어 차를 그리는 배율. 도로 폭처럼 화면 폭에 비례한다.
     * 고정 px 로 그리면 좁은 화면에서는 겹쳐도 안 부딪히고 넓은 화면에서는 떨어져 있어도 부딪힌다.
     */
    fun playerCarScale(canvasWidth: Float): Float = PLAYER_CAR_SCALE_AT_1080 * canvasWidth / 1080f

    /**
     * 도로 위 물체를 그리는 배율. 플레이어와 같은 거리에서 플레이어 차와 같은 배율이 된다.
     * 배율이 다르면 옆에 나란히 선 상대 차가 훨씬 작게 보여 판정 폭과 그림이 어긋난다.
     */
    fun elementScale(depthPercent: Float, canvasWidth: Float): Float {
        val playerDepthSquared = (PLAYER_CAR_Y - HORIZON_Y) / (1f - HORIZON_Y)
        return playerCarScale(canvasWidth) * depthPercent * depthPercent / playerDepthSquared
    }

    /**
     * 조향 값(playerX)을 도로 위 물체와 같은 좌표(roadX)로 바꾼다.
     * 차는 화면 가운데에 고정되고 도로가 밀리는데, 밀리는 비율과 물체가 퍼지는 비율이 달라서 둘을 그대로 비교하면
     * 화면에서 겹쳐 보이지 않는 물체와 판정이 난다.
     */
    fun playerRoadX(playerX: Float): Float = playerX * (ROAD_CAMERA_SHIFT / ROAD_ELEMENT_SPREAD)

    fun isLateralHit(playerX: Float, elementRoadX: Float, halfWidth: Float): Boolean =
        abs(playerRoadX(playerX) - elementRoadX) < halfWidth

    /** 이번 프레임에 장애물·차량과 부딪혔는지. 거리와 좌우 위치가 모두 겹쳐야 한다. */
    fun hitsObstacle(previousRelative: Float, currentRelative: Float, playerX: Float, elementRoadX: Float): Boolean =
        crossedHitWindow(previousRelative, currentRelative) && isLateralHit(playerX, elementRoadX, CRASH_HALF_WIDTH)

    /** 이번 프레임에 코인을 먹었는지. 코인 위를 지나가야 한다. */
    fun collectsCoin(previousRelative: Float, currentRelative: Float, playerX: Float, coinRoadX: Float): Boolean =
        crossedHitWindow(previousRelative, currentRelative) && isLateralHit(playerX, coinRoadX, COIN_HALF_WIDTH)

    /** 충돌한 대전 상대가 다시 달리기 시작할 차선. 플레이어 반대쪽이라 곧바로 다시 부딪히지 않는다. */
    fun rivalRecoveryLane(playerX: Float): Float =
        if (playerRoadX(playerX) >= 0f) -RIVAL_START_LANE else RIVAL_START_LANE
}

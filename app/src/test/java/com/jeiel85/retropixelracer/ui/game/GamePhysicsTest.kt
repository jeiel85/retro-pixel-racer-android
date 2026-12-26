package com.jeiel85.retropixelracer.ui.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamePhysicsTest {

    @Test
    fun clampFrameSeconds_keepsNormalFrame() {
        assertEquals(0.016f, GamePhysics.clampFrameSeconds(0.016f), 0f)
    }

    @Test
    fun clampFrameSeconds_capsLongStall() {
        // 메인 스레드가 2초 멈췄다 풀려도 한 프레임에는 최대 50 ms만 반영한다.
        assertEquals(GamePhysics.MAX_FRAME_SECONDS, GamePhysics.clampFrameSeconds(2f), 0f)
    }

    @Test
    fun clampFrameSeconds_rejectsNegativeAndNaN() {
        assertEquals(0f, GamePhysics.clampFrameSeconds(-0.5f), 0f)
        assertEquals(0f, GamePhysics.clampFrameSeconds(Float.NaN), 0f)
    }

    @Test
    fun crossedHitWindow_detectsElementSkippedInOneFrame() {
        // 한 프레임에 장애물 10 m 앞에서 8 m 뒤로 넘어감: 프레임 끝 위치(-8)만 보면 놓치는 경우
        assertFalse(-8f in -3f..3f)
        assertTrue(GamePhysics.crossedHitWindow(previousRelative = 10f, currentRelative = -8f))
    }

    @Test
    fun crossedHitWindow_detectsInsideWindow() {
        assertTrue(GamePhysics.crossedHitWindow(4f, 2f))
        assertTrue(GamePhysics.crossedHitWindow(-2.5f, -2.9f))
    }

    @Test
    fun crossedHitWindow_ignoresElementsAheadOrBehind() {
        assertFalse(GamePhysics.crossedHitWindow(20f, 10f))
        assertFalse(GamePhysics.crossedHitWindow(-4f, -10f))
    }

    // --- 화면 투영 ---

    @Test
    fun elementAtPlayerDistanceIsDrawnAtPlayerCarHeight() {
        // 판정이 나는 순간(상대 거리 0)에 물체가 플레이어 차 높이에 보여야 한다.
        val depth = GamePhysics.depthPercent(0f)!!
        assertEquals(GamePhysics.PLAYER_CAR_Y, GamePhysics.screenYFraction(depth), 0.001f)
    }

    @Test
    fun depthPercent_hidesElementsOutOfView() {
        assertEquals(null, GamePhysics.depthPercent(GamePhysics.VIEW_DISTANCE_METERS))
        assertEquals(null, GamePhysics.depthPercent(-GamePhysics.PLAYER_VIEW_OFFSET_METERS - 1f))
        // 방금 지나친 물체는 차 아래쪽에 아직 보인다.
        val justPassed = GamePhysics.depthPercent(-10f)!!
        assertTrue(GamePhysics.screenYFraction(justPassed) > GamePhysics.PLAYER_CAR_Y)
    }

    @Test
    fun elementBesidePlayerIsDrawnAtPlayerCarScale() {
        for (width in SCREEN_WIDTHS) {
            val beside = GamePhysics.elementScale(GamePhysics.depthPercent(0f)!!, width)
            assertEquals(GamePhysics.playerCarScale(width), beside, 0.001f)
            // 멀리 있는 물체는 더 작게 보인다.
            assertTrue(GamePhysics.elementScale(GamePhysics.depthPercent(100f)!!, width) < beside)
        }
    }

    // --- 코인 ---

    @Test
    fun coinIsCollectedOnlyWhenDrivenOver() {
        // 가운데(playerX 0)로 달리면 가운데 코인은 먹고, 도로 가장자리 코인은 지나쳐도 먹지 않는다.
        assertTrue(GamePhysics.collectsCoin(5f, -2f, playerX = 0f, coinRoadX = 0f))
        assertFalse(GamePhysics.collectsCoin(5f, -2f, playerX = 0f, coinRoadX = 0.7f))
        assertFalse(GamePhysics.collectsCoin(5f, -2f, playerX = 0f, coinRoadX = -0.7f))
    }

    @Test
    fun coinAheadIsNotCollectedEvenInSameLane() {
        assertFalse(GamePhysics.collectsCoin(40f, 30f, playerX = 0f, coinRoadX = 0f))
    }

    @Test
    fun coinAtRoadEdgeIsReachableBySteering() {
        // 코인은 roadX ±0.7 안에 놓인다. 도로 끝(playerX 1.0)까지 조향하면 먹을 수 있어야 한다.
        assertTrue(GamePhysics.collectsCoin(5f, -2f, playerX = 1.0f, coinRoadX = 0.7f))
        assertTrue(GamePhysics.collectsCoin(5f, -2f, playerX = -1.0f, coinRoadX = -0.7f))
    }

    // --- 충돌 ---

    @Test
    fun obstacleHitNeedsBothDistanceAndLane() {
        assertTrue(GamePhysics.hitsObstacle(5f, -2f, playerX = 0f, elementRoadX = 0.1f))
        assertFalse(GamePhysics.hitsObstacle(5f, -2f, playerX = 0f, elementRoadX = 0.5f))
        assertFalse(GamePhysics.hitsObstacle(60f, 50f, playerX = 0f, elementRoadX = 0f))
    }

    @Test
    fun carsCollideWhenTheirSpritesTouchOnAnyScreenWidth() {
        val depth = GamePhysics.depthPercent(0f)!!
        for (width in SCREEN_WIDTHS) {
            val roadWidth = width *
                (GamePhysics.ROAD_WIDTH_HORIZON + depth * (GamePhysics.ROAD_WIDTH_BOTTOM - GamePhysics.ROAD_WIDTH_HORIZON))
            val carWidth = GamePhysics.CAR_SPRITE_WIDTH * GamePhysics.playerCarScale(width)
            // 두 차의 옆면이 딱 맞닿는 도로 좌표 간격
            val touching = carWidth / (roadWidth * GamePhysics.ROAD_ELEMENT_SPREAD)
            assertTrue("폭 $width: 겹친 차가 안 부딪힘", GamePhysics.hitsObstacle(1f, -1f, 0f, touching * 0.99f))
            assertFalse("폭 $width: 떨어진 차와 부딪힘", GamePhysics.hitsObstacle(1f, -1f, 0f, touching * 1.25f))
        }
    }

    @Test
    fun lateralHitUsesWhatThePlayerSees() {
        // 차는 화면 가운데에 있고 도로가 밀린다: playerX 1.0일 때 차는 roadX 0.7 위치에 보인다.
        assertEquals(0.7f, GamePhysics.playerRoadX(1.0f), 0.0001f)
        assertTrue(GamePhysics.hitsObstacle(1f, -1f, playerX = 1.0f, elementRoadX = 0.7f))
        assertFalse(GamePhysics.hitsObstacle(1f, -1f, playerX = 1.0f, elementRoadX = 0.2f))
    }

    // --- 대전 상대 ---

    @Test
    fun rivalDoesNotCrashIntoPlayerOnTheStartLine() {
        // 출발선: 둘 다 거리 0, 플레이어는 가운데, 상대는 출발 차선. 첫 프레임에 충돌이 나면 안 된다.
        assertFalse(
            GamePhysics.hitsObstacle(
                previousRelative = 0f,
                currentRelative = 0.5f,
                playerX = 0f,
                elementRoadX = GamePhysics.RIVAL_START_LANE
            )
        )
    }

    @Test
    fun rivalInSameLaneStillCollides() {
        assertTrue(GamePhysics.hitsObstacle(4f, 2f, playerX = 0f, elementRoadX = 0f))
    }

    @Test
    fun rivalRecoversInLaneAwayFromPlayer() {
        for (playerX in listOf(-1.3f, -0.5f, 0f, 0.5f, 1.3f)) {
            val lane = GamePhysics.rivalRecoveryLane(playerX)
            assertFalse(
                "playerX=$playerX 에서 복귀 차선 $lane 이 다시 부딪힘",
                GamePhysics.hitsObstacle(0f, 0f, playerX, lane)
            )
        }
    }

    private companion object {
        val SCREEN_WIDTHS = listOf(480f, 720f, 1080f, 1280f, 1440f)
    }
}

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
}

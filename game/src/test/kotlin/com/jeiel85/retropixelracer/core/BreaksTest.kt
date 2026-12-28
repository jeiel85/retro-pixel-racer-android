package com.jeiel85.retropixelracer.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BreaksTest {
    @Test fun `no ad before the second race is over, and then not too soon after another`() {
        val b = Breaks(2, 180); assertFalse(b.due(0)); b.finished(); assertFalse(b.due(500)); b.finished(); assertTrue(b.due(500)); b.shown(500); b.finished(); assertFalse(b.due(679)); assertTrue(b.due(680))
    }
    @Test fun `one that was watched for something counts too`() { val b = Breaks(1, 180); b.shown(10); b.finished(); assertFalse(b.due(100)); assertTrue(b.due(190)) }
}

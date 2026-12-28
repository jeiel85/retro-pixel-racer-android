package com.jeiel85.retropixelracer

import org.junit.Assert.assertEquals
import org.junit.Test

class OldTest {
    @Test fun `what an upgrade of the old game had cost`() { assertEquals(0, Old.spent(1)); assertEquals(250, Old.spent(2)); assertEquals(750, Old.spent(3)); assertEquals(11_250, Old.spent(10)); assertEquals(0, Old.spent(-3)); assertEquals(11_250, Old.spent(99)) }
}

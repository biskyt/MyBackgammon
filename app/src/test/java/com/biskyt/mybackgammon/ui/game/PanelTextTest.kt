package com.biskyt.mybackgammon.ui.game

import org.junit.Assert.assertEquals
import org.junit.Test

class PanelTextTest {
    @Test
    fun `a lead shows its sign, with a minus sign when behind`() {
        assertEquals("+32", leadText(32))
        assertEquals("\u22126", leadText(-6))
        assertEquals("0", leadText(0))
    }
}

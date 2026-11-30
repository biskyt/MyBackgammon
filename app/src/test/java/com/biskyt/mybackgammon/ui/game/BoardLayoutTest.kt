package com.biskyt.mybackgammon.ui.game

import androidx.compose.ui.geometry.Offset
import com.biskyt.mybackgammon.core.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardLayoutTest {
    private val anticlockwise = BoardLayout(1000f, 800f)
    private val clockwise = BoardLayout(1000f, 800f, clockwise = true)

    @Test
    fun `clockwise is the mirror image`() {
        for (point in 1..24) {
            val a = anticlockwise.column(point)
            val c = clockwise.column(point)
            assertEquals(1000f - a.right, c.left, 0.01f)
            assertEquals(a.top, c.top, 0.01f)
        }
        assertEquals(1000f - anticlockwise.tray.right, clockwise.tray.left, 0.01f)
    }

    @Test
    fun `White's home is bottom right anticlockwise, bottom left clockwise`() {
        assertTrue(anticlockwise.column(1).left > 500f)
        assertTrue(clockwise.column(1).right < 500f)
        assertTrue(anticlockwise.column(1).top > 400f)
    }

    @Test
    fun `a tap finds the point under it, and none on the Undo button`() {
        for (layout in listOf(anticlockwise, clockwise)) {
            for (point in 1..24) assertEquals(Target.Point(point), layout.targetAt(layout.column(point).center))
            assertNull(layout.targetAt(layout.undoButton.center))
            assertEquals(Target.Off, layout.targetAt(layout.trayHalf(Side.WHITE).center))
            assertEquals(Target.Bar, layout.targetAt(Offset(layout.bar.center.x, layout.bar.top + 5f)))
        }
    }
}

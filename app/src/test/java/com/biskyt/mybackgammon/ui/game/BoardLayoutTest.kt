package com.biskyt.mybackgammon.ui.game

import androidx.compose.ui.geometry.Offset
import com.biskyt.mybackgammon.core.Side
import kotlin.math.abs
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
    fun `checkers stand apart while the point has room, and close up inside it when it has none`() {
        for (layout in listOf(anticlockwise, BoardLayout(1000f, 400f))) {
            for (point in listOf(6, 19)) {
                val column = layout.column(point)
                for (count in 2..15) {
                    val centres = (0 until count).map { layout.checkerCentre(point, it, count) }
                    val steps = centres.zipWithNext { a, b -> abs(b.y - a.y) }
                    // The same step all along the stack: apart when it fits, else closed up to fill the point.
                    steps.forEach { assertEquals(steps.first(), it, 0.01f) }
                    val fits = (count - 1) * layout.stackStep + layout.checker <= column.height - layout.labelHeight
                    if (fits) assertEquals(layout.stackStep, steps.first(), 0.01f)
                    // The steps are equal, so only the end checkers can go past the column.
                    for (end in listOf(centres.first(), centres.last())) {
                        assertTrue(end.y - layout.checker / 2 >= column.top - 0.01f)
                        assertTrue(end.y + layout.checker / 2 <= column.bottom + 0.01f)
                    }
                }
            }
            // Two or three checkers always have room to stand apart.
            assertEquals(layout.stackStep, abs(layout.checkerCentre(6, 1, 3).y - layout.checkerCentre(6, 2, 3).y), 0.01f)
        }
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

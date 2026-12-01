package com.biskyt.mybackgammon.ui.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DicePoseTest {
    /** Each die of two dice and of the four of a double. */
    private val dice = listOf(2 to 0, 2 to 1) + (0..3).map { 4 to it }

    @Test
    fun `each die stops with the roll on top`() {
        for (face in 1..6) {
            for ((count, index) in dice) {
                // At the end, the die only rocks down onto its face: the roll is on top already, and it does not change.
                for (step in 95..100) {
                    assertEquals(
                        "face $face, die $index of $count",
                        face,
                        topFace(diePose(face, index, count, step / 100f))
                    )
                }
            }
        }
    }

    @Test
    fun `the dice roll over their edges on the way`() {
        for (face in 1..6) {
            for ((count, index) in dice) {
                val tops = (0..100).map { topFace(diePose(face, index, count, it / 100f)) }
                // Each change of the face on top is a roll over an edge.
                val changes = tops.zipWithNext().count { (a, b) -> a != b }
                assertTrue("face $face, die $index of $count: $tops", changes >= 3)
            }
        }
    }

    /** A die moves up the screen (toward +y), so the part on its top goes forward, as on a wheel: it does not spin back. */
    @Test
    fun `the dice roll the way they move`() {
        for ((count, index) in dice) {
            for (step in 0..90 step 5) {
                val now = diePose(3, index, count, step / 100f)
                val top = now.back() * Z_AXIS
                val next = diePose(3, index, count, (step + 2) / 100f) * top
                assertTrue("die $index of $count at $step: $next", next.y > 0f)
            }
        }
    }

    @Test
    fun `a die on an edge is higher than one flat on a face`() {
        assertEquals(0f, diePose(5, 0, 2, 1f).height(), 0.01f)
        // Half a quarter turn over: on the edge, the middle is (sqrt 2 - 1) / 2 higher.
        assertEquals(0.207f, Spin.x(Math.PI.toFloat() / 4).height(), 0.001f)
    }

    private companion object {
        val Z_AXIS = Vec(0f, 0f, 1f)
    }
}

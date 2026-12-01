package com.biskyt.mybackgammon.ui.game

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DicePoseTest {
    /** The motions of two dice and of the four of a double, for many rolls. */
    private val motions = (1L..50L).flatMap { seed -> dieMotions(seed, 2) + dieMotions(seed, 4) }

    @Test
    fun `each die stops with the roll on top`() {
        for (face in 1..6) {
            for (m in motions) {
                // At its end, the die only rocks down onto its face: the roll is on top already, and it does not change.
                for (step in 95..100) assertEquals(face, topFace(diePose(face, m, m.at(step / 100f))))
            }
        }
    }

    @Test
    fun `the dice roll over their edges on the way`() {
        for (face in 1..6) {
            for (m in motions) {
                val tops = (0..100).map { topFace(diePose(face, m, it / 100f)) }
                // Each change of the face on top is a roll over an edge. The shortest roll is 2.8 quarter turns, so at
                // least 2 changes show at these steps.
                assertTrue("$tops", tops.zipWithNext().count { (a, b) -> a != b } >= 2)
            }
        }
    }

    /** The part on a die's top goes forward, the way that the die moves, as on a wheel: it does not spin back. */
    @Test
    fun `each die rolls the way it moves`() {
        for (m in motions) {
            val toward = m.direction
            for (step in 0..18) {
                val t = m.at(step / 20f)
                val top = diePose(3, m, t).back() * Vec(0f, 0f, 1f)
                val next = diePose(3, m, t + 0.01f) * top
                // The point that was at the top (0, 0, 1) moves along the heading: forward, and not much to either side.
                val moved = Vec(next.x, next.y, 0f)
                val across = Vec(cos(m.heading), -sin(m.heading), 0f)
                assertTrue("heading ${m.heading} at $t: $moved", (moved dot toward) > 3 * abs(moved dot across))
            }
        }
    }

    @Test
    fun `each die of a roll moves its own way, and each roll differs`() {
        for (count in listOf(2, 4)) {
            val dice = dieMotions(7, count)
            assertEquals(count, dice.map { it.heading }.distinct().size)
            assertEquals(count, dice.map { it.roll }.distinct().size)
            assertEquals(count, dice.map { it.stop }.distinct().size)
        }
        assertNotEquals(dieMotions(7, 2)[0].heading, dieMotions(8, 2)[0].heading)
    }

    /** A die shows at most about 1.4 sides wide (on an edge, turned), so two dice nearer than that would touch. */
    @Test
    fun `dice next to each other never touch on the way`() {
        for (seed in 1L..200L) {
            for (count in listOf(2, 4)) {
                val dice = dieMotions(seed, count)
                for (step in 0..50) {
                    val t = step / 50f
                    for (i in 0 until count - 1) {
                        val a = dice[i].offset(t)
                        val b = dice[i + 1].offset(t) + Offset(1f + diceGap(count), 0f)
                        val apart = maxOf(abs(b.x - a.x), abs(b.y - a.y))
                        assertTrue("seed $seed, dice $i and ${i + 1} of $count at $t: $apart", apart > 1.4f)
                    }
                }
            }
        }
    }

    /** The time of the whole roll when this die has rolled [part] of its own way. */
    private fun DieMotion.at(part: Float) = start + (stop - start) * part

    @Test
    fun `a die on an edge is higher than one flat on a face`() {
        assertEquals(0f, diePose(5, dieMotions(1, 2)[0], 1f).height(), 0.01f)
        // Half a quarter turn over: on the edge, the middle is (sqrt 2 - 1) / 2 higher.
        assertEquals(0.207f, Spin.x(Math.PI.toFloat() / 4).height(), 0.001f)
    }
}

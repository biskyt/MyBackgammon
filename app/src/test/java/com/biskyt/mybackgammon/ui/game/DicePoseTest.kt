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
    /** The motions of the two dice that roll, for many rolls. */
    private val motions = (1L..50L).flatMap { seed -> dieMotions(seed) }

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
        val dice = dieMotions(7)
        assertEquals(2, dice.map { it.heading }.distinct().size)
        assertEquals(2, dice.map { it.roll }.distinct().size)
        assertEquals(2, dice.map { it.stop }.distinct().size)
        assertNotEquals(dieMotions(7)[0].heading, dieMotions(8)[0].heading)
    }

    /** A die shows at most about 1.4 sides wide (on an edge, turned), so two dice nearer than that would touch. */
    @Test
    fun `the two dice never touch on the way`() {
        for (seed in 1L..200L) {
            val (a, b) = dieMotions(seed)
            for (step in 0..50) {
                val t = step / 50f
                val apart = a.offset(t) - (b.offset(t) + Offset(1f + PAIR_GAP, 0f))
                assertTrue("seed $seed at $t: $apart", maxOf(abs(apart.x), abs(apart.y)) > 1.4f)
            }
        }
    }

    @Test
    fun `a double rolls two dice, which then split into four`() {
        val motions = dieMotions(3)
        val double = listOf(5, 5, 5, 5)
        // While they roll, and as they stop: two dice, each one for two of the four.
        for (ms in listOf(0f, 500f, ROLL_MS.toFloat())) {
            val places = dicePlaces(double, Rolling(ms, motions))
            assertEquals(listOf(listOf(0, 1), listOf(2, 3)), places.map { it.shows })
        }
        val pair = dicePlaces(double, Rolling(ROLL_MS.toFloat(), motions))
        // As the split starts, each half is where its die stopped.
        val starting = dicePlaces(double, Rolling(ROLL_MS + 1f, motions))
        assertEquals(4, starting.size)
        for (i in 0..3) assertEquals(0f, (starting[i].at - pair[i / 2].at).getDistance(), 0.01f)
        // At the end, four dice in a row from left to right, smaller, flat, with the roll on top.
        val split = dicePlaces(double, Rolling(rollMs(double = true).toFloat(), motions))
        assertEquals(listOf(0, 1, 2, 3), split.map { it.shows.single() })
        assertEquals(split.sortedBy { it.at.x }, split)
        assertTrue(split.all { it.size < pair[0].size && it.at.y == 0f })
        assertTrue(split.all { topFace(it.pose) == 5 && it.pose.height() < 0.01f })
    }

    @Test
    fun `two dice that are not a double do not split`() {
        val motions = dieMotions(3)
        assertEquals(2, dicePlaces(listOf(6, 2), Rolling(rollMs(double = true).toFloat(), motions)).size)
    }

    /** The time of the whole roll when this die has rolled [part] of its own way. */
    private fun DieMotion.at(part: Float) = start + (stop - start) * part

    @Test
    fun `a die on an edge is higher than one flat on a face`() {
        assertEquals(0f, diePose(5, dieMotions(1)[0], 1f).height(), 0.01f)
        // Half a quarter turn over: on the edge, the middle is (sqrt 2 - 1) / 2 higher.
        assertEquals(0.207f, Spin.x(Math.PI.toFloat() / 4).height(), 0.001f)
    }
}

package com.biskyt.mybackgammon.core

import org.junit.Assert.assertTrue
import org.junit.Test

class DiceTest {
    @Test
    fun `every roll is a face from 1 to 6`() {
        val dice = SecureDice()
        repeat(10_000) { assertTrue(dice.roll() in 1..6) }
    }

    /**
     * A chi-squared check of 60,000 rolls. With fair dice the value is above 40 (5 degrees of freedom) less than once
     * in ten million runs, so this test does not fail by chance.
     */
    @Test
    fun `the faces come up equally often`() {
        val dice = SecureDice()
        val rolls = 60_000
        val counts = IntArray(6)
        repeat(rolls) { counts[dice.roll() - 1]++ }
        val expected = rolls / 6.0
        val chiSquared = counts.sumOf { (it - expected) * (it - expected) / expected }
        assertTrue("chi-squared $chiSquared for ${counts.toList()}", chiSquared < 40.0)
    }
}

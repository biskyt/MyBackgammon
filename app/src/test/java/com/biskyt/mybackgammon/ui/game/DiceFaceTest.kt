package com.biskyt.mybackgammon.ui.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiceFaceTest {
    @Test
    fun `the dice show the real roll for the last part of the tumble`() {
        for (face in 1..6) {
            for (index in 0..3) {
                for (step in 60..100) assertEquals(face, faceShown(face, index, step / 100f))
            }
        }
    }

    @Test
    fun `the dice show other faces early in the tumble`() {
        val early = (0..50).map { faceShown(5, 0, it / 100f) }.toSet()
        assertTrue("faces $early", early.size > 3)
        assertTrue(early.all { it in 1..6 })
    }
}

package com.biskyt.mybackgammon.ui.game

import com.biskyt.mybackgammon.core.GameResult
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.WinKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CelebrationTest {
    @Test
    fun `a gammon and a backgammon are celebrated, a single win and a dropped double are not`() {
        fun win(kind: WinKind, dropped: Boolean = false) = Celebration.of(GameResult(Side.WHITE, kind, cube = 2, dropped))
        assertNull(win(WinKind.SINGLE))
        assertNull(win(WinKind.GAMMON, dropped = true))
        assertEquals(Celebration.GAMMON, win(WinKind.GAMMON))
        assertEquals(Celebration.BACKGAMMON, win(WinKind.BACKGAMMON))
    }

    @Test
    fun `a match won has the biggest celebration, whatever its last game was`() {
        for (kind in WinKind.entries) {
            for (dropped in listOf(false, true)) {
                val result = GameResult(Side.BLACK, kind, cube = 1, dropped)
                assertEquals(Celebration.MATCH, Celebration.of(result, matchWon = true))
            }
        }
        // In a match of games, a gammon counts no more than a single win: only the match won is celebrated.
        val gammon = GameResult(Side.BLACK, WinKind.GAMMON, cube = 1)
        assertEquals(null, Celebration.of(gammon, inGames = true))
        assertEquals(Celebration.MATCH, Celebration.of(gammon, matchWon = true, inGames = true))
        assertTrue(Celebration.MATCH.confetti >= Celebration.BACKGAMMON.confetti)
        assertTrue(Celebration.MATCH.fireworks > Celebration.BACKGAMMON.fireworks)
    }

    @Test
    fun `the confetti starts above the board and has left it by the end`() {
        for (seed in 1L..20L) {
            for (piece in confetti(seed, Celebration.BACKGAMMON.confetti)) {
                assertTrue(piece.at(0f).y < 0f)
                assertTrue("$seed", piece.at(1f).y > 1f)
            }
        }
    }

    @Test
    fun `each firework is over by the end, in the board`() {
        for (seed in 1L..20L) {
            for (count in 1..8) {
                for (burst in fireworks(seed, count)) {
                    assertTrue(burst.time + FIREWORK_LIFE <= 1f)
                    assertTrue(burst.at.x in FIREWORK_X && burst.at.y in FIREWORK_Y)
                }
            }
        }
    }
}

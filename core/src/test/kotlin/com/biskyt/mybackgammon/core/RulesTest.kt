package com.biskyt.mybackgammon.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    @Test
    fun `the start has 167 pips for each side`() {
        assertEquals(167, Board.START.pipCount(Side.WHITE))
        assertEquals(167, Board.START.pipCount(Side.BLACK))
    }

    @Test
    fun `held counts a point, the bar or off for each side`() {
        val b = board(white = mapOf(6 to 3), black = mapOf(19 to 2), whiteBar = 1, blackOff = 4)
        assertEquals(3, b.held(Side.WHITE, 6))
        assertEquals(1, b.held(Side.WHITE, Side.WHITE.barPoint))
        assertEquals(4, b.held(Side.BLACK, Side.BLACK.offPoint))
        assertEquals(0, b.held(Side.BLACK, Side.BLACK.barPoint))
    }

    @Test
    fun `a double is two dice with the same number`() {
        assertTrue(Rules.isDouble(listOf(6, 6)))
        assertFalse(Rules.isDouble(listOf(6, 5)))
        assertEquals(listOf(6, 6, 6, 6), Rules.diceToPlay(listOf(6, 6)))
    }

    @Test
    fun `an opening 3-1 can make the 5-point`() {
        val plays = Rules.legalPlays(Board.START, Side.WHITE, listOf(3, 1))
        assertTrue(plays.all { it.size == 2 })
        assertTrue(listOf(mv(8, 5, 3), mv(6, 5, 1)) in plays)
    }

    @Test
    fun `black moves up the board`() {
        val plays = Rules.legalPlays(Board.START, Side.BLACK, listOf(3, 1))
        assertTrue(listOf(mv(17, 20, 3), mv(19, 20, 1)) in plays)
    }

    @Test
    fun `a player must use both dice when they can`() {
        // 10 to 4 is blocked, so the 6 can only be played after the 2: 10 to 8 to 2.
        val b = board(white = mapOf(10 to 1), black = mapOf(4 to 2), whiteOff = 14)
        assertEquals(listOf(listOf(mv(10, 8, 2), mv(8, 2, 6))), Rules.legalPlays(b, Side.WHITE, listOf(6, 2)))
    }

    @Test
    fun `when only one die can be used it must be the higher one`() {
        // Either die alone is legal, but 2 is blocked for the other die afterwards.
        val b = board(white = mapOf(13 to 1), black = mapOf(2 to 2), whiteOff = 14)
        assertEquals(listOf(listOf(mv(13, 7, 6))), Rules.legalPlays(b, Side.WHITE, listOf(5, 6)))
    }

    @Test
    fun `when only the lower die can be used it is played`() {
        val b = board(white = mapOf(13 to 1), black = mapOf(7 to 2, 2 to 2), whiteOff = 14)
        assertEquals(listOf(listOf(mv(13, 8, 5))), Rules.legalPlays(b, Side.WHITE, listOf(6, 5)))
    }

    @Test
    fun `a double gives four moves`() {
        val plays = Rules.legalPlays(Board.START, Side.WHITE, listOf(3, 3))
        assertTrue(plays.isNotEmpty())
        assertTrue(plays.all { it.size == 4 })
    }

    @Test
    fun `a checker on the bar must enter first`() {
        val b = board(white = mapOf(6 to 5, 13 to 5), black = mapOf(24 to 2), whiteBar = 1)
        val plays = Rules.legalPlays(b, Side.WHITE, listOf(1, 4))
        assertTrue(plays.all { it.first().from == Side.WHITE.barPoint })
        assertTrue(plays.all { it.first().to == 21 }) // 25 - 1 is blocked
    }

    @Test
    fun `no entry means no move`() {
        val b = board(white = mapOf(6 to 5), black = (19..24).associateWith { 2 }, whiteBar = 1)
        assertEquals(listOf(emptyList<Move>()), Rules.legalPlays(b, Side.WHITE, listOf(3, 5)))
        assertEquals(0, Turn(b, Side.WHITE, listOf(3, 5)).toUse)
        assertTrue(Turn(b, Side.WHITE, listOf(3, 5)).isComplete(emptyList()))
    }

    @Test
    fun `a move onto a single checker hits it`() {
        val b = board(white = mapOf(13 to 1), black = mapOf(10 to 1))
        val move = Rules.singleMoves(b, Side.WHITE, 3).single()
        assertEquals(mv(13, 10, 3, hit = true), move)
        val after = b.apply(Side.WHITE, move)
        assertEquals(1, after.bar(Side.BLACK))
        assertEquals(1, after.count(Side.WHITE, 10))
        assertEquals(25, after.pipCount(Side.BLACK))
    }

    @Test
    fun `bearing off uses an exact die, or a higher die from the furthest point`() {
        val b = board(white = mapOf(3 to 1, 2 to 1), whiteOff = 13)
        assertEquals(listOf(mv(3, 0, 6)), Rules.singleMoves(b, Side.WHITE, 6))
        // A 3 bears off from the 3-point only: the 2-point's checker is not the furthest back.
        assertEquals(listOf(mv(3, 0, 3)), Rules.singleMoves(b, Side.WHITE, 3))
        assertEquals(setOf(mv(3, 2, 1), mv(2, 1, 1)), Rules.singleMoves(b, Side.WHITE, 1).toSet())
        assertEquals(listOf(mv(2, 0, 3)), Rules.singleMoves(board(white = mapOf(2 to 1), whiteOff = 14), Side.WHITE, 3))
    }

    @Test
    fun `black bears off to its own side`() {
        val b = board(black = mapOf(24 to 1, 20 to 1), blackOff = 13)
        assertEquals(setOf(mv(24, 25, 1), mv(20, 21, 1)), Rules.singleMoves(b, Side.BLACK, 1).toSet())
        assertEquals(listOf(mv(20, 25, 6)), Rules.singleMoves(b, Side.BLACK, 6))
    }

    @Test
    fun `no bearing off while a checker is outside home`() {
        val b = board(white = mapOf(7 to 1, 2 to 1), whiteOff = 13)
        assertFalse(Rules.singleMoves(b, Side.WHITE, 6).any { it.to == 0 })
    }

    @Test
    fun `next moves follow the moves made so far`() {
        val turn = Turn(Board.START, Side.WHITE, listOf(3, 1))
        val next = turn.nextMoves(listOf(mv(8, 5, 3)))
        assertTrue(mv(6, 5, 1) in next)
        assertTrue(next.all { it.die == 1 })
        assertFalse(turn.isComplete(listOf(mv(8, 5, 3))))
        assertTrue(turn.isComplete(listOf(mv(8, 5, 3), mv(6, 5, 1))))
    }

    @Test
    fun `a double in a spread position must use all four dice`() {
        val b = board(white = (2..14).associateWith { if (it == 2 || it == 3) 2 else 1 }, black = mapOf(20 to 15))
        val turn = Turn(b, Side.WHITE, listOf(1, 1))
        assertEquals(4, turn.toUse)
        assertTrue(Rules.legalPlays(b, Side.WHITE, listOf(1, 1)).all { it.size == 4 })
    }

    /** The legal plays agree with a plain list of every order of moves, on 300 random positions (a fixed seed). */
    @Test
    fun `the legal plays match every play listed the long way`() {
        val random = java.util.Random(7)
        repeat(300) {
            val b = randomBoard(random)
            val side = if (random.nextBoolean()) Side.WHITE else Side.BLACK
            val dice = listOf(random.nextInt(6) + 1, random.nextInt(6) + 1)
            val expected = everyPlay(b, side, dice).map { it.toSet() }.toSet()
            val actual = Rules.legalPlays(b, side, dice).map { it.toSet() }.toSet()
            assertEquals("$b $side $dice", expected, actual)
        }
    }

    /** Every order of moves, then the longest plays, then the higher-die rule: the rules as written. */
    private fun everyPlay(b: Board, side: Side, dice: List<Int>): List<List<Move>> {
        val faces = Rules.diceToPlay(dice)
        val plays = mutableListOf<List<Move>>()
        fun walk(board: Board, left: List<Int>, made: List<Move>) {
            var moved = false
            for (die in left.distinct()) {
                for (move in Rules.singleMoves(board, side, die)) {
                    moved = true
                    walk(board.apply(side, move), left.toMutableList().apply { remove(die) }, made + move)
                }
            }
            if (!moved) plays += made
        }
        walk(b, faces, emptyList())
        val longest = plays.maxOf { it.size }
        var best = plays.filter { it.size == longest }
        if (longest == 1 && faces.size == 2 && faces[0] != faces[1] && best.any { it[0].die == faces.max() }) {
            best = best.filter { it[0].die == faces.max() }
        }
        return best
    }

    /** 15 checkers each, some on the bar or off, none on a point the other side holds. */
    private fun randomBoard(random: java.util.Random): Board {
        val points = IntArray(Board.POINTS)
        val bar = IntArray(2)
        val off = IntArray(2)
        for ((i, sign) in listOf(1, -1).withIndex()) {
            repeat(Board.CHECKERS) {
                when (random.nextInt(20)) {
                    0 -> bar[i]++
                    1 -> off[i]++
                    else -> {
                        var p: Int
                        do p = random.nextInt(Board.POINTS) while (points[p] * sign < 0)
                        points[p] += sign
                    }
                }
            }
        }
        return Board(points.toList(), bar[0], bar[1], off[0], off[1])
    }
}

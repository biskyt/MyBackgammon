package com.biskyt.mybackgammon.ui.game

import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.board
import com.biskyt.mybackgammon.core.mv
import org.junit.Assert.assertEquals
import org.junit.Test

class FlightTest {
    private val l = BoardLayout(1000f, 800f)

    @Test
    fun `a move flies from the top of its point to the top of where it lands`() {
        val after = Board.START.apply(Side.WHITE, mv(8, 5, 3))
        val flight = flights(Board.START, after, l).single()
        assertEquals(Flight(Side.WHITE, l.checkerCentre(8, 2, 3), l.checkerCentre(5, 0, 1), Target.Point(5)), flight)
    }

    @Test
    fun `a play through several points flies straight from start to end`() {
        val after = Board.START.apply(Side.WHITE, mv(13, 10, 3)).apply(Side.WHITE, mv(10, 9, 1))
        val flight = flights(Board.START, after, l).single()
        assertEquals(Target.Point(9), flight.target)
        assertEquals(l.checkerCentre(13, 4, 5), flight.from)
    }

    @Test
    fun `a hit checker flies to the bar`() {
        val before = board(white = mapOf(13 to 1), black = mapOf(10 to 1))
        val after = before.apply(Side.WHITE, mv(13, 10, 3, hit = true))
        val all = flights(before, after, l)
        assertEquals(2, all.size)
        assertEquals(Target.Bar, all.single { it.side == Side.BLACK }.target)
        assertEquals(l.barCentre(Side.BLACK, 0), all.single { it.side == Side.BLACK }.to)
    }

    @Test
    fun `a bear-off flies to the tray`() {
        val before = board(white = mapOf(2 to 1), whiteOff = 14)
        val after = before.apply(Side.WHITE, mv(2, 0, 2))
        assertEquals(l.offSlab(Side.WHITE, 14).center, flights(before, after, l).single().to)
    }

    @Test
    fun `the same board has no flights`() {
        assertEquals(emptyList<Flight>(), flights(Board.START, Board.START, l))
    }
}

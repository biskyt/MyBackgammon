package com.biskyt.mybackgammon.ui.game

import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.board
import com.biskyt.mybackgammon.core.mv
import com.biskyt.mybackgammon.ui.Play
import org.junit.Assert.assertEquals
import org.junit.Test

class FlightTest {
    private val l = BoardLayout(1000f, 800f)

    @Test
    fun `a move flies from the top of its point to the top of where it lands`() {
        val after = Board.START.apply(Side.WHITE, mv(8, 5, 3))
        val flight = flights(Board.START, after, l).single()
        assertEquals(Flight(Side.WHITE, listOf(l.checkerCentre(8, 2, 3), l.checkerCentre(5, 0, 1)), Target.Point(5)), flight)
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

    @Test
    fun `a play of two moves goes through the point between`() {
        val moves = listOf(mv(13, 10, 3), mv(10, 9, 1))
        val after = moves.fold(Board.START) { b, m -> b.apply(Side.WHITE, m) }
        val landing = landing(Board.START, after, l, Play(Side.WHITE, moves))
        val flight = landing.flights.single()
        assertEquals(listOf(l.checkerCentre(13, 4, 5), l.checkerCentre(10, 0, 1), l.checkerCentre(9, 0, 1)), flight.path)
        assertEquals(2 * STEP_MS, landing.length)
    }

    @Test
    fun `a blot hit on the way waits for the stomp, then flies to the bar`() {
        val before = board(white = mapOf(13 to 1), black = mapOf(10 to 1, 20 to 14))
        val moves = listOf(mv(13, 10, 3, hit = true), mv(10, 9, 1))
        val after = moves.fold(before) { b, m -> b.apply(Side.WHITE, m) }
        val landing = landing(before, after, l, Play(Side.WHITE, moves))
        val victim = landing.flights.single { it.side == Side.BLACK }
        assertEquals(STEP_MS, victim.start) // when White's checker comes down on point 10
        assertEquals(listOf(Stomp(l.checkerCentre(10, 0, 1), STEP_MS)), landing.stomps)
        assertEquals(Target.Bar, victim.target)
    }

    @Test
    fun `an undo flies straight, with no stomp`() {
        val before = board(white = mapOf(10 to 1), black = mapOf(20 to 14), blackBar = 1)
        val after = board(white = mapOf(13 to 1), black = mapOf(10 to 1, 20 to 14))
        val landing = landing(before, after, l, null)
        assertEquals(2, landing.flights.size)
        assertEquals(emptyList<Stomp>(), landing.stomps)
    }
}

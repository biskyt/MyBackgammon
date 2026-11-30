package com.biskyt.mybackgammon.core

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchTest {
    @Test
    fun `the opening roll rolls again on a tie and the higher die moves first`() {
        val match = Matches.start("Ann", "Bob", 5, FixedDice(4, 4, 2, 5))
        assertEquals(Side.BLACK, match.game.turn)
        assertEquals(Phase.Moving(listOf(5, 2), Board.START), match.game.phase)
        assertEquals(1, match.game.stats.black.rolls)
        assertEquals(0, match.game.stats.white.rolls)
    }

    @Test
    fun `a turn is roll, move, then end`() {
        var match = Matches.start("Ann", "Bob", 5, FixedDice(3, 1))
        assertFalse(Matches.canEndTurn(match))
        match = Matches.move(match, mv(8, 5, 3))
        match = Matches.move(match, mv(6, 5, 1))
        assertTrue(Matches.canEndTurn(match))
        match = Matches.endTurn(match)
        assertEquals(Side.BLACK, match.game.turn)
        assertEquals(Phase.ToRoll, match.game.phase)
        assertTrue(Matches.canDouble(match))
        match = Matches.roll(match, FixedDice(6, 6))
        assertEquals(1, match.game.stats.black.doubles)
        assertEquals(24, match.game.stats.black.pipsRolled)
        assertEquals(2, match.game.stats.black.faces[5])
    }

    @Test
    fun `each player has the actions of their part of the turn`() {
        var match = Matches.start("Ann", "Bob", 5, FixedDice(3, 1))
        assertEquals(emptySet<Action>(), Matches.actions(match, Side.WHITE)) // no move made yet
        assertEquals(emptySet<Action>(), Matches.actions(match, Side.BLACK))
        match = Matches.move(match, mv(8, 5, 3))
        assertEquals(setOf(Action.UNDO), Matches.actions(match, Side.WHITE))
        match = Matches.move(match, mv(6, 5, 1))
        assertEquals(setOf(Action.UNDO, Action.END_TURN), Matches.actions(match, Side.WHITE))
        match = Matches.perform(match, Action.END_TURN, FixedDice())
        assertEquals(setOf(Action.ROLL, Action.DOUBLE), Matches.actions(match, Side.BLACK))
        match = Matches.perform(match, Action.DOUBLE, FixedDice())
        assertEquals(setOf(Action.TAKE, Action.DROP), Matches.actions(match, Side.WHITE))
        assertFalse(Matches.isOpen(match, Action.ROLL))
        match = Matches.perform(match, Action.DROP, FixedDice())
        assertEquals(setOf(Action.NEXT_GAME), Matches.actions(match, Side.WHITE))
    }

    @Test
    fun `undo takes back the last move`() {
        var match = Matches.start("Ann", "Bob", 5, FixedDice(3, 1))
        match = Matches.move(match, mv(8, 5, 3))
        match = Matches.undo(match)
        assertEquals(Board.START, match.game.board)
        assertEquals(emptyList<Move>(), (match.game.phase as Phase.Moving).made)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `an illegal move is refused`() {
        Matches.move(Matches.start("Ann", "Bob", 5, FixedDice(3, 1)), mv(24, 20, 4))
    }

    @Test
    fun `a taken double gives the cube to the taker`() {
        var match = toRoll()
        match = Matches.take(Matches.double(match))
        assertEquals(Cube(2, Side.WHITE), match.game.cube)
        assertEquals(Side.BLACK, match.game.turn)
        assertFalse(Matches.canDouble(match)) // Black no longer owns the cube
    }

    @Test
    fun `a dropped double wins the cube as it was`() {
        val match = Matches.drop(Matches.double(toRoll()))
        assertEquals(GameResult(Side.BLACK, WinKind.SINGLE, 1, dropped = true), (match.game.phase as Phase.Over).result)
        assertEquals(1, match.score(Side.BLACK))
        assertEquals(1, match.history.size)
    }

    @Test
    fun `gammon and backgammon`() {
        assertEquals(WinKind.SINGLE, Matches.winKind(board(black = mapOf(20 to 14), whiteOff = 15, blackOff = 1), Side.WHITE))
        assertEquals(WinKind.GAMMON, Matches.winKind(board(black = mapOf(20 to 15), whiteOff = 15), Side.WHITE))
        assertEquals(WinKind.BACKGAMMON, Matches.winKind(board(black = mapOf(3 to 1, 20 to 14), whiteOff = 15), Side.WHITE))
        assertEquals(WinKind.BACKGAMMON, Matches.winKind(board(black = mapOf(20 to 14), blackBar = 1, whiteOff = 15), Side.WHITE))
    }

    @Test
    fun `bearing off the last checker ends the game with the cube's points`() {
        val game = Game(
            board = board(white = mapOf(1 to 1), black = mapOf(20 to 15), whiteOff = 14),
            turn = Side.WHITE,
            phase = Phase.Moving(listOf(2, 1), board(white = mapOf(1 to 1), black = mapOf(20 to 15), whiteOff = 14)),
            cube = Cube(2, Side.WHITE),
        )
        val match = Matches.move(MatchState("Ann", "Bob", 7, game), mv(1, 0, 2))
        assertEquals(GameResult(Side.WHITE, WinKind.GAMMON, 2), (match.game.phase as Phase.Over).result)
        assertEquals(4, match.score(Side.WHITE))
    }

    @Test
    fun `the game after a player reaches one point from the length is Crawford, once`() {
        // A match to 3: Black wins 2 (a dropped double at 2), so Black is at 2, one from the length.
        var match = toRoll(length = 3)
        match = match.copy(game = match.game.copy(cube = Cube(2, Side.BLACK)))
        match = Matches.drop(Matches.double(match))
        assertEquals(2, match.score(Side.BLACK))
        match = Matches.nextGame(match, FixedDice(3, 1))
        assertTrue(match.game.crawford)
        // White wins the Crawford game by bearing off its last checker.
        val end = board(white = mapOf(1 to 1), black = mapOf(20 to 15), whiteOff = 14)
        match = match.copy(game = match.game.copy(board = end, turn = Side.WHITE, phase = Phase.Moving(listOf(2, 1), end)))
        match = Matches.move(match, mv(1, 0, 2)) // the higher die: either die bears it off
        assertEquals(2, match.score(Side.WHITE)) // a gammon: Black bore off none
        assertNull(match.winner)
        match = Matches.nextGame(match, FixedDice(3, 1))
        assertFalse(match.game.crawford)
    }

    @Test
    fun `no doubling in the Crawford game`() {
        val match = toRoll().let { it.copy(game = it.game.copy(crawford = true)) }
        assertFalse(Matches.canDouble(match))
    }

    @Test
    fun `the match ends at its length`() {
        var match = toRoll(length = 1)
        match = Matches.drop(Matches.double(match))
        assertEquals(Side.BLACK, match.winner)
    }

    @Test
    fun `unlimited play has no winner and no Crawford game`() {
        var match = toRoll(length = 0)
        match = Matches.drop(Matches.double(match))
        assertNull(match.winner)
        assertFalse(Matches.nextGame(match, FixedDice(3, 1)).game.crawford)
    }

    @Test
    fun `a match saves to JSON and back`() {
        var match = Matches.start("Ann", "Bob", 5, FixedDice(3, 1))
        match = Matches.move(match, mv(8, 5, 3))
        val json = Json.encodeToString(MatchState.serializer(), match)
        assertEquals(match, Json.decodeFromString(MatchState.serializer(), json))
    }

    /** A match where Black is to roll, after White's opening 3-1. */
    private fun toRoll(length: Int = 5): MatchState {
        var match = Matches.start("Ann", "Bob", length, FixedDice(3, 1))
        match = Matches.move(match, mv(8, 5, 3))
        match = Matches.move(match, mv(6, 5, 1))
        return Matches.endTurn(match)
    }
}

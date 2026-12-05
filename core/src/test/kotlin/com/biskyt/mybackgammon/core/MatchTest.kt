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
        val match = Matches.start("Ann", "Bob", 5).opened(FixedDice(4, 4, 2, 5))
        assertEquals(Side.BLACK, match.game.turn)
        assertEquals(Phase.Moving(listOf(5, 2), Board.START), match.game.phase)
        assertEquals(1, match.game.stats.black.rolls)
        assertEquals(0, match.game.stats.white.rolls)
    }

    @Test
    fun `a turn is roll, move, then end`() {
        var match = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        assertFalse(Matches.canEndTurn(match))
        match = Matches.move(match, mv(8, 5, 3))
        match = Matches.move(match, mv(6, 5, 1))
        assertTrue(Matches.canEndTurn(match))
        match = Matches.endTurn(match)
        assertEquals(Side.BLACK, match.game.turn)
        assertEquals(Phase.ToRoll, match.game.phase)
        assertTrue(Matches.canDouble(match))
        match = Matches.roll(match, Side.BLACK, FixedDice(6, 6))
        assertEquals(1, match.game.stats.black.doubles)
        assertEquals(24, match.game.stats.black.pipsRolled)
        assertEquals(2, match.game.stats.black.faces[5])
    }

    @Test
    fun `each player rolls one die to start, again on a tie, and the higher die moves first`() {
        var match = Matches.start("Ann", "Bob", 5)
        assertTrue(match.game.phase is Phase.Opening)
        assertEquals(setOf(Action.ROLL), Matches.actions(match, Side.WHITE))
        assertEquals(setOf(Action.ROLL), Matches.actions(match, Side.BLACK))
        match = Matches.openingRoll(match, Side.BLACK, FixedDice(4))
        assertEquals(emptySet<Action>(), Matches.actions(match, Side.BLACK)) // Bob waits for Ann
        match = Matches.openingRoll(match, Side.WHITE, FixedDice(4))
        // A tie: both roll again, and the first new roll clears the other die.
        assertEquals(Phase.Opening(4, 4), match.game.phase)
        match = Matches.openingRoll(match, Side.WHITE, FixedDice(2))
        assertEquals(Phase.Opening(2, null), match.game.phase)
        match = Matches.openingRoll(match, Side.BLACK, FixedDice(5))
        assertEquals(Side.BLACK, match.game.turn)
        assertEquals(Phase.Moving(listOf(5, 2), Board.START), match.game.phase)
        assertEquals(1, match.game.stats.black.rolls)
        assertEquals(0, match.game.stats.white.rolls)
    }

    @Test
    fun `each player has the actions of their part of the turn`() {
        var match = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        assertEquals(emptySet<Action>(), Matches.actions(match, Side.WHITE)) // moves are made on the board
        assertEquals(emptySet<Action>(), Matches.actions(match, Side.BLACK))
        match = Matches.play(match, 8, 5)!!
        match = Matches.play(match, 6, 5)!!
        assertEquals(setOf(Action.ROLL, Action.DOUBLE), Matches.actions(match, Side.BLACK))
        match = Matches.perform(match, Action.DOUBLE, Side.BLACK, FixedDice())
        assertEquals(setOf(Action.TAKE, Action.DROP), Matches.actions(match, Side.WHITE))
        assertTrue(Side.entries.none { Action.ROLL in Matches.actions(match, it) })
        match = Matches.perform(match, Action.DROP, Side.WHITE, FixedDice())
        assertEquals(setOf(Action.NEXT_GAME), Matches.actions(match, Side.WHITE))
    }

    @Test
    fun `the turn ends by itself after the last move`() {
        var match = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        match = Matches.play(match, 8, 5)!!
        assertEquals(Side.WHITE, match.game.turn) // one die left
        match = Matches.play(match, 6, 5)!!
        assertEquals(Side.BLACK, match.game.turn)
        assertEquals(Phase.ToRoll, match.game.phase)
    }

    @Test
    fun `one tap plays both dice with one checker`() {
        val match = Matches.play(Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1)), 13, 9)!!
        assertEquals(1, match.game.board.count(Side.WHITE, 9))
        assertEquals(4, match.game.board.count(Side.WHITE, 13))
        assertEquals(Side.BLACK, match.game.turn) // both dice used: the turn ended
    }

    @Test
    fun `a one-tap move takes the way with fewer hits, and the blot's point first hits`() {
        val b = board(white = mapOf(13 to 1), black = mapOf(10 to 1, 20 to 14))
        val match = MatchState("Ann", "Bob", 5, Game(b, Side.WHITE, Phase.Moving(listOf(3, 1), b)))
        assertEquals(listOf(mv(13, 12, 1), mv(12, 9, 3)), Matches.pathTo(match, 13, 9))
        val hit = Matches.play(match, 13, 10)!!
        // The hit counts in the game's stats while the turn is still in play.
        assertEquals(1, Totals.forGame(hit).first { it.name == hit.name(hit.game.turn) }.dice.hits)
        assertEquals(1, hit.game.board.bar(Side.BLACK))
        assertEquals(1, Matches.play(hit, 10, 9)!!.game.board.count(Side.WHITE, 9))
    }

    @Test
    fun `a double plays up to four moves in one tap`() {
        val match = Matches.play(
            Matches.start("Ann", "Bob", 5).opened(FixedDice(6, 5)).let {
                it.copy(game = it.game.copy(phase = Phase.Moving(listOf(2, 2), Board.START)))
            },
            13,
            5
        )!!
        assertEquals(1, match.game.board.count(Side.WHITE, 5))
        assertEquals(Side.BLACK, match.game.turn)
    }

    @Test
    fun `a one-tap bear-off uses the lower die that does it`() {
        // Either die bears off the checker on 2 (it is the furthest back). The 3 does it, and the 5 is kept.
        val b = board(white = mapOf(2 to 1, 1 to 1), black = mapOf(20 to 15), whiteOff = 13)
        val match = MatchState("Ann", "Bob", 5, Game(b, Side.WHITE, Phase.Moving(listOf(5, 3), b)))
        assertEquals(listOf(mv(2, 0, 3)), Matches.pathTo(match, 2, 0))
    }

    @Test
    fun `a turn with no move left after a move waits, so the app can show why it ends`() {
        // White's 6 takes the last checker from 13 to 7. The 5 from 7 lands on 2, which Black holds.
        val b = board(white = mapOf(13 to 1), black = mapOf(2 to 2), whiteOff = 14)
        val match = MatchState("Ann", "Bob", 5, Game(b, Side.WHITE, Phase.Moving(listOf(5, 6), b)))
        assertFalse(Matches.mustPass(match))
        val stuck = Matches.play(match, 13, 7)!!
        assertEquals(Side.WHITE, stuck.game.turn)
        assertTrue(Matches.mustPass(stuck))
        // A play that uses every die still ends the turn by itself.
        val start = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        assertEquals(Side.BLACK, Matches.play(Matches.play(start, 8, 5)!!, 6, 5)!!.game.turn)
    }

    @Test
    fun `a double that cannot be used in full counts, and one used in full does not`() {
        // White's last checker is on 13, and Black holds 7: the 6-6 has no move at all.
        val b = board(white = mapOf(13 to 1), black = mapOf(7 to 2), whiteOff = 14)
        fun whiteToMove(board: Board, dice: List<Int>) = MatchState("Ann", "Bob", 5, Game(board, Side.WHITE, Phase.Moving(dice, board)))
        val blocked = whiteToMove(b, listOf(6, 6))
        assertTrue(Matches.mustPass(blocked))
        assertEquals(1, Matches.endTurn(blocked).game.stats.white.doublesNotUsed)
        // The game's stats count it while the turn waits to pass.
        assertEquals(1, Totals.forGame(blocked).first { it.name == "Ann" }.dice.doublesNotUsed)
        // The 3-3 takes the checker from 13 to 7, and the third 3 lands on 4, which Black holds: two moves not made.
        val partly = Matches.play(whiteToMove(board(white = mapOf(13 to 1), black = mapOf(4 to 2), whiteOff = 14), listOf(3, 3)), 13, 7)!!
        assertTrue(Matches.mustPass(partly))
        assertEquals(1, Matches.endTurn(partly).game.stats.white.doublesNotUsed)
        // A double used in full is not counted, and nor is a roll that is not a double.
        var match = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        match = Matches.play(Matches.play(match, 8, 5)!!, 6, 5)!!
        match = Matches.roll(match, Side.BLACK, FixedDice(1, 1))
        repeat(2) { match = Matches.play(match, 1, 3)!! }
        assertEquals(Side.WHITE, match.game.turn)
        assertEquals(0, match.game.stats.black.doublesNotUsed)
        // White's 6 takes the checker from 13 to 7, and the 5 from 7 lands on 2, which Black holds.
        val held = board(white = mapOf(13 to 1), black = mapOf(2 to 2), whiteOff = 14)
        val stuck = Matches.play(whiteToMove(held, listOf(5, 6)), 13, 7)!!
        assertTrue(Matches.mustPass(stuck))
        assertEquals(0, Matches.endTurn(stuck).game.stats.white.doublesNotUsed)
    }

    @Test
    fun `the game in play gives each player its dice and the cube`() {
        val start = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        val (ann, bob) = Totals.forGame(start)
        assertEquals("Ann", ann.name)
        assertEquals(1, ann.dice.rolls)
        assertEquals(0, bob.dice.rolls)
        assertEquals(1, bob.highestCube)
        // Once the game is over, its result counts too: Bob doubles after Ann's play, and Ann drops.
        val over = Matches.drop(Matches.double(Matches.play(Matches.play(start, 8, 5)!!, 6, 5)!!))
        val (annOver, bobOver) = Totals.forGame(over)
        assertEquals(0, annOver.gamesWon)
        assertEquals(1, bobOver.gamesWon)
        assertEquals(1, annOver.dice.rolls)
    }

    @Test
    fun `no path, no move`() {
        val match = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        assertNull(Matches.play(match, 13, 2))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `an illegal move is refused`() {
        Matches.move(Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1)), mv(24, 20, 4))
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
        match = Matches.nextGame(match).opened(FixedDice(3, 1))
        assertTrue(match.game.crawford)
        // White wins the Crawford game by bearing off its last checker.
        val end = board(white = mapOf(1 to 1), black = mapOf(20 to 15), whiteOff = 14)
        match = match.copy(game = match.game.copy(board = end, turn = Side.WHITE, phase = Phase.Moving(listOf(2, 1), end)))
        match = Matches.move(match, mv(1, 0, 2)) // the higher die: either die bears it off
        assertEquals(2, match.score(Side.WHITE)) // a gammon: Black bore off none
        assertNull(match.winner)
        match = Matches.nextGame(match).opened(FixedDice(3, 1))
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
        assertFalse(Matches.nextGame(match).opened(FixedDice(3, 1)).game.crawford)
    }

    @Test
    fun `a best of 3 match counts games, has no cube and no Crawford game, and ends at 2 games`() {
        val start = Matches.start("Ann", "Bob", 3, options = MatchOptions(games = true))
        assertTrue(start.games)
        assertEquals(2, start.target)
        // Black's turn to roll: no double in a match of games.
        assertEquals(setOf(Action.ROLL), Matches.actions(toRoll(start), Side.BLACK))
        // White wins a gammon: it counts as one game.
        val end = board(white = mapOf(1 to 1), black = mapOf(20 to 15), whiteOff = 14)
        fun whiteWins(match: MatchState) =
            Matches.move(match.copy(game = Game(end, Side.WHITE, Phase.Moving(listOf(2, 1), end))), mv(1, 0, 2))
        var match = whiteWins(start)
        assertEquals(1, match.score(Side.WHITE))
        assertNull(match.winner)
        // One game from the match: no Crawford game.
        match = Matches.nextGame(match)
        assertFalse(match.game.crawford)
        match = whiteWins(match)
        assertEquals(Side.WHITE, match.winner)
        // A match of games needs a length: unlimited play stays a match of points.
        assertFalse(Matches.start("Ann", "Bob", 0, options = MatchOptions(games = true)).games)
    }

    @Test
    fun `with automatic doubles, the first tie of a game doubles the cube`() {
        val start = Matches.start("Ann", "Bob", 0, options = MatchOptions(automaticDoubles = true))
        // Two ties, then Black's 3 beats White's 1: only the first tie doubles.
        val opened = start.opened(FixedDice(4, 4, 2, 2, 1, 3))
        assertEquals(Cube(2), opened.game.cube)
        assertEquals(Side.BLACK, opened.game.turn)
        // The next game starts with the cube at 1 again.
        assertEquals(Cube(), Matches.nextGame(Matches.drop(opened.copy(game = opened.game.copy(phase = Phase.DoubleOffered)))).game.cube)
        // Off, or in a match to a number of points, a tie does not double.
        assertEquals(Cube(), Matches.start("Ann", "Bob", 0).opened(FixedDice(4, 4, 1, 3)).game.cube)
        val match = Matches.start("Ann", "Bob", 5, options = MatchOptions(automaticDoubles = true))
        assertFalse(match.automaticDoubles)
        assertEquals(Cube(), match.opened(FixedDice(4, 4, 1, 3)).game.cube)
    }

    @Test
    fun `a match saves to JSON and back`() {
        var match = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        match = Matches.move(match, mv(8, 5, 3))
        val json = Json.encodeToString(MatchState.serializer(), match)
        assertEquals(match, Json.decodeFromString(MatchState.serializer(), json))
    }

    /** A match where Black is to roll, after White's opening 3-1. */
    private fun toRoll(length: Int = 5): MatchState = toRoll(Matches.start("Ann", "Bob", length))

    /** [start] with Black to roll, after White's opening 3-1. */
    private fun toRoll(start: MatchState): MatchState {
        var match = start.opened(FixedDice(3, 1))
        match = Matches.move(match, mv(8, 5, 3))
        match = Matches.move(match, mv(6, 5, 1))
        return Matches.endTurn(match)
    }
}

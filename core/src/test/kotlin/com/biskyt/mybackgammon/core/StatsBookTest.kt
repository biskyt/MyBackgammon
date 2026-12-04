package com.biskyt.mybackgammon.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatsBookTest {
    @Test
    fun `a match counts from its first finished game`() {
        val match = Matches.start("Ann", "Bob", 3, id = 1).opened(FixedDice(3, 1))
        assertEquals(StatsBook(), StatsBook().record(match))
        val book = StatsBook().record(blackWinsByDrop(match))
        assertEquals(1, book.matches.size)
        assertEquals(1, book.matches[0].games.size)
    }

    @Test
    fun `the same match is kept once, with its newest games`() {
        var match = blackWinsByDrop(Matches.start("Ann", "Bob", 3, id = 1).opened(FixedDice(3, 1)))
        var book = StatsBook().record(match)
        match = blackWinsByDrop(Matches.nextGame(match).opened(FixedDice(3, 1)))
        book = book.record(match)
        assertEquals(1, book.matches.size)
        assertEquals(2, book.matches[0].games.size)
    }

    @Test
    fun `totals add up by name, in either colour`() {
        val first = blackWinsByDrop(Matches.start("Ann", "Bob", 1, id = 1).opened(FixedDice(3, 1)))
        val second = blackWinsByDrop(Matches.start("bob ", "Ann", 1, id = 2).opened(FixedDice(3, 1)))
        val book = StatsBook().record(first).record(second)
        val (ann, bob) = Totals.forPair(book.matches, "Ann", "Bob")
        assertEquals(2, ann.matches)
        assertEquals(1, ann.matchesWon) // the second match: Ann was Black
        assertEquals(1, bob.matchesWon)
        assertEquals(1, ann.gamesWon)
        assertEquals(1, ann.points)
        assertEquals(2, Totals.byPlayer(book.matches).size)
        // Each was White once, and only White rolled (the opening roll) before the drop.
        assertEquals(1, ann.dice.rolls)
        assertEquals(1, bob.dice.rolls)
    }

    @Test
    fun `in a match of games, a gammon won counts one point`() {
        val end = board(white = mapOf(1 to 1), black = mapOf(20 to 15), whiteOff = 14)
        val start = Matches.start("Ann", "Bob", 3, id = 1, options = MatchOptions(games = true))
        val match = Matches.move(start.copy(game = Game(end, Side.WHITE, Phase.Moving(listOf(2, 1), end))), mv(1, 0, 2))
        assertEquals(WinKind.GAMMON, (match.game.phase as Phase.Over).result.kind)
        assertEquals(1, Totals.forGame(match).first { it.name == "Ann" }.points)
        val (ann, _) = Totals.forPair(StatsBook().record(match).matches, "Ann", "Bob")
        assertEquals(1, ann.points)
        assertEquals(1, ann.gammons)
    }

    @Test
    fun `a match keeps its place in the book as it goes on`() {
        var first = blackWinsByDrop(Matches.start("Ann", "Bob", 5, id = 1).opened(FixedDice(3, 1)))
        val second = blackWinsByDrop(Matches.start("Cat", "Dan", 5, id = 2).opened(FixedDice(3, 1)))
        var book = StatsBook().record(first).record(second)
        first = blackWinsByDrop(Matches.nextGame(first).opened(FixedDice(3, 1)))
        book = book.record(first)
        assertEquals(listOf(1L, 2L), book.matches.map { it.id })
        assertEquals(listOf("Ann", "Bob", "Cat", "Dan"), Totals.byPlayer(book.matches).map { it.name })
    }

    @Test
    fun `the book stays the same object until a game ends`() {
        val match = blackWinsByDrop(Matches.start("Ann", "Bob", 3, id = 1).opened(FixedDice(3, 1)))
        val book = StatsBook().record(match)
        assert(book.record(match) === book)
    }

    @Test
    fun `pips for each roll and the share of each face`() {
        val stats = SideStats().rolled(listOf(6, 6)).rolled(listOf(3, 1))
        assertEquals(14.0, stats.pipsPerRoll, 0.0)
        assertEquals(24, stats.doublePips) // only the 6-6
        assertEquals(24, (stats + stats).doublePips / 2)
        assertEquals(50, stats.facePercent(6))
        assertEquals(25, stats.facePercent(3))
        assertEquals(0, SideStats().facePercent(1))
        assertEquals(0.0, SideStats().pipsPerRoll, 0.0)
    }

    @Test
    fun `a pair with no matches has zero totals`() {
        val (cat, dan) = Totals.forPair(emptyList(), "Cat", "Dan")
        assertEquals(PlayerTotals("Cat"), cat)
        assertEquals(PlayerTotals("Dan"), dan)
    }

    @Test
    fun `clear stats leaves out the games of the match in play that finished before it`() {
        var match = blackWinsByDrop(Matches.start("Ann", "Bob", 5, id = 1).opened(FixedDice(3, 1)))
        var book = StatsBook().record(match).cleared(match)
        assertEquals(emptyList<MatchSummary>(), book.matches)
        assertNull(book.summaryOf(match))
        match = blackWinsByDrop(Matches.nextGame(match).opened(FixedDice(3, 1)))
        book = book.record(match)
        assertEquals(1, book.matches.single().games.size)
    }

    /** [match] after White's opening 3-1 and Black's double, which White drops. */
    private fun blackWinsByDrop(match: MatchState): MatchState {
        var m = Matches.move(match, mv(8, 5, 3))
        m = Matches.move(m, mv(6, 5, 1))
        m = Matches.endTurn(m)
        return Matches.drop(Matches.double(m))
    }
}

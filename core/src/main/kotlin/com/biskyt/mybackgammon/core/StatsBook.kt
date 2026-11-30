package com.biskyt.mybackgammon.core

import kotlinx.serialization.Serializable

/** The finished games of one match, for the stats. [winner] is set when the match is won. */
@Serializable
data class MatchSummary(
    val id: Long,
    val white: String,
    val black: String,
    val games: List<GameRecord>,
    val winner: Side? = null,
) {
    fun name(side: Side): String = if (side == Side.WHITE) white else black
}

/**
 * Every match played since the stats were last cleared. A match is kept from its first finished game, and changes
 * with each game after it. [clearedMatch] and [clearedGames] keep the games of the match in play that finished before
 * Clear stats out of the stats.
 */
@Serializable
data class StatsBook(
    val matches: List<MatchSummary> = emptyList(),
    val clearedMatch: Long? = null,
    val clearedGames: Int = 0,
) {
    /** The book with [match]'s finished games in it. */
    fun record(match: MatchState): StatsBook {
        val summary = summaryOf(match) ?: return this
        // The same book (not a copy) when nothing changed: only a finished game changes it, so a save can skip it.
        val at = matches.indexOfFirst { it.id == match.id }
        if (at >= 0 && matches[at] == summary) return this
        // A match keeps its place in the book, so the order of the players does not change as it goes on.
        return copy(matches = if (at < 0) matches + summary else matches.toMutableList().apply { set(at, summary) })
    }

    /** [match]'s finished games that count in the stats, or null when there are none. */
    fun summaryOf(match: MatchState): MatchSummary? {
        val games = match.history.drop(if (match.id == clearedMatch) clearedGames else 0)
        if (games.isEmpty()) return null
        return MatchSummary(match.id, match.white, match.black, games, match.winner)
    }

    /** An empty book. The games of [current] (the match in play) that finished already stay out of it. */
    fun cleared(current: MatchState?): StatsBook = StatsBook(clearedMatch = current?.id, clearedGames = current?.history?.size ?: 0)
}

/** One player's totals. The same name is the same player in either colour (capitals and spaces at the ends do not count). */
data class PlayerTotals(
    val name: String,
    val matches: Int = 0,
    val matchesWon: Int = 0,
    val games: Int = 0,
    val gamesWon: Int = 0,
    val points: Int = 0,
    val gammons: Int = 0,
    val backgammons: Int = 0,
    val highestCube: Int = 1,
    val dice: SideStats = SideStats(),
)

/** Totals from the stats book. */
object Totals {
    /** True when [a] and [b] are the same player: the same name, apart from capitals and spaces at the ends. */
    fun samePlayer(a: String, b: String): Boolean = key(a) == key(b)

    /** Each player's totals over [matches], in the order each name first comes. */
    fun byPlayer(matches: List<MatchSummary>): List<PlayerTotals> {
        val totals = LinkedHashMap<String, PlayerTotals>()
        for (match in matches) {
            for (side in Side.entries) {
                val name = match.name(side)
                val before = totals[key(name)] ?: PlayerTotals(name)
                totals[key(name)] = add(before.copy(name = name), match, side)
            }
        }
        return totals.values.toList()
    }

    /** True when [match] was between [a] and [b], in either colour. */
    fun isPair(match: MatchSummary, a: String, b: String): Boolean = setOf(key(match.white), key(match.black)) == setOf(key(a), key(b))

    /** The totals of the matches between [a] and [b] only, [a] first. */
    fun forPair(matches: List<MatchSummary>, a: String, b: String): List<PlayerTotals> {
        val totals = byPlayer(matches.filter { isPair(it, a, b) })
        return listOf(a, b).map { name -> totals.firstOrNull { key(it.name) == key(name) } ?: PlayerTotals(name) }
    }

    private fun key(name: String) = name.trim().lowercase()

    private fun add(t: PlayerTotals, match: MatchSummary, side: Side): PlayerTotals {
        val won = match.games.filter { it.result.winner == side }
        return t.copy(
            matches = t.matches + 1,
            matchesWon = t.matchesWon + if (match.winner == side) 1 else 0,
            games = t.games + match.games.size,
            gamesWon = t.gamesWon + won.size,
            points = t.points + won.sumOf { it.result.points },
            gammons = t.gammons + won.count { it.result.kind == WinKind.GAMMON },
            backgammons = t.backgammons + won.count { it.result.kind == WinKind.BACKGAMMON },
            highestCube = maxOf(t.highestCube, match.games.maxOf { it.result.cube }),
            dice = match.games.fold(t.dice) { sum, g -> sum + g.stats[side] },
        )
    }
}

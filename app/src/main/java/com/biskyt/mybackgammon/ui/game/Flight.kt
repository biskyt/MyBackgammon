package com.biskyt.mybackgammon.ui.game

import androidx.compose.ui.geometry.Offset
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.ui.Play
import kotlin.math.max

/** How long a checker takes to go from one point to the next, in milliseconds. */
const val STEP_MS = 260

/** How long a stomp's shock ring and shake last, in milliseconds. */
const val STOMP_MS = 380

/**
 * A checker that moved between two boards, for the landing animation. It goes along [path]: where it was (on the old
 * board), each point on the way, and where it landed (on the new board), at [target]. It waits until [start] (in
 * milliseconds), then takes [STEP_MS] for each step of the path. The steps in [stomps] end on a blot: they speed down.
 */
data class Flight(val side: Side, val path: List<Offset>, val target: Target, val start: Int = 0, val stomps: Set<Int> = emptySet()) {
    val from: Offset get() = path.first()
    val to: Offset get() = path.last()
    val end: Int get() = start + STEP_MS * (path.size - 1)
}

/** A hit: the hitting checker comes down on the blot at [at], at [time] (in milliseconds). */
data class Stomp(val at: Offset, val time: Int)

/** The flights of one board change, and its stomps. */
data class Landing(val flights: List<Flight>, val stomps: List<Stomp> = emptyList()) {
    /** How long it all takes, in milliseconds. */
    val length: Int get() = max(flights.maxOfOrNull { it.end } ?: 0, stomps.maxOfOrNull { it.time + STOMP_MS } ?: 0)
}

/**
 * The checkers that moved from [old] to [new], with their places in [l]. For each side, the places that lost checkers
 * pair with the places that gained them, from the furthest back. Each flies straight from its start to its end, and a
 * checker that was hit flies to the bar.
 */
fun flights(old: Board, new: Board, l: BoardLayout): List<Flight> = Side.entries.flatMap { side -> flightsOf(side, old, new, l) }

private fun flightsOf(side: Side, old: Board, new: Board, l: BoardLayout): List<Flight> {
    val left = mutableListOf<Offset>()
    val arrived = mutableListOf<Pair<Target, Offset>>()

    // The checkers at the top of each changed place: those that left (from the old board) or arrived (on the new one).
    fun place(target: Target, before: Int, after: Int) {
        for (i in after until before) left += l.centre(target, side, i, before)
        for (i in before until after) arrived += target to l.centre(target, side, i, after)
    }
    place(Target.Bar, old.bar(side), new.bar(side))
    // Points in the order the side moves along them: the furthest from home first.
    for (point in if (side == Side.WHITE) Board.POINTS downTo 1 else 1..Board.POINTS) {
        place(Target.Point(point), old.count(side, point), new.count(side, point))
    }
    place(Target.Off, old.off(side), new.off(side))
    return left.zip(arrived) { from, (target, to) -> Flight(side, listOf(from, to), target) }
}

/**
 * The landing of [play] on [old]: its moves are all of one checker (a tap or a drag). The checker goes through
 * the top of each place a move lands on, and starts from [from] when a drag let it go there. Each blot that a move
 * hits stays until the checker comes down on it (a stomp), then flies to the bar. Without moves (an undo), every
 * checker that moved flies straight (see [flights]). So does a play that does not lead from [old] to [new]: two plays
 * that came before one frame.
 */
fun landing(old: Board, new: Board, l: BoardLayout, play: Play?, from: Offset? = null): Landing {
    if (play == null || play.moves.isEmpty()) return Landing(flights(old, new, l))
    val (side, moves) = play
    if (moves.fold(old) { b, m -> b.apply(side, m) } != new) return Landing(flights(old, new, l))
    val other = side.other
    var board = old
    val path = mutableListOf(from ?: top(board, side, moves.first().from, l))
    val flights = mutableListOf<Flight>()
    val stomps = mutableListOf<Stomp>()
    moves.forEachIndexed { i, move ->
        val blot = if (move.hit) top(board, other, move.to, l) else null
        board = board.apply(side, move)
        path += top(board, side, move.to, l)
        if (blot != null) {
            val time = (i + 1) * STEP_MS
            stomps += Stomp(path.last(), time)
            flights += Flight(other, listOf(blot, top(board, other, other.barPoint, l)), Target.Bar, start = time)
        }
    }
    val stomped = moves.indices.filter { moves[it].hit }.toSet()
    flights += Flight(side, path, Target.of(side, moves.last().to), stomps = stomped)
    return Landing(flights, stomps)
}

/** The centre of [side]'s top checker at board number [n] (a point, the bar or off) on [board]. */
private fun top(board: Board, side: Side, n: Int, l: BoardLayout): Offset {
    val count = board.held(side, n)
    return l.centre(Target.of(side, n), side, maxOf(count - 1, 0), maxOf(count, 1))
}

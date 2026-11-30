package com.biskyt.mybackgammon.ui.game

import androidx.compose.ui.geometry.Offset
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.Side

/**
 * A checker that moved between two boards, for the landing animation: [from] is where it was (on the old board), [to]
 * is where it landed (on the new board), at [target].
 */
data class Flight(val side: Side, val from: Offset, val to: Offset, val target: Target)

/**
 * The checkers that moved from [old] to [new], with their places in [l]. For each side, the places that lost checkers
 * pair with the places that gained them, from the furthest back. A checker that a play moved through several points
 * flies straight from its start to its end, and a checker that was hit flies to the bar.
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
    return left.zip(arrived) { from, (target, to) -> Flight(side, from, to, target) }
}

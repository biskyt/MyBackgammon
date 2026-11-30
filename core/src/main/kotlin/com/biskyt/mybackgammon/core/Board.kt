package com.biskyt.mybackgammon.core

import kotlinx.serialization.Serializable

/** The two players. White moves from point 24 down to point 1; Black moves from point 1 up to point 24. */
@Serializable
enum class Side {
    WHITE,
    BLACK;

    val other: Side get() = if (this == WHITE) BLACK else WHITE

    /** Where this side's checkers wait on the bar, in board numbers: one step before its first point. */
    val barPoint: Int get() = if (this == WHITE) 25 else 0

    /** Where this side's checkers go when they are borne off, in board numbers. */
    val offPoint: Int get() = if (this == WHITE) 0 else 25

    /** The step in board numbers for each pip that this side moves. */
    val direction: Int get() = if (this == WHITE) -1 else 1

    /** The pips from [point] to off the board for this side. */
    fun distanceHome(point: Int): Int = if (this == WHITE) point else 25 - point

    /** True when [point] (1 to 24) is in this side's home board. */
    fun isHome(point: Int): Boolean = distanceHome(point) in 1..6
}

/** One checker moved with one die. [from] and [to] are board numbers, with each side's bar and off as in [Side]. */
@Serializable
data class Move(val from: Int, val to: Int, val die: Int, val hit: Boolean = false)

/**
 * The checkers on the board. [points] holds points 1 to 24 at index 0 to 23: a positive count is White's checkers, a
 * negative count is Black's.
 */
@Serializable
data class Board(
    val points: List<Int>,
    val whiteBar: Int = 0,
    val blackBar: Int = 0,
    val whiteOff: Int = 0,
    val blackOff: Int = 0,
) {
    init {
        require(points.size == POINTS) { "A board has $POINTS points" }
    }

    /** How many of [side]'s checkers are on [point] (1 to 24). */
    fun count(side: Side, point: Int): Int {
        val n = points[point - 1]
        return if (side == Side.WHITE) maxOf(n, 0) else maxOf(-n, 0)
    }

    fun bar(side: Side): Int = if (side == Side.WHITE) whiteBar else blackBar

    fun off(side: Side): Int = if (side == Side.WHITE) whiteOff else blackOff

    /** How many of [side]'s checkers are at board number [n]: a point, or [side]'s bar or off (see [Side]). */
    fun held(side: Side, n: Int): Int = when (n) {
        side.barPoint -> bar(side)
        side.offPoint -> off(side)
        else -> count(side, n)
    }

    /** The pips [side] must still move to bear off every checker: the "points left" each player sees. */
    fun pipCount(side: Side): Int = (1..POINTS).sumOf { side.distanceHome(it) * count(side, it) } + bar(side) * BAR_PIPS

    /** True when [side] has every checker in its home board or off, and none on the bar, so it can bear off. */
    fun allHome(side: Side): Boolean = bar(side) == 0 && (1..POINTS).none { count(side, it) > 0 && !side.isHome(it) }

    /** The board after [side] makes [move]. The move must be legal: see [Rules]. */
    fun apply(side: Side, move: Move): Board {
        val next = points.toMutableList()
        val sign = if (side == Side.WHITE) 1 else -1
        var wBar = whiteBar
        var bBar = blackBar
        var wOff = whiteOff
        var bOff = blackOff
        if (move.from == side.barPoint) {
            if (side == Side.WHITE) wBar-- else bBar--
        } else {
            next[move.from - 1] -= sign
        }
        if (move.to == side.offPoint) {
            if (side == Side.WHITE) wOff++ else bOff++
        } else {
            if (move.hit) {
                next[move.to - 1] = 0
                if (side == Side.WHITE) bBar++ else wBar++
            }
            next[move.to - 1] += sign
        }
        return Board(next, wBar, bBar, wOff, bOff)
    }

    companion object {
        const val POINTS = 24
        const val CHECKERS = 15
        private const val BAR_PIPS = 25

        /** The usual start: each side has 2 on its 24-point, 5 on its 13-point, 3 on its 8-point and 5 on its 6-point. */
        val START: Board = Board(
            List(POINTS) { i ->
                when (i + 1) {
                    24 -> 2
                    13 -> 5
                    8 -> 3
                    6 -> 5
                    1 -> -2
                    12 -> -5
                    17 -> -3
                    19 -> -5
                    else -> 0
                }
            },
        )
    }
}

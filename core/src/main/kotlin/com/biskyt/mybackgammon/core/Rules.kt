package com.biskyt.mybackgammon.core

/** The rules for moving checkers. */
object Rules {
    /** True for a roll of two dice that show the same number. */
    fun isDouble(dice: List<Int>): Boolean = dice.size == 2 && dice[0] == dice[1]

    /** The dice to play for a roll of [dice]: the two dice, or four of the same for a double. */
    fun diceToPlay(dice: List<Int>): List<Int> = if (isDouble(dice)) List(4) { dice[0] } else dice

    /** Every move that [side] can make on [board] with one die of [die] pips. */
    fun singleMoves(board: Board, side: Side, die: Int): List<Move> {
        if (board.bar(side) > 0) return listOfNotNull(stepFrom(board, side, side.barPoint, die))
        val bearOff = board.allHome(side)
        return (1..Board.POINTS).filter { board.count(side, it) > 0 }.mapNotNull { from ->
            stepFrom(board, side, from, die) ?: if (bearOff) bearOffFrom(board, side, from, die) else null
        }
    }

    /**
     * Every legal play for [side] with [dice], each as the list of moves in order (for tests: the app asks a [Turn]
     * for the next moves only). With no legal move, the only play is the empty list.
     */
    fun legalPlays(board: Board, side: Side, dice: List<Int>): List<List<Move>> {
        val turn = Turn(board, side, dice)
        fun extend(made: List<Move>): List<List<Move>> =
            if (turn.isComplete(made)) listOf(made) else turn.nextMoves(made).flatMap { extend(made + it) }
        return extend(emptyList()).distinct()
    }

    /** A move of [die] pips from [from] to a point on the board, or null when it lands off the board or on a block. */
    private fun stepFrom(board: Board, side: Side, from: Int, die: Int): Move? {
        val to = from + side.direction * die
        if (to !in 1..Board.POINTS) return null
        val against = board.count(side.other, to)
        return if (against > 1) null else Move(from, to, die, hit = against == 1)
    }

    /**
     * A bear-off from [from] with [die]: an exact die, or a higher die when no checker of [side] is further from home.
     */
    private fun bearOffFrom(board: Board, side: Side, from: Int, die: Int): Move? {
        val distance = side.distanceHome(from)
        val furtherBack = (1..Board.POINTS).any { board.count(side, it) > 0 && side.distanceHome(it) > distance }
        return if (die == distance || (die > distance && !furtherBack)) Move(from, side.offPoint, die) else null
    }
}

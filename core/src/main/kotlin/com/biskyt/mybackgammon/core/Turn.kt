package com.biskyt.mybackgammon.core

import java.util.concurrent.ConcurrentHashMap

/**
 * The legal moves of one roll: [side] moves with [dice] from [start]. A player must use as many dice as they can.
 * When they can use only one of two different dice, they must use the higher one if they can.
 *
 * It does not list every play: a double in a spread position has thousands of them, mostly the same moves in another
 * order. It works out the most dice that each position can still use (kept for the roll), and a move is legal when
 * the play can still use that many dice after it.
 */
class Turn(private val start: Board, private val side: Side, dice: List<Int>) {
    private val faces = Rules.diceToPlay(dice)

    // Shared through the cache in Matches, so safe to read and write from more than one thread.
    private val most = ConcurrentHashMap<Pair<Board, List<Int>>, Int>()

    /** How many dice the player must use this turn. */
    val toUse: Int = most(start, faces)

    /** The higher die, when only one of two different dice can be used and the higher one can be. */
    private val onlyDie: Int? = faces.takeIf { toUse == 1 && it.size == 2 && it[0] != it[1] }?.max()
        ?.takeIf { high -> Rules.singleMoves(start, side, high).isNotEmpty() }

    /** True when the player has no legal move at all. */
    val noMove: Boolean get() = toUse == 0

    /** The moves that can come next, after the legal moves [made] since the start of the turn. */
    fun nextMoves(made: List<Move>): List<Move> {
        val need = toUse - made.size
        if (need <= 0) return emptyList()
        val board = made.fold(start) { b, m -> b.apply(side, m) }
        val left = faces.toMutableList().apply { made.forEach { remove(it.die) } }
        return left.distinct().filter { onlyDie == null || it == onlyDie }.flatMap { die ->
            val rest = left.minusOne(die)
            Rules.singleMoves(board, side, die).filter { 1 + most(board.apply(side, it), rest) == need }
        }
    }

    /** True when the legal moves [made] are a whole play: the turn can end. */
    fun isComplete(made: List<Move>): Boolean = made.size == toUse

    /** The most of [dice] that [side] can use from [board]. */
    private fun most(board: Board, dice: List<Int>): Int {
        if (dice.isEmpty()) return 0
        val key = board to dice.sorted()
        most[key]?.let { return it }
        var best = 0
        for (die in dice.distinct()) {
            val rest = dice.minusOne(die)
            for (move in Rules.singleMoves(board, side, die)) {
                best = maxOf(best, 1 + most(board.apply(side, move), rest))
                if (best == dice.size) break
            }
            if (best == dice.size) break
        }
        most[key] = best
        return best
    }

    private fun List<Int>.minusOne(die: Int): List<Int> = toMutableList().apply { remove(die) }
}

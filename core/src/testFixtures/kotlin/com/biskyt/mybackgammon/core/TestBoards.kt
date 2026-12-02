package com.biskyt.mybackgammon.core

/** A board with White's checkers at [white] and Black's at [black] (point to count). */
@Suppress("LongParameterList") // Named arguments with defaults: each test sets only what it needs.
fun board(
    white: Map<Int, Int> = emptyMap(),
    black: Map<Int, Int> = emptyMap(),
    whiteBar: Int = 0,
    blackBar: Int = 0,
    whiteOff: Int = 0,
    blackOff: Int = 0,
): Board = Board(List(Board.POINTS) { i -> (white[i + 1] ?: 0) - (black[i + 1] ?: 0) }, whiteBar, blackBar, whiteOff, blackOff)

/** Dice that roll [faces] in order. */
class FixedDice(vararg faces: Int) : DiceRoller {
    private val left = ArrayDeque(faces.toList())

    override fun roll(): Int = left.removeFirst()
}

fun mv(from: Int, to: Int, die: Int, hit: Boolean = false) = Move(from, to, die, hit)

/** The opening roll of [this] game, made with [dice]: White rolls first, then Black, again on a tie. */
fun MatchState.opened(dice: DiceRoller): MatchState {
    var state = this
    while (true) {
        val opening = state.game.phase as? Phase.Opening ?: return state
        val side = Side.entries.first { opening.canRoll(it) }
        state = Matches.openingRoll(state, side, dice)
    }
}

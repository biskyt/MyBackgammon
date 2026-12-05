package com.biskyt.mybackgammon.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How a game was won. A gammon scores twice the cube and a backgammon three times. */
@Serializable
enum class WinKind(val multiplier: Int) {
    SINGLE(1),
    GAMMON(2),
    BACKGAMMON(3),
}

/** The end of a game. [dropped] is true when the loser refused a double: the winner then scores the cube as it was. */
@Serializable
data class GameResult(val winner: Side, val kind: WinKind, val cube: Int, val dropped: Boolean = false) {
    val points: Int get() = if (dropped) cube else kind.multiplier * cube
}

/** The doubling cube. [owner] is null while the cube is in the middle: then either player can double. */
@Serializable
data class Cube(val value: Int = 1, val owner: Side? = null)

/** Where a game is in its turn. */
@Serializable
sealed class Phase {
    /**
     * The start of a game: each player rolls one die, with the Roll button in their own panel. The higher die moves
     * first, with both dice as its roll. On a tie ([tie]) both roll again.
     */
    @Serializable
    @SerialName("opening")
    data class Opening(val white: Int? = null, val black: Int? = null) : Phase() {
        fun of(side: Side): Int? = if (side == Side.WHITE) white else black

        /** Both players rolled the same number: they roll again. */
        val tie: Boolean get() = white != null && white == black

        /** True when [side] can roll now: they did not roll yet, or both must roll again after a tie. */
        fun canRoll(side: Side): Boolean = of(side) == null || tie

        /** The opening with [side]'s die showing [face]. */
        fun with(side: Side, face: Int): Opening = if (side == Side.WHITE) copy(white = face) else copy(black = face)
    }

    /** The player whose turn it is rolls, or doubles first. */
    @Serializable
    @SerialName("roll")
    data object ToRoll : Phase()

    /** The player whose turn it is offered a double. The other player takes it or drops it. */
    @Serializable
    @SerialName("double")
    data object DoubleOffered : Phase()

    /** The player whose turn it is moves with [dice]. [made] are the moves made since [start]. */
    @Serializable
    @SerialName("move")
    data class Moving(val dice: List<Int>, val start: Board, val made: List<Move> = emptyList()) : Phase() {
        /** The dice to play: the two dice, or four of the same for a double. */
        val faces: List<Int> get() = Rules.diceToPlay(dice)
    }

    /** The game ended. */
    @Serializable
    @SerialName("over")
    data class Over(val result: GameResult) : Phase()
}

/** One game. [turn] is the player to roll, double or move. No one can double in the [crawford] game. */
@Serializable
data class Game(
    val board: Board,
    val turn: Side,
    val phase: Phase,
    val cube: Cube = Cube(),
    val crawford: Boolean = false,
    val stats: Stats = Stats(),
)

/** A finished game, kept in the match. */
@Serializable
data class GameRecord(val result: GameResult, val stats: Stats, val crawford: Boolean = false)

/**
 * A match between two named players, to [length] points. A length of 0 is unlimited (money play: no Crawford game).
 * With [games], the match is the best of [length] games: each game won counts one, whatever its cube or kind, so it has
 * no cube and no Crawford game. With [automaticDoubles] (unlimited play only), a tie in the opening roll doubles the
 * cube, once in each game.
 */
@Serializable
data class MatchState(
    val white: String,
    val black: String,
    val length: Int,
    val game: Game,
    val history: List<GameRecord> = emptyList(),
    /** The match's id: when it started, in milliseconds. The stats keep each match under its id. */
    val id: Long = 0,
    val automaticDoubles: Boolean = false,
    val games: Boolean = false,
) {
    fun name(side: Side): String = if (side == Side.WHITE) white else black

    /** [side]'s points, or in a match of games, the games they won. */
    fun score(side: Side): Int = history.filter { it.result.winner == side }.sumOf { if (games) 1 else it.result.points }

    /** The score that wins the match: [length] points, or more than half of [length] games. 0 for unlimited play. */
    val target: Int get() = if (games) length / 2 + 1 else length

    /** False in a match of games: each game counts one, so the cube means nothing. */
    val hasCube: Boolean get() = !games

    /** The match winner, when one player has reached the [target]. */
    val winner: Side? get() = if (length == 0) null else Side.entries.firstOrNull { score(it) >= target }

    /** The number of the game in play, or of the game that just ended. */
    val gameNumber: Int get() = history.size + if (game.phase is Phase.Over) 0 else 1

    /** The stats of the whole match: the finished games and the game in play. */
    val stats: Stats get() = history.fold(if (game.phase is Phase.Over) Stats() else game.stats) { sum, g -> sum + g.stats }
}

/** How a match is won, apart from its length: see [MatchState.games] and [MatchState.automaticDoubles]. */
data class MatchOptions(val games: Boolean = false, val automaticDoubles: Boolean = false)

/** What a player can do with the buttons in their panel. */
enum class Action { ROLL, DOUBLE, TAKE, DROP, NEXT_GAME }

/** The match's moves. Each function takes a state and gives the next one; a move that is not allowed throws. */
object Matches {
    private const val MAX_CUBE = 64

    /**
     * A new match. The first game starts with the opening roll: see [Phase.Opening]. A match to a number of points or
     * games has no automatic doubles: they are a rule for unlimited play. A match of games needs a length.
     */
    fun start(
        white: String,
        black: String,
        length: Int,
        id: Long = System.currentTimeMillis(),
        options: MatchOptions = MatchOptions(),
    ): MatchState = MatchState(
        white,
        black,
        length,
        openingGame(crawford = false),
        id = id,
        automaticDoubles = options.automaticDoubles && length == 0,
        games = options.games && length > 0,
    )

    /**
     * A new game, before the opening roll. No one has the turn yet: the opening roll gives it, and until then [Game.turn]
     * is White and means nothing.
     */
    fun openingGame(crawford: Boolean): Game = Game(board = Board.START, turn = Side.WHITE, phase = Phase.Opening(), crawford = crawford)

    /**
     * [side] rolls one die for the opening roll. Once both dice are rolled and differ, the player with the higher die
     * moves, with both dice as their roll. After a tie, the first new roll clears the other player's die. With
     * automatic doubles, the first tie of the game doubles the cube, which stays in the middle.
     */
    fun openingRoll(state: MatchState, side: Side, dice: DiceRoller): MatchState {
        val game = state.game
        val opening = game.phase as? Phase.Opening ?: error("Not the opening roll")
        require(opening.canRoll(side)) { "This player rolled already" }
        val after = (if (opening.tie) Phase.Opening() else opening).with(side, dice.roll())
        val white = after.white
        val black = after.black
        // Only the first tie doubles: the cube is still at its start then.
        val cube = if (after.tie && state.automaticDoubles && game.cube == Cube()) Cube(2) else game.cube
        if (white == null || black == null || white == black) return state.copy(game = game.copy(phase = after, cube = cube))
        val first = if (white > black) Side.WHITE else Side.BLACK
        val roll = if (first == Side.WHITE) listOf(white, black) else listOf(black, white)
        return state.copy(game = startMoving(game.copy(turn = first), roll))
    }

    /** [game]'s player to move starts to move with [roll], which counts in their stats as a roll and a turn. */
    private fun startMoving(game: Game, roll: List<Int>): Game {
        val stats = game.stats.with(game.turn) { it.rolled(roll).copy(turns = it.turns + 1) }
        return game.copy(phase = Phase.Moving(roll, game.board), stats = stats)
    }

    /**
     * What [side] can do now with the buttons in their panel. Next game is open to both players, until the match has a
     * winner.
     */
    fun actions(state: MatchState, side: Side): Set<Action> {
        val game = state.game
        val mine = game.turn == side
        return when (val phase = game.phase) {
            is Phase.Opening -> if (phase.canRoll(side)) setOf(Action.ROLL) else emptySet()
            Phase.ToRoll -> if (mine) setOfNotNull(Action.ROLL, Action.DOUBLE.takeIf { canDouble(state) }) else emptySet()
            Phase.DoubleOffered -> if (mine) emptySet() else setOf(Action.TAKE, Action.DROP)
            // Moves are made on the board. The turn ends by itself after the last die, or the app ends it when no move is
            // left (see [play] and [mustPass]).
            is Phase.Moving -> emptySet()
            is Phase.Over -> if (state.winner == null) setOf(Action.NEXT_GAME) else emptySet()
        }
    }

    /** The state after [side] takes [action]. The action must be open to them: see [actions]. */
    fun perform(state: MatchState, action: Action, side: Side, dice: DiceRoller): MatchState = when (action) {
        Action.ROLL -> roll(state, side, dice)
        Action.DOUBLE -> double(state)
        Action.TAKE -> take(state)
        Action.DROP -> drop(state)
        Action.NEXT_GAME -> nextGame(state)
    }

    /**
     * True when the player to move must pass with dice not used: no legal move is left, with no move at all or after
     * some moves. The turn then waits, so that the players see why it ends, and the app ends it.
     */
    fun mustPass(state: MatchState): Boolean = canEndTurn(state) && !usedAllDice(state)

    private fun usedAllDice(state: MatchState): Boolean = (state.game.phase as? Phase.Moving)?.let { it.made.size == it.faces.size } == true

    /** True when a checker at [from] (board numbers, see [Side]) can move now. */
    fun canMoveFrom(state: MatchState, from: Int): Boolean = nextMoves(state).any { it.from == from }

    /** True when the player whose turn it is can offer a double now. A match of games and the Crawford game have none. */
    fun canDouble(state: MatchState): Boolean {
        val game = state.game
        return game.phase == Phase.ToRoll &&
            state.hasCube &&
            !game.crawford &&
            game.cube.value < MAX_CUBE &&
            (game.cube.owner == null || game.cube.owner == game.turn)
    }

    /** [side] rolls: one die in the opening roll (see [openingRoll]), else the two dice of their turn. */
    fun roll(state: MatchState, side: Side, dice: DiceRoller): MatchState {
        val game = state.game
        if (game.phase is Phase.Opening) return openingRoll(state, side, dice)
        require(game.phase == Phase.ToRoll && side == game.turn) { "Not the time for this player to roll" }
        return state.copy(game = startMoving(game, listOf(dice.roll(), dice.roll())))
    }

    fun double(state: MatchState): MatchState {
        require(canDouble(state)) { "Cannot double now" }
        return state.copy(game = state.game.copy(phase = Phase.DoubleOffered))
    }

    /** The other player takes the double: the cube doubles and is theirs. The doubler then rolls. */
    fun take(state: MatchState): MatchState {
        val game = state.game
        require(game.phase == Phase.DoubleOffered) { "No double to take" }
        val cube = Cube(game.cube.value * 2, game.turn.other)
        return state.copy(game = game.copy(phase = Phase.ToRoll, cube = cube))
    }

    /** The other player drops the double: the doubler wins the cube's value as it was. */
    fun drop(state: MatchState): MatchState {
        val game = state.game
        require(game.phase == Phase.DoubleOffered) { "No double to drop" }
        return finish(state, game, GameResult(game.turn, WinKind.SINGLE, game.cube.value, dropped = true))
    }

    /** The legal moves of the roll in play, or null when no one is moving. */
    fun turn(state: MatchState): Turn? {
        val moving = state.game.phase as? Phase.Moving ?: return null
        return TurnCache.turn(moving.start, state.game.turn, moving.dice)
    }

    /** The moves the player can make next. */
    fun nextMoves(state: MatchState): List<Move> {
        val moving = state.game.phase as? Phase.Moving ?: return emptyList()
        return turn(state)?.nextMoves(moving.made).orEmpty()
    }

    /** True when the player has made a whole legal play (or has no legal move), so they can end their turn. */
    fun canEndTurn(state: MatchState): Boolean {
        val moving = state.game.phase as? Phase.Moving ?: return false
        return turn(state)?.isComplete(moving.made) == true
    }

    /**
     * Moves the checker at [from] to [to] with one or more legal moves (the fewest), as one tap does. Each move on the
     * way is made, and a checker it lands on alone is hit. The turn ends as [play] says. Null when the
     * checker cannot get there.
     */
    fun play(state: MatchState, from: Int, to: Int): MatchState? = pathTo(state, from, to)?.let { play(state, it) }

    /**
     * Makes the legal moves of [path] one after the other (from [pathTo]). When the play has then used every die, the
     * turn ends. When no move is left for the dice not used, the turn waits (see [mustPass]).
     */
    fun play(state: MatchState, path: List<Move>): MatchState {
        val after = path.fold(state, ::move)
        return if (usedAllDice(after)) endTurn(after) else after
    }

    /**
     * The fewest legal moves that take the checker at [from] to [to], or null when there are none. Of two ways with as
     * many moves, it takes the one with fewer hits (a player who wants the hit taps the point with the blot first),
     * then the one with lower dice (a bear-off with a 3 keeps the 5 for the next checker).
     */
    fun pathTo(state: MatchState, from: Int, to: Int): List<Move>? {
        val moving = state.game.phase as? Phase.Moving ?: return null
        val turn = turn(state) ?: return null
        // Each step is one more move of the same checker, from where the last step left it.
        var level = listOf(from to emptyList<Move>())
        while (level.isNotEmpty()) {
            val found = mutableListOf<List<Move>>()
            val next = mutableListOf<Pair<Int, List<Move>>>()
            for ((where, path) in level) {
                for (step in turn.nextMoves(moving.made + path).filter { it.from == where }) {
                    if (step.to == to) found += path + step else next += step.to to path + step
                }
            }
            // The fewest hits, then the lowest dice: a higher die left over goes further on the next move.
            if (found.isNotEmpty()) return found.minWith(compareBy({ path -> path.count { it.hit } }, { path -> path.sumOf { it.die } }))
            level = next
        }
        return null
    }

    /** Makes [move]. When it bears off the last checker, the game ends. */
    fun move(state: MatchState, move: Move): MatchState {
        val game = state.game
        val moving = game.phase as? Phase.Moving ?: error("Not the time to move")
        require(move in nextMoves(state)) { "Not a legal move: $move" }
        val board = game.board.apply(game.turn, move)
        val made = moving.made + move
        if (board.off(game.turn) == Board.CHECKERS) {
            val ended = game.copy(board = board, stats = turnStats(game, made))
            return finish(state, ended, GameResult(game.turn, winKind(board, game.turn), game.cube.value))
        }
        return state.copy(game = game.copy(board = board, phase = moving.copy(made = made)))
    }

    /** Ends the turn: the other player rolls next. A double with moves not made counts as one not used in full. */
    fun endTurn(state: MatchState): MatchState {
        val game = state.game
        val moving = game.phase as? Phase.Moving ?: error("Not the time to end the turn")
        require(canEndTurn(state)) { "The play is not complete" }
        val notUsed = Rules.isDouble(moving.dice) && !usedAllDice(state)
        return state.copy(game = game.copy(turn = game.turn.other, phase = Phase.ToRoll, stats = turnStats(game, moving.made, notUsed)))
    }

    /** The next game of the match. The game after a player first reaches one point from the match length is Crawford. */
    fun nextGame(state: MatchState): MatchState {
        require(state.game.phase is Phase.Over && state.winner == null) { "The game or the match is not over" }
        val crawfordUsed = state.history.any { it.crawford }
        val crawford = state.length > 0 && !state.games && !crawfordUsed && Side.entries.any { state.score(it) == state.length - 1 }
        return state.copy(game = openingGame(crawford))
    }

    /** A single win, a gammon (the loser bore off none), or a backgammon (also with one on the bar or in the winner's home). */
    fun winKind(board: Board, winner: Side): WinKind {
        val loser = winner.other
        return when {
            board.off(loser) > 0 -> WinKind.SINGLE
            board.bar(loser) > 0 || (1..Board.POINTS).any { winner.isHome(it) && board.count(loser, it) > 0 } -> WinKind.BACKGAMMON
            else -> WinKind.GAMMON
        }
    }

    /** [game]'s stats after its player's turn: the hits of [made], and one more double [notUsed] in full when it is one. */
    private fun turnStats(game: Game, made: List<Move>, notUsed: Boolean = false): Stats = game.stats.with(game.turn) {
        it.copy(hits = it.hits + made.count { m -> m.hit }, doublesNotUsed = it.doublesNotUsed + if (notUsed) 1 else 0)
    }

    private fun finish(state: MatchState, game: Game, result: GameResult): MatchState = state.copy(
        game = game.copy(phase = Phase.Over(result)),
        history = state.history + GameRecord(result, game.stats, game.crawford),
    )
}

/** Keeps the [Turn] of the last roll, as each tap and each panel asks for it again. */
private object TurnCache {
    private var key: Triple<Board, Side, List<Int>>? = null
    private var value: Turn? = null

    @Synchronized
    fun turn(board: Board, side: Side, dice: List<Int>): Turn {
        val k = Triple(board, side, dice)
        val cached = value
        if (k == key && cached != null) return cached
        return Turn(board, side, dice).also {
            value = it
            key = k
        }
    }
}

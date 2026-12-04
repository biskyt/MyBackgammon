package com.biskyt.mybackgammon.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.DiceRoller
import com.biskyt.mybackgammon.core.MatchOptions
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Matches
import com.biskyt.mybackgammon.core.Move
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.StatsBook
import com.biskyt.mybackgammon.data.BoardOptions
import com.biskyt.mybackgammon.data.MatchStore
import com.biskyt.mybackgammon.data.Settings
import com.biskyt.mybackgammon.ui.game.Target
import com.biskyt.mybackgammon.ui.game.untilDiceStop
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the screens show. [picked] is the checker the player picked up. [settingUp] shows the New match screen.
 * [statsUpsideDown] shows the Stats screen: turned round (true) for the player at the top, who opened it. [undo] holds the match before each play since the last
 * roll, newest last. [options] are how the board looks and sits.
 */
data class UiState(
    val match: MatchState?,
    val picked: Target? = null,
    val settingUp: Boolean = match == null,
    val stats: StatsBook = StatsBook(),
    val statsUpsideDown: Boolean? = null,
    val undo: List<MatchState> = emptyList(),
    val options: BoardOptions = BoardOptions(),
    val lastPlay: Play? = null,
    val refused: Refusal? = null,
    /**
     * When the newest roll was made (`SystemClock.uptimeMillis`), or null for a match loaded from its file. The dice,
     * the "No moves" banner and the turn pass all time from it, so they agree after a rebuild of the screen.
     */
    val rolledAt: Long? = null,
    /**
     * The opening roll's dice on the board: while each player rolls their die, and then until the first move of the
     * game, so that both players see both dice. Null at other times.
     */
    val opening: OpeningDice? = null,
    /**
     * When the game on the board ended, in this run of the app: its celebration plays then. Null for a game that has
     * not ended, or one loaded from the file.
     */
    val endedAt: Long? = null,
    /** The players whose panel shows the checkers left in place of the pips left. */
    val menShown: Set<Side> = emptySet(),
)

/**
 * The opening roll's dice: each player's die ([dice]), and when each one was rolled ([rolledAt]), from which it rolls
 * in on the board.
 */
data class OpeningDice(val dice: Phase.Opening, val rolledAt: Map<Side, Long> = emptyMap())

/** The moves of the last play, in order, by [side]: the board shows the checker going through each point on the way. */
data class Play(val side: Side, val moves: List<Move>)

/** A tap on the player's own checker at [target] that cannot move now: the board shakes it. [id] tells two taps apart. */
data class Refusal(val target: Target, val id: Long)

/** The match in play, and what the players do to it. Each change is saved in the background. */
class GameViewModel(
    private val store: MatchStore,
    private val settings: Settings,
    private val dice: DiceRoller,
    io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = store.load().let { loaded ->
        MutableStateFlow(UiState(loaded, options = settings.options, stats = store.loadStats(), opening = loaded?.let(::openingOf)))
    }
    val state: StateFlow<UiState> = _state.asStateFlow()

    // A note that the match changed. Each save writes the newest match, so notes that wait are merged into one.
    private val changed = Channel<Unit>(Channel.CONFLATED)
    private val saving = Any()

    // Counts the refused taps, so each one is a new shake.
    // From the clock, so no id comes again after the app restarts (the board keeps the last id it shook).
    private var refusals = System.currentTimeMillis()
    private var savedMatch: MatchState? = _state.value.match
    private var savedStats: StatsBook = _state.value.stats

    init {
        viewModelScope.launch(io) { changed.consumeEach { saveNow() } }
        _state.value.match?.let { loaded ->
            // A finished game is not opened again: its next game starts, or after the match's last game, a new match.
            when {
                loaded.game.phase !is Phase.Over -> passIfStuck(loaded)
                loaded.winner == null -> setMatch(Matches.nextGame(loaded))
                else -> showSetUp()
            }
        }
    }

    /**
     * Saves the newest match at once. The activity calls it when it stops, so a move made just before the app
     * closes is kept. The file is small, so the write is quick.
     */
    fun saveNow() = synchronized(saving) {
        val state = _state.value
        // Each file is written only when it changed: the stats change only when a game ends or they are cleared.
        // A write that failed is tried again at the next save.
        if (state.match !== savedMatch && store.save(state.match)) savedMatch = state.match
        if (state.stats !== savedStats && store.saveStats(state.stats)) savedStats = state.stats
    }

    val lastWhite: String? get() = settings.lastWhite
    val lastBlack: String? get() = settings.lastBlack
    val lastLength: Int get() = settings.lastLength
    val lastOptions: MatchOptions get() = settings.lastOptions

    /** A new match. The players' choices are remembered for the next one. */
    fun newMatch(white: String, black: String, length: Int, options: MatchOptions = MatchOptions()) {
        settings.rememberMatch(white, black, length, options)
        setMatch(Matches.start(white, black, length, options = options))
        _state.update { it.copy(settingUp = false) }
    }

    /** Opens the New match screen. The match in play goes on if the players go back. */
    fun showSetUp() = _state.update { it.copy(settingUp = true, picked = null) }

    fun cancelSetUp() = _state.update { if (it.match != null) it.copy(settingUp = false) else it }

    /** Opens the Stats screen, turned round when [upsideDown], for the player at the top who asked. */
    fun showStats(upsideDown: Boolean) = _state.update { it.copy(statsUpsideDown = upsideDown) }

    fun closeStats() = _state.update { it.copy(statsUpsideDown = null) }

    /** Clears every stat. The games of the match in play that finished already stay out of the stats. */
    fun clearStats() {
        _state.update { it.copy(stats = it.stats.cleared(it.match)) }
        changed.trySend(Unit)
    }

    /** Changes how the board looks and sits (the look, the way White plays, who is at the top), and keeps it. */
    fun setOptions(options: BoardOptions) {
        settings.options = options
        _state.update { it.copy(options = options) }
    }

    /**
     * A button in [side]'s panel: in the opening roll, each player rolls their own die. An action that is no longer open (a button pressed twice quickly, the second press after
     * the first changed the game) does nothing.
     */
    fun act(action: Action, side: Side) {
        val match = _state.value.match ?: return
        if (action !in Matches.actions(match, side)) return
        // Every action in a panel starts a new part of the game: no undo goes back past it (a roll stays rolled).
        val next = Matches.perform(match, action, side, dice)
        setMatch(next, rolledBy = side.takeIf { match.game.phase is Phase.Opening && action == Action.ROLL })
    }

    /**
     * The opening dice of [match], at rest: in its opening roll, and in the first turn until its first move (also when
     * the app opens there, or Undo goes back there). Else none.
     */
    private fun openingOf(match: MatchState): OpeningDice? = when (val phase = match.game.phase) {
        is Phase.Opening -> OpeningDice(phase)
        is Phase.Moving -> OpeningDice(openingDiceOf(match)).takeIf { phase.made.isEmpty() && phase.start == Board.START }
        else -> null
    }

    /** The opening roll's dice of [match]: the opening, or each player's die once the first turn starts with them. */
    private fun openingDiceOf(match: MatchState): Phase.Opening = when (val phase = match.game.phase) {
        is Phase.Opening -> phase
        is Phase.Moving -> {
            val turn = match.game.turn

            // The first player moves with their own die first, then the other player's.
            fun of(side: Side) = if (side == turn) phase.dice[0] else phase.dice[1]
            Phase.Opening(of(Side.WHITE), of(Side.BLACK))
        }
        else -> Phase.Opening()
    }

    /**
     * Takes back the last play (a tap or a drag, with every move it made). It goes back into the previous player's
     * turn when that turn ended by itself, until the next player rolls.
     */
    fun undo() {
        val undo = _state.value.undo
        setMatch(undo.lastOrNull() ?: return, undo.dropLast(1))
    }

    /** [side]'s panel changes between the pips left and the checkers left. */
    fun changeCount(side: Side) = _state.update {
        it.copy(menShown = if (side in it.menShown) it.menShown - side else it.menShown + side)
    }

    /**
     * With no legal move left for the roll in [match] (none at all, or none after some moves), the turn passes once the
     * dice have stopped and the "No moves" banner has shown for [NO_MOVE_READ_MS].
     */
    private fun passIfStuck(match: MatchState) {
        if (!Matches.mustPass(match)) return
        viewModelScope.launch {
            delay(untilDiceStop(_state.value.rolledAt, (match.game.phase as Phase.Moving).dice) + NO_MOVE_READ_MS)
            // Undo keeps what it had: it takes back the last play, as after a turn that ended by itself.
            if (_state.value.match === match) setMatch(Matches.endTurn(match), _state.value.undo)
        }
    }

    /**
     * A tap on the board. With a checker picked up, a tap where it can go moves it there. With a checker on the bar, a
     * tap where it can enter moves it there, with no need to pick it up first (also a tap on the player's own checker
     * there). A drag moves only the checker it picked up. Otherwise a tap on a checker that can move picks it up, and a
     * tap on the picked checker puts it down.
     */
    fun tap(target: Target) {
        val match = _state.value.match
        // A checker on the bar must enter first, so a tap moves it when none is picked up.
        val from = _state.value.picked ?: Target.Bar.takeIf { match != null && match.game.board.bar(match.game.turn) > 0 }
        if (from != null && tryMove(from, target)) return
        val picked = _state.value.picked
        pick(target.takeIf { it != picked })
    }

    /** A drag starts on [target]: the checker there is picked up, if it can move. */
    fun dragStart(target: Target) = pick(target)

    /** A drag ends on [target]: the picked checker moves there if it can, else it goes back. True when it moved. */
    fun endDrag(target: Target?): Boolean {
        val picked = _state.value.picked
        val moved = target != null && picked != null && tryMove(picked, target)
        if (!moved) pick(null)
        return moved
    }

    /** Picks up the checker at [target] if it can move now; else puts down the one picked up. */
    private fun pick(target: Target?) {
        val match = _state.value.match ?: return
        val side = match.game.turn
        val canPick = target != null && Matches.canMoveFrom(match, target.numberFor(side))
        // The player's own checker that cannot move: a shake says that the tap was seen.
        val refused = target.takeIf {
            !canPick &&
                it != null &&
                it != Target.Off &&
                match.game.phase is Phase.Moving &&
                match.game.board.held(side, it.numberFor(side)) > 0
        }
        _state.update {
            it.copy(picked = if (canPick) target else null, refused = refused?.let { t -> Refusal(t, ++refusals) } ?: it.refused)
        }
    }

    /**
     * Moves the checker at [from] to [target], if it can go there: with one die, or with more dice in one go (each move
     * on the way is made). True when it moved.
     */
    private fun tryMove(from: Target, target: Target): Boolean {
        val match = _state.value.match ?: return false
        val side = match.game.turn
        val path = Matches.pathTo(match, from.numberFor(side), target.numberFor(side)) ?: return false
        val next = Matches.play(match, path)
        // A game that ended is in the stats: it cannot be taken back.
        setMatch(next, undo = if (next.game.phase is Phase.Over) emptyList() else _state.value.undo + match, play = Play(side, path))
        return true
    }

    /**
     * Puts [match] in play, with [undo] as the plays to take back (none, unless a play or an undo gives them). The
     * stats take in its finished games. A roll with no legal move passes by itself. [rolledBy] is the player who made
     * an opening roll: their die joins the opening dice, timed from now.
     */
    private fun setMatch(match: MatchState, undo: List<MatchState> = emptyList(), play: Play? = null, rolledBy: Side? = null,) {
        _state.update {
            val rolledAt = if (isNewRoll(it.match, match)) SystemClock.uptimeMillis() else it.rolledAt
            val endedAt = when {
                match.game.phase !is Phase.Over -> null
                it.match?.game?.phase is Phase.Over -> it.endedAt
                else -> SystemClock.uptimeMillis()
            }
            it.copy(
                match = match,
                picked = null,
                stats = it.stats.record(match),
                undo = undo,
                lastPlay = play,
                rolledAt = rolledAt,
                endedAt = endedAt,
                opening = rolledBy?.let { side ->
                    OpeningDice(openingDiceOf(match), it.opening?.rolledAt.orEmpty() + (side to SystemClock.uptimeMillis()))
                } ?: openingOf(match),
            )
        }
        changed.trySend(Unit)
        passIfStuck(match)
    }

    /** True when [new] shows a roll that [old] did not have: not one that Undo brought back. */
    private fun isNewRoll(old: MatchState?, new: MatchState): Boolean {
        if (new.game.phase !is Phase.Moving) return false
        if (old == null || old.id != new.id || old.history.size != new.history.size) return true
        return rolls(new) > rolls(old)
    }

    private fun rolls(match: MatchState) = match.game.stats.white.rolls + match.game.stats.black.rolls

    private companion object {
        /**
         * How long the "No moves" banner shows before the turn passes, in milliseconds. It shows once the dice stop (see
         * `rollMs`), so a roll with no legal move stays on the board for its roll and then this time.
         */
        const val NO_MOVE_READ_MS = 2_200L
    }
}

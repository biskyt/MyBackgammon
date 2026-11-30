package com.biskyt.mybackgammon.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.DiceRoller
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Matches
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.StatsBook
import com.biskyt.mybackgammon.data.MatchStore
import com.biskyt.mybackgammon.data.Settings
import com.biskyt.mybackgammon.ui.game.Target
import com.biskyt.mybackgammon.ui.theme.Look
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
 * [statsFor] shows the Stats screen, turned to face that player. [undo] holds the match before each play since the last
 * roll, newest last. [whiteClockwise] mirrors the board: White's home is then bottom left.
 */
data class UiState(
    val match: MatchState?,
    val picked: Target? = null,
    val look: Look = Look.CLASSIC,
    val settingUp: Boolean = match == null,
    val stats: StatsBook = StatsBook(),
    val statsFor: Side? = null,
    val undo: List<MatchState> = emptyList(),
    val whiteClockwise: Boolean = false,
)

/** The match in play, and what the players do to it. Each change is saved in the background. */
class GameViewModel(
    private val store: MatchStore,
    private val settings: Settings,
    private val dice: DiceRoller,
    io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow(
        UiState(store.load(), look = settings.look, stats = store.loadStats(), whiteClockwise = settings.whiteClockwise),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    // A note that the match changed. Each save writes the newest match, so notes that wait are merged into one.
    private val changed = Channel<Unit>(Channel.CONFLATED)
    private val saving = Any()
    private var savedMatch: MatchState? = _state.value.match
    private var savedStats: StatsBook = _state.value.stats

    init {
        viewModelScope.launch(io) { changed.consumeEach { saveNow() } }
        _state.value.match?.let(::passIfNoMove)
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

    fun newMatch(white: String, black: String, length: Int) {
        settings.rememberMatch(white, black, length)
        setMatch(Matches.start(white, black, length, dice))
        _state.update { it.copy(settingUp = false) }
    }

    /** Opens the New match screen. The match in play goes on if the players go back. */
    fun showSetUp() = _state.update { it.copy(settingUp = true, picked = null) }

    fun cancelSetUp() = _state.update { if (it.match != null) it.copy(settingUp = false) else it }

    /** Opens the Stats screen, turned to face [side]'s player. */
    fun showStats(side: Side) = _state.update { it.copy(statsFor = side) }

    fun closeStats() = _state.update { it.copy(statsFor = null) }

    /** Clears every stat. The games of the match in play that finished already stay out of the stats. */
    fun clearStats() {
        _state.update { it.copy(stats = it.stats.cleared(it.match)) }
        changed.trySend(Unit)
    }

    fun setLook(look: Look) {
        settings.look = look
        _state.update { it.copy(look = look) }
    }

    /** Sets which way White plays: clockwise puts White's home at the bottom left. */
    fun setWhiteClockwise(clockwise: Boolean) {
        settings.whiteClockwise = clockwise
        _state.update { it.copy(whiteClockwise = clockwise) }
    }

    /**
     * A button in a panel. An action that is no longer open (a button pressed twice quickly, the second press after
     * the first changed the game) does nothing.
     */
    fun act(action: Action) {
        val match = _state.value.match ?: return
        if (!Matches.isOpen(match, action)) return
        // Every action in a panel starts a new part of the game: no undo goes back past it (a roll stays rolled).
        setMatch(Matches.perform(match, action, dice))
    }

    /**
     * Takes back the last play (a tap or a drag, with every move it made). It goes back into the previous player's
     * turn when that turn ended by itself, until the next player rolls.
     */
    fun undo() {
        val undo = _state.value.undo
        setMatch(undo.lastOrNull() ?: return, undo.dropLast(1))
    }

    /** With no legal move for the roll in [match], the turn passes after a short time, so both players see the dice. */
    private fun passIfNoMove(match: MatchState) {
        if (!Matches.hasNoMove(match)) return
        viewModelScope.launch {
            delay(NO_MOVE_PASS_MS)
            if (_state.value.match === match) setMatch(Matches.endTurn(match))
        }
    }

    /**
     * A tap on the board. With a checker picked up, a tap where it can go moves it there. Otherwise a tap on a checker
     * that can move picks it up, and a tap on the picked checker puts it down.
     */
    fun tap(target: Target) {
        if (tryMove(target)) return
        val picked = _state.value.picked
        pick(target.takeIf { it != picked })
    }

    /** A drag starts on [target]: the checker there is picked up, if it can move. */
    fun dragStart(target: Target) = pick(target)

    /** A drag ends on [target]: the picked checker moves there if it can, else it goes back. */
    fun endDrag(target: Target?) {
        if (target == null || !tryMove(target)) pick(null)
    }

    /** Picks up the checker at [target] if it can move now; else puts down the one picked up. */
    private fun pick(target: Target?) {
        val match = _state.value.match ?: return
        val canPick = target != null && Matches.canMoveFrom(match, target.numberFor(match.game.turn))
        _state.update { it.copy(picked = if (canPick) target else null) }
    }

    /**
     * Moves the picked checker to [target], if it can go there: with one die, or with more dice in one go (each move
     * on the way is made). True when it moved.
     */
    private fun tryMove(target: Target): Boolean {
        val match = _state.value.match ?: return false
        val picked = _state.value.picked ?: return false
        val side = match.game.turn
        val next = Matches.play(match, picked.numberFor(side), target.numberFor(side)) ?: return false
        // A game that ended is in the stats: it cannot be taken back.
        setMatch(next, undo = if (next.game.phase is Phase.Over) emptyList() else _state.value.undo + match)
        return true
    }

    /**
     * Puts [match] in play, with [undo] as the plays to take back (none, unless a play or an undo gives them). The
     * stats take in its finished games. A roll with no legal move passes by itself.
     */
    private fun setMatch(match: MatchState, undo: List<MatchState> = emptyList()) {
        _state.update { it.copy(match = match, picked = null, stats = it.stats.record(match), undo = undo) }
        changed.trySend(Unit)
        passIfNoMove(match)
    }

    private companion object {
        /** How long a roll with no legal move stays on the board before the turn passes. */
        const val NO_MOVE_PASS_MS = 2_000L
    }
}

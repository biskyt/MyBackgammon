package com.biskyt.mybackgammon.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.DiceRoller
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Matches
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the screens show. [picked] is the checker the player picked up. [settingUp] shows the New match screen.
 * [statsFor] shows the Stats screen, turned to face that player.
 */
data class UiState(
    val match: MatchState?,
    val picked: Target? = null,
    val look: Look = Look.CLASSIC,
    val settingUp: Boolean = match == null,
    val stats: StatsBook = StatsBook(),
    val statsFor: Side? = null,
)

/** The match in play, and what the players do to it. Each change is saved in the background. */
class GameViewModel(
    private val store: MatchStore,
    private val settings: Settings,
    private val dice: DiceRoller,
    io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _state = MutableStateFlow(UiState(store.load(), look = settings.look, stats = store.loadStats()))
    val state: StateFlow<UiState> = _state.asStateFlow()

    // A note that the match changed. Each save writes the newest match, so notes that wait are merged into one.
    private val changed = Channel<Unit>(Channel.CONFLATED)
    private val saving = Any()
    private var savedMatch: MatchState? = _state.value.match
    private var savedStats: StatsBook = _state.value.stats

    init {
        viewModelScope.launch(io) { changed.consumeEach { saveNow() } }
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

    /**
     * A button in a panel. An action that is no longer open (a button pressed twice quickly, the second press after
     * the first changed the game) does nothing.
     */
    fun act(action: Action) {
        val match = _state.value.match ?: return
        if (Matches.isOpen(match, action)) setMatch(Matches.perform(match, action, dice))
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

    /** Moves the picked checker to [target], if it can go there. True when it moved. */
    private fun tryMove(target: Target): Boolean {
        val match = _state.value.match ?: return false
        val picked = _state.value.picked ?: return false
        val side = match.game.turn
        val move = Matches.moveFor(match, picked.numberFor(side), target.numberFor(side)) ?: return false
        setMatch(Matches.move(match, move))
        return true
    }

    /** Puts [match] in play. The stats take in its finished games (they change only when a game ends). */
    private fun setMatch(match: MatchState) {
        _state.update { it.copy(match = match, picked = null, stats = it.stats.record(match)) }
        changed.trySend(Unit)
    }
}

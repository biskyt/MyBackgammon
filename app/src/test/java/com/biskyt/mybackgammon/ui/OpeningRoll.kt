package com.biskyt.mybackgammon.ui

import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.Matches
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side

/** The opening roll of a new game, made through the panels: each player who can roll does, again on a tie. */
fun GameViewModel.rollOpening() {
    while (true) {
        val opening = state.value.match?.game?.phase as? Phase.Opening ?: return
        act(Action.ROLL, Side.entries.first { opening.canRoll(it) })
    }
}

/** [action] in the panel of the player who can take it now, as the tests need no side. With no such player, nothing. */
fun GameViewModel.act(action: Action) {
    val match = state.value.match ?: return
    act(action, Side.entries.firstOrNull { action in Matches.actions(match, it) } ?: return)
}

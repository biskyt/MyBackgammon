package com.biskyt.mybackgammon.ui.game

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Matches
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.WinKind
import com.biskyt.mybackgammon.ui.GameViewModel
import com.biskyt.mybackgammon.ui.UiState
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme

/** The test tags of the two panels. */
fun panelTag(side: Side) = "panel-${side.name.lowercase()}"

/**
 * The game, face to face: Black's panel at the top (turned to face them), the board, and White's panel at the bottom.
 */
@Composable
fun GameScreen(vm: GameViewModel, match: MatchState, state: UiState) {
    val theme = LocalBoardTheme.current
    var menuFrom by remember { mutableStateOf<Side?>(null) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(theme.screen)
            .safeDrawingPadding(),
    ) {
        val compact = maxHeight < COMPACT_BELOW
        val sizes = PanelSizes(compact)
        Column(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = if (compact) 6.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 14.dp),
        ) {
            PlayerPanel(
                panelInfo(vm, match, Side.BLACK),
                sizes,
                onMenu = { menuFrom = Side.BLACK },
                modifier = Modifier.rotate(180f).testTag(panelTag(Side.BLACK)),
            )
            BoardView(
                game = match.game,
                picked = state.picked,
                games = match.history.size,
                clockwise = state.whiteClockwise,
                canUndo = state.undo.isNotEmpty(),
                onTap = vm::tap,
                onDragStart = vm::dragStart,
                onDrop = vm::endDrag,
                onUndo = vm::undo,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            PlayerPanel(
                panelInfo(vm, match, Side.WHITE),
                sizes,
                onMenu = { menuFrom = Side.WHITE },
                modifier = Modifier.testTag(panelTag(Side.WHITE)),
            )
        }
    }
    menuFrom?.let { side ->
        GameMenu(
            facing = side,
            look = state.look,
            clockwise = state.whiteClockwise,
            onClockwise = vm::setWhiteClockwise,
            onLook = vm::setLook,
            onStats = {
                menuFrom = null
                vm.showStats(side)
            },
            onNewMatch = {
                menuFrom = null
                vm.showSetUp()
            },
            onClose = { menuFrom = null },
        )
    }
}

private val COMPACT_BELOW = 480.dp

/** What [side]'s panel shows now: its status, figures and the buttons for what that player can do. */
@Composable
private fun panelInfo(vm: GameViewModel, match: MatchState, side: Side): PanelInfo {
    val context = LocalContext.current
    val game = match.game
    val phase = game.phase
    val other = side.other
    val myTurn = game.turn == side
    val open = Matches.actions(match, side)
    val lead = game.board.pipCount(other) - game.board.pipCount(side)
    fun button(action: Action, label: Int, primary: Boolean = false) =
        PanelButton(context.getString(label), primary, enabled = action in open) { vm.act(action) }
    val waiting = context.getString(R.string.status_waiting, match.name(other))
    val (status, buttons) = when (phase) {
        Phase.ToRoll -> if (myTurn) {
            context.getString(R.string.status_to_roll) to listOfNotNull(
                button(Action.DOUBLE, R.string.button_double).takeIf { it.enabled },
                button(Action.ROLL, R.string.button_roll, primary = true),
            )
        } else {
            waiting to emptyList()
        }
        Phase.DoubleOffered -> if (myTurn) {
            context.getString(R.string.status_waiting_answer, match.name(other)) to emptyList()
        } else {
            context.getString(R.string.status_double_offered, match.name(other), game.cube.value * 2) to listOf(
                button(Action.DROP, R.string.button_drop),
                button(Action.TAKE, R.string.button_take, primary = true),
            )
        }
        // No buttons while a player moves: the moves are made on the board, and the turn ends by itself.
        is Phase.Moving -> {
            val text = if (Matches.hasNoMove(match)) R.string.status_no_moves else R.string.status_rolled
            (if (myTurn) context.getString(text, phase.dice[0], phase.dice[1]) else waiting) to emptyList()
        }
        is Phase.Over -> resultText(context, match, phase, side) to listOf(
            PanelButton(context.getString(R.string.stats_title)) { vm.showStats(side) },
            if (match.winner == null) {
                button(Action.NEXT_GAME, R.string.button_next_game, primary = true)
            } else {
                PanelButton(context.getString(R.string.button_new_match), primary = true, onClick = vm::showSetUp)
            },
        )
    }
    val accent = when (phase) {
        is Phase.Over -> phase.result.winner == side
        Phase.DoubleOffered -> !myTurn
        else -> myTurn
    }
    val scoreLabel = if (match.length == 0) R.string.match_unlimited else R.string.match_to
    return PanelInfo(
        side = side,
        name = match.name(side),
        status = status,
        active = accent,
        pips = game.board.pipCount(side),
        lead = when {
            lead > 0 -> context.resources.getQuantityString(R.plurals.pips_ahead, lead, lead)
            lead < 0 -> context.resources.getQuantityString(R.plurals.pips_behind, -lead, -lead)
            else -> context.getString(R.string.pips_level)
        },
        leadAccent = lead > 0,
        opponentName = match.name(other),
        opponentPips = game.board.pipCount(other),
        scoreLabel = context.getString(scoreLabel, match.length),
        score = match.score(side),
        gameLine = context.getString(if (game.crawford) R.string.game_number_crawford else R.string.game_number, match.gameNumber),
        buttons = buttons,
    )
}

/** "You win a gammon · 2 points" for the winner, "Sam wins a gammon · 2 points" for the other player. */
private fun resultText(context: Context, match: MatchState, over: Phase.Over, side: Side): String {
    val result = over.result
    val winner = match.name(result.winner)
    val (mine, theirs) = when {
        match.winner != null -> R.string.result_you_win_match to R.string.result_they_win_match
        result.kind == WinKind.GAMMON -> R.string.result_you_win_gammon to R.string.result_they_win_gammon
        result.kind == WinKind.BACKGAMMON -> R.string.result_you_win_backgammon to R.string.result_they_win_backgammon
        else -> R.string.result_you_win to R.string.result_they_win
    }
    val text = if (result.winner == side) context.getString(mine) else context.getString(theirs, winner)
    return if (match.winner !=
        null
    ) {
        text
    } else {
        context.resources.getQuantityString(R.plurals.result_points, result.points, text, result.points)
    }
}

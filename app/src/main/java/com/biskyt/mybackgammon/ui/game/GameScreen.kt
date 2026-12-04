package com.biskyt.mybackgammon.ui.game

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Matches
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Rules
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.WinKind
import com.biskyt.mybackgammon.ui.GameViewModel
import com.biskyt.mybackgammon.ui.UiState
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
import kotlinx.coroutines.delay

/** The test tags of the two panels. */
fun panelTag(side: Side) = "panel-${side.name.lowercase()}"

/**
 * The game, face to face: the top player's panel (turned to face them), the board, and the bottom player's panel.
 * Black sits at the top unless the options put White there.
 */
@Composable
fun GameScreen(vm: GameViewModel, match: MatchState, state: UiState) {
    val theme = LocalBoardTheme.current
    // The menu faces the player who opened it, as it was then: true for the player at the top. A change of seats in
    // the open menu does not turn it away from them.
    var menuUpsideDown by remember { mutableStateOf<Boolean?>(null) }
    val top = state.options.top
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
                panelInfo(vm, match, top, upsideDown = true, state.menShown),
                sizes,
                onMenu = { menuUpsideDown = true },
                modifier = Modifier.upsideDown(true).testTag(panelTag(top)),
            )
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                BoardView(
                    game = match.game,
                    showCube = match.hasCube,
                    picked = state.picked,
                    rolledAt = state.rolledAt,
                    opening = state.opening,
                    // The game number goes up only when the next game starts: the last bear-off still flies.
                    gameKey = match.id to match.gameNumber,
                    bottom = top.other,
                    clockwise = state.options.whiteClockwise,
                    canUndo = state.undo.isNotEmpty(),
                    play = state.lastPlay,
                    refused = state.refused,
                    onTap = vm::tap,
                    onDragStart = vm::dragStart,
                    onDrop = vm::endDrag,
                    onUndo = vm::undo,
                    // The board is drawn with White at the bottom. With White at the top, it is turned round, and every
                    // text on it still faces its player.
                    modifier = Modifier.fillMaxSize().upsideDown(top == Side.WHITE),
                )
                // A double offered: a banner for the player who must take or drop it, until they answer. It shows in
                // their half of the board, so the cube stays in view, and their Take button pulses too.
                if (match.game.phase == Phase.DoubleOffered) {
                    val atTop = match.game.turn.other == top
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight(0.5f).align(if (atTop) Alignment.TopCenter else Alignment.BottomCenter),
                        contentAlignment = Alignment.Center,
                    ) {
                        key(match.id, match.gameNumber, match.game.cube.value) {
                            Banner(
                                title = doubleOfferText(LocalContext.current, match),
                                detail = stringResource(R.string.double_question),
                                upsideDown = atTop,
                                kind = BannerKind.DOUBLE,
                            )
                        }
                    }
                }
                // The end of a game: a banner for the winner, shown again for each game.
                (match.game.phase as? Phase.Over)?.let { over ->
                    key(match.id, match.gameNumber) {
                        // A gammon, a backgammon or a match won: confetti (and fireworks) over the board, falling toward the winner.
                        val winnerAtTop = over.result.winner == top
                        // Only for a game that ended in this run of the app (see UiState.endedAt).
                        state.endedAt?.let { at ->
                            Celebration.of(over.result, matchWon = match.winner != null, inGames = match.games)?.let {
                                CelebrationLayer(it, at, winnerAtTop, Modifier.fillMaxSize())
                            }
                        }
                        val (title, detail) = winText(match, over)
                        Banner(title, detail, upsideDown = winnerAtTop, kind = BannerKind.WIN)
                    }
                }
                // No move for the roll: once the dice stop, a banner says so to the mover, before the turn passes. It shows
                // in the half of the board away from the dice, so the dice and the bar stay in view.
                (match.game.phase as? Phase.Moving)?.takeIf { Matches.mustPass(match) }?.let { moving ->
                    val turn = match.game.turn
                    // The board is turned round on the screen when White sits at the top: right is then left.
                    // Only the half matters, so any board size gives it.
                    val layout = BoardLayout(width = 2f, height = 1f, clockwise = state.options.whiteClockwise)
                    val diceOnRight = layout.diceOnRight(turn) != (top == Side.WHITE)
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth(0.5f).align(if (diceOnRight) Alignment.CenterStart else Alignment.CenterEnd),
                        contentAlignment = Alignment.Center,
                    ) {
                        key(match.id, match.gameNumber, moving) { NoMoveBanner(moving, state.rolledAt, upsideDown = turn == top) }
                    }
                }
            }
            PlayerPanel(
                panelInfo(vm, match, top.other, upsideDown = false, state.menShown),
                sizes,
                onMenu = { menuUpsideDown = false },
                modifier = Modifier.testTag(panelTag(top.other)),
            )
        }
    }
    menuUpsideDown?.let { upsideDown ->
        GameMenu(
            upsideDown = upsideDown,
            options = state.options,
            onOptions = vm::setOptions,
            onStats = {
                menuUpsideDown = null
                vm.showStats(upsideDown)
            },
            onNewMatch = {
                menuUpsideDown = null
                vm.showSetUp()
            },
            onClose = { menuUpsideDown = null },
        )
    }
}

private val COMPACT_BELOW = 480.dp

/** What [side]'s panel shows now: its status, figures and the buttons for what that player can do. */
@Composable
private fun panelInfo(vm: GameViewModel, match: MatchState, side: Side, upsideDown: Boolean, menShown: Set<Side>): PanelInfo {
    val context = LocalContext.current
    val game = match.game
    val phase = game.phase
    val other = side.other
    val myTurn = game.turn == side
    val open = Matches.actions(match, side)
    fun button(action: Action, label: Int, primary: Boolean = false) =
        PanelButton(context.getString(label), primary, enabled = action in open) { vm.act(action, side) }
    val waiting = context.getString(R.string.status_waiting, match.name(other))
    val (status, buttons) = when (phase) {
        // The opening roll: each player rolls one die in their own panel.
        is Phase.Opening -> {
            val mine = phase.of(side)
            val text = when {
                // An automatic double puts the cube at 2.
                phase.tie && game.cube.value > 1 -> context.getString(R.string.status_opening_tie_cube, mine, game.cube.value)
                phase.tie -> context.getString(R.string.status_opening_tie, mine)
                mine == null -> context.getString(R.string.status_opening)
                else -> context.getString(R.string.status_opening_rolled, mine, match.name(other))
            }
            text to listOfNotNull(button(Action.ROLL, R.string.button_roll, primary = true).takeIf { it.enabled })
        }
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
            doubleOfferText(context, match) to listOf(
                button(Action.DROP, R.string.button_drop),
                button(Action.TAKE, R.string.button_take, primary = true).copy(pulses = true),
            )
        }
        // No buttons while a player moves: the moves are made on the board, and the turn ends by itself.
        is Phase.Moving -> {
            // With no move, the banner on the board says so once the dice stop.
            (if (myTurn) rolledText(context, phase.dice) else waiting) to emptyList()
        }
        is Phase.Over -> resultText(context, match, phase, side) to listOf(
            PanelButton(context.getString(R.string.stats_title)) { vm.showStats(upsideDown) },
            if (match.winner == null) {
                button(Action.NEXT_GAME, R.string.button_next_game, primary = true)
            } else {
                PanelButton(context.getString(R.string.button_new_match), primary = true, onClick = vm::showSetUp)
            },
        )
    }
    val accent = when (phase) {
        is Phase.Opening -> phase.canRoll(side)
        is Phase.Over -> phase.result.winner == side
        Phase.DoubleOffered -> !myTurn
        else -> myTurn
    }
    val scoreLabel = if (game.crawford) R.string.match_crawford else R.string.match_label
    // A tap on the count changes the panel between pips left and checkers left (not borne off).
    val showMen = side in menShown
    fun count(of: Side) = if (showMen) Board.CHECKERS - game.board.off(of) else game.board.pipCount(of)
    return PanelInfo(
        side = side,
        name = match.name(side),
        status = status,
        active = accent,
        count = count(side),
        opponentName = match.name(other),
        opponentCount = count(other),
        showMen = showMen,
        scoreLabel = context.getString(scoreLabel),
        score = match.score(side),
        matchOf = match.length.takeIf { it > 0 }?.let {
            context.getString(if (match.games) R.string.match_best_of else R.string.match_of, it)
        },
        buttons = buttons,
        onCount = { vm.changeCount(side) },
    )
}

/** "Sam doubles to 2": the double offered by the player whose turn it is. */
private fun doubleOfferText(context: Context, match: MatchState): String =
    context.getString(R.string.status_double_offered, match.name(match.game.turn), match.game.cube.value * 2)

/** The mover's status after a roll: "Your turn · rolled 5 and 3", or "rolled double 6". */
internal fun rolledText(context: Context, dice: List<Int>): String = context.getString(R.string.status_rolled, rollText(context, dice))

/** A roll in words: "5 and 3", or "double 6". */
private fun rollText(context: Context, dice: List<Int>): String = if (Rules.isDouble(dice)) {
    context.getString(R.string.dice_double, dice[0])
} else {
    context.getString(R.string.dice_pair, dice[0], dice[1])
}

/**
 * "No moves available", or "No more moves available" after some moves, once the dice of the roll stop (see [rollMs]).
 * The banner stays until the turn passes (`GameViewModel.NO_MOVE_READ_MS` after the dice stop).
 */
@Composable
private fun NoMoveBanner(moving: Phase.Moving, rolledAt: Long?, upsideDown: Boolean) {
    // Timed from the roll, as the dice are: after a turn of the phone, it shows when the dice stop, or at once.
    var stopped by remember { mutableStateOf(untilDiceStop(rolledAt, moving.dice) == 0L) }
    LaunchedEffect(Unit) {
        delay(untilDiceStop(rolledAt, moving.dice))
        stopped = true
    }
    if (!stopped) return
    val context = LocalContext.current
    Banner(
        title = stringResource(if (moving.made.isEmpty()) R.string.no_move_title else R.string.no_more_moves_title),
        detail = stringResource(R.string.no_move_detail, rollText(context, moving.dice)),
        upsideDown = upsideDown,
        kind = BannerKind.NO_MOVE,
    )
}

/** The win banner's words: "Toby wins a gammon!" and "2 points", or the match score when the match is won. */
@Composable
private fun winText(match: MatchState, over: Phase.Over): Pair<String, String> {
    val result = over.result
    val name = match.name(result.winner)
    val title = when {
        match.winner != null -> stringResource(R.string.win_match, name)
        result.kind == WinKind.GAMMON -> stringResource(R.string.win_gammon, name)
        result.kind == WinKind.BACKGAMMON -> stringResource(R.string.win_backgammon, name)
        else -> stringResource(R.string.win_single, name)
    }
    // In a match of games, each game counts one: the score says more than the points.
    val detail = if (match.winner != null || match.games) {
        stringResource(R.string.win_score, match.score(result.winner), match.score(result.winner.other))
    } else {
        pluralStringResource(R.plurals.win_points, result.points, result.points)
    }
    return title to detail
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
    return if (match.winner != null || match.games) {
        text
    } else {
        context.resources.getQuantityString(R.plurals.result_points, result.points, text, result.points)
    }
}

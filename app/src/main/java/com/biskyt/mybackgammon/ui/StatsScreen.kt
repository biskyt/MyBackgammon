package com.biskyt.mybackgammon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.PlayerTotals
import com.biskyt.mybackgammon.core.StatsBook
import com.biskyt.mybackgammon.core.Totals
import com.biskyt.mybackgammon.ui.game.upsideDown
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
import com.biskyt.mybackgammon.ui.theme.accentButtonColors
import java.util.Locale

/** What the Stats screen shows: the game in play, the match in play, all matches of its two players, or every player. */
private enum class StatsView { GAME, MATCH, PAIR, ALL }

/**
 * The stats: the game in play, this match, these two players' totals, or every player's totals, and Clear stats (after
 * a question).
 * [upsideDown] turns it to face the player at the top, when they opened it.
 */
@Composable
fun StatsScreen(book: StatsBook, match: MatchState?, upsideDown: Boolean, onClear: () -> Unit, onClose: () -> Unit) {
    val theme = LocalBoardTheme.current
    var view by rememberSaveable { mutableStateOf(if (match != null) StatsView.MATCH else StatsView.ALL) }
    var asking by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack = onClose)
    // The players' stats in this view. With none, the screen says so, in place of a table of zeros.
    val players = if (view == StatsView.GAME) {
        match?.let(Totals::forGame).orEmpty()
    } else {
        // The finished matches that count in this view.
        val counted = when (view) {
            StatsView.MATCH -> listOfNotNull(match?.let(book::summaryOf))
            StatsView.PAIR -> match?.let { m -> book.matches.filter { Totals.isPair(it, m.white, m.black) } }.orEmpty()
            else -> book.matches
        }
        when {
            counted.isEmpty() -> emptyList()
            view == StatsView.ALL || match == null -> Totals.byPlayer(counted)
            else -> Totals.forPair(counted, match.white, match.black)
        }
    }
    Box(Modifier.fillMaxSize().background(theme.screen).safeDrawingPadding().upsideDown(upsideDown)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.stats_title), fontFamily = Fonts.serif, fontSize = 34.sp, color = theme.text)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { asking = true }) { Text(stringResource(R.string.stats_clear)) }
                Button(onClick = onClose, colors = accentButtonColors()) { Text(stringResource(R.string.menu_close)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (match != null) {
                    Choice(view == StatsView.GAME, stringResource(R.string.stats_this_game)) { view = StatsView.GAME }
                    Choice(view == StatsView.MATCH, stringResource(R.string.stats_this_match)) { view = StatsView.MATCH }
                    Choice(view == StatsView.PAIR, stringResource(R.string.stats_pair, match.white, match.black)) { view = StatsView.PAIR }
                }
                Choice(view == StatsView.ALL, stringResource(R.string.stats_all)) { view = StatsView.ALL }
            }
            if (players.isEmpty()) {
                Text(stringResource(R.string.stats_none), fontFamily = Fonts.sans, fontSize = 17.sp, color = theme.muted)
            } else {
                // A game in play has no result yet: its rows show once it is over.
                StatsTable(
                    players,
                    showGames = view != StatsView.GAME || match?.game?.phase is Phase.Over,
                    showMatches =
                    view == StatsView.PAIR || view == StatsView.ALL
                )
            }
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.stats_clear)) },
            text = { Text(stringResource(R.string.stats_clear_question)) },
            confirmButton = {
                Button(onClick = {
                    asking = false
                    onClear()
                }, colors = accentButtonColors()) { Text(stringResource(R.string.stats_clear)) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.stats_keep)) } },
            modifier = Modifier.upsideDown(upsideDown),
        )
    }
}

@Composable
private fun Choice(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) })
}

/** One row of the table: its label, and each player's value. */
private class StatRow(val label: String, val values: List<String>)

/** The players side by side, a row for each stat. Many players scroll sideways. */
@Composable
private fun StatsTable(players: List<PlayerTotals>, showGames: Boolean, showMatches: Boolean) {
    val theme = LocalBoardTheme.current
    val rows = statRows(players, showGames, showMatches)
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.fillMaxWidth().background(theme.panel.vertical(), shape).padding(20.dp).horizontalScroll(rememberScrollState())) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                Spacer(Modifier.width(LABEL_WIDTH))
                players.forEach { Cell(it.name, header = true) }
            }
            rows.forEach { row ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(row.label, Modifier.width(LABEL_WIDTH), fontFamily = Fonts.sans, fontSize = 16.sp, color = theme.muted)
                    row.values.forEach { Cell(it) }
                }
            }
        }
    }
}

private val LABEL_WIDTH = 220.dp
private val CELL_WIDTH = 150.dp

@Composable
private fun Cell(text: String, header: Boolean = false) {
    val theme = LocalBoardTheme.current
    Text(
        text,
        Modifier.width(CELL_WIDTH),
        fontFamily = if (header) Fonts.serif else Fonts.sans,
        fontWeight = if (header) FontWeight.Normal else FontWeight.SemiBold,
        fontSize = if (header) 22.sp else 17.sp,
        color = theme.text,
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun statRows(players: List<PlayerTotals>, showGames: Boolean, showMatches: Boolean): List<StatRow> {
    fun row(label: String, value: (PlayerTotals) -> Any) = StatRow(label, players.map { "${value(it)}" })
    val faces = (1..6).map { face ->
        row(stringResource(R.string.stat_face, face)) { p -> "${p.dice.faces[face - 1]} (${p.dice.facePercent(face)}%)" }
    }
    val each = { p: PlayerTotals -> "%.1f".format(Locale.getDefault(), p.dice.pipsPerRoll) }
    return buildList {
        if (showMatches) {
            add(row(stringResource(R.string.stat_matches)) { it.matches })
            add(row(stringResource(R.string.stat_matches_won)) { it.matchesWon })
        }
        if (showGames) {
            add(row(stringResource(R.string.stat_games)) { it.games })
            add(row(stringResource(R.string.stat_games_won)) { it.gamesWon })
            add(row(stringResource(R.string.stat_points)) { it.points })
            add(row(stringResource(R.string.stat_gammons)) { it.gammons })
            add(row(stringResource(R.string.stat_backgammons)) { it.backgammons })
        }
        add(row(stringResource(R.string.stat_highest_cube)) { it.highestCube })
        add(row(stringResource(R.string.stat_rolls)) { it.dice.rolls })
        add(row(stringResource(R.string.stat_doubles)) { it.dice.doubles })
        add(row(stringResource(R.string.stat_doubles_not_used)) { it.dice.doublesNotUsed })
        add(row(stringResource(R.string.stat_double_pips)) { it.dice.doublePips })
        add(row(stringResource(R.string.stat_pips_rolled)) { it.dice.pipsRolled })
        add(row(stringResource(R.string.stat_pips_each_roll), each))
        add(row(stringResource(R.string.stat_hits)) { it.dice.hits })
        add(row(stringResource(R.string.stat_turns)) { it.dice.turns })
        addAll(faces)
    }
}

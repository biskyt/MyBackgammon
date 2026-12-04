package com.biskyt.mybackgammon.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.data.BoardOptions
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
import com.biskyt.mybackgammon.ui.theme.Look
import com.biskyt.mybackgammon.ui.theme.accentButtonColors

/**
 * The game's menu: the board options, the stats, and a new match (after a question). [upsideDown] turns it to face the
 * player at the top.
 */
@Composable
fun GameMenu(
    upsideDown: Boolean,
    options: BoardOptions,
    onOptions: (BoardOptions) -> Unit,
    onStats: () -> Unit,
    onNewMatch: () -> Unit,
    onClose: () -> Unit,
) {
    val theme = LocalBoardTheme.current
    var asking by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier
                .upsideDown(upsideDown)
                .widthIn(max = 420.dp)
                .background(theme.panel.start, RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (asking) {
                Text(stringResource(R.string.menu_new_match_question), fontFamily = Fonts.sans, fontSize = 18.sp, color = theme.text)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { asking = false }) { Text(stringResource(R.string.menu_keep_playing)) }
                    Button(
                        onClick = onNewMatch,
                        colors = accentButtonColors()
                    ) {
                        Text(stringResource(R.string.button_new_match))
                    }
                }
            } else {
                BoardChoices(options, onOptions) { Text(it, fontFamily = Fonts.serif, fontSize = 22.sp, color = theme.text) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = onClose) { Text(stringResource(R.string.menu_close)) }
                    TextButton(onClick = onStats) { Text(stringResource(R.string.stats_title)) }
                    Button(onClick = {
                        asking = true
                    }, colors = accentButtonColors()) {
                        Text(stringResource(R.string.button_new_match))
                    }
                }
            }
        }
    }
}

/**
 * A row of chips, one for each of [options], with [selected] on (none when null). The row wraps on a narrow screen.
 * [describe] gives a chip a fuller name for screen readers, when its label alone is not clear.
 */
@Composable
internal fun <T> ChipChoice(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    describe: (@Composable (T) -> String)? = null,
    onPick: (T) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val description = describe?.invoke(option)
            FilterChip(
                selected = option == selected,
                onClick = { onPick(option) },
                label = { Text(label(option)) },
                modifier = if (description != null) Modifier.semantics { contentDescription = description } else Modifier,
            )
        }
    }
}

/**
 * The board options, each as a heading ([heading] draws it) and a row of chips: the look, the way White plays, and
 * who sits at the bottom.
 */
@Composable
fun BoardChoices(options: BoardOptions, onOptions: (BoardOptions) -> Unit, heading: @Composable (String) -> Unit) {
    heading(stringResource(R.string.menu_look))
    ChipChoice(Look.entries, options.look, { option ->
        stringResource(
            when (option) {
                Look.CLASSIC -> R.string.look_classic
                Look.NAVY -> R.string.look_navy
                Look.WOOD -> R.string.look_wood
            },
        )
    }) { onOptions(options.copy(look = it)) }
    heading(stringResource(R.string.direction_title))
    ChipChoice(listOf(false, true), options.whiteClockwise, { option ->
        stringResource(if (option) R.string.direction_clockwise else R.string.direction_anticlockwise)
    }) { onOptions(options.copy(whiteClockwise = it)) }
    heading(stringResource(R.string.seats_title))
    // The chips name the player at the bottom.
    ChipChoice(Side.entries, options.top.other, { side ->
        stringResource(if (side == Side.WHITE) R.string.seat_white else R.string.seat_black)
    }) { onOptions(options.copy(top = it.other)) }
}

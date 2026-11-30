package com.biskyt.mybackgammon.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
import com.biskyt.mybackgammon.ui.theme.Look
import com.biskyt.mybackgammon.ui.theme.accentButtonColors

/**
 * The game's menu: the look, the way White plays, the stats, and a new match (after a question). It faces the player
 * who opened it.
 */
@Composable
fun GameMenu(
    facing: Side,
    look: Look,
    clockwise: Boolean,
    onLook: (Look) -> Unit,
    onClockwise: (Boolean) -> Unit,
    onStats: () -> Unit,
    onNewMatch: () -> Unit,
    onClose: () -> Unit,
) {
    val theme = LocalBoardTheme.current
    var asking by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier
                .rotate(facing.facing)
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
                Text(stringResource(R.string.menu_look), fontFamily = Fonts.serif, fontSize = 24.sp, color = theme.text)
                LookChoice(look, onLook)
                Text(stringResource(R.string.direction_title), fontFamily = Fonts.serif, fontSize = 24.sp, color = theme.text)
                DirectionChoice(clockwise, onClockwise)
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

/** A row of chips, one for each of [options], with [selected] on. */
@Composable
private fun <T> ChipChoice(options: List<T>, selected: T, label: @Composable (T) -> String, onPick: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(selected = option == selected, onClick = { onPick(option) }, label = { Text(label(option)) })
        }
    }
}

/** The two looks, as chips. */
@Composable
fun LookChoice(look: Look, onLook: (Look) -> Unit) = ChipChoice(Look.entries, look, { option ->
    stringResource(if (option == Look.CLASSIC) R.string.look_classic else R.string.look_navy)
}, onLook)

/** Which way White plays: anticlockwise (home at the bottom right) or clockwise (home at the bottom left). */
@Composable
fun DirectionChoice(clockwise: Boolean, onClockwise: (Boolean) -> Unit) = ChipChoice(listOf(false, true), clockwise, { option ->
    stringResource(if (option) R.string.direction_clockwise else R.string.direction_anticlockwise)
}, onClockwise)

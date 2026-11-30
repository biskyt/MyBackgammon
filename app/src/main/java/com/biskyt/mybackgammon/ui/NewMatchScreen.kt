package com.biskyt.mybackgammon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Totals
import com.biskyt.mybackgammon.ui.game.DirectionChoice
import com.biskyt.mybackgammon.ui.game.LookChoice
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
import com.biskyt.mybackgammon.ui.theme.Look
import com.biskyt.mybackgammon.ui.theme.accentButtonColors

/** The match lengths on offer. 0 is unlimited play. */
val MATCH_LENGTHS = listOf(1, 3, 5, 7, 9, 11, 0)

/** The players' names, the match length and the look. [onBack] is null when there is no match to go back to. */
@Composable
fun NewMatchScreen(
    lastWhite: String?,
    lastBlack: String?,
    lastLength: Int,
    look: Look,
    onLook: (Look) -> Unit,
    clockwise: Boolean,
    onClockwise: (Boolean) -> Unit,
    onStart: (white: String, black: String, length: Int) -> Unit,
    onBack: (() -> Unit)?,
) {
    val theme = LocalBoardTheme.current
    val defaultWhite = stringResource(R.string.default_white)
    val defaultBlack = stringResource(R.string.default_black)
    var white by rememberSaveable { mutableStateOf(lastWhite ?: defaultWhite) }
    var black by rememberSaveable { mutableStateOf(lastBlack ?: defaultBlack) }
    var length by rememberSaveable { mutableIntStateOf(lastLength) }
    if (onBack != null) BackHandler(onBack = onBack)
    Box(
        Modifier
            .fillMaxSize()
            .background(theme.screen)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(stringResource(R.string.new_match_title), fontFamily = Fonts.serif, fontSize = 36.sp, color = theme.text)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NameField(stringResource(R.string.name_white), white, { white = it }, Modifier.weight(1f))
                NameField(stringResource(R.string.name_black), black, { black = it }, Modifier.weight(1f))
            }
            Label(stringResource(R.string.match_length))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MATCH_LENGTHS.forEach { n ->
                    FilterChip(
                        selected = n == length,
                        onClick = { length = n },
                        label = { Text(if (n == 0) stringResource(R.string.length_unlimited) else "$n") },
                    )
                }
            }
            Label(stringResource(R.string.menu_look))
            LookChoice(look, onLook)
            Label(stringResource(R.string.direction_title))
            DirectionChoice(clockwise, onClockwise)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                val whiteName = white.trim().ifEmpty { defaultWhite }
                val blackName = black.trim().ifEmpty { defaultBlack }
                // The stats know a player by name, so the two players need two names.
                val sameName = Totals.samePlayer(whiteName, blackName)
                Button(
                    onClick = { onStart(whiteName, blackName, length) },
                    enabled = !sameName,
                    colors = accentButtonColors(),
                ) { Text(stringResource(R.string.start), fontSize = 17.sp) }
                if (sameName) {
                    Text(
                        stringResource(R.string.names_differ),
                        fontFamily = Fonts.sans,
                        fontSize = 15.sp,
                        color = theme.accentText
                    )
                }
                if (onBack != null) TextButton(onClick = onBack) { Text(stringResource(R.string.back_to_game)) }
            }
        }
    }
}

@Composable
private fun NameField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(MAX_NAME)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        modifier = modifier,
    )
}

private const val MAX_NAME = 20

@Composable
private fun Label(text: String) {
    Text(text, fontFamily = Fonts.sans, fontSize = 15.sp, color = LocalBoardTheme.current.muted)
}

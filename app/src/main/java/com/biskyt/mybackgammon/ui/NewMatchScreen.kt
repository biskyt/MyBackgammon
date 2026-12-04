package com.biskyt.mybackgammon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.MatchOptions
import com.biskyt.mybackgammon.core.Totals
import com.biskyt.mybackgammon.data.BoardOptions
import com.biskyt.mybackgammon.ui.game.BoardChoices
import com.biskyt.mybackgammon.ui.game.ChipChoice
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme
import com.biskyt.mybackgammon.ui.theme.accentButtonColors
import com.biskyt.mybackgammon.ui.theme.accentSwitchColors

/** The match lengths in points on offer. 0 is unlimited play. */
val MATCH_LENGTHS = listOf(1, 3, 5, 7, 9, 11, 0)

/** The matches of games on offer: the best of 3 games, and so on. */
val BEST_OF = listOf(3, 5, 7, 9)

/**
 * The players' names, the match (to a number of points, the best of a number of games, or unlimited play with automatic
 * doubles as an option) and the board options. [onBack] is null when there is no match to go back to.
 */
@Composable
fun NewMatchScreen(
    lastWhite: String?,
    lastBlack: String?,
    lastLength: Int,
    lastOptions: MatchOptions,
    options: BoardOptions,
    onOptions: (BoardOptions) -> Unit,
    onStart: (white: String, black: String, length: Int, options: MatchOptions) -> Unit,
    onBack: (() -> Unit)?,
) {
    val theme = LocalBoardTheme.current
    val defaultWhite = stringResource(R.string.default_white)
    val defaultBlack = stringResource(R.string.default_black)
    var white by rememberSaveable { mutableStateOf(lastWhite ?: defaultWhite) }
    var black by rememberSaveable { mutableStateOf(lastBlack ?: defaultBlack) }
    var length by rememberSaveable { mutableIntStateOf(lastLength) }
    var games by rememberSaveable { mutableStateOf(lastOptions.games) }
    var automaticDoubles by rememberSaveable { mutableStateOf(lastOptions.automaticDoubles) }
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
            // One choice in two rows: a match to a number of points (or unlimited), or the best of a number of games.
            // Only the row in use marks its length.
            val unlimited = stringResource(R.string.length_unlimited)
            Label(stringResource(R.string.match_points))
            ChipChoice(MATCH_LENGTHS, length.takeIf { !games }, { if (it == 0) unlimited else "$it" }) {
                length = it
                games = false
            }
            Label(stringResource(R.string.match_games))
            ChipChoice(BEST_OF, length.takeIf { games }, { "$it" }, { stringResource(R.string.best_of_games, it) }) {
                length = it
                games = true
            }
            // Automatic doubles are a rule for unlimited play, so a match to a number of points does not offer them.
            if (length == 0) AutomaticDoubles(automaticDoubles) { automaticDoubles = it }
            BoardChoices(options, onOptions) { Label(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                val whiteName = white.trim().ifEmpty { defaultWhite }
                val blackName = black.trim().ifEmpty { defaultBlack }
                // The stats know a player by name, so the two players need two names.
                val sameName = Totals.samePlayer(whiteName, blackName)
                Button(
                    onClick = { onStart(whiteName, blackName, length, MatchOptions(games, automaticDoubles)) },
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
private fun AutomaticDoubles(on: Boolean, onChange: (Boolean) -> Unit) {
    val theme = LocalBoardTheme.current
    Row(
        Modifier.fillMaxWidth().toggleable(value = on, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.automatic_doubles), fontFamily = Fonts.sans, fontSize = 17.sp, color = theme.text)
            Text(stringResource(R.string.automatic_doubles_detail), fontFamily = Fonts.sans, fontSize = 14.sp, color = theme.muted)
        }
        // The row takes the tap, so the switch itself has no click of its own.
        Switch(checked = on, onCheckedChange = null, colors = accentSwitchColors())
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

package com.biskyt.mybackgammon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.ui.game.GameScreen
import com.biskyt.mybackgammon.ui.theme.BoardTheme
import com.biskyt.mybackgammon.ui.theme.Fonts
import com.biskyt.mybackgammon.ui.theme.LocalBoardTheme

/** Narrower than this and held upright (a folded phone's cover screen), the app asks the player to turn the phone. */
val NARROW = 600.dp

/** The game screen's key in the saved state. */
private const val GAME = "game"

@Composable
fun AppRoot(vm: GameViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val theme = BoardTheme.of(state.options.look)
    val colours = remember(theme) {
        darkColorScheme(primary = theme.accentText, secondaryContainer = theme.accent, onSecondaryContainer = theme.text)
    }
    CompositionLocalProvider(LocalBoardTheme provides theme) {
        MaterialTheme(colorScheme = colours) {
            val window =
                with(LocalDensity.current) { LocalWindowInfo.current.containerSize.let { DpSize(it.width.toDp(), it.height.toDp()) } }
            val match = state.match
            val statsUpsideDown = state.statsUpsideDown
            // Keeps the game screen's saved state (a win banner already shown) while another screen is in front.
            val saved = rememberSaveableStateHolder()
            when {
                window.width < NARROW && window.height > window.width -> TurnPhoneScreen()
                statsUpsideDown != null -> StatsScreen(state.stats, match, statsUpsideDown, vm::clearStats, vm::closeStats)
                state.settingUp || match == null -> NewMatchScreen(
                    lastWhite = vm.lastWhite,
                    lastBlack = vm.lastBlack,
                    lastLength = vm.lastLength,
                    lastAutomaticDoubles = vm.lastAutomaticDoubles,
                    options = state.options,
                    onOptions = vm::setOptions,
                    onStart = vm::newMatch,
                    // A match won before the app opened is not opened again: the only way on is a new match. A match won in this run
                    // (`endedAt`) can still be seen again, after a tap on New match by mistake.
                    onBack = if (match != null && (match.winner == null || state.endedAt != null)) vm::cancelSetUp else null,
                )
                else -> saved.SaveableStateProvider(GAME) { GameScreen(vm, match, state) }
            }
        }
    }
}

/** For a narrow screen held upright: the board needs a wide screen. The match waits as it is. */
@Composable
fun TurnPhoneScreen() {
    val theme = LocalBoardTheme.current
    Column(
        Modifier.fillMaxSize().background(theme.screen).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.turn_phone),
            fontFamily = Fonts.serif,
            fontSize = 28.sp,
            color = theme.text,
            textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.turn_phone_detail),
            fontFamily = Fonts.sans,
            fontSize = 17.sp,
            color = theme.muted,
            textAlign = TextAlign.Center
        )
    }
}

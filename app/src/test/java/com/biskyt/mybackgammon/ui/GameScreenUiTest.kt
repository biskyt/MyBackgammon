package com.biskyt.mybackgammon.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.FixedDice
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.data.MatchStore
import com.biskyt.mybackgammon.data.Settings
import com.biskyt.mybackgammon.ui.game.BOARD_TAG
import com.biskyt.mybackgammon.ui.game.BoardLayout
import com.biskyt.mybackgammon.ui.game.panelTag
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The game screen on the Galaxy Z Fold 6's inner screen, held sideways. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = FOLD_OPEN)
class GameScreenUiTest {
    @get:Rule val compose = createComposeRule()

    private val vm = GameViewModel(
        MatchStore(Files.createTempDirectory("match").toFile()),
        Settings(ApplicationProvider.getApplicationContext()),
        FixedDice(3, 1, 6, 5),
        io = Dispatchers.Unconfined,
    )

    @Test
    fun `a new match shows both players, their pips and the opponent's pips`() {
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("New match").assertIsDisplayed()
        compose.onNodeWithText("Start").performClick()
        compose.waitForIdle()
        // Each panel shows its own pips and the other player's: 167 four times in all.
        assertEquals(4, compose.onAllNodesWithText("167").fetchSemanticsNodes().size)
        compose.onNode(hasText("Your turn · rolled 3 and 1") and hasAnyAncestor(hasTestTag(panelTag(Side.WHITE)))).assertIsDisplayed()
        compose.onNode(hasText("Waiting for White") and hasAnyAncestor(hasTestTag(panelTag(Side.BLACK)))).assertIsDisplayed()
    }

    @Test
    fun `tap a checker, then tap a point, to move it`() {
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("Start").performClick()
        compose.waitForIdle()
        tapPoint(8)
        tapPoint(5)
        tapPoint(6)
        tapPoint(5)
        compose.waitForIdle()
        assertEquals(2, vm.state.value.match!!.game.board.count(Side.WHITE, 5))
        // The turn ended by itself: Black's panel offers the roll.
        compose.onNode(hasText("Roll") and hasAnyAncestor(hasTestTag(panelTag(Side.BLACK)))).performClick()
        compose.waitForIdle()
        assertEquals(listOf(6, 5), (vm.state.value.match!!.game.phase as Phase.Moving).dice)
    }

    @Test
    fun `undo in the middle takes back the last play`() {
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("Start").performClick()
        compose.waitForIdle()
        tapPoint(13)
        tapPoint(9) // both dice in one tap
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Undo").performClick()
        compose.waitForIdle()
        assertEquals(Board.START, vm.state.value.match!!.game.board)
    }

    @Test
    fun `taps follow the board when White plays clockwise`() {
        vm.setWhiteClockwise(true)
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("Start").performClick()
        compose.waitForIdle()
        tapPoint(8)
        tapPoint(5)
        compose.waitForIdle()
        assertEquals(1, vm.state.value.match!!.game.board.count(Side.WHITE, 5))
    }

    /** Taps the middle of [point]'s column on the board. */
    private fun tapPoint(point: Int) {
        compose.onNodeWithTag(BOARD_TAG).performTouchInput {
            val layout = BoardLayout(width.toFloat(), height.toFloat(), vm.state.value.whiteClockwise)
            click(layout.column(point).center.let { Offset(it.x, it.y) })
        }
    }
}

/** The Fold 6's inner screen held sideways (about 2160 by 1856 pixels). */
const val FOLD_OPEN = "w880dp-h760dp-land-xhdpi"

/** The Fold 6's cover screen held sideways (about 2376 by 968 pixels). */
const val COVER_SIDEWAYS = "w850dp-h360dp-land-xhdpi"

/** The Fold 6's cover screen held upright. */
const val COVER_UPRIGHT = "w360dp-h850dp-port-xhdpi"

package com.biskyt.mybackgammon.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.Cube
import com.biskyt.mybackgammon.core.FixedDice
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.data.BoardOptions
import com.biskyt.mybackgammon.data.MatchStore
import com.biskyt.mybackgammon.data.Settings
import com.biskyt.mybackgammon.ui.game.BOARD_TAG
import com.biskyt.mybackgammon.ui.game.BoardLayout
import com.biskyt.mybackgammon.ui.game.panelTag
import com.biskyt.mybackgammon.ui.theme.BoardTheme
import com.biskyt.mybackgammon.ui.theme.Look
import com.biskyt.mybackgammon.ui.theme.rememberBoardTheme
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    private val vm = viewModel(3, 1, 6, 5)

    private fun viewModel(vararg dice: Int) = GameViewModel(
        MatchStore(Files.createTempDirectory("match").toFile()),
        Settings(ApplicationProvider.getApplicationContext()),
        FixedDice(*dice),
        io = Dispatchers.Unconfined,
    )

    @Test
    fun `a new match shows both players, their pips and the opponent's pips`() {
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("New match").assertIsDisplayed()
        start()
        // Each panel shows its own pips and the other player's: 167 four times in all.
        assertEquals(4, compose.onAllNodesWithText("167").fetchSemanticsNodes().size)
        compose.onNode(hasText("Your turn · rolled 3 and 1") and hasAnyAncestor(hasTestTag(panelTag(Side.WHITE)))).assertIsDisplayed()
        compose.onNode(hasText("Waiting for White") and hasAnyAncestor(hasTestTag(panelTag(Side.BLACK)))).assertIsDisplayed()
    }

    @Test
    fun `the score shows the match, and the points that win it`() {
        compose.setContent { AppRoot(vm) }
        start()
        val white = hasAnyAncestor(hasTestTag(panelTag(Side.WHITE)))
        compose.onNode(hasText("MATCH") and white).assertIsDisplayed()
        compose.onNode(hasText("of 5") and white).assertIsDisplayed()
    }

    @Test
    fun `a tap on the pips changes that panel to the men left, and back`() {
        compose.setContent { AppRoot(vm) }
        start()
        val white = hasAnyAncestor(hasTestTag(panelTag(Side.WHITE)))
        val black = hasAnyAncestor(hasTestTag(panelTag(Side.BLACK)))
        compose.onNode(hasText("PIPS LEFT") and white).performClick()
        compose.waitForIdle()
        compose.onNode(hasText("MEN LEFT") and white).assertIsDisplayed()
        compose.onAllNodes(hasText("15") and white).assertCountEquals(2)
        // Only that panel changed.
        compose.onNode(hasText("PIPS LEFT") and black).assertIsDisplayed()
        compose.onNode(hasText("MEN LEFT") and white).performClick()
        compose.waitForIdle()
        compose.onNode(hasText("PIPS LEFT") and white).assertIsDisplayed()
    }

    @Test
    fun `each player rolls their own die to start, and the higher die moves first`() {
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("Start").performScrollTo().performClick()
        compose.waitForIdle()
        val white = hasAnyAncestor(hasTestTag(panelTag(Side.WHITE)))
        val black = hasAnyAncestor(hasTestTag(panelTag(Side.BLACK)))
        // No roll is made for the players.
        assertTrue(vm.state.value.match!!.game.phase is Phase.Opening)
        compose.onNode(hasText("Roll to see who starts") and white).assertIsDisplayed()
        compose.onNode(hasText("Roll to see who starts") and black).assertIsDisplayed()
        compose.onNode(hasText("Roll") and white).performClick()
        compose.waitForIdle()
        compose.onNode(hasText("You rolled 3 · waiting for Black") and white).assertIsDisplayed()
        compose.onNode(hasText("Roll") and white).assertDoesNotExist()
        compose.onNode(hasText("Roll") and black).performClick()
        compose.waitForIdle()
        // White's 3 beats Black's 1: White moves first, with both dice.
        compose.onNode(hasText("Your turn · rolled 3 and 1") and white).assertIsDisplayed()
    }

    @Test
    fun `a best of 3 match counts games, and each panel says so`() {
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithContentDescription("Best of 3 games").performClick()
        start()
        val match = vm.state.value.match!!
        assertTrue(match.games)
        assertEquals(3, match.length)
        for (side in Side.entries) compose.onNode(hasText("best of 3") and hasAnyAncestor(hasTestTag(panelTag(side)))).assertIsDisplayed()
    }

    @Test
    fun `in unlimited play, automatic doubles double the cube on a tie in the opening roll`() {
        val ties = viewModel(4, 4)
        compose.setContent { AppRoot(ties) }
        // A match to a number of points does not offer them.
        compose.onNodeWithText("Automatic doubles").assertDoesNotExist()
        compose.onNodeWithText("Unlimited").performClick()
        compose.onNodeWithText("Automatic doubles").performClick()
        compose.onNodeWithText("Start").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(ties.state.value.match!!.automaticDoubles)
        for (side in Side.entries) compose.onNode(hasText("Roll") and hasAnyAncestor(hasTestTag(panelTag(side)))).performClick()
        compose.waitForIdle()
        assertEquals(Cube(2), ties.state.value.match!!.game.cube)
        val tie = "A tie at 4 · the cube is at 2 · roll again"
        for (side in Side.entries) compose.onNode(hasText(tie) and hasAnyAncestor(hasTestTag(panelTag(side)))).assertIsDisplayed()
    }

    @Test
    fun `tap a checker, then tap a point, to move it`() {
        compose.setContent { AppRoot(vm) }
        start()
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
    fun `each panel shows the lead in pips, and a double is named as a double`() {
        val doubles = viewModel(3, 1, 6, 6)
        compose.setContent { AppRoot(doubles) }
        start()
        // Level at the start: each panel's lead and its score show 0.
        for (side in Side.entries) {
            compose.onAllNodes(hasText("0") and hasAnyAncestor(hasTestTag(panelTag(side)))).assertCountEquals(2)
        }
        tapPoint(8)
        tapPoint(5)
        tapPoint(6)
        tapPoint(5)
        compose.waitForIdle()
        // White has 163 pips left and Black 167: White is 4 ahead, Black 4 behind.
        compose.onNode(hasText("+4") and hasAnyAncestor(hasTestTag(panelTag(Side.WHITE)))).assertIsDisplayed()
        compose.onNode(hasText("\u22124") and hasAnyAncestor(hasTestTag(panelTag(Side.BLACK)))).assertIsDisplayed()
        compose.onNode(hasText("Roll") and hasAnyAncestor(hasTestTag(panelTag(Side.BLACK)))).performClick()
        compose.waitForIdle()
        compose.onNode(hasText("Your turn · rolled double 6") and hasAnyAncestor(hasTestTag(panelTag(Side.BLACK)))).assertIsDisplayed()
    }

    @Test
    fun `undo in the middle takes back the last play`() {
        compose.setContent { AppRoot(vm) }
        start()
        tapPoint(13)
        tapPoint(9) // both dice in one tap
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Undo").performClick()
        compose.waitForIdle()
        assertEquals(Board.START, vm.state.value.match!!.game.board)
    }

    @Test
    fun `taps follow the board when White plays clockwise`() {
        vm.setOptions(BoardOptions(whiteClockwise = true))
        compose.setContent { AppRoot(vm) }
        start()
        tapPoint(8)
        tapPoint(5)
        compose.waitForIdle()
        assertEquals(1, vm.state.value.match!!.game.board.count(Side.WHITE, 5))
    }

    @Test
    fun `with White at the top, the panels change places and taps follow the turned board`() {
        vm.setOptions(BoardOptions(top = Side.WHITE))
        compose.setContent { AppRoot(vm) }
        start()
        val white = compose.onNodeWithTag(panelTag(Side.WHITE)).fetchSemanticsNode().boundsInRoot
        val black = compose.onNodeWithTag(panelTag(Side.BLACK)).fetchSemanticsNode().boundsInRoot
        assertTrue(white.top < black.top)
        tapPoint(8)
        tapPoint(5)
        compose.waitForIdle()
        assertEquals(1, vm.state.value.match!!.game.board.count(Side.WHITE, 5))
    }

    @Test
    fun `the Wood look is chosen on the New match screen and kept`() {
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("Wood").performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(Look.WOOD, vm.state.value.options.look)
        start()
        compose.onNodeWithTag(BOARD_TAG).assertIsDisplayed()
        // A move on the wood board works as on the others.
        tapPoint(8)
        tapPoint(5)
        compose.waitForIdle()
        assertEquals(1, vm.state.value.match!!.game.board.count(Side.WHITE, 5))
        assertEquals(Look.WOOD, viewModel(1).state.value.options.look)
    }

    @Test
    fun `only the Wood look's theme has the wood pictures`() {
        val themes = mutableMapOf<Look, BoardTheme>()
        compose.setContent { Look.entries.forEach { themes[it] = rememberBoardTheme(it) } }
        compose.waitForIdle()
        assertNotNull(themes.getValue(Look.WOOD).skin)
        assertNull(themes.getValue(Look.CLASSIC).skin)
        assertNull(themes.getValue(Look.NAVY).skin)
    }

    /** Starts the match from the New match screen, and makes the opening roll: White, then Black. */
    private fun start() {
        compose.onNodeWithText("Start").performScrollTo().performClick()
        compose.waitForIdle()
        for (side in Side.entries) compose.onNode(hasText("Roll") and hasAnyAncestor(hasTestTag(panelTag(side)))).performClick()
        compose.waitForIdle()
    }

    /** Taps the middle of [point]'s column on the board. */
    private fun tapPoint(point: Int) {
        compose.onNodeWithTag(BOARD_TAG).performTouchInput {
            val options = vm.state.value.options
            val at = BoardLayout(width.toFloat(), height.toFloat(), options.whiteClockwise).column(point).center
            // With White at the top, the board is turned round on the screen.
            click(if (options.top == Side.WHITE) Offset(width - at.x, height - at.y) else at)
        }
    }
}

/** The Fold 6's inner screen held sideways (about 2160 by 1856 pixels). */
const val FOLD_OPEN = "w880dp-h760dp-land-xhdpi"

/** The Fold 6's cover screen held sideways (about 2376 by 968 pixels). */
const val COVER_SIDEWAYS = "w850dp-h360dp-land-xhdpi"

/** The Fold 6's cover screen held upright. */
const val COVER_UPRIGHT = "w360dp-h850dp-port-xhdpi"

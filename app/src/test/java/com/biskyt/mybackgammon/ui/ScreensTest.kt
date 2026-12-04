package com.biskyt.mybackgammon.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.FixedDice
import com.biskyt.mybackgammon.core.Game
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.board
import com.biskyt.mybackgammon.data.BoardOptions
import com.biskyt.mybackgammon.data.MatchStore
import com.biskyt.mybackgammon.data.Settings
import com.biskyt.mybackgammon.ui.game.CELEBRATION_TAG
import com.biskyt.mybackgammon.ui.game.Target
import com.biskyt.mybackgammon.ui.theme.Look
import com.github.takahirom.roborazzi.captureRoboImage
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * The screens on the Galaxy Z Fold 6: open, folded and sideways, and folded and upright. The screenshots go to
 * app/screenshots/ when CI records them, for the owner to look at.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    @get:Rule val compose = createComposeRule()

    private val dir = Files.createTempDirectory("match").toFile()
    private val settings = Settings(ApplicationProvider.getApplicationContext())

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `open, classic`() = shoot("fold-open-classic", BoardOptions())

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `open, navy and turquoise`() = shoot("fold-open-navy", BoardOptions(look = Look.NAVY))

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `open, wood`() = shoot("fold-open-wood", BoardOptions(look = Look.WOOD))

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `open, White plays clockwise`() = shoot("fold-open-clockwise", BoardOptions(whiteClockwise = true))

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `open, White at the top`() = shoot("fold-open-white-top", BoardOptions(top = Side.WHITE))

    @Test
    @Config(qualifiers = COVER_SIDEWAYS)
    fun `folded and sideways`() = shoot("cover-sideways-classic", BoardOptions())

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `the win banner`() {
        settings.options = BoardOptions()
        val end = board(white = mapOf(1 to 1), black = mapOf(20 to 15), whiteOff = 14)
        val game = Game(end, Side.WHITE, Phase.Moving(listOf(2, 1), end))
        MatchStore(dir).save(MatchState("Toby", "Sam", 5, game))
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(), io = Dispatchers.Unconfined)
        vm.tap(Target.Point(1))
        vm.tap(Target.Off)
        // Part of the way through the gammon's confetti.
        compose.mainClock.autoAdvance = false
        compose.setContent { AppRoot(vm) }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("Toby wins a gammon!").assertIsDisplayed()
        compose.onRoot().captureRoboImage("screenshots/win.png")
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `the no-move banner shows once the dice stop`() {
        settings.options = BoardOptions()
        // White is on the bar, and Black holds all of White's entry points.
        val closed = board(white = mapOf(6 to 14), black = (19..24).associateWith { 2 } + (12 to 3), whiteBar = 1)
        MatchStore(dir).save(MatchState("Toby", "Sam", 5, Game(closed, Side.WHITE, Phase.ToRoll)))
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(5, 3), io = Dispatchers.Unconfined)
        vm.act(Action.ROLL)
        compose.mainClock.autoAdvance = false
        compose.setContent { AppRoot(vm) }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("No moves available").assertDoesNotExist()
        // The dice stop at 1.1 s: the banner shows, until the turn passes 2.2 s later (the view model's own timer).
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("No moves available").assertIsDisplayed()
        compose.onNodeWithText("Rolled 5 and 3 · the turn passes").assertIsDisplayed()
        compose.onRoot().captureRoboImage("screenshots/no-move.png")
        assertEquals(Side.WHITE, vm.state.value.match!!.game.turn)
        ShadowLooper.idleMainLooper(4, TimeUnit.SECONDS)
        compose.mainClock.advanceTimeBy(100)
        assertEquals(Side.BLACK, vm.state.value.match!!.game.turn)
        compose.onNodeWithText("No moves available").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `no more moves after a move shows a banner, then the turn passes`() {
        settings.options = BoardOptions()
        // White's 6 takes the last checker from 13 to 7. The 5 from 7 lands on 2, which Black holds.
        val end = board(white = mapOf(13 to 1), black = mapOf(2 to 2, 20 to 13), whiteOff = 14)
        MatchStore(dir).save(MatchState("Toby", "Sam", 5, Game(end, Side.WHITE, Phase.ToRoll)))
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(5, 6), io = Dispatchers.Unconfined)
        vm.act(Action.ROLL)
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS) // the dice stop
        vm.tap(Target.Point(13))
        vm.tap(Target.Point(7))
        assertEquals(Side.WHITE, vm.state.value.match!!.game.turn)
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("No more moves available").assertIsDisplayed()
        ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS)
        compose.waitForIdle()
        assertEquals(Side.BLACK, vm.state.value.match!!.game.turn)
        compose.onNodeWithText("No more moves available").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `the opening roll`() {
        settings.options = BoardOptions()
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(5), io = Dispatchers.Unconfined)
        vm.newMatch("Toby", "Sam", 5)
        vm.act(Action.ROLL, Side.BLACK)
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("You rolled 5 · waiting for Toby").assertIsDisplayed()
        compose.onRoot().captureRoboImage("screenshots/opening.png")
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `a double shows a banner to the other player until they answer`() {
        settings.options = BoardOptions()
        MatchStore(dir).save(MatchState("Toby", "Sam", 5, Game(Board.START, Side.BLACK, Phase.ToRoll)))
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(), io = Dispatchers.Unconfined)
        vm.act(Action.DOUBLE, Side.BLACK)
        // The banner and the Take button pulse without end: the clock moves only when the test moves it.
        compose.mainClock.autoAdvance = false
        compose.setContent { AppRoot(vm) }
        compose.mainClock.advanceTimeBy(100)
        // In Toby's panel, and on the banner.
        compose.onAllNodesWithText("Sam doubles to 2").assertCountEquals(2)
        compose.onNodeWithText("Take or drop?").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1_500)
        compose.onRoot().captureRoboImage("screenshots/double.png")
        vm.act(Action.TAKE, Side.WHITE)
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Take or drop?").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `a backgammon is celebrated with confetti and fireworks`() {
        settings.options = BoardOptions()
        // Black has a checker in White's home: White's last bear-off wins a backgammon.
        val end = board(white = mapOf(1 to 1), black = mapOf(3 to 1, 20 to 14), whiteOff = 14)
        val game = Game(end, Side.WHITE, Phase.Moving(listOf(2, 1), end))
        MatchStore(dir).save(MatchState("Toby", "Sam", 5, game))
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(), io = Dispatchers.Unconfined)
        vm.tap(Target.Point(1))
        vm.tap(Target.Off)
        compose.mainClock.autoAdvance = false
        compose.setContent { AppRoot(vm) }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("Toby wins a backgammon!").assertIsDisplayed()
        compose.onNodeWithTag(CELEBRATION_TAG).assertExists()
        compose.onRoot().captureRoboImage("screenshots/backgammon.png")
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `a match won with a single game is celebrated`() {
        settings.options = BoardOptions()
        // A match to 1 point: Black has borne off one checker, so White's last bear-off is a single win.
        val end = board(white = mapOf(1 to 1), black = mapOf(20 to 14), whiteOff = 14, blackOff = 1)
        MatchStore(dir).save(MatchState("Toby", "Sam", 1, Game(end, Side.WHITE, Phase.Moving(listOf(2, 1), end))))
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(), io = Dispatchers.Unconfined)
        vm.tap(Target.Point(1))
        vm.tap(Target.Off)
        compose.mainClock.autoAdvance = false
        compose.setContent { AppRoot(vm) }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithText("Toby wins the match!").assertIsDisplayed()
        compose.onNodeWithTag(CELEBRATION_TAG).assertExists()
        compose.onRoot().captureRoboImage("screenshots/match.png")
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `a match won in this run keeps Back on the New match screen`() {
        settings.options = BoardOptions()
        val end = board(white = mapOf(1 to 1), black = mapOf(20 to 14), whiteOff = 14, blackOff = 1)
        MatchStore(dir).save(MatchState("Toby", "Sam", 1, Game(end, Side.WHITE, Phase.Moving(listOf(2, 1), end))))
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(), io = Dispatchers.Unconfined)
        vm.tap(Target.Point(1))
        vm.tap(Target.Off)
        // Won in this run: New match by mistake can go back to it.
        vm.showSetUp()
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("Back to the game").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `opened on a won match, the New match screen has no Back`() {
        settings.options = BoardOptions()
        val end = board(white = mapOf(1 to 1), black = mapOf(20 to 14), whiteOff = 14, blackOff = 1)
        MatchStore(dir).save(MatchState("Toby", "Sam", 1, Game(end, Side.WHITE, Phase.Moving(listOf(2, 1), end))))
        GameViewModel(MatchStore(dir), settings, FixedDice(), io = Dispatchers.Unconfined).run {
            tap(Target.Point(1))
            tap(Target.Off)
            saveNow()
        }
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(), io = Dispatchers.Unconfined)
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("New match").assertIsDisplayed()
        compose.onNodeWithText("Back to the game").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = COVER_UPRIGHT)
    fun `folded and upright asks to turn the phone`() {
        compose.setContent { AppRoot(vm(BoardOptions())) }
        compose.onNodeWithText("Turn your phone sideways").assertIsDisplayed()
        compose.onRoot().captureRoboImage("screenshots/cover-upright.png")
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `the new match screen`() {
        settings.options = BoardOptions()
        val vm = GameViewModel(MatchStore(dir), settings, { 1 }, io = Dispatchers.Unconfined)
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("Best of (games)").assertIsDisplayed()
        compose.onRoot().captureRoboImage("screenshots/new-match.png")
        compose.onNodeWithText("Unlimited").performClick()
        compose.onNodeWithText("Automatic doubles").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/new-match-unlimited.png")
        compose.onNodeWithContentDescription("Best of 5 games").performClick()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/new-match-best-of.png")
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `the stats of a match`() {
        settings.options = BoardOptions()
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(3, 1), io = Dispatchers.Unconfined)
        vm.newMatch("Toby", "Sam", 5)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        vm.act(Action.DOUBLE)
        vm.act(Action.DROP)
        vm.showStats(upsideDown = false)
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("Games won").assertIsDisplayed()
        compose.onRoot().captureRoboImage("screenshots/stats.png")
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `the stats of the game in play`() {
        settings.options = BoardOptions()
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(3, 1, 6, 6), io = Dispatchers.Unconfined)
        vm.newMatch("Toby", "Sam", 5)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        vm.act(Action.ROLL)
        vm.showStats(upsideDown = false)
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("This game").performClick()
        compose.waitForIdle()
        // The game has no result yet: its cube and dice only, with Sam's double 6.
        compose.onNodeWithText("Games won").assertDoesNotExist()
        compose.onNodeWithText("Doubles rolled").assertIsDisplayed()
        compose.onAllNodesWithText("24").assertCountEquals(2) // Sam's pips from doubles and pips rolled
        compose.onRoot().captureRoboImage("screenshots/stats-game.png")
    }

    /** The design's position: Toby (White) to move with 5 and 3, the checker on 13 picked up, Sam's checker on the bar. */
    private fun shoot(name: String, options: BoardOptions) {
        val vm = vm(options)
        vm.tap(Target.Point(13))
        compose.setContent { AppRoot(vm) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    private fun vm(options: BoardOptions): GameViewModel {
        settings.options = options
        val board = board(
            white = mapOf(4 to 2, 5 to 2, 6 to 4, 8 to 3, 13 to 3, 20 to 1),
            black = mapOf(19 to 4, 17 to 3, 12 to 4, 21 to 2, 1 to 1),
            blackBar = 1,
        )
        val game = Game(board, Side.WHITE, Phase.Moving(listOf(5, 3), board))
        MatchStore(dir).save(MatchState("Toby", "Sam", 5, game))
        return GameViewModel(MatchStore(dir), settings, { 1 }, io = Dispatchers.Unconfined)
    }
}

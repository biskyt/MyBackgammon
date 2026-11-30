package com.biskyt.mybackgammon.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.FixedDice
import com.biskyt.mybackgammon.core.Game
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.board
import com.biskyt.mybackgammon.data.MatchStore
import com.biskyt.mybackgammon.data.Settings
import com.biskyt.mybackgammon.ui.game.Target
import com.biskyt.mybackgammon.ui.theme.Look
import com.github.takahirom.roborazzi.captureRoboImage
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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
    fun `open, classic`() = shoot("fold-open-classic", Look.CLASSIC)

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `open, navy and turquoise`() = shoot("fold-open-navy", Look.NAVY)

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `open, White plays clockwise`() {
        settings.whiteClockwise = true
        shoot("fold-open-clockwise", Look.CLASSIC)
    }

    @Test
    @Config(qualifiers = COVER_SIDEWAYS)
    fun `folded and sideways`() = shoot("cover-sideways-classic", Look.CLASSIC)

    @Test
    @Config(qualifiers = COVER_UPRIGHT)
    fun `folded and upright asks to turn the phone`() {
        compose.setContent { AppRoot(vm(Look.CLASSIC)) }
        compose.onNodeWithText("Turn your phone sideways").assertIsDisplayed()
        compose.onRoot().captureRoboImage("screenshots/cover-upright.png")
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `the new match screen`() {
        settings.look = Look.CLASSIC
        val vm = GameViewModel(MatchStore(dir), settings, { 1 }, io = Dispatchers.Unconfined)
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("Match length").assertIsDisplayed()
        compose.onRoot().captureRoboImage("screenshots/new-match.png")
    }

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `the stats of a match`() {
        settings.look = Look.CLASSIC
        val vm = GameViewModel(MatchStore(dir), settings, FixedDice(3, 1), io = Dispatchers.Unconfined)
        vm.newMatch("Toby", "Sam", 5)
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        vm.act(Action.DOUBLE)
        vm.act(Action.DROP)
        vm.showStats(Side.WHITE)
        compose.setContent { AppRoot(vm) }
        compose.onNodeWithText("Games won").assertIsDisplayed()
        compose.onRoot().captureRoboImage("screenshots/stats.png")
    }

    /** The design's position: Toby (White) to move with 5 and 3, the checker on 13 picked up, Sam's checker on the bar. */
    private fun shoot(name: String, look: Look) {
        val vm = vm(look)
        vm.tap(Target.Point(13))
        compose.setContent { AppRoot(vm) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    private fun vm(look: Look): GameViewModel {
        settings.look = look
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

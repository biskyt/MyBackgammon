package com.biskyt.mybackgammon.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.biskyt.mybackgammon.R
import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.DiceRoller
import com.biskyt.mybackgammon.core.FixedDice
import com.biskyt.mybackgammon.core.Game
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Matches
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Rules
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.StatsBook
import com.biskyt.mybackgammon.core.board
import com.biskyt.mybackgammon.core.opened
import com.biskyt.mybackgammon.data.BoardOptions
import com.biskyt.mybackgammon.data.MatchStore
import com.biskyt.mybackgammon.data.Settings
import com.biskyt.mybackgammon.ui.game.Target
import com.biskyt.mybackgammon.ui.theme.Look
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.random.Random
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
 * The raw pictures for the Google Play listing: screenshots open and folded, and the frames of the gameplay video.
 * They go to app/build/store/raw/. `store/make-assets.py` adds the captions and makes the listing's files.
 * Run only with `-PstoreAssets` (see store/README.md).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreAssetsTest {
    @get:Rule val compose = createComposeRule()

    private val settings = Settings(ApplicationProvider.getApplicationContext())
    private val raw = File("build/store/raw")

    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `open screens`() = screens("open")

    @Test
    @Config(qualifiers = COVER_SIDEWAYS)
    fun `folded screens`() = screens("folded", newMatch = false)

    /** The launcher icon, 512 px square, for the listing. */
    @Test
    @Config(qualifiers = "w256dp-h256dp-xhdpi")
    fun icon() {
        compose.setContent {
            Box(Modifier.fillMaxSize().background(colorResource(R.color.icon_background))) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
            }
        }
        save(File(raw, "icon.png"))
    }

    /** The same set of screens at each size. On the folded screen, New match needs a scroll: [newMatch] leaves it out. */
    private fun screens(size: String, newMatch: Boolean = true) {
        File(raw, size).deleteRecursively()
        var vm by mutableStateOf(midGame(BoardOptions()))
        compose.mainClock.autoAdvance = false
        compose.setContent { key(vm) { AppRoot(vm) } }
        fun shot(name: String, ms: Long = 1_500) {
            // As in the video: the time goes on both clocks, so the view model's timers run too.
            compose.mainClock.advanceTimeBy(ms)
            ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS)
            save(File(raw, "$size/$name.png"))
        }
        shot("1-classic")
        vm = midGame(BoardOptions(look = Look.WOOD))
        shot("2-wood")
        vm = midGame(BoardOptions(look = Look.NAVY))
        shot("3-navy")
        vm = doubled(BoardOptions(look = Look.WOOD))
        shot("4-double")
        vm = gammon(BoardOptions())
        shot("5-gammon")
        vm = opening(BoardOptions(look = Look.NAVY))
        shot("6-opening")
        // Last, the screens with no animation: with the clock held, the capture kept the game screen drawn before them.
        // From here, the clock runs by itself.
        compose.mainClock.autoAdvance = true
        vm = played(BoardOptions()).also { it.showStats(upsideDown = false) }
        compose.waitForIdle()
        shot("7-stats")
        if (newMatch) {
            vm = GameViewModel(MatchStore(fresh()), settings, { 1 }, io = Dispatchers.Unconfined)
            compose.waitForIdle()
            shot("8-new-match")
        }
    }

    /**
     * The gameplay video's frames, 30 a second, open: the opening roll, moves, two hits, a double, the cube, each look,
     * a gammon and the stats. `captions.txt` gives the first frame of each caption.
     */
    @Test
    @Config(qualifiers = FOLD_OPEN)
    fun `video frames`() {
        settings.options = BoardOptions()
        val first = GameViewModel(MatchStore(fresh()), settings, FixedDice(3, 5, 4, 6, 2, 2, 5, 2, 6, 3), io = Dispatchers.Unconfined)
        first.newMatch("Toby", "Sam", 5)
        val video = Video(File(raw, "video"), first)
        compose.mainClock.autoAdvance = false
        compose.setContent { key(video.vm) { AppRoot(video.vm) } }
        with(video) {
            openingAndMoves()
            hitsAndCube()
            looks()
            gammonAndStats()
            finish()
        }
    }

    /** The video in making: the view model on screen, the frames saved to [out] and the captions. */
    private inner class Video(private val out: File, first: GameViewModel) {
        var vm by mutableStateOf(first)
        private val captions = StringBuilder()
        private var frame = 0

        init {
            out.deleteRecursively()
            out.mkdirs()
        }

        fun caption(text: String) = captions.append("$frame\t$text\n")

        /** [ms] of frames. Each frame's time goes on both clocks: Compose's (the drawing) and the main looper's (the view model's timers). */
        fun hold(ms: Int) = repeat(ms * FPS / 1_000) {
            val step = ((frame + 1) * 1_000L / FPS) - (frame * 1_000L / FPS)
            compose.mainClock.advanceTimeBy(step)
            ShadowLooper.idleMainLooper(step, TimeUnit.MILLISECONDS)
            save(File(out, "f%05d.png".format(frame)))
            frame++
        }

        /** A tap on [from], then on [to], then [ms] to watch the move. */
        fun play(from: Target, to: Target, ms: Int = 1_500) {
            vm.tap(from)
            hold(250)
            vm.tap(to)
            hold(ms)
        }

        fun play(from: Int, to: Int, ms: Int = 1_500) = play(Target.Point(from), Target.Point(to), ms)

        fun act(action: Action, side: Side, ms: Int) {
            vm.act(action, side)
            hold(ms)
        }

        fun assertTurn(side: Side) = assertEquals(side, vm.state.value.match!!.game.turn)

        fun finish() = File(out, "captions.txt").writeText(captions.toString())
    }

    /** The opening roll, and the first moves of each player. */
    private fun Video.openingAndMoves() {
        caption("Two players, one device")
        hold(1_200)
        act(Action.ROLL, Side.BLACK, 1_400)
        act(Action.ROLL, Side.WHITE, 2_000)
        caption("Tap a checker, then tap where it goes")
        play(8, 3)
        play(6, 3)
        assertTurn(Side.BLACK)
        caption("Each player's side faces them")
        act(Action.ROLL, Side.BLACK, 1_800)
        play(1, 11, 1_800)
        assertTurn(Side.WHITE)
    }

    /** Toby's double 2 hits Sam's checker. Sam doubles, and Toby takes. */
    private fun Video.hitsAndCube() {
        caption("Hits land with a stomp")
        act(Action.ROLL, Side.WHITE, 2_400)
        play(13, 11, 2_000)
        caption("A double gives four moves")
        play(13, 11, 1_000)
        play(6, 4, 1_000)
        play(6, 4, 1_400)
        assertTurn(Side.BLACK)
        caption("Full match rules, with the doubling cube")
        act(Action.DOUBLE, Side.BLACK, 3_000)
        act(Action.TAKE, Side.WHITE, 1_000)
    }

    /** A turn on the Navy board, then one on the Wood board, with another hit. */
    private fun Video.looks() {
        caption("Three boards: Classic, Navy and turquoise, Wood")
        vm.setOptions(BoardOptions(look = Look.NAVY))
        hold(600)
        act(Action.ROLL, Side.BLACK, 1_800)
        vm.tap(Target.Point(5)) // enters from the bar with the 5
        hold(1_400)
        play(12, 14, 1_600)
        assertTurn(Side.WHITE)
        vm.setOptions(BoardOptions(look = Look.WOOD))
        hold(600)
        act(Action.ROLL, Side.WHITE, 1_800)
        play(13, 7, 1_600)
        play(8, 5, 2_000)
        assertTurn(Side.BLACK)
    }

    private fun Video.gammonAndStats() {
        caption("Gammons and backgammons are celebrated")
        vm = gammon(BoardOptions(look = Look.WOOD), bearOff = false)
        hold(1_000)
        play(Target.Point(1), Target.Off, 4_500)
        caption("Stats for each match and each pair of players")
        vm = played(BoardOptions()).also { it.showStats(upsideDown = false) }
        hold(3_500)
    }

    /** The listing's main position: Toby (White) to move with 5 and 3, the checker on 13 picked up, and Sam's checker on the bar. */
    private fun midGame(options: BoardOptions): GameViewModel {
        val board = board(
            white = mapOf(4 to 2, 5 to 2, 6 to 4, 8 to 3, 13 to 3, 20 to 1),
            black = mapOf(19 to 4, 17 to 3, 12 to 4, 21 to 2, 1 to 1),
            blackBar = 1,
        )
        return start(options, MatchState("Toby", "Sam", 5, Game(board, Side.WHITE, Phase.Moving(listOf(5, 3), board)))).also {
            it.tap(Target.Point(13))
        }
    }

    /** Sam has doubled: Toby must take or drop. */
    private fun doubled(options: BoardOptions): GameViewModel =
        start(options, MatchState("Toby", "Sam", 5, Game(Board.START, Side.BLACK, Phase.ToRoll))).also {
            it.act(Action.DOUBLE, Side.BLACK)
        }

    /** Toby's last checker to bear off wins a gammon: borne off already when [bearOff]. */
    private fun gammon(options: BoardOptions, bearOff: Boolean = true): GameViewModel {
        val end = board(white = mapOf(1 to 1), black = mapOf(20 to 6, 22 to 5, 23 to 4), whiteOff = 14)
        val vm = start(options, MatchState("Toby", "Sam", 5, Game(end, Side.WHITE, Phase.Moving(listOf(2, 1), end))))
        if (bearOff) {
            vm.tap(Target.Point(1))
            vm.tap(Target.Off)
        }
        return vm
    }

    /** The opening roll: Sam has rolled, Toby has not yet. */
    private fun opening(options: BoardOptions): GameViewModel {
        settings.options = options
        return GameViewModel(MatchStore(fresh()), settings, FixedDice(5), io = Dispatchers.Unconfined).also {
            it.newMatch("Toby", "Sam", 5)
            it.act(Action.ROLL, Side.BLACK)
        }
    }

    /**
     * The stats of a few whole matches, played with random dice and random legal plays, and the last match in play.
     * Sam doubles now and then, and Toby takes.
     */
    private fun played(options: BoardOptions): GameViewModel {
        settings.options = options
        val random = Random(7)
        val dice = DiceRoller { random.nextInt(6) + 1 }
        var book = StatsBook()
        repeat(3) { n ->
            var match = Matches.start("Toby", "Sam", 5, id = n + 1L)
            while (match.winner == null) match = step(match, dice, random)
            book = book.record(match)
        }
        // The match in play: two games, and part of its third (the Stats screen opens on this match).
        var match = Matches.start("Toby", "Sam", 7, id = 4)
        while (match.winner == null && (match.history.size < 2 || match.game.phase is Phase.Over)) match = step(match, dice, random)
        repeat(12) { match = step(match, dice, random) }
        val store = MatchStore(fresh())
        store.save(match)
        store.saveStats(book.record(match))
        return GameViewModel(store, settings, dice, io = Dispatchers.Unconfined)
    }

    /** One step of [match]: a roll, a double and its take, a whole play, or the next game. */
    private fun step(match: MatchState, dice: DiceRoller, random: Random): MatchState {
        val game = match.game
        return when (val phase = game.phase) {
            is Phase.Opening -> match.opened(dice)
            // A whole play is made at once: one that could not use every die ends the turn at the next step.
            is Phase.Moving -> if (Matches.canEndTurn(match)) {
                Matches.endTurn(match)
            } else {
                val plays = Rules.legalPlays(game.board, game.turn, phase.dice)
                Matches.play(match, plays[random.nextInt(plays.size)])
            }
            // A match that ends early (a doubled gammon) stays as it is.
            is Phase.Over -> if (match.winner == null) Matches.nextGame(match) else match
            else -> {
                val (side, open) = Side.entries.firstNotNullOf { side ->
                    Matches.actions(match, side).takeIf { it.isNotEmpty() }?.let { side to it }
                }
                val action = when {
                    Action.TAKE in open -> Action.TAKE
                    Action.DOUBLE in open && side == Side.BLACK && random.nextInt(8) == 0 -> Action.DOUBLE
                    else -> Action.ROLL
                }
                Matches.perform(match, action, side, dice)
            }
        }
    }

    private fun start(options: BoardOptions, match: MatchState): GameViewModel {
        settings.options = options
        val store = MatchStore(fresh())
        store.save(match)
        return GameViewModel(store, settings, { 1 }, io = Dispatchers.Unconfined)
    }

    private fun fresh(): File = Files.createTempDirectory("match").toFile()

    private fun save(file: File) {
        compose.onRoot().captureRoboImage(file.path)
    }

    private companion object {
        const val FPS = 30
    }
}

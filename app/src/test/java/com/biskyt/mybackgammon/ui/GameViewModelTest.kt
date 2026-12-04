package com.biskyt.mybackgammon.ui

import androidx.test.core.app.ApplicationProvider
import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.Cube
import com.biskyt.mybackgammon.core.FixedDice
import com.biskyt.mybackgammon.core.Game
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Matches
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.board
import com.biskyt.mybackgammon.core.mv
import com.biskyt.mybackgammon.core.opened
import com.biskyt.mybackgammon.data.MatchStore
import com.biskyt.mybackgammon.data.Settings
import com.biskyt.mybackgammon.ui.game.Target
import com.biskyt.mybackgammon.ui.game.rollMs
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class GameViewModelTest {
    private val dir: File = Files.createTempDirectory("match").toFile()

    private fun vm(vararg faces: Int) = GameViewModel(
        MatchStore(dir),
        Settings(ApplicationProvider.getApplicationContext()),
        FixedDice(*faces),
        io = Dispatchers.Unconfined,
    )

    @Test
    fun `a new match starts with the opening roll`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        val match = vm.state.value.match!!
        assertEquals("Ann", match.white)
        assertEquals(Side.WHITE, match.game.turn)
        assertEquals(false, vm.state.value.settingUp)
    }

    @Test
    fun `tap a checker, then tap where it goes`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        assertEquals(Target.Point(8), vm.state.value.picked)
        vm.tap(Target.Point(5))
        assertNull(vm.state.value.picked)
        assertEquals(1, vm.state.value.match!!.game.board.count(Side.WHITE, 5))
    }

    @Test
    fun `a tap where the checker cannot go puts it down and moves nothing`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(2)) // 6 pips: no die
        assertEquals(Board.START, vm.state.value.match!!.game.board)
        assertNull(vm.state.value.picked)
    }

    @Test
    fun `with a checker on the bar, a tap where it can enter moves it there`() {
        val start = board(white = mapOf(6 to 14), whiteBar = 1, black = mapOf(19 to 15))
        MatchStore(dir).save(MatchState("Ann", "Bob", 5, Game(start, Side.WHITE, Phase.Moving(listOf(3, 1), start))))
        val vm = vm()
        // 5 pips in: no die. Nothing moves.
        vm.tap(Target.Point(20))
        assertEquals(1, vm.state.value.match!!.game.board.bar(Side.WHITE))
        // 3 pips in: the checker on the bar enters, with no tap on the bar first.
        vm.tap(Target.Point(22))
        assertEquals(0, vm.state.value.match!!.game.board.bar(Side.WHITE))
        assertEquals(1, vm.state.value.match!!.game.board.count(Side.WHITE, 22))
    }

    @Test
    fun `a tap on a checker that cannot move does not pick it up`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.tap(Target.Point(12)) // Black's checkers
        assertNull(vm.state.value.picked)
    }

    @Test
    fun `a drag moves the checker, and a drop elsewhere puts it back`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.dragStart(Target.Point(13))
        vm.endDrag(Target.Point(3))
        assertEquals(Board.START, vm.state.value.match!!.game.board)
        assertNull(vm.state.value.picked)
        vm.dragStart(Target.Point(6))
        vm.endDrag(Target.Point(5))
        assertEquals(1, vm.state.value.match!!.game.board.count(Side.WHITE, 5))
    }

    @Test
    fun `double and take`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        vm.act(Action.DOUBLE)
        assertEquals(Phase.DoubleOffered, vm.state.value.match!!.game.phase)
        vm.act(Action.TAKE)
        assertEquals(Cube(2, Side.WHITE), vm.state.value.match!!.game.cube)
        vm.act(Action.TAKE, Side.WHITE) // pressed twice: ignored
        assertEquals(Cube(2, Side.WHITE), vm.state.value.match!!.game.cube)
    }

    @Test
    fun `the match is saved and comes back`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 7)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        val again = vm()
        assertEquals(vm.state.value.match, again.state.value.match)
        assertEquals(false, again.state.value.settingUp)
        assertEquals("Ann", again.lastWhite)
        assertEquals(7, again.lastLength)
    }

    @Test
    fun `a finished game goes into the stats, which are kept and can be cleared`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        vm.act(Action.DOUBLE)
        vm.act(Action.DROP)
        assertEquals(1, vm.state.value.stats.matches.single().games.size)
        vm.saveNow()
        assertEquals(vm.state.value.stats, vm().state.value.stats)
        vm.clearStats()
        assertEquals(emptyList<Any>(), vm.state.value.stats.matches)
        vm.saveNow()
        assertEquals(emptyList<Any>(), vm().state.value.stats.matches)
    }

    @Test
    fun `a game that ends here notes when, and the app never opens on a finished game`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        assertNull(vm.state.value.endedAt)
        vm.act(Action.DOUBLE)
        vm.act(Action.DROP)
        // The game ended in this run: its celebration plays.
        assertTrue(vm.state.value.match!!.game.phase is Phase.Over)
        assertNotNull(vm.state.value.endedAt)
        vm.saveNow()
        // Opened again, the next game starts with its opening roll, and nothing is celebrated again.
        val again = vm()
        assertTrue(again.state.value.match!!.game.phase is Phase.Opening)
        assertEquals(2, again.state.value.match!!.gameNumber)
        assertNull(again.state.value.endedAt)
        assertFalse(again.state.value.settingUp)
    }

    @Test
    fun `opened after the last game of a match, the app shows the New match screen`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 1)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        vm.act(Action.DOUBLE)
        vm.act(Action.DROP)
        assertNotNull(vm.state.value.match!!.winner)
        vm.saveNow()
        val again = vm()
        assertTrue(again.state.value.settingUp)
        assertNull(again.state.value.endedAt)
    }

    @Test
    fun `the stats open facing the player who asked`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.showStats(upsideDown = true)
        assertEquals(true, vm.state.value.statsUpsideDown)
        vm.closeStats()
        assertNull(vm.state.value.statsUpsideDown)
    }

    @Test
    fun `undo takes back plays, also into the previous player's turn, until the next roll`() {
        val vm = vm(3, 1, 6, 5)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        assertEquals(Side.BLACK, vm.state.value.match!!.game.turn) // the turn ended by itself
        vm.undo()
        assertEquals(Side.WHITE, vm.state.value.match!!.game.turn) // back in White's turn
        assertEquals(1, vm.state.value.match!!.game.board.count(Side.WHITE, 5))
        vm.undo()
        assertEquals(Board.START, vm.state.value.match!!.game.board)
        vm.undo() // nothing more to take back
        assertEquals(Board.START, vm.state.value.match!!.game.board)
        vm.tap(Target.Point(13))
        vm.tap(Target.Point(9)) // both dice in one tap
        assertEquals(Side.BLACK, vm.state.value.match!!.game.turn)
        vm.act(Action.ROLL)
        assertEquals(emptyList<Any>(), vm.state.value.undo) // a roll cannot be taken back
    }

    @Test
    fun `with no legal move the turn passes once the dice stop and the banner has shown`() {
        // Black is on the bar, and needs point 6 to enter with a 6. White holds point 6.
        val start = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        val board = board(white = mapOf(6 to 2, 13 to 13), black = mapOf(1 to 14), blackBar = 1)
        MatchStore(dir).save(start.copy(game = start.game.copy(board = board, turn = Side.BLACK, phase = Phase.ToRoll)))
        val vm = vm(6, 6)
        vm.act(Action.ROLL)
        assertEquals(Side.BLACK, vm.state.value.match!!.game.turn)
        // The dice roll and split (a double), then the "No moves" banner shows.
        ShadowLooper.idleMainLooper(rollMs(double = true) + 2_100L, TimeUnit.MILLISECONDS)
        assertEquals(Side.BLACK, vm.state.value.match!!.game.turn)
        ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
        assertEquals(Side.WHITE, vm.state.value.match!!.game.turn)
        assertEquals(Phase.ToRoll, vm.state.value.match!!.game.phase)
    }

    @Test
    fun `a turn with no more moves waits, passes, and Undo still takes back the move`() {
        // White's 6 takes the last checker from 13 to 7. The 5 from 7 lands on 2, which Black holds.
        val end = board(white = mapOf(13 to 1), black = mapOf(2 to 2, 20 to 13), whiteOff = 14)
        val start = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        MatchStore(dir).save(start.copy(game = start.game.copy(board = end, turn = Side.WHITE, phase = Phase.ToRoll)))
        val vm = vm(5, 6)
        vm.act(Action.ROLL)
        vm.tap(Target.Point(13))
        vm.tap(Target.Point(7))
        assertEquals(Side.WHITE, vm.state.value.match!!.game.turn) // the turn waits
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
        assertEquals(Side.BLACK, vm.state.value.match!!.game.turn)
        vm.undo()
        assertEquals(1, vm.state.value.match!!.game.board.count(Side.WHITE, 13))
    }

    @Test
    fun `each opening die notes when it was rolled, until the first turn starts`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        assertTrue(vm.state.value.match!!.game.phase is Phase.Opening)
        assertNull(vm.state.value.rolledAt) // nothing rolled by itself
        vm.act(Action.ROLL, Side.BLACK)
        assertEquals(setOf(Side.BLACK), vm.state.value.opening!!.rolledAt.keys)
        // A second roll by Black is not open: Black waits for White.
        vm.act(Action.ROLL, Side.BLACK)
        assertEquals(Phase.Opening(black = 3), vm.state.value.match!!.game.phase)
        vm.act(Action.ROLL, Side.WHITE)
        // Black's 3 beats White's 1: Black's turn starts, and both opening dice stay where they landed.
        assertEquals(Side.BLACK, vm.state.value.match!!.game.turn)
        assertNotNull(vm.state.value.rolledAt)
        assertEquals(Phase.Opening(white = 1, black = 3), vm.state.value.opening!!.dice)
        assertEquals(Side.entries.toSet(), vm.state.value.opening!!.rolledAt.keys)
        // The first move takes them away: the turn's dice show from then on.
        vm.tap(Target.Point(17))
        vm.tap(Target.Point(20))
        assertNull(vm.state.value.opening)
    }

    @Test
    fun `the next game starts with an opening roll that shows each die, as the first game does`() {
        val vm = vm(3, 1, 4)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        vm.act(Action.DOUBLE)
        vm.act(Action.DROP)
        vm.act(Action.NEXT_GAME)
        assertTrue(vm.state.value.match!!.game.phase is Phase.Opening)
        vm.act(Action.ROLL, Side.WHITE)
        assertEquals(setOf(Side.WHITE), vm.state.value.opening!!.rolledAt.keys)
        assertEquals(vm.state.value.match!!.game.phase, vm.state.value.opening!!.dice)
    }

    @Test
    fun `opened in the opening roll, the next roll shows its die`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.act(Action.ROLL, Side.BLACK)
        vm.saveNow()
        val again = vm(1)
        assertEquals(Phase.Opening(black = 3), again.state.value.opening!!.dice)
        again.act(Action.ROLL, Side.WHITE)
        assertEquals(setOf(Side.WHITE), again.state.value.opening!!.rolledAt.keys)
        assertEquals(Phase.Opening(white = 1, black = 3), again.state.value.opening!!.dice)
    }

    @Test
    fun `the opening dice come back with the app opened, or an undo, before the first move`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        val dice = vm.state.value.opening!!.dice
        vm.saveNow()
        val again = vm()
        assertEquals(dice, again.state.value.opening!!.dice)
        again.tap(Target.Point(8))
        again.tap(Target.Point(5))
        assertNull(again.state.value.opening)
        again.undo()
        assertEquals(dice, again.state.value.opening!!.dice)
    }

    @Test
    fun `a new roll notes its time, and moves and Undo keep it`() {
        val vm = vm(3, 1, 6, 5)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        val opening = vm.state.value.rolledAt
        assertNotNull(opening)
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        assertEquals(opening, vm.state.value.rolledAt)
        // The turn ended by itself. Undo takes back the last play, into White's turn: that roll is not new again.
        ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
        vm.undo()
        assertEquals(Side.WHITE, vm.state.value.match!!.game.turn)
        assertEquals(opening, vm.state.value.rolledAt)
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        vm.act(Action.ROLL)
        assertTrue(vm.state.value.rolledAt!! > opening!!)
    }

    @Test
    fun `a tap on the player's own checker that cannot move shakes it`() {
        // White rolled 6 and 5. The checkers on 6 cannot move: 1 and 0 are not open (Black holds 1, and White cannot bear off).
        MatchStore(dir).save(Matches.start("Ann", "Bob", 5).opened(FixedDice(6, 5)))
        val again = vm()
        again.tap(Target.Point(6))
        val refused = again.state.value.refused
        assertEquals(Target.Point(6), refused?.target)
        assertNull(again.state.value.picked)
        again.tap(Target.Point(12)) // Black's checker: no shake
        assertEquals(refused, again.state.value.refused)
        again.tap(Target.Point(6)) // again: a new shake
        assertNotEquals(refused?.id, again.state.value.refused?.id)
    }

    @Test
    fun `a play keeps its moves for the board, an undo does not`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.rollOpening()
        vm.tap(Target.Point(13))
        vm.tap(Target.Point(9))
        assertEquals(Play(Side.WHITE, listOf(mv(13, 10, 3), mv(10, 9, 1))), vm.state.value.lastPlay)
        vm.undo()
        assertNull(vm.state.value.lastPlay)
    }
}

package com.biskyt.mybackgammon.ui

import androidx.test.core.app.ApplicationProvider
import com.biskyt.mybackgammon.core.Action
import com.biskyt.mybackgammon.core.Board
import com.biskyt.mybackgammon.core.Cube
import com.biskyt.mybackgammon.core.FixedDice
import com.biskyt.mybackgammon.core.Phase
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.data.MatchStore
import com.biskyt.mybackgammon.data.Settings
import com.biskyt.mybackgammon.ui.game.Target
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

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
        val match = vm.state.value.match!!
        assertEquals("Ann", match.white)
        assertEquals(Side.WHITE, match.game.turn)
        assertEquals(false, vm.state.value.settingUp)
    }

    @Test
    fun `tap a checker, then tap where it goes`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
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
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(2)) // 6 pips: no die
        assertEquals(Board.START, vm.state.value.match!!.game.board)
        assertNull(vm.state.value.picked)
    }

    @Test
    fun `a tap on a checker that cannot move does not pick it up`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.tap(Target.Point(12)) // Black's checkers
        assertNull(vm.state.value.picked)
    }

    @Test
    fun `a drag moves the checker, and a drop elsewhere puts it back`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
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
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        vm.act(Action.END_TURN)
        vm.act(Action.DOUBLE)
        assertEquals(Phase.DoubleOffered, vm.state.value.match!!.game.phase)
        vm.act(Action.TAKE)
        assertEquals(Cube(2, Side.WHITE), vm.state.value.match!!.game.cube)
        vm.act(Action.TAKE) // pressed twice: ignored
        assertEquals(Cube(2, Side.WHITE), vm.state.value.match!!.game.cube)
    }

    @Test
    fun `the match is saved and comes back`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 7)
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
        vm.tap(Target.Point(8))
        vm.tap(Target.Point(5))
        vm.tap(Target.Point(6))
        vm.tap(Target.Point(5))
        vm.act(Action.END_TURN)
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
    fun `the stats open facing the player who asked`() {
        val vm = vm(3, 1)
        vm.newMatch("Ann", "Bob", 5)
        vm.showStats(Side.BLACK)
        assertEquals(Side.BLACK, vm.state.value.statsFor)
        vm.closeStats()
        assertNull(vm.state.value.statsFor)
    }
}

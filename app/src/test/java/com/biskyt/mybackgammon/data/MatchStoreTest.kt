package com.biskyt.mybackgammon.data

import com.biskyt.mybackgammon.core.FixedDice
import com.biskyt.mybackgammon.core.Matches
import com.biskyt.mybackgammon.core.StatsBook
import com.biskyt.mybackgammon.core.opened
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MatchStoreTest {
    private val dir: File = Files.createTempDirectory("match").toFile()

    @Test
    fun `a saved match comes back`() {
        val match = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        MatchStore(dir).save(match)
        assertEquals(match, MatchStore(dir).load())
    }

    @Test
    fun `a damaged file starts a new match, not a crash`() {
        val match = Matches.start("Ann", "Bob", 5).opened(FixedDice(3, 1))
        MatchStore(dir).save(match)
        val file = File(dir, "match.json")
        file.writeText(file.readText().replace(Regex("\"points\":\\[[^\\]]*]"), "\"points\":[0,0]"))
        assertNull(MatchStore(dir).load())
        file.writeText("{ not json")
        assertNull(MatchStore(dir).load())
    }

    @Test
    fun `a stats file that cannot be read is kept, not written over`() {
        File(dir, "stats.json").writeText("{ from a newer version")
        val store = MatchStore(dir)
        assertEquals(StatsBook(), store.loadStats())
        assertEquals("{ from a newer version", File(dir, "stats.json.bad").readText())
        store.saveStats(StatsBook())
        assertEquals("{ from a newer version", File(dir, "stats.json.bad").readText())
    }

    @Test
    fun `no file yet is not a damaged file`() {
        assertEquals(StatsBook(), MatchStore(dir).loadStats())
        assertEquals(false, File(dir, "stats.json.bad").exists())
    }
}

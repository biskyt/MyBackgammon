package com.biskyt.mybackgammon.data

import com.biskyt.mybackgammon.core.FixedDice
import com.biskyt.mybackgammon.core.Matches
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
        val match = Matches.start("Ann", "Bob", 5, FixedDice(3, 1))
        MatchStore(dir).save(match)
        assertEquals(match, MatchStore(dir).load())
    }

    @Test
    fun `a damaged file starts a new match, not a crash`() {
        val match = Matches.start("Ann", "Bob", 5, FixedDice(3, 1))
        MatchStore(dir).save(match)
        val file = File(dir, "match.json")
        file.writeText(file.readText().replace(Regex("\"points\":\\[[^\\]]*]"), "\"points\":[0,0]"))
        assertNull(MatchStore(dir).load())
        file.writeText("{ not json")
        assertNull(MatchStore(dir).load())
    }
}

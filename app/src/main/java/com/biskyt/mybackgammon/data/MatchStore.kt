package com.biskyt.mybackgammon.data

import android.content.Context
import android.util.AtomicFile
import androidx.core.content.edit
import androidx.core.util.readText
import androidx.core.util.writeText
import com.biskyt.mybackgammon.core.MatchOptions
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.core.Side
import com.biskyt.mybackgammon.core.StatsBook
import com.biskyt.mybackgammon.ui.theme.Look
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * Keeps the match in play and the stats, each in a file of its own, so a fold, a turn of the phone or a closed app
 * does not lose them.
 */
class MatchStore(dir: File) {
    private val match = JsonFile(File(dir, "match.json"), MatchState.serializer())
    private val stats = JsonFile(File(dir, "stats.json"), StatsBook.serializer())

    /** The saved match, or null when there is none (or the file cannot be read). */
    fun load(): MatchState? = match.load()

    /** Saves [state] in place of the last match; null deletes the saved match. False when the write failed. */
    fun save(state: MatchState?): Boolean = match.save(state)

    /** The stats, or an empty book when there are none (or the file cannot be read). */
    fun loadStats(): StatsBook = stats.load() ?: StatsBook()

    /** Saves [book]. False when the write failed. */
    fun saveStats(book: StatsBook): Boolean = stats.save(book)
}

private val json = Json { ignoreUnknownKeys = true }

/** One value in a JSON file. A write is whole or not at all. */
private class JsonFile<T : Any>(private val path: File, private val serializer: KSerializer<T>) {
    private val file = AtomicFile(path)

    /**
     * The saved value, or null when there is none. A file that cannot be read (damaged, or from a newer version) gives
     * null, and is kept beside it as `<name>.bad`, so the next save does not write over what it holds.
     */
    @Suppress("SwallowedException") // No file is not an error: nothing was saved yet.
    fun load(): T? = try {
        // AtomicFile's own read: it also brings back the copy that a write cut short left behind.
        json.decodeFromString(serializer, file.readText())
    } catch (e: FileNotFoundException) {
        null
    } catch (e: IOException) {
        unreadable(e)
    } catch (e: IllegalArgumentException) {
        // Also a SerializationException, and a Board with the wrong number of points.
        unreadable(e)
    }

    private fun unreadable(e: Exception): T? {
        System.err.println("MatchStore: cannot read ${path.name}, kept as ${path.name}.bad: $e")
        path.renameTo(File(path.parentFile, "${path.name}.bad"))
        return null
    }

    /** Saves [value] in place of the last one; null deletes the file. False when the write failed (a full disk). */
    fun save(value: T?): Boolean {
        if (value == null) {
            file.delete()
            return true
        }
        return try {
            file.writeText(json.encodeToString(serializer, value))
            true
        } catch (e: IOException) {
            System.err.println("MatchStore: cannot save ${path.name}: $e")
            false
        }
    }
}

/** The player's choices that outlast a match: the board options, and the names and length of the last match. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var options: BoardOptions
        get() {
            val default = BoardOptions()
            return BoardOptions(
                look = Look.entries.firstOrNull { it.name == prefs.getString(LOOK, null) } ?: default.look,
                whiteClockwise = prefs.getBoolean(CLOCKWISE, default.whiteClockwise),
                top = Side.entries.firstOrNull { it.name == prefs.getString(TOP, null) } ?: default.top,
            )
        }
        set(value) = prefs.edit {
            putString(LOOK, value.look.name)
            putBoolean(CLOCKWISE, value.whiteClockwise)
            putString(TOP, value.top.name)
        }

    val lastWhite: String? get() = prefs.getString(WHITE, null)
    val lastBlack: String? get() = prefs.getString(BLACK, null)
    val lastLength: Int get() = prefs.getInt(LENGTH, DEFAULT_LENGTH)
    val lastOptions: MatchOptions
        get() = MatchOptions(games = prefs.getBoolean(GAMES, false), automaticDoubles = prefs.getBoolean(AUTOMATIC_DOUBLES, false))

    fun rememberMatch(white: String, black: String, length: Int, options: MatchOptions) {
        prefs.edit {
            putString(WHITE, white)
            putString(BLACK, black)
            putInt(LENGTH, length)
            putBoolean(GAMES, options.games)
            putBoolean(AUTOMATIC_DOUBLES, options.automaticDoubles)
        }
    }

    private companion object {
        const val LOOK = "look"
        const val CLOCKWISE = "white_clockwise"
        const val TOP = "top"
        const val WHITE = "white"
        const val BLACK = "black"
        const val LENGTH = "length"
        const val AUTOMATIC_DOUBLES = "automatic_doubles"
        const val GAMES = "games"
        const val DEFAULT_LENGTH = 5
    }
}

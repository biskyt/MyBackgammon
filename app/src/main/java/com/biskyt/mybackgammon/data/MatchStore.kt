package com.biskyt.mybackgammon.data

import android.content.Context
import android.util.AtomicFile
import androidx.core.content.edit
import com.biskyt.mybackgammon.core.MatchState
import com.biskyt.mybackgammon.ui.theme.Look
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.serialization.json.Json

/** Keeps the match in play in one file, so a fold, a turn of the phone or a closed app does not lose it. */
class MatchStore(dir: File) {
    private val file = AtomicFile(File(dir, "match.json"))
    private val json = Json { ignoreUnknownKeys = true }

    /** The saved match, or null when there is none (or the file cannot be read). */
    fun load(): MatchState? = try {
        if (file.baseFile.exists()) json.decodeFromString(MatchState.serializer(), file.readFully().decodeToString()) else null
    } catch (e: IOException) {
        unreadable(e)
    } catch (e: IllegalArgumentException) {
        // Also a SerializationException, and a Board with the wrong number of points.
        unreadable(e)
    }

    /** A match file that cannot be read (damaged, or from a newer version) is left alone: a new match starts. */
    private fun unreadable(e: Exception): MatchState? = null.also { System.err.println("MatchStore: cannot read the match: $e") }

    /** Saves [match] in place of the last one; null deletes the saved match. A write is whole or not at all. */
    fun save(match: MatchState?) {
        if (match == null) {
            file.delete()
            return
        }
        // A save that fails (a full disk) keeps the last saved match, and the game goes on.
        var out: FileOutputStream? = null
        try {
            out = file.startWrite()
            out.write(json.encodeToString(MatchState.serializer(), match).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            out?.let(file::failWrite)
            System.err.println("MatchStore: cannot save the match: $e")
        }
    }
}

/** The player's choices that outlast a match: the look, and the names and length of the last match. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var look: Look
        get() = Look.entries.firstOrNull { it.name == prefs.getString(LOOK, null) } ?: Look.CLASSIC
        set(value) = prefs.edit { putString(LOOK, value.name) }

    val lastWhite: String? get() = prefs.getString(WHITE, null)
    val lastBlack: String? get() = prefs.getString(BLACK, null)
    val lastLength: Int get() = prefs.getInt(LENGTH, DEFAULT_LENGTH)

    fun rememberMatch(white: String, black: String, length: Int) {
        prefs.edit {
            putString(WHITE, white)
            putString(BLACK, black)
            putInt(LENGTH, length)
        }
    }

    private companion object {
        const val LOOK = "look"
        const val WHITE = "white"
        const val BLACK = "black"
        const val LENGTH = "length"
        const val DEFAULT_LENGTH = 5
    }
}

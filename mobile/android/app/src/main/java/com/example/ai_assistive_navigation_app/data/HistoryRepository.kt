package com.example.ai_assistive_navigation_app.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Answered requests, newest first, kept as JSON in the app's files directory.
 *
 * The saved file is read on [load] or on the first change, and a change is published to
 * [entries] only once it is on disk, so the list always matches the file. Every function throws
 * [IOException] when the file cannot be read or written.
 */
class HistoryRepository(context: Context) {

    private val file = AtomicFile(File(context.applicationContext.filesDir, FILE_NAME))
    private val mutex = Mutex()
    private var loaded = false

    private val _entries = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val entries: StateFlow<List<HistoryEntry>> = _entries.asStateFlow()

    /** Reads the saved history into [entries]; later calls do nothing. */
    suspend fun load() = mutex.withLock { ensureLoaded() }

    suspend fun add(entry: HistoryEntry) = update { current -> listOf(entry) + current }

    suspend fun delete(id: String) = update { current -> current.filterNot { it.id == id } }

    suspend fun clear() = update { emptyList() }

    private suspend fun update(transform: (List<HistoryEntry>) -> List<HistoryEntry>) = mutex.withLock {
        // Never write before reading: that would replace the saved history with a partial one.
        ensureLoaded()
        val updated = transform(_entries.value).take(MAX_ENTRIES)
        withContext(Dispatchers.IO) { write(updated) }
        _entries.value = updated
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        _entries.value = withContext(Dispatchers.IO) { read() }
        loaded = true
    }

    private fun read(): List<HistoryEntry> {
        val bytes = try {
            file.readFully()
        } catch (e: FileNotFoundException) {
            return emptyList() // Nothing has been saved yet.
        }
        return try {
            parse(String(bytes, Charsets.UTF_8))
        } catch (e: JSONException) {
            setAsideUnreadable(e)
        } catch (e: IllegalArgumentException) {
            setAsideUnreadable(e) // An unknown mode name.
        }
    }

    /**
     * Moves an unparseable file out of the way, so it is kept for inspection and history works
     * again from empty instead of failing on every answer.
     */
    private fun setAsideUnreadable(cause: Exception): List<HistoryEntry> {
        val baseFile = file.baseFile
        val aside = File(baseFile.parentFile, UNREADABLE_FILE_NAME)
        if (!baseFile.renameTo(aside)) {
            throw IOException("The saved history is unreadable and couldn't be moved aside.", cause)
        }
        Log.e(TAG, "Saved history was unreadable; moved it to ${aside.name} and started a new one.", cause)
        return emptyList()
    }

    private fun write(entries: List<HistoryEntry>) {
        val json = JSONArray()
        entries.forEach { json.put(it.toJson()) }
        val stream = file.startWrite()
        try {
            stream.write(json.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (e: IOException) {
            file.failWrite(stream)
            throw e
        }
    }

    private companion object {
        const val TAG = "HistoryRepository"
        const val FILE_NAME = "history.json"
        const val UNREADABLE_FILE_NAME = "history.unreadable.json"
        const val MAX_ENTRIES = 200

        fun parse(json: String): List<HistoryEntry> {
            val array = JSONArray(json)
            return List(array.length()) { i -> array.getJSONObject(i).toHistoryEntry() }
        }

        fun JSONObject.toHistoryEntry() = HistoryEntry(
            id = getString("id"),
            timestampMillis = getLong("timestampMillis"),
            mode = AssistMode.valueOf(getString("mode")),
            userQuery = stringOrNull("userQuery"),
            response = getString("response"),
            navigationStatus = stringOrNull("navigationStatus"),
        )

        // A null value removes the key, which reads back as null.
        fun HistoryEntry.toJson(): JSONObject = JSONObject()
            .put("id", id)
            .put("timestampMillis", timestampMillis)
            .put("mode", mode.name)
            .put("userQuery", userQuery)
            .put("response", response)
            .put("navigationStatus", navigationStatus)

        fun JSONObject.stringOrNull(name: String): String? = if (isNull(name)) null else getString(name)
    }
}

package com.memexpand.full

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

object HistoryType {
    const val EXPAND = "EXPAND"
    const val STOPPED = "STOPPED"
    const val RELEASE = "RELEASE"
    const val FAILED = "FAILED"
}

data class HistoryEntry(
    val timeMs: Long,
    val type: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val note: String = ""
)

/** Stores up to 50 operation records as JSON in SharedPreferences. */
class HistoryStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("memexpand_history", Context.MODE_PRIVATE)
    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<HistoryEntry>> = _entries.asStateFlow()

    private fun load(): List<HistoryEntry> {
        val raw = prefs.getString("items", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<HistoryEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    HistoryEntry(
                        timeMs = o.optLong("time", 0L),
                        type = o.optString("type", HistoryType.EXPAND),
                        sizeBytes = o.optLong("size", 0L),
                        durationMs = o.optLong("duration", 0L),
                        note = o.optString("note", "")
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun add(entry: HistoryEntry) {
        val list = (listOf(entry) + _entries.value).take(MAX_ENTRIES)
        _entries.value = list
        save(list)
    }

    fun clear() {
        _entries.value = emptyList()
        try {
            prefs.edit().putString("items", "[]").apply()
        } catch (_: Exception) {
        }
    }

    private fun save(list: List<HistoryEntry>) {
        try {
            val arr = JSONArray()
            for (e in list) {
                arr.put(
                    JSONObject()
                        .put("time", e.timeMs)
                        .put("type", e.type)
                        .put("size", e.sizeBytes)
                        .put("duration", e.durationMs)
                        .put("note", e.note)
                )
            }
            prefs.edit().putString("items", arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    companion object {
        const val MAX_ENTRIES = 50
    }
}
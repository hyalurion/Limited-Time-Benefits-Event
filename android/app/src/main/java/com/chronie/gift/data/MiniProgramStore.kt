package com.chronie.gift.data

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.content.edit
import org.json.JSONArray

/**
 * Local state for the mini-program center: recently opened ids, starred ids and
 * per-mini-program key-value storage exposed to the Web bridge.
 */
class MiniProgramStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Ids ordered from most recently opened to least; capped at [MAX_RECENT]. */
    fun recentIds(): List<String> = readIdList(KEY_RECENT)

    /** Starred ids in the order they were starred. */
    fun starredIds(): List<String> = readIdList(KEY_STARS)

    fun isStarred(id: String): Boolean = id in starredIds()

    fun recordOpen(id: String) {
        val updated = (listOf(id) + recentIds().filter { it != id }).take(MAX_RECENT)
        writeIdList(KEY_RECENT, updated)
        notifyChanged()
    }

    fun clearRecent() {
        prefs.edit { remove(KEY_RECENT) }
        notifyChanged()
    }

    fun setStar(id: String, starred: Boolean) {
        val current = starredIds().filter { it != id }
        writeIdList(KEY_STARS, if (starred) current + id else current)
        notifyChanged()
    }

    fun toggleStar(id: String): Boolean {
        val starred = !isStarred(id)
        setStar(id, starred)
        return starred
    }

    /** SharedPreferences isolated to one mini-program id. */
    fun storageFor(id: String) =
        appContext.getSharedPreferences("${PREFS_NAME}_storage_$id", Context.MODE_PRIVATE)

    private fun readIdList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { array.optString(it) }
        }.getOrDefault(emptyList())
    }

    private fun writeIdList(key: String, ids: List<String>) {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        prefs.edit { putString(key, array.toString()) }
    }

    companion object {
        private const val PREFS_NAME = "mini_program_store"
        private const val KEY_RECENT = "recent_ids"
        private const val KEY_STARS = "starred_ids"
        const val MAX_RECENT = 12

        /** Process-wide version so every screen refreshes when a runner window changes state. */
        val stateVersion = mutableIntStateOf(0)

        private fun notifyChanged() {
            stateVersion.intValue++
        }
    }
}

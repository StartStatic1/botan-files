package com.botan.files.engine

import android.content.Context

data class PinnedFolder(
    val path: String,
    val name: String
)

/** Pure shortcut-list logic (unit tested without Android). Most recently added first. */
object PinnedFoldersLogic {
    const val MAX_SHORTCUTS = 30

    fun normalize(path: String): String {
        val t = path.trim()
        return if (t.length > 1) t.trimEnd('/') else t
    }

    fun add(current: List<String>, path: String): List<String> {
        val p = normalize(path)
        if (p.isBlank()) return current
        val without = current.map { normalize(it) }.filter { it != p }
        return (listOf(p) + without).take(MAX_SHORTCUTS)
    }

    fun remove(current: List<String>, path: String): List<String> {
        val p = normalize(path)
        return current.map { normalize(it) }.filter { it != p }
    }

    fun contains(current: List<String>, path: String): Boolean {
        val p = normalize(path)
        return current.any { normalize(it) == p }
    }

    /** Returns (newList, nowPinned). */
    fun toggle(current: List<String>, path: String): Pair<List<String>, Boolean> =
        if (contains(current, path)) remove(current, path) to false else add(current, path) to true

    fun encode(list: List<String>): String = list.joinToString("\n")

    fun decode(raw: String?): List<String> =
        raw?.split('\n')?.map { it.trim() }?.filter { it.isNotEmpty() }?.distinct() ?: emptyList()
}

/** SharedPreferences-backed store for user pinned/created folder shortcuts. */
class PinnedFoldersStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("botan_pinned_folders", Context.MODE_PRIVATE)

    fun load(): List<String> = PinnedFoldersLogic.decode(prefs.getString(KEY, null))

    fun save(list: List<String>) {
        prefs.edit().putString(KEY, PinnedFoldersLogic.encode(list)).apply()
    }

    private companion object {
        const val KEY = "pinned_paths"
    }
}

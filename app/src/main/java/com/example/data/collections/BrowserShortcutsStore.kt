package com.example.data.collections

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class BrowserShortcut(
    val id: String,
    val label: String,
    val url: String,
    val isCustom: Boolean = false
)

object BrowserShortcutsStore {
    private const val PREFS_NAME = "persuari_browser_shortcuts"
    private const val KEY_CUSTOM_LIST = "custom_shortcuts_json"
    private const val KEY_ORDER_IDS = "shortcut_order_ids_json"

    val defaultShortcuts: List<BrowserShortcut> = listOf(
        BrowserShortcut("builtin_wiki_id", "Wikipedia ID", "https://id.wikipedia.org"),
        BrowserShortcut("builtin_wiki_en", "Wikipedia EN", "https://en.wikipedia.org"),
        BrowserShortcut("builtin_youtube", "YouTube", "https://m.youtube.com"),
        BrowserShortcut("builtin_nasa", "NASA Science", "https://science.nasa.gov"),
        BrowserShortcut("builtin_stanford", "Stanford Philosophy", "https://plato.stanford.edu"),
        BrowserShortcut("builtin_scholar", "Google Scholar", "https://scholar.google.com"),
        BrowserShortcut("builtin_archive", "Internet Archive", "https://archive.org")
    )

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
    }

    fun loadCustomShortcuts(context: Context): List<BrowserShortcut> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_LIST, null)
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return decodeCustomShortcuts(raw)
    }

    fun saveCustomShortcuts(context: Context, shortcuts: List<BrowserShortcut>) {
        val json = encodeCustomShortcuts(shortcuts.filter { it.isCustom })
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CUSTOM_LIST, json)
            .apply()
    }

    fun loadShortcutOrder(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ORDER_IDS, null)
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return decodeOrderIds(raw)
    }

    fun saveShortcutOrder(context: Context, orderedIds: List<String>) {
        val json = encodeOrderIds(orderedIds)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ORDER_IDS, json)
            .apply()
    }

    fun addCustomShortcut(
        context: Context,
        label: String,
        rawUrl: String
    ): List<BrowserShortcut> {
        val cleanLabel = label.trim()
        val normalizedUrl = normalizeUrl(rawUrl)
        val current = loadCustomShortcuts(context).toMutableList()
        if (cleanLabel.isBlank() || normalizedUrl.isBlank()) return current

        val created = BrowserShortcut(
            id = "custom_${UUID.randomUUID()}",
            label = cleanLabel,
            url = normalizedUrl,
            isCustom = true
        )
        current.add(created)
        saveCustomShortcuts(context, current)

        val currentOrder = loadShortcutOrder(context)
        if (currentOrder.isNotEmpty()) {
            saveShortcutOrder(context, (currentOrder + created.id).distinct())
        }
        return current
    }

    fun removeCustomShortcut(
        context: Context,
        shortcutId: String
    ): List<BrowserShortcut> {
        val updated = loadCustomShortcuts(context).filterNot { it.id == shortcutId }
        saveCustomShortcuts(context, updated)
        val currentOrder = loadShortcutOrder(context)
        if (currentOrder.isNotEmpty()) {
            saveShortcutOrder(context, currentOrder.filterNot { it == shortcutId })
        }
        return updated
    }

    fun moveShortcut(
        context: Context,
        shortcutId: String,
        delta: Int
    ): List<String> {
        val merged = mergeAllShortcuts(loadCustomShortcuts(context), loadShortcutOrder(context))
        val ids = merged.map { it.id }.toMutableList()
        val index = ids.indexOf(shortcutId)
        if (index < 0) return ids
        val targetIndex = (index + delta).coerceIn(0, ids.lastIndex)
        if (targetIndex == index) return ids
        val moved = ids.removeAt(index)
        ids.add(targetIndex, moved)
        saveShortcutOrder(context, ids)
        return ids
    }

    fun resetShortcutOrder(context: Context): List<String> {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ORDER_IDS)
            .apply()
        return emptyList()
    }

    fun mergeAllShortcuts(
        customShortcuts: List<BrowserShortcut>,
        orderedIds: List<String> = emptyList()
    ): List<BrowserShortcut> {
        val combined = defaultShortcuts + customShortcuts.filter { it.label.isNotBlank() && it.url.isNotBlank() }
        if (orderedIds.isEmpty()) return combined
        val byId = combined.associateBy { it.id }
        val ordered = mutableListOf<BrowserShortcut>()
        val seen = HashSet<String>(combined.size)
        orderedIds.forEach { id ->
            val match = byId[id]
            if (match != null && seen.add(id)) {
                ordered.add(match)
            }
        }
        combined.forEach { item ->
            if (seen.add(item.id)) {
                ordered.add(item)
            }
        }
        return ordered
    }

    internal fun encodeOrderIds(orderedIds: List<String>): String {
        val arr = JSONArray()
        orderedIds.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    internal fun decodeOrderIds(rawJson: String): List<String> {
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotBlank()) add(id)
                }
            }
        }.getOrDefault(emptyList())
    }

    internal fun encodeCustomShortcuts(shortcuts: List<BrowserShortcut>): String {
        val arr = JSONArray()
        shortcuts.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("label", item.label)
                    .put("url", item.url)
            )
        }
        return arr.toString()
    }

    internal fun decodeCustomShortcuts(rawJson: String): List<BrowserShortcut> {
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val label = obj.optString("label").trim()
                    val url = normalizeUrl(obj.optString("url"))
                    if (label.isNotBlank() && url.isNotBlank()) {
                        add(
                            BrowserShortcut(
                                id = obj.optString("id").ifBlank { "custom_$i" },
                                label = label,
                                url = url,
                                isCustom = true
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}

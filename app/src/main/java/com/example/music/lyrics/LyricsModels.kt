package com.example.music.lyrics

import java.util.Locale

data class LrcLine(
    val timeMs: Long,
    val text: String
)

data class ParsedLyrics(
    val syncedLines: List<LrcLine> = emptyList(),
    val plainLines: List<String> = emptyList()
) {
    val isSynced: Boolean
        get() = syncedLines.isNotEmpty()

    val isEmpty: Boolean
        get() = syncedLines.isEmpty() && plainLines.isEmpty()
}

data class CachedTrackLyrics(
    val trackId: Long,
    val trackSignature: String,
    val queryTitle: String,
    val queryArtist: String,
    val matchedTitle: String = "",
    val matchedArtist: String = "",
    val albumName: String = "",
    val durationSeconds: Int = 0,
    val syncedLyrics: String = "",
    val plainLyrics: String = "",
    val instrumental: Boolean = false,
    val notFound: Boolean = false,
    val fetchedAtMs: Long = System.currentTimeMillis(),
    val sourceLabel: String = ""
) {
    val hasLyricsText: Boolean
        get() = !notFound && (syncedLyrics.isNotBlank() || plainLyrics.isNotBlank())
}

sealed class TrackLyricsUiState {
    data object Idle : TrackLyricsUiState()
    data object Loading : TrackLyricsUiState()
    data class Available(
        val entry: CachedTrackLyrics,
        val parsed: ParsedLyrics
    ) : TrackLyricsUiState()

    data class Unavailable(
        val message: String = "Lirik belum tersedia"
    ) : TrackLyricsUiState()
}

data class LyricsCollectionSyncState(
    val isSyncing: Boolean = false,
    val completed: Int = 0,
    val total: Int = 0,
    val foundCount: Int = 0,
    val currentTrackTitle: String = ""
)

object LrcParser {
    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_REGEX = Regex("""\[offset:([+-]?\d+)]""", RegexOption.IGNORE_CASE)
    private val METADATA_TAG_REGEX = Regex("""^\[[a-zA-Z]{2,8}:.*]$""")

    fun parse(syncedLyrics: String, plainLyrics: String): ParsedLyrics {
        val synced = parseSynced(syncedLyrics)
        val plain = parsePlain(plainLyrics)
        val effectivePlain = if (plain.isNotEmpty()) plain else synced.map { it.text }.filter { it.isNotBlank() }
        return ParsedLyrics(
            syncedLines = synced,
            plainLines = effectivePlain
        )
    }

    fun parseSynced(rawLrc: String): List<LrcLine> {
        if (rawLrc.isBlank()) return emptyList()
        var offsetMs = 0L
        OFFSET_REGEX.find(rawLrc)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
            offsetMs = it
        }

        val parsed = mutableListOf<LrcLine>()
        rawLrc.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isBlank()) return@forEach

            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                if (METADATA_TAG_REGEX.matches(trimmed)) return@forEach
                return@forEach
            }

            val lyricText = TIMESTAMP_REGEX.replace(trimmed, "")
                .replace(Regex("""<\d{1,3}:\d{2}(?:[.:]\d{1,3})?>"""), "")
                .trim()

            matches.forEach { m ->
                val min = m.groupValues[1].toLongOrNull() ?: return@forEach
                val sec = m.groupValues[2].toLongOrNull() ?: return@forEach
                val fracRaw = m.groupValues.getOrNull(3).orEmpty()
                val millisPart = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val timeMs = (min * 60_000L + sec * 1_000L + millisPart - offsetMs).coerceAtLeast(0L)
                parsed.add(LrcLine(timeMs = timeMs, text = lyricText.ifBlank { "♪" }))
            }
        }

        return parsed.sortedBy { it.timeMs }
    }

    fun parsePlain(rawPlain: String): List<String> {
        if (rawPlain.isBlank()) return emptyList()
        return rawPlain.lines().map { it.trimEnd() }.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
    }

    fun findActiveLineIndex(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        val target = positionMs.coerceAtLeast(0L) + 120L
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= target) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    fun normalizeQueryToken(raw: String): String {
        return raw.lowercase(Locale.US)
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(Regex("""\([^)]*(?:official|audio|video|lyric|lyrics|visualizer|hd|hq|remastered|feat\.?|ft\.?)[^)]*\)""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\b(?:feat\.?|ft\.?)\b.*$""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun stripEditionDescriptors(raw: String): String {
        return raw
            .replace(
                Regex(
                    """\([^)]*(?:stripped(?:\s+down)?|acoustic|live|slowed|reverb|sped\s*up|nightcore|remix|cover|karaoke|remaster(?:ed)?|deluxe|explicit|clean|bonus\s*track|radio\s*edit|mono|stereo|unplugged|demo|version|edit)[^)]*\)""",
                    RegexOption.IGNORE_CASE
                ),
                " "
            )
            .replace(
                Regex(
                    """\[[^\]]*(?:stripped(?:\s+down)?|acoustic|live|slowed|reverb|sped\s*up|remix|cover|remaster(?:ed)?|deluxe|version)[^\]]*]""",
                    RegexOption.IGNORE_CASE
                ),
                " "
            )
            .replace(
                Regex(
                    """\s+[-–]\s+(?:stripped(?:\s+down)?|acoustic|live|slowed|reverb|sped\s*up|remix|remastered|unplugged)(?:\s+version)?$""",
                    RegexOption.IGNORE_CASE
                ),
                ""
            )
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}

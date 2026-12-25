package com.example.data.iman

import android.content.Context
import java.util.Calendar
import kotlin.math.abs
import kotlin.random.Random

/**
 * Lightweight adaptive rotation algorithm for Belajar Islam.
 *
 * Ranks topics dynamically using:
 * 1. Time-of-day window affinity (Pagi, Siang, Sore, Malam)
 * 2. Unread priority (topics not yet read float higher)
 * 3. Category diversity interleaving (so adjacent 3D gallery cards feel varied)
 * 4. Time-slot rotation seed + optional manual refresh offset
 */
object IslamicLearningAlgorithm {
    private const val PREFS_NAME = "persuari_iman_algo_v1"
    private const val KEY_READ_IDS = "read_topic_ids"
    private const val KEY_BOOKMARK_IDS = "bookmark_topic_ids"
    private const val KEY_SHUFFLE_OFFSET = "shuffle_offset"

    enum class TimeWindow(val label: String, val preferredCategories: List<IslamicLearningCategory>) {
        PAGI(
            label = "Pagi Tenang",
            preferredCategories = listOf(
                IslamicLearningCategory.QURAN_TADABBUR,
                IslamicLearningCategory.AKIDAH,
                IslamicLearningCategory.AKHLAK
            )
        ),
        SIANG(
            label = "Siang Produktif",
            preferredCategories = listOf(
                IslamicLearningCategory.FIKIH,
                IslamicLearningCategory.PENGETAHUAN_DASAR,
                IslamicLearningCategory.HADIS
            )
        ),
        SORE(
            label = "Sore Reflektif",
            preferredCategories = listOf(
                IslamicLearningCategory.SEJARAH_ISLAM,
                IslamicLearningCategory.KISAH_NABI,
                IslamicLearningCategory.AKHLAK
            )
        ),
        MALAM(
            label = "Malam Teduh",
            preferredCategories = listOf(
                IslamicLearningCategory.HADIS,
                IslamicLearningCategory.QURAN_TADABBUR,
                IslamicLearningCategory.KISAH_NABI
            )
        )
    }

    fun currentTimeWindow(calendar: Calendar = Calendar.getInstance()): TimeWindow {
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..10 -> TimeWindow.PAGI
            in 11..14 -> TimeWindow.SIANG
            in 15..18 -> TimeWindow.SORE
            else -> TimeWindow.MALAM
        }
    }

    /**
     * Deterministic slot changing every 3 hours so topics evolve naturally across the day
     * without jumping unpredictably on recomposition.
     */
    fun timeSlotSeed(calendar: Calendar = Calendar.getInstance()): Int {
        val dayKey = calendar.get(Calendar.YEAR) * 366 + calendar.get(Calendar.DAY_OF_YEAR)
        val threeHourBucket = calendar.get(Calendar.HOUR_OF_DAY) / 3
        return dayKey * 8 + threeHourBucket
    }

    fun readTopicIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_READ_IDS, emptySet())
            ?.toSet()
            ?: emptySet()

    fun bookmarkTopicIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_BOOKMARK_IDS, emptySet())
            ?.toSet()
            ?: emptySet()

    fun shuffleOffset(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_SHUFFLE_OFFSET, 0)

    fun markTopicRead(context: Context, topicId: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = (prefs.getStringSet(KEY_READ_IDS, emptySet())?.toMutableSet() ?: mutableSetOf())
        next.add(topicId)
        prefs.edit().putStringSet(KEY_READ_IDS, next).apply()
        return next.toSet()
    }

    fun toggleBookmark(context: Context, topicId: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = (prefs.getStringSet(KEY_BOOKMARK_IDS, emptySet())?.toMutableSet() ?: mutableSetOf())
        if (!next.add(topicId)) next.remove(topicId)
        prefs.edit().putStringSet(KEY_BOOKMARK_IDS, next).apply()
        return next.toSet()
    }

    fun advanceShuffle(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = prefs.getInt(KEY_SHUFFLE_OFFSET, 0) + 1
        prefs.edit().putInt(KEY_SHUFFLE_OFFSET, next).apply()
        return next
    }

    fun reset(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /**
     * Pure ranking algorithm (safe for unit tests without Android Context).
     * Interleaves categories so cards in the 3D gallery rotate across Hadis, Al-Qur'an,
     * Akidah, Fikih, Akhlak, Sejarah, Kisah Para Nabi, and Pengetahuan Dasar.
     */
    fun rankTopics(
        allTopics: List<IslamicLearningTopic> = IslamicLearningCatalog.topics,
        readIds: Set<String> = emptySet(),
        calendar: Calendar = Calendar.getInstance(),
        manualOffset: Int = 0,
        categoryFilter: IslamicLearningCategory? = null
    ): List<IslamicLearningTopic> {
        val pool = if (categoryFilter == null) {
            allTopics
        } else {
            allTopics.filter { it.category == categoryFilter }
        }
        if (pool.isEmpty()) return emptyList()

        val window = currentTimeWindow(calendar)
        val seed = timeSlotSeed(calendar) + manualOffset * 17
        val rng = Random(seed)

        val scored = pool.map { topic ->
            val unreadBonus = if (!readIds.contains(topic.id)) 100 else 10
            val timeAffinityBonus = if (window.preferredCategories.contains(topic.category)) {
                35 - (window.preferredCategories.indexOf(topic.category) * 8)
            } else {
                0
            }
            val jitter = abs(rng.nextInt(40))
            topic to (unreadBonus + timeAffinityBonus + jitter)
        }.sortedByDescending { it.second }
            .map { it.first }

        if (categoryFilter != null) return scored

        // Interleave by category to guarantee variety when swiping through the 3D gallery
        val grouped = scored.groupBy { it.category }.toMutableMap()
        val orderedCategories = IslamicLearningCategory.entries
            .sortedByDescending { cat ->
                val hasUnread = grouped[cat]?.any { !readIds.contains(it.id) } == true
                val preferredIdx = window.preferredCategories.indexOf(cat)
                val base = if (preferredIdx >= 0) 20 - preferredIdx * 4 else 0
                val unreadScore = if (hasUnread) 30 else 0
                base + unreadScore + abs((cat.ordinal + seed) % 7)
            }

        val interleaved = mutableListOf<IslamicLearningTopic>()
        var keptAdding = true
        val cursors = mutableMapOf<IslamicLearningCategory, Int>()
        while (keptAdding) {
            keptAdding = false
            for (cat in orderedCategories) {
                val list = grouped[cat].orEmpty()
                val idx = cursors[cat] ?: 0
                if (idx < list.size) {
                    interleaved.add(list[idx])
                    cursors[cat] = idx + 1
                    keptAdding = true
                }
            }
        }
        return interleaved
    }

    /**
     * Picks up to [count] diverse rotating Islamic learning recommendations for Home screen.
     */
    fun recommendedForHome(
        readIds: Set<String> = emptySet(),
        calendar: Calendar = Calendar.getInstance(),
        manualOffset: Int = 0,
        count: Int = 2
    ): List<IslamicLearningTopic> = rankTopics(
        allTopics = IslamicLearningCatalog.topics,
        readIds = readIds,
        calendar = calendar,
        manualOffset = manualOffset,
        categoryFilter = null
    ).take(count)
}

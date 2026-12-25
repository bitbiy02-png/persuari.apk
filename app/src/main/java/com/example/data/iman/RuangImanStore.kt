package com.example.data.iman

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Local persistent store for Ruang Iman Misi Iman daily mission (20 ayat/hari berurutan dari
 * Al-Fatihah hingga Khatam), flame streak, 3-session streak recovery, and Al-Qur'an bookmark.
 */
object RuangImanStore {
    private const val PREFS_NAME = "persuari_ruang_iman_v1"
    private const val KEY_STATE = "state_json"

    private val isoFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getDefault()
        }

    fun todayIso(nowMs: Long = System.currentTimeMillis()): String =
        isoFormat.format(Date(nowMs))

    fun daysBetweenIso(earlierIso: String, laterIso: String): Long {
        if (earlierIso.isBlank() || laterIso.isBlank()) return Long.MAX_VALUE
        val d1 = runCatching { isoFormat.parse(earlierIso) }.getOrNull() ?: return Long.MAX_VALUE
        val d2 = runCatching { isoFormat.parse(laterIso) }.getOrNull() ?: return Long.MAX_VALUE
        val c1 = Calendar.getInstance().apply {
            time = d1
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val c2 = Calendar.getInstance().apply {
            time = d2
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diffMs = c2.timeInMillis - c1.timeInMillis
        return Math.round(diffMs.toDouble() / 86_400_000.0)
    }

    fun load(context: Context, todayDateIso: String = todayIso()): RuangImanStreakState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_STATE, null) ?: return RuangImanStreakState()
        val parsed = runCatching { decode(raw) }.getOrElse { RuangImanStreakState() }
        return evaluateForDate(parsed, todayDateIso)
    }

    fun evaluateForDate(state: RuangImanStreakState, todayDateIso: String): RuangImanStreakState {
        val alreadyToday = state.lastCompletedDate == todayDateIso || state.completedDates.contains(todayDateIso)
        if (alreadyToday) {
            return state.copy(
                todayCompleted = true,
                isFlameActive = state.currentStreak > 0,
                isRecoveryAvailable = false,
                todayPagesRead = state.todayPagesRead.coerceAtLeast(1),
                todayAyatRead = state.todayAyatRead.coerceAtLeast(DAILY_AYAT_TARGET)
            )
        }
        if (state.lastCompletedDate.isBlank()) {
            return state.copy(
                todayCompleted = false,
                isFlameActive = false,
                isRecoveryAvailable = false,
                todayPagesRead = 0,
                todayAyatRead = 0
            )
        }
        val gapDays = daysBetweenIso(state.lastCompletedDate, todayDateIso)
        return when {
            gapDays <= 0L -> state.copy(todayCompleted = true, isFlameActive = state.currentStreak > 0)
            gapDays == 1L -> state.copy(
                todayCompleted = false,
                isFlameActive = state.currentStreak > 0,
                isRecoveryAvailable = false,
                todayPagesRead = 0,
                todayAyatRead = 0
            )
            else -> {
                val brokenStreak = when {
                    state.isRecoveryAvailable && state.previousStreakBeforeBreak > 0 -> state.previousStreakBeforeBreak
                    state.currentStreak > 0 -> state.currentStreak
                    else -> state.previousStreakBeforeBreak
                }
                state.copy(
                    currentStreak = 0,
                    isFlameActive = false,
                    isRecoveryAvailable = brokenStreak > 0,
                    previousStreakBeforeBreak = brokenStreak,
                    todayCompleted = false,
                    todayPagesRead = 0,
                    todayAyatRead = 0
                )
            }
        }
    }

    /**
     * Confirms today's sequential 20-ayat Quran reading mission (or one 20-ayat recovery batch).
     * Starts sequentially from Surah 1 Al-Fatihah Ayat 1 up to 6.236 ayat (Khatam).
     */
    fun confirmPageRead(
        context: Context,
        todayDateIso: String = todayIso(),
        nowMs: Long = System.currentTimeMillis()
    ): RuangImanStreakState = confirmDailyMission(context, todayDateIso, nowMs)

    fun confirmDailyMission(
        context: Context,
        todayDateIso: String = todayIso(),
        nowMs: Long = System.currentTimeMillis()
    ): RuangImanStreakState {
        val current = load(context, todayDateIso)
        val updated = applyPageRead(current, todayDateIso, nowMs)
        save(context, updated)
        return updated
    }

    /**
     * Optional extra 20-ayat sequential batch on a day where the daily streak is already completed,
     * allowing users to accelerate toward Khatam without double-counting their daily streak.
     */
    fun confirmBonusBatchRead(
        context: Context,
        todayDateIso: String = todayIso(),
        nowMs: Long = System.currentTimeMillis()
    ): RuangImanStreakState {
        val state = load(context, todayDateIso)
        if (state.isKhatamReached) return state

        val batch = QuranSequentialPlanner.planBatch(state.sequentialVersesRead, state.dailyAyatTarget)
        if (batch.verseCount <= 0) return state

        val nextVerses = (state.sequentialVersesRead + batch.verseCount)
            .coerceAtMost(QuranSurahCatalog.TOTAL_VERSES)
        val (nextSurah, nextAyah) = QuranSequentialPlanner.surahAndAyahAtOffset(nextVerses)
        val justFinishedKhatam = nextVerses >= QuranSurahCatalog.TOTAL_VERSES &&
            state.sequentialVersesRead < QuranSurahCatalog.TOTAL_VERSES
        val nextKhatamCount = if (justFinishedKhatam) state.khatamCount + 1 else state.khatamCount
        val nextKhatamDate = if (justFinishedKhatam) todayDateIso else state.lastKhatamDate
        val entry = RuangImanMissionRecord(
            dateIso = todayDateIso,
            pagesRead = 1,
            targetPages = 1,
            completedAtMs = nowMs,
            isRecovery = false,
            ayatRead = batch.verseCount,
            note = if (justFinishedKhatam) {
                "Khatam Al-Qur'an! (${batch.rangeLabel})"
            } else {
                "Bacaan tambahan ${batch.verseCount} ayat (${batch.rangeLabel})"
            }
        )
        val updated = state.copy(
            sequentialVersesRead = nextVerses,
            khatamCount = nextKhatamCount,
            lastKhatamDate = nextKhatamDate,
            todayAyatRead = state.todayAyatRead + batch.verseCount,
            lastSurahRead = nextSurah,
            lastAyahRead = nextAyah,
            missionHistory = (listOf(entry) + state.missionHistory).take(160)
        )
        save(context, updated)
        return updated
    }

    fun startNewKhatamCycle(
        context: Context,
        todayDateIso: String = todayIso()
    ): RuangImanStreakState {
        val current = load(context, todayDateIso = todayDateIso)
        val next = current.copy(
            sequentialVersesRead = 0,
            lastSurahRead = 1,
            lastAyahRead = 1,
            lastOffsetInSurah = 0
        )
        save(context, next)
        return next
    }

    fun applyPageRead(
        rawState: RuangImanStreakState,
        todayDateIso: String,
        nowMs: Long = System.currentTimeMillis()
    ): RuangImanStreakState {
        val state = evaluateForDate(rawState, todayDateIso)

        val batch = QuranSequentialPlanner.planBatch(state.sequentialVersesRead, state.dailyAyatTarget)
        val advanceCount = batch.verseCount
        val nextVersesRead = (state.sequentialVersesRead + advanceCount)
            .coerceAtMost(QuranSurahCatalog.TOTAL_VERSES)
        val (nextSurah, nextAyah) = if (advanceCount > 0) {
            QuranSequentialPlanner.surahAndAyahAtOffset(nextVersesRead)
        } else {
            state.lastSurahRead to state.lastAyahRead
        }
        val justFinishedKhatam = advanceCount > 0 &&
            state.sequentialVersesRead < QuranSurahCatalog.TOTAL_VERSES &&
            nextVersesRead >= QuranSurahCatalog.TOTAL_VERSES
        val nextKhatamCount = if (justFinishedKhatam) state.khatamCount + 1 else state.khatamCount
        val nextKhatamDate = if (justFinishedKhatam) todayDateIso else state.lastKhatamDate

        // Recovery flow: requires 3 sequential 20-ayat batches before restoring previous streak
        if (state.isRecoveryAvailable && state.previousStreakBeforeBreak > 0) {
            val nextRecoveryPages = (state.recoveryPagesCompleted + 1).coerceAtMost(state.recoveryTargetPages)
            if (nextRecoveryPages < state.recoveryTargetPages) {
                return state.copy(
                    recoveryPagesCompleted = nextRecoveryPages,
                    todayPagesRead = nextRecoveryPages,
                    todayAyatRead = state.todayAyatRead + advanceCount,
                    sequentialVersesRead = nextVersesRead,
                    khatamCount = nextKhatamCount,
                    lastKhatamDate = nextKhatamDate,
                    lastSurahRead = nextSurah,
                    lastAyahRead = nextAyah,
                    isFlameActive = false
                )
            } else {
                val restoredCount = state.previousStreakBeforeBreak + 1
                val newBest = maxOf(state.bestStreak, restoredCount)
                val nextDates = state.completedDates + todayDateIso
                val recoveryEntry = RecoveryRecord(
                    dateIso = todayDateIso,
                    restoredStreak = restoredCount,
                    pagesRead = state.recoveryTargetPages,
                    completedAtMs = nowMs
                )
                val missionEntry = RuangImanMissionRecord(
                    dateIso = todayDateIso,
                    pagesRead = state.recoveryTargetPages,
                    targetPages = state.recoveryTargetPages,
                    completedAtMs = nowMs,
                    isRecovery = true,
                    ayatRead = state.todayAyatRead + advanceCount,
                    note = "Pemulihan streak (${state.recoveryTargetPages}x20 ayat • ${batch.rangeLabel})"
                )
                val filteredHistory = state.missionHistory.filterNot { it.dateIso == todayDateIso }
                return state.copy(
                    currentStreak = restoredCount,
                    bestStreak = newBest,
                    isFlameActive = true,
                    isRecoveryAvailable = false,
                    previousStreakBeforeBreak = 0,
                    recoveryPagesCompleted = 0,
                    lastCompletedDate = todayDateIso,
                    todayCompleted = true,
                    todayPagesRead = state.recoveryTargetPages,
                    todayAyatRead = state.todayAyatRead + advanceCount,
                    sequentialVersesRead = nextVersesRead,
                    khatamCount = nextKhatamCount,
                    lastKhatamDate = nextKhatamDate,
                    lastSurahRead = nextSurah,
                    lastAyahRead = nextAyah,
                    completedDates = nextDates,
                    missionHistory = (listOf(missionEntry) + filteredHistory).take(160),
                    recoveryHistory = (listOf(recoveryEntry) + state.recoveryHistory).take(40)
                )
            }
        }

        // Strict rule: daily streak mission can only be recorded ONCE per calendar day
        if (state.todayCompleted || state.completedDates.contains(todayDateIso)) {
            return state
        }

        val gapDays = if (state.lastCompletedDate.isBlank()) Long.MAX_VALUE else daysBetweenIso(state.lastCompletedDate, todayDateIso)
        val nextStreak = if (gapDays == 1L && state.currentStreak > 0) state.currentStreak + 1 else 1
        val newBest = maxOf(state.bestStreak, nextStreak)
        val nextDates = state.completedDates + todayDateIso
        val missionNote = when {
            justFinishedKhatam -> "Khatam Al-Qur'an! (${batch.rangeLabel})"
            advanceCount > 0 -> "Hari ke-${batch.dayNumber} • ${batch.rangeLabel} ($advanceCount ayat)"
            else -> "Misi harian (${state.dailyAyatTarget} ayat)"
        }
        val missionEntry = RuangImanMissionRecord(
            dateIso = todayDateIso,
            pagesRead = 1,
            targetPages = 1,
            completedAtMs = nowMs,
            isRecovery = false,
            ayatRead = advanceCount.coerceAtLeast(state.dailyAyatTarget),
            note = missionNote
        )
        val filteredHistory = state.missionHistory.filterNot { it.dateIso == todayDateIso }
        return state.copy(
            currentStreak = nextStreak,
            bestStreak = newBest,
            isFlameActive = true,
            isRecoveryAvailable = false,
            previousStreakBeforeBreak = 0,
            recoveryPagesCompleted = 0,
            lastCompletedDate = todayDateIso,
            todayCompleted = true,
            todayPagesRead = 1,
            todayAyatRead = advanceCount.coerceAtLeast(state.dailyAyatTarget),
            sequentialVersesRead = nextVersesRead,
            khatamCount = nextKhatamCount,
            lastKhatamDate = nextKhatamDate,
            lastSurahRead = nextSurah,
            lastAyahRead = nextAyah,
            completedDates = nextDates,
            missionHistory = (listOf(missionEntry) + filteredHistory).take(160)
        )
    }

    fun updateBookmark(
        context: Context,
        surah: Int,
        ayah: Int,
        offsetInSurah: Int = 0
    ): RuangImanStreakState {
        val current = load(context)
        val next = current.copy(
            lastSurahRead = surah.coerceIn(1, QuranSurahCatalog.TOTAL_SURAHS),
            lastAyahRead = ayah.coerceAtLeast(1),
            lastOffsetInSurah = offsetInSurah.coerceAtLeast(0)
        )
        save(context, next)
        return next
    }

    fun save(context: Context, state: RuangImanStreakState) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_STATE, encode(state)).apply()
    }

    fun reset(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    private fun encode(state: RuangImanStreakState): String {
        val root = JSONObject().apply {
            put("currentStreak", state.currentStreak)
            put("bestStreak", state.bestStreak)
            put("isFlameActive", state.isFlameActive)
            put("isRecoveryAvailable", state.isRecoveryAvailable)
            put("previousStreakBeforeBreak", state.previousStreakBeforeBreak)
            put("recoveryPagesCompleted", state.recoveryPagesCompleted)
            put("lastCompletedDate", state.lastCompletedDate)
            put("todayPagesRead", state.todayPagesRead)
            put("lastSurahRead", state.lastSurahRead)
            put("lastAyahRead", state.lastAyahRead)
            put("lastOffsetInSurah", state.lastOffsetInSurah)
            put("sequentialVersesRead", state.sequentialVersesRead)
            put("khatamCount", state.khatamCount)
            put("lastKhatamDate", state.lastKhatamDate)
            put("todayAyatRead", state.todayAyatRead)
            put("dailyAyatTarget", state.dailyAyatTarget)
            put("completedDates", JSONArray().apply {
                state.completedDates.sorted().forEach { put(it) }
            })
            put("missionHistory", JSONArray().apply {
                state.missionHistory.forEach { rec ->
                    put(JSONObject().apply {
                        put("dateIso", rec.dateIso)
                        put("pagesRead", rec.pagesRead)
                        put("targetPages", rec.targetPages)
                        put("completedAtMs", rec.completedAtMs)
                        put("isRecovery", rec.isRecovery)
                        put("note", rec.note)
                        put("ayatRead", rec.ayatRead)
                    })
                }
            })
            put("recoveryHistory", JSONArray().apply {
                state.recoveryHistory.forEach { rec ->
                    put(JSONObject().apply {
                        put("dateIso", rec.dateIso)
                        put("restoredStreak", rec.restoredStreak)
                        put("pagesRead", rec.pagesRead)
                        put("completedAtMs", rec.completedAtMs)
                    })
                }
            })
        }
        return root.toString()
    }

    private fun decode(raw: String): RuangImanStreakState {
        val o = JSONObject(raw)
        val dates = mutableSetOf<String>()
        o.optJSONArray("completedDates")?.let { arr ->
            for (i in 0 until arr.length()) {
                val d = arr.optString(i)
                if (d.isNotBlank()) dates += d
            }
        }
        val history = mutableListOf<RuangImanMissionRecord>()
        o.optJSONArray("missionHistory")?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                history += RuangImanMissionRecord(
                    dateIso = item.optString("dateIso"),
                    pagesRead = item.optInt("pagesRead", 1),
                    targetPages = item.optInt("targetPages", 1),
                    completedAtMs = item.optLong("completedAtMs", 0L),
                    isRecovery = item.optBoolean("isRecovery", false),
                    note = item.optString("note"),
                    ayatRead = item.optInt("ayatRead", DAILY_AYAT_TARGET)
                )
            }
        }
        val recoveries = mutableListOf<RecoveryRecord>()
        o.optJSONArray("recoveryHistory")?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                recoveries += RecoveryRecord(
                    dateIso = item.optString("dateIso"),
                    restoredStreak = item.optInt("restoredStreak", 0),
                    pagesRead = item.optInt("pagesRead", 3),
                    completedAtMs = item.optLong("completedAtMs", 0L)
                )
            }
        }
        return RuangImanStreakState(
            currentStreak = o.optInt("currentStreak", 0),
            bestStreak = o.optInt("bestStreak", 0),
            isFlameActive = o.optBoolean("isFlameActive", false),
            isRecoveryAvailable = o.optBoolean("isRecoveryAvailable", false),
            previousStreakBeforeBreak = o.optInt("previousStreakBeforeBreak", 0),
            recoveryPagesCompleted = o.optInt("recoveryPagesCompleted", 0),
            lastCompletedDate = o.optString("lastCompletedDate", ""),
            todayPagesRead = o.optInt("todayPagesRead", 0),
            completedDates = dates,
            missionHistory = history,
            recoveryHistory = recoveries,
            lastSurahRead = o.optInt("lastSurahRead", 1).coerceIn(1, QuranSurahCatalog.TOTAL_SURAHS),
            lastAyahRead = o.optInt("lastAyahRead", 1).coerceAtLeast(1),
            lastOffsetInSurah = o.optInt("lastOffsetInSurah", 0).coerceAtLeast(0),
            sequentialVersesRead = o.optInt("sequentialVersesRead", 0).coerceIn(0, QuranSurahCatalog.TOTAL_VERSES),
            khatamCount = o.optInt("khatamCount", 0).coerceAtLeast(0),
            lastKhatamDate = o.optString("lastKhatamDate", ""),
            todayAyatRead = o.optInt("todayAyatRead", 0).coerceAtLeast(0),
            dailyAyatTarget = o.optInt("dailyAyatTarget", DAILY_AYAT_TARGET).coerceAtLeast(1)
        )
    }
}

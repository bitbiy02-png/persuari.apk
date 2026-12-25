package com.example.widgets

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import com.example.data.local.CalendarEventEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.data.local.TodoTaskEntity
import com.example.data.local.UniverseDatabase
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.ui.components.RichTextCodec
import com.example.ui.screens.normalizeDayMillis
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class WidgetSnapshot(
    val userName: String,
    val todos: List<TodoTaskEntity>,
    val events: List<CalendarEventEntity>,
    val journals: List<JournalEntryEntity>,
    val notes: List<WritingEntryEntity>,
    val photos: List<MediaItemEntity>,
    val collectionCrossRefs: Map<Long, List<Long>>,
    val cachedInsight: CachedDailyInsight?
)

object WidgetSyncManager {
    private val widgetExceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + widgetExceptionHandler)

    fun launchSafeWidgetWork(block: suspend () -> Unit) {
        syncScope.launch {
            runCatching { block() }
        }
    }

    fun refreshAllWidgetsAsync(context: Context) {
        val appContext = context.applicationContext
        launchSafeWidgetWork {
            refreshWidgetsBlocking(appContext, PersuariWidgetType.entries.toSet())
        }
    }

    fun refreshTypesAsync(context: Context, vararg types: PersuariWidgetType) {
        val appContext = context.applicationContext
        val set = types.toSet()
        launchSafeWidgetWork {
            refreshWidgetsBlocking(appContext, set)
        }
    }

    fun refreshWidgetByIdAsync(context: Context, type: PersuariWidgetType, appWidgetId: Int) {
        val appContext = context.applicationContext
        launchSafeWidgetWork {
            val snapshot = loadSnapshot(appContext)
            val manager = AppWidgetManager.getInstance(appContext) ?: return@launchSafeWidgetWork
            renderWidget(appContext, manager, type, intArrayOf(appWidgetId), snapshot)
        }
    }

    suspend fun refreshWidgetsBlocking(
        context: Context,
        types: Set<PersuariWidgetType> = PersuariWidgetType.entries.toSet()
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext) ?: return@withContext
            val snapshot = loadSnapshot(appContext)
            types.forEach { type ->
                val ids = getWidgetIdsForType(appContext, manager, type)
                if (ids.isNotEmpty()) {
                    renderWidget(appContext, manager, type, ids, snapshot)
                }
            }
        }
    }

    fun getWidgetIdsForType(
        context: Context,
        manager: AppWidgetManager,
        type: PersuariWidgetType
    ): IntArray {
        val component = ComponentName(context, providerClassFor(type))
        return runCatching { manager.getAppWidgetIds(component) }.getOrDefault(intArrayOf())
    }

    fun providerClassFor(type: PersuariWidgetType): Class<*> = when (type) {
        PersuariWidgetType.CALENDAR -> PersuariCalendarWidgetProvider::class.java
        PersuariWidgetType.TODO -> PersuariTodoWidgetProvider::class.java
        PersuariWidgetType.GALLERY -> PersuariGalleryWidgetProvider::class.java
        PersuariWidgetType.JOURNAL -> PersuariJournalWidgetProvider::class.java
        PersuariWidgetType.LUNARI -> PersuariLunariWidgetProvider::class.java
        PersuariWidgetType.DAILY_INSIGHT -> PersuariDailyInsightWidgetProvider::class.java
    }

    fun getInstalledWidgetCount(context: Context, type: PersuariWidgetType): Int {
        val manager = AppWidgetManager.getInstance(context) ?: return 0
        return getWidgetIdsForType(context, manager, type).size
    }

    fun canRequestPinWidget(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return runCatching { manager.isRequestPinAppWidgetSupported }.getOrDefault(false)
    }

    fun requestPinWidget(context: Context, type: PersuariWidgetType): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context) ?: return false
        if (!runCatching { manager.isRequestPinAppWidgetSupported }.getOrDefault(false)) return false
        val provider = ComponentName(context, providerClassFor(type))
        return runCatching {
            manager.requestPinAppWidget(provider, Bundle(), null)
        }.getOrDefault(false)
    }

    fun resolveSizeClass(options: Bundle?): WidgetSizeClass {
        if (options == null) return WidgetSizeClass.MEDIUM
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
        return when {
            minW < 170 && minH < 140 -> WidgetSizeClass.SMALL
            minH >= 200 || (minW >= 260 && minH >= 150) -> WidgetSizeClass.LARGE
            else -> WidgetSizeClass.MEDIUM
        }
    }

    suspend fun loadSnapshot(context: Context): WidgetSnapshot = withContext(Dispatchers.IO) {
        val db = UniverseDatabase.getInstance(context.applicationContext)
        val profile = runCatching { db.userProfileDao().getProfileOnce() }.getOrNull()
        val todos = runCatching { db.todoTaskDao().getAllOnce() }.getOrDefault(emptyList())
            .sortedWith(
                compareBy<TodoTaskEntity> { it.isCompleted }
                    .thenBy { if (it.dueDateMillis == 0L) Long.MAX_VALUE else it.dueDateMillis }
                    .thenByDescending { it.createdAt }
            )
        val events = runCatching { db.calendarEventDao().getAllOnce() }.getOrDefault(emptyList())
            .sortedWith(compareBy<CalendarEventEntity> { it.dateMillis }.thenBy { it.timeLabel })
        val journals = runCatching { db.journalDao().getAllOnce() }.getOrDefault(emptyList())
            .filter { it.deletedAt == 0L && !it.isArchived }
            .sortedWith(compareByDescending<JournalEntryEntity> { it.isPinned }.thenByDescending { it.dateMillis })
        val notes = runCatching { db.writingDao().getAllOnce() }.getOrDefault(emptyList())
            .filter { it.deletedAt == 0L && !it.isArchived && it.type == WritingTypes.NOTE }
            .sortedWith(compareByDescending<WritingEntryEntity> { it.isPinned }.thenByDescending { it.updatedAt })
        val photos = runCatching { db.mediaDao().getAllOnce() }.getOrDefault(emptyList())
            .filter { it.type == MediaTypes.PHOTO }
            .sortedByDescending { it.createdAt }
        val crossRefs = runCatching { db.collectionDao().getAllCrossRefsOnce() }.getOrDefault(emptyList())
            .filter { it.itemType == MediaTypes.PHOTO }
            .groupBy({ it.collectionId }, { it.itemId })

        WidgetSnapshot(
            userName = profile?.displayName?.ifBlank { "Penjelajah Sunyi" } ?: "Penjelajah Sunyi",
            todos = todos,
            events = events,
            journals = journals,
            notes = notes,
            photos = photos,
            collectionCrossRefs = crossRefs,
            cachedInsight = WidgetPreferencesStore.loadCachedInsight(context)
        )
    }

    /**
     * Builds an honest, grounded daily insight strictly from the user's real stored data.
     * Never invents fake events or fake tasks.
     */
    fun computeLocalGroundedInsight(snapshot: WidgetSnapshot): CachedDailyInsight {
        val todayStart = normalizeDayMillis(System.currentTimeMillis())
        val todayEvents = snapshot.events.filter { normalizeDayMillis(it.dateMillis) == todayStart }
        val activeTodos = snapshot.todos.filter { !it.isCompleted }
        val highPriorityTodo = activeTodos.firstOrNull { it.priority == "TINGGI" } ?: activeTodos.firstOrNull()
        val latestJournal = snapshot.journals.firstOrNull()
        val daySinceJournal = latestJournal?.let {
            ((System.currentTimeMillis() - it.dateMillis) / 86_400_000L).toInt().coerceAtLeast(0)
        }

        val headline: String
        val detail: String
        val prompt: String

        when {
            todayEvents.isNotEmpty() && activeTodos.isNotEmpty() -> {
                val firstEv = todayEvents.first()
                val timePart = if (firstEv.timeLabel.isNotBlank()) " (${firstEv.timeLabel})" else ""
                headline = "${todayEvents.size} agenda hari ini • ${activeTodos.size} tugas aktif"
                detail = "Agenda terdekat: ${firstEv.title}$timePart. Mulai dari tugas \"${highPriorityTodo?.title.orEmpty()}\" agar ritme hari terasa ringan."
                prompt = "Refleksi singkat: satu hal apa yang ingin kamu selesaikan dengan tenang hari ini?"
            }
            todayEvents.isNotEmpty() -> {
                val firstEv = todayEvents.first()
                val timePart = if (firstEv.timeLabel.isNotBlank()) " pukul ${firstEv.timeLabel}" else ""
                headline = "${todayEvents.size} agenda terjadwal hari ini"
                detail = "Fokus utama: ${firstEv.title}$timePart. Sisihkan jeda 10 menit sebelum agenda dimulai."
                prompt = "Catat persiapan singkat atau perasaanmu menjelang agenda hari ini."
            }
            activeTodos.isNotEmpty() -> {
                headline = "${activeTodos.size} tugas menunggu diselesaikan"
                detail = "Prioritas berikutnya: \"${highPriorityTodo?.title.orEmpty()}\". Kerjakan dalam blok fokus 20 menit lalu beri dirimu jeda."
                prompt = "Apakah ada tugas yang bisa disederhanakan hari ini?"
            }
            latestJournal != null && (daySinceJournal ?: 0) >= 2 -> {
                headline = "Ruang hari ini masih lapang"
                detail = "Belum ada agenda atau tugas aktif tercatat. Terakhir kamu menulis jurnal \"$daySinceJournal hari lalu\"."
                prompt = "Ingin melanjutkan refleksi di jurnal \"${latestJournal.title.ifBlank { "terakhir" }}\"?"
            }
            else -> {
                headline = "Hari ini siap diisi dengan tenang"
                detail = "Belum ada jadwal padat di kalender atau tugas mendesak. Gunakan waktumu untuk jeda atau menulis pikiran singkat."
                prompt = "Apa satu hal kecil yang paling kamu syukuri hari ini?"
            }
        }

        val fingerprint = buildFingerprint(snapshot, todayStart)
        return CachedDailyInsight(
            headline = headline,
            detail = detail,
            reflectionPrompt = prompt,
            dataFingerprint = fingerprint,
            isAiGenerated = false,
            generatedAtMillis = System.currentTimeMillis()
        )
    }

    /**
     * Manually refreshes Daily Insight via Firebase AI Logic (Gemini) ONLY when user triggers
     * an insight refresh from inside the app. Falls back gracefully to [computeLocalGroundedInsight].
     */
    suspend fun generateAiDailyInsight(context: Context): CachedDailyInsight = withContext(Dispatchers.IO) {
        val snapshot = loadSnapshot(context)
        val fallback = computeLocalGroundedInsight(snapshot)
        val todayStart = normalizeDayMillis(System.currentTimeMillis())
        val todayEvents = snapshot.events.filter { normalizeDayMillis(it.dateMillis) == todayStart }
        val activeTodos = snapshot.todos.filter { !it.isCompleted }.take(4)
        val latestJournalTitle = snapshot.journals.firstOrNull()?.title?.take(48).orEmpty()
        val locale = Locale.forLanguageTag("id-ID")
        val todayLabel = SimpleDateFormat("EEEE, d MMMM yyyy", locale).format(Date())

        val promptContext = buildString {
            appendLine("Tanggal: $todayLabel")
            appendLine("Nama pengguna: ${snapshot.userName}")
            appendLine("Jumlah agenda hari ini: ${todayEvents.size}")
            todayEvents.take(3).forEach { ev ->
                appendLine("- Agenda: ${ev.title} (${ev.timeLabel.ifBlank { "tanpa jam" }})")
            }
            appendLine("Jumlah tugas aktif: ${snapshot.todos.count { !it.isCompleted }}")
            activeTodos.forEach { t ->
                appendLine("- Tugas [${t.priority}]: ${t.title}")
            }
            if (latestJournalTitle.isNotBlank()) {
                appendLine("Judul jurnal terbaru: $latestJournalTitle")
            }
        }

        val aiResult = runCatching {
            com.example.ai.AppCheckConfig.withTokenRetry(context) {
                withTimeout(14_000L) {
                    val model = Firebase.ai.generativeModel(
                        modelName = "gemini-3.5-flash-lite",
                        generationConfig = generationConfig {
                            thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                            maxOutputTokens = 260
                        }
                    )
                    val response = model.generateContent(
                    """
                    Kamu adalah Lunari, sahabat AI di Persuari.
                    Berdasarkan HANYA data nyata di bawah (DILARANG mengarang jadwal/tugas yang tidak ada!), buat insight harian ringkas dalam Bahasa Indonesia dengan format JSON persis:
                    {"headline":"maks 45 karakter","detail":"1-2 kalimat praktis maks 135 karakter","prompt":"1 pertanyaan refleksi maks 90 karakter"}

                    Data Pengguna:
                    $promptContext
                    """.trimIndent()
                )
                val rawText = response.text.orEmpty()
                val startIdx = rawText.indexOf('{')
                val endIdx = rawText.lastIndexOf('}')
                if (startIdx >= 0 && endIdx > startIdx) {
                    val json = JSONObject(rawText.substring(startIdx, endIdx + 1))
                    val headline = json.optString("headline").trim()
                    val detail = json.optString("detail").trim()
                    val prompt = json.optString("prompt").trim()
                    if (headline.isNotBlank() && detail.isNotBlank()) {
                        CachedDailyInsight(
                            headline = headline,
                            detail = detail,
                            reflectionPrompt = prompt.ifBlank { fallback.reflectionPrompt },
                            dataFingerprint = buildFingerprint(snapshot, todayStart),
                            isAiGenerated = true,
                            generatedAtMillis = System.currentTimeMillis()
                        )
                    } else null
                } else null
                }
            }
        }.getOrNull()

        val chosen = aiResult ?: fallback
        WidgetPreferencesStore.saveCachedInsight(context, chosen)
        refreshTypesAsync(context, PersuariWidgetType.DAILY_INSIGHT, PersuariWidgetType.LUNARI)
        chosen
    }

    private fun buildFingerprint(snapshot: WidgetSnapshot, todayStart: Long): String {
        val todayEventsCount = snapshot.events.count { normalizeDayMillis(it.dateMillis) == todayStart }
        val activeTodoCount = snapshot.todos.count { !it.isCompleted }
        val topTodoTitle = snapshot.todos.firstOrNull { !it.isCompleted }?.title.orEmpty()
        val topJournalId = snapshot.journals.firstOrNull()?.id ?: 0L
        return "$todayStart|$todayEventsCount|$activeTodoCount|$topTodoTitle|$topJournalId"
    }

    private fun renderWidget(
        context: Context,
        manager: AppWidgetManager,
        type: PersuariWidgetType,
        appWidgetIds: IntArray,
        snapshot: WidgetSnapshot
    ) {
        when (type) {
            PersuariWidgetType.CALENDAR ->
                PersuariCalendarWidgetProvider.updateWidgets(context, manager, appWidgetIds, snapshot)
            PersuariWidgetType.TODO ->
                PersuariTodoWidgetProvider.updateWidgets(context, manager, appWidgetIds, snapshot)
            PersuariWidgetType.GALLERY ->
                PersuariGalleryWidgetProvider.updateWidgets(context, manager, appWidgetIds, snapshot)
            PersuariWidgetType.JOURNAL ->
                PersuariJournalWidgetProvider.updateWidgets(context, manager, appWidgetIds, snapshot)
            PersuariWidgetType.LUNARI ->
                PersuariLunariWidgetProvider.updateWidgets(context, manager, appWidgetIds, snapshot)
            PersuariWidgetType.DAILY_INSIGHT ->
                PersuariDailyInsightWidgetProvider.updateWidgets(context, manager, appWidgetIds, snapshot)
        }
    }

    fun snippetPlainText(richBody: String, maxChars: Int = 110): String {
        val clean = RichTextCodec.toPlainText(richBody).replace('\n', ' ').trim()
        return if (clean.length <= maxChars) clean else clean.take(maxChars - 1).trimEnd() + "…"
    }

    fun buildGreetingForTimeOfDay(displayName: String): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val firstWord = displayName.trim().split(" ").firstOrNull().orEmpty().ifBlank { "Sahabat" }
        return when {
            hour < 11 -> "Selamat pagi, $firstWord"
            hour < 15 -> "Selamat siang, $firstWord"
            hour < 19 -> "Selamat sore, $firstWord"
            else -> "Selamat malam, $firstWord"
        }
    }
}

class PersuariWidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val pendingResult: BroadcastReceiver.PendingResult? = goAsync()
            WidgetSyncManager.launchSafeWidgetWork {
                try {
                    WidgetSyncManager.refreshWidgetsBlocking(context.applicationContext)
                } finally {
                    pendingResult?.finish()
                }
            }
        }
    }
}

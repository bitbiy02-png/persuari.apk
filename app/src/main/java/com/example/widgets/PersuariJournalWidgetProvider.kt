package com.example.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.content.ExploreCatalog
import com.example.data.local.WritingTypes
import com.example.ui.navigation.LibrarySections
import com.example.ui.navigation.Routes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class PersuariJournalWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending: android.content.BroadcastReceiver.PendingResult? = goAsync()
        WidgetSyncManager.launchSafeWidgetWork {
            try {
                val snapshot = WidgetSyncManager.loadSnapshot(context)
                updateWidgets(context, appWidgetManager, appWidgetIds, snapshot)
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pending: android.content.BroadcastReceiver.PendingResult? = goAsync()
        WidgetSyncManager.launchSafeWidgetWork {
            try {
                val snapshot = WidgetSyncManager.loadSnapshot(context)
                updateWidgets(context, appWidgetManager, intArrayOf(appWidgetId), snapshot)
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        WidgetPreferencesStore.clearWidgetIds(context, appWidgetIds)
    }

    companion object {
        private val idLocale = Locale.forLanguageTag("id-ID")

        fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
            snapshot: WidgetSnapshot
        ) {
            val dayIdx = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % ExploreCatalog.dailyReflections.size
            val dailyQuote = ExploreCatalog.dailyReflections[dayIdx]

            appWidgetIds.forEach { widgetId ->
                val config = WidgetPreferencesStore.loadForWidgetId(context, widgetId, PersuariWidgetType.JOURNAL)
                val palette = WidgetBitmapRenderer.resolvePalette(config)
                val sizeClass = WidgetSyncManager.resolveSizeClass(manager.getAppWidgetOptions(widgetId))

                val rv = RemoteViews(context.packageName, R.layout.widget_journal)
                val bgBitmap = WidgetBitmapRenderer.renderCardBackgroundBitmap(
                    context = context,
                    config = config,
                    widthPx = 460,
                    heightPx = if (sizeClass == WidgetSizeClass.LARGE) 340 else 240
                )
                rv.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

                val badgeLabel: String
                val dateLabel: String
                val entryTitle: String
                val entryBodyPlain: String
                val openRoute: String
                val createRoute: String

                when (config.journalContentMode) {
                    WidgetJournalContentMode.PIKIRAN_HARI_INI -> {
                        badgeLabel = "PIKIRAN HARI INI"
                        dateLabel = SimpleDateFormat("d MMM yyyy", idLocale).format(Date())
                        entryTitle = "Renungan Hari Ini"
                        entryBodyPlain = "“$dailyQuote”"
                        openRoute = Routes.HOME
                        createRoute = Routes.journalEditor(0L)
                    }
                    WidgetJournalContentMode.LATEST_NOTE -> {
                        val note = snapshot.notes.firstOrNull()
                        badgeLabel = "CATATAN"
                        if (note != null) {
                            dateLabel = SimpleDateFormat("d MMM", idLocale).format(Date(note.updatedAt))
                            entryTitle = note.title.ifBlank { "Catatan Tanpa Judul" }
                            entryBodyPlain = WidgetSyncManager.snippetPlainText(note.body, 130)
                                .ifBlank { note.subtitle.ifBlank { "Catatan pribadi tersimpan aman." } }
                            openRoute = Routes.articleReader(note.id)
                        } else {
                            dateLabel = "Hari Ini"
                            entryTitle = "Belum ada catatan"
                            entryBodyPlain = "Ketuk + Baru untuk menulis catatan pertamamu di Persuari."
                            openRoute = Routes.NOTES_DASHBOARD
                        }
                        createRoute = Routes.writingEditor(WritingTypes.NOTE, 0L)
                    }
                    WidgetJournalContentMode.FAVORITE_JOURNAL,
                    WidgetJournalContentMode.LATEST_JOURNAL -> {
                        val journal = if (config.journalContentMode == WidgetJournalContentMode.FAVORITE_JOURNAL) {
                            snapshot.journals.firstOrNull { it.isFavorite } ?: snapshot.journals.firstOrNull()
                        } else {
                            snapshot.journals.firstOrNull()
                        }
                        badgeLabel = if (config.journalContentMode == WidgetJournalContentMode.FAVORITE_JOURNAL) {
                            "JURNAL FAVORIT"
                        } else {
                            "JURNAL"
                        }
                        if (journal != null) {
                            dateLabel = SimpleDateFormat("d MMM yyyy", idLocale).format(Date(journal.dateMillis))
                            entryTitle = journal.title.ifBlank { "Jurnal Harian" }
                            entryBodyPlain = WidgetSyncManager.snippetPlainText(journal.body, 130)
                                .ifBlank { "Refleksi pribadi tersimpan lokal." }
                            openRoute = Routes.journalDetail(journal.id)
                        } else {
                            dateLabel = "Hari Ini"
                            entryTitle = "Pikiran & Jurnal"
                            entryBodyPlain = "“$dailyQuote”"
                            openRoute = Routes.librarySection(LibrarySections.JOURNAL)
                        }
                        createRoute = Routes.journalEditor(0L)
                    }
                }

                // Strict Privacy Protection: Never expose sensitive personal journal/note body
                // unless user explicitly enables preview (or mode is public Pikiran Hari Ini quote).
                val isSensitiveMode = config.journalContentMode != WidgetJournalContentMode.PIKIRAN_HARI_INI
                val isPrivacyMasked = isSensitiveMode && config.privacyHideSensitiveText

                val visibleTitle = if (isPrivacyMasked) {
                    "Catatan Pribadi Terjaga"
                } else {
                    entryTitle
                }
                val visibleBody = if (isPrivacyMasked) {
                    "Pratinjau isi jurnal disembunyikan demi privasi.\nKetuk kartu untuk membaca di Persuari."
                } else {
                    entryBodyPlain
                }

                rv.setViewVisibility(R.id.journal_header_row, if (config.showHeader) View.VISIBLE else View.GONE)
                rv.setTextViewText(R.id.journal_mode_badge, badgeLabel)
                rv.setTextColor(R.id.journal_mode_badge, palette.accentColor)
                rv.setTextViewText(R.id.journal_date, if (config.showMetadata) dateLabel else "")
                rv.setTextColor(R.id.journal_date, palette.textSecondary)
                rv.setTextColor(R.id.journal_btn_new, palette.accentColor)

                val titleBitmap = WidgetBitmapRenderer.renderStyledTextBitmap(
                    context = context,
                    text = visibleTitle,
                    fontStyle = config.fontStyle,
                    textColor = palette.textPrimary,
                    textSizeSp = if (sizeClass == WidgetSizeClass.SMALL) 13.5f else 15.5f,
                    maxWidthPx = 460,
                    maxLines = 2
                )
                rv.setImageViewBitmap(R.id.journal_title_image, titleBitmap)
                rv.setViewVisibility(R.id.journal_title_text, View.GONE)

                rv.setTextViewText(R.id.journal_body_text, visibleBody)
                rv.setTextColor(R.id.journal_body_text, palette.textSecondary)
                rv.setViewVisibility(
                    R.id.journal_footer_hint,
                    if (sizeClass == WidgetSizeClass.SMALL) View.GONE else View.VISIBLE
                )
                rv.setTextViewText(
                    R.id.journal_footer_hint,
                    if (isPrivacyMasked) "Mode Privasi Aktif • Atur di Persuari Widgets"
                    else "Ketuk untuk membuka di Persuari"
                )
                rv.setTextColor(R.id.journal_footer_hint, palette.accentColor)

                val openEntryPending = WidgetDeepLinks.pendingActivity(
                    context = context,
                    requestCode = 40_000 + widgetId,
                    intent = WidgetDeepLinks.buildOpenRouteIntent(context, openRoute, "journal_widget")
                )
                val newEntryPending = WidgetDeepLinks.pendingActivity(
                    context = context,
                    requestCode = 41_000 + widgetId,
                    intent = WidgetDeepLinks.buildOpenRouteIntent(context, createRoute, "journal_widget_new")
                )
                rv.setOnClickPendingIntent(R.id.widget_root, openEntryPending)
                rv.setOnClickPendingIntent(R.id.journal_btn_new, newEntryPending)

                manager.updateAppWidget(widgetId, rv)
            }
        }
    }
}

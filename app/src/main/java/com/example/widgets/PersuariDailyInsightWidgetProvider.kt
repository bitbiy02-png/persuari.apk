package com.example.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.ui.navigation.Routes
import com.example.ui.screens.normalizeDayMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PersuariDailyInsightWidgetProvider : AppWidgetProvider() {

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

        fun resolveGroundedDisplayInsight(
            config: WidgetConfig,
            snapshot: WidgetSnapshot
        ): CachedDailyInsight {
            val local = WidgetSyncManager.computeLocalGroundedInsight(snapshot)
            val cached = snapshot.cachedInsight
            val base = if (cached != null &&
                cached.isAiGenerated &&
                cached.dataFingerprint == local.dataFingerprint &&
                cached.headline.isNotBlank() &&
                cached.detail.isNotBlank()
            ) {
                cached
            } else {
                local
            }

            if (!config.privacyHideSensitiveText) {
                return base
            }

            val todayStart = normalizeDayMillis(System.currentTimeMillis())
            val todayEventsCount = snapshot.events.count { normalizeDayMillis(it.dateMillis) == todayStart }
            val activeTodoCount = snapshot.todos.count { !it.isCompleted }
            val safeHeadline = when {
                todayEventsCount > 0 && activeTodoCount > 0 ->
                    "$todayEventsCount agenda • $activeTodoCount tugas aktif"
                todayEventsCount > 0 ->
                    "$todayEventsCount agenda terjadwal hari ini"
                activeTodoCount > 0 ->
                    "$activeTodoCount tugas aktif menunggu"
                else ->
                    "Ritme hari ini masih tenang"
            }
            val safeDetail = if (todayEventsCount > 0 || activeTodoCount > 0) {
                "Detail judul jadwal dan tugas disembunyikan demi privasi layar utama. Ketuk untuk membuka ringkasan lengkap di Persuari."
            } else {
                "Belum ada jadwal padat tercatat. Gunakan ruang lapang ini untuk jeda atau menulis catatan baru."
            }
            return base.copy(
                headline = safeHeadline,
                detail = safeDetail
            )
        }

        fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
            snapshot: WidgetSnapshot
        ) {
            val dateLabel = SimpleDateFormat("EEE, d MMM", idLocale).format(Date())

            appWidgetIds.forEach { widgetId ->
                val config = WidgetPreferencesStore.loadForWidgetId(context, widgetId, PersuariWidgetType.DAILY_INSIGHT)
                val palette = WidgetBitmapRenderer.resolvePalette(config)
                val sizeClass = WidgetSyncManager.resolveSizeClass(manager.getAppWidgetOptions(widgetId))
                val insight = resolveGroundedDisplayInsight(config, snapshot)

                val rv = RemoteViews(context.packageName, R.layout.widget_daily_insight)
                val bgBitmap = WidgetBitmapRenderer.renderCardBackgroundBitmap(
                    context = context,
                    config = config,
                    widthPx = 460,
                    heightPx = if (sizeClass == WidgetSizeClass.LARGE) 320 else 235
                )
                rv.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

                rv.setViewVisibility(R.id.insight_header_row, if (config.showHeader) View.VISIBLE else View.GONE)
                rv.setTextViewText(
                    R.id.insight_badge,
                    if (insight.isAiGenerated) "LUNARI AI INSIGHT" else "AI DAILY INSIGHT"
                )
                rv.setTextColor(R.id.insight_badge, palette.accentColor)
                rv.setTextViewText(R.id.insight_date, if (config.showMetadata) dateLabel else "")
                rv.setTextColor(R.id.insight_date, palette.textSecondary)
                rv.setTextColor(R.id.insight_btn_ask, palette.accentColor)

                rv.setTextViewText(R.id.insight_headline, insight.headline)
                rv.setTextColor(R.id.insight_headline, palette.textPrimary)

                rv.setTextViewText(R.id.insight_detail, insight.detail)
                rv.setTextColor(R.id.insight_detail, palette.textSecondary)

                val showPrompt = sizeClass != WidgetSizeClass.SMALL && insight.reflectionPrompt.isNotBlank()
                rv.setViewVisibility(R.id.insight_prompt, if (showPrompt) View.VISIBLE else View.GONE)
                if (showPrompt) {
                    rv.setTextViewText(R.id.insight_prompt, insight.reflectionPrompt)
                    rv.setTextColor(R.id.insight_prompt, palette.accentColor)
                }

                val openProductivityPending = WidgetDeepLinks.pendingActivity(
                    context = context,
                    requestCode = 60_000 + widgetId,
                    intent = WidgetDeepLinks.buildOpenRouteIntent(
                        context,
                        Routes.PRODUCTIVITY,
                        "daily_insight_widget"
                    )
                )
                val openChatPending = WidgetDeepLinks.pendingActivity(
                    context = context,
                    requestCode = 61_000 + widgetId,
                    intent = WidgetDeepLinks.buildOpenLunariChatIntent(context, "daily_insight_chat")
                )

                rv.setOnClickPendingIntent(R.id.widget_root, openProductivityPending)
                rv.setOnClickPendingIntent(R.id.insight_btn_ask, openChatPending)

                manager.updateAppWidget(widgetId, rv)
            }
        }
    }
}

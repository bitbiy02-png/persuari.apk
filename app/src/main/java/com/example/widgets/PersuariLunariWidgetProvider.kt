package com.example.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.content.ExploreCatalog
import com.example.ui.navigation.Routes
import com.example.ui.screens.normalizeDayMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class PersuariLunariWidgetProvider : AppWidgetProvider() {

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
        fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
            snapshot: WidgetSnapshot
        ) {
            val todayStart = normalizeDayMillis(System.currentTimeMillis())
            val todayEventsCount = snapshot.events.count { normalizeDayMillis(it.dateMillis) == todayStart }
            val activeTodoCount = snapshot.todos.count { !it.isCompleted }
            val dayIdx = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % ExploreCatalog.dailyReflections.size
            val dailyReflection = ExploreCatalog.dailyReflections[dayIdx]

            appWidgetIds.forEach { widgetId ->
                val config = WidgetPreferencesStore.loadForWidgetId(context, widgetId, PersuariWidgetType.LUNARI)
                val palette = WidgetBitmapRenderer.resolvePalette(config)
                val sizeClass = WidgetSyncManager.resolveSizeClass(manager.getAppWidgetOptions(widgetId))

                val rv = RemoteViews(context.packageName, R.layout.widget_lunari)
                val bgBitmap = WidgetBitmapRenderer.renderCardBackgroundBitmap(
                    context = context,
                    config = config,
                    widthPx = 460,
                    heightPx = if (sizeClass == WidgetSizeClass.LARGE) 300 else 220
                )
                rv.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

                val mascotBitmap = WidgetBitmapRenderer.renderLunariMascotBitmap(
                    context = context,
                    moodPreset = config.lunariMoodPreset,
                    sizePx = if (sizeClass == WidgetSizeClass.SMALL) 136 else 176
                )
                rv.setImageViewBitmap(R.id.lunari_mascot_image, mascotBitmap)

                rv.setTextViewText(R.id.lunari_mood_badge, config.lunariMoodPreset.label)
                rv.setTextColor(R.id.lunari_mood_badge, palette.accentColor)
                rv.setViewVisibility(
                    R.id.lunari_mood_badge,
                    if (sizeClass == WidgetSizeClass.SMALL) View.GONE else View.VISIBLE
                )

                val greeting = WidgetSyncManager.buildGreetingForTimeOfDay(snapshot.userName)
                rv.setTextViewText(R.id.lunari_greeting, greeting)
                rv.setTextColor(R.id.lunari_greeting, palette.textPrimary)

                val companionMessage = when (config.lunariMoodPreset) {
                    WidgetLunariMoodPreset.SLEEPING -> "Malam tenang menanti. Istirahatkan pikiranmu sejenak bersama Persuari."
                    WidgetLunariMoodPreset.THINKING -> dailyReflection
                    WidgetLunariMoodPreset.EXCITED -> if (activeTodoCount > 0) {
                        "Semangat melangkah! Ada $activeTodoCount tugas aktif yang bisa kita cicil hari ini."
                    } else {
                        "Energi hari ini terasa cerah—siap merangkai ide atau kenangan baru?"
                    }
                    WidgetLunariMoodPreset.HAPPY -> dailyReflection
                    WidgetLunariMoodPreset.IDLE,
                    WidgetLunariMoodPreset.GREETING -> if (todayEventsCount > 0 || activeTodoCount > 0) {
                        "Aku siap menemanimu merapikan hari dan menjaga ritme catatanmu."
                    } else {
                        dailyReflection
                    }
                }
                rv.setTextViewText(R.id.lunari_message, companionMessage)
                rv.setTextColor(R.id.lunari_message, palette.textSecondary)

                val agendaCue = when {
                    todayEventsCount > 0 && activeTodoCount > 0 ->
                        "$todayEventsCount agenda hari ini • $activeTodoCount tugas aktif"
                    todayEventsCount > 0 ->
                        "$todayEventsCount agenda terjadwal hari ini"
                    activeTodoCount > 0 ->
                        "$activeTodoCount tugas aktif menunggu"
                    snapshot.journals.isNotEmpty() ->
                        "${snapshot.journals.size} jurnal tersimpan di Persuari"
                    else ->
                        "Ruang amanmu siap untuk catatan baru"
                }

                if (config.showMetadata && sizeClass != WidgetSizeClass.SMALL) {
                    rv.setViewVisibility(R.id.lunari_agenda_cue, View.VISIBLE)
                    rv.setTextViewText(R.id.lunari_agenda_cue, agendaCue)
                    rv.setTextColor(R.id.lunari_agenda_cue, palette.accentColor)
                } else {
                    rv.setViewVisibility(R.id.lunari_agenda_cue, View.GONE)
                }

                rv.setTextColor(R.id.lunari_btn_chat, palette.accentColor)
                rv.setTextColor(R.id.lunari_btn_open, palette.textPrimary)
                rv.setViewVisibility(
                    R.id.lunari_btn_open,
                    if (sizeClass == WidgetSizeClass.SMALL) View.GONE else View.VISIBLE
                )

                val chatPending = WidgetDeepLinks.pendingActivity(
                    context = context,
                    requestCode = 50_000 + widgetId,
                    intent = WidgetDeepLinks.buildOpenLunariChatIntent(context, "lunari_widget")
                )
                val openHomePending = WidgetDeepLinks.pendingActivity(
                    context = context,
                    requestCode = 51_000 + widgetId,
                    intent = WidgetDeepLinks.buildOpenRouteIntent(context, Routes.HOME, "lunari_widget_home")
                )
                rv.setOnClickPendingIntent(R.id.lunari_btn_chat, chatPending)
                rv.setOnClickPendingIntent(R.id.lunari_mascot_col, chatPending)
                rv.setOnClickPendingIntent(R.id.lunari_btn_open, openHomePending)
                rv.setOnClickPendingIntent(R.id.widget_root, openHomePending)

                manager.updateAppWidget(widgetId, rv)
            }
        }
    }
}

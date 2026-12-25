package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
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
import java.util.Calendar
import java.util.Date
import java.util.Locale

class PersuariCalendarWidgetProvider : AppWidgetProvider() {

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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        when (action) {
            ACTION_PREV_MONTH -> {
                val cur = WidgetPreferencesStore.getCalendarMonthOffset(context, widgetId)
                WidgetPreferencesStore.setCalendarMonthOffset(context, widgetId, cur - 1)
                refreshSingle(context, widgetId)
            }
            ACTION_NEXT_MONTH -> {
                val cur = WidgetPreferencesStore.getCalendarMonthOffset(context, widgetId)
                WidgetPreferencesStore.setCalendarMonthOffset(context, widgetId, cur + 1)
                refreshSingle(context, widgetId)
            }
            ACTION_RESET_TODAY -> {
                WidgetPreferencesStore.setCalendarMonthOffset(context, widgetId, 0)
                WidgetPreferencesStore.setCalendarSelectedDayMillis(
                    context,
                    widgetId,
                    normalizeDayMillis(System.currentTimeMillis())
                )
                refreshSingle(context, widgetId)
            }
            ACTION_SELECT_DAY -> {
                val dayMillis = intent.getLongExtra(EXTRA_DAY_MILLIS, 0L)
                if (dayMillis > 0L) {
                    WidgetPreferencesStore.setCalendarSelectedDayMillis(context, widgetId, dayMillis)
                    refreshSingle(context, widgetId)
                }
            }
        }
    }

    private fun refreshSingle(context: Context, widgetId: Int) {
        val pending: android.content.BroadcastReceiver.PendingResult? = goAsync()
        WidgetSyncManager.launchSafeWidgetWork {
            try {
                val manager = AppWidgetManager.getInstance(context) ?: return@launchSafeWidgetWork
                val snapshot = WidgetSyncManager.loadSnapshot(context)
                updateWidgets(context, manager, intArrayOf(widgetId), snapshot)
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        const val ACTION_PREV_MONTH = "com.example.widgets.ACTION_CALENDAR_PREV_MONTH"
        const val ACTION_NEXT_MONTH = "com.example.widgets.ACTION_CALENDAR_NEXT_MONTH"
        const val ACTION_RESET_TODAY = "com.example.widgets.ACTION_CALENDAR_TODAY"
        const val ACTION_SELECT_DAY = "com.example.widgets.ACTION_CALENDAR_SELECT_DAY"
        const val EXTRA_DAY_MILLIS = "extra_day_millis"

        private val idLocale = Locale.forLanguageTag("id-ID")

        private val cellIds = intArrayOf(
            R.id.cal_cell_0, R.id.cal_cell_1, R.id.cal_cell_2, R.id.cal_cell_3, R.id.cal_cell_4, R.id.cal_cell_5, R.id.cal_cell_6,
            R.id.cal_cell_7, R.id.cal_cell_8, R.id.cal_cell_9, R.id.cal_cell_10, R.id.cal_cell_11, R.id.cal_cell_12, R.id.cal_cell_13,
            R.id.cal_cell_14, R.id.cal_cell_15, R.id.cal_cell_16, R.id.cal_cell_17, R.id.cal_cell_18, R.id.cal_cell_19, R.id.cal_cell_20,
            R.id.cal_cell_21, R.id.cal_cell_22, R.id.cal_cell_23, R.id.cal_cell_24, R.id.cal_cell_25, R.id.cal_cell_26, R.id.cal_cell_27,
            R.id.cal_cell_28, R.id.cal_cell_29, R.id.cal_cell_30, R.id.cal_cell_31, R.id.cal_cell_32, R.id.cal_cell_33, R.id.cal_cell_34,
            R.id.cal_cell_35, R.id.cal_cell_36, R.id.cal_cell_37, R.id.cal_cell_38, R.id.cal_cell_39, R.id.cal_cell_40, R.id.cal_cell_41
        )
        private val dayTextIds = intArrayOf(
            R.id.cal_day_0, R.id.cal_day_1, R.id.cal_day_2, R.id.cal_day_3, R.id.cal_day_4, R.id.cal_day_5, R.id.cal_day_6,
            R.id.cal_day_7, R.id.cal_day_8, R.id.cal_day_9, R.id.cal_day_10, R.id.cal_day_11, R.id.cal_day_12, R.id.cal_day_13,
            R.id.cal_day_14, R.id.cal_day_15, R.id.cal_day_16, R.id.cal_day_17, R.id.cal_day_18, R.id.cal_day_19, R.id.cal_day_20,
            R.id.cal_day_21, R.id.cal_day_22, R.id.cal_day_23, R.id.cal_day_24, R.id.cal_day_25, R.id.cal_day_26, R.id.cal_day_27,
            R.id.cal_day_28, R.id.cal_day_29, R.id.cal_day_30, R.id.cal_day_31, R.id.cal_day_32, R.id.cal_day_33, R.id.cal_day_34,
            R.id.cal_day_35, R.id.cal_day_36, R.id.cal_day_37, R.id.cal_day_38, R.id.cal_day_39, R.id.cal_day_40, R.id.cal_day_41
        )
        private val dotIds = intArrayOf(
            R.id.cal_dot_0, R.id.cal_dot_1, R.id.cal_dot_2, R.id.cal_dot_3, R.id.cal_dot_4, R.id.cal_dot_5, R.id.cal_dot_6,
            R.id.cal_dot_7, R.id.cal_dot_8, R.id.cal_dot_9, R.id.cal_dot_10, R.id.cal_dot_11, R.id.cal_dot_12, R.id.cal_dot_13,
            R.id.cal_dot_14, R.id.cal_dot_15, R.id.cal_dot_16, R.id.cal_dot_17, R.id.cal_dot_18, R.id.cal_dot_19, R.id.cal_dot_20,
            R.id.cal_dot_21, R.id.cal_dot_22, R.id.cal_dot_23, R.id.cal_dot_24, R.id.cal_dot_25, R.id.cal_dot_26, R.id.cal_dot_27,
            R.id.cal_dot_28, R.id.cal_dot_29, R.id.cal_dot_30, R.id.cal_dot_31, R.id.cal_dot_32, R.id.cal_dot_33, R.id.cal_dot_34,
            R.id.cal_dot_35, R.id.cal_dot_36, R.id.cal_dot_37, R.id.cal_dot_38, R.id.cal_dot_39, R.id.cal_dot_40, R.id.cal_dot_41
        )
        private val weekdayIds = intArrayOf(
            R.id.cal_wd_0, R.id.cal_wd_1, R.id.cal_wd_2, R.id.cal_wd_3, R.id.cal_wd_4, R.id.cal_wd_5, R.id.cal_wd_6
        )

        fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
            snapshot: WidgetSnapshot
        ) {
            val todayMillis = normalizeDayMillis(System.currentTimeMillis())
            val eventDays = snapshot.events.map { normalizeDayMillis(it.dateMillis) }.toSet()
            val todoDays = snapshot.todos
                .filter { !it.isCompleted && it.dueDateMillis > 0L }
                .map { normalizeDayMillis(it.dueDateMillis) }
                .toSet()

            appWidgetIds.forEach { widgetId ->
                val config = WidgetPreferencesStore.loadForWidgetId(context, widgetId, PersuariWidgetType.CALENDAR)
                val palette = WidgetBitmapRenderer.resolvePalette(config)
                val sizeClass = WidgetSyncManager.resolveSizeClass(manager.getAppWidgetOptions(widgetId))

                val monthOffset = WidgetPreferencesStore.getCalendarMonthOffset(context, widgetId)
                val monthCal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    add(Calendar.MONTH, monthOffset)
                }

                val storedSelected = WidgetPreferencesStore.getCalendarSelectedDayMillis(context, widgetId)
                val selectedDayMillis = if (storedSelected > 0L) storedSelected else todayMillis

                val rv = RemoteViews(context.packageName, R.layout.widget_calendar)

                val bgBitmap = WidgetBitmapRenderer.renderCardBackgroundBitmap(
                    context = context,
                    config = config,
                    widthPx = 460,
                    heightPx = if (sizeClass == WidgetSizeClass.LARGE) 400 else 320
                )
                rv.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

                val monthTitle = SimpleDateFormat("MMMM yyyy", idLocale)
                    .format(monthCal.time)
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(idLocale) else it.toString() }
                rv.setTextViewText(R.id.cal_month_title, monthTitle)
                rv.setTextColor(R.id.cal_month_title, palette.textPrimary)
                rv.setTextColor(R.id.cal_btn_today, palette.accentColor)
                rv.setInt(R.id.cal_btn_prev, "setColorFilter", palette.textPrimary)
                rv.setInt(R.id.cal_btn_next, "setColorFilter", palette.textPrimary)
                rv.setViewVisibility(R.id.cal_header_row, if (config.showHeader) View.VISIBLE else View.GONE)

                weekdayIds.forEach { wdId ->
                    rv.setTextColor(wdId, palette.textSecondary)
                }

                val firstDayOfWeek = monthCal.get(Calendar.DAY_OF_WEEK)
                val leadingOffset = (firstDayOfWeek - Calendar.MONDAY + 7) % 7
                val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val showSixthRow = (leadingOffset + daysInMonth) > 35
                rv.setViewVisibility(R.id.cal_row_5, if (showSixthRow) View.VISIBLE else View.GONE)

                for (i in 0 until 42) {
                    val dayNum = i - leadingOffset + 1
                    if (dayNum in 1..daysInMonth) {
                        val dayCal = (monthCal.clone() as Calendar).apply {
                            set(Calendar.DAY_OF_MONTH, dayNum)
                        }
                        val dayMillis = normalizeDayMillis(dayCal.timeInMillis)
                        val isToday = dayMillis == todayMillis
                        val isSelected = dayMillis == selectedDayMillis
                        val hasIndicator = dayMillis in eventDays || dayMillis in todoDays

                        rv.setTextViewText(dayTextIds[i], dayNum.toString())
                        rv.setViewVisibility(cellIds[i], View.VISIBLE)
                        rv.setInt(
                            dayTextIds[i],
                            "setBackgroundResource",
                            if (isSelected || isToday) R.drawable.widget_today_ring else 0
                        )
                        rv.setTextColor(
                            dayTextIds[i],
                            if (isSelected || isToday) palette.accentColor else palette.textPrimary
                        )
                        rv.setViewVisibility(dotIds[i], if (hasIndicator) View.VISIBLE else View.INVISIBLE)
                        if (hasIndicator) {
                            rv.setInt(dotIds[i], "setColorFilter", palette.accentColor)
                        }

                        val selectIntent = Intent(context, PersuariCalendarWidgetProvider::class.java).apply {
                            action = ACTION_SELECT_DAY
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                            putExtra(EXTRA_DAY_MILLIS, dayMillis)
                        }
                        rv.setOnClickPendingIntent(
                            cellIds[i],
                            PendingIntent.getBroadcast(
                                context,
                                widgetId * 100 + i + 10,
                                selectIntent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )
                    } else {
                        rv.setTextViewText(dayTextIds[i], "")
                        rv.setInt(dayTextIds[i], "setBackgroundResource", 0)
                        rv.setViewVisibility(dotIds[i], View.INVISIBLE)
                        rv.setViewVisibility(cellIds[i], View.INVISIBLE)
                    }
                }

                // Selected date agenda preview
                if (sizeClass == WidgetSizeClass.SMALL || !config.showMetadata) {
                    rv.setViewVisibility(R.id.cal_agenda_container, View.GONE)
                } else {
                    rv.setViewVisibility(R.id.cal_agenda_container, View.VISIBLE)
                    val dateLabel = SimpleDateFormat("EEE, d MMM", idLocale).format(Date(selectedDayMillis))
                    val prefix = if (selectedDayMillis == todayMillis) "Hari Ini • " else "Tanggal • "
                    rv.setTextViewText(R.id.cal_selected_date_label, "$prefix$dateLabel")
                    rv.setTextColor(R.id.cal_selected_date_label, palette.accentColor)

                    val dayEvents = snapshot.events.filter { normalizeDayMillis(it.dateMillis) == selectedDayMillis }
                    val dayTodos = snapshot.todos.filter {
                        !it.isCompleted && it.dueDateMillis > 0L && normalizeDayMillis(it.dueDateMillis) == selectedDayMillis
                    }
                    val agendaLines = buildList {
                        dayEvents.forEach { ev ->
                            val time = if (ev.timeLabel.isNotBlank()) "${ev.timeLabel} • " else ""
                            add("• $time${ev.title}")
                        }
                        dayTodos.forEach { td ->
                            add("☐ Tugas: ${td.title}")
                        }
                    }

                    if (agendaLines.isEmpty()) {
                        rv.setTextViewText(R.id.cal_agenda_item_1, "Tidak ada agenda tercatat. Ketuk untuk tambah.")
                        rv.setTextColor(R.id.cal_agenda_item_1, palette.textSecondary)
                        rv.setViewVisibility(R.id.cal_agenda_item_2, View.GONE)
                    } else {
                        rv.setTextViewText(R.id.cal_agenda_item_1, agendaLines[0])
                        rv.setTextColor(R.id.cal_agenda_item_1, palette.textPrimary)
                        if (agendaLines.size > 1) {
                            rv.setViewVisibility(R.id.cal_agenda_item_2, View.VISIBLE)
                            rv.setTextViewText(
                                R.id.cal_agenda_item_2,
                                if (agendaLines.size > 2) "${agendaLines[1]} (+${agendaLines.size - 2} lagi)" else agendaLines[1]
                            )
                            rv.setTextColor(R.id.cal_agenda_item_2, palette.textSecondary)
                        } else {
                            rv.setViewVisibility(R.id.cal_agenda_item_2, View.GONE)
                        }
                    }
                }

                // Navigation & deep-link click handlers
                rv.setOnClickPendingIntent(
                    R.id.cal_btn_prev,
                    PendingIntent.getBroadcast(
                        context,
                        widgetId * 100 + 1,
                        Intent(context, PersuariCalendarWidgetProvider::class.java).apply {
                            action = ACTION_PREV_MONTH
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
                rv.setOnClickPendingIntent(
                    R.id.cal_btn_next,
                    PendingIntent.getBroadcast(
                        context,
                        widgetId * 100 + 2,
                        Intent(context, PersuariCalendarWidgetProvider::class.java).apply {
                            action = ACTION_NEXT_MONTH
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
                rv.setOnClickPendingIntent(
                    R.id.cal_btn_today,
                    PendingIntent.getBroadcast(
                        context,
                        widgetId * 100 + 3,
                        Intent(context, PersuariCalendarWidgetProvider::class.java).apply {
                            action = ACTION_RESET_TODAY
                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )

                val openCalendarPending = WidgetDeepLinks.pendingActivity(
                    context = context,
                    requestCode = widgetId * 100 + 4,
                    intent = WidgetDeepLinks.buildOpenRouteIntent(context, Routes.PRODUCTIVITY, "calendar_widget")
                )
                rv.setOnClickPendingIntent(R.id.cal_month_title, openCalendarPending)
                rv.setOnClickPendingIntent(R.id.cal_agenda_container, openCalendarPending)

                manager.updateAppWidget(widgetId, rv)
            }
        }
    }
}

package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.local.TodoPriorities
import com.example.data.local.UniverseDatabase
import com.example.ui.navigation.Routes
import com.example.ui.screens.normalizeDayMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PersuariTodoWidgetProvider : AppWidgetProvider() {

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
        if (intent.action == ACTION_TOGGLE_TODO) {
            val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
            if (taskId <= 0L) return
            val pending: android.content.BroadcastReceiver.PendingResult? = goAsync()
            WidgetSyncManager.launchSafeWidgetWork {
                try {
                    val dao = UniverseDatabase.getInstance(context.applicationContext).todoTaskDao()
                    val existing = dao.getById(taskId)
                    if (existing != null) {
                        val now = System.currentTimeMillis()
                        val nextDone = !existing.isCompleted
                        dao.update(
                            existing.copy(
                                isCompleted = nextDone,
                                completedAt = if (nextDone) now else 0L,
                                updatedAt = now
                            )
                        )
                        WidgetSyncManager.refreshWidgetsBlocking(
                            context.applicationContext,
                            setOf(
                                PersuariWidgetType.TODO,
                                PersuariWidgetType.CALENDAR,
                                PersuariWidgetType.DAILY_INSIGHT,
                                PersuariWidgetType.LUNARI
                            )
                        )
                    }
                } finally {
                    pending?.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_TODO = "com.example.widgets.ACTION_TOGGLE_TODO"
        const val EXTRA_TASK_ID = "extra_task_id"

        private val idLocale = Locale.forLanguageTag("id-ID")

        private val rowIds = intArrayOf(
            R.id.todo_row_0, R.id.todo_row_1, R.id.todo_row_2,
            R.id.todo_row_3, R.id.todo_row_4, R.id.todo_row_5
        )
        private val checkIds = intArrayOf(
            R.id.todo_check_0, R.id.todo_check_1, R.id.todo_check_2,
            R.id.todo_check_3, R.id.todo_check_4, R.id.todo_check_5
        )
        private val titleIds = intArrayOf(
            R.id.todo_title_0, R.id.todo_title_1, R.id.todo_title_2,
            R.id.todo_title_3, R.id.todo_title_4, R.id.todo_title_5
        )
        private val metaIds = intArrayOf(
            R.id.todo_meta_0, R.id.todo_meta_1, R.id.todo_meta_2,
            R.id.todo_meta_3, R.id.todo_meta_4, R.id.todo_meta_5
        )
        private val prioIds = intArrayOf(
            R.id.todo_prio_0, R.id.todo_prio_1, R.id.todo_prio_2,
            R.id.todo_prio_3, R.id.todo_prio_4, R.id.todo_prio_5
        )

        fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
            snapshot: WidgetSnapshot
        ) {
            val todayMillis = normalizeDayMillis(System.currentTimeMillis())

            appWidgetIds.forEach { widgetId ->
                val config = WidgetPreferencesStore.loadForWidgetId(context, widgetId, PersuariWidgetType.TODO)
                val palette = WidgetBitmapRenderer.resolvePalette(config)
                val sizeClass = WidgetSyncManager.resolveSizeClass(manager.getAppWidgetOptions(widgetId))

                val rv = RemoteViews(context.packageName, R.layout.widget_todo)
                val bgBitmap = WidgetBitmapRenderer.renderCardBackgroundBitmap(
                    context = context,
                    config = config,
                    widthPx = 460,
                    heightPx = if (sizeClass == WidgetSizeClass.LARGE) 360 else 250
                )
                rv.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

                val incompleteCount = snapshot.todos.count { !it.isCompleted }
                val visibleList = if (config.showCompletedTodos) {
                    snapshot.todos
                } else {
                    snapshot.todos.filter { !it.isCompleted }
                }
                val maxRows = when (sizeClass) {
                    WidgetSizeClass.SMALL -> config.maxTodoItems.coerceAtMost(2)
                    WidgetSizeClass.MEDIUM -> config.maxTodoItems.coerceAtMost(4)
                    WidgetSizeClass.LARGE -> config.maxTodoItems.coerceIn(3, 6)
                }
                val displayTasks = visibleList.take(maxRows)

                rv.setViewVisibility(R.id.todo_header_row, if (config.showHeader) View.VISIBLE else View.GONE)
                rv.setTextViewText(R.id.todo_header_title, "Tugas Hari Ini")
                rv.setTextColor(R.id.todo_header_title, palette.textPrimary)
                rv.setTextViewText(
                    R.id.todo_count_badge,
                    if (incompleteCount == 0) "Selesai semua" else "$incompleteCount aktif"
                )
                rv.setTextColor(R.id.todo_count_badge, palette.accentColor)
                rv.setInt(R.id.todo_btn_open, "setColorFilter", palette.textPrimary)

                val openTodoPending = WidgetDeepLinks.pendingActivity(
                    context = context,
                    requestCode = 20_000 + widgetId,
                    intent = WidgetDeepLinks.buildOpenRouteIntent(context, Routes.PRODUCTIVITY, "todo_widget")
                )
                rv.setOnClickPendingIntent(R.id.todo_header_row, openTodoPending)
                rv.setOnClickPendingIntent(R.id.todo_btn_open, openTodoPending)

                if (displayTasks.isEmpty()) {
                    rowIds.forEach { rv.setViewVisibility(it, View.GONE) }
                    rv.setViewVisibility(R.id.todo_empty_text, View.VISIBLE)
                    rv.setTextColor(R.id.todo_empty_text, palette.textSecondary)
                    rv.setOnClickPendingIntent(R.id.todo_empty_text, openTodoPending)
                } else {
                    rv.setViewVisibility(R.id.todo_empty_text, View.GONE)
                    for (i in 0 until 6) {
                        if (i < displayTasks.size) {
                            val task = displayTasks[i]
                            rv.setViewVisibility(rowIds[i], View.VISIBLE)
                            rv.setImageViewResource(
                                checkIds[i],
                                if (task.isCompleted) R.drawable.widget_checkbox_checked else R.drawable.widget_checkbox_unchecked
                            )
                            rv.setInt(
                                checkIds[i],
                                "setColorFilter",
                                if (task.isCompleted) palette.accentColor else palette.textPrimary
                            )
                            rv.setTextViewText(titleIds[i], task.title)
                            rv.setTextColor(
                                titleIds[i],
                                if (task.isCompleted) palette.textSecondary else palette.textPrimary
                            )
                            rv.setInt(
                                titleIds[i],
                                "setPaintFlags",
                                if (task.isCompleted) {
                                    Paint.STRIKE_THRU_TEXT_FLAG or Paint.ANTI_ALIAS_FLAG
                                } else {
                                    Paint.ANTI_ALIAS_FLAG
                                }
                            )

                            val dueLabel = when {
                                task.dueDateMillis <= 0L -> task.category
                                normalizeDayMillis(task.dueDateMillis) == todayMillis -> "Hari ini • ${task.category}"
                                else -> "${SimpleDateFormat("d MMM", idLocale).format(Date(task.dueDateMillis))} • ${task.category}"
                            }
                            if (config.showMetadata && sizeClass != WidgetSizeClass.SMALL) {
                                rv.setViewVisibility(metaIds[i], View.VISIBLE)
                                rv.setTextViewText(metaIds[i], dueLabel)
                                rv.setTextColor(metaIds[i], palette.textSecondary)
                            } else {
                                rv.setViewVisibility(metaIds[i], View.GONE)
                            }

                            val prioShort = when (task.priority) {
                                TodoPriorities.HIGH -> "TINGGI"
                                TodoPriorities.LOW -> "RENDAH"
                                else -> "SEDANG"
                            }
                            if (sizeClass == WidgetSizeClass.SMALL) {
                                rv.setViewVisibility(prioIds[i], View.GONE)
                            } else {
                                rv.setViewVisibility(prioIds[i], View.VISIBLE)
                                rv.setTextViewText(prioIds[i], prioShort)
                                rv.setTextColor(
                                    prioIds[i],
                                    if (task.priority == TodoPriorities.HIGH) 0xFFE5534B.toInt() else palette.accentColor
                                )
                            }

                            val toggleIntent = Intent(context, PersuariTodoWidgetProvider::class.java).apply {
                                action = ACTION_TOGGLE_TODO
                                putExtra(EXTRA_TASK_ID, task.id)
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                            }
                            rv.setOnClickPendingIntent(
                                checkIds[i],
                                PendingIntent.getBroadcast(
                                    context,
                                    widgetId * 100 + 20 + i,
                                    toggleIntent,
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                            )
                            rv.setOnClickPendingIntent(rowIds[i], openTodoPending)
                        } else {
                            rv.setViewVisibility(rowIds[i], View.GONE)
                        }
                    }
                }

                manager.updateAppWidget(widgetId, rv)
            }
        }
    }
}

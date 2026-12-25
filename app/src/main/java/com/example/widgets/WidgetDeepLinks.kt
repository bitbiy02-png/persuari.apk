package com.example.widgets

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.MainActivity
import com.example.ui.navigation.LibrarySections
import com.example.ui.navigation.Routes

data class WidgetLaunchTarget(
    val route: String? = null,
    val openLunariChat: Boolean = false
)

object WidgetDeepLinks {
    const val EXTRA_WIDGET_ROUTE = "persuari_widget_route"
    const val EXTRA_OPEN_LUNARI_CHAT = "persuari_widget_open_lunari_chat"
    const val EXTRA_WIDGET_SOURCE = "persuari_widget_source"

    fun buildOpenRouteIntent(
        context: Context,
        route: String,
        sourceTag: String = "widget"
    ): Intent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = Uri.parse("persuari://widget/$sourceTag/$route")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_WIDGET_ROUTE, route)
        putExtra(EXTRA_WIDGET_SOURCE, sourceTag)
    }

    fun buildOpenLunariChatIntent(
        context: Context,
        sourceTag: String = "lunari_widget"
    ): Intent = Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_VIEW
        data = Uri.parse("persuari://widget/$sourceTag/lunari_chat")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_OPEN_LUNARI_CHAT, true)
        putExtra(EXTRA_WIDGET_SOURCE, sourceTag)
    }

    fun pendingActivity(
        context: Context,
        requestCode: Int,
        intent: Intent
    ): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun extractTarget(intent: Intent?): WidgetLaunchTarget? {
        if (intent == null) return null
        val route = intent.getStringExtra(EXTRA_WIDGET_ROUTE)?.takeIf { it.isNotBlank() }
        val openLunari = intent.getBooleanExtra(EXTRA_OPEN_LUNARI_CHAT, false)
        if (route == null && !openLunari) return null
        return WidgetLaunchTarget(route = route, openLunariChat = openLunari)
    }

    fun clearTarget(intent: Intent?) {
        intent?.removeExtra(EXTRA_WIDGET_ROUTE)
        intent?.removeExtra(EXTRA_OPEN_LUNARI_CHAT)
        intent?.removeExtra(EXTRA_WIDGET_SOURCE)
    }

    fun defaultRouteForWidget(type: PersuariWidgetType): String = when (type) {
        PersuariWidgetType.CALENDAR -> Routes.PRODUCTIVITY
        PersuariWidgetType.TODO -> Routes.PRODUCTIVITY
        PersuariWidgetType.GALLERY -> Routes.librarySection(LibrarySections.PHOTOS)
        PersuariWidgetType.JOURNAL -> Routes.librarySection(LibrarySections.JOURNAL)
        PersuariWidgetType.LUNARI -> Routes.HOME
        PersuariWidgetType.DAILY_INSIGHT -> Routes.HOME
    }
}

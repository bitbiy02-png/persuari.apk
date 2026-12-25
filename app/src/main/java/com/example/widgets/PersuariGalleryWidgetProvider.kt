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
import com.example.data.local.MediaItemEntity
import com.example.ui.navigation.LibrarySections
import com.example.ui.navigation.Routes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class PersuariGalleryWidgetProvider : AppWidgetProvider() {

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
        if (intent.action == ACTION_NEXT_PHOTO) {
            val widgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
            if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
            val cur = WidgetPreferencesStore.getGalleryIndex(context, widgetId)
            WidgetPreferencesStore.setGalleryIndex(context, widgetId, cur + 1)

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
    }

    companion object {
        const val ACTION_NEXT_PHOTO = "com.example.widgets.ACTION_GALLERY_NEXT_PHOTO"

        fun resolvePhotoPool(
            config: WidgetConfig,
            snapshot: WidgetSnapshot
        ): List<MediaItemEntity> {
            val validPhotos = snapshot.photos.filter { it.filePath.isNotBlank() && File(it.filePath).exists() }
            if (validPhotos.isEmpty()) return emptyList()

            return when (config.gallerySource) {
                WidgetGallerySource.SINGLE_PHOTO -> {
                    val exact = validPhotos.firstOrNull { it.id == config.selectedPhotoId }
                    if (exact != null) listOf(exact) else listOf(validPhotos.first())
                }
                WidgetGallerySource.FAVORITES -> {
                    validPhotos.filter { it.isFavorite }.ifEmpty { validPhotos }
                }
                WidgetGallerySource.COLLECTION -> {
                    val idsInCol = snapshot.collectionCrossRefs[config.selectedCollectionId]?.toSet().orEmpty()
                    val filtered = validPhotos.filter { it.id in idsInCol || it.collectionId == config.selectedCollectionId }
                    filtered.ifEmpty { validPhotos }
                }
                WidgetGallerySource.ALL_PHOTOS -> validPhotos
            }
        }

        fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
            snapshot: WidgetSnapshot
        ) {
            appWidgetIds.forEach { widgetId ->
                val config = WidgetPreferencesStore.loadForWidgetId(context, widgetId, PersuariWidgetType.GALLERY)
                val palette = WidgetBitmapRenderer.resolvePalette(config)
                val sizeClass = WidgetSyncManager.resolveSizeClass(manager.getAppWidgetOptions(widgetId))
                val pool = resolvePhotoPool(config, snapshot)

                val rv = RemoteViews(context.packageName, R.layout.widget_gallery)
                val bgBitmap = WidgetBitmapRenderer.renderCardBackgroundBitmap(
                    context = context,
                    config = config,
                    widthPx = if (sizeClass == WidgetSizeClass.SMALL) 280 else 440,
                    heightPx = if (sizeClass == WidgetSizeClass.LARGE) 380 else 280
                )
                rv.setImageViewBitmap(R.id.widget_bg_image, bgBitmap)

                if (pool.isEmpty()) {
                    rv.setViewVisibility(R.id.gallery_photos_row, View.GONE)
                    rv.setViewVisibility(R.id.gallery_caption_bar, View.GONE)
                    rv.setViewVisibility(R.id.gallery_empty_container, View.VISIBLE)
                    rv.setTextColor(R.id.gallery_empty_title, palette.textPrimary)
                    rv.setTextColor(R.id.gallery_empty_subtitle, palette.textSecondary)

                    val uploadPending = WidgetDeepLinks.pendingActivity(
                        context = context,
                        requestCode = 30_000 + widgetId,
                        intent = WidgetDeepLinks.buildOpenRouteIntent(context, Routes.PHOTO_UPLOAD, "gallery_widget_empty")
                    )
                    rv.setOnClickPendingIntent(R.id.gallery_empty_container, uploadPending)
                } else {
                    rv.setViewVisibility(R.id.gallery_empty_container, View.GONE)
                    rv.setViewVisibility(R.id.gallery_photos_row, View.VISIBLE)

                    val storedIdx = WidgetPreferencesStore.getGalleryIndex(context, widgetId)
                    val primaryIdx = storedIdx % pool.size
                    val primaryPhoto = pool[primaryIdx]

                    val cornerPx = (config.cornerStyle.radiusDp * 0.85f).coerceIn(10f, 32f)
                    val primaryPath = primaryPhoto.thumbnailPath.takeIf { it.isNotBlank() && File(it).exists() }
                        ?: primaryPhoto.filePath
                    val primaryBmp = WidgetBitmapRenderer.decodeBoundedRoundedBitmap(
                        filePath = primaryPath,
                        targetWidthPx = if (sizeClass == WidgetSizeClass.SMALL) 280 else 380,
                        targetHeightPx = if (sizeClass == WidgetSizeClass.LARGE) 320 else 240,
                        cornerRadiusPx = cornerPx
                    )
                    if (primaryBmp != null) {
                        rv.setImageViewBitmap(R.id.gallery_image_primary, primaryBmp)
                    } else {
                        rv.setImageViewResource(R.id.gallery_image_primary, R.drawable.img_editorial_cover)
                    }

                    val showDuo = config.galleryLayout == WidgetGalleryLayout.DUO_COLLAGE &&
                        sizeClass != WidgetSizeClass.SMALL &&
                        pool.size > 1
                    if (showDuo) {
                        val secondPhoto = pool[(primaryIdx + 1) % pool.size]
                        val secondPath = secondPhoto.thumbnailPath.takeIf { it.isNotBlank() && File(it).exists() }
                            ?: secondPhoto.filePath
                        val secondBmp = WidgetBitmapRenderer.decodeBoundedRoundedBitmap(
                            filePath = secondPath,
                            targetWidthPx = 240,
                            targetHeightPx = 240,
                            cornerRadiusPx = cornerPx
                        )
                        if (secondBmp != null) {
                            rv.setViewVisibility(R.id.gallery_image_secondary, View.VISIBLE)
                            rv.setImageViewBitmap(R.id.gallery_image_secondary, secondBmp)
                        } else {
                            rv.setViewVisibility(R.id.gallery_image_secondary, View.GONE)
                        }
                    } else {
                        rv.setViewVisibility(R.id.gallery_image_secondary, View.GONE)
                    }

                    val showCaption = config.showMetadata || config.galleryLayout == WidgetGalleryLayout.POLAROID_FRAME
                    rv.setViewVisibility(
                        R.id.gallery_caption_bar,
                        if (showCaption) View.VISIBLE else View.GONE
                    )
                    if (showCaption) {
                        rv.setTextViewText(
                            R.id.gallery_title,
                            primaryPhoto.title.ifBlank { "Kenangan Persuari" }
                        )
                        rv.setTextColor(R.id.gallery_title, palette.textPrimary)
                        rv.setTextViewText(
                            R.id.gallery_counter,
                            if (pool.size > 1) "${primaryIdx + 1}/${pool.size} • ${config.gallerySource.label}"
                            else config.gallerySource.label
                        )
                        rv.setTextColor(R.id.gallery_counter, palette.textSecondary)
                        rv.setViewVisibility(
                            R.id.gallery_btn_next,
                            if (pool.size > 1) View.VISIBLE else View.GONE
                        )
                        rv.setInt(R.id.gallery_btn_next, "setColorFilter", palette.textPrimary)
                    }

                    val nextIntent = Intent(context, PersuariGalleryWidgetProvider::class.java).apply {
                        action = ACTION_NEXT_PHOTO
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    }
                    rv.setOnClickPendingIntent(
                        R.id.gallery_btn_next,
                        PendingIntent.getBroadcast(
                            context,
                            widgetId * 100 + 31,
                            nextIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )

                    val openMediaPending = WidgetDeepLinks.pendingActivity(
                        context = context,
                        requestCode = 30_000 + widgetId,
                        intent = WidgetDeepLinks.buildOpenRouteIntent(
                            context,
                            Routes.mediaDetail(primaryPhoto.id),
                            "gallery_widget"
                        )
                    )
                    val openGalleryPending = WidgetDeepLinks.pendingActivity(
                        context = context,
                        requestCode = 31_000 + widgetId,
                        intent = WidgetDeepLinks.buildOpenRouteIntent(
                            context,
                            Routes.librarySection(LibrarySections.PHOTOS),
                            "gallery_widget_list"
                        )
                    )
                    rv.setOnClickPendingIntent(R.id.gallery_image_primary, openMediaPending)
                    rv.setOnClickPendingIntent(R.id.gallery_image_secondary, openGalleryPending)
                    rv.setOnClickPendingIntent(R.id.gallery_caption_bar, openMediaPending)
                }

                manager.updateAppWidget(widgetId, rv)
            }
        }
    }
}

package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.example.data.local.MediaItemEntity
import com.example.data.local.PhotoOrientations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class MediaOrientation {
    PORTRAIT,
    LANDSCAPE,
    SQUARE
}

data class MediaDimensionInfo(
    val width: Int,
    val height: Int,
    val aspectRatio: Float,
    val orientation: MediaOrientation,
    val durationMs: Long = 0L
) {
    val formattedDuration: String
        get() = formatMediaDuration(durationMs)
}

fun classifyMediaOrientation(width: Int, height: Int): MediaOrientation {
    if (width <= 0 || height <= 0) return MediaOrientation.PORTRAIT
    val ratio = width.toFloat() / height.toFloat()
    return when {
        ratio > 1.12f -> MediaOrientation.LANDSCAPE
        ratio < 0.89f -> MediaOrientation.PORTRAIT
        else -> MediaOrientation.SQUARE
    }
}

fun formatMediaDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "00:00"
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private val imageDimensionCache = ConcurrentHashMap<String, MediaDimensionInfo>()
private val videoDimensionCache = ConcurrentHashMap<String, MediaDimensionInfo>()

fun readImageDimensionInfo(path: String): MediaDimensionInfo? {
    if (path.isBlank()) return null
    imageDimensionCache[path]?.let { return it }
    val file = File(path)
    if (!file.exists()) return null

    return runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        val w = opts.outWidth
        val h = opts.outHeight
        if (w <= 0 || h <= 0) return null
        val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.5f)
        MediaDimensionInfo(
            width = w,
            height = h,
            aspectRatio = ratio,
            orientation = classifyMediaOrientation(w, h)
        ).also { imageDimensionCache[path] = it }
    }.getOrNull()
}

fun readImageDimensionInfoFromUri(context: Context, uri: Uri): MediaDimensionInfo? {
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(stream, null, opts)
            val w = opts.outWidth
            val h = opts.outHeight
            if (w <= 0 || h <= 0) return null
            val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.5f)
            MediaDimensionInfo(
                width = w,
                height = h,
                aspectRatio = ratio,
                orientation = classifyMediaOrientation(w, h)
            )
        }
    }.getOrNull()
}

fun resolvePhotoOrientation(
    item: MediaItemEntity,
    dimInfo: MediaDimensionInfo? = null
): MediaOrientation {
    return when {
        item.orientation.equals(PhotoOrientations.LANDSCAPE, ignoreCase = true) -> MediaOrientation.LANDSCAPE
        item.orientation.equals(PhotoOrientations.PORTRAIT, ignoreCase = true) -> MediaOrientation.PORTRAIT
        else -> {
            val detected = dimInfo ?: readImageDimensionInfo(item.filePath)
            if (detected?.orientation == MediaOrientation.LANDSCAPE) {
                MediaOrientation.LANDSCAPE
            } else {
                MediaOrientation.PORTRAIT
            }
        }
    }
}

fun resolvePhotoOrientationTag(
    item: MediaItemEntity,
    dimInfo: MediaDimensionInfo? = null
): String {
    return if (resolvePhotoOrientation(item, dimInfo) == MediaOrientation.LANDSCAPE) {
        PhotoOrientations.LANDSCAPE
    } else {
        PhotoOrientations.PORTRAIT
    }
}

fun readVideoDimensionInfo(path: String): MediaDimensionInfo? {
    if (path.isBlank()) return null
    videoDimensionCache[path]?.let { return it }
    val file = File(path)
    if (!file.exists()) return null

    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 16
        val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 9
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L

        val (w, h) = if (rotation == 90 || rotation == 270) rawH to rawW else rawW to rawH
        val safeW = w.coerceAtLeast(1)
        val safeH = h.coerceAtLeast(1)
        val ratio = (safeW.toFloat() / safeH.toFloat()).coerceIn(0.56f, 2.3f)
        MediaDimensionInfo(
            width = safeW,
            height = safeH,
            aspectRatio = ratio,
            orientation = classifyMediaOrientation(safeW, safeH),
            durationMs = durationMs
        ).also { videoDimensionCache[path] = it }
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

@Composable
fun rememberImageDimensionInfo(path: String): MediaDimensionInfo? {
    val cached = rememberInfoCached(path, imageDimensionCache)
    val state by produceState(initialValue = cached, key1 = path) {
        if (value == null && path.isNotBlank()) {
            value = withContext(Dispatchers.IO) { readImageDimensionInfo(path) }
        }
    }
    return state
}

@Composable
fun rememberVideoDimensionInfo(path: String): MediaDimensionInfo? {
    val cached = rememberInfoCached(path, videoDimensionCache)
    val state by produceState(initialValue = cached, key1 = path) {
        if (value == null && path.isNotBlank()) {
            value = withContext(Dispatchers.IO) { readVideoDimensionInfo(path) }
        }
    }
    return state
}

@Composable
private fun rememberInfoCached(
    path: String,
    cache: ConcurrentHashMap<String, MediaDimensionInfo>
): MediaDimensionInfo? = androidx.compose.runtime.remember(path) { cache[path] }

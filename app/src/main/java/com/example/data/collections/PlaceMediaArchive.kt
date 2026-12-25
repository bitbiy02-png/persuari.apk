package com.example.data.collections

import android.net.Uri
import com.example.data.local.CuratedItemEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

private val PLACE_VIDEO_EXTS = setOf("mp4", "mov", "mkv", "webm", "3gp", "m4v")

data class PlaceMediaItem(
    val path: String,
    val isVideo: Boolean,
    val thumbPath: String = ""
)

sealed interface PlaceMediaDraft {
    data class Existing(val item: PlaceMediaItem) : PlaceMediaDraft
    data class NewMedia(val uri: Uri, val isVideo: Boolean) : PlaceMediaDraft
}

object PlaceMediaArchive {

    fun parse(entity: CuratedItemEntity): List<PlaceMediaItem> {
        val rawExternal = entity.externalUrl.trim()
        if (rawExternal.startsWith("[")) {
            val parsed = runCatching {
                val array = JSONArray(rawExternal)
                buildList {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val path = obj.optString("p", "").trim()
                        if (path.isBlank()) continue
                        val isVideo = obj.optBoolean("v", false)
                        val thumb = obj.optString("t", "").trim()
                        add(PlaceMediaItem(path = path, isVideo = isVideo, thumbPath = thumb))
                    }
                }
            }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) return parsed
        }

        // Legacy single-photo / single-video fallback
        val result = mutableListOf<PlaceMediaItem>()
        val extLower = rawExternal.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val hasSingleVideo = rawExternal.isNotBlank() && extLower in PLACE_VIDEO_EXTS
        val hasPhoto = entity.imagePath.isNotBlank()
        val photoIsVideoThumb = hasSingleVideo && entity.imagePath.contains("thumbnails")

        if (hasSingleVideo) {
            result.add(
                PlaceMediaItem(
                    path = rawExternal,
                    isVideo = true,
                    thumbPath = if (hasPhoto) entity.imagePath else ""
                )
            )
        }
        if (hasPhoto && !photoIsVideoThumb) {
            result.add(PlaceMediaItem(path = entity.imagePath, isVideo = false, thumbPath = ""))
        }
        return result
    }

    fun parseExistingFiles(entity: CuratedItemEntity): List<PlaceMediaItem> =
        parse(entity).filter { item -> File(item.path).exists() }

    fun serialize(items: List<PlaceMediaItem>): String {
        if (items.isEmpty()) return ""
        return JSONArray().apply {
            items.forEach { item ->
                put(
                    JSONObject().apply {
                        put("p", item.path)
                        put("v", item.isVideo)
                        if (item.thumbPath.isNotBlank()) put("t", item.thumbPath)
                    }
                )
            }
        }.toString()
    }

    fun primaryCoverPath(items: List<PlaceMediaItem>): String {
        val firstPhoto = items.firstOrNull { !it.isVideo && it.path.isNotBlank() }?.path
        if (!firstPhoto.isNullOrBlank()) return firstPhoto
        val firstThumb = items.firstOrNull { it.thumbPath.isNotBlank() }?.thumbPath
        if (!firstThumb.isNullOrBlank()) return firstThumb
        return items.firstOrNull { it.path.isNotBlank() }?.path.orEmpty()
    }

    fun collectDeletablePaths(entity: CuratedItemEntity): Set<String> {
        val paths = linkedSetOf<String>()
        if (entity.imagePath.isNotBlank()) paths.add(entity.imagePath)
        parse(entity).forEach { item ->
            if (item.path.isNotBlank()) paths.add(item.path)
            if (item.thumbPath.isNotBlank()) paths.add(item.thumbPath)
        }
        return paths
    }
}

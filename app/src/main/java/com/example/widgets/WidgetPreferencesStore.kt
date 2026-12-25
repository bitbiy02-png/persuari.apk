package com.example.widgets

import android.content.Context
import android.net.Uri
import com.example.ui.components.SafeImageProcessor
import org.json.JSONObject
import java.io.File
import java.util.UUID

object WidgetPreferencesStore {
    private const val PREFS_NAME = "persuari_widgets_prefs_v1"
    private const val KEY_TYPE_DEFAULT_PREFIX = "widget_type_default_"
    private const val KEY_INSTANCE_PREFIX = "widget_instance_"
    private const val KEY_CALENDAR_MONTH_OFFSET_PREFIX = "cal_month_offset_"
    private const val KEY_CALENDAR_SELECTED_DAY_PREFIX = "cal_selected_day_"
    private const val KEY_GALLERY_INDEX_PREFIX = "gallery_idx_"
    private const val KEY_CACHED_INSIGHT = "cached_daily_insight_json"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadTypeDefault(context: Context, type: PersuariWidgetType): WidgetConfig {
        val raw = prefs(context).getString(KEY_TYPE_DEFAULT_PREFIX + type.id, null)
            ?: return defaultConfigFor(type)
        return deserializeConfig(raw, type)
    }

    fun saveTypeDefault(context: Context, config: WidgetConfig): WidgetConfig {
        val normalized = normalizeConfig(config)
        prefs(context).edit()
            .putString(KEY_TYPE_DEFAULT_PREFIX + normalized.widgetType.id, serializeConfig(normalized))
            .apply()
        return normalized
    }

    fun loadForWidgetId(
        context: Context,
        appWidgetId: Int,
        type: PersuariWidgetType
    ): WidgetConfig {
        val raw = prefs(context).getString(KEY_INSTANCE_PREFIX + appWidgetId, null)
        return if (raw != null) {
            deserializeConfig(raw, type)
        } else {
            loadTypeDefault(context, type)
        }
    }

    fun saveForWidgetId(context: Context, appWidgetId: Int, config: WidgetConfig): WidgetConfig {
        val normalized = normalizeConfig(config)
        prefs(context).edit()
            .putString(KEY_INSTANCE_PREFIX + appWidgetId, serializeConfig(normalized))
            .apply()
        return normalized
    }

    fun clearWidgetIds(context: Context, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val editor = prefs(context).edit()
        appWidgetIds.forEach { id ->
            editor.remove(KEY_INSTANCE_PREFIX + id)
            editor.remove(KEY_CALENDAR_MONTH_OFFSET_PREFIX + id)
            editor.remove(KEY_CALENDAR_SELECTED_DAY_PREFIX + id)
            editor.remove(KEY_GALLERY_INDEX_PREFIX + id)
        }
        editor.apply()
    }

    fun getCalendarMonthOffset(context: Context, appWidgetId: Int): Int =
        prefs(context).getInt(KEY_CALENDAR_MONTH_OFFSET_PREFIX + appWidgetId, 0)

    fun setCalendarMonthOffset(context: Context, appWidgetId: Int, offset: Int) {
        prefs(context).edit()
            .putInt(KEY_CALENDAR_MONTH_OFFSET_PREFIX + appWidgetId, offset.coerceIn(-36, 36))
            .apply()
    }

    fun getCalendarSelectedDayMillis(context: Context, appWidgetId: Int): Long =
        prefs(context).getLong(KEY_CALENDAR_SELECTED_DAY_PREFIX + appWidgetId, 0L)

    fun setCalendarSelectedDayMillis(context: Context, appWidgetId: Int, dayMillis: Long) {
        prefs(context).edit()
            .putLong(KEY_CALENDAR_SELECTED_DAY_PREFIX + appWidgetId, dayMillis)
            .apply()
    }

    fun getGalleryIndex(context: Context, appWidgetId: Int): Int =
        prefs(context).getInt(KEY_GALLERY_INDEX_PREFIX + appWidgetId, 0)

    fun setGalleryIndex(context: Context, appWidgetId: Int, index: Int) {
        prefs(context).edit()
            .putInt(KEY_GALLERY_INDEX_PREFIX + appWidgetId, index.coerceAtLeast(0))
            .apply()
    }

    fun loadCachedInsight(context: Context): CachedDailyInsight? {
        val raw = prefs(context).getString(KEY_CACHED_INSIGHT, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val headline = o.optString("headline").trim()
            val detail = o.optString("detail").trim()
            if (headline.isBlank() && detail.isBlank()) return null
            CachedDailyInsight(
                headline = headline,
                detail = detail,
                reflectionPrompt = o.optString("reflectionPrompt").trim(),
                dataFingerprint = o.optString("dataFingerprint").trim(),
                isAiGenerated = o.optBoolean("isAiGenerated", false),
                generatedAtMillis = o.optLong("generatedAtMillis", 0L)
            )
        }.getOrNull()
    }

    fun saveCachedInsight(context: Context, insight: CachedDailyInsight) {
        val json = JSONObject().apply {
            put("headline", insight.headline)
            put("detail", insight.detail)
            put("reflectionPrompt", insight.reflectionPrompt)
            put("dataFingerprint", insight.dataFingerprint)
            put("isAiGenerated", insight.isAiGenerated)
            put("generatedAtMillis", insight.generatedAtMillis)
        }.toString()
        prefs(context).edit().putString(KEY_CACHED_INSIGHT, json).apply()
    }

    fun stageWidgetBackgroundImage(context: Context, sourceUri: Uri): Result<String> {
        val dir = File(context.filesDir, "widget_backgrounds").apply { if (!exists()) mkdirs() }
        val outFile = File(dir, "wbg_${UUID.randomUUID().toString().take(8)}.jpg")
        return SafeImageProcessor.downsampleAndCompressUri(
            context = context,
            sourceUri = sourceUri,
            destinationFile = outFile,
            maxDimensionPx = 640,
            jpegQuality = 82,
            preferRgb565 = true
        ).map { it.absolutePath }
    }

    fun defaultConfigFor(type: PersuariWidgetType): WidgetConfig = when (type) {
        PersuariWidgetType.CALENDAR -> WidgetConfig(
            widgetType = type,
            themePreset = WidgetThemePreset.PERSUARI_GLASS,
            transparencyAlpha = 0.94f
        )
        PersuariWidgetType.TODO -> WidgetConfig(
            widgetType = type,
            themePreset = WidgetThemePreset.PERSUARI_GLASS,
            transparencyAlpha = 0.92f,
            maxTodoItems = 4
        )
        PersuariWidgetType.GALLERY -> WidgetConfig(
            widgetType = type,
            themePreset = WidgetThemePreset.DEEP_NAVY,
            transparencyAlpha = 0.96f,
            gallerySource = WidgetGallerySource.FAVORITES,
            galleryLayout = WidgetGalleryLayout.FEATURE_CARD
        )
        PersuariWidgetType.JOURNAL -> WidgetConfig(
            widgetType = type,
            themePreset = WidgetThemePreset.VINTAGE_PAPER,
            fontStyle = WidgetFontStyle.EDITORIAL_SERIF,
            transparencyAlpha = 0.96f,
            privacyHideSensitiveText = true,
            journalContentMode = WidgetJournalContentMode.LATEST_JOURNAL
        )
        PersuariWidgetType.LUNARI -> WidgetConfig(
            widgetType = type,
            themePreset = WidgetThemePreset.DEEP_NAVY,
            transparencyAlpha = 0.94f,
            lunariMoodPreset = WidgetLunariMoodPreset.GREETING
        )
        PersuariWidgetType.DAILY_INSIGHT -> WidgetConfig(
            widgetType = type,
            themePreset = WidgetThemePreset.OCEAN_MIST,
            transparencyAlpha = 0.94f,
            privacyHideSensitiveText = true
        )
    }

    private fun normalizeConfig(config: WidgetConfig): WidgetConfig = config.copy(
        transparencyAlpha = config.transparencyAlpha.coerceIn(0.35f, 1.0f),
        maxTodoItems = config.maxTodoItems.coerceIn(2, 6)
    )

    fun serializeConfig(config: WidgetConfig): String = JSONObject().apply {
        put("widgetType", config.widgetType.id)
        put("themePreset", config.themePreset.id)
        put("toneMode", config.toneMode.id)
        put("customBgColorHex", config.customBgColorHex)
        put("customTextColorHex", config.customTextColorHex)
        put("customBgImagePath", config.customBgImagePath)
        put("transparencyAlpha", config.transparencyAlpha.toDouble())
        put("cornerStyle", config.cornerStyle.id)
        put("fontStyle", config.fontStyle.id)
        put("showHeader", config.showHeader)
        put("showMetadata", config.showMetadata)
        put("privacyHideSensitiveText", config.privacyHideSensitiveText)
        put("maxTodoItems", config.maxTodoItems)
        put("showCompletedTodos", config.showCompletedTodos)
        put("gallerySource", config.gallerySource.id)
        put("galleryLayout", config.galleryLayout.id)
        put("selectedPhotoId", config.selectedPhotoId)
        put("selectedCollectionId", config.selectedCollectionId)
        put("journalContentMode", config.journalContentMode.id)
        put("lunariMoodPreset", config.lunariMoodPreset.id)
    }.toString()

    fun deserializeConfig(raw: String, fallbackType: PersuariWidgetType): WidgetConfig {
        val fallback = defaultConfigFor(fallbackType)
        return runCatching {
            val o = JSONObject(raw)
            WidgetConfig(
                widgetType = PersuariWidgetType.fromId(o.optString("widgetType", fallbackType.id)),
                themePreset = WidgetThemePreset.fromId(o.optString("themePreset", fallback.themePreset.id)),
                toneMode = WidgetToneMode.fromId(o.optString("toneMode", fallback.toneMode.id)),
                customBgColorHex = o.optLong("customBgColorHex", fallback.customBgColorHex),
                customTextColorHex = o.optLong("customTextColorHex", fallback.customTextColorHex),
                customBgImagePath = o.optString("customBgImagePath", ""),
                transparencyAlpha = o.optDouble("transparencyAlpha", fallback.transparencyAlpha.toDouble())
                    .toFloat().coerceIn(0.35f, 1.0f),
                cornerStyle = WidgetCornerStyle.fromId(o.optString("cornerStyle", fallback.cornerStyle.id)),
                fontStyle = WidgetFontStyle.fromId(o.optString("fontStyle", fallback.fontStyle.id)),
                showHeader = o.optBoolean("showHeader", fallback.showHeader),
                showMetadata = o.optBoolean("showMetadata", fallback.showMetadata),
                privacyHideSensitiveText = o.optBoolean("privacyHideSensitiveText", true),
                maxTodoItems = o.optInt("maxTodoItems", fallback.maxTodoItems).coerceIn(2, 6),
                showCompletedTodos = o.optBoolean("showCompletedTodos", fallback.showCompletedTodos),
                gallerySource = WidgetGallerySource.fromId(o.optString("gallerySource", fallback.gallerySource.id)),
                galleryLayout = WidgetGalleryLayout.fromId(o.optString("galleryLayout", fallback.galleryLayout.id)),
                selectedPhotoId = o.optLong("selectedPhotoId", 0L),
                selectedCollectionId = o.optLong("selectedCollectionId", 0L),
                journalContentMode = WidgetJournalContentMode.fromId(
                    o.optString("journalContentMode", fallback.journalContentMode.id)
                ),
                lunariMoodPreset = WidgetLunariMoodPreset.fromId(
                    o.optString("lunariMoodPreset", fallback.lunariMoodPreset.id)
                )
            )
        }.getOrDefault(fallback)
    }
}

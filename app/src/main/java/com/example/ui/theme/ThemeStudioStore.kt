package com.example.ui.theme

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object ThemeStudioStore {
    private const val PREFS_NAME = "persuari_theme_studio_prefs"
    private const val KEY_ACTIVE_THEME_ID = "active_theme_id"
    private const val KEY_DEFAULT_THEME_ID = "default_theme_id"
    private const val KEY_REDUCE_MOTION = "reduce_motion"
    private const val KEY_CUSTOM_THEMES_JSON = "custom_themes_json"

    fun load(context: Context): ThemeStudioState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val activeId = prefs.getString(KEY_ACTIVE_THEME_ID, DefaultThemes.AQUA_DREAM_ID)
            ?: DefaultThemes.AQUA_DREAM_ID
        val defaultId = prefs.getString(KEY_DEFAULT_THEME_ID, DefaultThemes.AQUA_DREAM_ID)
            ?: DefaultThemes.AQUA_DREAM_ID
        val reduceMotion = prefs.getBoolean(KEY_REDUCE_MOTION, false)
        val customJson = prefs.getString(KEY_CUSTOM_THEMES_JSON, "[]") ?: "[]"
        val customThemes = deserializeThemes(customJson)

        val rawState = ThemeStudioState(
            activeThemeId = activeId,
            defaultThemeId = defaultId,
            customThemes = customThemes,
            reduceMotion = reduceMotion
        )
        // Ensure activeThemeId always resolves to an existing theme
        val validActive = rawState.allThemes.any { it.id == rawState.activeThemeId }
        return if (validActive) rawState else rawState.copy(activeThemeId = DefaultThemes.AQUA_DREAM_ID)
    }

    fun save(context: Context, state: ThemeStudioState): ThemeStudioState {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_THEME_ID, state.activeThemeId)
            .putString(KEY_DEFAULT_THEME_ID, state.defaultThemeId)
            .putBoolean(KEY_REDUCE_MOTION, state.reduceMotion)
            .putString(KEY_CUSTOM_THEMES_JSON, serializeThemes(state.customThemes))
            .apply()
        return state
    }

    fun reset(context: Context): ThemeStudioState {
        val existingCustom = load(context).customThemes
        return save(
            context,
            ThemeStudioState(
                activeThemeId = DefaultThemes.AQUA_DREAM_ID,
                defaultThemeId = DefaultThemes.AQUA_DREAM_ID,
                customThemes = existingCustom,
                reduceMotion = false
            )
        )
    }

    fun createNewCustomTheme(
        base: UniverseThemeDefinition = DefaultThemes.AquaDream,
        customName: String = "${base.name} Kustom"
    ): UniverseThemeDefinition = base.copy(
        id = "custom_${UUID.randomUUID().toString().take(8)}",
        name = customName.ifBlank { "Tema Kustom" },
        description = "Tema pribadi yang dirancang di Theme Studio",
        isBuiltIn = false
    )

    fun duplicateTheme(
        source: UniverseThemeDefinition,
        newName: String = "${source.name} (Salinan)"
    ): UniverseThemeDefinition = source.copy(
        id = "custom_${UUID.randomUUID().toString().take(8)}",
        name = newName.ifBlank { "${source.name} (Salinan)" },
        description = if (source.isBuiltIn) "Salinan dari ${source.name}" else source.description,
        isBuiltIn = false
    )

    fun upsertCustomTheme(
        context: Context,
        current: ThemeStudioState,
        theme: UniverseThemeDefinition,
        activateImmediately: Boolean = true
    ): ThemeStudioState {
        val cleanTheme = theme.copy(
            id = if (theme.id.isBlank() || theme.isBuiltIn) {
                "custom_${UUID.randomUUID().toString().take(8)}"
            } else {
                theme.id
            },
            name = theme.name.trim().ifBlank { "Tema Kustom" },
            isBuiltIn = false,
            fontScale = theme.fontScale.coerceIn(0.85f, 1.25f),
            cornerRadiusDp = theme.cornerRadiusDp.coerceIn(6f, 32f),
            shadowIntensity = theme.shadowIntensity.coerceIn(0f, 1f),
            panelTransparency = theme.panelTransparency.coerceIn(0.15f, 1f)
        )
        val updatedList = current.customThemes.toMutableList()
        val existingIdx = updatedList.indexOfFirst { it.id == cleanTheme.id }
        if (existingIdx >= 0) {
            updatedList[existingIdx] = cleanTheme
        } else {
            updatedList.add(0, cleanTheme)
        }
        val next = current.copy(
            customThemes = updatedList,
            activeThemeId = if (activateImmediately) cleanTheme.id else current.activeThemeId
        )
        return save(context, next)
    }

    fun renameCustomTheme(
        context: Context,
        current: ThemeStudioState,
        themeId: String,
        newName: String
    ): ThemeStudioState {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return current
        val updated = current.customThemes.map { t ->
            if (t.id == themeId) t.copy(name = trimmed) else t
        }
        return save(context, current.copy(customThemes = updated))
    }

    fun deleteCustomTheme(
        context: Context,
        current: ThemeStudioState,
        themeId: String
    ): ThemeStudioState {
        val updated = current.customThemes.filterNot { it.id == themeId }
        val nextActive = if (current.activeThemeId == themeId) {
            if (current.defaultThemeId != themeId &&
                (DefaultThemes.byId(current.defaultThemeId) != null || updated.any { it.id == current.defaultThemeId })
            ) {
                current.defaultThemeId
            } else {
                DefaultThemes.AQUA_DREAM_ID
            }
        } else {
            current.activeThemeId
        }
        val nextDefault = if (current.defaultThemeId == themeId) {
            DefaultThemes.AQUA_DREAM_ID
        } else {
            current.defaultThemeId
        }
        return save(
            context,
            current.copy(
                activeThemeId = nextActive,
                defaultThemeId = nextDefault,
                customThemes = updated
            )
        )
    }

    fun serializeThemes(themes: List<UniverseThemeDefinition>): String {
        val arr = JSONArray()
        themes.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("description", t.description)
                    put("isDark", t.isDark)
                    put("backgroundHex", t.backgroundHex)
                    put("backgroundSecondaryHex", t.backgroundSecondaryHex)
                    put("primaryHex", t.primaryHex)
                    put("secondaryHex", t.secondaryHex)
                    put("accentHex", t.accentHex)
                    put("cardSurfaceHex", t.cardSurfaceHex)
                    put("textPrimaryHex", t.textPrimaryHex)
                    put("borderHex", t.borderHex)
                    put("fontFamily", t.fontFamily.id)
                    put("fontScale", t.fontScale.toDouble())
                    put("cornerRadiusDp", t.cornerRadiusDp.toDouble())
                    put("cardStyle", t.cardStyle.id)
                    put("shadowIntensity", t.shadowIntensity.toDouble())
                    put("panelTransparency", t.panelTransparency.toDouble())
                    put("backgroundMode", t.backgroundMode.id)
                    put("presetIllustration", t.presetIllustration.id)
                    put("customImagePath", t.customImagePath)
                }
            )
        }
        return arr.toString()
    }

    fun deserializeThemes(raw: String): List<UniverseThemeDefinition> = runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                add(
                    UniverseThemeDefinition(
                        id = id,
                        name = o.optString("name", "Tema Kustom"),
                        description = o.optString("description", "Tema pribadi"),
                        isBuiltIn = false,
                        isDark = o.optBoolean("isDark", true),
                        backgroundHex = o.optLong("backgroundHex", DefaultThemes.AquaDream.backgroundHex),
                        backgroundSecondaryHex = o.optLong("backgroundSecondaryHex", DefaultThemes.AquaDream.backgroundSecondaryHex),
                        primaryHex = o.optLong("primaryHex", DefaultThemes.AquaDream.primaryHex),
                        secondaryHex = o.optLong("secondaryHex", DefaultThemes.AquaDream.secondaryHex),
                        accentHex = o.optLong("accentHex", DefaultThemes.AquaDream.accentHex),
                        cardSurfaceHex = o.optLong("cardSurfaceHex", DefaultThemes.AquaDream.cardSurfaceHex),
                        textPrimaryHex = o.optLong("textPrimaryHex", DefaultThemes.AquaDream.textPrimaryHex),
                        borderHex = o.optLong("borderHex", DefaultThemes.AquaDream.borderHex),
                        fontFamily = ThemeFontFamily.fromId(o.optString("fontFamily")),
                        fontScale = o.optDouble("fontScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
                        cornerRadiusDp = o.optDouble("cornerRadiusDp", 20.0).toFloat().coerceIn(6f, 32f),
                        cardStyle = ThemeCardStyle.fromId(o.optString("cardStyle")),
                        shadowIntensity = o.optDouble("shadowIntensity", 0.25).toFloat().coerceIn(0f, 1f),
                        panelTransparency = o.optDouble("panelTransparency", 0.56).toFloat().coerceIn(0.15f, 1f),
                        backgroundMode = ThemeBackgroundMode.fromId(o.optString("backgroundMode")),
                        presetIllustration = ThemeIllustrationId.fromId(o.optString("presetIllustration")),
                        customImagePath = o.optString("customImagePath", "")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

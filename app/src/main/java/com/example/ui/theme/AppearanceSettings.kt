package com.example.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(
    val label: String,
    val description: String
) {
    SYSTEM(
        label = "Ikuti Sistem",
        description = "Otomatis menyesuaikan tema perangkat"
    ),
    LIGHT(
        label = "Mode Terang",
        description = "Kertas editorial & kaca kabut cerah"
    ),
    DARK(
        label = "Mode Gelap",
        description = "Kanvas malam tenang & kaca gelap"
    )
}

enum class AppAccentStyle(
    val label: String,
    val lightPrimary: Color,
    val lightSoft: Color,
    val lightDeep: Color,
    val darkPrimary: Color,
    val darkSoft: Color,
    val darkDeep: Color
) {
    SAGE_MEADOW(
        label = "Kabut Pinus",
        lightPrimary = Color(0xFF476A63),
        lightSoft = Color(0xFFDCE8E4),
        lightDeep = Color(0xFF2D4944),
        darkPrimary = Color(0xFF8ABEB7),
        darkSoft = Color(0xFF213734),
        darkDeep = Color(0xFFB5DDD7)
    ),
    TERRACOTTA(
        label = "Tembaga Senja",
        lightPrimary = Color(0xFFB85435),
        lightSoft = Color(0xFFF2DFD8),
        lightDeep = Color(0xFF983F24),
        darkPrimary = Color(0xFFE08568),
        darkSoft = Color(0xFF3E2620),
        darkDeep = Color(0xFFF4B19B)
    ),
    CELESTIAL_SEA(
        label = "Laut Langit",
        lightPrimary = Color(0xFF2F5E78),
        lightSoft = Color(0xFFD7E6EE),
        lightDeep = Color(0xFF1E4257),
        darkPrimary = Color(0xFF72BBE0),
        darkSoft = Color(0xFF1F3442),
        darkDeep = Color(0xFFA7D9F2)
    ),
    AMBER_GOLD(
        label = "Emas Hangat",
        lightPrimary = Color(0xFFB67822),
        lightSoft = Color(0xFFF5E7CF),
        lightDeep = Color(0xFF875612),
        darkPrimary = Color(0xFFE3AD59),
        darkSoft = Color(0xFF3C2F1C),
        darkDeep = Color(0xFFF5CA84)
    )
}

enum class GlassAtmosphereStyle(
    val label: String,
    val description: String
) {
    REFLECT_MIST(
        label = "Kaca Atmosferik",
        description = "Gradien kabut lembut & kartu kaca tembus cahaya"
    ),
    EDITORIAL_PAPER(
        label = "Kertas Editorial",
        description = "Permukaan kertas tenang bertepi garis halus"
    )
}

enum class ReaderTypographyScale(
    val label: String,
    val scaleFactor: Float
) {
    COMPACT("Ringkas", 0.92f),
    STANDARD("Seimbang", 1.0f),
    COMFORT("Nyaman", 1.12f)
}

data class AppAppearanceSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentStyle: AppAccentStyle = AppAccentStyle.SAGE_MEADOW,
    val atmosphereStyle: GlassAtmosphereStyle = GlassAtmosphereStyle.REFLECT_MIST,
    val typographyScale: ReaderTypographyScale = ReaderTypographyScale.STANDARD,
    val enablePageFlipAnimation: Boolean = true
)

object AppearanceSettingsStore {
    private const val PREFS_NAME = "universe_appearance_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_ACCENT_STYLE = "accent_style"
    private const val KEY_ATMOSPHERE_STYLE = "atmosphere_style"
    private const val KEY_TYPOGRAPHY_SCALE = "typography_scale"
    private const val KEY_PAGE_FLIP_ANIM = "enable_page_flip_animation"

    fun load(context: Context): AppAppearanceSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val themeMode = prefs.getString(KEY_THEME_MODE, null)
            ?.let { raw -> AppThemeMode.entries.firstOrNull { it.name == raw } }
            ?: AppThemeMode.SYSTEM
        val accentStyle = prefs.getString(KEY_ACCENT_STYLE, null)
            ?.let { raw -> AppAccentStyle.entries.firstOrNull { it.name == raw } }
            ?: AppAccentStyle.SAGE_MEADOW
        val atmosphereStyle = prefs.getString(KEY_ATMOSPHERE_STYLE, null)
            ?.let { raw -> GlassAtmosphereStyle.entries.firstOrNull { it.name == raw } }
            ?: GlassAtmosphereStyle.REFLECT_MIST
        val typographyScale = prefs.getString(KEY_TYPOGRAPHY_SCALE, null)
            ?.let { raw -> ReaderTypographyScale.entries.firstOrNull { it.name == raw } }
            ?: ReaderTypographyScale.STANDARD
        val enablePageFlip = prefs.getBoolean(KEY_PAGE_FLIP_ANIM, true)

        return AppAppearanceSettings(
            themeMode = themeMode,
            accentStyle = accentStyle,
            atmosphereStyle = atmosphereStyle,
            typographyScale = typographyScale,
            enablePageFlipAnimation = enablePageFlip
        )
    }

    fun save(context: Context, settings: AppAppearanceSettings): AppAppearanceSettings {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putString(KEY_ACCENT_STYLE, settings.accentStyle.name)
            .putString(KEY_ATMOSPHERE_STYLE, settings.atmosphereStyle.name)
            .putString(KEY_TYPOGRAPHY_SCALE, settings.typographyScale.name)
            .putBoolean(KEY_PAGE_FLIP_ANIM, settings.enablePageFlipAnimation)
            .apply()
        return settings
    }

    fun reset(context: Context): AppAppearanceSettings {
        val defaults = AppAppearanceSettings()
        return save(context, defaults)
    }
}

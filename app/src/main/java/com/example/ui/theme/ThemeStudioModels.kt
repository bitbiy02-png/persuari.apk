package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

enum class ThemeFontFamily(
    val id: String,
    val label: String,
    val displayFamily: FontFamily,
    val bodyFamily: FontFamily
) {
    PLAYFAIR_JAKARTA(
        id = "playfair_jakarta",
        label = "Editorial Serif",
        displayFamily = PlayfairDisplayFamily,
        bodyFamily = PlusJakartaSansFamily
    ),
    CORMORANT_LORA(
        id = "cormorant_lora",
        label = "Sastra Klasik",
        displayFamily = CormorantGaramondFamily,
        bodyFamily = LoraFamily
    ),
    PLUS_JAKARTA(
        id = "plus_jakarta",
        label = "Modern Minimal",
        displayFamily = PlusJakartaSansFamily,
        bodyFamily = PlusJakartaSansFamily
    ),
    CAVEAT_SERIF(
        id = "caveat_serif",
        label = "Jurnal Tulis",
        displayFamily = CaveatFamily,
        bodyFamily = LoraFamily
    ),
    JETBRAINS_MONO(
        id = "jetbrains_mono",
        label = "Arsip Mono",
        displayFamily = JetBrainsMonoFamily,
        bodyFamily = PlusJakartaSansFamily
    );

    companion object {
        fun fromId(id: String?): ThemeFontFamily =
            entries.firstOrNull { it.id == id } ?: PLAYFAIR_JAKARTA
    }
}

enum class ThemeCardStyle(
    val id: String,
    val label: String,
    val description: String
) {
    GLASS("glass", "Kaca Frosted", "Transparan berlapis tepi cahaya"),
    SOLID("solid", "Solid Rapi", "Permukaan tegas berkontras tinggi"),
    OUTLINED("outlined", "Garis Editorial", "Tepian halus bergaya kertas"),
    ELEVATED("elevated", "Terangkat", "Bayangan lembut berdimensi");

    companion object {
        fun fromId(id: String?): ThemeCardStyle =
            entries.firstOrNull { it.id == id } ?: GLASS
    }
}

enum class ThemeBackgroundMode(
    val id: String,
    val label: String
) {
    PRESET_ILLUSTRATION("preset_illustration", "Ilustrasi Tema"),
    GRADIENT("gradient", "Gradien Warna"),
    SOLID("solid", "Warna Solid"),
    CUSTOM_IMAGE("custom_image", "Gambar Sendiri");

    companion object {
        fun fromId(id: String?): ThemeBackgroundMode =
            entries.firstOrNull { it.id == id } ?: PRESET_ILLUSTRATION
    }
}

enum class ThemeIllustrationId(val id: String) {
    AQUA_UNDERWATER("aqua_underwater"),
    MIDNIGHT_GALAXY("midnight_galaxy"),
    VINTAGE_PAPER("vintage_paper"),
    LAVENDER_MIST("lavender_mist"),
    OCEAN_GLASS("ocean_glass"),
    FOREST_CANOPY("forest_canopy"),
    CLOUD_BLUE("cloud_blue"),
    BLUSH_PINK("blush_pink"),
    CLOUD_PINK_BLUE("cloud_pink_blue"),
    CLOUD_YELLOW_BLUE("cloud_yellow_blue");

    companion object {
        fun fromId(id: String?): ThemeIllustrationId =
            entries.firstOrNull { it.id == id } ?: AQUA_UNDERWATER
    }
}

data class UniverseThemeDefinition(
    val id: String,
    val name: String,
    val description: String,
    val isBuiltIn: Boolean = false,
    val isDark: Boolean = true,
    val backgroundHex: Long,
    val backgroundSecondaryHex: Long,
    val primaryHex: Long,
    val secondaryHex: Long,
    val accentHex: Long,
    val cardSurfaceHex: Long,
    val textPrimaryHex: Long,
    val borderHex: Long,
    val fontFamily: ThemeFontFamily = ThemeFontFamily.PLAYFAIR_JAKARTA,
    val fontScale: Float = 1.0f,
    val cornerRadiusDp: Float = 20f,
    val cardStyle: ThemeCardStyle = ThemeCardStyle.GLASS,
    val shadowIntensity: Float = 0.30f,
    val panelTransparency: Float = 0.54f,
    val backgroundMode: ThemeBackgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
    val presetIllustration: ThemeIllustrationId = ThemeIllustrationId.AQUA_UNDERWATER,
    val customImagePath: String = ""
) {
    val backgroundColor: Color get() = Color(backgroundHex)
    val backgroundSecondaryColor: Color get() = Color(backgroundSecondaryHex)
    val primaryColor: Color get() = Color(primaryHex)
    val secondaryColor: Color get() = Color(secondaryHex)
    val accentColor: Color get() = Color(accentHex)
    val cardSurfaceColor: Color get() = Color(cardSurfaceHex)
    val textPrimaryColor: Color get() = Color(textPrimaryHex)
    val borderColor: Color get() = Color(borderHex)
}

object DefaultThemes {
    const val AQUA_DREAM_ID = "aqua_dream"
    const val MIDNIGHT_GALAXY_ID = "midnight_galaxy"
    const val VINTAGE_JOURNAL_ID = "vintage_journal"
    const val LAVENDER_DREAM_ID = "lavender_dream"
    const val OCEAN_GLASS_ID = "ocean_glass"
    const val FOREST_MEMORIES_ID = "forest_memories"
    const val CLOUD_BLUE_ID = "cloud_blue"
    const val BLUSH_PINK_ID = "blush_pink"
    const val CLOUD_PINK_BLUE_ID = "cloud_pink_blue"
    const val CLOUD_YELLOW_BLUE_ID = "cloud_yellow_blue"

    val AquaDream = UniverseThemeDefinition(
        id = AQUA_DREAM_ID,
        name = "Aqua Dream",
        description = "Dunia bawah laut yang tenang dengan sorot cahaya cyan lembut dan panel kaca gelap",
        isBuiltIn = true,
        isDark = true,
        backgroundHex = 0xFF0E4B63,
        backgroundSecondaryHex = 0xFF07293B,
        primaryHex = 0xFF63D7F5,
        secondaryHex = 0xFF2FA1BA,
        accentHex = 0xFFF4CE7D,
        cardSurfaceHex = 0xFF10495F,
        textPrimaryHex = 0xFFF2FBFF,
        borderHex = 0xFF8BE2F7,
        fontFamily = ThemeFontFamily.PLAYFAIR_JAKARTA,
        fontScale = 1.0f,
        cornerRadiusDp = 22f,
        cardStyle = ThemeCardStyle.GLASS,
        shadowIntensity = 0.25f,
        panelTransparency = 0.56f,
        backgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
        presetIllustration = ThemeIllustrationId.AQUA_UNDERWATER
    )

    val MidnightGalaxy = UniverseThemeDefinition(
        id = MIDNIGHT_GALAXY_ID,
        name = "Midnight Galaxy",
        description = "Langit malam kosmik bertabur bintang lembut dengan kilau indigo dan nebula",
        isBuiltIn = true,
        isDark = true,
        backgroundHex = 0xFF0E1532,
        backgroundSecondaryHex = 0xFF191B42,
        primaryHex = 0xFF8EA9FF,
        secondaryHex = 0xFFB896F5,
        accentHex = 0xFFF6D277,
        cardSurfaceHex = 0xFF1B234A,
        textPrimaryHex = 0xFFF3F6FF,
        borderHex = 0xFFA4B9FF,
        fontFamily = ThemeFontFamily.PLAYFAIR_JAKARTA,
        fontScale = 1.0f,
        cornerRadiusDp = 22f,
        cardStyle = ThemeCardStyle.GLASS,
        shadowIntensity = 0.32f,
        panelTransparency = 0.62f,
        backgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
        presetIllustration = ThemeIllustrationId.MIDNIGHT_GALAXY
    )

    val VintageJournal = UniverseThemeDefinition(
        id = VINTAGE_JOURNAL_ID,
        name = "Vintage Journal",
        description = "Nuansa kertas arsip hangat dengan tipografi sastra klasik dan aksen tembaga",
        isBuiltIn = true,
        isDark = false,
        backgroundHex = 0xFFF4ECE0,
        backgroundSecondaryHex = 0xFFE9DEC9,
        primaryHex = 0xFFB05336,
        secondaryHex = 0xFF8C6B43,
        accentHex = 0xFFC98A2C,
        cardSurfaceHex = 0xFFFDF9F2,
        textPrimaryHex = 0xFF241E1A,
        borderHex = 0xFFD9CDBA,
        fontFamily = ThemeFontFamily.CORMORANT_LORA,
        fontScale = 1.0f,
        cornerRadiusDp = 16f,
        cardStyle = ThemeCardStyle.OUTLINED,
        shadowIntensity = 0.14f,
        panelTransparency = 0.96f,
        backgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
        presetIllustration = ThemeIllustrationId.VINTAGE_PAPER
    )

    val LavenderDream = UniverseThemeDefinition(
        id = LAVENDER_DREAM_ID,
        name = "Lavender Dream",
        description = "Atmosfer senja lavender berbalut kaca lembut dan aksen lilac yang damai",
        isBuiltIn = true,
        isDark = true,
        backgroundHex = 0xFF241B3B,
        backgroundSecondaryHex = 0xFF171229,
        primaryHex = 0xFFD1B3FF,
        secondaryHex = 0xFFEBA8D0,
        accentHex = 0xFFF8DF9D,
        cardSurfaceHex = 0xFF332652,
        textPrimaryHex = 0xFFF7F2FF,
        borderHex = 0xFFC9B4F7,
        fontFamily = ThemeFontFamily.PLAYFAIR_JAKARTA,
        fontScale = 1.0f,
        cornerRadiusDp = 24f,
        cardStyle = ThemeCardStyle.GLASS,
        shadowIntensity = 0.26f,
        panelTransparency = 0.58f,
        backgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
        presetIllustration = ThemeIllustrationId.LAVENDER_MIST
    )

    val OceanGlass = UniverseThemeDefinition(
        id = OCEAN_GLASS_ID,
        name = "Ocean Glass",
        description = "Kejernihan kaca samudra dengan aksen biru kristal dan kontras bersih",
        isBuiltIn = true,
        isDark = true,
        backgroundHex = 0xFF112C3E,
        backgroundSecondaryHex = 0xFF0A1D2B,
        primaryHex = 0xFF72D2F0,
        secondaryHex = 0xFF7CE0C8,
        accentHex = 0xFFFFD691,
        cardSurfaceHex = 0xFF19425B,
        textPrimaryHex = 0xFFF0F9FF,
        borderHex = 0xFF8FD9F0,
        fontFamily = ThemeFontFamily.PLUS_JAKARTA,
        fontScale = 1.0f,
        cornerRadiusDp = 24f,
        cardStyle = ThemeCardStyle.GLASS,
        shadowIntensity = 0.24f,
        panelTransparency = 0.52f,
        backgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
        presetIllustration = ThemeIllustrationId.OCEAN_GLASS
    )

    val ForestMemories = UniverseThemeDefinition(
        id = FOREST_MEMORIES_ID,
        name = "Forest Memories",
        description = "Keteduhan hutan pinus malam dengan sentuhan zamrud lembut dan lumut hangat",
        isBuiltIn = true,
        isDark = true,
        backgroundHex = 0xFF11251D,
        backgroundSecondaryHex = 0xFF0B1913,
        primaryHex = 0xFF7CD4A6,
        secondaryHex = 0xFFB0CE86,
        accentHex = 0xFFE5B86E,
        cardSurfaceHex = 0xFF1C3A2D,
        textPrimaryHex = 0xFFF0F8F3,
        borderHex = 0xFF8CCFB0,
        fontFamily = ThemeFontFamily.CORMORANT_LORA,
        fontScale = 1.0f,
        cornerRadiusDp = 18f,
        cardStyle = ThemeCardStyle.GLASS,
        shadowIntensity = 0.22f,
        panelTransparency = 0.60f,
        backgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
        presetIllustration = ThemeIllustrationId.FOREST_CANOPY
    )

    val CloudBlue = UniverseThemeDefinition(
        id = CLOUD_BLUE_ID,
        name = "Cloud Blue",
        description = "Biru langit pastel lembut dengan kartu putih bersih dan tipografi editorial tenang",
        isBuiltIn = true,
        isDark = false,
        backgroundHex = 0xFFB8CFF0,
        backgroundSecondaryHex = 0xFFDCE8F8,
        primaryHex = 0xFF3A6EA5,
        secondaryHex = 0xFF6B96C8,
        accentHex = 0xFF5A8AC4,
        cardSurfaceHex = 0xFFF7FAFE,
        textPrimaryHex = 0xFF213A5E,
        borderHex = 0xFFD2E1F4,
        fontFamily = ThemeFontFamily.PLUS_JAKARTA,
        fontScale = 1.0f,
        cornerRadiusDp = 24f,
        cardStyle = ThemeCardStyle.ELEVATED,
        shadowIntensity = 0.14f,
        panelTransparency = 0.96f,
        backgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
        presetIllustration = ThemeIllustrationId.CLOUD_BLUE
    )

    val BlushPink = UniverseThemeDefinition(
        id = BLUSH_PINK_ID,
        name = "Blush Pink",
        description = "Nuansa pink pastel hangat dengan lembaran krem lembut dan aksen mawar editorial",
        isBuiltIn = true,
        isDark = false,
        backgroundHex = 0xFFE5A4BF,
        backgroundSecondaryHex = 0xFFF3ECEF,
        primaryHex = 0xFFAD416E,
        secondaryHex = 0xFFE293B2,
        accentHex = 0xFFD9729B,
        cardSurfaceHex = 0xFFF8F4EE,
        textPrimaryHex = 0xFF3A2430,
        borderHex = 0xFFE7D3DC,
        fontFamily = ThemeFontFamily.PLUS_JAKARTA,
        fontScale = 1.0f,
        cornerRadiusDp = 26f,
        cardStyle = ThemeCardStyle.ELEVATED,
        shadowIntensity = 0.14f,
        panelTransparency = 0.97f,
        backgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
        presetIllustration = ThemeIllustrationId.BLUSH_PINK
    )

    val CloudPinkBlue = UniverseThemeDefinition(
        id = CLOUD_PINK_BLUE_ID,
        name = "Cloud Pink & Blue",
        description = "Perpaduan gradien pink pastel, biru langit, dan putih awan yang lembut dan harmonis",
        isBuiltIn = true,
        isDark = false,
        backgroundHex = 0xFFF3BDD7,
        backgroundSecondaryHex = 0xFFA2CDFA,
        primaryHex = 0xFF5366A8,
        secondaryHex = 0xFFD97FA8,
        accentHex = 0xFF5B92D6,
        cardSurfaceHex = 0xFFFCFBFD,
        textPrimaryHex = 0xFF282E4A,
        borderHex = 0xFFD8CEE8,
        fontFamily = ThemeFontFamily.PLUS_JAKARTA,
        fontScale = 1.0f,
        cornerRadiusDp = 25f,
        cardStyle = ThemeCardStyle.ELEVATED,
        shadowIntensity = 0.14f,
        panelTransparency = 0.96f,
        backgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
        presetIllustration = ThemeIllustrationId.CLOUD_PINK_BLUE
    )

    val YellowCloudBlue = UniverseThemeDefinition(
        id = CLOUD_YELLOW_BLUE_ID,
        name = "Yellow Cloud Blue",
        description = "Latar putih awan dominan dengan sentuhan kuning lembut dan biru langit pastel yang cerah",
        isBuiltIn = true,
        isDark = false,
        backgroundHex = 0xFFFEFEFC,
        backgroundSecondaryHex = 0xFFEAF4FF,
        primaryHex = 0xFF3A6EA5,
        secondaryHex = 0xFFF0C95E,
        accentHex = 0xFF72B0F2,
        cardSurfaceHex = 0xFFFFFFFF,
        textPrimaryHex = 0xFF1F2A3A,
        borderHex = 0xFFD9E4F0,
        fontFamily = ThemeFontFamily.PLUS_JAKARTA,
        fontScale = 1.0f,
        cornerRadiusDp = 25f,
        cardStyle = ThemeCardStyle.ELEVATED,
        shadowIntensity = 0.12f,
        panelTransparency = 0.96f,
        backgroundMode = ThemeBackgroundMode.PRESET_ILLUSTRATION,
        presetIllustration = ThemeIllustrationId.CLOUD_YELLOW_BLUE
    )

    val builtIns: List<UniverseThemeDefinition> = listOf(
        AquaDream,
        CloudBlue,
        BlushPink,
        CloudPinkBlue,
        YellowCloudBlue,
        MidnightGalaxy,
        VintageJournal,
        LavenderDream,
        OceanGlass,
        ForestMemories
    )

    fun byId(id: String?): UniverseThemeDefinition? =
        builtIns.firstOrNull { it.id == id }
}

data class ThemeStudioState(
    val activeThemeId: String = DefaultThemes.AQUA_DREAM_ID,
    val defaultThemeId: String = DefaultThemes.AQUA_DREAM_ID,
    val customThemes: List<UniverseThemeDefinition> = emptyList(),
    val reduceMotion: Boolean = false
) {
    val allThemes: List<UniverseThemeDefinition>
        get() = DefaultThemes.builtIns + customThemes

    val activeTheme: UniverseThemeDefinition
        get() = allThemes.firstOrNull { it.id == activeThemeId }
            ?: allThemes.firstOrNull { it.id == defaultThemeId }
            ?: DefaultThemes.AquaDream
}

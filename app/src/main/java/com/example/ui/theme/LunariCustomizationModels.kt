package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.ai.LunariAnimationState

enum class LunariOutfit(val id: String, val label: String, val badge: String) {
    NONE("none", "Alami", "Polos"),
    SAILOR_VEST("sailor_vest", "Rompi Pelaut", "Klasik"),
    CELESTIAL_CAPE("celestial_cape", "Jubah Bintang", "Bintang"),
    EXPLORER_SCARF("explorer_scarf", "Syal Penjelajah", "Hangat"),
    ROYAL_MANTLE("royal_mantle", "Mantel Kerajaan", "Elegan"),
    SCHOLAR_TIE("scholar_tie", "Dasi Pelajar", "Akademik");

    companion object {
        fun fromId(id: String?): LunariOutfit = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class LunariHat(val id: String, val label: String) {
    NONE("none", "Tanpa Topi"),
    CROWN("crown", "Mahkota Bintang"),
    SAILOR_CAP("sailor_cap", "Topi Pelaut"),
    WIZARD_HAT("wizard_hat", "Topi Penyihir"),
    STAR_BERET("star_beret", "Baret Kosmos"),
    PEARL_TIARA("pearl_tiara", "Tiara Mutiara");

    companion object {
        fun fromId(id: String?): LunariHat = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class LunariHeadAccessory(val id: String, val label: String) {
    NONE("none", "Tanpa Hiasan"),
    HALO("halo", "Halo Cahaya"),
    CORAL_CLIP("coral_clip", "Jepit Karang"),
    PEARL_RIBBON("pearl_ribbon", "Pita Mutiara"),
    STAR_PINS("star_pins", "Pin Bintang");

    companion object {
        fun fromId(id: String?): LunariHeadAccessory = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class LunariBodyAccessory(val id: String, val label: String) {
    NONE("none", "Tanpa Aksesori"),
    STAR_BROOCH("star_brooch", "Bros Bintang"),
    PEARL_NECKLACE("pearl_necklace", "Kalung Mutiara"),
    CORAL_HEART("coral_heart", "Hati Karang"),
    RIBBON_BOW("ribbon_bow", "Pita Leher");

    companion object {
        fun fromId(id: String?): LunariBodyAccessory = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class LunariOrnament(val id: String, val label: String) {
    NONE("none", "Bawaan"),
    ORBIT_STARS("orbit_stars", "Bintang Mengorbit"),
    BUBBLE_AURA("bubble_aura", "Aura Gelembung"),
    MOON_CRESCENT("moon_crescent", "Sabit Bulan"),
    FIREFLIES("fireflies", "Kunang Laut");

    companion object {
        fun fromId(id: String?): LunariOrnament = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class LunariMantlePalette(
    val id: String,
    val label: String,
    val deepColor: Color,
    val midColor: Color,
    val glowColor: Color,
    val wingIceColor: Color
) {
    ROYAL_BLUE(
        id = "royal_blue",
        label = "Biru Lunari",
        deepColor = Color(0xFF193F9B),
        midColor = Color(0xFF2B59BF),
        glowColor = Color(0xFF4780E6),
        wingIceColor = Color(0xFFA7CEFF)
    ),
    AQUA_TEAL(
        id = "aqua_teal",
        label = "Cyan Samudra",
        deepColor = Color(0xFF0E647D),
        midColor = Color(0xFF1D89A6),
        glowColor = Color(0xFF47BBE0),
        wingIceColor = Color(0xFF9EE7F8)
    ),
    LAVENDER_MIST(
        id = "lavender_mist",
        label = "Ungu Senja",
        deepColor = Color(0xFF4D3B8E),
        midColor = Color(0xFF6B53B8),
        glowColor = Color(0xFF967CE3),
        wingIceColor = Color(0xFFD6C7FF)
    ),
    ROSE_CORAL(
        id = "rose_coral",
        label = "Karang Mawar",
        deepColor = Color(0xFF8C3B5C),
        midColor = Color(0xFFB55178),
        glowColor = Color(0xFFDC789B),
        wingIceColor = Color(0xFFFFC5DA)
    ),
    EMERALD_SEA(
        id = "emerald_sea",
        label = "Zamrud Laut",
        deepColor = Color(0xFF1A5E4D),
        midColor = Color(0xFF28826B),
        glowColor = Color(0xFF4BAE92),
        wingIceColor = Color(0xFFA3EAD4)
    ),
    GOLD_CELESTIAL(
        id = "gold_celestial",
        label = "Emas Bintang",
        deepColor = Color(0xFF7D581B),
        midColor = Color(0xFFA67628),
        glowColor = Color(0xFFD6A246),
        wingIceColor = Color(0xFFFFE4A8)
    );

    companion object {
        fun fromId(id: String?): LunariMantlePalette = entries.firstOrNull { it.id == id } ?: ROYAL_BLUE
    }
}

enum class LunariExpressionPreset(
    val id: String,
    val label: String,
    val overrideState: LunariAnimationState?
) {
    AUTO("auto", "Dinamis", null),
    HAPPY("happy", "Ceria", LunariAnimationState.HAPPY),
    EXCITED("excited", "Antusias", LunariAnimationState.EXCITED),
    THINKING("thinking", "Reflektif", LunariAnimationState.THINKING),
    SLEEP("sleep", "Tenang", LunariAnimationState.SLEEP);

    companion object {
        fun fromId(id: String?): LunariExpressionPreset = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class AquariumPropType(
    val id: String,
    val label: String,
    val defaultX: Float,
    val defaultY: Float
) {
    KELP_FOREST("kelp_forest", "Rumput Laut", 0.22f, 0.78f),
    CORAL_REEF("coral_reef", "Terumbu Karang", 0.78f, 0.77f),
    PEBBLE_STONES("pebble_stones", "Batu Hias", 0.50f, 0.85f),
    SEASHELL_PEARL("seashell_pearl", "Kerang Mutiara", 0.65f, 0.81f),
    GLOWING_LANTERN("glowing_lantern", "Lentera Laut", 0.27f, 0.44f),
    CRYSTAL_TOWER("crystal_tower", "Kristal Biru", 0.80f, 0.64f),
    GALAXY_PLANETS("galaxy_planets", "Planet Mini", 0.74f, 0.30f),
    SUNKEN_ARCH("sunken_arch", "Gerbang Karang", 0.36f, 0.80f);

    companion object {
        fun fromId(id: String?): AquariumPropType? = entries.firstOrNull { it.id == id }
    }
}

data class PlacedAquariumProp(
    val type: AquariumPropType,
    val xNorm: Float = type.defaultX,
    val yNorm: Float = type.defaultY,
    val scale: Float = 1.0f
)

enum class AquariumTintPreset(
    val id: String,
    val label: String,
    val waterTop: Color,
    val waterMid: Color,
    val waterDeep: Color,
    val sandTop: Color,
    val sandBottom: Color
) {
    CLASSIC_WATER(
        id = "classic_water",
        label = "Biru Jernih",
        waterTop = Color(0xFF9EE0FD),
        waterMid = Color(0xFF66BCEE),
        waterDeep = Color(0xFF429AD9),
        sandTop = Color(0xFFF3DE9F),
        sandBottom = Color(0xFFD7B670)
    ),
    AQUA_DREAM(
        id = "aqua_dream",
        label = "Cyan Samudra",
        waterTop = Color(0xFF7BE3F7),
        waterMid = Color(0xFF2896B5),
        waterDeep = Color(0xFF0E536E),
        sandTop = Color(0xFFE7D7A7),
        sandBottom = Color(0xFFB59F6F)
    ),
    MIDNIGHT_ABYSS(
        id = "midnight_abyss",
        label = "Laguna Kosmos",
        waterTop = Color(0xFF7C94F5),
        waterMid = Color(0xFF394A9E),
        waterDeep = Color(0xFF161D4F),
        sandTop = Color(0xFFB2B9E6),
        sandBottom = Color(0xFF636B9C)
    ),
    LAVENDER_TIDE(
        id = "lavender_tide",
        label = "Pasang Lavender",
        waterTop = Color(0xFFD5B7FF),
        waterMid = Color(0xFF8C66CC),
        waterDeep = Color(0xFF442E73),
        sandTop = Color(0xFFEBD8F5),
        sandBottom = Color(0xFFAD91C4)
    ),
    FOREST_SPRING(
        id = "forest_spring",
        label = "Mata Air Hutan",
        waterTop = Color(0xFF9BE6C7),
        waterMid = Color(0xFF3E9E7A),
        waterDeep = Color(0xFF1A5741),
        sandTop = Color(0xFFDFD6A7),
        sandBottom = Color(0xFF9F966A)
    ),
    WARM_AMBER(
        id = "warm_amber",
        label = "Kertas Senja",
        waterTop = Color(0xFFF5D8B3),
        waterMid = Color(0xFFD19A66),
        waterDeep = Color(0xFF8C5935),
        sandTop = Color(0xFFF2E2BE),
        sandBottom = Color(0xFFC4A87C)
    );

    companion object {
        fun fromId(id: String?): AquariumTintPreset = entries.firstOrNull { it.id == id } ?: CLASSIC_WATER
    }
}

data class LunariCustomizationConfig(
    val outfit: LunariOutfit = LunariOutfit.NONE,
    val hat: LunariHat = LunariHat.NONE,
    val headAccessory: LunariHeadAccessory = LunariHeadAccessory.NONE,
    val bodyAccessory: LunariBodyAccessory = LunariBodyAccessory.NONE,
    val ornament: LunariOrnament = LunariOrnament.NONE,
    val mantlePalette: LunariMantlePalette = LunariMantlePalette.ROYAL_BLUE,
    val expressionPreset: LunariExpressionPreset = LunariExpressionPreset.AUTO,
    val aquariumTint: AquariumTintPreset = AquariumTintPreset.AQUA_DREAM,
    val aquariumProps: List<PlacedAquariumProp> = defaultAquariumProps(),
    val syncWithActiveTheme: Boolean = false
) {
    companion object {
        fun defaultAquariumProps(): List<PlacedAquariumProp> = listOf(
            PlacedAquariumProp(AquariumPropType.KELP_FOREST, 0.21f, 0.81f, 1.0f),
            PlacedAquariumProp(AquariumPropType.PEBBLE_STONES, 0.50f, 0.85f, 1.0f),
            PlacedAquariumProp(AquariumPropType.SEASHELL_PEARL, 0.72f, 0.82f, 1.0f)
        )
    }
}

/**
 * Computes effective rendered customization from saved config + active theme.
 * IMPORTANT: Never mutates user's saved manual choices when Sync With Active Theme is toggled on,
 * so toggling Sync off immediately restores exact prior wardrobe & aquarium selections.
 */
fun resolveEffectiveLunariCustomization(
    saved: LunariCustomizationConfig,
    activeTheme: UniverseThemeDefinition
): LunariCustomizationConfig {
    if (!saved.syncWithActiveTheme) return saved

    val syncedTint = when (activeTheme.id) {
        DefaultThemes.AQUA_DREAM_ID -> AquariumTintPreset.AQUA_DREAM
        DefaultThemes.MIDNIGHT_GALAXY_ID -> AquariumTintPreset.MIDNIGHT_ABYSS
        DefaultThemes.LAVENDER_DREAM_ID -> AquariumTintPreset.LAVENDER_TIDE
        DefaultThemes.FOREST_MEMORIES_ID -> AquariumTintPreset.FOREST_SPRING
        DefaultThemes.VINTAGE_JOURNAL_ID -> AquariumTintPreset.WARM_AMBER
        DefaultThemes.OCEAN_GLASS_ID -> AquariumTintPreset.CLASSIC_WATER
        DefaultThemes.CLOUD_BLUE_ID -> AquariumTintPreset.CLASSIC_WATER
        DefaultThemes.BLUSH_PINK_ID -> AquariumTintPreset.WARM_AMBER
        DefaultThemes.CLOUD_PINK_BLUE_ID -> AquariumTintPreset.LAVENDER_TIDE
        DefaultThemes.CLOUD_YELLOW_BLUE_ID -> AquariumTintPreset.CLASSIC_WATER
        else -> if (activeTheme.isDark) AquariumTintPreset.AQUA_DREAM else AquariumTintPreset.CLASSIC_WATER
    }
    val syncedPalette = when (activeTheme.id) {
        DefaultThemes.AQUA_DREAM_ID -> LunariMantlePalette.AQUA_TEAL
        DefaultThemes.MIDNIGHT_GALAXY_ID -> LunariMantlePalette.ROYAL_BLUE
        DefaultThemes.LAVENDER_DREAM_ID -> LunariMantlePalette.LAVENDER_MIST
        DefaultThemes.FOREST_MEMORIES_ID -> LunariMantlePalette.EMERALD_SEA
        DefaultThemes.VINTAGE_JOURNAL_ID -> LunariMantlePalette.GOLD_CELESTIAL
        DefaultThemes.OCEAN_GLASS_ID -> LunariMantlePalette.AQUA_TEAL
        DefaultThemes.CLOUD_BLUE_ID -> LunariMantlePalette.ROYAL_BLUE
        DefaultThemes.BLUSH_PINK_ID -> LunariMantlePalette.ROSE_CORAL
        DefaultThemes.CLOUD_PINK_BLUE_ID -> LunariMantlePalette.LAVENDER_MIST
        DefaultThemes.CLOUD_YELLOW_BLUE_ID -> LunariMantlePalette.GOLD_CELESTIAL
        else -> saved.mantlePalette
    }
    val syncedOrnament = when (activeTheme.id) {
        DefaultThemes.MIDNIGHT_GALAXY_ID -> LunariOrnament.ORBIT_STARS
        DefaultThemes.AQUA_DREAM_ID, DefaultThemes.OCEAN_GLASS_ID, DefaultThemes.CLOUD_BLUE_ID, DefaultThemes.CLOUD_PINK_BLUE_ID, DefaultThemes.CLOUD_YELLOW_BLUE_ID -> LunariOrnament.BUBBLE_AURA
        DefaultThemes.LAVENDER_DREAM_ID, DefaultThemes.BLUSH_PINK_ID -> LunariOrnament.MOON_CRESCENT
        DefaultThemes.FOREST_MEMORIES_ID -> LunariOrnament.FIREFLIES
        else -> saved.ornament
    }
    return saved.copy(
        aquariumTint = syncedTint,
        mantlePalette = syncedPalette,
        ornament = syncedOrnament
    )
}

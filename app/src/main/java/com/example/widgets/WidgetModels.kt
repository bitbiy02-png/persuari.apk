package com.example.widgets

import com.example.R

enum class PersuariWidgetType(
    val id: String,
    val title: String,
    val shortTitle: String,
    val description: String,
    val defaultWidthCells: Int,
    val defaultHeightCells: Int,
    val supportsPrivacyToggle: Boolean = false,
    val supportsGalleryOptions: Boolean = false,
    val supportsTodoOptions: Boolean = false,
    val supportsCalendarOptions: Boolean = false,
    val supportsLunariOptions: Boolean = false,
    val supportsJournalMode: Boolean = false
) {
    CALENDAR(
        id = "calendar",
        title = "Persuari Calendar",
        shortTitle = "Kalender",
        description = "Kalender bulanan dengan indikator agenda, navigasi bulan, dan pratinjau jadwal tanggal terpilih.",
        defaultWidthCells = 4,
        defaultHeightCells = 3,
        supportsCalendarOptions = true
    ),
    TODO(
        id = "todo",
        title = "Persuari To-Do List",
        shortTitle = "To-Do List",
        description = "Daftar tugas aktif dengan centang interaktif yang langsung tersinkronisasi ke aplikasi Persuari.",
        defaultWidthCells = 4,
        defaultHeightCells = 2,
        supportsTodoOptions = true
    ),
    GALLERY(
        id = "gallery",
        title = "Persuari Visual Gallery",
        shortTitle = "Galeri Visual",
        description = "Bingkai foto pribadi dari arsip atau koleksi favoritmu dengan pergantian cepat & gaya bingkai.",
        defaultWidthCells = 2,
        defaultHeightCells = 2,
        supportsGalleryOptions = true
    ),
    JOURNAL(
        id = "journal",
        title = "Persuari Journal",
        shortTitle = "Jurnal & Pikiran",
        description = "Cuplikan jurnal, Pikiran Hari Ini, atau catatan pribadi dengan kontrol privasi bawaan.",
        defaultWidthCells = 4,
        defaultHeightCells = 2,
        supportsPrivacyToggle = true,
        supportsJournalMode = true
    ),
    LUNARI(
        id = "lunari",
        title = "Lunari AI Widget",
        shortTitle = "Lunari AI",
        description = "Sahabat pari manta biru Lunari dengan sapaan personal, pesan harian, dan akses cepat obrolan.",
        defaultWidthCells = 4,
        defaultHeightCells = 2,
        supportsLunariOptions = true
    ),
    DAILY_INSIGHT(
        id = "daily_insight",
        title = "Persuari AI Daily Insight",
        shortTitle = "Insight Harian",
        description = "Ringkasan jadwal nyata, pengingat prioritas, dan refleksi harian dari data aslimu.",
        defaultWidthCells = 4,
        defaultHeightCells = 2,
        supportsPrivacyToggle = true
    );

    companion object {
        fun fromId(id: String?): PersuariWidgetType =
            entries.firstOrNull { it.id == id } ?: CALENDAR
    }
}

enum class WidgetSizeClass {
    SMALL,
    MEDIUM,
    LARGE
}

enum class WidgetThemePreset(
    val id: String,
    val label: String,
    val topColorHex: Long,
    val bottomColorHex: Long,
    val borderColorHex: Long,
    val accentColorHex: Long,
    val textColorHex: Long,
    val secondaryTextHex: Long,
    val isDark: Boolean
) {
    PERSUARI_GLASS(
        id = "persuari_glass",
        label = "Soft Blue Glass",
        topColorHex = 0xFFDCEEFB,
        bottomColorHex = 0xFFB8DAF5,
        borderColorHex = 0xFFFFFFFF,
        accentColorHex = 0xFF1E5C8B,
        textColorHex = 0xFF0E2942,
        secondaryTextHex = 0xFF34597A,
        isDark = false
    ),
    DEEP_NAVY(
        id = "deep_navy",
        label = "Deep Navy Glass",
        topColorHex = 0xFF0F2D46,
        bottomColorHex = 0xFF081A2C,
        borderColorHex = 0xFF7AD2F2,
        accentColorHex = 0xFF63D7F5,
        textColorHex = 0xFFF2FBFF,
        secondaryTextHex = 0xFFB2D6EA,
        isDark = true
    ),
    VINTAGE_PAPER(
        id = "vintage_paper",
        label = "Kertas Persuari",
        topColorHex = 0xFFF7F1E6,
        bottomColorHex = 0xFFEDE2CE,
        borderColorHex = 0xFFD4C4AA,
        accentColorHex = 0xFFA64F34,
        textColorHex = 0xFF231D19,
        secondaryTextHex = 0xFF65594F,
        isDark = false
    ),
    OCEAN_MIST(
        id = "ocean_mist",
        label = "Kabut Samudra",
        topColorHex = 0xFF1C4E68,
        bottomColorHex = 0xFF103044,
        borderColorHex = 0xFF9DE3F7,
        accentColorHex = 0xFF8EE5F8,
        textColorHex = 0xFFF4FCFF,
        secondaryTextHex = 0xFFC0E4F2,
        isDark = true
    ),
    DARK_COSMOS(
        id = "dark_cosmos",
        label = "Kosmos Malam",
        topColorHex = 0xFF161C3B,
        bottomColorHex = 0xFF0C1026,
        borderColorHex = 0xFFA4B9FF,
        accentColorHex = 0xFF9AB4FF,
        textColorHex = 0xFFF3F6FF,
        secondaryTextHex = 0xFFBDC7EB,
        isDark = true
    ),
    CUSTOM_COLOR(
        id = "custom_color",
        label = "Warna Pilihan",
        topColorHex = 0xFF173D5C,
        bottomColorHex = 0xFF0E273D,
        borderColorHex = 0xFF85D4F2,
        accentColorHex = 0xFF72D2F0,
        textColorHex = 0xFFF4FBFF,
        secondaryTextHex = 0xFFB6D7E8,
        isDark = true
    );

    companion object {
        fun fromId(id: String?): WidgetThemePreset =
            entries.firstOrNull { it.id == id } ?: PERSUARI_GLASS
    }
}

enum class WidgetCornerStyle(
    val id: String,
    val label: String,
    val radiusDp: Float
) {
    EDITORIAL("editorial", "Tegas (12dp)", 12f),
    ROUNDED("rounded", "Lembut (22dp)", 22f),
    PILL("pill", "Kapsul (30dp)", 30f);

    companion object {
        fun fromId(id: String?): WidgetCornerStyle =
            entries.firstOrNull { it.id == id } ?: ROUNDED
    }
}

enum class WidgetFontStyle(
    val id: String,
    val label: String,
    val fontRes: Int
) {
    MODERN_SANS("modern_sans", "Modern Bersih", R.font.plus_jakarta_sans),
    EDITORIAL_SERIF("editorial_serif", "Editorial Serif", R.font.playfair_display),
    CLASSIC_LITERARY("classic_literary", "Sastra Klasik", R.font.lora),
    HANDWRITTEN("handwritten", "Tulisan Tangan", R.font.caveat),
    ARCHIVE_MONO("archive_mono", "Arsip Mono", R.font.jetbrains_mono);

    companion object {
        fun fromId(id: String?): WidgetFontStyle =
            entries.firstOrNull { it.id == id } ?: MODERN_SANS
    }
}

enum class WidgetToneMode(val id: String, val label: String) {
    AUTO("auto", "Ikuti Preset"),
    LIGHT("light", "Terang"),
    DARK("dark", "Gelap");

    companion object {
        fun fromId(id: String?): WidgetToneMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class WidgetGallerySource(val id: String, val label: String) {
    FAVORITES("favorites", "Foto Favorit"),
    ALL_PHOTOS("all_photos", "Semua Arsip Foto"),
    SINGLE_PHOTO("single_photo", "Foto Pilihan"),
    COLLECTION("collection", "Koleksi Tertentu");

    companion object {
        fun fromId(id: String?): WidgetGallerySource =
            entries.firstOrNull { it.id == id } ?: FAVORITES
    }
}

enum class WidgetGalleryLayout(val id: String, val label: String) {
    FEATURE_CARD("feature_card", "Bingkai Penuh"),
    POLAROID_FRAME("polaroid_frame", "Bingkai Arsip"),
    DUO_COLLAGE("duo_collage", "Kolase Ganda");

    companion object {
        fun fromId(id: String?): WidgetGalleryLayout =
            entries.firstOrNull { it.id == id } ?: FEATURE_CARD
    }
}

enum class WidgetJournalContentMode(val id: String, val label: String) {
    LATEST_JOURNAL("latest_journal", "Jurnal Terbaru"),
    PIKIRAN_HARI_INI("pikiran_hari_ini", "Pikiran Hari Ini"),
    LATEST_NOTE("latest_note", "Catatan Terbaru"),
    FAVORITE_JOURNAL("favorite_journal", "Jurnal Favorit");

    companion object {
        fun fromId(id: String?): WidgetJournalContentMode =
            entries.firstOrNull { it.id == id } ?: LATEST_JOURNAL
    }
}

enum class WidgetLunariMoodPreset(val id: String, val label: String, val drawableRes: Int) {
    GREETING("greeting", "Menyapa Hangat", R.drawable.mascot_greeting),
    IDLE("idle", "Tenang Menemani", R.drawable.mascot_idle),
    HAPPY("happy", "Ceria", R.drawable.mascot_happy),
    THINKING("thinking", "Reflektif", R.drawable.mascot_thinking),
    EXCITED("excited", "Bersemangat", R.drawable.mascot_excited),
    SLEEPING("sleeping", "Istirahat Malam", R.drawable.mascot_sleeping);

    companion object {
        fun fromId(id: String?): WidgetLunariMoodPreset =
            entries.firstOrNull { it.id == id } ?: GREETING
    }
}

data class WidgetConfig(
    val widgetType: PersuariWidgetType = PersuariWidgetType.CALENDAR,
    val themePreset: WidgetThemePreset = WidgetThemePreset.PERSUARI_GLASS,
    val toneMode: WidgetToneMode = WidgetToneMode.AUTO,
    val customBgColorHex: Long = 0xFF173D5CL,
    val customTextColorHex: Long = 0L, // 0L means auto from preset/tone
    val customBgImagePath: String = "",
    val transparencyAlpha: Float = 0.90f, // 0.35f .. 1.0f
    val cornerStyle: WidgetCornerStyle = WidgetCornerStyle.ROUNDED,
    val fontStyle: WidgetFontStyle = WidgetFontStyle.MODERN_SANS,
    val showHeader: Boolean = true,
    val showMetadata: Boolean = true,
    val privacyHideSensitiveText: Boolean = true,
    val maxTodoItems: Int = 4,
    val showCompletedTodos: Boolean = false,
    val gallerySource: WidgetGallerySource = WidgetGallerySource.FAVORITES,
    val galleryLayout: WidgetGalleryLayout = WidgetGalleryLayout.FEATURE_CARD,
    val selectedPhotoId: Long = 0L,
    val selectedCollectionId: Long = 0L,
    val journalContentMode: WidgetJournalContentMode = WidgetJournalContentMode.LATEST_JOURNAL,
    val lunariMoodPreset: WidgetLunariMoodPreset = WidgetLunariMoodPreset.GREETING
)

data class CachedDailyInsight(
    val headline: String = "",
    val detail: String = "",
    val reflectionPrompt: String = "",
    val dataFingerprint: String = "",
    val isAiGenerated: Boolean = false,
    val generatedAtMillis: Long = 0L
)

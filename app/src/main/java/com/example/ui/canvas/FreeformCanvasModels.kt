package com.example.ui.canvas

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.UUID

enum class CanvasToolMode(val id: String, val label: String) {
    SELECT("SELECT", "Pilih"),
    TEXT("TEXT", "Teks"),
    PEN("PEN", "Pena"),
    HIGHLIGHTER("HIGHLIGHTER", "Stabilo"),
    ERASER("ERASER", "Hapus"),
    LASSO("LASSO", "Lasso")
}

enum class CanvasPaperStyle(
    val id: String,
    val label: String,
    val canvasHex: Long,
    val dotOrGridHex: Long,
    val isDark: Boolean,
    val showGridLines: Boolean,
    val showDots: Boolean
) {
    CINEMATIC_DARK("CINEMATIC_DARK", "Sinematik Gelap", 0xFF12161E, 0xFF283142, true, false, true),
    MIDNIGHT_GRID("MIDNIGHT_GRID", "Grid Malam", 0xFF151B26, 0xFF2B364A, true, true, false),
    OBSIDIAN_PLAIN("OBSIDIAN_PLAIN", "Obsidian Polos", 0xFF0F1319, 0xFF1D2430, true, false, false),
    WARM_PAPER("WARM_PAPER", "Kertas Hangat", 0xFFF6F2E9, 0xFFD9D1C3, false, false, true),
    PAPER_GRID("PAPER_GRID", "Grid Kertas", 0xFFFBF8F1, 0xFFE2DDD0, false, true, false);

    companion object {
        fun fromId(id: String?): CanvasPaperStyle =
            entries.firstOrNull { it.id == id } ?: CINEMATIC_DARK
    }
}

enum class CanvasTextAlignment(val id: String, val label: String) {
    START("START", "Kiri"),
    CENTER("CENTER", "Tengah"),
    END("END", "Kanan");

    companion object {
        fun fromId(id: String?): CanvasTextAlignment =
            entries.firstOrNull { it.id == id } ?: START
    }
}

data class CanvasPoint(
    val x: Float,
    val y: Float
)

data class CanvasStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<CanvasPoint>,
    val colorHex: String,
    val strokeWidth: Float,
    val alpha: Float = 1f,
    val isHighlighter: Boolean = false
)

sealed class CanvasElement {
    abstract val id: String
    abstract val x: Float
    abstract val y: Float
    abstract val width: Float
    abstract val height: Float
    abstract val rotationDegrees: Float
    abstract val zIndex: Int

    abstract fun withGeometry(
        x: Float = this.x,
        y: Float = this.y,
        width: Float = this.width,
        height: Float = this.height,
        rotationDegrees: Float = this.rotationDegrees,
        zIndex: Int = this.zIndex
    ): CanvasElement
}

data class TextElement(
    override val id: String = UUID.randomUUID().toString(),
    override val x: Float,
    override val y: Float,
    override val width: Float = 240f,
    override val height: Float = 68f,
    override val rotationDegrees: Float = 0f,
    override val zIndex: Int = 0,
    val text: String = "",
    val fontSizeSp: Float = 16f,
    val colorHex: String = "#F2F4F8",
    val highlightHex: String = "",
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val alignment: CanvasTextAlignment = CanvasTextAlignment.START,
    val fontId: String = "jakarta"
) : CanvasElement() {
    override fun withGeometry(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotationDegrees: Float,
        zIndex: Int
    ): CanvasElement = copy(
        x = x,
        y = y,
        width = width,
        height = height,
        rotationDegrees = rotationDegrees,
        zIndex = zIndex
    )
}

data class ImageElement(
    override val id: String = UUID.randomUUID().toString(),
    override val x: Float,
    override val y: Float,
    override val width: Float = 220f,
    override val height: Float = 170f,
    override val rotationDegrees: Float = 0f,
    override val zIndex: Int = 0,
    val imagePath: String,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val caption: String = ""
) : CanvasElement() {
    override fun withGeometry(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotationDegrees: Float,
        zIndex: Int
    ): CanvasElement = copy(
        x = x,
        y = y,
        width = width,
        height = height,
        rotationDegrees = rotationDegrees,
        zIndex = zIndex
    )
}

data class DrawingElement(
    override val id: String = UUID.randomUUID().toString(),
    override val x: Float = 0f,
    override val y: Float = 0f,
    override val width: Float = 160f,
    override val height: Float = 160f,
    override val rotationDegrees: Float = 0f,
    override val zIndex: Int = 0,
    val strokes: List<CanvasStroke> = emptyList()
) : CanvasElement() {
    override fun withGeometry(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotationDegrees: Float,
        zIndex: Int
    ): CanvasElement = copy(
        x = x,
        y = y,
        width = width,
        height = height,
        rotationDegrees = rotationDegrees,
        zIndex = zIndex
    )
}

data class StickerElement(
    override val id: String = UUID.randomUUID().toString(),
    override val x: Float,
    override val y: Float,
    override val width: Float = 88f,
    override val height: Float = 88f,
    override val rotationDegrees: Float = 0f,
    override val zIndex: Int = 0,
    val stickerKey: String,
    val tintHex: String = "#F4C266"
) : CanvasElement() {
    override fun withGeometry(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotationDegrees: Float,
        zIndex: Int
    ): CanvasElement = copy(
        x = x,
        y = y,
        width = width,
        height = height,
        rotationDegrees = rotationDegrees,
        zIndex = zIndex
    )
}

data class NoteCardElement(
    override val id: String = UUID.randomUUID().toString(),
    override val x: Float,
    override val y: Float,
    override val width: Float = 240f,
    override val height: Float = 152f,
    override val rotationDegrees: Float = 0f,
    override val zIndex: Int = 0,
    val title: String = "Gagasan",
    val body: String = "",
    val cardColorHex: String = "#1E293B",
    val accentColorHex: String = "#60A5FA"
) : CanvasElement() {
    override fun withGeometry(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        rotationDegrees: Float,
        zIndex: Int
    ): CanvasElement = copy(
        x = x,
        y = y,
        width = width,
        height = height,
        rotationDegrees = rotationDegrees,
        zIndex = zIndex
    )
}

data class FreeformCanvasDocument(
    val version: Int = 1,
    val canvasWidth: Float = 1800f,
    val canvasHeight: Float = 2400f,
    val paperStyle: CanvasPaperStyle = CanvasPaperStyle.CINEMATIC_DARK,
    val elements: List<CanvasElement> = emptyList()
)

data class CanvasStickerOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val defaultTintHex: String
)

data class NoteCardThemeOption(
    val id: String,
    val label: String,
    val cardHex: String,
    val accentHex: String
)

object FreeformCanvasPalette {
    val inkColors: List<Pair<String, String>> = listOf(
        "#F2F4F8" to "Putih Terang",
        "#1E222A" to "Hitam Tinta",
        "#EF4444" to "Merah Koral",
        "#3B82F6" to "Biru Langit",
        "#F59E0B" to "Kuning Emas",
        "#10B981" to "Hijau Mint",
        "#A855F7" to "Ungu Violet"
    )

    val highlightColors: List<Pair<String, String>> = listOf(
        "" to "Tanpa Stabilo",
        "#FFF176" to "Kuning",
        "#6EE7B7" to "Mint",
        "#7DD3FC" to "Biru",
        "#F9A8D4" to "Mawar",
        "#FDBA74" to "Persik"
    )

    val noteCardThemes: List<NoteCardThemeOption> = listOf(
        NoteCardThemeOption("ocean", "Biru Malam", "#1B283C", "#60A5FA"),
        NoteCardThemeOption("emerald", "Hutan Teduh", "#182D27", "#34D399"),
        NoteCardThemeOption("amber", "Oker Hangat", "#2E2417", "#FBBF24"),
        NoteCardThemeOption("plum", "Senja Plum", "#2B1E36", "#C084FC"),
        NoteCardThemeOption("coral", "Terakota", "#331E1D", "#F87171")
    )

    val stickerCatalog: List<CanvasStickerOption> = listOf(
        CanvasStickerOption("sparkle", "Kilau", Icons.Outlined.AutoAwesome, "#FBBF24"),
        CanvasStickerOption("star", "Bintang", Icons.Outlined.Star, "#FDE047"),
        CanvasStickerOption("idea", "Ide", Icons.Outlined.Lightbulb, "#60A5FA"),
        CanvasStickerOption("heart", "Suka", Icons.Outlined.Favorite, "#FB7185"),
        CanvasStickerOption("pin", "Semat", Icons.Outlined.PushPin, "#34D399"),
        CanvasStickerOption("bookmark", "Markah", Icons.Outlined.Bookmark, "#A78BFA"),
        CanvasStickerOption("bolt", "Energi", Icons.Outlined.Bolt, "#F97316"),
        CanvasStickerOption("flag", "Prioritas", Icons.Outlined.Flag, "#F87171"),
        CanvasStickerOption("flower", "Botani", Icons.Outlined.LocalFlorist, "#F472B6"),
        CanvasStickerOption("moon", "Lunari", Icons.Outlined.NightlightRound, "#93C5FD"),
        CanvasStickerOption("sun", "Pagi", Icons.Outlined.WbSunny, "#FCD34D"),
        CanvasStickerOption("celebration", "Momen", Icons.Outlined.Celebration, "#38BDF8")
    )

    fun stickerByKey(key: String): CanvasStickerOption =
        stickerCatalog.firstOrNull { it.key == key } ?: stickerCatalog.first()
}

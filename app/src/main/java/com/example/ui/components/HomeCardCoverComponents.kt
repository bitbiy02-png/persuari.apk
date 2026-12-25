package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalUniverseColors
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Per-card background cover customization persisted locally for the Home dashboard.
 * [offsetX] and [offsetY] are stored as fractions of the card width/height so framing
 * adapts consistently across the editor preview, phones, foldables, and tablets.
 */
data class HomeCardCoverConfig(
    val imagePath: String = "",
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val overlayAlpha: Float = DEFAULT_OVERLAY_ALPHA
) {
    val isActive: Boolean
        get() = imagePath.isNotBlank() && File(imagePath).let { it.exists() && it.length() > 0L }

    fun normalized(): HomeCardCoverConfig {
        val clampedScale = scale.coerceIn(MIN_SCALE, MAX_SCALE)
        val limit = maxNormalizedOffset(clampedScale)
        return copy(
            scale = clampedScale,
            offsetX = offsetX.coerceIn(-limit, limit),
            offsetY = offsetY.coerceIn(-limit, limit),
            overlayAlpha = overlayAlpha.coerceIn(0f, MAX_OVERLAY_ALPHA)
        )
    }

    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 3f
        const val DEFAULT_OVERLAY_ALPHA = 0.40f
        const val MAX_OVERLAY_ALPHA = 0.82f

        fun maxNormalizedOffset(scale: Float): Float {
            return ((scale.coerceIn(MIN_SCALE, MAX_SCALE) - 1f) * 0.65f + 0.25f)
        }
    }
}

object HomeCardCoverStore {
    private const val PREFS_NAME = "persuari_home_card_covers"
    private const val KEY_COVERS_JSON = "card_covers_map_v1"
    private const val COVERS_FOLDER = "home_card_covers"

    fun coversDir(context: Context): File {
        return File(context.filesDir, COVERS_FOLDER).apply {
            if (!exists()) mkdirs()
        }
    }

    fun loadAll(context: Context): Map<String, HomeCardCoverConfig> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_COVERS_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = linkedMapOf<String, HomeCardCoverConfig>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val cardId = keys.next()
                val obj = root.optJSONObject(cardId) ?: continue
                val path = obj.optString("imagePath", "")
                if (path.isNotBlank() && File(path).exists()) {
                    result[cardId] = HomeCardCoverConfig(
                        imagePath = path,
                        scale = obj.optDouble("scale", 1.0).toFloat(),
                        offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
                        offsetY = obj.optDouble("offsetY", 0.0).toFloat(),
                        overlayAlpha = obj.optDouble(
                            "overlayAlpha",
                            HomeCardCoverConfig.DEFAULT_OVERLAY_ALPHA.toDouble()
                        ).toFloat()
                    ).normalized()
                }
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    fun saveCover(
        context: Context,
        cardId: String,
        config: HomeCardCoverConfig
    ): Map<String, HomeCardCoverConfig> {
        val current = loadAll(context).toMutableMap()
        val previousPath = current[cardId]?.imagePath
        val normalized = config.normalized()
        current[cardId] = normalized
        persistMap(context, current)

        if (!previousPath.isNullOrBlank() && previousPath != normalized.imagePath) {
            deleteIfManagedCover(context, previousPath)
        }
        return current.toMap()
    }

    fun removeCover(context: Context, cardId: String): Map<String, HomeCardCoverConfig> {
        val current = loadAll(context).toMutableMap()
        val removed = current.remove(cardId)
        persistMap(context, current)
        if (removed != null && removed.imagePath.isNotBlank()) {
            deleteIfManagedCover(context, removed.imagePath)
        }
        return current.toMap()
    }

    fun clearAll(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_COVERS_JSON)
            .apply()
        coversDir(context).listFiles()?.forEach { runCatching { it.delete() } }
    }

    /**
     * Stages a picked gallery/document [sourceUri] immediately as a downsampled JPEG inside
     * private storage so URI permission cannot expire while the user edits zoom/position/overlay.
     */
    fun stagePickedCoverImage(
        context: Context,
        sourceUri: Uri,
        maxDimensionPx: Int = 1080,
        jpegQuality: Int = 84
    ): Result<String> {
        val stagedFile = File(coversDir(context), ".staged_cover_${System.currentTimeMillis()}.jpg")
        return SafeImageProcessor.downsampleAndCompressUri(
            context = context,
            sourceUri = sourceUri,
            destinationFile = stagedFile,
            maxDimensionPx = maxDimensionPx,
            jpegQuality = jpegQuality,
            preferRgb565 = true
        ).map { it.absolutePath }
    }

    /**
     * Promotes a staged `.staged_cover_*.jpg` file into the final persistent cover file for [cardId].
     */
    fun commitStagedCoverFile(
        context: Context,
        stagedPath: String,
        cardId: String
    ): Result<String> = runCatching {
        val staged = File(stagedPath)
        if (!staged.exists() || staged.length() <= 0L) {
            throw IllegalStateException("Pratinjau gambar sampul tidak ditemukan atau kosong.")
        }
        val safeId = cardId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36)
        val destFile = File(coversDir(context), "cover_${safeId}_${System.currentTimeMillis()}.jpg")
        if (!staged.renameTo(destFile)) {
            staged.copyTo(destFile, overwrite = true)
            staged.delete()
        }
        if (!destFile.exists() || destFile.length() <= 0L) {
            throw IllegalStateException("Gagal memindahkan gambar sampul ke penyimpanan permanen.")
        }
        destFile.absolutePath
    }

    fun cleanupStagedCover(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.name.startsWith(".staged_cover_") &&
                file.canonicalFile.parentFile == coversDir(context).canonicalFile
            ) {
                file.delete()
            }
        }
    }

    /**
     * Decodes a picked image with subsampling and scales it down to at most [maxDimensionPx]
     * on the longest edge before saving as a compressed JPEG inside app-private storage,
     * returning a detailed [Result] error when unsuccessful.
     */
    fun compressAndCopyImageResult(
        context: Context,
        sourceUri: Uri,
        cardId: String,
        maxDimensionPx: Int = 1080,
        jpegQuality: Int = 82
    ): Result<String> {
        val safeId = cardId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(36)
        val destFile = File(coversDir(context), "cover_${safeId}_${System.currentTimeMillis()}.jpg")
        return SafeImageProcessor.downsampleAndCompressUri(
            context = context,
            sourceUri = sourceUri,
            destinationFile = destFile,
            maxDimensionPx = maxDimensionPx,
            jpegQuality = jpegQuality,
            preferRgb565 = true
        ).map { it.absolutePath }
    }

    /**
     * Legacy nullable wrapper around [compressAndCopyImageResult].
     */
    fun compressAndCopyImage(
        context: Context,
        sourceUri: Uri,
        cardId: String,
        maxDimensionPx: Int = 1080,
        jpegQuality: Int = 82
    ): String? = compressAndCopyImageResult(
        context = context,
        sourceUri = sourceUri,
        cardId = cardId,
        maxDimensionPx = maxDimensionPx,
        jpegQuality = jpegQuality
    ).getOrNull()

    private fun deleteIfManagedCover(context: Context, path: String) {
        runCatching {
            val target = File(path)
            val dir = coversDir(context).canonicalFile
            if (target.exists() && target.canonicalFile.parentFile == dir) {
                target.delete()
            }
        }
    }

    private fun persistMap(context: Context, map: Map<String, HomeCardCoverConfig>) {
        val root = JSONObject()
        map.forEach { (cardId, cfg) ->
            root.put(
                cardId,
                JSONObject().apply {
                    put("imagePath", cfg.imagePath)
                    put("scale", cfg.scale.toDouble())
                    put("offsetX", cfg.offsetX.toDouble())
                    put("offsetY", cfg.offsetY.toDouble())
                    put("overlayAlpha", cfg.overlayAlpha.toDouble())
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COVERS_JSON, root.toString())
            .apply()
    }
}

/**
 * Renders an ocean-glass tinted custom image cover clipped strictly to the card's [shape],
 * falling back to [defaultContent] when no custom cover is configured for the card.
 */
@Composable
fun HomeCardCoverBackgroundLayer(
    config: HomeCardCoverConfig?,
    shape: Shape,
    modifier: Modifier = Modifier.fillMaxSize(),
    contentDescription: String? = null,
    defaultContent: @Composable BoxScope.() -> Unit = {}
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier = modifier
            .clip(shape)
            .onSizeChanged { boxSize = it }
    ) {
        if (config != null && config.isActive) {
            val clamped = remember(config) { config.normalized() }
            val coverFile = remember(clamped.imagePath) { File(clamped.imagePath) }
            val widthPx = boxSize.width.toFloat()
            val heightPx = boxSize.height.toFloat()
            BoundedAsyncImage(
                model = coverFile,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                maxDecodePx = 960,
                preferRgb565 = true,
                modifier = Modifier.fillMaxSize(),
                imageModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = clamped.scale
                        scaleY = clamped.scale
                        translationX = clamped.offsetX * widthPx
                        translationY = clamped.offsetY * heightPx
                    },
                fallbackContent = { defaultContent() }
            )
            val topAlpha = (clamped.overlayAlpha * 0.78f).coerceIn(0f, 0.85f)
            val bottomAlpha = (clamped.overlayAlpha * 1.12f).coerceIn(0f, 0.90f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0A2434).copy(alpha = topAlpha),
                                Color(0xFF051824).copy(alpha = bottomAlpha)
                            )
                        )
                    )
            )
        } else {
            defaultContent()
        }
    }
}

/**
 * Subtle glassmorphic three-dot (...) menu button mounted inside each Home card
 * to change, reposition, or remove that card's custom background cover.
 */
@Composable
fun HomeCardOverflowMenuButton(
    cardId: String,
    cardLabel: String,
    hasCustomCover: Boolean,
    overCoverImage: Boolean,
    onChangeCover: () -> Unit,
    onAdjustCover: () -> Unit,
    onRemoveCover: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    var expanded by remember { mutableStateOf(false) }

    val pillBg = if (overCoverImage) {
        Color(0xFF061B26).copy(alpha = 0.44f)
    } else {
        uColors.sandSurface.copy(alpha = 0.92f)
    }
    val pillBorder = if (overCoverImage) {
        Color.White.copy(alpha = 0.34f)
    } else {
        uColors.hairlineBorder
    }
    val dotsTint = if (overCoverImage) Color.White else uColors.inkSecondary

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .semantics { contentDescription = "Menu sampul $cardLabel" }
                .testTag("card_cover_menu_$cardId")
                .clickable { expanded = true },
            shape = RoundedCornerShape(50),
            color = pillBg,
            border = BorderStroke(0.75.dp, pillBorder)
        ) {
            Text(
                text = "•••",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp
                ),
                color = dotsTint,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = uColors.cardSurfaceSolid,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, uColors.hairlineBorder)
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Ubah Sampul",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = uColors.inkPrimary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = null,
                        tint = uColors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                onClick = {
                    expanded = false
                    onChangeCover()
                },
                modifier = Modifier.testTag("card_cover_change_$cardId")
            )
            if (hasCustomCover) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Atur Posisi & Overlay",
                            style = MaterialTheme.typography.bodyMedium,
                            color = uColors.inkPrimary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = uColors.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        expanded = false
                        onAdjustCover()
                    },
                    modifier = Modifier.testTag("card_cover_adjust_$cardId")
                )
                HorizontalDivider(color = uColors.hairlineBorder, thickness = 0.6.dp)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Hapus Sampul",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = uColors.error
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = uColors.error,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        expanded = false
                        onRemoveCover()
                    },
                    modifier = Modifier.testTag("card_cover_remove_$cardId")
                )
            }
        }
    }
}

/**
 * Clean, simplified dialog editor to pan, pinch-zoom (or slider-zoom),
 * and adjust overlay darkness for an individual Home card cover.
 */
@Composable
fun HomeCardCoverEditorDialog(
    cardLabel: String,
    aspectRatio: Float,
    imageModel: Any,
    initialConfig: HomeCardCoverConfig,
    isSaving: Boolean,
    errorMessage: String? = null,
    onPickDifferentImage: () -> Unit,
    onPickFromFiles: (() -> Unit)? = null,
    onRemoveCover: (() -> Unit)?,
    onDismiss: () -> Unit,
    onSave: (scale: Float, offsetX: Float, offsetY: Float, overlayAlpha: Float) -> Unit
) {
    val uColors = LocalUniverseColors.current
    val normalizedInit = remember(initialConfig, imageModel) { initialConfig.normalized() }
    var scale by remember(imageModel) { mutableFloatStateOf(normalizedInit.scale) }
    var offsetX by remember(imageModel) { mutableFloatStateOf(normalizedInit.offsetX) }
    var offsetY by remember(imageModel) { mutableFloatStateOf(normalizedInit.offsetY) }
    var overlayAlpha by remember(imageModel) { mutableFloatStateOf(normalizedInit.overlayAlpha) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }

    val previewCorner = RoundedCornerShape(uColors.cardCorner)

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .padding(horizontal = 20.dp)
                .testTag("home_card_cover_editor_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = uColors.cardSurfaceSolid,
            border = BorderStroke(1.dp, uColors.hairlineBorder),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Atur Sampul",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = uColors.inkPrimary
                        )
                        Text(
                            text = cardLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = uColors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(uColors.sandSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Tutup editor sampul",
                                tint = uColors.inkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = uColors.error.copy(alpha = 0.14f),
                        border = BorderStroke(0.9.dp, uColors.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cover_editor_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = uColors.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = uColors.error
                            )
                        }
                    }
                }

                // Live interactive preview clipped to card corner radius
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 152.dp, max = 220.dp)
                        .aspectRatio(aspectRatio.coerceIn(0.85f, 2.2f), matchHeightConstraintsFirst = false)
                        .clip(previewCorner)
                        .background(Color(0xFF0A2434))
                        .border(1.1.dp, uColors.hairlineBorder, previewCorner)
                        .onSizeChanged { previewSize = it }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(
                                    HomeCardCoverConfig.MIN_SCALE,
                                    HomeCardCoverConfig.MAX_SCALE
                                )
                                val w = previewSize.width.coerceAtLeast(1).toFloat()
                                val h = previewSize.height.coerceAtLeast(1).toFloat()
                                val limit = HomeCardCoverConfig.maxNormalizedOffset(newScale)
                                scale = newScale
                                offsetX = (offsetX + pan.x / w).coerceIn(-limit, limit)
                                offsetY = (offsetY + pan.y / h).coerceIn(-limit, limit)
                            }
                        }
                        .testTag("cover_editor_preview")
                ) {
                    BoundedAsyncImage(
                        model = imageModel,
                        contentDescription = "Pratinjau sampul $cardLabel",
                        contentScale = ContentScale.Crop,
                        maxDecodePx = 960,
                        preferRgb565 = true,
                        modifier = Modifier.fillMaxSize(),
                        imageModifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offsetX * previewSize.width
                                translationY = offsetY * previewSize.height
                            }
                    )
                    val topAlpha = (overlayAlpha * 0.78f).coerceIn(0f, 0.85f)
                    val bottomAlpha = (overlayAlpha * 1.12f).coerceIn(0f, 0.90f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF0A2434).copy(alpha = topAlpha),
                                        Color(0xFF051824).copy(alpha = bottomAlpha)
                                    )
                                )
                            )
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp),
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF061B26).copy(alpha = 0.56f)
                    ) {
                        Text(
                            text = "Geser & cubit untuk atur posisi",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                // Clean Zoom & Overlay sliders
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Perbesar",
                            style = MaterialTheme.typography.labelMedium,
                            color = uColors.inkSecondary
                        )
                        Text(
                            text = "${(scale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = uColors.primary
                        )
                    }
                    Slider(
                        value = scale,
                        onValueChange = { next ->
                            val clamped = next.coerceIn(HomeCardCoverConfig.MIN_SCALE, HomeCardCoverConfig.MAX_SCALE)
                            val limit = HomeCardCoverConfig.maxNormalizedOffset(clamped)
                            scale = clamped
                            offsetX = offsetX.coerceIn(-limit, limit)
                            offsetY = offsetY.coerceIn(-limit, limit)
                        },
                        valueRange = HomeCardCoverConfig.MIN_SCALE..HomeCardCoverConfig.MAX_SCALE,
                        colors = SliderDefaults.colors(
                            thumbColor = uColors.primary,
                            activeTrackColor = uColors.primary,
                            inactiveTrackColor = uColors.sandSurface
                        ),
                        modifier = Modifier.testTag("cover_editor_zoom_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kegelapan",
                            style = MaterialTheme.typography.labelMedium,
                            color = uColors.inkSecondary
                        )
                        Text(
                            text = "${(overlayAlpha * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = uColors.primary
                        )
                    }
                    Slider(
                        value = overlayAlpha,
                        onValueChange = { overlayAlpha = it.coerceIn(0f, HomeCardCoverConfig.MAX_OVERLAY_ALPHA) },
                        valueRange = 0f..HomeCardCoverConfig.MAX_OVERLAY_ALPHA,
                        colors = SliderDefaults.colors(
                            thumbColor = uColors.primary,
                            activeTrackColor = uColors.primary,
                            inactiveTrackColor = uColors.sandSurface
                        ),
                        modifier = Modifier.testTag("cover_editor_overlay_slider")
                    )
                }

                // Balanced Media Row: Ganti Foto | Berkas
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onPickDifferentImage,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cover_editor_repick_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("Ganti Foto")
                    }
                    if (onPickFromFiles != null) {
                        OutlinedButton(
                            onClick = onPickFromFiles,
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, uColors.hairlineBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("cover_editor_files_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = uColors.inkPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Berkas", color = uColors.inkPrimary)
                        }
                    }
                }

                // Subtle Utility Row: Reset | Hapus
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                            overlayAlpha = HomeCardCoverConfig.DEFAULT_OVERLAY_ALPHA
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cover_editor_reset_button")
                    ) {
                        Text("Reset Posisi", color = uColors.inkSecondary)
                    }
                    if (onRemoveCover != null) {
                        TextButton(
                            onClick = onRemoveCover,
                            enabled = !isSaving,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("cover_editor_remove_button")
                        ) {
                            Text("Hapus Sampul", color = uColors.error)
                        }
                    }
                }

                // Spacious Footer Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(0.38f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Batal", color = uColors.inkSecondary)
                    }
                    Button(
                        onClick = { onSave(scale, offsetX, offsetY, overlayAlpha) },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = uColors.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(0.62f)
                            .height(48.dp)
                            .testTag("cover_editor_save_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Menyimpan...")
                        } else {
                            Text("Simpan", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

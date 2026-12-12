package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Renders customized note / journal / Cornell notebook cover in either:
 * - "HOME" thumbnail card mode (compact dashboard card preview)
 * - "NOTE" wide banner mode (inside readers & editors)
 */
@Composable
fun LunariCoverBanner(
    coverConfig: CoverStyleConfig,
    title: String,
    subtitle: String = "",
    modifier: Modifier = Modifier,
    height: Dp = 172.dp,
    cornerRadius: Dp = 20.dp,
    isHomeMode: Boolean = coverConfig.mode == "HOME",
    onClick: (() -> Unit)? = null
) {
    val startColor = RichTextCodec.parseHexColor(coverConfig.backgroundHex) ?: Color(0xFF92B6E4)
    val endColor = RichTextCodec.parseHexColor(coverConfig.gradientEndHex) ?: Color(0xFFDCEAF8)
    val coverFile = remember(coverConfig.imagePath) {
        coverConfig.imagePath
            .takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
    }
    val hasPhoto = coverFile != null
    val isDarkCard = coverConfig.templateId == "midnight_study"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
        tonalElevation = 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                coverFile != null -> {
                    BoundedAsyncImage(
                        model = coverFile,
                        contentDescription = title.ifBlank { "Sampul catatan" },
                        contentScale = ContentScale.Crop,
                        maxDecodePx = if (isHomeMode) 640 else 960,
                        preferRgb565 = true,
                        modifier = Modifier.fillMaxSize(),
                        imageModifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = coverConfig.scale
                                scaleY = coverConfig.scale
                                translationX = coverConfig.offsetX * size.width * 0.35f
                                translationY = coverConfig.offsetY * size.height * 0.35f
                            },
                        fallbackContent = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.linearGradient(colors = listOf(startColor, endColor)))
                            )
                        }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.12f),
                                        Color.Black.copy(alpha = 0.48f)
                                    )
                                )
                            )
                    )
                }
                coverConfig.templateId == "plaid_linen" -> {
                    Image(
                        painter = painterResource(id = R.drawable.bg_library_plaid),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = coverConfig.scale.coerceAtLeast(1f)
                                scaleY = coverConfig.scale.coerceAtLeast(1f)
                            }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x401E324B))
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(colors = listOf(startColor, endColor)))
                    )
                }
            }

            if (coverConfig.showTitleOnCover && (title.isNotBlank() || subtitle.isNotBlank())) {
                val inkColor = if (hasPhoto || isDarkCard || coverConfig.templateId == "plaid_linen") {
                    Color.White
                } else {
                    Color(0xFF1E2633)
                }
                Column(
                    modifier = Modifier
                        .align(if (isHomeMode) Alignment.BottomStart else Alignment.CenterStart)
                        .fillMaxWidth()
                        .padding(if (isHomeMode) 14.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (title.isNotBlank()) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (isHomeMode) 16.sp else 22.sp
                            ),
                            color = inkColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = inkColor.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive Cover Customizer Modal Sheet inspired by video (0:19-0:23):
 * - "Home" vs "Note" live preview toggle
 * - "Adjust position" pan & zoom interactive canvas
 * - Photo picker (zero-permission PickVisualMedia)
 * - Curated pastel templates & custom color swatches
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LunariCoverStudioSheet(
    initialConfig: CoverStyleConfig,
    noteTitle: String,
    noteSubtitle: String = "",
    onCopyImageUri: suspend (Uri) -> String?,
    onApply: (CoverStyleConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val scope = rememberCoroutineScope()

    var working by remember(initialConfig) { mutableStateOf(initialConfig) }
    var adjustPositionMode by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    val sessionImportedPaths = remember { mutableStateListOf<String>() }

    suspend fun deleteUnusedSessionFile(path: String) {
        if (path.isNotBlank() && path != initialConfig.imagePath && path != working.imagePath) {
            withContext(Dispatchers.IO) {
                runCatching { File(path).takeIf { it.exists() }?.delete() }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isImporting = true
                importError = null
                try {
                    val copiedPath = runCatching { onCopyImageUri(uri) }.getOrNull()
                    if (!copiedPath.isNullOrBlank() && File(copiedPath).let { it.exists() && it.length() > 0L }) {
                        val previousSessionPath = working.imagePath
                        sessionImportedPaths.add(copiedPath)
                        working = working.copy(
                            templateId = "custom_photo",
                            imagePath = copiedPath,
                            scale = 1.05f,
                            offsetX = 0f,
                            offsetY = 0f
                        )
                        if (previousSessionPath in sessionImportedPaths && previousSessionPath != copiedPath) {
                            deleteUnusedSessionFile(previousSessionPath)
                            sessionImportedPaths.remove(previousSessionPath)
                        }
                    } else {
                        importError = "Gambar gagal dimuat atau format tidak didukung. Silakan coba foto lain."
                    }
                } catch (_: Throwable) {
                    importError = "Gagal memproses gambar. Pastikan memori cukup dan coba lagi."
                } finally {
                    isImporting = false
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            scope.launch {
                sessionImportedPaths.forEach { path ->
                    if (path != initialConfig.imagePath) {
                        withContext(Dispatchers.IO) { runCatching { File(path).delete() } }
                    }
                }
            }
            onDismiss()
        },
        containerColor = uColors.cardSurface,
        contentColor = uColors.inkPrimary,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Customize Cover",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = uColors.inkPrimary
                    )
                    Text(
                        text = "Pratinjau Home & Catatan + atur posisi gambar",
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.inkMuted
                    )
                }
                Button(
                    onClick = {
                        val finalPath = working.imagePath
                        sessionImportedPaths
                            .filter { it != finalPath && it != initialConfig.imagePath }
                            .forEach { unused -> runCatching { File(unused).delete() } }
                        onApply(working)
                    },
                    enabled = !isImporting,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("cover_studio_apply")
                ) {
                    Text("Simpan")
                }
            }

            importError?.takeIf { it.isNotBlank() }?.let { errMsg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = uColors.error.copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, uColors.error.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = errMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Home | Note Live Preview Mode Toggle Pills (matching video 0:20)
            Surface(
                shape = RoundedCornerShape(50),
                color = uColors.sandSurface,
                border = BorderStroke(0.8.dp, uColors.hairlineBorder),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("HOME" to "Home", "NOTE" to "Note").forEach { (modeKey, label) ->
                        val active = working.mode == modeKey
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { working = working.copy(mode = modeKey) }
                                .testTag("cover_mode_${modeKey.lowercase()}"),
                            shape = RoundedCornerShape(50),
                            color = if (active) uColors.primary else Color.Transparent
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else uColors.inkSecondary,
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Interactive Preview Frame (Home Card vs Full Note Banner) + Drag to Reposition
            val isHome = working.mode == "HOME"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (adjustPositionMode) {
                            Modifier.pointerInput(adjustPositionMode) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val w = size.width.coerceAtLeast(1)
                                    val h = size.height.coerceAtLeast(1)
                                    working = working.copy(
                                        offsetX = (working.offsetX + dragAmount.x / (w * 0.45f)).coerceIn(-1f, 1f),
                                        offsetY = (working.offsetY + dragAmount.y / (h * 0.45f)).coerceIn(-1f, 1f)
                                    )
                                }
                            }
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isHome) {
                    Surface(
                        modifier = Modifier.width(190.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = uColors.sandSurface,
                        border = BorderStroke(1.dp, uColors.hairlineBorder),
                        shadowElevation = 4.dp
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LunariCoverBanner(
                                coverConfig = working,
                                title = noteTitle.ifBlank { "Catatan Pribadi" },
                                subtitle = noteSubtitle,
                                height = 165.dp,
                                cornerRadius = 14.dp,
                                isHomeMode = true
                            )
                            Text(
                                text = noteTitle.ifBlank { "Pratinjau Kartu Home" },
                                style = MaterialTheme.typography.labelLarge,
                                color = uColors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                } else {
                    LunariCoverBanner(
                        coverConfig = working,
                        title = noteTitle.ifBlank { "Catatan Pribadi" },
                        subtitle = noteSubtitle,
                        height = 175.dp,
                        cornerRadius = 18.dp,
                        isHomeMode = false
                    )
                }

                if (adjustPositionMode) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "Geser sampul untuk mengatur posisi",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Actions Row: Choose Photo, Adjust Position, Remove Cover
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isImporting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cover_pick_photo_button")
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isImporting) "Memuat..." else "Foto Sampul", fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = { adjustPositionMode = !adjustPositionMode },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (adjustPositionMode) uColors.primarySoft else Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("cover_adjust_position_button")
                ) {
                    Icon(Icons.Outlined.OpenWith, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Adjust position", fontSize = 12.sp)
                }
            }

            if (adjustPositionMode || working.imagePath.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Perbesar & Posisi", style = MaterialTheme.typography.labelMedium, color = uColors.inkSecondary)
                        TextButton(onClick = {
                            working = working.copy(scale = 1f, offsetX = 0f, offsetY = 0f)
                        }) {
                            Text("Reset Posisi")
                        }
                    }
                    Slider(
                        value = working.scale,
                        onValueChange = { working = working.copy(scale = it) },
                        valueRange = 1f..2.5f
                    )
                }
            }

            // Curated Cover Templates
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("TEMPLAT SAMPUL", style = MaterialTheme.typography.labelSmall, color = uColors.inkMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LunariDocumentCodec.coverTemplates.forEach { tpl ->
                        val selected = working.templateId == tpl.id && working.imagePath.isBlank()
                        val startC = RichTextCodec.parseHexColor(tpl.startHex) ?: uColors.sandSurface
                        val endC = RichTextCodec.parseHexColor(tpl.endHex) ?: uColors.cardSurface
                        Surface(
                            modifier = Modifier
                                .width(84.dp)
                                .height(68.dp)
                                .clickable {
                                    working = working.copy(
                                        templateId = tpl.id,
                                        backgroundHex = tpl.startHex,
                                        gradientEndHex = tpl.endHex,
                                        imagePath = if (tpl.id == "none") "" else ""
                                    )
                                }
                                .testTag("cover_template_${tpl.id}"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(if (selected) 2.2.dp else 1.dp, if (selected) uColors.primary else uColors.hairlineBorder)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.linearGradient(listOf(startC, endC)))
                            ) {
                                Text(
                                    text = tpl.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tpl.id == "midnight_study") Color.White else Color(0xFF1F2733),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Solid Color Swatches
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("WARNA SOLID", style = MaterialTheme.typography.labelSmall, color = uColors.inkMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(
                        "#92B6E4" to "#B9D3F3",
                        "#A9D3BF" to "#CFE8DC",
                        "#F3D1B0" to "#FAE6D1",
                        "#E8B4BC" to "#F6D5DB",
                        "#C8B8EA" to "#E4DBF7",
                        "#232B3A" to "#3D4C66"
                    ).forEach { (c1, c2) ->
                        val color = RichTextCodec.parseHexColor(c1) ?: uColors.primary
                        val selected = working.backgroundHex.equals(c1, ignoreCase = true) && working.templateId == "solid"
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) uColors.primary else uColors.hairlineBorder,
                                    shape = CircleShape
                                )
                                .clickable {
                                    working = working.copy(
                                        templateId = "solid",
                                        backgroundHex = c1,
                                        gradientEndHex = c2,
                                        imagePath = ""
                                    )
                                }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tampilkan judul di atas sampul", style = MaterialTheme.typography.bodyMedium, color = uColors.inkPrimary)
                Switch(
                    checked = working.showTitleOnCover,
                    onCheckedChange = { working = working.copy(showTitleOnCover = it) }
                )
            }

            if (working.hasVisualCover) {
                TextButton(
                    onClick = {
                        working = CoverStyleConfig(mode = working.mode, templateId = "none", imagePath = "")
                    },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Hapus Sampul", color = uColors.error)
                }
            }
        }
    }
}

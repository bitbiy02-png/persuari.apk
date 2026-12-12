package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.NoteFolderEntity
import com.example.ui.components.BoundedAsyncImage
import com.example.ui.components.RichTextCodec
import com.example.ui.screens.universeTextFieldColors
import com.example.ui.theme.LocalUniverseColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeformMoreOptionsSheet(
    category: String,
    tags: String,
    selectedFolderId: Long?,
    noteFolders: List<NoteFolderEntity>,
    isFavorite: Boolean,
    isPinned: Boolean,
    currentPaperStyle: CanvasPaperStyle,
    hasDeleteAction: Boolean,
    onCategoryChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    onSelectFolder: (Long?) -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePin: () -> Unit,
    onSelectPaperStyle: (CanvasPaperStyle) -> Unit,
    onOpenCoverStudio: () -> Unit,
    onDeleteNote: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurface,
        contentColor = uColors.inkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pengaturan & Detail Catatan",
                    style = MaterialTheme.typography.titleLarge,
                    color = uColors.inkPrimary
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = uColors.inkMuted)
                }
            }

            // Paper Background Style Picker
            Text(
                text = "Latar Kanvas",
                style = MaterialTheme.typography.labelLarge,
                color = uColors.inkSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CanvasPaperStyle.entries.forEach { preset ->
                    val selected = currentPaperStyle == preset
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectPaperStyle(preset) }
                            .testTag("paper_style_${preset.id.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(preset.canvasHex),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) uColors.primary else uColors.hairlineBorder
                        )
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (preset.isDark) Color(0xFFF2F4F8) else Color(0xFF1E222A),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Quick status toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = isPinned,
                    onClick = onTogglePin,
                    leadingIcon = {
                        Icon(
                            if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(if (isPinned) "Disematkan" else "Sematkan") }
                )
                FilterChip(
                    selected = isFavorite,
                    onClick = onToggleFavorite,
                    leadingIcon = {
                        Icon(
                            if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(if (isFavorite) "Favorit" else "Tandai Favorit") }
                )
                AssistChip(
                    onClick = {
                        onDismiss()
                        onOpenCoverStudio()
                    },
                    leadingIcon = { Icon(Icons.Outlined.Palette, null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Sampul") }
                )
            }

            // Optional Metadata (Category & Tags)
            OutlinedTextField(
                value = category,
                onValueChange = onCategoryChange,
                label = { Text("Kategori (Opsional)") },
                placeholder = { Text("Mis. Gagasan, Kuliah, Jurnal") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("freeform_category_input"),
                colors = universeTextFieldColors()
            )

            OutlinedTextField(
                value = tags,
                onValueChange = onTagsChange,
                label = { Text("Tagar (Opsional, pisahkan koma)") },
                placeholder = { Text("desain, ide, penelitian") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("freeform_tags_input"),
                colors = universeTextFieldColors()
            )

            if (noteFolders.isNotEmpty()) {
                Text(
                    text = "Folder",
                    style = MaterialTheme.typography.labelLarge,
                    color = uColors.inkSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFolderId == null,
                        onClick = { onSelectFolder(null) },
                        label = { Text("Tanpa Folder") }
                    )
                    noteFolders.forEach { folder ->
                        FilterChip(
                            selected = selectedFolderId == folder.id,
                            onClick = { onSelectFolder(folder.id) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = RichTextCodec.parseHexColor(folder.colorHex) ?: uColors.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text(folder.name) }
                        )
                    }
                }
            }

            if (hasDeleteAction && onDeleteNote != null) {
                HorizontalDivider(color = uColors.hairlineBorder)
                OutlinedButton(
                    onClick = onDeleteNote,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = uColors.error),
                    border = BorderStroke(1.dp, uColors.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Hapus Catatan")
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeformStickerPickerSheet(
    onPickSticker: (CanvasStickerOption) -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurface,
        contentColor = uColors.inkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Sisipkan Stiker",
                style = MaterialTheme.typography.titleLarge,
                color = uColors.inkPrimary
            )
            FreeformCanvasPalette.stickerCatalog.chunked(4).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { option ->
                        val tint = RichTextCodec.parseHexColor(option.defaultTintHex) ?: uColors.primary
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onPickSticker(option)
                                    onDismiss()
                                }
                                .testTag("sticker_option_${option.key}"),
                            shape = RoundedCornerShape(14.dp),
                            color = tint.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, tint.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = option.label,
                                    tint = tint,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = uColors.inkPrimary
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun FreeformImageCropDialog(
    element: ImageElement,
    onApply: (cropLeft: Float, cropTop: Float, cropRight: Float, cropBottom: Float, caption: String) -> Unit,
    onDismiss: () -> Unit
) {
    var left by remember(element.id) { mutableFloatStateOf(element.cropLeft) }
    var top by remember(element.id) { mutableFloatStateOf(element.cropTop) }
    var right by remember(element.id) { mutableFloatStateOf(element.cropRight) }
    var bottom by remember(element.id) { mutableFloatStateOf(element.cropBottom) }
    var caption by remember(element.id) { mutableStateOf(element.caption) }

    val cropW = (right - left).coerceIn(0.15f, 1f)
    val cropH = (bottom - top).coerceIn(0.15f, 1f)
    val scaleX = 1f / cropW
    val scaleY = 1f / cropH
    val cx = (left + right) / 2f
    val cy = (top + bottom) / 2f

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Potong & Keterangan Gambar") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF161B24)
                ) {
                    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                        val file = remember(element.imagePath) { File(element.imagePath) }
                        if (file.exists() && file.length() > 0L) {
                            BoundedAsyncImage(
                                model = file,
                                contentDescription = "Pratinjau potong gambar",
                                contentScale = ContentScale.Crop,
                                maxDecodePx = 720,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        this.scaleX = scaleX
                                        this.scaleY = scaleY
                                        translationX = (0.5f - cx) * size.width * scaleX
                                        translationY = (0.5f - cy) * size.height * scaleY
                                    }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(
                        onClick = { left = 0f; top = 0f; right = 1f; bottom = 1f },
                        label = { Text("Asli") }
                    )
                    AssistChip(
                        onClick = { left = 0.1f; top = 0.1f; right = 0.9f; bottom = 0.9f },
                        label = { Text("Fokus") }
                    )
                    AssistChip(
                        onClick = { left = 0f; top = 0.18f; right = 1f; bottom = 0.82f },
                        label = { Text("Sinematik") }
                    )
                }

                Text("Batas Kiri / Kanan", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Slider(
                        value = left,
                        onValueChange = { left = it.coerceAtMost(right - 0.2f) },
                        valueRange = 0f..0.75f,
                        modifier = Modifier.weight(1f)
                    )
                    Slider(
                        value = right,
                        onValueChange = { right = it.coerceAtLeast(left + 0.2f) },
                        valueRange = 0.25f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Batas Atas / Bawah", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Slider(
                        value = top,
                        onValueChange = { top = it.coerceAtMost(bottom - 0.2f) },
                        valueRange = 0f..0.75f,
                        modifier = Modifier.weight(1f)
                    )
                    Slider(
                        value = bottom,
                        onValueChange = { bottom = it.coerceAtLeast(top + 0.2f) },
                        valueRange = 0.25f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Keterangan Gambar (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onApply(left, top, right, bottom, caption.trim()) }) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

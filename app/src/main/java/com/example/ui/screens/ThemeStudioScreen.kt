package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.EditorialTopBar
import com.example.ui.components.SafeImageProcessor
import com.example.ui.components.UniverseBackdrop
import com.example.ui.components.rememberSafeImagePicker
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private enum class ThemeStudioTab {
    GALLERY,
    EDITOR
}

private enum class ThemeColorTarget(val label: String) {
    BG_PRIMARY("Latar 1"),
    BG_SECONDARY("Latar 2"),
    PRIMARY("Primer"),
    SECONDARY("Sekunder"),
    ACCENT("Aksen"),
    CARD("Kartu"),
    TEXT("Teks"),
    BORDER("Garis")
}

private val quickColorSwatches: List<Color> = listOf(
    Color(0xFF0E4B63),
    Color(0xFF07293B),
    Color(0xFF0E1532),
    Color(0xFF241B3B),
    Color(0xFF112C3E),
    Color(0xFF11251D),
    Color(0xFFF4ECE0),
    Color(0xFFFDF9F2),
    Color(0xFF63D7F5),
    Color(0xFF8EA9FF),
    Color(0xFFD1B3FF),
    Color(0xFF7CD4A6),
    Color(0xFFB05336),
    Color(0xFFF4CE7D),
    Color(0xFFF2FBFF),
    Color(0xFF241E1A),
    Color(0xFFB8CFF0),
    Color(0xFF3A6EA5),
    Color(0xFFE5A4BF),
    Color(0xFFAD416E)
)

@Composable
fun ThemeStudioScreen(
    themeStudioState: ThemeStudioState,
    onApplyTheme: (String) -> Unit,
    onSetDefaultTheme: (String) -> Unit,
    onSetReduceMotion: (Boolean) -> Unit,
    onSaveCustomTheme: (UniverseThemeDefinition, Boolean) -> Unit,
    onRenameCustomTheme: (String, String) -> Unit,
    onDuplicateTheme: (UniverseThemeDefinition) -> Unit,
    onDeleteCustomTheme: (String) -> Unit,
    onResetThemes: () -> Unit,
    onCopyCustomImage: suspend (Uri) -> String?,
    onBack: () -> Unit,
    onCopyCustomImageResult: (suspend (Uri) -> Result<String>)? = null
) {
    var activeTab by remember { mutableStateOf(ThemeStudioTab.GALLERY) }
    var editingTheme by remember {
        mutableStateOf(ThemeStudioStore.createNewCustomTheme(themeStudioState.activeTheme))
    }
    var previewModalTheme by remember { mutableStateOf<UniverseThemeDefinition?>(null) }
    var renameTarget by remember { mutableStateOf<UniverseThemeDefinition?>(null) }
    var deleteTarget by remember { mutableStateOf<UniverseThemeDefinition?>(null) }

    BackHandler {
        if (activeTab == ThemeStudioTab.EDITOR) {
            activeTab = ThemeStudioTab.GALLERY
        } else {
            onBack()
        }
    }

    val uColors = LocalUniverseColors.current

    if (previewModalTheme != null) {
        val target = previewModalTheme!!
        ThemePreviewModal(
            theme = target,
            isActive = target.id == themeStudioState.activeThemeId,
            isDefault = target.id == themeStudioState.defaultThemeId,
            onApply = {
                onApplyTheme(target.id)
                previewModalTheme = null
            },
            onSetDefault = {
                onSetDefaultTheme(target.id)
                previewModalTheme = null
            },
            onCustomizeCopy = {
                editingTheme = if (target.isBuiltIn) {
                    ThemeStudioStore.duplicateTheme(target, "${target.name} Kustom")
                } else {
                    target
                }
                previewModalTheme = null
                activeTab = ThemeStudioTab.EDITOR
            },
            onDismiss = { previewModalTheme = null }
        )
    }

    if (renameTarget != null) {
        val target = renameTarget!!
        var nameInput by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = uColors.cardSurfaceSolid,
            titleContentColor = uColors.inkPrimary,
            textContentColor = uColors.inkSecondary,
            title = { Text("Ubah Nama Tema") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nama Tema") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_theme_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameCustomTheme(target.id, nameInput)
                        renameTarget = null
                    },
                    modifier = Modifier.testTag("confirm_rename_theme_button")
                ) {
                    Text("Simpan", color = uColors.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Batal", color = uColors.inkMuted)
                }
            }
        )
    }

    if (deleteTarget != null) {
        val target = deleteTarget!!
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = uColors.cardSurfaceSolid,
            titleContentColor = uColors.inkPrimary,
            textContentColor = uColors.inkSecondary,
            title = { Text("Hapus Tema Kustom?") },
            text = { Text("Tema “${target.name}” akan dihapus secara permanen.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCustomTheme(target.id)
                        deleteTarget = null
                    },
                    modifier = Modifier.testTag("confirm_delete_theme_button")
                ) {
                    Text("Hapus", color = uColors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Batal", color = uColors.inkMuted)
                }
            }
        )
    }

    UniverseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("theme_studio_screen")
        ) {
            EditorialTopBar(
                title = "Theme Studio",
                subtitle = "Galeri & Mesin Tema Persuari",
                onBack = {
                    if (activeTab == ThemeStudioTab.EDITOR) {
                        activeTab = ThemeStudioTab.GALLERY
                    } else {
                        onBack()
                    }
                },
                actions = {
                    TextButton(
                        onClick = onResetThemes,
                        modifier = Modifier.testTag("theme_studio_reset_button")
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelLarge,
                            color = uColors.primary
                        )
                    }
                }
            )

            // Studio Tabs (Galeri Tema / Editor Tema)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioTabPill(
                    label = "Galeri Tema",
                    icon = Icons.Outlined.Palette,
                    selected = activeTab == ThemeStudioTab.GALLERY,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_tab_gallery"),
                    onClick = { activeTab = ThemeStudioTab.GALLERY }
                )
                StudioTabPill(
                    label = "Editor Tema",
                    icon = Icons.Outlined.Tune,
                    selected = activeTab == ThemeStudioTab.EDITOR,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_tab_editor"),
                    onClick = { activeTab = ThemeStudioTab.EDITOR }
                )
            }

            if (activeTab == ThemeStudioTab.GALLERY) {
                ThemeGalleryContent(
                    themeStudioState = themeStudioState,
                    onApplyTheme = onApplyTheme,
                    onSetDefaultTheme = onSetDefaultTheme,
                    onSetReduceMotion = onSetReduceMotion,
                    onPreviewTheme = { previewModalTheme = it },
                    onCreateCustom = {
                        editingTheme = ThemeStudioStore.createNewCustomTheme(themeStudioState.activeTheme)
                        activeTab = ThemeStudioTab.EDITOR
                    },
                    onEditCustom = {
                        editingTheme = if (it.isBuiltIn) {
                            ThemeStudioStore.duplicateTheme(it, "${it.name} Kustom")
                        } else {
                            it
                        }
                        activeTab = ThemeStudioTab.EDITOR
                    },
                    onRenameCustom = { renameTarget = it },
                    onDuplicateTheme = onDuplicateTheme,
                    onDeleteCustom = { deleteTarget = it },
                    modifier = Modifier.weight(1f)
                )
            } else {
                CustomThemeEditorContent(
                    initialTheme = editingTheme,
                    onCopyCustomImage = onCopyCustomImage,
                    onCopyCustomImageResult = onCopyCustomImageResult,
                    onSaveTheme = { saved, activate ->
                        onSaveCustomTheme(saved, activate)
                        activeTab = ThemeStudioTab.GALLERY
                    },
                    onCancel = { activeTab = ThemeStudioTab.GALLERY },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StudioTabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) uColors.primary else uColors.cardSurface,
        border = BorderStroke(1.dp, if (selected) uColors.primary else uColors.hairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else uColors.inkPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else uColors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemeGalleryContent(
    themeStudioState: ThemeStudioState,
    onApplyTheme: (String) -> Unit,
    onSetDefaultTheme: (String) -> Unit,
    onSetReduceMotion: (Boolean) -> Unit,
    onPreviewTheme: (UniverseThemeDefinition) -> Unit,
    onCreateCustom: () -> Unit,
    onEditCustom: (UniverseThemeDefinition) -> Unit,
    onRenameCustom: (UniverseThemeDefinition) -> Unit,
    onDuplicateTheme: (UniverseThemeDefinition) -> Unit,
    onDeleteCustom: (UniverseThemeDefinition) -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val customThemes = themeStudioState.customThemes
    val builtInThemes = DefaultThemes.builtIns

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("theme_gallery_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick CTA + Reduce Motion Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onCreateCustom,
                    shape = RoundedCornerShape(uColors.cardCorner),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = uColors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("create_custom_theme_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Buat Tema Kustom Baru",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(uColors.cardCorner),
                    color = uColors.cardSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSetReduceMotion(!themeStudioState.reduceMotion) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Speed,
                            contentDescription = "Kurangi Animasi",
                            tint = uColors.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kurangi Animasi (Mode Ringan)",
                                style = MaterialTheme.typography.titleMedium,
                                color = uColors.inkPrimary
                            )
                            Text(
                                text = "Menonaktifkan gerak dekoratif di akuarium & efek transisi",
                                style = MaterialTheme.typography.bodySmall,
                                color = uColors.inkSecondary
                            )
                        }
                        Switch(
                            checked = themeStudioState.reduceMotion,
                            onCheckedChange = onSetReduceMotion,
                            modifier = Modifier.testTag("theme_reduce_motion_switch")
                        )
                    }
                }
            }
        }

        if (customThemes.isNotEmpty()) {
            item {
                Text(
                    text = "TEMA KUSTOM KAMU (${customThemes.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = uColors.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(customThemes, key = { it.id }) { theme ->
                ThemeStudioCard(
                    theme = theme,
                    isActive = theme.id == themeStudioState.activeThemeId,
                    isDefault = theme.id == themeStudioState.defaultThemeId,
                    onPreview = { onPreviewTheme(theme) },
                    onApply = { onApplyTheme(theme.id) },
                    onSetDefault = { onSetDefaultTheme(theme.id) },
                    onEdit = { onEditCustom(theme) },
                    onRename = { onRenameCustom(theme) },
                    onDuplicate = { onDuplicateTheme(theme) },
                    onDelete = { onDeleteCustom(theme) }
                )
            }
        }

        item {
            Text(
                text = "KOLEKSI TEMA BAWAAN (${builtInThemes.size})",
                style = MaterialTheme.typography.titleSmall,
                color = uColors.inkSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(builtInThemes, key = { it.id }) { theme ->
            ThemeStudioCard(
                theme = theme,
                isActive = theme.id == themeStudioState.activeThemeId,
                isDefault = theme.id == themeStudioState.defaultThemeId,
                onPreview = { onPreviewTheme(theme) },
                onApply = { onApplyTheme(theme.id) },
                onSetDefault = { onSetDefaultTheme(theme.id) },
                onEdit = { onEditCustom(theme) },
                onRename = {},
                onDuplicate = { onDuplicateTheme(theme) },
                onDelete = {}
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ThemeStudioCard(
    theme: UniverseThemeDefinition,
    isActive: Boolean,
    isDefault: Boolean,
    onPreview: () -> Unit,
    onApply: () -> Unit,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val previewTokens = remember(theme) { buildUniverseColorTokensFromTheme(theme) }
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("theme_card_${theme.id}"),
        shape = RoundedCornerShape(uColors.cardCorner),
        color = uColors.cardSurface,
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) uColors.primary else uColors.hairlineBorder
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Live Mini Stage Preview inside Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(topStart = uColors.cardCorner, topEnd = uColors.cardCorner))
                    .clickable(onClick = onPreview)
            ) {
                ThemeAtmosphereBackdrop(
                    theme = theme,
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Mini status badges top-right
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isDefault) {
                            MiniThemeChip(
                                label = "Default",
                                bg = previewTokens.cardSurface,
                                content = previewTokens.inkPrimary
                            )
                        }
                        if (isActive) {
                            MiniThemeChip(
                                label = "Aktif",
                                bg = previewTokens.primary,
                                content = if (theme.isDark) Color(0xFF062330) else Color.White
                            )
                        }
                    }

                    // Mini Sample UI Card inside Backdrop
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                            .fillMaxWidth(0.76f),
                        shape = RoundedCornerShape((theme.cornerRadiusDp * 0.65f).dp),
                        color = previewTokens.cardSurface,
                        border = BorderStroke(1.dp, previewTokens.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(previewTokens.primary)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = theme.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = theme.fontFamily.displayFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = previewTokens.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${theme.fontFamily.label} • ${theme.cardStyle.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = previewTokens.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Metadata & Action Row
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = theme.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = uColors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = theme.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = uColors.inkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("more_theme_${theme.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "Opsi tema ${theme.name}",
                                tint = uColors.inkSecondary
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Jadikan Tema Default") },
                                leadingIcon = { Icon(Icons.Outlined.StarOutline, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onSetDefault()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Duplikasi Tema") },
                                leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onDuplicate()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (theme.isBuiltIn) "Sesuaikan Salinan" else "Sunting Tema") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                }
                            )
                            if (!theme.isBuiltIn) {
                                DropdownMenuItem(
                                    text = { Text("Ubah Nama") },
                                    leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onRename()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Hapus Tema", color = uColors.error) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = uColors.error)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }

                // Palette Swatches Strip + Preview & Apply Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(
                            theme.backgroundColor,
                            theme.cardSurfaceColor,
                            theme.primaryColor,
                            theme.secondaryColor,
                            theme.accentColor
                        ).forEach { color ->
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(1.dp, uColors.hairlineBorder, CircleShape)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onPreview,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, uColors.hairlineBorder),
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .testTag("preview_theme_${theme.id}")
                        ) {
                            Text("Pratinjau", color = uColors.inkPrimary)
                        }
                        Button(
                            onClick = onApply,
                            enabled = !isActive,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = uColors.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = uColors.primarySoft,
                                disabledContentColor = uColors.primary
                            ),
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .testTag("apply_theme_${theme.id}")
                        ) {
                            Text(if (isActive) "Terpasang" else "Terapkan")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniThemeChip(
    label: String,
    bg: Color,
    content: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = content,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ThemePreviewModal(
    theme: UniverseThemeDefinition,
    isActive: Boolean,
    isDefault: Boolean,
    onApply: () -> Unit,
    onSetDefault: () -> Unit,
    onCustomizeCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    val previewState = remember(theme) {
        ThemeStudioState(
            activeThemeId = theme.id,
            defaultThemeId = theme.id,
            customThemes = if (theme.isBuiltIn) emptyList() else listOf(theme)
        )
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        MyLittleUniverseTheme(themeStudioState = previewState) {
            val pColors = LocalUniverseColors.current
            ThemeAtmosphereBackdrop(theme = theme) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "PRATINJAU LANGSUNG",
                                style = MaterialTheme.typography.labelSmall,
                                color = pColors.primary
                            )
                            Text(
                                text = theme.name,
                                style = MaterialTheme.typography.displayMedium,
                                color = pColors.inkPrimary
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Tutup pratinjau",
                                tint = pColors.inkPrimary
                            )
                        }
                    }

                    // Sample Mock Home & Journal Cards inside Preview
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Surface(
                            shape = RoundedCornerShape(pColors.cardCorner),
                            color = pColors.cardSurface,
                            border = BorderStroke(1.dp, pColors.hairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = pColors.primarySoft
                                ) {
                                    Text(
                                        text = "Sorotan Semesta",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = pColors.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = "Catatan Malam di PERSUARI",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = pColors.inkPrimary
                                )
                                Text(
                                    text = "“Menata ide, kenangan, dan fokus belajar dalam suasana yang nyaman dilihat.”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = pColors.inkSecondary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {},
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = pColors.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    ) {
                                        Text("Baca Jurnal")
                                    }
                                    OutlinedButton(
                                        onClick = {},
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, pColors.hairlineBorder)
                                    ) {
                                        Text("Galeri 3D", color = pColors.inkPrimary)
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(pColors.cardCorner),
                            color = pColors.sandSurface,
                            border = BorderStroke(1.dp, pColors.hairlineBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Font: ${theme.fontFamily.label} • Gaya: ${theme.cardStyle.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = pColors.inkPrimary
                                )
                                Text(
                                    text = "${theme.cornerRadiusDp.roundToInt()}dp",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = pColors.tertiary
                                )
                            }
                        }
                    }

                    // Bottom Action Bar inside Preview
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSetDefault,
                                enabled = !isDefault,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, pColors.hairlineBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = if (isDefault) "Sudah Default" else "Jadikan Default",
                                    color = pColors.inkPrimary
                                )
                            }
                            Button(
                                onClick = onApply,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = pColors.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(if (isActive) "Tema Aktif" else "Terapkan Tema")
                            }
                        }
                        TextButton(
                            onClick = onCustomizeCopy,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                text = "Sesuaikan di Editor Tema",
                                color = pColors.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomThemeEditorContent(
    initialTheme: UniverseThemeDefinition,
    onCopyCustomImage: suspend (Uri) -> String?,
    onSaveTheme: (UniverseThemeDefinition, Boolean) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onCopyCustomImageResult: (suspend (Uri) -> Result<String>)? = null
) {
    val context = LocalContext.current
    var draft by remember(initialTheme.id) { mutableStateOf(initialTheme) }
    var selectedTarget by remember { mutableStateOf(ThemeColorTarget.BG_PRIMARY) }
    var isImportingImage by remember { mutableStateOf(false) }
    var imageImportError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val uColors = LocalUniverseColors.current
    val previewTokens = remember(draft) { buildUniverseColorTokensFromTheme(draft) }

    val safeImagePicker = rememberSafeImagePicker(
        onImagePicked = { uri ->
            scope.launch {
                isImportingImage = true
                imageImportError = null
                val result: Result<String> = if (onCopyCustomImageResult != null) {
                    onCopyCustomImageResult(uri)
                } else {
                    val customPath = runCatching { onCopyCustomImage(uri) }.getOrNull()
                    if (!customPath.isNullOrBlank() && File(customPath).let { it.exists() && it.length() > 0L }) {
                        Result.success(customPath)
                    } else {
                        withContext(Dispatchers.IO) {
                            val dir = File(context.filesDir, "theme_backgrounds").apply {
                                if (!exists()) mkdirs()
                            }
                            SafeImageProcessor.downsampleAndCompressUri(
                                context = context,
                                sourceUri = uri,
                                destinationFile = File(dir, "theme_bg_${System.currentTimeMillis()}.jpg"),
                                maxDimensionPx = 1280,
                                jpegQuality = 84,
                                preferRgb565 = true
                            ).map { it.absolutePath }
                        }
                    }
                }
                result.onSuccess { copiedPath ->
                    draft = draft.copy(
                        backgroundMode = ThemeBackgroundMode.CUSTOM_IMAGE,
                        customImagePath = copiedPath
                    )
                }.onFailure { err ->
                    imageImportError = SafeImageProcessor.describeError(err)
                }
                isImportingImage = false
            }
        },
        onError = { errMsg ->
            imageImportError = errMsg
        }
    )

    val targetColor: Color = when (selectedTarget) {
        ThemeColorTarget.BG_PRIMARY -> draft.backgroundColor
        ThemeColorTarget.BG_SECONDARY -> draft.backgroundSecondaryColor
        ThemeColorTarget.PRIMARY -> draft.primaryColor
        ThemeColorTarget.SECONDARY -> draft.secondaryColor
        ThemeColorTarget.ACCENT -> draft.accentColor
        ThemeColorTarget.CARD -> draft.cardSurfaceColor
        ThemeColorTarget.TEXT -> draft.textPrimaryColor
        ThemeColorTarget.BORDER -> draft.borderColor
    }

    fun updateTargetColor(newColor: Color) {
        val argb = newColor.toArgb().toLong() and 0xFFFFFFFFL
        draft = when (selectedTarget) {
            ThemeColorTarget.BG_PRIMARY -> draft.copy(backgroundHex = argb)
            ThemeColorTarget.BG_SECONDARY -> draft.copy(backgroundSecondaryHex = argb)
            ThemeColorTarget.PRIMARY -> draft.copy(primaryHex = argb)
            ThemeColorTarget.SECONDARY -> draft.copy(secondaryHex = argb)
            ThemeColorTarget.ACCENT -> draft.copy(accentHex = argb)
            ThemeColorTarget.CARD -> draft.copy(cardSurfaceHex = argb)
            ThemeColorTarget.TEXT -> draft.copy(textPrimaryHex = argb)
            ThemeColorTarget.BORDER -> draft.copy(borderHex = argb)
        }
    }

    // Derive HSV for visual sliders from selected targetColor
    val hsv = remember(targetColor) {
        val arr = FloatArray(3)
        android.graphics.Color.colorToHSV(targetColor.toArgb(), arr)
        Triple(arr[0], arr[1], arr[2])
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Live Mini Preview Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(draft.cornerRadiusDp.dp))
                .border(1.dp, previewTokens.hairlineBorder, RoundedCornerShape(draft.cornerRadiusDp.dp))
        ) {
            ThemeAtmosphereBackdrop(theme = draft) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(draft.cornerRadiusDp.dp),
                    color = previewTokens.cardSurface,
                    border = BorderStroke(1.dp, previewTokens.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = draft.name.ifBlank { "Tema Kustom" },
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = draft.fontFamily.displayFamily,
                                fontSize = (18f * draft.fontScale).sp
                            ),
                            color = previewTokens.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Pratinjau langsung tipografi, panel & warna aksen",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = draft.fontFamily.bodyFamily,
                                fontSize = (12f * draft.fontScale).sp
                            ),
                            color = previewTokens.inkSecondary
                        )
                    }
                }
            }
        }

        // Theme Name & Dark/Light Mode Switch
        OutlinedTextField(
            value = draft.name,
            onValueChange = { draft = draft.copy(name = it) },
            label = { Text("Nama Tema Kustom") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_theme_name_input")
        )

        Surface(
            shape = RoundedCornerShape(uColors.cardCorner),
            color = uColors.cardSurface,
            border = BorderStroke(1.dp, uColors.hairlineBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { draft = draft.copy(isDark = !draft.isDark) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (draft.isDark) "Basis Mode Gelap" else "Basis Mode Terang",
                        style = MaterialTheme.typography.titleMedium,
                        color = uColors.inkPrimary
                    )
                    Text(
                        text = "Menyesuaikan kontras teks & bar sistem",
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.inkSecondary
                    )
                }
                Switch(
                    checked = draft.isDark,
                    onCheckedChange = { draft = draft.copy(isDark = it) },
                    modifier = Modifier.testTag("custom_theme_dark_switch")
                )
            }
        }

        // Visual Color Picker Section
        Text(
            text = "PALET WARNA VISUAL",
            style = MaterialTheme.typography.titleSmall,
            color = uColors.primary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeColorTarget.entries.forEach { target ->
                val isSelected = selectedTarget == target
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedTarget = target },
                    label = { Text(target.label) },
                    modifier = Modifier.testTag("color_target_${target.name.lowercase()}")
                )
            }
        }

        // Curated Swatch Circles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            quickColorSwatches.forEach { swatch ->
                val isSelected = swatch.toArgb() == targetColor.toArgb()
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) uColors.primary else uColors.hairlineBorder,
                            shape = CircleShape
                        )
                        .clickable { updateTargetColor(swatch) }
                )
            }
        }

        // Visual Hue / Saturation / Brightness Sliders
        Surface(
            shape = RoundedCornerShape(uColors.cardCorner),
            color = uColors.cardSurface,
            border = BorderStroke(1.dp, uColors.hairlineBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Spektrum ${selectedTarget.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = uColors.inkPrimary
                    )
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(targetColor)
                            .border(1.5.dp, uColors.inkPrimary, CircleShape)
                    )
                }
                Text("Rona Warna", style = MaterialTheme.typography.labelSmall, color = uColors.inkSecondary)
                Slider(
                    value = hsv.first,
                    onValueChange = { nextHue ->
                        updateTargetColor(Color.hsv(nextHue, hsv.second.coerceAtLeast(0.15f), hsv.third.coerceAtLeast(0.18f)))
                    },
                    valueRange = 0f..360f
                )
                Text("Saturasi", style = MaterialTheme.typography.labelSmall, color = uColors.inkSecondary)
                Slider(
                    value = hsv.second,
                    onValueChange = { nextSat ->
                        updateTargetColor(Color.hsv(hsv.first, nextSat, hsv.third))
                    },
                    valueRange = 0f..1f
                )
                Text("Kecerahan", style = MaterialTheme.typography.labelSmall, color = uColors.inkSecondary)
                Slider(
                    value = hsv.third,
                    onValueChange = { nextVal ->
                        updateTargetColor(Color.hsv(hsv.first, hsv.second, nextVal))
                    },
                    valueRange = 0.05f..1f
                )
            }
        }

        // Background Mode & Illustration / Custom Image
        Text(
            text = "LATAR BELAKANG",
            style = MaterialTheme.typography.titleSmall,
            color = uColors.primary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeBackgroundMode.entries.forEach { mode ->
                FilterChip(
                    selected = draft.backgroundMode == mode,
                    onClick = { draft = draft.copy(backgroundMode = mode) },
                    label = { Text(mode.label) }
                )
            }
        }

        if (draft.backgroundMode == ThemeBackgroundMode.PRESET_ILLUSTRATION) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeIllustrationId.entries.forEach { ill ->
                    val label = when (ill) {
                        ThemeIllustrationId.AQUA_UNDERWATER -> "Bawah Laut"
                        ThemeIllustrationId.MIDNIGHT_GALAXY -> "Galaksi"
                        ThemeIllustrationId.VINTAGE_PAPER -> "Kertas Garis"
                        ThemeIllustrationId.LAVENDER_MIST -> "Senja Lavender"
                        ThemeIllustrationId.OCEAN_GLASS -> "Ombak Kaca"
                        ThemeIllustrationId.FOREST_CANOPY -> "Hutan Pinus"
                        ThemeIllustrationId.CLOUD_BLUE -> "Cloud Blue"
                        ThemeIllustrationId.BLUSH_PINK -> "Blush Pink"
                        ThemeIllustrationId.CLOUD_PINK_BLUE -> "Cloud Pink & Blue"
                        ThemeIllustrationId.CLOUD_YELLOW_BLUE -> "Yellow Cloud Blue"
                    }
                    FilterChip(
                        selected = draft.presetIllustration == ill,
                        onClick = { draft = draft.copy(presetIllustration = ill) },
                        label = { Text(label) }
                    )
                }
            }
        } else if (draft.backgroundMode == ThemeBackgroundMode.CUSTOM_IMAGE) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!imageImportError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = uColors.error.copy(alpha = 0.14f),
                        border = BorderStroke(0.9.dp, uColors.error.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = imageImportError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = uColors.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { safeImagePicker.launchGallery() },
                        enabled = !isImportingImage,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                isImportingImage -> "Memproses..."
                                draft.customImagePath.isBlank() -> "Pilih dari Galeri"
                                else -> "Ganti Gambar Latar"
                            }
                        )
                    }
                    OutlinedButton(
                        onClick = { safeImagePicker.launchFiles() },
                        enabled = !isImportingImage,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Berkas")
                    }
                }
            }
        }

        // Typography & Font Scale
        Text(
            text = "TIPOGRAFI & UKURAN HURUF",
            style = MaterialTheme.typography.titleSmall,
            color = uColors.primary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeFontFamily.entries.forEach { font ->
                FilterChip(
                    selected = draft.fontFamily == font,
                    onClick = { draft = draft.copy(fontFamily = font) },
                    label = {
                        Text(
                            text = font.label,
                            fontFamily = font.displayFamily
                        )
                    }
                )
            }
        }
        SliderRowCard(
            title = "Skala Ukuran Huruf",
            valueLabel = "${(draft.fontScale * 100).roundToInt()}%",
            value = draft.fontScale,
            range = 0.85f..1.25f,
            onValueChange = { draft = draft.copy(fontScale = it) }
        )

        // Card Style & Geometry
        Text(
            text = "GAYA KARTU & PANEL",
            style = MaterialTheme.typography.titleSmall,
            color = uColors.primary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeCardStyle.entries.forEach { style ->
                FilterChip(
                    selected = draft.cardStyle == style,
                    onClick = { draft = draft.copy(cardStyle = style) },
                    label = { Text(style.label) }
                )
            }
        }

        SliderRowCard(
            title = "Radius Sudut Kartu",
            valueLabel = "${draft.cornerRadiusDp.roundToInt()} dp",
            value = draft.cornerRadiusDp,
            range = 8f..30f,
            onValueChange = { draft = draft.copy(cornerRadiusDp = it) }
        )
        SliderRowCard(
            title = "Transparansi Panel",
            valueLabel = "${(draft.panelTransparency * 100).roundToInt()}%",
            value = draft.panelTransparency,
            range = 0.22f..0.96f,
            onValueChange = { draft = draft.copy(panelTransparency = it) }
        )
        SliderRowCard(
            title = "Intensitas Bayangan",
            valueLabel = "${(draft.shadowIntensity * 100).roundToInt()}%",
            value = draft.shadowIntensity,
            range = 0f..0.8f,
            onValueChange = { draft = draft.copy(shadowIntensity = it) }
        )

        // Bottom Save & Cancel Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, uColors.hairlineBorder),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
            ) {
                Text("Batal", color = uColors.inkPrimary)
            }
            Button(
                onClick = { onSaveTheme(draft, true) },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = uColors.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 50.dp)
                    .testTag("save_custom_theme_button")
            ) {
                Text("Simpan & Terapkan")
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SliderRowCard(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        shape = RoundedCornerShape(uColors.cardCorner),
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, uColors.hairlineBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = uColors.inkPrimary)
                Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = uColors.primary)
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = range
            )
        }
    }
}

package com.example.ui.canvas

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.RichTextCodec
import com.example.ui.theme.PlayfairDisplayFamily
import kotlin.math.roundToInt

private val GlassCapsuleBg = Color(0xFF171D27).copy(alpha = 0.88f)
private val GlassCapsuleBorder = Color.White.copy(alpha = 0.14f)
private val GlassAccent = Color(0xFF60A5FA)
private val GlassInk = Color(0xFFF3F6FB)
private val GlassMutedInk = Color(0xFF94A3B8)

@Composable
fun FreeformTopBar(
    title: String,
    onTitleChange: (String) -> Unit,
    autosaveLabel: String,
    canUndo: Boolean,
    canRedo: Boolean,
    zoom: Float,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onResetZoom: () -> Unit,
    onFitToScreen: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showZoomMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        color = GlassCapsuleBg,
        border = BorderStroke(1.dp, GlassCapsuleBorder),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("freeform_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali",
                    tint = GlassInk,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                BasicTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = GlassInk,
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    ),
                    cursorBrush = SolidColor(GlassAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("freeform_title_input"),
                    decorationBox = { inner ->
                        if (title.isEmpty()) {
                            Text(
                                text = "Catatan Tanpa Judul",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    color = GlassMutedInk
                                ),
                                maxLines = 1
                            )
                        }
                        inner()
                    }
                )
                if (autosaveLabel.isNotBlank()) {
                    Text(
                        text = autosaveLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = GlassMutedInk,
                        maxLines = 1,
                        modifier = Modifier.testTag("freeform_autosave_status")
                    )
                }
            }

            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("freeform_undo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Undo,
                    contentDescription = "Urungkan",
                    tint = if (canUndo) GlassInk else GlassMutedInk.copy(alpha = 0.35f),
                    modifier = Modifier.size(19.dp)
                )
            }

            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("freeform_redo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Redo,
                    contentDescription = "Ulangi",
                    tint = if (canRedo) GlassInk else GlassMutedInk.copy(alpha = 0.35f),
                    modifier = Modifier.size(19.dp)
                )
            }

            Box {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { showZoomMenu = true }
                        .testTag("freeform_zoom_badge"),
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(0.8.dp, GlassCapsuleBorder)
                ) {
                    Text(
                        text = "${(zoom * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = GlassInk,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                DropdownMenu(
                    expanded = showZoomMenu,
                    onDismissRequest = { showZoomMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Reset 100%") },
                        leadingIcon = { Icon(Icons.Outlined.CenterFocusStrong, null) },
                        onClick = {
                            showZoomMenu = false
                            onResetZoom()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Pas ke Layar") },
                        leadingIcon = { Icon(Icons.Outlined.FitScreen, null) },
                        onClick = {
                            showZoomMenu = false
                            onFitToScreen()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Perbesar (+25%)") },
                        leadingIcon = { Icon(Icons.Outlined.ZoomIn, null) },
                        onClick = {
                            showZoomMenu = false
                            onZoomIn()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Perkecil (-25%)") },
                        leadingIcon = { Icon(Icons.Outlined.ZoomOut, null) },
                        onClick = {
                            showZoomMenu = false
                            onZoomOut()
                        }
                    )
                }
            }

            IconButton(
                onClick = onOpenMoreMenu,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("freeform_more_menu_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreHoriz,
                    contentDescription = "Menu lainnya",
                    tint = GlassInk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun FreeformLeftGlassRail(
    activeTool: CanvasToolMode,
    activeInkHex: String,
    onSelectTool: (CanvasToolMode) -> Unit,
    onPickInkColor: (String) -> Unit,
    onInsertImage: () -> Unit,
    onInsertNoteCard: () -> Unit,
    onInsertSticker: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.width(48.dp),
        shape = RoundedCornerShape(26.dp),
        color = GlassCapsuleBg,
        border = BorderStroke(1.dp, GlassCapsuleBorder),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            RailToolButton(
                icon = Icons.Outlined.NearMe,
                label = "Pilih & Geser",
                selected = activeTool == CanvasToolMode.SELECT,
                testTag = "tool_select",
                onClick = { onSelectTool(CanvasToolMode.SELECT) }
            )
            RailToolButton(
                icon = Icons.Outlined.Gesture,
                label = "Lasso Seleksi",
                selected = activeTool == CanvasToolMode.LASSO,
                testTag = "tool_lasso",
                onClick = { onSelectTool(CanvasToolMode.LASSO) }
            )
            RailToolButton(
                icon = Icons.Outlined.TextFields,
                label = "Teks",
                selected = activeTool == CanvasToolMode.TEXT,
                testTag = "tool_text",
                onClick = { onSelectTool(CanvasToolMode.TEXT) }
            )
            RailToolButton(
                icon = Icons.Outlined.Edit,
                label = "Pena",
                selected = activeTool == CanvasToolMode.PEN,
                testTag = "tool_pen",
                onClick = { onSelectTool(CanvasToolMode.PEN) }
            )
            RailToolButton(
                icon = Icons.Outlined.BorderColor,
                label = "Stabilo",
                selected = activeTool == CanvasToolMode.HIGHLIGHTER,
                testTag = "tool_highlighter",
                onClick = { onSelectTool(CanvasToolMode.HIGHLIGHTER) }
            )
            RailToolButton(
                icon = Icons.Outlined.AutoFixNormal,
                label = "Penghapus",
                selected = activeTool == CanvasToolMode.ERASER,
                testTag = "tool_eraser",
                onClick = { onSelectTool(CanvasToolMode.ERASER) }
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                thickness = 0.8.dp,
                color = GlassCapsuleBorder
            )

            RailToolButton(
                icon = Icons.Outlined.AddPhotoAlternate,
                label = "Sisip Gambar",
                selected = false,
                testTag = "tool_insert_image",
                onClick = onInsertImage
            )
            RailToolButton(
                icon = Icons.Outlined.StickyNote2,
                label = "Kartu Catatan",
                selected = false,
                testTag = "tool_insert_notecard",
                onClick = onInsertNoteCard
            )
            RailToolButton(
                icon = Icons.Outlined.AutoAwesome,
                label = "Stiker",
                selected = false,
                testTag = "tool_insert_sticker",
                onClick = onInsertSticker
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                thickness = 0.8.dp,
                color = GlassCapsuleBorder
            )

            // Quick pen/ink nib swatches matching screenshot's tactile color markers
            listOf("#F2F4F8", "#EF4444", "#3B82F6", "#F59E0B").forEach { hex ->
                val c = RichTextCodec.parseHexColor(hex) ?: Color.White
                val isSelected = activeInkHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) GlassAccent else Color.White.copy(alpha = 0.3f),
                            shape = CircleShape
                        )
                        .clickable { onPickInkColor(hex) }
                )
            }
        }
    }
}

@Composable
private fun RailToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = CircleShape,
        color = if (selected) GlassAccent.copy(alpha = 0.24f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, GlassAccent.copy(alpha = 0.65f)) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) GlassAccent else GlassInk.copy(alpha = 0.86f),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
fun FreeformContextualToolbar(
    controller: FreeformCanvasController,
    onAddTextCenter: () -> Unit,
    onAddImage: () -> Unit,
    onReplaceSelectedImage: () -> Unit,
    onOpenImageCrop: (ImageElement) -> Unit,
    onAddNoteCard: () -> Unit,
    onOpenStickerPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = controller.selectedElement
    val contextKey = when {
        selected != null -> "sel_${selected::class.simpleName}_${selected.id}"
        controller.activeTool in setOf(CanvasToolMode.PEN, CanvasToolMode.HIGHLIGHTER, CanvasToolMode.ERASER) ->
            "draw_${controller.activeTool.id}"
        else -> "idle"
    }

    Surface(
        modifier = modifier
            .padding(horizontal = 12.dp)
            .navigationBarsPadding()
            .imePadding()
            .testTag("freeform_contextual_toolbar"),
        shape = RoundedCornerShape(28.dp),
        color = GlassCapsuleBg,
        border = BorderStroke(1.dp, GlassCapsuleBorder),
        shadowElevation = 10.dp
    ) {
        AnimatedContent(
            targetState = contextKey,
            label = "contextual_toolbar_transition"
        ) { _ ->
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when (val el = controller.selectedElement) {
                    is TextElement -> TextContextControls(
                        element = el,
                        isEditing = controller.editingElementId == el.id,
                        onToggleEdit = {
                            controller.selectElement(
                                el.id,
                                startEditingIfText = controller.editingElementId != el.id
                            )
                        },
                        onUpdate = { updated ->
                            controller.updateElement(el.id, recordHistory = true) { updated }
                        },
                        onDuplicate = { controller.duplicateElement(el.id) },
                        onBringFront = { controller.bringToFront(el.id) },
                        onSendBack = { controller.sendToBack(el.id) },
                        onDelete = { controller.deleteElement(el.id) }
                    )

                    is ImageElement -> ImageContextControls(
                        onReplace = onReplaceSelectedImage,
                        onCrop = { onOpenImageCrop(el) },
                        onDuplicate = { controller.duplicateElement(el.id) },
                        onBringFront = { controller.bringToFront(el.id) },
                        onSendBack = { controller.sendToBack(el.id) },
                        onDelete = { controller.deleteElement(el.id) }
                    )

                    is NoteCardElement -> NoteCardContextControls(
                        element = el,
                        isEditing = controller.editingElementId == el.id,
                        onToggleEdit = {
                            controller.selectElement(
                                el.id,
                                startEditingIfText = controller.editingElementId != el.id
                            )
                        },
                        onApplyTheme = { theme ->
                            controller.updateElement(el.id, recordHistory = true) {
                                el.copy(cardColorHex = theme.cardHex, accentColorHex = theme.accentHex)
                            }
                        },
                        onDuplicate = { controller.duplicateElement(el.id) },
                        onBringFront = { controller.bringToFront(el.id) },
                        onSendBack = { controller.sendToBack(el.id) },
                        onDelete = { controller.deleteElement(el.id) }
                    )

                    is StickerElement -> StickerContextControls(
                        element = el,
                        onPickTint = { hex ->
                            controller.updateElement(el.id, recordHistory = true) {
                                el.copy(tintHex = hex)
                            }
                        },
                        onDuplicate = { controller.duplicateElement(el.id) },
                        onBringFront = { controller.bringToFront(el.id) },
                        onSendBack = { controller.sendToBack(el.id) },
                        onDelete = { controller.deleteElement(el.id) }
                    )

                    is DrawingElement -> GenericElementContextControls(
                        onDuplicate = { controller.duplicateElement(el.id) },
                        onBringFront = { controller.bringToFront(el.id) },
                        onSendBack = { controller.sendToBack(el.id) },
                        onDelete = { controller.deleteElement(el.id) }
                    )

                    null -> {
                        if (controller.activeTool in setOf(
                                CanvasToolMode.PEN,
                                CanvasToolMode.HIGHLIGHTER,
                                CanvasToolMode.ERASER
                            )
                        ) {
                            DrawingContextControls(controller = controller)
                        } else {
                            EmptyCanvasContextControls(
                                onAddText = onAddTextCenter,
                                onAddImage = onAddImage,
                                onStartDraw = { controller.activeTool = CanvasToolMode.PEN },
                                onAddNoteCard = onAddNoteCard,
                                onAddSticker = onOpenStickerPicker
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextContextControls(
    element: TextElement,
    isEditing: Boolean,
    onToggleEdit: () -> Unit,
    onUpdate: (TextElement) -> Unit,
    onDuplicate: () -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onDelete: () -> Unit
) {
    ToolbarPillButton(
        label = if (isEditing) "Selesai" else "Edit",
        icon = if (isEditing) Icons.Outlined.Check else Icons.Outlined.Edit,
        selected = isEditing,
        testTag = "text_toggle_edit_button",
        onClick = onToggleEdit
    )
    ToolbarIconToggle(
        text = "B",
        selected = element.isBold,
        fontWeight = FontWeight.Bold,
        testTag = "text_bold_button",
        onClick = { onUpdate(element.copy(isBold = !element.isBold)) }
    )
    ToolbarIconToggle(
        text = "I",
        selected = element.isItalic,
        isItalic = true,
        testTag = "text_italic_button",
        onClick = { onUpdate(element.copy(isItalic = !element.isItalic)) }
    )
    ToolbarIconToggle(
        text = "U",
        selected = element.isUnderline,
        isUnderline = true,
        testTag = "text_underline_button",
        onClick = { onUpdate(element.copy(isUnderline = !element.isUnderline)) }
    )
    ToolbarIconButton(
        icon = Icons.Outlined.TextDecrease,
        desc = "Perkecil teks",
        testTag = "text_size_down_button",
        onClick = { onUpdate(element.copy(fontSizeSp = (element.fontSizeSp - 2f).coerceAtLeast(11f))) }
    )
    Text(
        text = "${element.fontSizeSp.roundToInt()}",
        style = MaterialTheme.typography.labelSmall,
        color = GlassMutedInk,
        modifier = Modifier.padding(horizontal = 2.dp)
    )
    ToolbarIconButton(
        icon = Icons.Outlined.TextIncrease,
        desc = "Perbesar teks",
        testTag = "text_size_up_button",
        onClick = { onUpdate(element.copy(fontSizeSp = (element.fontSizeSp + 2f).coerceAtMost(48f))) }
    )
    val alignIcon = when (element.alignment) {
        CanvasTextAlignment.START -> Icons.AutoMirrored.Outlined.FormatAlignLeft
        CanvasTextAlignment.CENTER -> Icons.Outlined.FormatAlignCenter
        CanvasTextAlignment.END -> Icons.AutoMirrored.Outlined.FormatAlignRight
    }
    ToolbarIconButton(
        icon = alignIcon,
        desc = "Perataan teks",
        testTag = "text_align_button",
        onClick = {
            val next = when (element.alignment) {
                CanvasTextAlignment.START -> CanvasTextAlignment.CENTER
                CanvasTextAlignment.CENTER -> CanvasTextAlignment.END
                CanvasTextAlignment.END -> CanvasTextAlignment.START
            }
            onUpdate(element.copy(alignment = next))
        }
    )

    FreeformCanvasPalette.inkColors.take(5).forEach { (hex, label) ->
        val c = RichTextCodec.parseHexColor(hex) ?: Color.White
        val active = element.colorHex.equals(hex, ignoreCase = true)
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(c)
                .border(if (active) 2.dp else 1.dp, if (active) GlassAccent else GlassCapsuleBorder, CircleShape)
                .clickable { onUpdate(element.copy(colorHex = hex)) }
                .testTag("text_color_${label.lowercase().replace(" ", "_")}")
        )
    }

    LayerAndActionControls(onDuplicate, onBringFront, onSendBack, onDelete)
}

@Composable
private fun ImageContextControls(
    onReplace: () -> Unit,
    onCrop: () -> Unit,
    onDuplicate: () -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onDelete: () -> Unit
) {
    ToolbarPillButton(
        label = "Ganti",
        icon = Icons.Outlined.ImageSearch,
        selected = false,
        testTag = "image_replace_button",
        onClick = onReplace
    )
    ToolbarPillButton(
        label = "Potong",
        icon = Icons.Outlined.Crop,
        selected = false,
        testTag = "image_crop_button",
        onClick = onCrop
    )
    LayerAndActionControls(onDuplicate, onBringFront, onSendBack, onDelete)
}

@Composable
private fun NoteCardContextControls(
    element: NoteCardElement,
    isEditing: Boolean,
    onToggleEdit: () -> Unit,
    onApplyTheme: (NoteCardThemeOption) -> Unit,
    onDuplicate: () -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onDelete: () -> Unit
) {
    ToolbarPillButton(
        label = if (isEditing) "Selesai" else "Edit",
        icon = if (isEditing) Icons.Outlined.Check else Icons.Outlined.Edit,
        selected = isEditing,
        testTag = "notecard_edit_button",
        onClick = onToggleEdit
    )
    FreeformCanvasPalette.noteCardThemes.forEach { theme ->
        val accent = RichTextCodec.parseHexColor(theme.accentHex) ?: GlassAccent
        val selected = element.accentColorHex.equals(theme.accentHex, ignoreCase = true)
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(accent)
                .border(if (selected) 2.dp else 1.dp, if (selected) Color.White else GlassCapsuleBorder, CircleShape)
                .clickable { onApplyTheme(theme) }
        )
    }
    LayerAndActionControls(onDuplicate, onBringFront, onSendBack, onDelete)
}

@Composable
private fun StickerContextControls(
    element: StickerElement,
    onPickTint: (String) -> Unit,
    onDuplicate: () -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onDelete: () -> Unit
) {
    FreeformCanvasPalette.inkColors.drop(2).forEach { (hex, _) ->
        val c = RichTextCodec.parseHexColor(hex) ?: GlassAccent
        val active = element.tintHex.equals(hex, ignoreCase = true)
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(c)
                .border(if (active) 2.dp else 1.dp, if (active) Color.White else GlassCapsuleBorder, CircleShape)
                .clickable { onPickTint(hex) }
        )
    }
    LayerAndActionControls(onDuplicate, onBringFront, onSendBack, onDelete)
}

@Composable
private fun GenericElementContextControls(
    onDuplicate: () -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onDelete: () -> Unit
) {
    LayerAndActionControls(onDuplicate, onBringFront, onSendBack, onDelete)
}

@Composable
private fun LayerAndActionControls(
    onDuplicate: () -> Unit,
    onBringFront: () -> Unit,
    onSendBack: () -> Unit,
    onDelete: () -> Unit
) {
    ToolbarIconButton(
        icon = Icons.Outlined.FlipToFront,
        desc = "Bawa ke depan",
        testTag = "element_bring_front_button",
        onClick = onBringFront
    )
    ToolbarIconButton(
        icon = Icons.Outlined.FlipToBack,
        desc = "Kirim ke belakang",
        testTag = "element_send_back_button",
        onClick = onSendBack
    )
    ToolbarIconButton(
        icon = Icons.Outlined.ContentCopy,
        desc = "Duplikasi",
        testTag = "element_duplicate_button",
        onClick = onDuplicate
    )
    ToolbarIconButton(
        icon = Icons.Outlined.DeleteOutline,
        desc = "Hapus elemen",
        tint = Color(0xFFF87171),
        testTag = "element_delete_button",
        onClick = onDelete
    )
}

@Composable
private fun DrawingContextControls(controller: FreeformCanvasController) {
    ToolbarPillButton(
        label = "Pena",
        icon = Icons.Outlined.Edit,
        selected = controller.activeTool == CanvasToolMode.PEN,
        testTag = "draw_pen_chip",
        onClick = { controller.activeTool = CanvasToolMode.PEN }
    )
    ToolbarPillButton(
        label = "Stabilo",
        icon = Icons.Outlined.BorderColor,
        selected = controller.activeTool == CanvasToolMode.HIGHLIGHTER,
        testTag = "draw_highlighter_chip",
        onClick = { controller.activeTool = CanvasToolMode.HIGHLIGHTER }
    )
    ToolbarPillButton(
        label = "Hapus",
        icon = Icons.Outlined.AutoFixNormal,
        selected = controller.activeTool == CanvasToolMode.ERASER,
        testTag = "draw_eraser_chip",
        onClick = { controller.activeTool = CanvasToolMode.ERASER }
    )

    if (controller.activeTool == CanvasToolMode.PEN) {
        listOf(3.5f to "S", 6f to "M", 11f to "L").forEach { (w, label) ->
            ToolbarIconToggle(
                text = label,
                selected = kotlin.math.abs(controller.penStrokeWidth - w) < 1f,
                fontWeight = FontWeight.SemiBold,
                testTag = "pen_size_$label",
                onClick = { controller.penStrokeWidth = w }
            )
        }
        FreeformCanvasPalette.inkColors.take(5).forEach { (hex, _) ->
            val c = RichTextCodec.parseHexColor(hex) ?: Color.White
            val active = controller.penColorHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(c)
                    .border(if (active) 2.dp else 1.dp, if (active) GlassAccent else GlassCapsuleBorder, CircleShape)
                    .clickable { controller.penColorHex = hex }
            )
        }
    } else if (controller.activeTool == CanvasToolMode.HIGHLIGHTER) {
        FreeformCanvasPalette.highlightColors.drop(1).forEach { (hex, _) ->
            val c = RichTextCodec.parseHexColor(hex) ?: Color.Yellow
            val active = controller.highlighterColorHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(c)
                    .border(if (active) 2.dp else 1.dp, if (active) Color.White else GlassCapsuleBorder, CircleShape)
                    .clickable { controller.highlighterColorHex = hex }
            )
        }
    }

    ToolbarPillButton(
        label = "Selesai",
        icon = Icons.Outlined.Check,
        selected = false,
        testTag = "draw_done_button",
        onClick = { controller.activeTool = CanvasToolMode.SELECT }
    )
}

@Composable
private fun EmptyCanvasContextControls(
    onAddText: () -> Unit,
    onAddImage: () -> Unit,
    onStartDraw: () -> Unit,
    onAddNoteCard: () -> Unit,
    onAddSticker: () -> Unit
) {
    ToolbarPillButton(
        label = "+ Teks",
        icon = Icons.Outlined.TextFields,
        selected = false,
        testTag = "quick_add_text_button",
        onClick = onAddText
    )
    ToolbarPillButton(
        label = "+ Gambar",
        icon = Icons.Outlined.AddPhotoAlternate,
        selected = false,
        testTag = "quick_add_image_button",
        onClick = onAddImage
    )
    ToolbarPillButton(
        label = "Gambar",
        icon = Icons.Outlined.Edit,
        selected = false,
        testTag = "quick_draw_button",
        onClick = onStartDraw
    )
    ToolbarPillButton(
        label = "+ Kartu",
        icon = Icons.Outlined.StickyNote2,
        selected = false,
        testTag = "quick_add_notecard_button",
        onClick = onAddNoteCard
    )
    ToolbarPillButton(
        label = "+ Stiker",
        icon = Icons.Outlined.AutoAwesome,
        selected = false,
        testTag = "quick_add_sticker_button",
        onClick = onAddSticker
    )
}

@Composable
private fun ToolbarPillButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(50),
        color = if (selected) GlassAccent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.07f),
        border = BorderStroke(0.8.dp, if (selected) GlassAccent else GlassCapsuleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) GlassAccent else GlassInk,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) GlassAccent else GlassInk,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ToolbarIconToggle(
    text: String,
    selected: Boolean,
    fontWeight: FontWeight = FontWeight.Normal,
    isItalic: Boolean = false,
    isUnderline: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = CircleShape,
        color = if (selected) GlassAccent.copy(alpha = 0.25f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, GlassAccent) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                fontWeight = fontWeight,
                fontStyle = if (isItalic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                textDecoration = if (isUnderline) TextDecoration.Underline else TextDecoration.None,
                fontSize = 14.sp,
                color = if (selected) GlassAccent else GlassInk
            )
        }
    }
}

@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    desc: String,
    tint: Color = GlassInk,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(34.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

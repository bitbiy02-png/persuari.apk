package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import java.util.UUID

/**
 * Unified Workspace State managing:
 * - Main rich narrative field (`primaryRichState`) for seamless editing + legacy testTag support
 * - Additional structured blocks (H1/H2/H3, Checklist, Blue NOTE Callout, Blockquote, Divider, Code, Table)
 * - Photo Collages / Scrapbook blocks (5 layouts)
 * - Cover Studio config (Home/Note + crop pan/zoom + templates)
 * - Autosave dirty tracker
 */
class LunariWorkspaceState(
    initialBody: String,
    initialCoverJson: String?,
    initialCoverImagePath: String,
    initialCollagesJson: String?
) {
    private val decodedDoc = LunariDocumentCodec.decodeDocument(initialBody)

    private val initialPrimaryBlock: LunariBlock = decodedDoc.blocks.firstOrNull {
        it.type == LunariBlockType.PARAGRAPH
    } ?: LunariBlock(type = LunariBlockType.PARAGRAPH, text = "")

    val primaryRichState: RichWritingState = run {
        val parsed = RichTextCodec.decode(initialPrimaryBlock.text)
        RichWritingState(RichTextCodec.encode(decodedDoc.fontId, parsed.plainText, parsed.spans))
    }

    var primaryAlign by mutableStateOf(initialPrimaryBlock.align)

    val extraBlocks = mutableStateListOf<LunariBlock>().apply {
        val skippedId = initialPrimaryBlock.id
        var skippedPrimary = false
        decodedDoc.blocks.forEach { block ->
            if (!skippedPrimary && block.id == skippedId && block.type == LunariBlockType.PARAGRAPH) {
                skippedPrimary = true
            } else {
                add(block)
            }
        }
    }

    val collages = mutableStateListOf<CollageBlockData>().apply {
        addAll(LunariDocumentCodec.parseCollages(initialCollagesJson))
    }

    var coverConfig by mutableStateOf(
        LunariDocumentCodec.parseCoverConfig(initialCoverJson, initialCoverImagePath)
    )

    val totalWordCount: Int
        get() = LunariDocumentCodec.wordCount(LunariDocumentCodec.extractPlainText(encodeBody()))

    val totalCharCount: Int
        get() = LunariDocumentCodec.charCount(LunariDocumentCodec.extractPlainText(encodeBody()))

    fun addBlock(block: LunariBlock) {
        extraBlocks.add(block)
    }

    fun updateBlock(index: Int, updated: LunariBlock) {
        if (index in extraBlocks.indices) {
            extraBlocks[index] = updated
        }
    }

    fun removeBlock(index: Int) {
        if (index in extraBlocks.indices) {
            val removed = extraBlocks.removeAt(index)
            if (removed.type == LunariBlockType.COLLAGE && removed.collageId.isNotBlank()) {
                collages.removeAll { it.id == removed.collageId }
            }
        }
    }

    fun moveBlock(index: Int, delta: Int) {
        val target = index + delta
        if (index in extraBlocks.indices && target in extraBlocks.indices) {
            val item = extraBlocks.removeAt(index)
            extraBlocks.add(target, item)
        }
    }

    fun upsertCollage(collage: CollageBlockData) {
        val idx = collages.indexOfFirst { it.id == collage.id }
        if (idx >= 0) {
            collages[idx] = collage
        } else {
            collages.add(collage)
            extraBlocks.add(
                LunariBlock(
                    type = LunariBlockType.COLLAGE,
                    collageId = collage.id
                )
            )
        }
    }

    fun removeCollage(collageId: String) {
        collages.removeAll { it.id == collageId }
        extraBlocks.removeAll { it.type == LunariBlockType.COLLAGE && it.collageId == collageId }
    }

    fun encodeBody(): String {
        val primaryText = RichTextCodec.encode(
            fontId = "lora",
            plainText = primaryRichState.textValue.text,
            spans = primaryRichState.spans
        )
        val hasPrimaryText = primaryRichState.textValue.text.isNotEmpty() || primaryRichState.spans.isNotEmpty()
        if (extraBlocks.isEmpty() && primaryAlign == LunariTextAlign.START) {
            return primaryRichState.encodedBody()
        }
        val blocks = buildList {
            if (hasPrimaryText || extraBlocks.isEmpty()) {
                add(
                    LunariBlock(
                        id = initialPrimaryBlock.id,
                        type = LunariBlockType.PARAGRAPH,
                        text = primaryText,
                        align = primaryAlign
                    )
                )
            }
            addAll(extraBlocks)
        }
        return LunariDocumentCodec.encodeDocument(
            LunariNoteDocument(
                fontId = primaryRichState.fontId,
                blocks = blocks
            )
        )
    }

    fun encodeCoverJson(): String = LunariDocumentCodec.serializeCoverConfig(coverConfig)

    fun encodeCollagesJson(): String = LunariDocumentCodec.serializeCollages(collages.toList())
}

@Composable
fun rememberLunariWorkspaceState(
    key: Any?,
    initialBody: String,
    initialCoverJson: String?,
    initialCoverImagePath: String,
    initialCollagesJson: String?
): LunariWorkspaceState {
    return remember(key) {
        LunariWorkspaceState(
            initialBody = initialBody,
            initialCoverJson = initialCoverJson,
            initialCoverImagePath = initialCoverImagePath,
            initialCollagesJson = initialCollagesJson
        )
    }
}

/**
 * Editable visual blocks stacked inside Note / Journal / Cornell editors:
 * Headings (H1/H2/H3), Checklist items, Blue NOTE Callouts, Blockquotes, Dividers, Code Blocks, Tables, & Photo Collages.
 */
@Composable
fun LunariStructuredBlocksEditor(
    workspace: LunariWorkspaceState,
    onEditCollage: (CollageBlockData) -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    if (workspace.extraBlocks.isEmpty() && workspace.collages.isEmpty()) return

    val collageMap = remember(workspace.collages.toList()) {
        workspace.collages.associateBy { it.id }
    }
    val renderedCollages = mutableSetOf<String>()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        workspace.extraBlocks.forEachIndexed { idx, block ->
            if (block.type == LunariBlockType.COLLAGE) {
                val collage = collageMap[block.collageId]
                if (collage != null) {
                    renderedCollages.add(collage.id)
                    LunariCollageView(
                        collage = collage,
                        editable = true,
                        onEditClick = { onEditCollage(collage) },
                        onDeleteClick = { workspace.removeCollage(collage.id) }
                    )
                }
            } else {
                StructuredBlockEditorCard(
                    block = block,
                    canMoveUp = idx > 0,
                    canMoveDown = idx < workspace.extraBlocks.lastIndex,
                    onUpdate = { updated -> workspace.updateBlock(idx, updated) },
                    onMoveUp = { workspace.moveBlock(idx, -1) },
                    onMoveDown = { workspace.moveBlock(idx, 1) },
                    onDelete = { workspace.removeBlock(idx) }
                )
            }
        }

        workspace.collages.filter { it.id !in renderedCollages }.forEach { c ->
            LunariCollageView(
                collage = c,
                editable = true,
                onEditClick = { onEditCollage(c) },
                onDeleteClick = { workspace.removeCollage(c.id) }
            )
        }
    }
}

@Composable
private fun StructuredBlockEditorCard(
    block: LunariBlock,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onUpdate: (LunariBlock) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val isNoteCallout = block.type == LunariBlockType.CALLOUT_NOTE
    val calloutAccent = if (uColors.isDark) Color(0xFF7CB4FA) else Color(0xFF2872C6)
    val cardBg = when {
        isNoteCallout && uColors.isDark -> Color(0xFF1A2942)
        isNoteCallout -> Color(0xFFEAF3FE)
        block.type == LunariBlockType.CODE_BLOCK && !uColors.isDark -> Color(0xFF23272F)
        else -> uColors.cardSurface
    }
    val cardInk = if (block.type == LunariBlockType.CODE_BLOCK && !uColors.isDark) Color(0xFFE9EEF5) else uColors.inkPrimary

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("editor_block_${block.type.id}_$canMoveUp"),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (isNoteCallout) calloutAccent.copy(alpha = 0.5f) else uColors.hairlineBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNoteCallout) block.calloutLabel.uppercase() else block.type.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isNoteCallout) calloutAccent else uColors.inkMuted
                )
                Row {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.KeyboardArrowUp, "Naik", tint = uColors.inkMuted, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.KeyboardArrowDown, "Turun", tint = uColors.inkMuted, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Outlined.Close, "Hapus blok", tint = uColors.error, modifier = Modifier.size(16.dp))
                    }
                }
            }

            when (block.type) {
                LunariBlockType.DIVIDER -> {
                    HorizontalDivider(thickness = 1.5.dp, color = uColors.inkMuted.copy(alpha = 0.35f))
                }

                LunariBlockType.CHECKLIST -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = block.checked,
                            onCheckedChange = { onUpdate(block.copy(checked = it)) }
                        )
                        OutlinedTextField(
                            value = block.text,
                            onValueChange = { onUpdate(block.copy(text = it)) },
                            placeholder = { Text("Item tugas / daftar cek...") },
                            singleLine = false,
                            textStyle = LocalTextStyle.current.copy(
                                textDecoration = if (block.checked) TextDecoration.LineThrough else null
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                LunariBlockType.TABLE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        block.tableRows.forEachIndexed { rIdx, row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEachIndexed { cIdx, cell ->
                                    OutlinedTextField(
                                        value = cell,
                                        onValueChange = { newVal ->
                                            val nextRows = block.tableRows.mapIndexed { ri, r ->
                                                if (ri != rIdx) r
                                                else r.mapIndexed { ci, old -> if (ci == cIdx) newVal else old }
                                            }
                                            onUpdate(block.copy(tableRows = nextRows))
                                        },
                                        singleLine = true,
                                        placeholder = { Text(if (rIdx == 0) "Header" else "Isi", fontSize = 11.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                val cols = block.tableRows.firstOrNull()?.size ?: 2
                                onUpdate(block.copy(tableRows = block.tableRows + listOf(List(cols) { "" })))
                            }) {
                                Text("+ Baris")
                            }
                            TextButton(onClick = {
                                val nextRows = block.tableRows.map { it + "" }
                                onUpdate(block.copy(tableRows = nextRows))
                            }) {
                                Text("+ Kolom")
                            }
                        }
                    }
                }

                LunariBlockType.CODE_BLOCK -> {
                    OutlinedTextField(
                        value = block.codeLanguage,
                        onValueChange = { onUpdate(block.copy(codeLanguage = it)) },
                        label = { Text("Bahasa (opsional, mis. Kotlin)", color = cardInk.copy(alpha = 0.7f)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = cardInk,
                            unfocusedTextColor = cardInk
                        )
                    )
                    OutlinedTextField(
                        value = block.text,
                        onValueChange = { onUpdate(block.copy(text = it)) },
                        placeholder = { Text("Tulis potongan kode...", color = cardInk.copy(alpha = 0.6f)) },
                        minLines = 3,
                        textStyle = LocalTextStyle.current.copy(fontFamily = JetBrainsMonoFamily, color = cardInk),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = cardInk,
                            unfocusedTextColor = cardInk
                        )
                    )
                }

                else -> {
                    OutlinedTextField(
                        value = block.text,
                        onValueChange = { onUpdate(block.copy(text = it)) },
                        placeholder = {
                            Text(
                                when (block.type) {
                                    LunariBlockType.H1 -> "Judul Bagian Utama..."
                                    LunariBlockType.H2 -> "Subjudul..."
                                    LunariBlockType.H3 -> "Sub-bagian kecil..."
                                    LunariBlockType.CALLOUT_NOTE -> "Tulis catatan penting di kartu biru..."
                                    LunariBlockType.BLOCKQUOTE -> "Tulis kutipan inspiratif..."
                                    else -> "Tulis isi blok..."
                                }
                            )
                        },
                        minLines = if (block.type in setOf(LunariBlockType.H1, LunariBlockType.H2, LunariBlockType.H3)) 1 else 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Thumb-friendly bottom formatting, highlighter/marker, and insert dock
 * modeled directly after the reference video ("Thumb friendly notes", "mark easily").
 */
@Composable
fun LunariThumbEditorDock(
    workspace: LunariWorkspaceState,
    autosaveStatusText: String = "",
    onOpenCoverStudio: () -> Unit,
    onOpenCollageStudio: () -> Unit,
    onAddQuickChecklist: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val rich = workspace.primaryRichState

    var activeTray by remember { mutableStateOf("HIGHLIGHT") } // "HIGHLIGHT" | "FORMAT" | "INSERT" | "NONE"
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkUrlDraft by remember { mutableStateOf("https://") }
    var linkLabelDraft by remember { mutableStateOf("") }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("Sisipkan Tautan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = linkUrlDraft,
                        onValueChange = { linkUrlDraft = it },
                        label = { Text("URL Tautan") },
                        singleLine = true
                    )
                    if (rich.textValue.selection.collapsed) {
                        OutlinedTextField(
                            value = linkLabelDraft,
                            onValueChange = { linkLabelDraft = it },
                            label = { Text("Teks Tautan (Opsional)") },
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    rich.applyLink(linkUrlDraft, linkLabelDraft)
                    linkUrlDraft = "https://"
                    linkLabelDraft = ""
                    showLinkDialog = false
                }) {
                    Text("Sisipkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) { Text("Batal") }
            }
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("lunari_thumb_editor_dock"),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = uColors.cardSurface.copy(alpha = 0.98f),
        border = BorderStroke(0.9.dp, uColors.hairlineBorder),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Tray Details (Highlighter / Formatting / Insert Blocks)
            AnimatedVisibility(visible = activeTray != "NONE") {
                when (activeTray) {
                    "HIGHLIGHT" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "STABILO / MARKER MUDAH",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = uColors.inkMuted
                                )
                                Text(
                                    text = "${workspace.totalWordCount} kata • ${workspace.totalCharCount} kar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = uColors.inkMuted
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RichTextCodec.highlightOptions.forEachIndexed { idx, opt ->
                                    val selected = rich.activeHighlightHex.equals(opt.hex, ignoreCase = true)
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                rich.selectHighlight(opt.hex, applyToParagraphIfCollapsed = true)
                                            }
                                            .testTag("highlight_swatch_$idx"),
                                        shape = RoundedCornerShape(50),
                                        color = if (opt.hex.isBlank()) uColors.sandSurface else opt.previewColor,
                                        border = BorderStroke(
                                            width = if (selected) 2.dp else 0.8.dp,
                                            color = if (selected) uColors.primary else uColors.hairlineBorder
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (opt.hex.isBlank()) Icons.Outlined.FormatClear else Icons.Outlined.Edit,
                                                contentDescription = opt.label,
                                                tint = Color(0xFF1F242D),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = opt.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (opt.hex.isBlank()) uColors.inkPrimary else Color(0xFF1E2228)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "FORMAT" -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("H1", "Judul 1") {
                                    workspace.addBlock(LunariBlock(type = LunariBlockType.H1, text = ""))
                                },
                                Triple("H2", "Judul 2") {
                                    workspace.addBlock(LunariBlock(type = LunariBlockType.H2, text = ""))
                                },
                                Triple("H3", "Judul 3") {
                                    workspace.addBlock(LunariBlock(type = LunariBlockType.H3, text = ""))
                                }
                            ).forEach { (badge, _, action) ->
                                ActionChip(badge, onClick = action)
                            }
                            FormatIconTile(
                                icon = Icons.Outlined.FormatBold,
                                contentDescription = "Tebal",
                                active = rich.activeBold,
                                testTag = "dock_bold_btn",
                                onClick = { rich.toggleBold() }
                            )
                            FormatIconTile(
                                icon = Icons.Outlined.FormatItalic,
                                contentDescription = "Miring",
                                active = rich.activeItalic,
                                testTag = "dock_italic_btn",
                                onClick = { rich.toggleItalic() }
                            )
                            FormatIconTile(
                                icon = Icons.Outlined.FormatUnderlined,
                                contentDescription = "Garis bawah",
                                active = rich.activeUnderline,
                                testTag = "dock_underline_btn",
                                onClick = { rich.toggleUnderline() }
                            )
                            FormatIconTile(
                                icon = Icons.Outlined.FormatStrikethrough,
                                contentDescription = "Coret",
                                active = rich.activeStrikethrough,
                                testTag = "dock_strike_btn",
                                onClick = { rich.toggleStrikethrough() }
                            )
                            FormatIconTile(
                                icon = Icons.Outlined.Link,
                                contentDescription = "Tautan",
                                active = false,
                                testTag = "dock_link_btn",
                                onClick = { showLinkDialog = true }
                            )
                            FormatIconTile(
                                icon = Icons.AutoMirrored.Outlined.FormatAlignLeft,
                                contentDescription = "Rata kiri",
                                active = workspace.primaryAlign == LunariTextAlign.START,
                                testTag = "dock_align_left",
                                onClick = { workspace.primaryAlign = LunariTextAlign.START }
                            )
                            FormatIconTile(
                                icon = Icons.Outlined.FormatAlignCenter,
                                contentDescription = "Rata tengah",
                                active = workspace.primaryAlign == LunariTextAlign.CENTER,
                                testTag = "dock_align_center",
                                onClick = { workspace.primaryAlign = LunariTextAlign.CENTER }
                            )
                            FormatIconTile(
                                icon = Icons.AutoMirrored.Outlined.FormatAlignRight,
                                contentDescription = "Rata kanan",
                                active = workspace.primaryAlign == LunariTextAlign.END,
                                testTag = "dock_align_right",
                                onClick = { workspace.primaryAlign = LunariTextAlign.END }
                            )
                        }
                    }

                    "INSERT" -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionChip("+ Kolase Foto", icon = Icons.Outlined.Collections, testTag = "dock_insert_collage") {
                                onOpenCollageStudio()
                            }
                            ActionChip("+ Kartu NOTE", icon = Icons.Outlined.StickyNote2, testTag = "dock_insert_note_callout") {
                                workspace.addBlock(
                                    LunariBlock(
                                        type = LunariBlockType.CALLOUT_NOTE,
                                        calloutLabel = "NOTE",
                                        text = ""
                                    )
                                )
                            }
                            ActionChip("+ Daftar Cek", icon = Icons.Outlined.CheckBox, testTag = "dock_insert_checklist") {
                                if (onAddQuickChecklist != null) {
                                    onAddQuickChecklist()
                                } else {
                                    workspace.addBlock(LunariBlock(type = LunariBlockType.CHECKLIST, text = ""))
                                }
                            }
                            ActionChip("+ Poin", icon = Icons.AutoMirrored.Outlined.FormatListBulleted) {
                                workspace.addBlock(LunariBlock(type = LunariBlockType.BULLET, text = ""))
                            }
                            ActionChip("+ Angka", icon = Icons.Outlined.FormatListNumbered) {
                                workspace.addBlock(LunariBlock(type = LunariBlockType.NUMBERED, text = ""))
                            }
                            ActionChip("+ Kutipan", icon = Icons.Outlined.FormatQuote) {
                                workspace.addBlock(LunariBlock(type = LunariBlockType.BLOCKQUOTE, text = ""))
                            }
                            ActionChip("+ Tabel", icon = Icons.Outlined.TableChart) {
                                workspace.addBlock(
                                    LunariBlock(
                                        type = LunariBlockType.TABLE,
                                        tableRows = listOf(
                                            listOf("Kolom 1", "Kolom 2"),
                                            listOf("", "")
                                        )
                                    )
                                )
                            }
                            ActionChip("+ Kode", icon = Icons.Outlined.Code) {
                                workspace.addBlock(
                                    LunariBlock(
                                        type = LunariBlockType.CODE_BLOCK,
                                        codeLanguage = "Text",
                                        text = ""
                                    )
                                )
                            }
                            ActionChip("+ Pemisah", icon = Icons.Outlined.HorizontalRule) {
                                workspace.addBlock(LunariBlock(type = LunariBlockType.DIVIDER))
                            }
                        }
                    }
                }
            }

            // Primary Thumb Navigation Row (always accessible in 1 thumb reach)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FormatIconTile(
                        icon = Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = "Undo",
                        active = false,
                        enabled = rich.canUndo,
                        testTag = "dock_undo_btn",
                        onClick = { rich.undo() }
                    )
                    FormatIconTile(
                        icon = Icons.AutoMirrored.Outlined.Redo,
                        contentDescription = "Redo",
                        active = false,
                        enabled = rich.canRedo,
                        testTag = "dock_redo_btn",
                        onClick = { rich.redo() }
                    )
                    FormatIconTile(
                        icon = Icons.Outlined.Highlight,
                        contentDescription = "Stabilo & Penanda",
                        active = activeTray == "HIGHLIGHT",
                        testTag = "dock_tab_highlight",
                        onClick = { activeTray = if (activeTray == "HIGHLIGHT") "NONE" else "HIGHLIGHT" }
                    )
                    FormatIconTile(
                        icon = Icons.Outlined.TextFields,
                        contentDescription = "Format Teks",
                        active = activeTray == "FORMAT",
                        testTag = "dock_tab_format",
                        onClick = { activeTray = if (activeTray == "FORMAT") "NONE" else "FORMAT" }
                    )
                    FormatIconTile(
                        icon = Icons.Outlined.AddBox,
                        contentDescription = "Sisipkan Blok & Kolase",
                        active = activeTray == "INSERT",
                        testTag = "dock_tab_insert",
                        onClick = { activeTray = if (activeTray == "INSERT") "NONE" else "INSERT" }
                    )
                    FormatIconTile(
                        icon = Icons.Outlined.Palette,
                        contentDescription = "Customize Cover",
                        active = workspace.coverConfig.hasVisualCover,
                        testTag = "dock_cover_studio_btn",
                        onClick = onOpenCoverStudio
                    )
                }

                if (autosaveStatusText.isNotBlank()) {
                    Text(
                        text = autosaveStatusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = uColors.inkMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = uColors.primarySoft,
        border = BorderStroke(0.8.dp, uColors.primary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = uColors.primaryDeep, modifier = Modifier.size(15.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = uColors.primaryDeep
            )
        }
    }
}

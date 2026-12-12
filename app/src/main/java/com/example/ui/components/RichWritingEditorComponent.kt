package com.example.ui.components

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
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

private data class RichSnapshot(
    val textValue: TextFieldValue,
    val spans: List<RichSpan>
)

class RichWritingState(
    initialRawBody: String
) {
    private val parsed = RichTextCodec.decode(initialRawBody)

    var fontId by mutableStateOf(parsed.fontId)
    var textValue by mutableStateOf(TextFieldValue(parsed.plainText))
    var spans by mutableStateOf(parsed.spans)

    var activeBold by mutableStateOf(false)
    var activeItalic by mutableStateOf(false)
    var activeUnderline by mutableStateOf(false)
    var activeStrikethrough by mutableStateOf(false)
    var activeColorHex by mutableStateOf("")
    var activeHighlightHex by mutableStateOf("")
    var activeFontSizeStep by mutableIntStateOf(0)

    private val undoStack = mutableStateListOf<RichSnapshot>()
    private val redoStack = mutableStateListOf<RichSnapshot>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val wordCount: Int get() = LunariDocumentCodec.wordCount(textValue.text)
    val charCount: Int get() = LunariDocumentCodec.charCount(textValue.text)

    private fun pushUndoSnapshot() {
        val current = RichSnapshot(textValue, spans)
        if (undoStack.lastOrNull() != current) {
            undoStack.add(current)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.add(RichSnapshot(textValue, spans))
        textValue = prev.textValue
        spans = prev.spans
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.add(RichSnapshot(textValue, spans))
        textValue = next.textValue
        spans = next.spans
    }

    fun onTextValueChanged(newValue: TextFieldValue) {
        val oldText = textValue.text
        val newText = newValue.text
        if (oldText != newText) {
            pushUndoSnapshot()
            spans = RichTextCodec.updateSpansOnTextChange(
                oldText = oldText,
                newText = newText,
                oldSpans = spans,
                activeBold = activeBold,
                activeItalic = activeItalic,
                activeColorHex = activeColorHex,
                activeUnderline = activeUnderline,
                activeStrikethrough = activeStrikethrough,
                activeHighlightHex = activeHighlightHex,
                activeFontSizeStep = activeFontSizeStep
            )
        }
        textValue = newValue
    }

    private fun currentParagraphRange(): Pair<Int, Int>? {
        val txt = textValue.text
        if (txt.isEmpty()) return null
        val cursor = textValue.selection.start.coerceIn(0, txt.length)
        val pStart = txt.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val pEnd = txt.indexOf('\n', cursor).let { if (it < 0) txt.length else it }
        return if (pEnd > pStart) pStart to pEnd else null
    }

    fun toggleBold() {
        val sel = textValue.selection
        val nextBold = !activeBold
        activeBold = nextBold
        if (!sel.collapsed) {
            pushUndoSnapshot()
            spans = RichTextCodec.applyStyleToRange(
                textLength = textValue.text.length,
                spans = spans,
                rangeStart = sel.min,
                rangeEnd = sel.max,
                setBold = nextBold
            )
        }
    }

    fun toggleItalic() {
        val sel = textValue.selection
        val nextItalic = !activeItalic
        activeItalic = nextItalic
        if (!sel.collapsed) {
            pushUndoSnapshot()
            spans = RichTextCodec.applyStyleToRange(
                textLength = textValue.text.length,
                spans = spans,
                rangeStart = sel.min,
                rangeEnd = sel.max,
                setItalic = nextItalic
            )
        }
    }

    fun toggleUnderline() {
        val sel = textValue.selection
        val nextUnderline = !activeUnderline
        activeUnderline = nextUnderline
        if (!sel.collapsed) {
            pushUndoSnapshot()
            spans = RichTextCodec.applyStyleToRange(
                textLength = textValue.text.length,
                spans = spans,
                rangeStart = sel.min,
                rangeEnd = sel.max,
                setUnderline = nextUnderline
            )
        }
    }

    fun toggleStrikethrough() {
        val sel = textValue.selection
        val nextStrike = !activeStrikethrough
        activeStrikethrough = nextStrike
        if (!sel.collapsed) {
            pushUndoSnapshot()
            spans = RichTextCodec.applyStyleToRange(
                textLength = textValue.text.length,
                spans = spans,
                rangeStart = sel.min,
                rangeEnd = sel.max,
                setStrikethrough = nextStrike
            )
        }
    }

    fun selectColor(hex: String) {
        activeColorHex = hex
        val sel = textValue.selection
        if (!sel.collapsed) {
            pushUndoSnapshot()
            spans = RichTextCodec.applyStyleToRange(
                textLength = textValue.text.length,
                spans = spans,
                rangeStart = sel.min,
                rangeEnd = sel.max,
                setColorHex = hex
            )
        }
    }

    fun selectHighlight(hex: String, applyToParagraphIfCollapsed: Boolean = false) {
        activeHighlightHex = hex
        val sel = textValue.selection
        if (!sel.collapsed) {
            pushUndoSnapshot()
            spans = RichTextCodec.applyStyleToRange(
                textLength = textValue.text.length,
                spans = spans,
                rangeStart = sel.min,
                rangeEnd = sel.max,
                setHighlightHex = hex
            )
        } else if (applyToParagraphIfCollapsed) {
            val (pStart, pEnd) = currentParagraphRange() ?: return
            pushUndoSnapshot()
            spans = RichTextCodec.applyStyleToRange(
                textLength = textValue.text.length,
                spans = spans,
                rangeStart = pStart,
                rangeEnd = pEnd,
                setHighlightHex = hex
            )
        }
    }

    fun cycleFontSize() {
        val nextStep = when (activeFontSizeStep) {
            -1 -> 0
            0 -> 1
            1 -> 2
            else -> -1
        }
        activeFontSizeStep = nextStep
        val sel = textValue.selection
        if (!sel.collapsed) {
            pushUndoSnapshot()
            spans = RichTextCodec.applyStyleToRange(
                textLength = textValue.text.length,
                spans = spans,
                rangeStart = sel.min,
                rangeEnd = sel.max,
                setFontSizeStep = nextStep
            )
        }
    }

    fun applyLink(url: String, displayText: String = "") {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        val sel = textValue.selection
        if (!sel.collapsed) {
            pushUndoSnapshot()
            spans = RichTextCodec.applyStyleToRange(
                textLength = textValue.text.length,
                spans = spans,
                rangeStart = sel.min,
                rangeEnd = sel.max,
                setLinkUrl = cleanUrl
            )
        } else {
            val label = displayText.trim().ifBlank { cleanUrl }
            val cursor = sel.start.coerceIn(0, textValue.text.length)
            val prefix = textValue.text.substring(0, cursor)
            val suffix = textValue.text.substring(cursor)
            val spacer = if (prefix.isNotEmpty() && !prefix.endsWith(" ") && !prefix.endsWith("\n")) " " else ""
            val inserted = "$spacer$label"
            val updatedText = prefix + inserted + suffix
            pushUndoSnapshot()
            var nextSpans = RichTextCodec.updateSpansOnTextChange(
                oldText = textValue.text,
                newText = updatedText,
                oldSpans = spans,
                activeBold = false,
                activeItalic = false,
                activeColorHex = ""
            )
            val linkStart = cursor + spacer.length
            val linkEnd = linkStart + label.length
            nextSpans = RichTextCodec.applyStyleToRange(
                textLength = updatedText.length,
                spans = nextSpans,
                rangeStart = linkStart,
                rangeEnd = linkEnd,
                setLinkUrl = cleanUrl
            )
            spans = nextSpans
            textValue = TextFieldValue(updatedText, selection = TextRange(linkEnd))
        }
    }

    fun insertLineSnippet(snippet: String) {
        val cursor = textValue.selection.start.coerceIn(0, textValue.text.length)
        val prefix = textValue.text.substring(0, cursor)
        val suffix = textValue.text.substring(cursor)
        val needNewLine = prefix.isNotEmpty() && !prefix.endsWith("\n")
        val inserted = (if (needNewLine) "\n" else "") + snippet
        val updatedText = prefix + inserted + suffix
        val newCursor = cursor + inserted.length
        onTextValueChanged(TextFieldValue(updatedText, selection = TextRange(newCursor)))
    }

    fun applyActiveStyleToCurrentParagraph() {
        val (pStart, pEnd) = currentParagraphRange() ?: return
        pushUndoSnapshot()
        spans = RichTextCodec.applyStyleToRange(
            textLength = textValue.text.length,
            spans = spans,
            rangeStart = pStart,
            rangeEnd = pEnd,
            setBold = activeBold,
            setItalic = activeItalic,
            setColorHex = activeColorHex,
            setUnderline = activeUnderline,
            setStrikethrough = activeStrikethrough,
            setHighlightHex = activeHighlightHex,
            setFontSizeStep = activeFontSizeStep
        )
    }

    fun clearFormattingAtSelectionOrAll() {
        val sel = textValue.selection
        if (!sel.collapsed) {
            pushUndoSnapshot()
            spans = RichTextCodec.applyStyleToRange(
                textLength = textValue.text.length,
                spans = spans,
                rangeStart = sel.min,
                rangeEnd = sel.max,
                setBold = false,
                setItalic = false,
                setColorHex = "",
                setUnderline = false,
                setStrikethrough = false,
                setHighlightHex = "",
                setFontSizeStep = 0,
                setLinkUrl = ""
            )
        } else {
            activeBold = false
            activeItalic = false
            activeUnderline = false
            activeStrikethrough = false
            activeColorHex = ""
            activeHighlightHex = ""
            activeFontSizeStep = 0
        }
    }

    fun encodedBody(): String {
        return RichTextCodec.encode(
            fontId = fontId,
            plainText = textValue.text,
            spans = spans
        )
    }
}

@Composable
fun rememberRichWritingState(key: Any?, initialRawBody: String): RichWritingState {
    return remember(key) { RichWritingState(initialRawBody) }
}

@Composable
fun RichWritingToolbar(
    state: RichWritingState,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("rich_writing_toolbar"),
        shape = RoundedCornerShape(16.dp),
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, uColors.hairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Font Family Picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GAYA HURUF & FORMAT",
                        style = MaterialTheme.typography.labelSmall,
                        color = uColors.inkMuted
                    )
                    Text(
                        text = "${state.wordCount} kata • ${state.charCount} kar",
                        style = MaterialTheme.typography.labelSmall,
                        color = uColors.inkMuted
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RichTextCodec.fontOptions.forEach { fontOpt ->
                        val selected = state.fontId == fontOpt.id
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) uColors.inkPrimary else uColors.sandSurface,
                            border = BorderStroke(1.dp, if (selected) uColors.inkPrimary else uColors.hairlineBorder),
                            modifier = Modifier
                                .testTag("font_chip_${fontOpt.id}")
                                .clickable { state.fontId = fontOpt.id }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = fontOpt.sample,
                                    fontFamily = fontOpt.fontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (selected) uColors.bg else uColors.primary
                                )
                                Text(
                                    text = fontOpt.label,
                                    fontFamily = fontOpt.fontFamily,
                                    fontSize = 12.sp,
                                    color = if (selected) uColors.bg else uColors.inkPrimary
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = uColors.hairlineBorder)

            // Row 2: Undo / Redo / B / I / U / S / Size / Clear + Color Swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FormatIconTile(
                    icon = Icons.Outlined.FormatBold,
                    contentDescription = "Tebal",
                    active = state.activeBold,
                    testTag = "toolbar_bold_button",
                    onClick = { state.toggleBold() }
                )
                FormatIconTile(
                    icon = Icons.Outlined.FormatItalic,
                    contentDescription = "Miring",
                    active = state.activeItalic,
                    testTag = "toolbar_italic_button",
                    onClick = { state.toggleItalic() }
                )
                FormatIconTile(
                    icon = Icons.Outlined.FormatUnderlined,
                    contentDescription = "Garis bawah",
                    active = state.activeUnderline,
                    testTag = "toolbar_underline_button",
                    onClick = { state.toggleUnderline() }
                )
                FormatIconTile(
                    icon = Icons.Outlined.FormatStrikethrough,
                    contentDescription = "Coret",
                    active = state.activeStrikethrough,
                    testTag = "toolbar_strike_button",
                    onClick = { state.toggleStrikethrough() }
                )
                FormatIconTile(
                    icon = Icons.Outlined.FormatSize,
                    contentDescription = "Ukuran huruf",
                    active = state.activeFontSizeStep != 0,
                    testTag = "toolbar_size_button",
                    onClick = { state.cycleFontSize() }
                )
                FormatIconTile(
                    icon = Icons.Outlined.FormatClear,
                    contentDescription = "Hapus gaya",
                    active = false,
                    testTag = "toolbar_clear_format_button",
                    onClick = { state.clearFormattingAtSelectionOrAll() }
                )

                VerticalDivider(modifier = Modifier.height(26.dp), thickness = 0.8.dp, color = uColors.hairlineBorder)

                RichTextCodec.colorOptions.forEachIndexed { idx, colorOpt ->
                    val isSelected = state.activeColorHex.equals(colorOpt.hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(colorOpt.previewColor)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) uColors.primary else uColors.hairlineBorder,
                                shape = CircleShape
                            )
                            .testTag("color_swatch_$idx")
                            .clickable { state.selectColor(colorOpt.hex) }
                    )
                }

                if (state.textValue.text.isNotBlank() && (
                        state.activeBold ||
                            state.activeItalic ||
                            state.activeUnderline ||
                            state.activeStrikethrough ||
                            state.activeColorHex.isNotBlank() ||
                            state.activeHighlightHex.isNotBlank()
                        )
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = uColors.primarySoft,
                        border = BorderStroke(1.dp, uColors.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .testTag("apply_paragraph_style_button")
                            .clickable { state.applyActiveStyleToCurrentParagraph() }
                    ) {
                        Text(
                            text = "Terapkan Paragraf",
                            style = MaterialTheme.typography.labelSmall,
                            color = uColors.primaryDeep,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FormatIconTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    testTag: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) uColors.inkPrimary else uColors.sandSurface,
        border = BorderStroke(1.dp, if (active) uColors.inkPrimary else uColors.hairlineBorder),
        modifier = Modifier
            .size(38.dp)
            .testTag(testTag)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = when {
                    !enabled -> uColors.inkMuted.copy(alpha = 0.4f)
                    active -> uColors.bg
                    else -> uColors.inkPrimary
                },
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
fun RichWritingEditorField(
    state: RichWritingState,
    label: String,
    placeholder: String,
    minLines: Int,
    bodyTestTag: String,
    textFieldColors: TextFieldColors,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val activeFont = remember(state.fontId) {
        RichTextCodec.fontOptionById(state.fontId).fontFamily
    }
    val baseSizeSp = if (state.fontId == "caveat") 20f else 16f
    val visualTransformation = remember(state.spans, uColors.inkPrimary, baseSizeSp) {
        RichTextVisualTransformation(
            spans = state.spans,
            defaultColor = uColors.inkPrimary,
            baseFontSizeSp = baseSizeSp
        )
    }

    OutlinedTextField(
        value = state.textValue,
        onValueChange = { state.onTextValueChanged(it) },
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        minLines = minLines,
        visualTransformation = visualTransformation,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = activeFont,
            fontSize = baseSizeSp.sp,
            lineHeight = 27.sp
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(bodyTestTag),
        colors = textFieldColors
    )
}

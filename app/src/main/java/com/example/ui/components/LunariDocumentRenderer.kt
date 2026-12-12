package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.canvas.FreeformCanvasCodec
import com.example.ui.canvas.FreeformCanvasController
import com.example.ui.canvas.FreeformCanvasViewport
import com.example.ui.theme.*

/**
 * Renders structured LunariNoteDocument blocks + embedded photo collages
 * with clickable links, interactive checklists, blue NOTE callout cards,
 * tables, blockquotes, dividers, and code blocks.
 */
@Composable
fun LunariDocumentRenderer(
    rawBody: String,
    collages: List<CollageBlockData> = emptyList(),
    textColor: Color,
    mutedColor: Color,
    accentColor: Color,
    surfaceColor: Color,
    isDark: Boolean = false,
    baseFontSizeSp: Float = 16.5f,
    searchQuery: String = "",
    enableDropCapOnFirstParagraph: Boolean = false,
    onToggleChecklistBlock: ((blockId: String, checked: Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (FreeformCanvasCodec.isFreeformDocument(rawBody)) {
        val density = LocalDensity.current.density
        val canvasDoc = remember(rawBody) { FreeformCanvasCodec.decode(rawBody) }
        val previewController = remember(rawBody) { FreeformCanvasController(canvasDoc) }
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .height(380.dp)
                .clip(RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, mutedColor.copy(alpha = 0.25f))
        ) {
            FreeformCanvasViewport(
                controller = previewController,
                onViewportSizeChanged = { previewController.fitToScreen(it, density) },
                readOnly = true
            )
        }
        return
    }

    val doc = remember(rawBody) { LunariDocumentCodec.decodeDocument(rawBody) }
    val entryFont = remember(doc.fontId) { RichTextCodec.fontOptionById(doc.fontId).fontFamily }
    val collageMap = remember(collages) { collages.associateBy { it.id } }
    val renderedCollageIds = remember { mutableSetOf<String>() }
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        var numberedCounter = 0
        val usedCollageIds = mutableSetOf<String>()

        doc.blocks.forEachIndexed { index, block ->
            if (block.type != LunariBlockType.NUMBERED) numberedCounter = 0

            when (block.type) {
                LunariBlockType.DIVIDER -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        thickness = 1.dp,
                        color = mutedColor.copy(alpha = 0.25f)
                    )
                }

                LunariBlockType.COLLAGE -> {
                    val c = collageMap[block.collageId]
                    if (c != null) {
                        usedCollageIds.add(c.id)
                        LunariCollageView(collage = c)
                    }
                }

                LunariBlockType.CALLOUT_NOTE -> {
                    val calloutBg = if (isDark) Color(0xFF1A2942) else Color(0xFFEAF3FE)
                    val calloutAccent = if (isDark) Color(0xFF7CB4FA) else Color(0xFF2872C6)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rendered_callout_note_${block.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = calloutBg,
                        border = BorderStroke(1.dp, calloutAccent.copy(alpha = 0.45f))
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .fillMaxHeight()
                                    .background(calloutAccent)
                            )
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.StickyNote2,
                                        contentDescription = null,
                                        tint = calloutAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = block.calloutLabel.ifBlank { "NOTE" }.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        ),
                                        color = calloutAccent
                                    )
                                }
                                RichAnnotatedParagraph(
                                    rawRichText = block.text,
                                    fontFamily = entryFont,
                                    fontSizeSp = baseFontSizeSp,
                                    lineHeightSp = baseFontSizeSp * 1.55f,
                                    textColor = textColor,
                                    isDark = isDark,
                                    textAlign = mapAlign(block.align),
                                    searchQuery = searchQuery,
                                    accentColor = accentColor,
                                    onUrlClick = { url -> runCatching { uriHandler.openUri(url) } }
                                )
                            }
                        }
                    }
                }

                LunariBlockType.BLOCKQUOTE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .heightIn(min = 28.dp)
                                .background(accentColor, RoundedCornerShape(4.dp))
                        )
                        RichAnnotatedParagraph(
                            rawRichText = block.text,
                            fontFamily = PlayfairDisplayFamily,
                            fontSizeSp = baseFontSizeSp + 1f,
                            lineHeightSp = (baseFontSizeSp + 1f) * 1.55f,
                            textColor = textColor.copy(alpha = 0.88f),
                            isDark = isDark,
                            fontStyle = FontStyle.Italic,
                            textAlign = mapAlign(block.align),
                            searchQuery = searchQuery,
                            accentColor = accentColor,
                            modifier = Modifier.weight(1f),
                            onUrlClick = { url -> runCatching { uriHandler.openUri(url) } }
                        )
                    }
                }

                LunariBlockType.CODE_BLOCK -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDark) Color(0xFF141820) else Color(0xFF23272F),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f))
                    ) {
                        Column(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (block.codeLanguage.isNotBlank()) {
                                Text(
                                    text = block.codeLanguage.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF8DB9F2)
                                )
                            }
                            Text(
                                text = RichTextCodec.decode(block.text).plainText,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = (baseFontSizeSp - 2.5f).coerceAtLeast(12.5f).sp,
                                lineHeight = 20.sp,
                                color = Color(0xFFE9EEF5)
                            )
                        }
                    }
                }

                LunariBlockType.TABLE -> {
                    if (block.tableRows.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = surfaceColor,
                            border = BorderStroke(1.dp, mutedColor.copy(alpha = 0.28f))
                        ) {
                            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                block.tableRows.forEachIndexed { rIdx, row ->
                                    Row(
                                        modifier = Modifier.background(
                                            if (rIdx == 0) accentColor.copy(alpha = 0.12f) else Color.Transparent
                                        )
                                    ) {
                                        row.forEach { cell ->
                                            Box(
                                                modifier = Modifier
                                                    .widthIn(min = 104.dp, max = 210.dp)
                                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                                            ) {
                                                Text(
                                                    text = cell,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal
                                                    ),
                                                    color = textColor
                                                )
                                            }
                                        }
                                    }
                                    if (rIdx < block.tableRows.lastIndex) {
                                        HorizontalDivider(thickness = 0.6.dp, color = mutedColor.copy(alpha = 0.22f))
                                    }
                                }
                            }
                        }
                    }
                }

                LunariBlockType.CHECKLIST -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (onToggleChecklistBlock != null) {
                                    Modifier.clickable { onToggleChecklistBlock(block.id, !block.checked) }
                                } else Modifier
                            )
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (block.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                            contentDescription = if (block.checked) "Selesai" else "Belum selesai",
                            tint = if (block.checked) accentColor else mutedColor,
                            modifier = Modifier.size(20.dp)
                        )
                        RichAnnotatedParagraph(
                            rawRichText = block.text,
                            fontFamily = entryFont,
                            fontSizeSp = baseFontSizeSp,
                            lineHeightSp = baseFontSizeSp * 1.55f,
                            textColor = if (block.checked) mutedColor else textColor,
                            isDark = isDark,
                            textDecoration = if (block.checked) TextDecoration.LineThrough else null,
                            textAlign = mapAlign(block.align),
                            searchQuery = searchQuery,
                            accentColor = accentColor,
                            modifier = Modifier.weight(1f),
                            onUrlClick = { url -> runCatching { uriHandler.openUri(url) } }
                        )
                    }
                }

                LunariBlockType.BULLET -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "•",
                            fontSize = (baseFontSizeSp + 2f).sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        RichAnnotatedParagraph(
                            rawRichText = block.text,
                            fontFamily = entryFont,
                            fontSizeSp = baseFontSizeSp,
                            lineHeightSp = baseFontSizeSp * 1.58f,
                            textColor = textColor,
                            isDark = isDark,
                            textAlign = mapAlign(block.align),
                            searchQuery = searchQuery,
                            accentColor = accentColor,
                            modifier = Modifier.weight(1f),
                            onUrlClick = { url -> runCatching { uriHandler.openUri(url) } }
                        )
                    }
                }

                LunariBlockType.NUMBERED -> {
                    numberedCounter++
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$numberedCounter.",
                            fontSize = baseFontSizeSp.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                        RichAnnotatedParagraph(
                            rawRichText = block.text,
                            fontFamily = entryFont,
                            fontSizeSp = baseFontSizeSp,
                            lineHeightSp = baseFontSizeSp * 1.58f,
                            textColor = textColor,
                            isDark = isDark,
                            textAlign = mapAlign(block.align),
                            searchQuery = searchQuery,
                            accentColor = accentColor,
                            modifier = Modifier.weight(1f),
                            onUrlClick = { url -> runCatching { uriHandler.openUri(url) } }
                        )
                    }
                }

                LunariBlockType.H1, LunariBlockType.H2, LunariBlockType.H3 -> {
                    val headingSize = when (block.type) {
                        LunariBlockType.H1 -> baseFontSizeSp + 8f
                        LunariBlockType.H2 -> baseFontSizeSp + 4.5f
                        else -> baseFontSizeSp + 2f
                    }
                    RichAnnotatedParagraph(
                        rawRichText = block.text,
                        fontFamily = PlayfairDisplayFamily,
                        fontSizeSp = headingSize,
                        lineHeightSp = headingSize * 1.32f,
                        textColor = textColor,
                        isDark = isDark,
                        fontWeight = FontWeight.Bold,
                        textAlign = mapAlign(block.align),
                        searchQuery = searchQuery,
                        accentColor = accentColor,
                        onUrlClick = { url -> runCatching { uriHandler.openUri(url) } }
                    )
                }

                LunariBlockType.PARAGRAPH -> {
                    val sizeSp = if (doc.fontId == "caveat") (baseFontSizeSp + 3f) else baseFontSizeSp
                    RichAnnotatedParagraph(
                        rawRichText = block.text,
                        fontFamily = entryFont,
                        fontSizeSp = sizeSp,
                        lineHeightSp = sizeSp * 1.65f,
                        textColor = textColor,
                        isDark = isDark,
                        textAlign = mapAlign(block.align),
                        searchQuery = searchQuery,
                        accentColor = accentColor,
                        enableDropCap = enableDropCapOnFirstParagraph && index == 0,
                        onUrlClick = { url -> runCatching { uriHandler.openUri(url) } }
                    )
                }
            }
        }

        // Render any collages attached to the entry that were not explicitly placed as COLLAGE blocks
        collages.filter { it.id !in usedCollageIds }.forEach { orphanCollage ->
            LunariCollageView(collage = orphanCollage)
        }
    }
}

private fun mapAlign(align: LunariTextAlign): TextAlign = when (align) {
    LunariTextAlign.START -> TextAlign.Start
    LunariTextAlign.CENTER -> TextAlign.Center
    LunariTextAlign.END -> TextAlign.End
    LunariTextAlign.JUSTIFY -> TextAlign.Justify
}

@Composable
private fun RichAnnotatedParagraph(
    rawRichText: String,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    lineHeightSp: Float,
    textColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    fontStyle: FontStyle? = null,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign = TextAlign.Start,
    searchQuery: String = "",
    accentColor: Color,
    enableDropCap: Boolean = false,
    onUrlClick: (String) -> Unit = {}
) {
    val parsed = remember(rawRichText) { RichTextCodec.decode(rawRichText) }
    val plain = parsed.plainText
    if (plain.isEmpty()) return

    val baseAnnotated: AnnotatedString = remember(parsed, textColor, isDark, fontSizeSp) {
        RichTextCodec.buildAnnotatedFromParsed(
            plainText = plain,
            spans = parsed.spans,
            defaultColor = textColor,
            preserveLightOnDark = isDark,
            baseFontSizeSp = fontSizeSp
        )
    }

    val decorated = remember(baseAnnotated, searchQuery, enableDropCap, fontSizeSp, accentColor) {
        buildAnnotatedString {
            append(baseAnnotated)
            if (enableDropCap && searchQuery.isBlank() && plain.trimStart().length > 1) {
                val firstCharIdx = plain.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                addStyle(
                    SpanStyle(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (fontSizeSp * 2.1f).sp
                    ),
                    start = firstCharIdx,
                    end = (firstCharIdx + 1).coerceAtMost(plain.length)
                )
            } else if (searchQuery.isNotBlank()) {
                val q = searchQuery.trim()
                var idx = 0
                while (idx < plain.length) {
                    val m = plain.indexOf(q, idx, ignoreCase = true)
                    if (m < 0) break
                    addStyle(
                        SpanStyle(
                            background = accentColor.copy(alpha = 0.28f),
                            fontWeight = FontWeight.SemiBold
                        ),
                        start = m,
                        end = m + q.length
                    )
                    idx = m + q.length
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    ClickableText(
        text = decorated,
        modifier = modifier.fillMaxWidth(),
        style = TextStyle(
            fontFamily = fontFamily,
            fontSize = fontSizeSp.sp,
            lineHeight = lineHeightSp.sp,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            textDecoration = textDecoration,
            textAlign = textAlign,
            color = textColor
        ),
        onClick = { offset ->
            decorated.getStringAnnotations(tag = "URL", start = offset, end = offset)
                .firstOrNull()?.let { onUrlClick(it.item) }
        }
    )
}

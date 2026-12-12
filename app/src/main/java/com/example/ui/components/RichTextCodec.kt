package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.ui.canvas.FreeformCanvasCodec
import com.example.ui.theme.*
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.math.max
import kotlin.math.min

data class WritingFontOption(
    val id: String,
    val label: String,
    val sample: String,
    val fontFamily: FontFamily
)

data class WritingColorOption(
    val hex: String,
    val label: String,
    val previewColor: Color
)

data class RichSpan(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val colorHex: String = "",
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val highlightHex: String = "",
    val fontSizeStep: Int = 0, // -1 = S, 0 = M, 1 = L, 2 = XL
    val linkUrl: String = ""
) {
    val isStyled: Boolean
        get() = bold ||
            italic ||
            colorHex.isNotBlank() ||
            underline ||
            strikethrough ||
            highlightHex.isNotBlank() ||
            fontSizeStep != 0 ||
            linkUrl.isNotBlank()

    val hasExtendedAttributes: Boolean
        get() = underline ||
            strikethrough ||
            highlightHex.isNotBlank() ||
            fontSizeStep != 0 ||
            linkUrl.isNotBlank()
}

data class ParsedRichText(
    val fontId: String = "lora",
    val plainText: String = "",
    val spans: List<RichSpan> = emptyList()
)

object RichTextCodec {

    private const val FONT_PREFIX = "[[mlu_font:"
    private const val FONT_SUFFIX = "]]"
    private val LEGACY_TAG_REGEX = Regex(
        """\[\[s:b=([01]),i=([01]),c=(#[0-9A-Fa-f]{6}|)]](.*?)\[\[/s]]""",
        RegexOption.DOT_MATCHES_ALL
    )
    private val EXTENDED_TAG_REGEX = Regex(
        """\[\[sx:([^]]+)]](.*?)\[\[/sx]]""",
        RegexOption.DOT_MATCHES_ALL
    )
    private val COMBINED_TAG_REGEX = Regex(
        """\[\[s:b=([01]),i=([01]),c=(#[0-9A-Fa-f]{6}|)]](.*?)\[\[/s]]|\[\[sx:([^]]+)]](.*?)\[\[/sx]]""",
        RegexOption.DOT_MATCHES_ALL
    )

    val fontOptions: List<WritingFontOption> = listOf(
        WritingFontOption("lora", "Lora Serif", "Aa", LoraFamily),
        WritingFontOption("playfair", "Playfair", "Aa", PlayfairDisplayFamily),
        WritingFontOption("garamond", "Garamond", "Aa", CormorantGaramondFamily),
        WritingFontOption("jakarta", "Modern Sans", "Aa", PlusJakartaSansFamily),
        WritingFontOption("mono", "Mesin Ketik", "Aa", JetBrainsMonoFamily),
        WritingFontOption("caveat", "Tulisan Tangan", "Aa", CaveatFamily)
    )

    val colorOptions: List<WritingColorOption> = listOf(
        WritingColorOption("", "Bawaan", Color(0xFF2B2D30)),
        WritingColorOption("#B84A39", "Terakota", Color(0xFFB84A39)),
        WritingColorOption("#2E6CA4", "Biru Laut", Color(0xFF2E6CA4)),
        WritingColorOption("#2F7A57", "Hijau Daun", Color(0xFF2F7A57)),
        WritingColorOption("#C7831C", "Kuning Oker", Color(0xFFC7831C)),
        WritingColorOption("#7D4BA1", "Ungu Senja", Color(0xFF7D4BA1)),
        WritingColorOption("#C9517A", "Mawar", Color(0xFFC9517A)),
        WritingColorOption("#EDE7DA", "Krem Terang", Color(0xFFEDE7DA))
    )

    val highlightOptions: List<WritingColorOption> = listOf(
        WritingColorOption("", "Hapus", Color.Transparent),
        WritingColorOption("#FFF176", "Stabilo", Color(0xFFFFF176)),
        WritingColorOption("#B9F6CA", "Mint", Color(0xFFB9F6CA)),
        WritingColorOption("#B3E5FC", "Langit", Color(0xFFB3E5FC)),
        WritingColorOption("#F8BBD0", "Mawar", Color(0xFFF8BBD0)),
        WritingColorOption("#FFE0B2", "Persik", Color(0xFFFFE0B2)),
        WritingColorOption("#E1BEE7", "Lavender", Color(0xFFE1BEE7))
    )

    fun fontOptionById(fontId: String): WritingFontOption {
        return fontOptions.firstOrNull { it.id == fontId } ?: fontOptions.first()
    }

    fun parseHexColor(hex: String): Color? {
        if (hex.isBlank()) return null
        return runCatching {
            Color(android.graphics.Color.parseColor(hex))
        }.getOrNull()
    }

    fun decode(raw: String): ParsedRichText {
        if (raw.isEmpty()) return ParsedRichText()
        if (FreeformCanvasCodec.isFreeformDocument(raw)) {
            return ParsedRichText(
                fontId = "jakarta",
                plainText = FreeformCanvasCodec.extractPlainText(raw),
                spans = emptyList()
            )
        }
        if (raw.startsWith(LunariDocumentCodec.DOC_PREFIX)) {
            val doc = LunariDocumentCodec.decodeDocument(raw)
            val joined = LunariDocumentCodec.extractPlainText(raw)
            return ParsedRichText(fontId = doc.fontId, plainText = joined, spans = emptyList())
        }
        var fontId = "lora"
        var content = raw
        if (content.startsWith(FONT_PREFIX)) {
            val endIdx = content.indexOf(FONT_SUFFIX)
            if (endIdx > FONT_PREFIX.length) {
                val parsedFont = content.substring(FONT_PREFIX.length, endIdx)
                if (fontOptions.any { it.id == parsedFont }) {
                    fontId = parsedFont
                }
                content = content.substring(endIdx + FONT_SUFFIX.length)
                if (content.startsWith("\n")) {
                    content = content.drop(1)
                }
            }
        }

        val sb = StringBuilder()
        val spans = mutableListOf<RichSpan>()
        var cursor = 0
        for (match in COMBINED_TAG_REGEX.findAll(content)) {
            if (match.range.first > cursor) {
                sb.append(content.substring(cursor, match.range.first))
            }
            if (match.groupValues[4].isNotEmpty() || match.value.startsWith("[[s:")) {
                val bold = match.groupValues[1] == "1"
                val italic = match.groupValues[2] == "1"
                val colorHex = match.groupValues[3]
                val innerText = match.groupValues[4]
                val start = sb.length
                sb.append(innerText)
                val end = sb.length
                if (end > start && (bold || italic || colorHex.isNotBlank())) {
                    spans.add(RichSpan(start = start, end = end, bold = bold, italic = italic, colorHex = colorHex))
                }
            } else {
                val attrText = match.groupValues[5]
                val innerText = match.groupValues[6]
                val attrs = parseExtendedAttributes(attrText)
                val start = sb.length
                sb.append(innerText)
                val end = sb.length
                val span = RichSpan(
                    start = start,
                    end = end,
                    bold = attrs["b"] == "1",
                    italic = attrs["i"] == "1",
                    colorHex = attrs["c"].orEmpty(),
                    underline = attrs["u"] == "1",
                    strikethrough = attrs["s"] == "1",
                    highlightHex = attrs["h"].orEmpty(),
                    fontSizeStep = attrs["sz"]?.toIntOrNull()?.coerceIn(-1, 2) ?: 0,
                    linkUrl = attrs["lnk"].orEmpty().let { encoded ->
                        if (encoded.isBlank()) "" else runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrDefault(encoded)
                    }
                )
                if (end > start && span.isStyled) {
                    spans.add(span)
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < content.length) {
            sb.append(content.substring(cursor))
        }
        return ParsedRichText(
            fontId = fontId,
            plainText = sb.toString(),
            spans = normalizeSpans(sb.length, spans)
        )
    }

    private fun parseExtendedAttributes(raw: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        raw.split(",").forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val key = part.substring(0, idx).trim()
                val value = part.substring(idx + 1).trim()
                map[key] = value
            }
        }
        return map
    }

    fun encode(fontId: String, plainText: String, spans: List<RichSpan>): String {
        val cleanSpans = normalizeSpans(plainText.length, spans)
        if (fontId == "lora" && cleanSpans.isEmpty()) {
            return plainText
        }
        val sb = StringBuilder()
        if (fontId != "lora") {
            sb.append(FONT_PREFIX).append(fontId).append(FONT_SUFFIX).append('\n')
        }
        var cursor = 0
        for (span in cleanSpans) {
            if (span.start > cursor) {
                sb.append(plainText.substring(cursor, span.start))
            }
            val slice = plainText.substring(span.start, span.end)
            if (span.isStyled) {
                if (!span.hasExtendedAttributes) {
                    sb.append("[[s:b=").append(if (span.bold) "1" else "0")
                        .append(",i=").append(if (span.italic) "1" else "0")
                        .append(",c=").append(span.colorHex)
                        .append("]]")
                        .append(slice)
                        .append("[[/s]]")
                } else {
                    val encodedLink = if (span.linkUrl.isBlank()) "" else runCatching {
                        URLEncoder.encode(span.linkUrl, "UTF-8")
                    }.getOrDefault(span.linkUrl)
                    sb.append("[[sx:b=").append(if (span.bold) "1" else "0")
                        .append(",i=").append(if (span.italic) "1" else "0")
                        .append(",u=").append(if (span.underline) "1" else "0")
                        .append(",s=").append(if (span.strikethrough) "1" else "0")
                        .append(",c=").append(span.colorHex)
                        .append(",h=").append(span.highlightHex)
                        .append(",sz=").append(span.fontSizeStep)
                        .append(",lnk=").append(encodedLink)
                        .append("]]")
                        .append(slice)
                        .append("[[/sx]]")
                }
            } else {
                sb.append(slice)
            }
            cursor = span.end
        }
        if (cursor < plainText.length) {
            sb.append(plainText.substring(cursor))
        }
        return sb.toString()
    }

    fun toPlainText(raw: String): String {
        if (FreeformCanvasCodec.isFreeformDocument(raw)) {
            return FreeformCanvasCodec.extractPlainText(raw)
        }
        if (raw.startsWith(LunariDocumentCodec.DOC_PREFIX)) {
            return LunariDocumentCodec.extractPlainText(raw)
        }
        return decode(raw).plainText
    }

    fun toAnnotatedString(
        raw: String,
        defaultColor: Color,
        preserveLightOnDark: Boolean = false
    ): AnnotatedString {
        val parsed = decode(raw)
        return buildAnnotatedFromParsed(parsed.plainText, parsed.spans, defaultColor, preserveLightOnDark)
    }

    fun buildAnnotatedFromParsed(
        plainText: String,
        spans: List<RichSpan>,
        defaultColor: Color,
        preserveLightOnDark: Boolean = false,
        baseFontSizeSp: Float = 16f
    ): AnnotatedString {
        val normalized = normalizeSpans(plainText.length, spans)
        return buildAnnotatedString {
            append(plainText)
            for (span in normalized) {
                val parsedColor = parseHexColor(span.colorHex)?.let { c ->
                    if (!preserveLightOnDark && span.colorHex.equals("#EDE7DA", ignoreCase = true) && isColorDark(defaultColor)) {
                        TerracottaDeep
                    } else {
                        c
                    }
                }
                val parsedHighlight = parseHexColor(span.highlightHex)?.let { h ->
                    val onDark = isColorDark(defaultColor).not()
                    h.copy(alpha = if (onDark) 0.42f else 0.78f)
                }
                val decorations = buildList {
                    if (span.underline || span.linkUrl.isNotBlank()) add(TextDecoration.Underline)
                    if (span.strikethrough) add(TextDecoration.LineThrough)
                }
                val stepSize = when (span.fontSizeStep) {
                    -1 -> (baseFontSizeSp * 0.84f).sp
                    1 -> (baseFontSizeSp * 1.18f).sp
                    2 -> (baseFontSizeSp * 1.42f).sp
                    else -> TextUnit.Unspecified
                }
                val resolvedColor = when {
                    span.linkUrl.isNotBlank() && parsedColor == null -> Color(0xFF2E6CA4)
                    parsedColor != null -> parsedColor
                    span.highlightHex.isNotBlank() && !isColorDark(defaultColor) -> Color(0xFF1E2228)
                    else -> defaultColor
                }
                addStyle(
                    style = SpanStyle(
                        fontWeight = if (span.bold) FontWeight.Bold else null,
                        fontStyle = if (span.italic) FontStyle.Italic else null,
                        color = resolvedColor,
                        background = parsedHighlight ?: Color.Unspecified,
                        textDecoration = if (decorations.isNotEmpty()) TextDecoration.combine(decorations) else null,
                        fontSize = stepSize
                    ),
                    start = span.start,
                    end = span.end
                )
                if (span.linkUrl.isNotBlank()) {
                    addStringAnnotation(
                        tag = "URL",
                        annotation = span.linkUrl,
                        start = span.start,
                        end = span.end
                    )
                }
            }
        }
    }

    private fun isColorDark(color: Color): Boolean {
        val lum = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
        return lum < 0.5f
    }

    fun normalizeSpans(textLength: Int, spans: List<RichSpan>): List<RichSpan> {
        if (textLength <= 0 || spans.isEmpty()) return emptyList()
        val points = sortedSetOf(0, textLength)
        for (s in spans) {
            val a = s.start.coerceIn(0, textLength)
            val b = s.end.coerceIn(0, textLength)
            if (b > a && s.isStyled) {
                points.add(a)
                points.add(b)
            }
        }
        val pts = points.toList()
        val merged = mutableListOf<RichSpan>()
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            if (b <= a) continue
            var bold = false
            var italic = false
            var colorHex = ""
            var underline = false
            var strikethrough = false
            var highlightHex = ""
            var fontSizeStep = 0
            var linkUrl = ""
            for (s in spans) {
                if (s.start <= a && s.end >= b) {
                    if (s.bold) bold = true
                    if (s.italic) italic = true
                    if (s.colorHex.isNotBlank()) colorHex = s.colorHex
                    if (s.underline) underline = true
                    if (s.strikethrough) strikethrough = true
                    if (s.highlightHex.isNotBlank()) highlightHex = s.highlightHex
                    if (s.fontSizeStep != 0) fontSizeStep = s.fontSizeStep
                    if (s.linkUrl.isNotBlank()) linkUrl = s.linkUrl
                }
            }
            val candidate = RichSpan(
                start = a,
                end = b,
                bold = bold,
                italic = italic,
                colorHex = colorHex,
                underline = underline,
                strikethrough = strikethrough,
                highlightHex = highlightHex,
                fontSizeStep = fontSizeStep,
                linkUrl = linkUrl
            )
            if (candidate.isStyled) {
                val last = merged.lastOrNull()
                if (last != null &&
                    last.end == a &&
                    last.bold == bold &&
                    last.italic == italic &&
                    last.colorHex == colorHex &&
                    last.underline == underline &&
                    last.strikethrough == strikethrough &&
                    last.highlightHex == highlightHex &&
                    last.fontSizeStep == fontSizeStep &&
                    last.linkUrl == linkUrl
                ) {
                    merged[merged.lastIndex] = last.copy(end = b)
                } else {
                    merged.add(candidate)
                }
            }
        }
        return merged
    }

    fun applyStyleToRange(
        textLength: Int,
        spans: List<RichSpan>,
        rangeStart: Int,
        rangeEnd: Int,
        setBold: Boolean? = null,
        setItalic: Boolean? = null,
        setColorHex: String? = null,
        setUnderline: Boolean? = null,
        setStrikethrough: Boolean? = null,
        setHighlightHex: String? = null,
        setFontSizeStep: Int? = null,
        setLinkUrl: String? = null
    ): List<RichSpan> {
        val start = min(rangeStart, rangeEnd).coerceIn(0, textLength)
        val end = max(rangeStart, rangeEnd).coerceIn(0, textLength)
        if (end <= start) return normalizeSpans(textLength, spans)

        val current = normalizeSpans(textLength, spans)
        val points = sortedSetOf(0, textLength, start, end)
        for (s in current) {
            points.add(s.start.coerceIn(0, textLength))
            points.add(s.end.coerceIn(0, textLength))
        }
        val pts = points.toList()
        val result = mutableListOf<RichSpan>()
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            if (b <= a) continue
            var bold = false
            var italic = false
            var colorHex = ""
            var underline = false
            var strikethrough = false
            var highlightHex = ""
            var fontSizeStep = 0
            var linkUrl = ""
            for (s in current) {
                if (s.start <= a && s.end >= b) {
                    bold = s.bold
                    italic = s.italic
                    colorHex = s.colorHex
                    underline = s.underline
                    strikethrough = s.strikethrough
                    highlightHex = s.highlightHex
                    fontSizeStep = s.fontSizeStep
                    linkUrl = s.linkUrl
                }
            }
            if (a >= start && b <= end) {
                if (setBold != null) bold = setBold
                if (setItalic != null) italic = setItalic
                if (setColorHex != null) colorHex = setColorHex
                if (setUnderline != null) underline = setUnderline
                if (setStrikethrough != null) strikethrough = setStrikethrough
                if (setHighlightHex != null) highlightHex = setHighlightHex
                if (setFontSizeStep != null) fontSizeStep = setFontSizeStep
                if (setLinkUrl != null) linkUrl = setLinkUrl
            }
            val candidate = RichSpan(
                start = a,
                end = b,
                bold = bold,
                italic = italic,
                colorHex = colorHex,
                underline = underline,
                strikethrough = strikethrough,
                highlightHex = highlightHex,
                fontSizeStep = fontSizeStep,
                linkUrl = linkUrl
            )
            if (candidate.isStyled) {
                result.add(candidate)
            }
        }
        return normalizeSpans(textLength, result)
    }

    fun updateSpansOnTextChange(
        oldText: String,
        newText: String,
        oldSpans: List<RichSpan>,
        activeBold: Boolean,
        activeItalic: Boolean,
        activeColorHex: String,
        activeUnderline: Boolean = false,
        activeStrikethrough: Boolean = false,
        activeHighlightHex: String = "",
        activeFontSizeStep: Int = 0
    ): List<RichSpan> {
        if (oldText == newText) return normalizeSpans(newText.length, oldSpans)
        var prefix = 0
        val minLen = min(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }
        var oldSuffix = oldText.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix && oldText[oldSuffix - 1] == newText[newSuffix - 1]) {
            oldSuffix--
            newSuffix--
        }
        val deletedCount = oldSuffix - prefix
        val insertedCount = newSuffix - prefix
        val delta = insertedCount - deletedCount

        val shifted = mutableListOf<RichSpan>()
        for (s in oldSpans) {
            when {
                s.end <= prefix -> shifted.add(s)
                s.start >= oldSuffix -> shifted.add(s.copy(start = s.start + delta, end = s.end + delta))
                else -> {
                    val newStart = if (s.start <= prefix) s.start else prefix + insertedCount
                    val newEnd = if (s.end >= oldSuffix) s.end + delta else prefix
                    if (newEnd > newStart) {
                        shifted.add(s.copy(start = newStart, end = newEnd))
                    }
                }
            }
        }
        val activeAny = activeBold ||
            activeItalic ||
            activeColorHex.isNotBlank() ||
            activeUnderline ||
            activeStrikethrough ||
            activeHighlightHex.isNotBlank() ||
            activeFontSizeStep != 0
        if (insertedCount > 0 && activeAny) {
            shifted.add(
                RichSpan(
                    start = prefix,
                    end = prefix + insertedCount,
                    bold = activeBold,
                    italic = activeItalic,
                    colorHex = activeColorHex,
                    underline = activeUnderline,
                    strikethrough = activeStrikethrough,
                    highlightHex = activeHighlightHex,
                    fontSizeStep = activeFontSizeStep
                )
            )
        }
        return normalizeSpans(newText.length, shifted)
    }
}

class RichTextVisualTransformation(
    private val spans: List<RichSpan>,
    private val defaultColor: Color,
    private val baseFontSizeSp: Float = 16f
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = RichTextCodec.buildAnnotatedFromParsed(
            plainText = text.text,
            spans = spans,
            defaultColor = defaultColor,
            preserveLightOnDark = false,
            baseFontSizeSp = baseFontSizeSp
        )
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

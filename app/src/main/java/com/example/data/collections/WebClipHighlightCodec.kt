package com.example.data.collections

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class WebClipHighlightColorOption(
    val label: String,
    val hex: String,
    val color: Color
)

data class WebClipHighlightSpan(
    val id: String = UUID.randomUUID().toString(),
    val startOffset: Int,
    val endOffset: Int,
    val colorHex: String
)

object WebClipHighlightCodec {

    val paletteOptions = listOf(
        WebClipHighlightColorOption("Kuning", "#FFF176", Color(0xFFFFF176)),
        WebClipHighlightColorOption("Biru", "#81D4FA", Color(0xFF81D4FA)),
        WebClipHighlightColorOption("Hijau", "#A5D6A7", Color(0xFFA5D6A7)),
        WebClipHighlightColorOption("Pink", "#F48FB1", Color(0xFFF48FB1))
    )

    fun parseColor(hex: String): Color {
        return runCatching { Color(android.graphics.Color.parseColor(hex)) }
            .getOrDefault(Color(0xFFFFF176))
    }

    fun decodeHighlights(json: String?): List<WebClipHighlightSpan> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val trimmed = json.trim()
            val arr = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> JSONObject(trimmed).optJSONArray("highlights") ?: JSONArray()
                else -> JSONArray()
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val start = obj.optInt("startOffset", -1)
                    val end = obj.optInt("endOffset", -1)
                    val color = obj.optString("colorHex", "").trim()
                    if (start >= 0 && end > start && color.isNotEmpty()) {
                        add(
                            WebClipHighlightSpan(
                                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                                startOffset = start,
                                endOffset = end,
                                colorHex = color
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeHighlights(spans: List<WebClipHighlightSpan>): String {
        val arr = JSONArray()
        spans.sortedBy { it.startOffset }.forEach { span ->
            if (span.endOffset > span.startOffset && span.colorHex.isNotBlank()) {
                arr.put(
                    JSONObject().apply {
                        put("id", span.id)
                        put("startOffset", span.startOffset)
                        put("endOffset", span.endOffset)
                        put("colorHex", span.colorHex)
                    }
                )
            }
        }
        return arr.toString()
    }

    fun buildHighlightedAnnotatedString(
        plainText: String,
        spans: List<WebClipHighlightSpan>
    ): AnnotatedString {
        return buildAnnotatedString {
            append(plainText)
            val len = plainText.length
            spans.forEach { span ->
                val s = span.startOffset.coerceIn(0, len)
                val e = span.endOffset.coerceIn(0, len)
                if (e > s) {
                    addStyle(
                        style = SpanStyle(
                            background = parseColor(span.colorHex).copy(alpha = 0.88f),
                            color = Color(0xFF0E1726),
                            fontWeight = FontWeight.Medium
                        ),
                        start = s,
                        end = e
                    )
                }
            }
        }
    }

    /**
     * Applies, updates, or clears a highlight range [start, end) without overlapping duplicates.
     * If [colorHex] is null/blank, matching/overlapping spans in [start, end) are erased.
     */
    fun applyOrEraseRange(
        existing: List<WebClipHighlightSpan>,
        start: Int,
        end: Int,
        colorHex: String?
    ): List<WebClipHighlightSpan> {
        if (end <= start) return existing
        val isExactSameColor = !colorHex.isNullOrBlank() && existing.any {
            it.startOffset == start && it.endOffset == end && it.colorHex.equals(colorHex, ignoreCase = true)
        }
        val filtered = existing.filterNot { span ->
            span.startOffset < end && span.endOffset > start
        }
        if (colorHex.isNullOrBlank() || isExactSameColor) {
            return filtered
        }
        return filtered + WebClipHighlightSpan(
            startOffset = start,
            endOffset = end,
            colorHex = colorHex
        )
    }

    fun extractUrls(body: String, tags: String): List<String> {
        val urlRegex = Regex("""https?://[^\s\n"'<>]+""", RegexOption.IGNORE_CASE)
        return (urlRegex.findAll(body).map { it.value } + urlRegex.findAll(tags).map { it.value })
            .map { it.trimEnd('.', ',', ';', ')') }
            .distinct()
            .toList()
    }
}

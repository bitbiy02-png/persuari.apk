package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Structured block model emitted by [parseLunariMarkdownBlocks].
 * Exposed internally for direct JVM unit testing of Markdown & streaming edge cases.
 */
sealed interface LunariMarkdownBlock {
    data class Heading(val level: Int, val text: String) : LunariMarkdownBlock
    data class Paragraph(val text: String) : LunariMarkdownBlock
    data class BulletItem(val text: String) : LunariMarkdownBlock
    data class NumberedItem(val number: String, val text: String) : LunariMarkdownBlock
    data class ReferenceCallout(val text: String, val isBlockquote: Boolean) : LunariMarkdownBlock
}

private val HEADING_REGEX = Regex("^(#{1,3})\\s+(.+)$")
private val BULLET_REGEX = Regex("^\\s*[*\\-•]\\s+(.+)$")
private val NUMBERED_REGEX = Regex("^\\s*(\\d+)[.)]\\s+(.+)$")
private val QUOTE_REGEX = Regex("^\\s*>\\s?(.*)$")
private val ISLAMIC_REFERENCE_REGEX = Regex(
    "(?:\\(\\s*(?:HR|QS)\\.\\s*[^)]+\\)|\\b(?:HR|QS)\\.\\s*[A-Za-z'’\\-\\s]+(?:no\\.|No\\.|\\d))",
    RegexOption.IGNORE_CASE
)

private val DefaultCalloutBg = Color(0xFFEEF4FF)
private val DefaultCalloutBorder = Color(0xFFD0E1FA)
private val DefaultCalloutAccent = Color(0xFF4277D6)
private val DefaultCodeBg = Color(0xFFE7EFFC)
private val DefaultCodeInk = Color(0xFF1F3C6E)

/**
 * Parses Lunari chat output into clean structured Markdown blocks.
 * Recognizes headings, bullet lists (`*`, `-`, `•`), numbered lists, blockquotes (`>`),
 * and calm reference callouts for hadith/Qur'an citations (`HR.`, `QS.`).
 */
fun parseLunariMarkdownBlocks(
    raw: String,
    isStreaming: Boolean = false
): List<LunariMarkdownBlock> {
    val normalized = raw
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .trim()
    if (normalized.isEmpty()) return emptyList()

    val lines = normalized.split('\n')
    val blocks = mutableListOf<LunariMarkdownBlock>()
    val paragraphBuffer = mutableListOf<String>()
    val quoteBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isEmpty()) return
        val combined = paragraphBuffer.joinToString("\n").trim()
        paragraphBuffer.clear()
        if (combined.isNotEmpty()) {
            val isIslamicCitation = ISLAMIC_REFERENCE_REGEX.containsMatchIn(combined)
            if (isIslamicCitation) {
                blocks += LunariMarkdownBlock.ReferenceCallout(combined, isBlockquote = false)
            } else {
                blocks += LunariMarkdownBlock.Paragraph(combined)
            }
        }
    }

    fun flushQuote() {
        if (quoteBuffer.isEmpty()) return
        val combined = quoteBuffer.joinToString("\n").trim()
        quoteBuffer.clear()
        if (combined.isNotEmpty()) {
            blocks += LunariMarkdownBlock.ReferenceCallout(combined, isBlockquote = true)
        }
    }

    for (rawLine in lines) {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty()) {
            flushQuote()
            flushParagraph()
            continue
        }

        // Ignore lone dangling bullet/hash marker while streaming before text arrives
        if (isStreaming && (trimmed == "*" || trimmed == "-" || trimmed == "#" || trimmed == "##" || trimmed == "###" || trimmed == ">")) {
            continue
        }

        val quoteMatch = QUOTE_REGEX.matchEntire(rawLine)
        if (quoteMatch != null) {
            flushParagraph()
            val content = quoteMatch.groupValues[1].trim()
            if (content.isNotEmpty()) quoteBuffer += content
            continue
        } else {
            flushQuote()
        }

        val headingMatch = HEADING_REGEX.matchEntire(trimmed)
        if (headingMatch != null) {
            flushParagraph()
            blocks += LunariMarkdownBlock.Heading(
                level = headingMatch.groupValues[1].length.coerceIn(1, 3),
                text = headingMatch.groupValues[2].trim()
            )
            continue
        }

        val bulletMatch = BULLET_REGEX.matchEntire(rawLine)
        if (bulletMatch != null) {
            flushParagraph()
            blocks += LunariMarkdownBlock.BulletItem(bulletMatch.groupValues[1].trim())
            continue
        }

        val numberedMatch = NUMBERED_REGEX.matchEntire(rawLine)
        if (numberedMatch != null) {
            flushParagraph()
            blocks += LunariMarkdownBlock.NumberedItem(
                number = numberedMatch.groupValues[1],
                text = numberedMatch.groupValues[2].trim()
            )
            continue
        }

        paragraphBuffer += trimmed
    }

    flushQuote()
    flushParagraph()
    return blocks
}

/**
 * Converts inline Markdown (`***bold italic***`, `**bold**`, `*italic*`, `` `code` ``)
 * into a clean [AnnotatedString] with zero leaked raw `*` or `` ` `` markers.
 * Gracefully handles unclosed trailing tokens while [isStreaming] is true.
 */
fun parseLunariInlineMarkdown(
    raw: String,
    isStreaming: Boolean = false,
    codeBackground: Color = DefaultCodeBg,
    codeInk: Color = DefaultCodeInk,
    accentBoldColor: Color? = null
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = raw.length
    var boldDepth = 0
    var italicDepth = 0

    fun activeStyle(): SpanStyle? {
        if (boldDepth == 0 && italicDepth == 0) return null
        return SpanStyle(
            fontWeight = if (boldDepth > 0) FontWeight.Bold else null,
            fontStyle = if (italicDepth > 0) FontStyle.Italic else null,
            color = if (boldDepth > 0 && accentBoldColor != null) accentBoldColor else Color.Unspecified
        )
    }

    fun appendStyled(text: String) {
        if (text.isEmpty()) return
        val style = activeStyle()
        if (style != null) {
            pushStyle(style)
            append(text)
            pop()
        } else {
            append(text)
        }
    }

    while (i < len) {
        // Inline code span `...`
        if (raw[i] == '`') {
            val end = raw.indexOf('`', startIndex = i + 1)
            if (end != -1) {
                val codeText = raw.substring(i + 1, end)
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBackground,
                        color = codeInk,
                        fontSize = 13.sp
                    )
                )
                append(codeText)
                pop()
                i = end + 1
                continue
            } else if (isStreaming) {
                val codeText = raw.substring(i + 1)
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBackground,
                        color = codeInk,
                        fontSize = 13.sp
                    )
                )
                append(codeText)
                pop()
                break
            } else {
                // Skip stray lone backtick
                i += 1
                continue
            }
        }

        // Triple asterisk ***bold italic***
        if (raw.startsWith("***", startIndex = i)) {
            val hasClosing = raw.indexOf("***", startIndex = i + 3) != -1
            if (boldDepth > 0 && italicDepth > 0) {
                boldDepth = (boldDepth - 1).coerceAtLeast(0)
                italicDepth = (italicDepth - 1).coerceAtLeast(0)
                i += 3
                continue
            } else if (hasClosing || isStreaming) {
                boldDepth += 1
                italicDepth += 1
                i += 3
                continue
            } else {
                // Stray unmatched marker
                i += 3
                continue
            }
        }

        // Double asterisk **bold**
        if (raw.startsWith("**", startIndex = i)) {
            val hasClosing = raw.indexOf("**", startIndex = i + 2) != -1
            if (boldDepth > 0) {
                boldDepth -= 1
                i += 2
                continue
            } else if (hasClosing || isStreaming) {
                boldDepth += 1
                i += 2
                continue
            } else {
                // Stray unmatched **: skip cleanly so raw asterisks never show in UI
                i += 2
                continue
            }
        }

        // Single asterisk *italic*
        if (raw[i] == '*') {
            val prevIsSpace = i == 0 || raw[i - 1].isWhitespace()
            val nextIsSpace = i + 1 >= len || raw[i + 1].isWhitespace()
            val isOpening = italicDepth == 0 && !nextIsSpace
            val isClosing = italicDepth > 0 && !prevIsSpace

            if (isClosing) {
                italicDepth -= 1
                i += 1
                continue
            } else if (isOpening) {
                val closingIdx = raw.indexOf('*', startIndex = i + 1)
                if (closingIdx != -1 || isStreaming) {
                    italicDepth += 1
                    i += 1
                    continue
                } else {
                    i += 1
                    continue
                }
            } else if (prevIsSpace && nextIsSpace) {
                appendStyled("*")
                i += 1
                continue
            } else {
                // Stray decorative asterisk next to text
                i += 1
                continue
            }
        }

        // Fast-path plain text run until next special token
        val start = i
        i += 1
        while (i < len && raw[i] != '*' && raw[i] != '`') {
            i += 1
        }
        appendStyled(raw.substring(start, i))
    }
}

/**
 * Streaming-safe Compose Markdown renderer tailored for Lunari's chat bubbles.
 * Renders headings, bold/italic spans, bullet & numbered lists, blockquotes,
 * and calm styled callouts for hadith/Qur'an references without raw `*` symbols.
 */
@Composable
fun LunariMarkdownText(
    text: String,
    isStreaming: Boolean,
    textColor: Color,
    modifier: Modifier = Modifier,
    baseFontSize: TextUnit = 14.sp,
    baseLineHeight: TextUnit = 21.sp,
    calloutBackground: Color = DefaultCalloutBg,
    calloutBorder: Color = DefaultCalloutBorder,
    calloutAccent: Color = DefaultCalloutAccent,
    codeBackground: Color = DefaultCodeBg,
    codeInk: Color = DefaultCodeInk
) {
    if (text.isBlank()) {
        Text(
            text = "...",
            style = MaterialTheme.typography.bodyMedium,
            color = textColor.copy(alpha = 0.72f),
            modifier = modifier
        )
        return
    }

    val blocks = remember(text, isStreaming) {
        parseLunariMarkdownBlocks(text, isStreaming = isStreaming)
    }

    Column(
        modifier = modifier.testTag("lunari_markdown_content"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is LunariMarkdownBlock.Heading -> {
                    val headingSize = when (block.level) {
                        1 -> (baseFontSize.value + 3f).sp
                        2 -> (baseFontSize.value + 2f).sp
                        else -> (baseFontSize.value + 1f).sp
                    }
                    val rendered = remember(block.text, isStreaming, codeBackground, codeInk) {
                        parseLunariInlineMarkdown(
                            raw = block.text,
                            isStreaming = isStreaming,
                            codeBackground = codeBackground,
                            codeInk = codeInk
                        )
                    }
                    Text(
                        text = rendered,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = headingSize,
                            lineHeight = (headingSize.value + 6f).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = textColor,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                is LunariMarkdownBlock.Paragraph -> {
                    val rendered = remember(block.text, isStreaming, codeBackground, codeInk) {
                        parseLunariInlineMarkdown(
                            raw = block.text,
                            isStreaming = isStreaming,
                            codeBackground = codeBackground,
                            codeInk = codeInk
                        )
                    }
                    Text(
                        text = rendered,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = baseFontSize,
                            lineHeight = baseLineHeight
                        ),
                        color = textColor
                    )
                }

                is LunariMarkdownBlock.BulletItem -> {
                    val rendered = remember(block.text, isStreaming, codeBackground, codeInk) {
                        parseLunariInlineMarkdown(
                            raw = block.text,
                            isStreaming = isStreaming,
                            codeBackground = codeBackground,
                            codeInk = codeInk
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp, start = 2.dp, end = 8.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(calloutAccent)
                        )
                        Text(
                            text = rendered,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = baseFontSize,
                                lineHeight = baseLineHeight
                            ),
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is LunariMarkdownBlock.NumberedItem -> {
                    val rendered = remember(block.text, isStreaming, codeBackground, codeInk) {
                        parseLunariInlineMarkdown(
                            raw = block.text,
                            isStreaming = isStreaming,
                            codeBackground = codeBackground,
                            codeInk = codeInk
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${block.number}.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = baseFontSize,
                                lineHeight = baseLineHeight,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = calloutAccent,
                            modifier = Modifier.width(22.dp)
                        )
                        Text(
                            text = rendered,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = baseFontSize,
                                lineHeight = baseLineHeight
                            ),
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is LunariMarkdownBlock.ReferenceCallout -> {
                    val rendered = remember(block.text, isStreaming, codeBackground, codeInk, calloutAccent) {
                        parseLunariInlineMarkdown(
                            raw = block.text,
                            isStreaming = isStreaming,
                            codeBackground = codeBackground,
                            codeInk = codeInk,
                            accentBoldColor = Color(0xFF173668)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = calloutBackground,
                        border = BorderStroke(0.9.dp, calloutBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lunari_reference_callout")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .fillMaxHeight()
                                    .background(calloutAccent)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = rendered,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = baseFontSize,
                                    lineHeight = (baseLineHeight.value + 1f).sp,
                                    fontStyle = if (block.isBlockquote) FontStyle.Italic else FontStyle.Normal
                                ),
                                color = textColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = 10.dp, bottom = 10.dp, end = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

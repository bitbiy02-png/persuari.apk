package com.example.data.collections

/**
 * Formats messy copied text from WebViews (Wikipedia, news sites, blogs, etc.) into
 * clean, readable prose paragraphs suitable for Persuari's Journal-style browser notes.
 */
object WebClipTextFormatter {

    private val standaloneUrlRegex = Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE)
    private val bulletPrefixRegex = Regex("""^([•\-*–]|\d+[.)])\s+""")

    // Wiki / encyclopedia footnote markers: [1], [12], [a], [sunting], [edit], [butuh rujukan], etc.
    private val citationBracketRegex = Regex(
        """\[\s*(\d{1,4}|[a-z]|sunting|edit|butuh rujukan|citation needed|rujukan\?|pranala nonaktif permanen|perlu rujukan|klarifikasi|verifikasi gagal)\s*]""",
        RegexOption.IGNORE_CASE
    )
    private val multiSpaceRegex = Regex("""[ \t\u00A0]+""")
    private val spaceBeforePunctRegex = Regex("""\s+([,.;:!?])""")
    private val missingSpaceAfterSentenceRegex = Regex("""([.!?])([A-Za-zÀ-ÿ])""")
    private val missingSpaceAfterCommaRegex = Regex("""([,;:])([A-Za-zÀ-ÿ])""")
    private val duplicateBlankLinesRegex = Regex("""\n{3,}""")

    fun isLegacyAttributionLine(
        trimmed: String,
        subtitle: String = "",
        isHeaderPosition: Boolean = false
    ): Boolean {
        if (trimmed.isBlank()) return false
        if (trimmed == "—" || trimmed == "--" || trimmed == "---") return true
        if (standaloneUrlRegex.matches(trimmed)) {
            return isHeaderPosition || trimmed.contains("wikipedia.", ignoreCase = true)
        }
        if (!isHeaderPosition) return false
        val lower = trimmed.lowercase()
        if (lower == "wikipedia" ||
            lower == "wikipedia bahasa indonesia" ||
            lower.endsWith(" - wikipedia") ||
            lower.endsWith(" — wikipedia") ||
            lower == "sumber penjelajahan web"
        ) {
            return true
        }
        val cleanSub = subtitle.trim().lowercase()
        if (cleanSub.isNotEmpty() && lower == cleanSub && trimmed.length <= 90) {
            return true
        }
        return false
    }

    /**
     * Cleans raw clipped web text into neat, comfortable-to-read sentences and paragraphs:
     * - strips wiki citation tags (`[1]`, `[sunting]`, `[butuh rujukan]`, etc.)
     * - removes legacy prepended attribution / bare Wikipedia URLs
     * - merges broken mid-sentence line wraps into smooth paragraphs
     * - preserves intentional paragraph breaks and bullet lists
     * - fixes punctuation spacing and normalizes quotes/spaces
     */
    fun formatForReading(raw: String, subtitle: String = ""): String {
        if (raw.isBlank()) return ""

        val normalized = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace('\u200B', ' ')
            .replace('\u00A0', ' ')

        val rawLines = normalized.split('\n')
        val paragraphs = mutableListOf<String>()
        val currentPara = StringBuilder()

        var expectHeaderLine = true
        var prevWasDivider = false

        fun flushParagraph() {
            val cleaned = cleanSentenceFlow(currentPara.toString())
            if (cleaned.isNotEmpty()) {
                paragraphs.add(cleaned)
            }
            currentPara.clear()
        }

        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()

            if (trimmed.isEmpty()) {
                flushParagraph()
                continue
            }

            if (trimmed == "—" || trimmed == "--" || trimmed == "---") {
                flushParagraph()
                prevWasDivider = true
                expectHeaderLine = true
                continue
            }

            val inHeader = expectHeaderLine || prevWasDivider
            if (isLegacyAttributionLine(trimmed, subtitle, inHeader)) {
                if (standaloneUrlRegex.matches(trimmed)) {
                    expectHeaderLine = false
                    prevWasDivider = false
                }
                continue
            }

            expectHeaderLine = false
            prevWasDivider = false

            // Preserve explicit list / bullet items on their own lines
            if (bulletPrefixRegex.containsMatchIn(trimmed)) {
                flushParagraph()
                val cleanedItem = cleanSentenceFlow(trimmed)
                if (cleanedItem.isNotEmpty()) {
                    paragraphs.add(cleanedItem)
                }
                continue
            }

            // Merge broken mid-sentence wraps smoothly inside the same paragraph
            if (currentPara.isNotEmpty()) {
                val lastChar = currentPara.last()
                if (lastChar == '-' && trimmed.firstOrNull()?.isLowerCase() == true) {
                    // Join hyphenated line break cleanly (e.g. "perkem-\nbangan" -> "perkembangan")
                    currentPara.deleteCharAt(currentPara.length - 1)
                } else if (!lastChar.isWhitespace()) {
                    currentPara.append(' ')
                }
            }
            currentPara.append(trimmed)
        }
        flushParagraph()

        return paragraphs
            .joinToString("\n\n")
            .replace(duplicateBlankLinesRegex, "\n\n")
            .trim()
    }

    private fun cleanSentenceFlow(input: String): String {
        if (input.isBlank()) return ""
        var text = input
            // Remove Wikipedia citation brackets and edit tags
            .replace(citationBracketRegex, "")
            // Remove stray vertical bars / copy debris at edges
            .trim(' ', '\t', '|', '•')
            // Collapse repeated whitespace
            .replace(multiSpaceRegex, " ")
            // Remove accidental spaces before punctuation
            .replace(spaceBeforePunctRegex, "$1")
            // Ensure readable spacing after commas / semicolons / colons (skip URLs & times)
            .replace(missingSpaceAfterCommaRegex) { match ->
                val punc = match.groupValues[1]
                val next = match.groupValues[2]
                "$punc $next"
            }
            // Fix glued sentence endings (e.g. "dunia.Ia" -> "dunia. Ia") while skipping common domains/extensions
            .replace(missingSpaceAfterSentenceRegex) { match ->
                val punc = match.groupValues[1]
                val next = match.groupValues[2]
                val idx = match.range.first
                val isLikelyDomainOrAbbrev = punc == "." && (next.firstOrNull()?.isLowerCase() == true) && idx > 0
                if (isLikelyDomainOrAbbrev) match.value else "$punc $next"
            }
            .replace(multiSpaceRegex, " ")
            .trim()

        // Guard common protocol pattern broken by colon spacing ("https: //")
        text = text
            .replace("https: //", "https://")
            .replace("http: //", "http://")

        // Ensure opening letter reads cleanly as a sentence
        if (text.isNotEmpty() && text.first().isLowerCase() && !text.startsWith("http")) {
            text = text.replaceFirstChar { it.titlecase() }
        }
        return text
    }
}

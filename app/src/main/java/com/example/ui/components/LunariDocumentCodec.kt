package com.example.ui.components

import com.example.ui.canvas.FreeformCanvasCodec
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class CollageLayoutType(
    val id: String,
    val label: String,
    val description: String
) {
    MAGAZINE("MAGAZINE", "Majalah", "Komposisi majalah asimetris"),
    MINIMAL_GRID("MINIMAL_GRID", "Grid Minimal", "Kotak seimbang rapi"),
    POLAROID("POLAROID", "Polaroid", "Bingkai foto berbingkai catatan"),
    FREEFORM_SCRAPBOOK("FREEFORM_SCRAPBOOK", "Scrapbook", "Kolase miring berlapis selotip"),
    VERTICAL_STACK("VERTICAL_STACK", "Tumpukan", "Alur vertikal bercerita");

    companion object {
        fun fromId(raw: String?): CollageLayoutType =
            entries.firstOrNull { it.id == raw } ?: MAGAZINE
    }
}

enum class CollageAlignment(val id: String, val label: String) {
    START("START", "Kiri"),
    CENTER("CENTER", "Tengah"),
    END("END", "Kanan");

    companion object {
        fun fromId(raw: String?): CollageAlignment =
            entries.firstOrNull { it.id == raw } ?: CENTER
    }
}

enum class CollageSizePreset(val id: String, val label: String, val widthFraction: Float, val heightDp: Int) {
    COMPACT("COMPACT", "Kecil", 0.72f, 180),
    MEDIUM("MEDIUM", "Sedang", 0.88f, 235),
    WIDE("WIDE", "Lebar", 1f, 290);

    companion object {
        fun fromId(raw: String?): CollageSizePreset =
            entries.firstOrNull { it.id == raw } ?: WIDE
    }
}

data class CollagePhotoItem(
    val id: String = UUID.randomUUID().toString(),
    val path: String,
    val caption: String = "",
    val rotationDeg: Float = 0f,
    val scale: Float = 1f
)

data class CollageBlockData(
    val id: String = UUID.randomUUID().toString(),
    val layout: CollageLayoutType = CollageLayoutType.MAGAZINE,
    val sizePreset: CollageSizePreset = CollageSizePreset.WIDE,
    val alignment: CollageAlignment = CollageAlignment.CENTER,
    val title: String = "",
    val photos: List<CollagePhotoItem> = emptyList()
)

data class CoverStyleConfig(
    val mode: String = "HOME", // "HOME" or "NOTE"
    val templateId: String = "none",
    val backgroundHex: String = "#A9C8EC",
    val gradientEndHex: String = "#DCEBFA",
    val imagePath: String = "",
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val showTitleOnCover: Boolean = true
) {
    val hasVisualCover: Boolean
        get() = imagePath.isNotBlank() || templateId != "none"
}

data class CoverTemplateOption(
    val id: String,
    val label: String,
    val startHex: String,
    val endHex: String,
    val accentHex: String
)

enum class LunariBlockType(val id: String, val label: String) {
    PARAGRAPH("PARAGRAPH", "Paragraf"),
    H1("H1", "Judul 1"),
    H2("H2", "Judul 2"),
    H3("H3", "Judul 3"),
    BULLET("BULLET", "Poin"),
    NUMBERED("NUMBERED", "Angka"),
    CHECKLIST("CHECKLIST", "Daftar Cek"),
    BLOCKQUOTE("BLOCKQUOTE", "Kutipan"),
    CALLOUT_NOTE("CALLOUT_NOTE", "Kartu NOTE"),
    DIVIDER("DIVIDER", "Pemisah"),
    CODE_BLOCK("CODE_BLOCK", "Kode"),
    TABLE("TABLE", "Tabel"),
    COLLAGE("COLLAGE", "Kolase");

    companion object {
        fun fromId(raw: String?): LunariBlockType =
            entries.firstOrNull { it.id == raw } ?: PARAGRAPH
    }
}

enum class LunariTextAlign(val id: String, val label: String) {
    START("START", "Kiri"),
    CENTER("CENTER", "Tengah"),
    END("END", "Kanan"),
    JUSTIFY("JUSTIFY", "Rata");

    companion object {
        fun fromId(raw: String?): LunariTextAlign =
            entries.firstOrNull { it.id == raw } ?: START
    }
}

data class LunariBlock(
    val id: String = UUID.randomUUID().toString(),
    val type: LunariBlockType = LunariBlockType.PARAGRAPH,
    val text: String = "", // RichTextCodec encoded span text
    val align: LunariTextAlign = LunariTextAlign.START,
    val checked: Boolean = false,
    val tableRows: List<List<String>> = emptyList(),
    val codeLanguage: String = "",
    val calloutLabel: String = "NOTE",
    val collageId: String = ""
)

data class LunariNoteDocument(
    val fontId: String = "lora",
    val blocks: List<LunariBlock> = emptyList()
)

object LunariDocumentCodec {

    const val DOC_PREFIX = "[[lunari_doc_v2]]"

    val coverTemplates: List<CoverTemplateOption> = listOf(
        CoverTemplateOption("none", "Tanpa Sampul", "#F3EFE8", "#ECE7DC", "#B84A39"),
        CoverTemplateOption("pastel_sky", "Biru Langit", "#92B6E4", "#DCEAF8", "#2B5B9A"),
        CoverTemplateOption("plaid_linen", "Tenun Pastel", "#B8CEE2", "#EFECE4", "#47698F"),
        CoverTemplateOption("mint_sage", "Mint Teduh", "#A9D3BF", "#E3F2EA", "#2D6D54"),
        CoverTemplateOption("warm_terracotta", "Senja Hangat", "#E7A98B", "#F9E7DD", "#A3452C"),
        CoverTemplateOption("lavender_mist", "Kabut Lilac", "#C6B6E8", "#ECE6F8", "#5E469C"),
        CoverTemplateOption("midnight_study", "Tinta Malam", "#222B3B", "#394862", "#9CC2F3")
    )

    fun parseCoverConfig(jsonStr: String?, fallbackImagePath: String = ""): CoverStyleConfig {
        if (jsonStr.isNullOrBlank()) {
            return if (fallbackImagePath.isNotBlank()) {
                CoverStyleConfig(
                    templateId = "custom_photo",
                    imagePath = fallbackImagePath
                )
            } else {
                CoverStyleConfig()
            }
        }
        return runCatching {
            val obj = JSONObject(jsonStr)
            val parsedImg = obj.optString("imagePath", "")
            val resolvedImg = parsedImg.ifBlank { fallbackImagePath }
            val templateId = obj.optString("templateId", if (resolvedImg.isNotBlank()) "custom_photo" else "none")
            CoverStyleConfig(
                mode = obj.optString("mode", "HOME"),
                templateId = templateId,
                backgroundHex = obj.optString("backgroundHex", "#A9C8EC"),
                gradientEndHex = obj.optString("gradientEndHex", "#DCEBFA"),
                imagePath = resolvedImg,
                scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(0.8f, 3f),
                offsetX = obj.optDouble("offsetX", 0.0).toFloat().coerceIn(-1f, 1f),
                offsetY = obj.optDouble("offsetY", 0.0).toFloat().coerceIn(-1f, 1f),
                showTitleOnCover = obj.optBoolean("showTitleOnCover", true)
            )
        }.getOrDefault(CoverStyleConfig(imagePath = fallbackImagePath))
    }

    fun serializeCoverConfig(config: CoverStyleConfig): String {
        if (!config.hasVisualCover && config.mode == "HOME" && config.scale == 1f && config.offsetX == 0f && config.offsetY == 0f) {
            return ""
        }
        return JSONObject().apply {
            put("mode", config.mode)
            put("templateId", config.templateId)
            put("backgroundHex", config.backgroundHex)
            put("gradientEndHex", config.gradientEndHex)
            put("imagePath", config.imagePath)
            put("scale", config.scale.toDouble())
            put("offsetX", config.offsetX.toDouble())
            put("offsetY", config.offsetY.toDouble())
            put("showTitleOnCover", config.showTitleOnCover)
        }.toString()
    }

    fun parseCollages(jsonStr: String?): List<CollageBlockData> {
        if (jsonStr.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val photosArr = obj.optJSONArray("photos") ?: JSONArray()
                    val photos = buildList {
                        for (j in 0 until photosArr.length()) {
                            val p = photosArr.getJSONObject(j)
                            val path = p.optString("path", "")
                            if (path.isNotBlank()) {
                                add(
                                    CollagePhotoItem(
                                        id = p.optString("id", UUID.randomUUID().toString()),
                                        path = path,
                                        caption = p.optString("caption", ""),
                                        rotationDeg = p.optDouble("rotationDeg", 0.0).toFloat(),
                                        scale = p.optDouble("scale", 1.0).toFloat()
                                    )
                                )
                            }
                        }
                    }
                    add(
                        CollageBlockData(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            layout = CollageLayoutType.fromId(obj.optString("layout")),
                            sizePreset = CollageSizePreset.fromId(obj.optString("sizePreset")),
                            alignment = CollageAlignment.fromId(obj.optString("alignment")),
                            title = obj.optString("title", ""),
                            photos = photos
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun serializeCollages(collages: List<CollageBlockData>): String {
        if (collages.isEmpty()) return ""
        val arr = JSONArray()
        collages.forEach { block ->
            val photosArr = JSONArray()
            block.photos.forEach { p ->
                photosArr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("path", p.path)
                        put("caption", p.caption)
                        put("rotationDeg", p.rotationDeg.toDouble())
                        put("scale", p.scale.toDouble())
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", block.id)
                    put("layout", block.layout.id)
                    put("sizePreset", block.sizePreset.id)
                    put("alignment", block.alignment.id)
                    put("title", block.title)
                    put("photos", photosArr)
                }
            )
        }
        return arr.toString()
    }

    fun decodeDocument(rawBody: String): LunariNoteDocument {
        if (rawBody.isBlank()) {
            return LunariNoteDocument(fontId = "lora", blocks = emptyList())
        }
        if (rawBody.startsWith(DOC_PREFIX)) {
            val jsonPart = rawBody.removePrefix(DOC_PREFIX).trimStart('\n', ' ')
            val parsedDoc = runCatching {
                val root = JSONObject(jsonPart)
                val fontId = root.optString("fontId", "lora").ifBlank { "lora" }
                val blocksArr = root.optJSONArray("blocks") ?: JSONArray()
                val blocks = buildList {
                    for (i in 0 until blocksArr.length()) {
                        val b = blocksArr.getJSONObject(i)
                        val rowsArr = b.optJSONArray("tableRows")
                        val tableRows = if (rowsArr != null) {
                            buildList {
                                for (r in 0 until rowsArr.length()) {
                                    val cellArr = rowsArr.getJSONArray(r)
                                    add(
                                        buildList {
                                            for (c in 0 until cellArr.length()) {
                                                add(cellArr.optString(c, ""))
                                            }
                                        }
                                    )
                                }
                            }
                        } else emptyList()
                        add(
                            LunariBlock(
                                id = b.optString("id", UUID.randomUUID().toString()),
                                type = LunariBlockType.fromId(b.optString("type")),
                                text = b.optString("text", ""),
                                align = LunariTextAlign.fromId(b.optString("align")),
                                checked = b.optBoolean("checked", false),
                                tableRows = tableRows,
                                codeLanguage = b.optString("codeLanguage", ""),
                                calloutLabel = b.optString("calloutLabel", "NOTE"),
                                collageId = b.optString("collageId", "")
                            )
                        )
                    }
                }
                LunariNoteDocument(fontId = fontId, blocks = blocks)
            }.getOrNull()
            if (parsedDoc != null) return parsedDoc
        }

        // Fallback: legacy RichTextCodec string -> single paragraph block preserving font & spans
        val legacyParsed = RichTextCodec.decode(rawBody)
        val normalizedBlockText = RichTextCodec.encode("lora", legacyParsed.plainText, legacyParsed.spans)
        return LunariNoteDocument(
            fontId = legacyParsed.fontId,
            blocks = if (legacyParsed.plainText.isEmpty() && legacyParsed.spans.isEmpty()) {
                emptyList()
            } else {
                listOf(LunariBlock(type = LunariBlockType.PARAGRAPH, text = normalizedBlockText))
            }
        )
    }

    fun encodeDocument(doc: LunariNoteDocument): String {
        val meaningfulBlocks = doc.blocks
        if (meaningfulBlocks.isEmpty()) {
            return if (doc.fontId == "lora") "" else DOC_PREFIX + JSONObject().apply {
                put("fontId", doc.fontId)
                put("blocks", JSONArray())
            }.toString()
        }
        // Keep clean plain-text / legacy rich-span compatibility when only 1 plain paragraph exists
        if (meaningfulBlocks.size == 1) {
            val single = meaningfulBlocks.first()
            if (single.type == LunariBlockType.PARAGRAPH && single.align == LunariTextAlign.START) {
                val parsedSingle = RichTextCodec.decode(single.text)
                return RichTextCodec.encode(doc.fontId, parsedSingle.plainText, parsedSingle.spans)
            }
        }
        val blocksArr = JSONArray()
        meaningfulBlocks.forEach { block ->
            val obj = JSONObject().apply {
                put("id", block.id)
                put("type", block.type.id)
                put("text", block.text)
                put("align", block.align.id)
                put("checked", block.checked)
                put("codeLanguage", block.codeLanguage)
                put("calloutLabel", block.calloutLabel)
                put("collageId", block.collageId)
                if (block.tableRows.isNotEmpty()) {
                    val tArr = JSONArray()
                    block.tableRows.forEach { row ->
                        val rArr = JSONArray()
                        row.forEach { cell -> rArr.put(cell) }
                        tArr.put(rArr)
                    }
                    put("tableRows", tArr)
                }
            }
            blocksArr.put(obj)
        }
        val root = JSONObject().apply {
            put("fontId", doc.fontId)
            put("blocks", blocksArr)
        }
        return "$DOC_PREFIX\n$root"
    }

    fun extractPlainText(rawBody: String): String {
        if (FreeformCanvasCodec.isFreeformDocument(rawBody)) {
            return FreeformCanvasCodec.extractPlainText(rawBody)
        }
        if (!rawBody.startsWith(DOC_PREFIX)) {
            return RichTextCodec.decode(rawBody).plainText
        }
        val doc = decodeDocument(rawBody)
        return doc.blocks.mapNotNull { block ->
            when (block.type) {
                LunariBlockType.DIVIDER -> "---"
                LunariBlockType.COLLAGE -> null
                LunariBlockType.TABLE -> block.tableRows.joinToString("\n") { row -> row.joinToString(" | ") }
                LunariBlockType.CHECKLIST -> {
                    val mark = if (block.checked) "[x]" else "[ ]"
                    "$mark ${RichTextCodec.decode(block.text).plainText}"
                }
                LunariBlockType.CALLOUT_NOTE -> "${block.calloutLabel}: ${RichTextCodec.decode(block.text).plainText}"
                else -> RichTextCodec.decode(block.text).plainText
            }?.takeIf { it.isNotBlank() }
        }.joinToString("\n")
    }

    fun wordCount(plainText: String): Int {
        if (plainText.isBlank()) return 0
        return plainText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }

    fun charCount(plainText: String): Int = plainText.length
}

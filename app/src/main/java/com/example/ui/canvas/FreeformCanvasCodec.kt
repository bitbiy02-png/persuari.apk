package com.example.ui.canvas

import com.example.ui.components.LunariBlockType
import com.example.ui.components.LunariDocumentCodec
import com.example.ui.components.RichTextCodec
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object FreeformCanvasCodec {

    const val FREEFORM_PREFIX = "[[lunari_freeform_v1]]"

    fun isFreeformDocument(rawBody: String?): Boolean {
        if (rawBody.isNullOrBlank()) return false
        return rawBody.trimStart().startsWith(FREEFORM_PREFIX)
    }

    fun encode(doc: FreeformCanvasDocument): String {
        val elementsArr = JSONArray()
        doc.elements.sortedBy { it.zIndex }.forEach { el ->
            val obj = JSONObject().apply {
                put("id", el.id)
                put("x", el.x.toDouble())
                put("y", el.y.toDouble())
                put("width", el.width.toDouble())
                put("height", el.height.toDouble())
                put("rotationDegrees", el.rotationDegrees.toDouble())
                put("zIndex", el.zIndex)
            }
            when (el) {
                is TextElement -> {
                    obj.put("kind", "text")
                    obj.put("text", el.text)
                    obj.put("fontSizeSp", el.fontSizeSp.toDouble())
                    obj.put("colorHex", el.colorHex)
                    obj.put("highlightHex", el.highlightHex)
                    obj.put("isBold", el.isBold)
                    obj.put("isItalic", el.isItalic)
                    obj.put("isUnderline", el.isUnderline)
                    obj.put("alignment", el.alignment.id)
                    obj.put("fontId", el.fontId)
                }

                is ImageElement -> {
                    obj.put("kind", "image")
                    obj.put("imagePath", el.imagePath)
                    obj.put("cropLeft", el.cropLeft.toDouble())
                    obj.put("cropTop", el.cropTop.toDouble())
                    obj.put("cropRight", el.cropRight.toDouble())
                    obj.put("cropBottom", el.cropBottom.toDouble())
                    obj.put("caption", el.caption)
                }

                is DrawingElement -> {
                    obj.put("kind", "drawing")
                    val strokesArr = JSONArray()
                    el.strokes.forEach { stroke ->
                        val ptsArr = JSONArray()
                        stroke.points.forEach { pt ->
                            ptsArr.put(JSONObject().apply {
                                put("x", pt.x.toDouble())
                                put("y", pt.y.toDouble())
                            })
                        }
                        strokesArr.put(JSONObject().apply {
                            put("id", stroke.id)
                            put("colorHex", stroke.colorHex)
                            put("strokeWidth", stroke.strokeWidth.toDouble())
                            put("alpha", stroke.alpha.toDouble())
                            put("isHighlighter", stroke.isHighlighter)
                            put("points", ptsArr)
                        })
                    }
                    obj.put("strokes", strokesArr)
                }

                is StickerElement -> {
                    obj.put("kind", "sticker")
                    obj.put("stickerKey", el.stickerKey)
                    obj.put("tintHex", el.tintHex)
                }

                is NoteCardElement -> {
                    obj.put("kind", "note_card")
                    obj.put("title", el.title)
                    obj.put("body", el.body)
                    obj.put("cardColorHex", el.cardColorHex)
                    obj.put("accentColorHex", el.accentColorHex)
                }
            }
            elementsArr.put(obj)
        }

        val root = JSONObject().apply {
            put("version", doc.version)
            put("canvasWidth", doc.canvasWidth.toDouble())
            put("canvasHeight", doc.canvasHeight.toDouble())
            put("paperStyle", doc.paperStyle.id)
            put("elements", elementsArr)
        }
        return "$FREEFORM_PREFIX\n$root"
    }

    fun decode(rawBody: String?, fallbackCollagesJson: String = ""): FreeformCanvasDocument {
        if (rawBody.isNullOrBlank()) {
            val migratedCollages = migrateCollagePhotosOnly(fallbackCollagesJson, startY = 80f)
            return FreeformCanvasDocument(elements = migratedCollages)
        }
        val trimmed = rawBody.trimStart()
        if (trimmed.startsWith(FREEFORM_PREFIX)) {
            val jsonStr = trimmed.removePrefix(FREEFORM_PREFIX).trimStart('\n', ' ')
            val parsed = runCatching {
                val root = JSONObject(jsonStr)
                val elementsArr = root.optJSONArray("elements") ?: JSONArray()
                val decodedElements = buildList {
                    for (i in 0 until elementsArr.length()) {
                        val obj = elementsArr.optJSONObject(i) ?: continue
                        val kind = obj.optString("kind", "")
                        val id = obj.optString("id", UUID.randomUUID().toString())
                        val x = obj.optDouble("x", 80.0).toFloat()
                        val y = obj.optDouble("y", 80.0).toFloat()
                        val width = obj.optDouble("width", 320.0).toFloat().coerceAtLeast(48f)
                        val height = obj.optDouble("height", 120.0).toFloat().coerceAtLeast(40f)
                        val rotation = obj.optDouble("rotationDegrees", 0.0).toFloat()
                        val zIndex = obj.optInt("zIndex", i)

                        when (kind) {
                            "text" -> add(
                                TextElement(
                                    id = id,
                                    x = x,
                                    y = y,
                                    width = width,
                                    height = height,
                                    rotationDegrees = rotation,
                                    zIndex = zIndex,
                                    text = obj.optString("text", ""),
                                    fontSizeSp = obj.optDouble("fontSizeSp", 18.0).toFloat().coerceIn(11f, 52f),
                                    colorHex = obj.optString("colorHex", "#F2F4F8"),
                                    highlightHex = obj.optString("highlightHex", ""),
                                    isBold = obj.optBoolean("isBold", false),
                                    isItalic = obj.optBoolean("isItalic", false),
                                    isUnderline = obj.optBoolean("isUnderline", false),
                                    alignment = CanvasTextAlignment.fromId(obj.optString("alignment")),
                                    fontId = obj.optString("fontId", "jakarta")
                                )
                            )

                            "image" -> {
                                val path = obj.optString("imagePath", "")
                                if (path.isNotBlank()) {
                                    add(
                                        ImageElement(
                                            id = id,
                                            x = x,
                                            y = y,
                                            width = width,
                                            height = height,
                                            rotationDegrees = rotation,
                                            zIndex = zIndex,
                                            imagePath = path,
                                            cropLeft = obj.optDouble("cropLeft", 0.0).toFloat().coerceIn(0f, 0.9f),
                                            cropTop = obj.optDouble("cropTop", 0.0).toFloat().coerceIn(0f, 0.9f),
                                            cropRight = obj.optDouble("cropRight", 1.0).toFloat().coerceIn(0.1f, 1f),
                                            cropBottom = obj.optDouble("cropBottom", 1.0).toFloat().coerceIn(0.1f, 1f),
                                            caption = obj.optString("caption", "")
                                        )
                                    )
                                }
                            }

                            "drawing" -> {
                                val strokesArr = obj.optJSONArray("strokes") ?: JSONArray()
                                val strokes = buildList {
                                    for (s in 0 until strokesArr.length()) {
                                        val sObj = strokesArr.optJSONObject(s) ?: continue
                                        val ptsArr = sObj.optJSONArray("points") ?: JSONArray()
                                        val pts = buildList {
                                            for (p in 0 until ptsArr.length()) {
                                                val pObj = ptsArr.optJSONObject(p) ?: continue
                                                add(
                                                    CanvasPoint(
                                                        x = pObj.optDouble("x", 0.0).toFloat(),
                                                        y = pObj.optDouble("y", 0.0).toFloat()
                                                    )
                                                )
                                            }
                                        }
                                        if (pts.isNotEmpty()) {
                                            add(
                                                CanvasStroke(
                                                    id = sObj.optString("id", UUID.randomUUID().toString()),
                                                    points = pts,
                                                    colorHex = sObj.optString("colorHex", "#F2F4F8"),
                                                    strokeWidth = sObj.optDouble("strokeWidth", 6.0).toFloat().coerceIn(1.5f, 48f),
                                                    alpha = sObj.optDouble("alpha", 1.0).toFloat().coerceIn(0.1f, 1f),
                                                    isHighlighter = sObj.optBoolean("isHighlighter", false)
                                                )
                                            )
                                        }
                                    }
                                }
                                if (strokes.isNotEmpty()) {
                                    add(
                                        DrawingElement(
                                            id = id,
                                            x = x,
                                            y = y,
                                            width = width,
                                            height = height,
                                            rotationDegrees = rotation,
                                            zIndex = zIndex,
                                            strokes = strokes
                                        )
                                    )
                                }
                            }

                            "sticker" -> add(
                                StickerElement(
                                    id = id,
                                    x = x,
                                    y = y,
                                    width = width,
                                    height = height,
                                    rotationDegrees = rotation,
                                    zIndex = zIndex,
                                    stickerKey = obj.optString("stickerKey", "sparkle"),
                                    tintHex = obj.optString("tintHex", "#FBBF24")
                                )
                            )

                            "note_card" -> add(
                                NoteCardElement(
                                    id = id,
                                    x = x,
                                    y = y,
                                    width = width,
                                    height = height,
                                    rotationDegrees = rotation,
                                    zIndex = zIndex,
                                    title = obj.optString("title", "Catatan"),
                                    body = obj.optString("body", ""),
                                    cardColorHex = obj.optString("cardColorHex", "#1B283C"),
                                    accentColorHex = obj.optString("accentColorHex", "#60A5FA")
                                )
                            )
                        }
                    }
                }
                FreeformCanvasDocument(
                    version = root.optInt("version", 1),
                    canvasWidth = root.optDouble("canvasWidth", 2400.0).toFloat().coerceAtLeast(1200f),
                    canvasHeight = root.optDouble("canvasHeight", 3200.0).toFloat().coerceAtLeast(1600f),
                    paperStyle = CanvasPaperStyle.fromId(root.optString("paperStyle")),
                    elements = decodedElements.sortedBy { it.zIndex }
                )
            }.getOrNull()
            if (parsed != null) return parsed
        }

        // Legacy migration: convert structured blocks or plain/rich text into freeform canvas elements
        return migrateLegacyBody(rawBody, fallbackCollagesJson)
    }

    private fun migrateLegacyBody(rawBody: String, fallbackCollagesJson: String): FreeformCanvasDocument {
        val elements = mutableListOf<CanvasElement>()
        var cursorY = 72f
        var z = 0

        if (rawBody.startsWith(LunariDocumentCodec.DOC_PREFIX)) {
            val doc = LunariDocumentCodec.decodeDocument(rawBody)
            doc.blocks.forEach { block ->
                val plain = RichTextCodec.decode(block.text).plainText.trim()
                when (block.type) {
                    LunariBlockType.CALLOUT_NOTE -> {
                        if (plain.isNotBlank()) {
                            elements.add(
                                NoteCardElement(
                                    x = 64f,
                                    y = cursorY,
                                    width = 460f,
                                    height = 170f,
                                    zIndex = z++,
                                    title = block.calloutLabel.ifBlank { "NOTE" },
                                    body = plain
                                )
                            )
                            cursorY += 196f
                        }
                    }

                    LunariBlockType.TABLE -> {
                        val tableText = block.tableRows.joinToString("\n") { it.joinToString("  |  ") }
                        if (tableText.isNotBlank()) {
                            val estHeight = (68f + block.tableRows.size * 34f).coerceAtLeast(110f)
                            elements.add(
                                TextElement(
                                    x = 64f,
                                    y = cursorY,
                                    width = 500f,
                                    height = estHeight,
                                    zIndex = z++,
                                    text = tableText,
                                    fontSizeSp = 15f,
                                    fontId = "mono"
                                )
                            )
                            cursorY += estHeight + 24f
                        }
                    }

                    else -> {
                        if (plain.isNotBlank()) {
                            val isHeading = block.type in setOf(LunariBlockType.H1, LunariBlockType.H2, LunariBlockType.H3)
                            val fontSize = when (block.type) {
                                LunariBlockType.H1 -> 28f
                                LunariBlockType.H2 -> 23f
                                LunariBlockType.H3 -> 20f
                                else -> 17f
                            }
                            val lines = (plain.length / 38 + plain.count { it == '\n' } + 1).coerceAtLeast(1)
                            val estHeight = (lines * fontSize * 1.6f + 36f).coerceIn(84f, 480f)
                            elements.add(
                                TextElement(
                                    x = 64f,
                                    y = cursorY,
                                    width = 500f,
                                    height = estHeight,
                                    zIndex = z++,
                                    text = plain,
                                    fontSizeSp = fontSize,
                                    isBold = isHeading,
                                    isItalic = block.type == LunariBlockType.BLOCKQUOTE,
                                    fontId = doc.fontId
                                )
                            )
                            cursorY += estHeight + 20f
                        }
                    }
                }
            }
        } else {
            val parsed = RichTextCodec.decode(rawBody)
            val plain = parsed.plainText.trim()
            if (plain.isNotBlank()) {
                val lines = (plain.length / 36 + plain.count { it == '\n' } + 1).coerceAtLeast(1)
                val estHeight = (lines * 28f + 48f).coerceIn(110f, 640f)
                elements.add(
                    TextElement(
                        x = 64f,
                        y = cursorY,
                        width = 520f,
                        height = estHeight,
                        zIndex = z++,
                        text = plain,
                        fontSizeSp = 18f,
                        fontId = parsed.fontId
                    )
                )
                cursorY += estHeight + 24f
            }
        }

        val collageImages = migrateCollagePhotosOnly(fallbackCollagesJson, startY = cursorY, startZ = z)
        elements.addAll(collageImages)
        return FreeformCanvasDocument(elements = elements)
    }

    private fun migrateCollagePhotosOnly(
        collagesJson: String,
        startY: Float,
        startZ: Int = 0
    ): List<CanvasElement> {
        val collages = LunariDocumentCodec.parseCollages(collagesJson)
        if (collages.isEmpty()) return emptyList()
        var y = startY
        var x = 64f
        var z = startZ
        val list = mutableListOf<CanvasElement>()
        collages.forEach { block ->
            block.photos.forEach { photo ->
                list.add(
                    ImageElement(
                        x = x,
                        y = y,
                        width = 300f,
                        height = 240f,
                        rotationDegrees = photo.rotationDeg,
                        zIndex = z++,
                        imagePath = photo.path,
                        caption = photo.caption
                    )
                )
                x += 320f
                if (x > 720f) {
                    x = 64f
                    y += 270f
                }
            }
        }
        return list
    }

    fun extractPlainText(rawBody: String?): String {
        if (!isFreeformDocument(rawBody)) return ""
        val doc = decode(rawBody)
        return doc.elements
            .sortedWith(compareBy<CanvasElement> { it.y }.thenBy { it.x })
            .mapNotNull { el ->
                when (el) {
                    is TextElement -> el.text.trim().takeIf { it.isNotBlank() }
                    is NoteCardElement -> listOf(el.title.trim(), el.body.trim())
                        .filter { it.isNotBlank() }
                        .joinToString(": ")
                        .takeIf { it.isNotBlank() }
                    is ImageElement -> el.caption.trim().takeIf { it.isNotBlank() }
                    else -> null
                }
            }
            .joinToString("\n")
    }
}

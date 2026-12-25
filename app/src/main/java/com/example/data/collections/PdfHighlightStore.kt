package com.example.data.collections

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

enum class PdfStabiloColor(
    val id: String,
    val label: String,
    val colorArgb: Long
) {
    YELLOW("yellow", "Kuning", 0xFFFFEB3BL),
    GREEN("green", "Hijau", 0xFF69F0AEL),
    BLUE("blue", "Biru", 0xFF40C4FFL),
    PINK("pink", "Pink", 0xFFFF80ABL)
}

enum class PdfStabiloWidth(
    val id: String,
    val label: String,
    val widthRatio: Float
) {
    MEDIUM("medium", "Tipis", 0.017f),
    BROAD("broad", "Lebar", 0.029f)
}

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class PdfHighlightStroke(
    val colorArgb: Long,
    val widthRatio: Float = PdfStabiloWidth.BROAD.widthRatio,
    val points: List<NormalizedPoint>
)

object PdfHighlightStore {
    fun storageKey(pdfKey: String, pageIndex: Int): String =
        "pdf_highlights_${pdfKey}_p$pageIndex"

    fun serialize(strokes: List<PdfHighlightStroke>): String {
        val array = JSONArray()
        strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            val obj = JSONObject()
            obj.put("c", stroke.colorArgb)
            obj.put("w", stroke.widthRatio.toDouble())
            val ptsArray = JSONArray()
            stroke.points.forEach { pt ->
                val pair = JSONArray()
                pair.put(pt.x.coerceIn(0f, 1f).toDouble())
                pair.put(pt.y.coerceIn(0f, 1f).toDouble())
                ptsArray.put(pair)
            }
            obj.put("pts", ptsArray)
            array.put(obj)
        }
        return array.toString()
    }

    fun parse(raw: String?): List<PdfHighlightStroke> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val colorArgb = obj.optLong("c", PdfStabiloColor.YELLOW.colorArgb)
                    val widthRatio = obj.optDouble("w", PdfStabiloWidth.BROAD.widthRatio.toDouble())
                        .toFloat()
                        .coerceIn(0.006f, 0.08f)
                    val ptsArray = obj.optJSONArray("pts") ?: continue
                    val points = buildList {
                        for (j in 0 until ptsArray.length()) {
                            val pair = ptsArray.optJSONArray(j) ?: continue
                            if (pair.length() < 2) continue
                            val x = pair.optDouble(0, -1.0).toFloat()
                            val y = pair.optDouble(1, -1.0).toFloat()
                            if (x in 0f..1f && y in 0f..1f) {
                                add(NormalizedPoint(x, y))
                            }
                        }
                    }
                    if (points.isNotEmpty()) {
                        add(
                            PdfHighlightStroke(
                                colorArgb = colorArgb,
                                widthRatio = widthRatio,
                                points = points
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun loadPageStrokes(
        prefs: SharedPreferences,
        pdfKey: String,
        pageIndex: Int
    ): List<PdfHighlightStroke> {
        val raw = prefs.getString(storageKey(pdfKey, pageIndex), null)
        return parse(raw)
    }

    fun savePageStrokes(
        prefs: SharedPreferences,
        pdfKey: String,
        pageIndex: Int,
        strokes: List<PdfHighlightStroke>
    ) {
        val key = storageKey(pdfKey, pageIndex)
        if (strokes.isEmpty()) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putString(key, serialize(strokes)).apply()
        }
    }
}

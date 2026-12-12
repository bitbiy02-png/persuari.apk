package com.example.ai

import android.content.Context

data class BubblePositionNormalized(
    val xFraction: Float = 1f,
    val yFraction: Float = 0.72f,
    val edge: BubbleHorizontalEdge = BubbleHorizontalEdge.RIGHT
)

/**
 * Persists the floating Live Call bubble normalized coordinates and docked edge
 * across screen rotations, navigation changes, and app restarts.
 */
object LunariBubblePositionStore {
    private const val PREFS_NAME = "lunari_floating_bubble_prefs"
    private const val KEY_X_FRACTION = "bubble_x_fraction"
    private const val KEY_Y_FRACTION = "bubble_y_fraction"
    private const val KEY_EDGE = "bubble_edge"

    fun load(context: Context): BubblePositionNormalized {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val edgeName = prefs.getString(KEY_EDGE, BubbleHorizontalEdge.RIGHT.name)
        val edge = runCatching { BubbleHorizontalEdge.valueOf(edgeName ?: "") }
            .getOrDefault(BubbleHorizontalEdge.RIGHT)
        val defaultX = if (edge == BubbleHorizontalEdge.LEFT) 0f else 1f
        return BubblePositionNormalized(
            xFraction = prefs.getFloat(KEY_X_FRACTION, defaultX).coerceIn(0f, 1f),
            yFraction = prefs.getFloat(KEY_Y_FRACTION, 0.72f).coerceIn(0f, 1f),
            edge = edge
        )
    }

    fun save(context: Context, position: BubblePositionNormalized) {
        val clamped = BubblePositionNormalized(
            xFraction = position.xFraction.coerceIn(0f, 1f),
            yFraction = position.yFraction.coerceIn(0f, 1f),
            edge = position.edge
        )
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_X_FRACTION, clamped.xFraction)
            .putFloat(KEY_Y_FRACTION, clamped.yFraction)
            .putString(KEY_EDGE, clamped.edge.name)
            .apply()
    }

    fun clear(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    fun computeSnappedEdge(currentX: Float, minX: Float, maxX: Float): BubbleHorizontalEdge {
        val midX = (minX + maxX) * 0.5f
        return if (currentX <= midX) BubbleHorizontalEdge.LEFT else BubbleHorizontalEdge.RIGHT
    }

    fun computeNormalized(
        xPx: Float,
        yPx: Float,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float,
        edge: BubbleHorizontalEdge
    ): BubblePositionNormalized {
        val xSpan = (maxX - minX).coerceAtLeast(1f)
        val ySpan = (maxY - minY).coerceAtLeast(1f)
        return BubblePositionNormalized(
            xFraction = ((xPx - minX) / xSpan).coerceIn(0f, 1f),
            yFraction = ((yPx - minY) / ySpan).coerceIn(0f, 1f),
            edge = edge
        )
    }

    fun resolvePx(
        normalized: BubblePositionNormalized,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float
    ): Pair<Float, Float> {
        val targetX = if (normalized.edge == BubbleHorizontalEdge.LEFT) minX else maxX
        val ySpan = (maxY - minY).coerceAtLeast(0f)
        val targetY = (minY + normalized.yFraction.coerceIn(0f, 1f) * ySpan).coerceIn(minY, maxOf(minY, maxY))
        return targetX to targetY
    }
}

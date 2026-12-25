package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.ui.components.BoundedAsyncImage
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight, cached static atmospheric backdrop driven by the active Theme Studio configuration.
 * Uses drawWithCache so illustrations are pre-compiled on resize and impose near-zero CPU/GPU load
 * during scrolling, complying with Part 5 performance rules.
 */
@Composable
fun ThemeAtmosphereBackdrop(
    modifier: Modifier = Modifier,
    theme: UniverseThemeDefinition = LocalUniverseActiveTheme.current,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(theme.backgroundColor, theme.backgroundSecondaryColor)
                )
            )
    ) {
        when (theme.backgroundMode) {
            ThemeBackgroundMode.SOLID -> {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(theme.backgroundColor)
                )
            }

            ThemeBackgroundMode.GRADIENT -> {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    theme.backgroundColor,
                                    theme.backgroundSecondaryColor
                                )
                            )
                        )
                )
            }

            ThemeBackgroundMode.CUSTOM_IMAGE -> {
                val imageFile = remember(theme.customImagePath) {
                    theme.customImagePath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
                }
                if (imageFile != null) {
                    BoundedAsyncImage(
                        model = imageFile,
                        contentDescription = "Latar tema kustom",
                        contentScale = ContentScale.Crop,
                        maxDecodePx = 1280,
                        modifier = Modifier.fillMaxSize(),
                        fallbackContent = { PresetIllustrationLayer(theme = theme) }
                    )
                    // Subtle protective scrim to ensure comfortable text readability
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        (if (theme.isDark) Color(0xFF04141D) else Color.White).copy(alpha = 0.34f),
                                        (if (theme.isDark) Color(0xFF04141D) else Color.White).copy(alpha = 0.46f)
                                    )
                                )
                            )
                    )
                } else {
                    PresetIllustrationLayer(theme = theme)
                }
            }

            ThemeBackgroundMode.PRESET_ILLUSTRATION -> {
                PresetIllustrationLayer(theme = theme)
            }
        }
        content()
    }
}

@Composable
fun PresetIllustrationLayer(
    theme: UniverseThemeDefinition,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val baseBrush = Brush.verticalGradient(
                    colors = listOf(
                        theme.backgroundColor,
                        theme.backgroundSecondaryColor
                    )
                )
                onDrawBehind {
                    drawRect(brush = baseBrush)
                    when (theme.presetIllustration) {
                        ThemeIllustrationId.AQUA_UNDERWATER -> drawAquaDreamIllustration(w, h, theme)
                        ThemeIllustrationId.MIDNIGHT_GALAXY -> drawMidnightGalaxyIllustration(w, h, theme)
                        ThemeIllustrationId.VINTAGE_PAPER -> drawVintageJournalIllustration(w, h, theme)
                        ThemeIllustrationId.LAVENDER_MIST -> drawLavenderDreamIllustration(w, h, theme)
                        ThemeIllustrationId.OCEAN_GLASS -> drawOceanGlassIllustration(w, h, theme)
                        ThemeIllustrationId.FOREST_CANOPY -> drawForestMemoriesIllustration(w, h, theme)
                        ThemeIllustrationId.CLOUD_BLUE -> drawCloudBlueIllustration(w, h)
                        ThemeIllustrationId.BLUSH_PINK -> drawBlushPinkIllustration(w, h)
                        ThemeIllustrationId.CLOUD_PINK_BLUE -> drawCloudPinkBlueIllustration(w, h)
                        ThemeIllustrationId.CLOUD_YELLOW_BLUE -> drawCloudYellowBlueIllustration(w, h)
                    }
                }
            }
    )
}

private fun DrawScope.drawAquaDreamIllustration(
    w: Float,
    h: Float,
    theme: UniverseThemeDefinition
) {
    // 1. Top oceanic volumetric light rays coming gently from upper-right & center-left
    val ray1 = Path().apply {
        moveTo(w * 0.48f, 0f)
        lineTo(w * 0.96f, 0f)
        lineTo(w * 0.68f, h * 0.62f)
        lineTo(w * 0.24f, h * 0.54f)
        close()
    }
    drawPath(
        path = ray1,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF7BE8FF).copy(alpha = 0.20f),
                Color(0xFF39B5D6).copy(alpha = 0.06f),
                Color.Transparent
            ),
            startY = 0f,
            endY = h * 0.65f
        )
    )

    val ray2 = Path().apply {
        moveTo(w * 0.14f, 0f)
        lineTo(w * 0.42f, 0f)
        lineTo(w * 0.22f, h * 0.56f)
        lineTo(0f, h * 0.44f)
        close()
    }
    drawPath(
        path = ray2,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFA0F0FF).copy(alpha = 0.14f),
                Color.Transparent
            ),
            startY = 0f,
            endY = h * 0.56f
        )
    )

    // 2. Soft abyssal glow & distant rocky seabed ridge
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                theme.primaryColor.copy(alpha = 0.16f),
                Color.Transparent
            ),
            center = Offset(w * 0.52f, h * 0.24f),
            radius = w * 0.72f
        ),
        center = Offset(w * 0.52f, h * 0.24f),
        radius = w * 0.72f
    )

    val distantReef = Path().apply {
        moveTo(0f, h * 0.86f)
        cubicTo(w * 0.22f, h * 0.79f, w * 0.44f, h * 0.90f, w * 0.72f, h * 0.82f)
        cubicTo(w * 0.86f, h * 0.78f, w * 0.94f, h * 0.85f, w, h * 0.84f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(
        path = distantReef,
        color = Color(0xFF062534).copy(alpha = 0.72f)
    )

    // 3. Static swaying seagrass fronds along bottom corners
    fun drawFrond(baseX: Float, baseY: Float, height: Float, lean: Float, color: Color, widthPx: Float) {
        val path = Path().apply {
            moveTo(baseX, baseY)
            cubicTo(
                baseX + lean * 0.4f,
                baseY - height * 0.35f,
                baseX - lean * 0.3f,
                baseY - height * 0.70f,
                baseX + lean,
                baseY - height
            )
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = widthPx, cap = StrokeCap.Round)
        )
    }

    val kelpDark = Color(0xFF0A4B56).copy(alpha = 0.78f)
    val kelpMid = Color(0xFF157678).copy(alpha = 0.65f)
    drawFrond(w * 0.06f, h, h * 0.22f, 22f, kelpDark, 14f)
    drawFrond(w * 0.12f, h, h * 0.17f, -14f, kelpMid, 10f)
    drawFrond(w * 0.19f, h, h * 0.12f, 16f, kelpDark, 8f)
    drawFrond(w * 0.82f, h, h * 0.16f, -18f, kelpDark, 12f)
    drawFrond(w * 0.89f, h, h * 0.24f, 16f, kelpMid, 11f)
    drawFrond(w * 0.95f, h, h * 0.18f, -14f, kelpDark, 12f)

    // 4. Delicate coral silhouettes & subtle static tiny fish silhouettes
    drawCoralFan(Offset(w * 0.32f, h * 0.97f), radius = w * 0.06f, color = Color(0xFF287D8C).copy(alpha = 0.48f))
    drawCoralFan(Offset(w * 0.70f, h * 0.96f), radius = w * 0.07f, color = Color(0xFF3A7B8E).copy(alpha = 0.44f))

    drawSmallFishSilhouette(Offset(w * 0.46f, h * 0.78f), size = 16f, Color(0xFFE08C60).copy(alpha = 0.58f), facingRight = true)
    drawSmallFishSilhouette(Offset(w * 0.62f, h * 0.74f), size = 13f, Color(0xFF6DD4F2).copy(alpha = 0.55f), facingRight = false)
    drawSmallFishSilhouette(Offset(w * 0.24f, h * 0.84f), size = 11f, Color(0xFFF3CA6C).copy(alpha = 0.52f), facingRight = true)

    // 5. Gentle underwater light bokeh specks (static & cached)
    val bubbles = listOf(
        Triple(0.16f, 0.22f, 4f),
        Triple(0.76f, 0.18f, 5f),
        Triple(0.86f, 0.44f, 3.5f),
        Triple(0.12f, 0.58f, 3.5f),
        Triple(0.42f, 0.72f, 4.5f),
        Triple(0.67f, 0.68f, 3f)
    )
    bubbles.forEach { (bx, by, r) ->
        drawCircle(
            color = Color(0xFFA9F0FF).copy(alpha = 0.26f),
            radius = r,
            center = Offset(w * bx, h * by)
        )
    }

    // Soft dark vignette at bottom to ensure bottom nav & cards remain comfortable for eyes
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0xFF031722).copy(alpha = 0.46f)),
            startY = h * 0.68f,
            endY = h
        )
    )
}

private fun DrawScope.drawCoralFan(center: Offset, radius: Float, color: Color) {
    val angles = listOf(-120f, -100f, -80f, -60f)
    angles.forEach { deg ->
        val rad = deg * PI.toFloat() / 180f
        val end = Offset(center.x + cos(rad) * radius, center.y + sin(rad) * radius)
        drawLine(color = color, start = center, end = end, strokeWidth = 4.5f, cap = StrokeCap.Round)
        drawCircle(color = color, radius = 3.5f, center = end)
    }
}

private fun DrawScope.drawSmallFishSilhouette(
    center: Offset,
    size: Float,
    color: Color,
    facingRight: Boolean
) {
    val dir = if (facingRight) 1f else -1f
    val body = Path().apply {
        moveTo(center.x + dir * size, center.y)
        quadraticTo(center.x, center.y - size * 0.58f, center.x - dir * size * 0.75f, center.y)
        quadraticTo(center.x, center.y + size * 0.58f, center.x + dir * size, center.y)
        close()
    }
    drawPath(body, color = color)
    val tail = Path().apply {
        moveTo(center.x - dir * size * 0.65f, center.y)
        lineTo(center.x - dir * size * 1.25f, center.y - size * 0.42f)
        lineTo(center.x - dir * size * 1.25f, center.y + size * 0.42f)
        close()
    }
    drawPath(tail, color = color)
}

private fun DrawScope.drawMidnightGalaxyIllustration(
    w: Float,
    h: Float,
    theme: UniverseThemeDefinition
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(theme.secondaryColor.copy(alpha = 0.24f), Color.Transparent),
            center = Offset(w * 0.78f, h * 0.22f),
            radius = w * 0.65f
        ),
        center = Offset(w * 0.78f, h * 0.22f),
        radius = w * 0.65f
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(theme.primaryColor.copy(alpha = 0.18f), Color.Transparent),
            center = Offset(w * 0.20f, h * 0.68f),
            radius = w * 0.70f
        ),
        center = Offset(w * 0.20f, h * 0.68f),
        radius = w * 0.70f
    )
    val stars = listOf(
        Triple(0.14f, 0.12f, 2.2f), Triple(0.32f, 0.09f, 1.8f), Triple(0.56f, 0.15f, 2.6f),
        Triple(0.84f, 0.14f, 3.0f), Triple(0.22f, 0.34f, 1.8f), Triple(0.90f, 0.38f, 2.0f),
        Triple(0.12f, 0.62f, 2.4f), Triple(0.72f, 0.56f, 1.9f), Triple(0.45f, 0.80f, 2.5f)
    )
    stars.forEach { (sx, sy, r) ->
        drawCircle(color = Color.White.copy(alpha = 0.62f), radius = r, center = Offset(w * sx, h * sy))
    }
}

private fun DrawScope.drawVintageJournalIllustration(
    w: Float,
    h: Float,
    theme: UniverseThemeDefinition
) {
    // Subtle stationery ruled lines
    val lineColor = theme.borderColor.copy(alpha = 0.28f)
    var y = h * 0.12f
    while (y < h) {
        drawLine(color = lineColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
        y += 38.dp.toPx()
    }
    // Margin vertical line
    drawLine(
        color = theme.primaryColor.copy(alpha = 0.16f),
        start = Offset(w * 0.08f, 0f),
        end = Offset(w * 0.08f, h),
        strokeWidth = 1.5f
    )
}

private fun DrawScope.drawLavenderDreamIllustration(
    w: Float,
    h: Float,
    theme: UniverseThemeDefinition
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(theme.primaryColor.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(w * 0.25f, h * 0.18f),
            radius = w * 0.68f
        ),
        center = Offset(w * 0.25f, h * 0.18f),
        radius = w * 0.68f
    )
    val hill = Path().apply {
        moveTo(0f, h * 0.78f)
        cubicTo(w * 0.30f, h * 0.70f, w * 0.65f, h * 0.84f, w, h * 0.74f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(hill, color = theme.secondaryColor.copy(alpha = 0.14f))
}

private fun DrawScope.drawOceanGlassIllustration(
    w: Float,
    h: Float,
    theme: UniverseThemeDefinition
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(theme.primaryColor.copy(alpha = 0.22f), Color.Transparent),
            center = Offset(w * 0.80f, h * 0.15f),
            radius = w * 0.74f
        ),
        center = Offset(w * 0.80f, h * 0.15f),
        radius = w * 0.74f
    )
    val wave = Path().apply {
        moveTo(0f, h * 0.72f)
        cubicTo(w * 0.34f, h * 0.64f, w * 0.68f, h * 0.80f, w, h * 0.68f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(wave, color = theme.secondaryColor.copy(alpha = 0.12f))
}

private fun DrawScope.drawForestMemoriesIllustration(
    w: Float,
    h: Float,
    theme: UniverseThemeDefinition
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(theme.primaryColor.copy(alpha = 0.18f), Color.Transparent),
            center = Offset(w * 0.50f, h * 0.16f),
            radius = w * 0.72f
        ),
        center = Offset(w * 0.50f, h * 0.16f),
        radius = w * 0.72f
    )
    val ridge = Path().apply {
        moveTo(0f, h * 0.80f)
        lineTo(w * 0.28f, h * 0.70f)
        lineTo(w * 0.54f, h * 0.79f)
        lineTo(w * 0.82f, h * 0.67f)
        lineTo(w, h * 0.75f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(ridge, color = Color(0xFF07130D).copy(alpha = 0.60f))
}

private fun DrawScope.drawCloudBlueIllustration(
    w: Float,
    h: Float
) {
    // Clean airy sky-blue pastel gradient matching the reference mockup
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to Color(0xFFB3CAF0),
            0.34f to Color(0xFFC2D7F4),
            0.72f to Color(0xFFD0E1F7),
            1.0f to Color(0xFFDCE8F8)
        )
    )
    // Whisper-soft daylight bloom at upper-left behind display title
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
            center = Offset(w * 0.22f, h * 0.14f),
            radius = w * 0.72f
        ),
        center = Offset(w * 0.22f, h * 0.14f),
        radius = w * 0.72f
    )
    // Gentle misty cloud veil near bottom
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFEEF5FD).copy(alpha = 0.50f), Color.Transparent),
            center = Offset(w * 0.80f, h * 0.86f),
            radius = w * 0.75f
        ),
        center = Offset(w * 0.80f, h * 0.86f),
        radius = w * 0.75f
    )
}

private fun DrawScope.drawBlushPinkIllustration(
    w: Float,
    h: Float
) {
    // Dreamy blush-lilac top fading through rose-petal mid into warm creamy blush bottom
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to Color(0xFFECD7E5),
            0.24f to Color(0xFFEBAFC7),
            0.52f to Color(0xFFE49CB9),
            0.78f to Color(0xFFEEDBE4),
            1.0f to Color(0xFFF3ECEF)
        )
    )
    // Soft warm sunrise sheen behind hero header
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF4F7).copy(alpha = 0.36f), Color.Transparent),
            center = Offset(w * 0.28f, h * 0.16f),
            radius = w * 0.68f
        ),
        center = Offset(w * 0.28f, h * 0.16f),
        radius = w * 0.68f
    )
    // Gentle apricot-blush undertone near lower-right for warmth matching the mockup
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFF6D9CB).copy(alpha = 0.30f), Color.Transparent),
            center = Offset(w * 0.78f, h * 0.70f),
            radius = w * 0.65f
        ),
        center = Offset(w * 0.78f, h * 0.70f),
        radius = w * 0.65f
    )
}

private fun DrawScope.drawCloudPinkBlueIllustration(
    w: Float,
    h: Float
) {
    // Balanced multi-stop gradient visibly blending pastel rose pink, airy cloud white, and sky blue
    drawRect(
        brush = Brush.linearGradient(
            0.0f to Color(0xFFF3BBD6),
            0.26f to Color(0xFFEBD1EA),
            0.48f to Color(0xFFF5F4FB),
            0.70f to Color(0xFFBBD8FC),
            1.0f to Color(0xFF9BC8FA),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )
    // Soft rose-pink cloud bloom upper-left
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFCEE5).copy(alpha = 0.62f), Color.Transparent),
            center = Offset(w * 0.16f, h * 0.16f),
            radius = w * 0.70f
        ),
        center = Offset(w * 0.16f, h * 0.16f),
        radius = w * 0.70f
    )
    // Soft sky-blue cloud bloom upper-right so blue is clearly present even in upper viewport
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF9ACAFC).copy(alpha = 0.56f), Color.Transparent),
            center = Offset(w * 0.88f, h * 0.24f),
            radius = w * 0.68f
        ),
        center = Offset(w * 0.88f, h * 0.24f),
        radius = w * 0.68f
    )
    // Airy cloud-white veil bridging pink and blue cleanly
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
            center = Offset(w * 0.48f, h * 0.46f),
            radius = w * 0.68f
        ),
        center = Offset(w * 0.48f, h * 0.46f),
        radius = w * 0.68f
    )
    // Rich pastel sky-blue glow lower-left & lower-right
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF94C5FB).copy(alpha = 0.64f), Color.Transparent),
            center = Offset(w * 0.72f, h * 0.82f),
            radius = w * 0.82f
        ),
        center = Offset(w * 0.72f, h * 0.82f),
        radius = w * 0.82f
    )
}

private fun DrawScope.drawCloudYellowBlueIllustration(
    w: Float,
    h: Float
) {
    // Predominantly crisp white canvas with whisper-soft butter-yellow and sky-blue cloud edges
    drawRect(
        brush = Brush.verticalGradient(
            0.0f to Color(0xFFFFFFFF),
            0.48f to Color(0xFFFCFDFF),
            0.82f to Color(0xFFF3F8FF),
            1.0f to Color(0xFFEAF3FF)
        )
    )
    // Soft sunlight yellow cloud bloom at upper-left
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFEA98).copy(alpha = 0.56f),
                Color(0xFFFFF5CA).copy(alpha = 0.28f),
                Color.Transparent
            ),
            center = Offset(w * 0.16f, h * 0.14f),
            radius = w * 0.66f
        ),
        center = Offset(w * 0.16f, h * 0.14f),
        radius = w * 0.66f
    )
    // Gentle sky-blue cloud bloom at upper-right
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFB5DAFF).copy(alpha = 0.52f),
                Color(0xFFD9ECFF).copy(alpha = 0.26f),
                Color.Transparent
            ),
            center = Offset(w * 0.86f, h * 0.20f),
            radius = w * 0.62f
        ),
        center = Offset(w * 0.86f, h * 0.20f),
        radius = w * 0.62f
    )
    // Soft warm-yellow wisp lower-left
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF0B2).copy(alpha = 0.42f), Color.Transparent),
            center = Offset(w * 0.20f, h * 0.78f),
            radius = w * 0.58f
        ),
        center = Offset(w * 0.20f, h * 0.78f),
        radius = w * 0.58f
    )
    // Airy pastel blue mist lower-right
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFAAD2FF).copy(alpha = 0.50f), Color.Transparent),
            center = Offset(w * 0.82f, h * 0.84f),
            radius = w * 0.68f
        ),
        center = Offset(w * 0.82f, h * 0.84f),
        radius = w * 0.68f
    )
    // Expansive cloud-white center glow ensuring white stays dominant
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.74f), Color.Transparent),
            center = Offset(w * 0.50f, h * 0.48f),
            radius = w * 0.74f
        ),
        center = Offset(w * 0.50f, h * 0.48f),
        radius = w * 0.74f
    )
}



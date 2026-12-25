package com.example.ui.collections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StarHalf
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import androidx.compose.ui.graphics.lerp
import com.example.ui.theme.DefaultThemes
import com.example.ui.theme.LocalUniverseActiveTheme
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.PlusJakartaSansFamily
import java.io.File
import java.util.Locale
import kotlin.math.abs

/**
 * Refined Ocean Blue editorial palette requested for Persuari's
 * Profile & Personal Collection Engine.
 * Avoids muddy sepia/brown tints and keeps decorative accents calm and intentional.
 */
object OceanBlueColors {
    val DeepSea = Color(0xFF183E62)
    val OceanBlue = Color(0xFF559FCE)
    val SkyBlue = Color(0xFFA9D9F5)
    val IceBlue = Color(0xFFDFF2FF)
    val SoftWhite = Color(0xFFF7FBFF)
    val BlueGray = Color(0xFF738DA3)

    // Atmospheric Dark Ocean surfaces
    val AbyssBg = Color(0xFF0A1927)
    val DeepCard = Color(0xFF11263B)
    val DeepCardElevated = Color(0xFF16304A)
    val DeepGlass = Color(0xCC122A42)
    val DeepGlassBorder = Color(0x3DA9D9F5)
    val StarGold = Color(0xFFF0C973)
}

data class OceanPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassSurface: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentOnFill: Color,
    val activePillBg: Color,
    val activePillText: Color,
    val starColor: Color
)

@Composable
fun rememberOceanPalette(): OceanPalette {
    val uColors = LocalUniverseColors.current
    val activeTheme = LocalUniverseActiveTheme.current
    return if (uColors.isDark) {
        val preserveOceanTone = activeTheme.id == DefaultThemes.AQUA_DREAM_ID ||
            activeTheme.id == DefaultThemes.OCEAN_GLASS_ID
        if (preserveOceanTone) {
            OceanPalette(
                isDark = true,
                bgTop = Color(0xFF0D2134),
                bgBottom = OceanBlueColors.AbyssBg,
                surface = OceanBlueColors.DeepCard,
                surfaceElevated = OceanBlueColors.DeepCardElevated,
                glassSurface = Color(0xBD122B43),
                border = OceanBlueColors.SkyBlue.copy(alpha = 0.22f),
                textPrimary = OceanBlueColors.SoftWhite,
                textSecondary = OceanBlueColors.IceBlue.copy(alpha = 0.80f),
                textMuted = OceanBlueColors.BlueGray.copy(alpha = 0.92f),
                accent = OceanBlueColors.OceanBlue,
                accentSoft = OceanBlueColors.DeepSea.copy(alpha = 0.72f),
                accentOnFill = OceanBlueColors.SoftWhite,
                activePillBg = OceanBlueColors.DeepSea,
                activePillText = OceanBlueColors.SoftWhite,
                starColor = OceanBlueColors.StarGold
            )
        } else {
            OceanPalette(
                isDark = true,
                bgTop = uColors.bg,
                bgBottom = uColors.backgroundSecondary,
                surface = uColors.cardSurfaceSolid,
                surfaceElevated = uColors.sandSurface,
                glassSurface = uColors.cardSurface,
                border = uColors.hairlineBorder,
                textPrimary = uColors.inkPrimary,
                textSecondary = uColors.inkSecondary,
                textMuted = uColors.inkMuted,
                accent = uColors.primary,
                accentSoft = uColors.primarySoft,
                accentOnFill = Color(0xFF071B26),
                activePillBg = uColors.primary,
                activePillText = Color(0xFF071B26),
                starColor = OceanBlueColors.StarGold
            )
        }
    } else {
        OceanPalette(
            isDark = false,
            bgTop = uColors.bg,
            bgBottom = uColors.backgroundSecondary,
            surface = uColors.cardSurfaceSolid,
            surfaceElevated = uColors.sandSurface,
            glassSurface = uColors.cardSurface,
            border = uColors.hairlineBorder,
            textPrimary = uColors.inkPrimary,
            textSecondary = uColors.inkSecondary,
            textMuted = uColors.inkMuted,
            accent = uColors.primary,
            accentSoft = uColors.primarySoft,
            accentOnFill = Color.White,
            activePillBg = uColors.primary,
            activePillText = Color.White,
            starColor = Color(0xFFC98A2C)
        )
    }
}

@Composable
fun OceanBlueBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = rememberOceanPalette()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.bgTop, palette.bgBottom)
                )
            ),
        content = content
    )
}

/**
 * Memory-safe, disk-cached movie poster loader built on Coil (reusing Persuari's 48MB disk cache).
 * Supports both local files (user-selected posters) and TMDB HTTPS URLs.
 * Gracefully displays an editorial Ocean Blue placeholder when artwork is missing or offline.
 */
@Composable
fun MoviePosterImage(
    model: String,
    title: String,
    modifier: Modifier = Modifier,
    releaseYear: Int = 0,
    contentScale: ContentScale = ContentScale.Crop
) {
    val palette = rememberOceanPalette()
    val context = androidx.compose.ui.platform.LocalContext.current
    val resolvedModel: Any? = when {
        model.isBlank() -> null
        model.startsWith("http://", ignoreCase = true) || model.startsWith("https://", ignoreCase = true) -> model
        else -> {
            val f = File(model)
            if (f.exists()) f else null
        }
    }

    if (resolvedModel == null) {
        OceanPosterPlaceholder(
            title = title,
            year = releaseYear,
            modifier = modifier
        )
    } else {
        val request = ImageRequest.Builder(context)
            .data(resolvedModel)
            .crossfade(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
        SubcomposeAsyncImage(
            model = request,
            contentDescription = title,
            contentScale = contentScale,
            modifier = modifier.background(palette.surfaceElevated),
            loading = {
                OceanPosterPlaceholder(
                    title = title,
                    year = releaseYear,
                    showIconOnly = true,
                    modifier = Modifier.fillMaxSize()
                )
            },
            error = {
                OceanPosterPlaceholder(
                    title = title,
                    year = releaseYear,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
    }
}

@Composable
fun OceanPosterPlaceholder(
    title: String,
    year: Int = 0,
    showIconOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val seed = abs(title.hashCode()) % 3
    val topColor = if (uColors.isDark) {
        when (seed) {
            0 -> Color(0xFF1F4E78)
            1 -> Color(0xFF285F84)
            else -> Color(0xFF173857)
        }
    } else {
        lerp(uColors.primary, uColors.secondary, (0.20f + seed * 0.24f))
    }
    val bottomColor = if (uColors.isDark) {
        Color(0xFF0D2236)
    } else {
        lerp(uColors.inkPrimary, uColors.primary, 0.56f)
    }
    val tintAccent = if (uColors.isDark) OceanBlueColors.SkyBlue else Color.White.copy(alpha = 0.88f)

    Box(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(topColor, bottomColor))),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = tintAccent.copy(alpha = 0.12f),
                radius = size.minDimension * 0.6f,
                center = Offset(size.width * 0.85f, size.height * 0.16f)
            )
            drawLine(
                color = tintAccent.copy(alpha = 0.18f),
                start = Offset(size.width * 0.14f, size.height * 0.86f),
                end = Offset(size.width * 0.56f, size.height * 0.86f),
                strokeWidth = 1.5f
            )
        }
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Movie,
                contentDescription = null,
                tint = tintAccent.copy(alpha = 0.82f),
                modifier = Modifier.size(if (showIconOnly) 22.dp else 26.dp)
            )
            if (!showIconOnly) {
                Text(
                    text = title.ifBlank { "Film" },
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    color = Color.White.copy(alpha = 0.94f),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (year > 0) {
                    Text(
                        text = year.toString(),
                        fontFamily = PlusJakartaSansFamily,
                        fontSize = 10.sp,
                        color = tintAccent.copy(alpha = 0.82f)
                    )
                }
            }
        }
    }
}

/**
 * Compact read-only 0.5–5.0 star rating indicator.
 */
@Composable
fun MovieRatingStarsRow(
    rating: Float,
    starSize: Dp = 14.dp,
    tint: Color = OceanBlueColors.StarGold,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        for (i in 1..5) {
            val icon = when {
                rating >= i.toFloat() -> Icons.Filled.Star
                rating >= i - 0.5f -> Icons.AutoMirrored.Filled.StarHalf
                else -> Icons.Outlined.StarOutline
            }
            val color = if (rating >= i - 0.5f) tint else tint.copy(alpha = 0.30f)
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(starSize)
            )
        }
    }
}

/**
 * Interactive 0.5-increment star rating control for Movie Detail & Diary logging.
 * Provides comfortable 48dp touch targets with clear half/full selection.
 */
@Composable
fun InteractiveHalfStarRating(
    rating: Float,
    onRatingChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = rememberOceanPalette()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                for (star in 1..5) {
                    val icon = when {
                        rating >= star.toFloat() -> Icons.Filled.Star
                        rating >= star - 0.5f -> Icons.AutoMirrored.Filled.StarHalf
                        else -> Icons.Outlined.StarOutline
                    }
                    val active = rating >= star - 0.5f
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                val next = when {
                                    rating == star.toFloat() -> star - 0.5f
                                    rating == star - 0.5f -> 0f
                                    else -> star.toFloat()
                                }
                                onRatingChange(next)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = "Rating $star bintang",
                            tint = if (active) palette.starColor else palette.textMuted.copy(alpha = 0.45f),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
            Text(
                text = if (rating > 0f) String.format(Locale.US, "%.1f / 5", rating) else "Belum dinilai",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (rating > 0f) palette.textPrimary else palette.textMuted
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0f to "Hapus", 0.5f to "−0.5", 0.5f to "+0.5").forEachIndexed { idx, (_, label) ->
                if (idx == 0 && rating <= 0f) return@forEachIndexed
                Surface(
                    shape = RoundedCornerShape(50),
                    color = palette.surfaceElevated,
                    border = BorderStroke(0.6.dp, palette.border),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            when (idx) {
                                0 -> onRatingChange(0f)
                                1 -> onRatingChange((rating - 0.5f).coerceAtLeast(0f))
                                2 -> onRatingChange((rating + 0.5f).coerceAtMost(5f))
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

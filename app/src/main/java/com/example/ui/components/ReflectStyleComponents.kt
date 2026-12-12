package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GlassAtmosphereStyle
import com.example.ui.theme.LocalUniverseAppearance
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.ThemeAtmosphereBackdrop
import com.example.ui.theme.ThemeCardStyle

/**
 * Atmospheric backdrop driven globally by Theme Studio (Aqua Dream, Midnight Galaxy, etc.),
 * preserving paperSheetMode for dedicated writing surfaces.
 */
@Composable
fun ReflectAtmosphereBackdrop(
    modifier: Modifier = Modifier,
    paperSheetMode: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val uColors = LocalUniverseColors.current
    val appearance = LocalUniverseAppearance.current
    val isEditorialPaper = appearance.atmosphereStyle == GlassAtmosphereStyle.EDITORIAL_PAPER || paperSheetMode

    if (isEditorialPaper) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            uColors.reflectJournalPaper,
                            uColors.bg
                        )
                    )
                ),
            content = content
        )
    } else {
        ThemeAtmosphereBackdrop(
            modifier = modifier,
            content = content
        )
    }
}

@Composable
fun ReflectGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    strong: Boolean = false,
    shape: RoundedCornerShape? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val uColors = LocalUniverseColors.current
    val resolvedShape = shape ?: RoundedCornerShape(uColors.cardCorner)
    val container = when {
        uColors.cardStyle == ThemeCardStyle.SOLID -> uColors.cardSurfaceSolid
        strong -> uColors.reflectGlassStrong
        else -> uColors.cardSurface
    }
    val borderWidth = if (uColors.cardStyle == ThemeCardStyle.OUTLINED) 1.5.dp else 1.dp
    val borderColor = uColors.hairlineBorder
    val elevation = if (uColors.cardStyle == ThemeCardStyle.ELEVATED) {
        (uColors.shadowIntensity * 12f).coerceIn(2f, 10f).dp
    } else {
        0.dp
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = resolvedShape,
        color = container,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = elevation,
        tonalElevation = 0.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun ReflectTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    useLightHeroInk: Boolean = false,
    leadingAction: (@Composable () -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val uColors = LocalUniverseColors.current
    val appearance = LocalUniverseAppearance.current
    val useLightInk = useLightHeroInk &&
        appearance.atmosphereStyle == GlassAtmosphereStyle.REFLECT_MIST &&
        !uColors.isDark
    val fgColor = if (useLightInk) uColors.reflectHeroInk else uColors.inkPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.widthIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
            when {
                onBack != null -> {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(uColors.reflectGlassSurface)
                            .testTag("top_bar_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = fgColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                leadingAction != null -> leadingAction()
                else -> Spacer(Modifier.size(44.dp))
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 20.sp
            ),
            color = fgColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Box(modifier = Modifier.widthIn(min = 48.dp), contentAlignment = Alignment.CenterEnd) {
            if (trailingAction != null) {
                trailingAction()
            } else {
                Spacer(Modifier.size(44.dp))
            }
        }
    }
}

/**
 * Circular icon mood selector pill matching the "Recent moods" strip in the Reflect image.
 */
@Composable
fun ReflectMoodCircleButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    useLightHeroInk: Boolean = false
) {
    val uColors = LocalUniverseColors.current
    val appearance = LocalUniverseAppearance.current
    val useLightInk = useLightHeroInk &&
        appearance.atmosphereStyle == GlassAtmosphereStyle.REFLECT_MIST &&
        !uColors.isDark

    val circleBg = when {
        selected -> uColors.primary
        uColors.isDark -> uColors.sandSurface
        else -> Color.White.copy(alpha = 0.88f)
    }
    val iconColor = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        uColors.isDark -> uColors.inkPrimary
        else -> Color(0xFF2B3532)
    }
    val labelColor = if (useLightInk) uColors.reflectHeroInk else uColors.inkSecondary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Surface(
            modifier = Modifier.size(50.dp),
            shape = CircleShape,
            color = circleBg,
            border = BorderStroke(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) uColors.primaryDeep else uColors.reflectGlassBorder
            ),
            tonalElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.2.sp
            ),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Floating translucent pill dock modeled after the bottom control capsule in Reflect.
 */
@Composable
fun ReflectFloatingPillDock(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = uColors.reflectDockBg,
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (uColors.isDark) 0.14f else 0.26f)),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

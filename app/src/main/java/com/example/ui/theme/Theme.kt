package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class UniverseColorTokens(
    val isDark: Boolean,
    val bg: Color,
    val backgroundSecondary: Color = bg,
    val cardSurface: Color,
    val cardSurfaceSolid: Color = cardSurface,
    val sandSurface: Color,
    val warmStone: Color,
    val hairlineBorder: Color,
    val primary: Color,
    val primaryDeep: Color,
    val primarySoft: Color,
    val secondary: Color,
    val tertiary: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val error: Color,
    val success: Color,
    // Theme Studio global styling tokens
    val cornerRadiusDp: Float = 20f,
    val cardStyle: ThemeCardStyle = ThemeCardStyle.GLASS,
    val shadowIntensity: Float = 0.25f,
    val panelTransparency: Float = 0.56f,
    val bottomBarBg: Color = cardSurface,
    val bottomBarBorder: Color = hairlineBorder,
    // Reflect Glassmorphic / Atmospheric Reader Tokens
    val reflectMistTop: Color,
    val reflectMistMid: Color,
    val reflectMistBottom: Color,
    val reflectGlassSurface: Color,
    val reflectGlassStrong: Color,
    val reflectGlassBorder: Color,
    val reflectDockBg: Color,
    val reflectDockContent: Color,
    val reflectHeroInk: Color,
    val reflectHeroSubtleInk: Color,
    val reflectJournalPaper: Color,
    // Flipbook Archive Canvas Tokens
    val flipbookCanvasTop: Color,
    val flipbookCanvasBottom: Color,
    val flipbookPaperBg: Color,
    val flipbookPaperAltBg: Color,
    val flipbookPaperInk: Color
) {
    val cardCorner: Dp get() = cornerRadiusDp.dp
}

fun buildUniverseColorTokensFromTheme(
    theme: UniverseThemeDefinition
): UniverseColorTokens {
    val isDark = theme.isDark
    val bgPrimary = theme.backgroundColor
    val bgSecondary = theme.backgroundSecondaryColor
    val baseCard = theme.cardSurfaceColor
    val primary = theme.primaryColor
    val secondary = theme.secondaryColor
    val accent = theme.accentColor
    val textPrimary = theme.textPrimaryColor
    val borderBase = theme.borderColor

    val panelAlpha = when (theme.cardStyle) {
        ThemeCardStyle.SOLID -> 1.0f
        ThemeCardStyle.OUTLINED -> if (isDark) 0.86f else 0.96f
        ThemeCardStyle.ELEVATED -> 0.94f
        ThemeCardStyle.GLASS -> theme.panelTransparency.coerceIn(0.18f, 0.94f)
    }

    val effectiveCardSurface = baseCard.copy(alpha = panelAlpha)
    val effectiveSandSurface = lerp(baseCard, bgSecondary, 0.35f).copy(
        alpha = (panelAlpha + 0.14f).coerceIn(0.45f, 1.0f)
    )
    val effectiveWarmStone = lerp(baseCard, borderBase, 0.20f)
    val borderAlpha = when (theme.cardStyle) {
        ThemeCardStyle.GLASS -> 0.30f
        ThemeCardStyle.OUTLINED -> 0.52f
        ThemeCardStyle.ELEVATED -> 0.20f
        ThemeCardStyle.SOLID -> 0.28f
    }

    val primaryDeep = if (isDark) {
        lerp(primary, Color.White, 0.25f)
    } else {
        lerp(primary, Color.Black, 0.24f)
    }
    val primarySoft = if (isDark) {
        lerp(bgPrimary, primary, 0.26f)
    } else {
        lerp(Color.White, primary, 0.18f)
    }

    val inkSecondary = if (isDark) {
        textPrimary.copy(alpha = 0.80f)
    } else {
        lerp(textPrimary, bgPrimary, 0.32f)
    }
    val inkMuted = if (isDark) {
        textPrimary.copy(alpha = 0.58f)
    } else {
        lerp(textPrimary, bgPrimary, 0.54f)
    }

    val bottomBarBg = lerp(bgSecondary, baseCard, 0.38f).copy(alpha = if (isDark) 0.92f else 0.96f)
    val bottomBarBorder = borderBase.copy(alpha = if (isDark) 0.24f else 0.45f)

    return UniverseColorTokens(
        isDark = isDark,
        bg = bgPrimary,
        backgroundSecondary = bgSecondary,
        cardSurface = effectiveCardSurface,
        cardSurfaceSolid = baseCard,
        sandSurface = effectiveSandSurface,
        warmStone = effectiveWarmStone,
        hairlineBorder = borderBase.copy(alpha = borderAlpha),
        primary = primary,
        primaryDeep = primaryDeep,
        primarySoft = primarySoft,
        secondary = secondary,
        tertiary = accent,
        inkPrimary = textPrimary,
        inkSecondary = inkSecondary,
        inkMuted = inkMuted,
        error = if (isDark) Color(0xFFFF7A70) else Color(0xFFB33A2E),
        success = if (isDark) Color(0xFF6CE0A6) else Color(0xFF3E6E54),
        cornerRadiusDp = theme.cornerRadiusDp,
        cardStyle = theme.cardStyle,
        shadowIntensity = theme.shadowIntensity,
        panelTransparency = panelAlpha,
        bottomBarBg = bottomBarBg,
        bottomBarBorder = bottomBarBorder,
        reflectMistTop = bgPrimary,
        reflectMistMid = lerp(bgPrimary, bgSecondary, 0.45f),
        reflectMistBottom = bgSecondary,
        reflectGlassSurface = baseCard.copy(alpha = (panelAlpha * 0.78f).coerceIn(0.22f, 0.85f)),
        reflectGlassStrong = baseCard.copy(alpha = (panelAlpha + 0.18f).coerceIn(0.45f, 0.96f)),
        reflectGlassBorder = borderBase.copy(alpha = if (isDark) 0.30f else 0.45f),
        reflectDockBg = bottomBarBg,
        reflectDockContent = textPrimary,
        reflectHeroInk = if (isDark) Color(0xFFF6FBFF) else textPrimary,
        reflectHeroSubtleInk = if (isDark) Color(0xFFD6EBF2) else inkSecondary,
        reflectJournalPaper = if (isDark) lerp(bgPrimary, baseCard, 0.4f) else Color(0xFFF7F4EE),
        flipbookCanvasTop = bgPrimary,
        flipbookCanvasBottom = bgSecondary,
        flipbookPaperBg = if (isDark) lerp(baseCard, Color(0xFF141C24), 0.35f) else Color(0xFFF7F2E7),
        flipbookPaperAltBg = if (isDark) lerp(baseCard, Color(0xFF0E151B), 0.48f) else Color(0xFFEDE6D8),
        flipbookPaperInk = if (isDark) textPrimary else Color(0xFF1E2228)
    )
}

fun buildUniverseColorTokens(
    isDark: Boolean,
    accent: AppAccentStyle = AppAccentStyle.SAGE_MEADOW
): UniverseColorTokens {
    val fallback = if (isDark) {
        DefaultThemes.AquaDream.copy(
            primaryHex = accent.darkPrimary.value.toLong(),
            isDark = true
        )
    } else {
        DefaultThemes.VintageJournal.copy(
            primaryHex = accent.lightPrimary.value.toLong(),
            isDark = false
        )
    }
    return if (isDark) {
        buildUniverseColorTokensFromTheme(DefaultThemes.AquaDream).copy(
            primary = accent.darkPrimary,
            primaryDeep = accent.darkDeep,
            primarySoft = accent.darkSoft
        )
    } else {
        buildUniverseColorTokensFromTheme(DefaultThemes.VintageJournal).copy(
            primary = accent.lightPrimary,
            primaryDeep = accent.lightDeep,
            primarySoft = accent.lightSoft
        )
    }
}

fun buildUniverseTypography(
    fontFamily: ThemeFontFamily,
    fontScale: Float
): Typography {
    val s = fontScale.coerceIn(0.85f, 1.25f)
    val display = fontFamily.displayFamily
    val body = fontFamily.bodyFamily
    return Typography(
        displayLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = (32f * s).sp,
            lineHeight = (38f * s).sp,
            letterSpacing = (-0.4).sp
        ),
        displayMedium = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = (27f * s).sp,
            lineHeight = (34f * s).sp,
            letterSpacing = (-0.25).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = (23f * s).sp,
            lineHeight = (30f * s).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Medium,
            fontSize = (19f * s).sp,
            lineHeight = (26f * s).sp
        ),
        titleLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = (17f * s).sp,
            lineHeight = (24f * s).sp
        ),
        titleMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = (15f * s).sp,
            lineHeight = (21f * s).sp,
            letterSpacing = 0.05.sp
        ),
        titleSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp,
            letterSpacing = 1.1.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = LoraFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (16f * s).sp,
            lineHeight = (27f * s).sp,
            letterSpacing = 0.15.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * s).sp,
            lineHeight = (21f * s).sp,
            letterSpacing = 0.1.sp
        ),
        bodySmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = (12f * s).sp,
            lineHeight = (17f * s).sp,
            letterSpacing = 0.15.sp
        ),
        labelLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13f * s).sp,
            lineHeight = (18f * s).sp,
            letterSpacing = 0.25.sp
        ),
        labelMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * s).sp,
            lineHeight = (15f * s).sp,
            letterSpacing = 0.5.sp
        ),
        labelSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = (10f * s).sp,
            lineHeight = (14f * s).sp,
            letterSpacing = 1.0.sp
        )
    )
}

fun buildUniverseShapes(cornerRadiusDp: Float): Shapes {
    val r = cornerRadiusDp.coerceIn(6f, 32f)
    return Shapes(
        extraSmall = RoundedCornerShape((r * 0.32f).coerceAtLeast(4f).dp),
        small = RoundedCornerShape((r * 0.55f).coerceAtLeast(6f).dp),
        medium = RoundedCornerShape((r * 0.80f).coerceAtLeast(8f).dp),
        large = RoundedCornerShape(r.dp),
        extraLarge = RoundedCornerShape((r * 1.22f).coerceAtMost(36f).dp)
    )
}

val LocalUniverseColors = staticCompositionLocalOf {
    buildUniverseColorTokensFromTheme(DefaultThemes.AquaDream)
}

val LocalUniverseIsDark = staticCompositionLocalOf { true }

val LocalUniverseAppearance = staticCompositionLocalOf { AppAppearanceSettings() }

val LocalUniverseThemeStudio = staticCompositionLocalOf { ThemeStudioState() }

val LocalUniverseActiveTheme = staticCompositionLocalOf { DefaultThemes.AquaDream }

val LocalLunariCustomization = staticCompositionLocalOf { LunariCustomizationConfig() }

val LocalReduceMotion = staticCompositionLocalOf { false }

val UniverseShapes = buildUniverseShapes(DefaultThemes.AquaDream.cornerRadiusDp)

@Composable
fun MyLittleUniverseTheme(
    appearanceSettings: AppAppearanceSettings = AppAppearanceSettings(),
    themeStudioState: ThemeStudioState = ThemeStudioState(),
    lunariCustomization: LunariCustomizationConfig = LunariCustomizationConfig(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val systemReduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val activeTheme = themeStudioState.activeTheme
    val effectiveTheme = remember(activeTheme, appearanceSettings, systemDark) {
        // Respect explicit Light/Dark override when using legacy Appearance toggle only if not customized
        val resolvedScale = if (appearanceSettings.typographyScale != ReaderTypographyScale.STANDARD &&
            activeTheme.fontScale == 1.0f
        ) {
            appearanceSettings.typographyScale.scaleFactor
        } else {
            activeTheme.fontScale
        }
        activeTheme.copy(fontScale = resolvedScale)
    }

    val useDark = effectiveTheme.isDark
    val tokens = remember(effectiveTheme) {
        buildUniverseColorTokensFromTheme(effectiveTheme)
    }
    val typography = remember(effectiveTheme.fontFamily, effectiveTheme.fontScale) {
        buildUniverseTypography(effectiveTheme.fontFamily, effectiveTheme.fontScale)
    }
    val shapes = remember(effectiveTheme.cornerRadiusDp) {
        buildUniverseShapes(effectiveTheme.cornerRadiusDp)
    }
    val effectiveReduceMotion = themeStudioState.reduceMotion || systemReduceMotion
    val effectiveLunari = remember(lunariCustomization, effectiveTheme) {
        resolveEffectiveLunariCustomization(lunariCustomization, effectiveTheme)
    }

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = tokens.primary,
            onPrimary = Color(0xFF062330),
            primaryContainer = tokens.primarySoft,
            onPrimaryContainer = tokens.primaryDeep,
            secondary = tokens.secondary,
            onSecondary = Color(0xFF08202A),
            secondaryContainer = tokens.sandSurface,
            onSecondaryContainer = tokens.inkPrimary,
            tertiary = tokens.tertiary,
            onTertiary = Color(0xFF211706),
            background = tokens.bg,
            onBackground = tokens.inkPrimary,
            surface = tokens.cardSurfaceSolid,
            onSurface = tokens.inkPrimary,
            surfaceVariant = tokens.sandSurface,
            onSurfaceVariant = tokens.inkSecondary,
            surfaceContainerLow = tokens.cardSurfaceSolid,
            surfaceContainer = tokens.sandSurface,
            surfaceContainerHigh = tokens.warmStone,
            outline = tokens.hairlineBorder,
            outlineVariant = tokens.hairlineBorder.copy(alpha = 0.7f),
            error = tokens.error,
            onError = Color(0xFF210B09)
        )
    } else {
        lightColorScheme(
            primary = tokens.primary,
            onPrimary = Color.White,
            primaryContainer = tokens.primarySoft,
            onPrimaryContainer = tokens.primaryDeep,
            secondary = tokens.secondary,
            onSecondary = Color.White,
            secondaryContainer = tokens.sandSurface,
            onSecondaryContainer = tokens.inkPrimary,
            tertiary = tokens.tertiary,
            onTertiary = Color.White,
            background = tokens.bg,
            onBackground = tokens.inkPrimary,
            surface = tokens.cardSurfaceSolid,
            onSurface = tokens.inkPrimary,
            surfaceVariant = tokens.sandSurface,
            onSurfaceVariant = tokens.inkSecondary,
            surfaceContainerLow = tokens.cardSurfaceSolid,
            surfaceContainer = tokens.sandSurface,
            surfaceContainerHigh = tokens.warmStone,
            outline = tokens.hairlineBorder,
            outlineVariant = tokens.hairlineBorder.copy(alpha = 0.7f),
            error = tokens.error,
            onError = Color.White
        )
    }

    CompositionLocalProvider(
        LocalUniverseColors provides tokens,
        LocalUniverseIsDark provides useDark,
        LocalUniverseAppearance provides appearanceSettings,
        LocalUniverseThemeStudio provides themeStudioState,
        LocalUniverseActiveTheme provides effectiveTheme,
        LocalLunariCustomization provides effectiveLunari,
        LocalReduceMotion provides effectiveReduceMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}

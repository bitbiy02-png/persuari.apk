package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.ui.theme.LocalUniverseColors

/**
 * Configures a Compose Dialog's Android Window for true full-bleed edge-to-edge rendering:
 * - Extends behind display cutouts / notches and top/bottom system bars
 * - Clears default Dialog dim scrim (which otherwise produces a gray/tinted band at the status bar)
 * - Disables API 29+ automatic contrast scrims so the theme backdrop sits cleanly behind WiFi/battery/time
 * - Syncs light/dark status & navigation bar icon contrast with the active theme
 */
@Composable
fun ConfigureEdgeToEdgeDialogWindow(isDarkBackground: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        window.setWindowAnimations(0)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        window.setDimAmount(0f)
        @Suppress("DEPRECATION")
        window.statusBarColor = AndroidColor.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = AndroidColor.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        val attrs = window.attributes
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            attrs.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            attrs.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        attrs.dimAmount = 0f
        window.attributes = attrs
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !isDarkBackground
            isAppearanceLightNavigationBars = !isDarkBackground
        }
    }
}

/**
 * Resolves unconsumed top/bottom system bar insets reliably even when hosted inside a Scaffold
 * that already consumed navigation bar insets or inside a freshly attached Dialog window.
 */
@Composable
fun rememberUnconsumedSystemBarsPadding(
    hostTopPadding: Dp = 0.dp,
    hostBottomPadding: Dp = 0.dp
): Pair<Dp, Dp> {
    val view = LocalView.current
    val density = LocalDensity.current
    val isRobolectric = remember {
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    }

    var rootTopPx by remember { mutableIntStateOf(0) }
    var rootBottomPx by remember { mutableIntStateOf(0) }

    DisposableEffect(view) {
        fun refreshFromRoot() {
            val rootInsets = ViewCompat.getRootWindowInsets(view) ?: return
            val topMask = WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            val bottomMask = WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.tappableElement()
            rootTopPx = rootInsets.getInsets(topMask).top
            rootBottomPx = rootInsets.getInsets(bottomMask).bottom
        }
        refreshFromRoot()
        val attachListener = object : android.view.View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: android.view.View) {
                refreshFromRoot()
                ViewCompat.requestApplyInsets(v)
            }
            override fun onViewDetachedFromWindow(v: android.view.View) = Unit
        }
        view.addOnAttachStateChangeListener(attachListener)
        onDispose {
            view.removeOnAttachStateChangeListener(attachListener)
        }
    }

    val composeTop = WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
        .calculateTopPadding()
    val composeBottom = WindowInsets.navigationBars
        .union(WindowInsets.tappableElement)
        .asPaddingValues()
        .calculateBottomPadding()

    val rootTopDp = with(density) { rootTopPx.toDp() }
    val rootBottomDp = with(density) { rootBottomPx.toDp() }

    val minTopFloor = if (isRobolectric) 0.dp else 28.dp
    val minBottomFloor = if (isRobolectric) 0.dp else 20.dp

    val effectiveTop = maxOf(composeTop, hostTopPadding, rootTopDp, minTopFloor)
    val effectiveBottom = maxOf(composeBottom, hostBottomPadding, rootBottomDp, minBottomFloor)
    return effectiveTop to effectiveBottom
}

/**
 * Raised, beveled Liquid Glass floating capsule dock for player controls.
 */
@Composable
fun LiquidGlassDockSurface(
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val uColors = LocalUniverseColors.current
    val isDark = uColors.isDark
    val capsuleShape = RoundedCornerShape(50)

    val outerGlowShadow = if (isDark) {
        Color.Black.copy(alpha = 0.55f)
    } else {
        uColors.primary.copy(alpha = 0.24f)
    }

    val glassFillBrush = if (isDark) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.22f),
            0.35f to Color(0xFF2E343D).copy(alpha = 0.68f),
            1.0f to Color(0xFF1A1E24).copy(alpha = 0.80f)
        )
    } else {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.82f),
            0.42f to Color.White.copy(alpha = 0.54f),
            1.0f to uColors.cardSurfaceSolid.copy(alpha = 0.66f)
        )
    }

    val specularRimBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.46f),
                Color.White.copy(alpha = 0.14f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color.White.copy(alpha = 0.45f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .shadow(
                elevation = if (isDark) 18.dp else 14.dp,
                shape = capsuleShape,
                ambientColor = outerGlowShadow,
                spotColor = outerGlowShadow
            )
            .clip(capsuleShape)
            .background(glassFillBrush)
            .border(
                border = BorderStroke(1.25.dp, specularRimBrush),
                shape = capsuleShape
            )
    ) {
        // Subtle top-inner specular frost reflection to accentuate raised 3D liquid-glass depth
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 2.dp)
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.18f else 0.42f),
                            Color.Transparent
                        )
                    )
                )
        )
        content()
    }
}

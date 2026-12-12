package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ai.LunariAnimationState
import com.example.ui.theme.LocalLunariCustomization
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LunariCustomizationConfig
import kotlin.math.PI
import kotlin.math.sin

/**
 * Renders the articulated Lunari manta-ray mascot swimming inside an animated
 * spherical glass aquarium bowl with sandy seabed, swaying kelp, rising bubbles,
 * glossy glass highlights, and subtle splash droplets matching the Persuari home motif.
 */
@Composable
fun LunariAquariumView(
    animationState: LunariAnimationState,
    speechAmplitude: Float = 0f,
    modifier: Modifier = Modifier,
    size: Dp = 82.dp,
    showSplashDrops: Boolean = true,
    customization: LunariCustomizationConfig = LocalLunariCustomization.current
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val isPreview = LocalInspectionMode.current
    val reduceMotion = LocalReduceMotion.current
    var isAppInBackground by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> isAppInBackground = true
                Lifecycle.Event.ON_START,
                Lifecycle.Event.ON_RESUME -> isAppInBackground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val isMotionActive = !isAppInBackground && !isPreview && !reduceMotion
    val tint = customization.aquariumTint

    val wavePhase = if (isMotionActive) {
        val infinite = rememberInfiniteTransition(label = "aquarium_motion")
        val wave by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "water_wave"
        )
        wave
    } else {
        0.6f
    }

    val kelpSway = if (isMotionActive) {
        val infinite = rememberInfiniteTransition(label = "aquarium_kelp")
        val sway by infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "kelp_sway"
        )
        sway
    } else {
        0f
    }

    val bubbleCycle = if (isMotionActive) {
        val infinite = rememberInfiniteTransition(label = "aquarium_bubbles")
        val b by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bubbles_rise"
        )
        b
    } else {
        0.35f
    }

    val bowlDiameter = size * 0.84f
    val bowlTopOffset = size * 0.13f

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = "Akuarium Lunari"
            },
        contentAlignment = Alignment.TopCenter
    ) {
        // 1. Soft background halo & back glass rim behind the bowl
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.50f
            val bowlRadius = w * 0.42f
            val cy = h * 0.55f

            // Soft ambient glow behind fishbowl
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFA7E2FF).copy(alpha = 0.42f),
                        Color(0xFF6ABDF2).copy(alpha = 0.18f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = w * 0.50f
                ),
                center = Offset(cx, cy),
                radius = w * 0.50f
            )

            // Back glass neck opening
            val rimWidth = w * 0.46f
            val rimHeight = h * 0.10f
            drawOval(
                color = Color(0xFFD9F3FF).copy(alpha = 0.55f),
                topLeft = Offset(cx - rimWidth * 0.5f, h * 0.10f),
                size = Size(rimWidth, rimHeight)
            )
        }

        // 2. Clipped Interior of the Spherical Bowl: Water, Sand, Kelp, Lunari Mascot, Bubbles
        Box(
            modifier = Modifier
                .offset(y = bowlTopOffset)
                .size(bowlDiameter)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // Water, sand & kelp behind Lunari
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height

                // Clear glass upper air background
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFEAF7FF).copy(alpha = 0.72f),
                            Color(0xFFC4E9FE).copy(alpha = 0.55f)
                        )
                    )
                )

                // Animated water body starting ~18% from top of bowl sphere
                val waterTopY = h * 0.21f
                val waterPath = Path().apply {
                    moveTo(0f, waterTopY)
                    val segments = 16
                    for (i in 0..segments) {
                        val px = (w / segments) * i
                        val py = waterTopY + sin(wavePhase + i * 0.45f) * (h * 0.025f)
                        lineTo(px, py)
                    }
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = waterPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            tint.waterTop.copy(alpha = 0.80f),
                            tint.waterMid.copy(alpha = 0.84f),
                            tint.waterDeep.copy(alpha = 0.90f)
                        ),
                        startY = waterTopY,
                        endY = h
                    )
                )

                // Soft surface crest highlight along waterline
                val crestPath = Path().apply {
                    moveTo(0f, waterTopY)
                    val segments = 16
                    for (i in 0..segments) {
                        val px = (w / segments) * i
                        val py = waterTopY + sin(wavePhase + i * 0.45f) * (h * 0.025f)
                        lineTo(px, py)
                    }
                }
                drawPath(
                    path = crestPath,
                    color = Color.White.copy(alpha = 0.72f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )

                // Warm golden sandy seabed at bottom ~24% of bowl
                val sandPath = Path().apply {
                    moveTo(0f, h * 0.79f)
                    cubicTo(
                        w * 0.28f, h * 0.72f,
                        w * 0.68f, h * 0.83f,
                        w, h * 0.76f
                    )
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = sandPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(tint.sandTop, tint.sandBottom),
                        startY = h * 0.73f,
                        endY = h
                    )
                )
                // Sand highlight rim
                drawArc(
                    color = Color(0xFFFFF2C8).copy(alpha = 0.65f),
                    startAngle = 190f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(w * 0.14f, h * 0.76f),
                    size = Size(w * 0.72f, h * 0.22f),
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Swaying green seaweed / kelp stalks on left and right
                val swayPx = kelpSway * (w * 0.032f)
                fun drawKelp(
                    baseX: Float,
                    baseY: Float,
                    heightRatio: Float,
                    lean: Float,
                    color: Color,
                    strokeDp: Float
                ) {
                    val topY = baseY - h * heightRatio
                    val midY1 = baseY - h * heightRatio * 0.36f
                    val midY2 = baseY - h * heightRatio * 0.72f
                    val kelp = Path().apply {
                        moveTo(baseX, baseY)
                        cubicTo(
                            baseX - w * 0.05f + swayPx * 0.5f, midY1,
                            baseX + w * 0.06f * lean + swayPx, midY2,
                            baseX + swayPx * 1.25f, topY
                        )
                    }
                    drawPath(
                        path = kelp,
                        color = color,
                        style = Stroke(
                            width = strokeDp.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                drawKelp(w * 0.21f, h * 0.83f, 0.33f, 1f, Color(0xFF568826), 3.6f)
                drawKelp(w * 0.28f, h * 0.85f, 0.24f, -1f, Color(0xFF79AA3A), 3.0f)
                drawKelp(w * 0.79f, h * 0.83f, 0.34f, -1f, Color(0xFF568826), 3.6f)
                drawKelp(w * 0.71f, h * 0.85f, 0.22f, 1f, Color(0xFF79AA3A), 2.8f)

                // Custom Lunari Studio placed aquarium props
                customization.aquariumProps.forEach { prop ->
                    drawAquariumProp(prop = prop, kelpSway = kelpSway)
                }
            }

            // Exact existing Lunari manta-ray articulated character swimming in the water
            LunariMascotView(
                animationState = animationState,
                speechAmplitude = speechAmplitude,
                size = bowlDiameter * 0.74f,
                showAmbientHalo = false,
                enableLottieEffects = false,
                customization = customization,
                modifier = Modifier.offset(y = -(bowlDiameter * 0.02f))
            )

            // Foreground rising air bubbles & inner glass specular reflection
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height

                val bubbles = listOf(
                    Triple(0.24f, 0.0f, 0.026f),
                    Triple(0.75f, 0.35f, 0.022f),
                    Triple(0.64f, 0.68f, 0.018f)
                )
                bubbles.forEach { (bxNorm, phaseOffset, rNorm) ->
                    val progress = (bubbleCycle + phaseOffset) % 1f
                    val by = h * (0.72f - progress * 0.46f)
                    val bx = w * bxNorm + sin(progress * PI.toFloat() * 2f) * (w * 0.022f)
                    val alpha = (1f - progress * 0.6f).coerceIn(0.2f, 0.88f)
                    val r = w * rNorm
                    drawCircle(
                        color = Color.White.copy(alpha = 0.28f * alpha),
                        radius = r,
                        center = Offset(bx, by)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.86f * alpha),
                        radius = r,
                        center = Offset(bx, by),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Inner glossy glass crescent sheen on upper-left & bottom-right
                drawArc(
                    color = Color.White.copy(alpha = 0.62f),
                    startAngle = 148f,
                    sweepAngle = 52f,
                    useCenter = false,
                    topLeft = Offset(w * 0.07f, h * 0.07f),
                    size = Size(w * 0.86f, h * 0.86f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = Color.White.copy(alpha = 0.36f),
                    startAngle = 22f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = Offset(w * 0.09f, h * 0.09f),
                    size = Size(w * 0.82f, h * 0.82f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // 3. Outer Glass Rim, Bowl Border & Cute Splash Droplets
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w * 0.50f
            val bowlRadius = w * 0.42f
            val cy = h * 0.55f

            // Bowl outer crisp rim
            drawCircle(
                color = Color(0xFF69BCEB).copy(alpha = 0.85f),
                radius = bowlRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 2.4.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = bowlRadius - 1.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Flared Fishbowl Neck Lip at Top
            val lipWidth = w * 0.48f
            val lipHeight = h * 0.095f
            val lipRect = Rect(
                left = cx - lipWidth * 0.5f,
                top = h * 0.095f,
                right = cx + lipWidth * 0.5f,
                bottom = h * 0.095f + lipHeight
            )
            drawRoundRect(
                color = Color(0xFFD6F2FF).copy(alpha = 0.82f),
                topLeft = Offset(lipRect.left, lipRect.top),
                size = Size(lipRect.width, lipRect.height),
                cornerRadius = CornerRadius(lipHeight * 0.5f, lipHeight * 0.5f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.92f),
                topLeft = Offset(lipRect.left, lipRect.top),
                size = Size(lipRect.width, lipRect.height),
                cornerRadius = CornerRadius(lipHeight * 0.5f, lipHeight * 0.5f),
                style = Stroke(width = 1.6.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFF5FB5EA).copy(alpha = 0.78f),
                topLeft = Offset(lipRect.left - 0.8.dp.toPx(), lipRect.top - 0.8.dp.toPx()),
                size = Size(lipRect.width + 1.6.dp.toPx(), lipRect.height + 1.6.dp.toPx()),
                cornerRadius = CornerRadius(lipHeight * 0.5f, lipHeight * 0.5f),
                style = Stroke(width = 1.dp.toPx())
            )

            // Cute animated water droplets outside upper-left rim (like in mockup)
            if (showSplashDrops) {
                val dropLift = sin(wavePhase) * h * 0.012f
                val drops = listOf(
                    Triple(w * 0.14f, h * 0.16f + dropLift, -28f),
                    Triple(w * 0.09f, h * 0.25f - dropLift * 0.7f, -44f),
                    Triple(w * 0.19f, h * 0.09f + dropLift * 0.5f, -15f)
                )
                drops.forEach { (dx, dy, angle) ->
                    val dw = w * 0.048f
                    val dh = h * 0.082f
                    rotate(degrees = angle, pivot = Offset(dx, dy)) {
                        drawOval(
                            color = Color(0xFFB3E5FF).copy(alpha = 0.72f),
                            topLeft = Offset(dx - dw * 0.5f, dy - dh * 0.5f),
                            size = Size(dw, dh)
                        )
                        drawOval(
                            color = Color.White.copy(alpha = 0.92f),
                            topLeft = Offset(dx - dw * 0.5f, dy - dh * 0.5f),
                            size = Size(dw, dh),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

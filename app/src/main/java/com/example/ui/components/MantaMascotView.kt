package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.ai.LunariAnimationState
import com.example.ai.MascotExpression
import com.example.ai.toAnimationState
import com.example.ui.theme.LocalLunariCustomization
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LunariCustomizationConfig
import kotlinx.coroutines.delay

/**
 * Primary Lunari Living Mascot View combining:
 * 1. Articulated 60fps vector character rig (LunariCharacterCanvas)
 * 2. Real Lottie particle/aura JSON effects (stars, spin trail, clouds, sound waves, thinking)
 * 3. Lifecycle-aware pause when app enters background for CPU/battery optimization
 */
@Composable
fun LunariMascotView(
    animationState: LunariAnimationState,
    speechAmplitude: Float = 0f,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    showAmbientHalo: Boolean = true,
    enableLottieEffects: Boolean = size >= 46.dp,
    customization: LunariCustomizationConfig = LocalLunariCustomization.current
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val isPreview = LocalInspectionMode.current
    val reduceMotion = LocalReduceMotion.current
    var isAppInBackground by remember { mutableStateOf(false) }

    val effectiveState = if (animationState == LunariAnimationState.IDLE) {
        customization.expressionPreset.overrideState ?: animationState
    } else {
        animationState
    }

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

    val floatCycle = if (isMotionActive) {
        val infinite = rememberInfiniteTransition(label = "lunari_float_loop")
        val floatDuration = when (effectiveState) {
            LunariAnimationState.SLEEP -> 2400
            LunariAnimationState.SAD -> 2200
            else -> 1700 // 3.4s full up-down reverse cycle
        }
        val f by infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = floatDuration, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "float_phase"
        )
        f
    } else {
        0f
    }

    val wingPhase = if (isMotionActive) {
        val infinite = rememberInfiniteTransition(label = "lunari_wing_loop")
        val w by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wing_phase"
        )
        w
    } else {
        0f
    }

    // One-shot spin / excited progress driver
    val spinProgress = remember { Animatable(0f) }
    LaunchedEffect(effectiveState, isMotionActive) {
        if (!isMotionActive) return@LaunchedEffect
        if (effectiveState == LunariAnimationState.SPIN || effectiveState == LunariAnimationState.EXCITED) {
            spinProgress.snapTo(0f)
            spinProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = effectiveState.defaultDurationMs.toInt(),
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            spinProgress.snapTo(0f)
        }
    }

    // Natural eye blink timer (IDLE, SPEAKING)
    var targetBlink by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(effectiveState, isMotionActive) {
        if (isMotionActive && (effectiveState == LunariAnimationState.IDLE || effectiveState == LunariAnimationState.SPEAKING)) {
            while (true) {
                delay(3400L)
                targetBlink = 1f
                delay(105L)
                targetBlink = 0f
            }
        } else {
            targetBlink = 0f
        }
    }
    val blinkClosure by animateFloatAsState(
        targetValue = targetBlink,
        animationSpec = tween(durationMillis = 85),
        label = "lunari_blink"
    )

    // Thinking gaze drift
    var targetGaze by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(effectiveState, isMotionActive) {
        if (isMotionActive && effectiveState == LunariAnimationState.THINKING) {
            while (true) {
                targetGaze = 1f
                delay(900L)
                targetGaze = -0.6f
                delay(900L)
            }
        } else {
            targetGaze = 0f
        }
    }
    val gazeOffset by animateFloatAsState(
        targetValue = targetGaze,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "lunari_gaze"
    )

    val smoothAmp by animateFloatAsState(
        targetValue = speechAmplitude.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 480f),
        label = "lunari_amp"
    )

    val popScale by animateFloatAsState(
        targetValue = when (effectiveState) {
            LunariAnimationState.SURPRISED -> 1.08f
            LunariAnimationState.EXCITED -> 1.06f
            LunariAnimationState.HAPPY -> 1.04f
            LunariAnimationState.SLEEP -> 0.96f
            LunariAnimationState.SAD -> 0.96f
            else -> 1.0f
        },
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 380f),
        label = "lunari_pop"
    )

    val auraColor = when (effectiveState) {
        LunariAnimationState.LISTENING -> Color(0xFF63D2FF)
        LunariAnimationState.SPEAKING -> Color(0xFF4CA8FF)
        LunariAnimationState.THINKING -> Color(0xFF8FA8FF)
        LunariAnimationState.SPIN -> Color(0xFF5DC4FF)
        LunariAnimationState.HAPPY,
        LunariAnimationState.EXCITED -> Color(0xFF8BE0FF)
        LunariAnimationState.SLEEP -> Color(0xFF8293C8)
        LunariAnimationState.SAD -> Color(0xFFA698E0)
        LunariAnimationState.SURPRISED -> Color(0xFFFFD875)
        LunariAnimationState.IDLE -> customization.mantlePalette.glowColor
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = "Maskot Lunari: ${animationState.statusText}"
            },
        contentAlignment = Alignment.Center
    ) {
        // 1. Soft Ambient Celestial Halo
        if (showAmbientHalo) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = this.size.minDimension * 0.48f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            auraColor.copy(alpha = if (effectiveState == LunariAnimationState.SLEEP) 0.16f else 0.30f),
                            Color.Transparent
                        )
                    ),
                    radius = radius * 1.18f
                )
                if (effectiveState == LunariAnimationState.LISTENING || effectiveState == LunariAnimationState.SPEAKING) {
                    drawCircle(
                        color = auraColor.copy(alpha = (0.18f + smoothAmp * 0.45f).coerceIn(0.10f, 0.70f)),
                        radius = radius * (0.86f + smoothAmp * 0.16f),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }

        // 2. Lottie Cosmic Effect Overlay (Stars, Orbit, Spin Trail, Sleep Clouds, Sound Waves, Thinking)
        if (enableLottieEffects && showAmbientHalo && !isPreview && !reduceMotion) {
            val lottieRawRes = when (effectiveState) {
                LunariAnimationState.SPIN -> R.raw.lottie_lunari_spin_trail
                LunariAnimationState.THINKING -> R.raw.lottie_lunari_thinking_aura
                LunariAnimationState.LISTENING,
                LunariAnimationState.SPEAKING -> R.raw.lottie_lunari_sound_waves
                LunariAnimationState.SLEEP -> R.raw.lottie_lunari_sleep_clouds
                LunariAnimationState.IDLE,
                LunariAnimationState.HAPPY,
                LunariAnimationState.EXCITED -> R.raw.lottie_lunari_stars_orbit
                LunariAnimationState.SAD,
                LunariAnimationState.SURPRISED -> null
            }
            if (lottieRawRes != null) {
                val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(lottieRawRes))
                LottieAnimation(
                    composition = composition,
                    iterations = if (effectiveState.isLooping) LottieConstants.IterateForever else 1,
                    isPlaying = isMotionActive,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 3. Articulated Vector Lunari Character
        LunariCharacterCanvas(
            state = effectiveState,
            floatPhase = floatCycle,
            wingPhase = wingPhase,
            blinkClosure = blinkClosure,
            speechAmplitude = smoothAmp,
            spinProgress = spinProgress.value,
            gazeOffset = gazeOffset,
            showDecorations = showAmbientHalo || size >= 44.dp,
            showOrbitBase = showAmbientHalo,
            customization = customization,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = popScale
                    scaleY = popScale
                }
        )
    }
}

/**
 * Compatibility wrapper preserving existing MantaMascotView call sites
 * across LiveCallScreen, Overlay, and tests while powering them with the new living rig.
 */
@Composable
fun MantaMascotView(
    expression: MascotExpression,
    speechAmplitude: Float = 0f,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    showAmbientHalo: Boolean = true,
    animationStateOverride: LunariAnimationState? = null,
    customization: LunariCustomizationConfig = LocalLunariCustomization.current
) {
    LunariMascotView(
        animationState = animationStateOverride ?: expression.toAnimationState(),
        speechAmplitude = speechAmplitude,
        modifier = modifier,
        size = size,
        showAmbientHalo = showAmbientHalo,
        customization = customization
    )
}

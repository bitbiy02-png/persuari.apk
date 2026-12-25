package com.example.ui.components

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ai.LunariAnimationState
import com.example.ui.theme.LocalLunariCustomization
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LunariCustomizationConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

// Pastel-blue aquarium palette tailored to Lunari's Living Aquarium reference
private val TankAirTop = Color(0xFFDFF3FF)
private val TankAirBottom = Color(0xFFBFE7FF)
private val TankWaterTopDay = Color(0xFF8CD6FA)
private val TankWaterMidDay = Color(0xFF56AFE8)
private val TankWaterDeepDay = Color(0xFF398AD1)
private val TankWaterTopSleep = Color(0xFF6B93CC)
private val TankWaterMidSleep = Color(0xFF3D68AE)
private val TankWaterDeepSleep = Color(0xFF234183)
private val TankGlassOuterRim = Color(0xFF66ACEA)
private val TankGlassInnerBevel = Color(0xFFEFF9FF)
private val TankSandTop = Color(0xFFE7F3FC)
private val TankSandBottom = Color(0xFFB8DCF7)
private val TankSandShadow = Color(0xFF8BC1EA)
private val TankRockBack = Color(0xFF5A9AD3)
private val TankRockMid = Color(0xFF4C89C6)
private val TankRockDark = Color(0xFF3B73B0)
private val TankRuinBlue = Color(0xFF63A6DC)
private val TankRuinHighlight = Color(0xFF9ACCF3)
private val TankKelpBack = Color(0xFF478CB5)
private val TankKelpMid = Color(0xFF3D819F)
private val TankKelpFront = Color(0xFF347A96)
private val TankKelpFrontLight = Color(0xFF5AA4BC)
private val TankCoralPink = Color(0xFFD8B4DA)
private val TankCoralRose = Color(0xFFE7B8CC)
private val TankStarfishFill = Color(0xFFFFD8A8)
private val TankStarfishOutline = Color(0xFFCFA175)
private val TankLabelInk = Color(0xFF1D4F85)

/**
 * Interactive horizontal rounded-glass aquarium habitat for Lunari on the Persuari Home screen.
 * Preserves the exact articulated Lunari manta-ray character while layering 6 state-based
 * animations, depth-occluding swaying sea plants, sunbeams, bubbles, ruins, and starfish.
 */
@Composable
fun LunariLivingAquariumCard(
    modifier: Modifier = Modifier,
    height: Dp = 268.dp,
    isVisible: Boolean = true,
    hasSpecialCue: Boolean = false,
    customization: LunariCustomizationConfig = LocalLunariCustomization.current,
    onOpenAiAssistant: (() -> Unit)? = null,
    onOpenInspiration: (() -> Unit)? = null,
    onOpenRecommendations: (() -> Unit)? = null,
    onStateChanged: ((LivingAquariumState) -> Unit)? = null
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val isPreview = LocalInspectionMode.current
    val themeReduceMotion = LocalReduceMotion.current
    val systemAnimatorsEnabled = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
        } else {
            true
        }
    }
    val reduceMotion = themeReduceMotion || !systemAnimatorsEnabled
    val scope = rememberCoroutineScope()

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

    val isMotionActive = isVisible && !isAppInBackground && !isPreview && !reduceMotion

    var currentState by remember { mutableStateOf(LivingAquariumState.IDLE) }
    var idleCycleCount by remember { mutableIntStateOf(0) }
    var nextBubbleId by remember { mutableLongStateOf(1L) }
    var hasPoppedBubbleThisCycle by remember { mutableStateOf(false) }
    var targetBlink by remember { mutableFloatStateOf(0f) }

    val stateProgress = remember { Animatable(0f) }
    val popProgress = remember { Animatable(1f) }
    val tapBurstProgress = remember { Animatable(1f) }
    val dynamicBubbles = remember { mutableStateListOf<DynamicBubbleParticle>() }
    var popTargetXNorm by remember { mutableFloatStateOf(LunariAquariumStateMachine.BUBBLE_TARGET_X) }
    var popTargetYNorm by remember { mutableFloatStateOf(LunariAquariumStateMachine.BUBBLE_TARGET_Y) }

    // Continuous environment clocks powered by rememberInfiniteTransition (battery-friendly & Compose-test safe)
    val wavePhase: Float
    val kelpSway: Float
    val bubbleClock: Float
    val globalSwimClock: Float
    val baseWingPhase: Float
    val twinklePulse: Float

    if (isMotionActive) {
        val infinite = rememberInfiniteTransition(label = "living_aquarium_env")
        val w by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tank_wave"
        )
        val k by infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "tank_kelp"
        )
        val b by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tank_bubbles"
        )
        val s by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (4f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 15000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tank_swim_drift"
        )
        val wp by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tank_wing"
        )
        val tw by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "tank_twinkle"
        )
        wavePhase = w
        kelpSway = k
        bubbleClock = b
        globalSwimClock = s
        baseWingPhase = wp
        twinklePulse = tw
    } else {
        wavePhase = 0.6f
        kelpSway = 0.1f
        bubbleClock = 0.25f
        globalSwimClock = 0.8f
        baseWingPhase = 0.15f
        twinklePulse = 0.7f
    }

    val globalTimeSec = globalSwimClock
    val stateElapsedSec = stateProgress.value * LunariAquariumStateMachine.durationFor(currentState)

    fun spawnBubbleBurst(centerX: Float, centerY: Float, count: Int, baseSpread: Float = 0.08f) {
        dynamicBubbles.clear()
        repeat(count) { idx ->
            val spread = ((idx.toFloat() / (count - 1).coerceAtLeast(1)) - 0.5f) * 2f
            dynamicBubbles.add(
                DynamicBubbleParticle(
                    id = nextBubbleId++,
                    xNorm = (centerX + spread * baseSpread * 0.6f).coerceIn(0.10f, 0.90f),
                    yNorm = (centerY + (Random.nextFloat() - 0.5f) * 0.05f).coerceIn(0.22f, 0.78f),
                    radiusDp = 2.6f + Random.nextFloat() * 3.8f,
                    vxNormPerSec = spread * 0.06f,
                    vyNormPerSec = -(0.22f + Random.nextFloat() * 0.14f),
                    lifeSec = 1.0f
                )
            )
        }
        scope.launch {
            tapBurstProgress.snapTo(0f)
            tapBurstProgress.animateTo(1f, animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing))
            dynamicBubbles.clear()
        }
    }

    fun triggerState(next: LivingAquariumState) {
        currentState = next
        if (next == LivingAquariumState.BUBBLE_PLAY) {
            hasPoppedBubbleThisCycle = false
        }
        onStateChanged?.invoke(next)
    }

    // Discrete state-progress driver & autonomous transitions (pauses when off-screen/backgrounded/reduced motion)
    LaunchedEffect(currentState, isMotionActive) {
        val durationMs = (LunariAquariumStateMachine.durationFor(currentState) * 1000f).toInt()
        if (!isMotionActive) {
            stateProgress.snapTo(if (currentState == LivingAquariumState.TAP_INTERACTION) 0.45f else 0f)
            return@LaunchedEffect
        }
        stateProgress.snapTo(0f)
        if (currentState == LivingAquariumState.IDLE) {
            // Keep IDLE calm with zero active finite Animatable (smooth drift uses infinite transition)
            delay(durationMs.toLong())
        } else if (currentState == LivingAquariumState.BUBBLE_PLAY) {
            val popRatio = LunariAquariumStateMachine.BUBBLE_POP_TIME_SEC /
                LunariAquariumStateMachine.BUBBLE_PLAY_DURATION_SEC
            stateProgress.animateTo(
                targetValue = popRatio,
                animationSpec = tween(
                    durationMillis = (durationMs * popRatio).toInt(),
                    easing = LinearEasing
                )
            )
            hasPoppedBubbleThisCycle = true
            popTargetXNorm = LunariAquariumStateMachine.BUBBLE_TARGET_X
            popTargetYNorm = LunariAquariumStateMachine.BUBBLE_TARGET_Y
            spawnBubbleBurst(
                centerX = popTargetXNorm,
                centerY = popTargetYNorm,
                count = 5,
                baseSpread = 0.07f
            )
            launch {
                popProgress.snapTo(0f)
                popProgress.animateTo(1f, animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing))
            }
            stateProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = (durationMs * (1f - popRatio)).toInt(),
                    easing = LinearEasing
                )
            )
        } else {
            stateProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
            )
        }

        if (currentState == LivingAquariumState.IDLE) {
            idleCycleCount += 1
        }
        val next = LunariAquariumStateMachine.nextAutonomousState(
            current = currentState,
            completedIdleCycles = idleCycleCount
        )
        triggerState(next)
    }

    // Gentle periodic natural eye blink when Lunari has open eyes
    LaunchedEffect(currentState, isMotionActive) {
        if (!isMotionActive) {
            targetBlink = 0f
            return@LaunchedEffect
        }
        val charState = currentState.toCharacterState(stateElapsedSec)
        if (charState == LunariAnimationState.IDLE) {
            while (true) {
                delay(if (currentState == LivingAquariumState.CURIOUS) 2200L else 3600L)
                targetBlink = 1f
                delay(110L)
                targetBlink = 0f
            }
        } else {
            targetBlink = 0f
        }
    }

    val blinkClosure by animateFloatAsState(
        targetValue = targetBlink,
        animationSpec = tween(durationMillis = 80),
        label = "living_aquarium_blink"
    )

    val sleepMix by animateFloatAsState(
        targetValue = if (currentState == LivingAquariumState.SPECIAL_EVENT) 1f else 0f,
        animationSpec = tween(durationMillis = 750),
        label = "living_aquarium_sleep_mix"
    )

    val tapReactionAlpha by animateFloatAsState(
        targetValue = if (currentState == LivingAquariumState.TAP_INTERACTION) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "living_aquarium_tap_alpha"
    )

    val curiousAlpha by animateFloatAsState(
        targetValue = if (currentState == LivingAquariumState.CURIOUS) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "living_aquarium_curious_alpha"
    )

    val targetPose = LunariAquariumStateMachine.targetPose(
        state = currentState,
        globalTimeSec = globalTimeSec,
        stateElapsedSec = stateElapsedSec,
        hasNewNotificationCue = hasSpecialCue
    )

    val smoothX = targetPose.xNorm
    val smoothY = targetPose.yNorm
    val smoothTilt = targetPose.tiltDeg
    val smoothScale = targetPose.scale

    val characterState = currentState.toCharacterState(stateElapsedSec)
    val floatPhase = sin(globalTimeSec * 1.5f)
    val wingMultiplier = when (currentState) {
        LivingAquariumState.TAP_INTERACTION -> 3.0f
        LivingAquariumState.BUBBLE_PLAY -> 1.55f
        LivingAquariumState.EXPLORE -> 1.3f
        LivingAquariumState.SPECIAL_EVENT -> 0.6f
        else -> 1.0f
    }
    val wingPhase = (baseWingPhase * wingMultiplier) % 1f
    val spinProgress = if (currentState == LivingAquariumState.TAP_INTERACTION) {
        (stateElapsedSec / LunariAquariumStateMachine.TAP_INTERACTION_DURATION_SEC).coerceIn(0f, 1f)
    } else {
        0f
    }

    val outerShape = RoundedCornerShape(28.dp)
    val innerShape = RoundedCornerShape(22.dp)
    val interactionSource = remember { MutableInteractionSource() }

    val handleAquariumTap = {
        triggerState(LivingAquariumState.TAP_INTERACTION)
        spawnBubbleBurst(centerX = smoothX, centerY = (smoothY - 0.05f).coerceAtLeast(0.24f), count = 6, baseSpread = 0.14f)
    }

    val handleBubblePopAt: (Float, Float) -> Unit = { xNorm, yNorm ->
        popTargetXNorm = xNorm.coerceIn(0.08f, 0.92f)
        popTargetYNorm = yNorm.coerceIn(0.14f, 0.84f)
        spawnBubbleBurst(centerX = popTargetXNorm, centerY = popTargetYNorm, count = 5, baseSpread = 0.08f)
        scope.launch {
            popProgress.snapTo(0f)
            popProgress.animateTo(1f, animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing))
        }
    }

    val uColors = com.example.ui.theme.LocalUniverseColors.current
    val hasActionBar = onOpenAiAssistant != null || onOpenInspiration != null || onOpenRecommendations != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("lunari_aquarium_module"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
    // Double rounded-rectangle glass aquarium container matching the reference illustration
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(outerShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFCDE9FF).copy(alpha = 0.72f),
                        Color(0xFF9ACDF6).copy(alpha = 0.56f)
                    )
                )
            )
            .testTag("lunari_living_aquarium")
            .semantics {
                contentDescription = "Lunari's Living Aquarium. ${currentState.contentDescriptionLabel}. Ketuk Lunari untuk berbicara, ketuk gelembung untuk memecahkannya, atau ketuk air untuk menyapa."
                stateDescription = currentState.statusLabel
            }
    ) {
        // Inner clipped water tank
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .clip(innerShape)
                .pointerInput(bubbleClock, currentState, hasPoppedBubbleThisCycle) {
                    detectTapGestures { tapOffset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val tx = tapOffset.x / w
                        val ty = tapOffset.y / h

                        // 1. Check BUBBLE_PLAY target bubble first
                        if (currentState == LivingAquariumState.BUBBLE_PLAY && !hasPoppedBubbleThisCycle) {
                            val dx = (tx - LunariAquariumStateMachine.BUBBLE_TARGET_X) * w
                            val dy = (ty - LunariAquariumStateMachine.BUBBLE_TARGET_Y) * h
                            if (dx * dx + dy * dy <= (34.dp.toPx() * 34.dp.toPx())) {
                                hasPoppedBubbleThisCycle = true
                                handleBubblePopAt(
                                    LunariAquariumStateMachine.BUBBLE_TARGET_X,
                                    LunariAquariumStateMachine.BUBBLE_TARGET_Y
                                )
                                return@detectTapGestures
                            }
                        }

                        // 2. Check ambient rising bubbles hit zone
                        val hitRadiusPx = 24.dp.toPx()
                        val hitBubble = LunariAquariumStateMachine.ambientBubbles.firstOrNull { spec ->
                            val progress = ((bubbleClock * spec.speedFactor) + spec.phaseOffset) % 1f
                            val byNorm = 0.82f - progress * 0.66f
                            val bxNorm = spec.baseXNorm + sin(progress * PI.toFloat() * 2f * spec.wobbleFreq + spec.phaseOffset * 5f) * spec.wobbleAmpNorm
                            val dx = (tx - bxNorm) * w
                            val dy = (ty - byNorm) * h
                            dx * dx + dy * dy <= hitRadiusPx * hitRadiusPx
                        }
                        if (hitBubble != null) {
                            val progress = ((bubbleClock * hitBubble.speedFactor) + hitBubble.phaseOffset) % 1f
                            val byNorm = 0.82f - progress * 0.66f
                            val bxNorm = hitBubble.baseXNorm + sin(progress * PI.toFloat() * 2f * hitBubble.wobbleFreq + hitBubble.phaseOffset * 5f) * hitBubble.wobbleAmpNorm
                            handleBubblePopAt(bxNorm, byNorm)
                            return@detectTapGestures
                        }

                        // 3. Empty water tap makes Lunari react happily without navigating away
                        handleAquariumTap()
                    }
                }
        ) {
            val tankWidth = maxWidth
            val tankHeight = maxHeight
            val lunariSize = (tankHeight * 0.50f).coerceIn(102.dp, 138.dp)

            // LAYER 0–4: Air gap, Water body, Sunbeams, Ruin Pillars, Sand Back, Back Coral & Kelp, Ambient Bubbles
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val waterTopY = h * 0.155f
                val rayPulse = 0.5f + 0.5f * sin(wavePhase * 0.85f)

                // Air tint above waterline
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lerp(TankAirTop, Color(0xFF9FBCE0), sleepMix),
                            lerp(TankAirBottom, Color(0xFF7FA2D4), sleepMix)
                        ),
                        startY = 0f,
                        endY = waterTopY + 12.dp.toPx()
                    )
                )

                // Back subtle wave layer
                drawWaveWaterFill(
                    width = w,
                    height = h,
                    waterTopY = waterTopY + 2.dp.toPx(),
                    wavePhase = wavePhase + 1.4f,
                    amplitude = 4.2.dp.toPx(),
                    color = lerp(Color(0xFF83CEF6), Color(0xFF5D85C4), sleepMix).copy(alpha = 0.55f)
                )

                // Main animated water body
                val waterPath = buildWaterPath(
                    width = w,
                    height = h,
                    waterTopY = waterTopY,
                    wavePhase = wavePhase,
                    amplitude = 4.8.dp.toPx()
                )
                drawPath(
                    path = waterPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lerp(TankWaterTopDay, TankWaterTopSleep, sleepMix),
                            lerp(TankWaterMidDay, TankWaterMidSleep, sleepMix),
                            lerp(TankWaterDeepDay, TankWaterDeepSleep, sleepMix)
                        ),
                        startY = waterTopY,
                        endY = h
                    )
                )

                // Soft diagonal volumetric sunbeams / caustics
                drawSunbeams(
                    w = w,
                    h = h,
                    waterTopY = waterTopY,
                    timeSec = globalTimeSec,
                    rayPulse = rayPulse,
                    sleepMix = sleepMix
                )

                // Water surface glossy white crest highlight
                drawWaterCrest(
                    width = w,
                    waterTopY = waterTopY,
                    wavePhase = wavePhase,
                    amplitude = 4.8.dp.toPx()
                )

                // Soft glowing crescent moon in upper-left during SPECIAL_EVENT sleep
                if (sleepMix > 0.02f) {
                    drawSleepCrescentMoon(
                        center = Offset(w * 0.22f, h * 0.30f + sin(globalTimeSec * 0.9f) * 2.dp.toPx()),
                        radius = 15.dp.toPx(),
                        alpha = sleepMix * 0.88f
                    )
                }

                // Miniature classical submerged temple ruin pillars (right background, matches reference)
                drawSubmergedRuins(w = w, h = h, sleepMix = sleepMix)

                // Distant soft rounded underwater hills & back boulders
                drawBackTerrain(w = w, h = h, sleepMix = sleepMix)

                // Back swaying seaweed stalks & pastel coral branches
                drawCoralBranch(
                    baseX = w * 0.135f,
                    baseY = h * 0.78f,
                    scale = 0.95f,
                    sway = kelpSway * 0.35f,
                    color = TankCoralPink.copy(alpha = 0.88f)
                )
                drawKelpCluster(
                    baseX = w * 0.21f,
                    baseY = h * 0.84f,
                    sway = kelpSway,
                    heightFactor = 1.0f,
                    leafColor = TankKelpBack.copy(alpha = 0.76f),
                    accentColor = TankKelpMid.copy(alpha = 0.65f)
                )
                drawCoralBranch(
                    baseX = w * 0.87f,
                    baseY = h * 0.78f,
                    scale = 0.82f,
                    sway = -kelpSway * 0.30f,
                    color = TankCoralRose.copy(alpha = 0.86f)
                )
                drawKelpCluster(
                    baseX = w * 0.90f,
                    baseY = h * 0.86f,
                    sway = -kelpSway * 0.85f,
                    heightFactor = 0.68f,
                    leafColor = TankKelpBack.copy(alpha = 0.72f),
                    accentColor = TankKelpMid.copy(alpha = 0.60f)
                )

                // Ambient rising translucent bubbles (varied size/speed)
                LunariAquariumStateMachine.ambientBubbles.forEach { spec ->
                    val progress = ((bubbleClock * spec.speedFactor) + spec.phaseOffset) % 1f
                    val y = h * (0.82f - progress * 0.66f)
                    val x = w * spec.baseXNorm + sin(progress * PI.toFloat() * 2f * spec.wobbleFreq + spec.phaseOffset * 5f) * (w * spec.wobbleAmpNorm)
                    val alpha = when {
                        progress < 0.08f -> progress / 0.08f
                        progress > 0.88f -> (1f - progress) / 0.12f
                        else -> 1f
                    }.coerceIn(0f, 1f)
                    drawGlossyBubble(
                        center = Offset(x, y),
                        radius = spec.radiusDp.dp.toPx(),
                        alpha = alpha * 0.85f
                    )
                }

                // Target bubble during BUBBLE_PLAY before pop
                if (currentState == LivingAquariumState.BUBBLE_PLAY && !hasPoppedBubbleThisCycle) {
                    val approach = (stateElapsedSec / LunariAquariumStateMachine.BUBBLE_POP_TIME_SEC).coerceIn(0f, 1f)
                    val growBoost = if (approach > 0.82f) ((approach - 0.82f) / 0.18f) * 0.42f else 0f
                    val targetX = w * LunariAquariumStateMachine.BUBBLE_TARGET_X + sin(globalTimeSec * 2.4f) * 3.dp.toPx()
                    val targetY = h * LunariAquariumStateMachine.BUBBLE_TARGET_Y + cos(globalTimeSec * 2.0f) * 3.dp.toPx()
                    val targetR = 11.dp.toPx() * (1f + growBoost)
                    // Soft halo around special play bubble
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(targetX, targetY),
                            radius = targetR * 1.9f
                        ),
                        center = Offset(targetX, targetY),
                        radius = targetR * 1.9f
                    )
                    drawGlossyBubble(
                        center = Offset(targetX, targetY),
                        radius = targetR,
                        alpha = 0.96f
                    )
                }
            }

            // LAYER 5: Exact existing articulated Lunari character swimming in water
            Box(
                modifier = Modifier
                    .size(lunariSize)
                    .offset {
                        val centerX = tankWidth.toPx() * smoothX
                        val centerY = tankHeight.toPx() * smoothY
                        val half = lunariSize.toPx() / 2f
                        IntOffset(
                            x = (centerX - half).roundToInt(),
                            y = (centerY - half).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        rotationZ = smoothTilt
                        scaleX = smoothScale * targetPose.facingScaleX
                        scaleY = smoothScale
                    }
            ) {
                LunariCharacterCanvas(
                    state = characterState,
                    floatPhase = floatPhase,
                    wingPhase = wingPhase,
                    blinkClosure = blinkClosure,
                    speechAmplitude = 0f,
                    spinProgress = spinProgress,
                    gazeOffset = 0f,
                    showDecorations = false,
                    showOrbitBase = false,
                    customization = customization,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // LAYER 6: Foreground depth-occlusion seaweed (naturally covers Lunari during EXPLORE),
            // foreground rocks, undulating pastel sand bed, blinking starfish, dynamic bubbles & reaction marks
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val frontSway = kelpSway * 0.92f

                // Foreground left lush seaweed cluster (occludes Lunari partially during EXPLORE — Panel 4!)
                drawForegroundSeaweed(
                    baseX = w * 0.165f,
                    baseY = h * 0.93f,
                    sway = frontSway,
                    heightRatio = 0.48f,
                    primaryColor = TankKelpFront.copy(alpha = 0.93f),
                    highlightColor = TankKelpFrontLight.copy(alpha = 0.85f)
                )

                // Soft undulating sandy seabed across the bottom
                drawSandBed(w = w, h = h, sleepMix = sleepMix)

                // Foreground rounded slate-blue rocks left & right
                drawForegroundRocks(w = w, h = h, sleepMix = sleepMix)

                // Small secondary foreground kelp on bottom-right corner
                drawForegroundSeaweed(
                    baseX = w * 0.84f,
                    baseY = h * 0.92f,
                    sway = -kelpSway * 0.7f,
                    heightRatio = 0.24f,
                    primaryColor = TankKelpBack.copy(alpha = 0.78f),
                    highlightColor = TankKelpFrontLight.copy(alpha = 0.72f)
                )

                // Cute blinking pastel starfish resting on the right sand mound
                val starTwinkle = 0.45f + 0.55f * twinklePulse
                drawBlinkingStarfish(
                    center = Offset(w * 0.74f, h * 0.845f),
                    outerRadius = 11.dp.toPx(),
                    twinkleAlpha = starTwinkle
                )

                // Tiny pastel seashell on left sand
                drawSeashell(
                    center = Offset(w * 0.26f, h * 0.895f),
                    radius = 7.dp.toPx()
                )

                // Dynamic rising bubbles (tap burst & bubble pop droplets)
                val burstP = tapBurstProgress.value
                if (burstP < 0.99f && dynamicBubbles.isNotEmpty()) {
                    dynamicBubbles.forEach { particle ->
                        val bx = (particle.xNorm + particle.vxNormPerSec * burstP * 1.2f + sin(wavePhase * 2f + particle.id) * 0.01f).coerceIn(0.06f, 0.94f)
                        val by = (particle.yNorm + particle.vyNormPerSec * burstP * 1.2f).coerceIn(0.10f, 0.88f)
                        val alpha = (1f - burstP * 0.82f).coerceIn(0f, 0.95f)
                        drawGlossyBubble(
                            center = Offset(w * bx, h * by),
                            radius = particle.radiusDp.dp.toPx(),
                            alpha = alpha
                        )
                    }
                }

                // Expanding bubble pop shimmer ring (autonomous BUBBLE_PLAY or manual bubble tap)
                val pPop = popProgress.value
                if (pPop < 0.99f) {
                    val cx = w * popTargetXNorm
                    val cy = h * popTargetYNorm
                    val r = 12.dp.toPx() + pPop * 20.dp.toPx()
                    val alpha = (1f - pPop).coerceIn(0f, 1f)
                    drawCircle(
                        color = Color.White.copy(alpha = alpha * 0.92f),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx() * (1f - pPop * 0.5f))
                    )
                    for (idx in 0 until 6) {
                        val angle = idx * (PI.toFloat() * 2f / 6f) + 0.35f
                        val dist = r * 1.15f
                        drawCircle(
                            color = Color.White.copy(alpha = alpha),
                            radius = 2.2.dp.toPx() * (1f - pPop * 0.4f),
                            center = Offset(cx + cos(angle) * dist, cy + sin(angle) * dist)
                        )
                    }
                }

                // Reaction marks near Lunari
                val lunariCenterX = w * smoothX
                val lunariCenterY = h * smoothY

                // CURIOUS triple light-ray ticks (Panel 3)
                if (curiousAlpha > 0.02f) {
                    drawReactionRays(
                        origin = Offset(lunariCenterX + 44.dp.toPx(), lunariCenterY - 30.dp.toPx()),
                        alpha = curiousAlpha,
                        color = Color.White
                    )
                }

                // TAP_INTERACTION cute heart & soft motion ticks (Panel 5)
                if (tapReactionAlpha > 0.02f) {
                    val lift = sin(globalTimeSec * 4.5f) * 3.dp.toPx()
                    drawFloatingHeart(
                        center = Offset(lunariCenterX + 40.dp.toPx(), lunariCenterY - 36.dp.toPx() + lift),
                        size = 13.dp.toPx(),
                        alpha = tapReactionAlpha
                    )
                    drawReactionRays(
                        origin = Offset(lunariCenterX - 48.dp.toPx(), lunariCenterY - 12.dp.toPx()),
                        alpha = tapReactionAlpha * 0.85f,
                        color = Color.White,
                        mirrorX = true
                    )
                }

                // SPECIAL_EVENT gentle Zzz floating near upper-right (Panel 6)
                if (sleepMix > 0.05f) {
                    drawSleepZzz(
                        origin = Offset(lunariCenterX + 52.dp.toPx(), lunariCenterY - 14.dp.toPx()),
                        timeSec = globalTimeSec,
                        alpha = sleepMix
                    )
                }

                // Inner glossy glass diagonal reflection streaks
                drawGlassReflections(w = w, h = h)
            }

            // Minimal frosted glass top label & status badge (soft aesthetic, zero clutter)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.68f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.88f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (currentState == LivingAquariumState.SPECIAL_EVENT) {
                                        Color(0xFF7B90D8)
                                    } else {
                                        Color(0xFF3E94DB)
                                    }
                                )
                        )
                        Text(
                            text = "Lunari's Aquarium",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                letterSpacing = 0.2.sp
                            ),
                            color = TankLabelInk
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.56f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.78f)),
                    modifier = Modifier.testTag("lunari_aquarium_status_badge")
                ) {
                    AnimatedContent(
                        targetState = currentState.statusLabel,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                        label = "aquarium_state_badge"
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.5.sp
                            ),
                            color = TankLabelInk.copy(alpha = 0.90f),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Dedicated interactive hit target placed directly over Lunari (opens AI Assistant!)
            Box(
                modifier = Modifier
                    .size(lunariSize * 0.78f)
                    .offset {
                        val centerX = tankWidth.toPx() * smoothX
                        val centerY = tankHeight.toPx() * smoothY
                        val half = (lunariSize * 0.78f).toPx() / 2f
                        IntOffset(
                            x = (centerX - half).roundToInt(),
                            y = (centerY - half).roundToInt()
                        )
                    }
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Buka Asisten AI Lunari",
                        onClick = {
                            if (onOpenAiAssistant != null) {
                                onOpenAiAssistant()
                            } else {
                                handleAquariumTap()
                            }
                        }
                    )
                    .testTag("lunari_character_tap_target")
                    .semantics {
                        contentDescription = "Ketuk Lunari untuk membuka asisten AI"
                    }
            )

        }

        // Crisp double rounded glass tank rim overlay
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeOuter = 2.6.dp.toPx()
            drawRoundRect(
                color = lerp(TankGlassOuterRim, Color(0xFF6B8FD1), sleepMix).copy(alpha = 0.85f),
                topLeft = Offset(strokeOuter / 2f, strokeOuter / 2f),
                size = Size(size.width - strokeOuter, size.height - strokeOuter),
                cornerRadius = CornerRadius(27.dp.toPx(), 27.dp.toPx()),
                style = Stroke(width = strokeOuter)
            )
            val innerInset = 5.dp.toPx()
            drawRoundRect(
                color = TankGlassInnerBevel.copy(alpha = 0.88f),
                topLeft = Offset(innerInset, innerInset),
                size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
                cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }
    }

    // Sleek integrated Persuari glass dock placed cleanly BELOW the tank so the seabed stays unobstructed
    if (hasActionBar) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = uColors.cardSurface,
            border = BorderStroke(1.dp, uColors.hairlineBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("lunari_aquarium_action_dock")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenAiAssistant != null) {
                    AquariumDockItem(
                        label = "Tanya",
                        icon = Icons.Outlined.ChatBubbleOutline,
                        tintColor = uColors.primary,
                        haloColor = uColors.primary.copy(alpha = 0.14f),
                        textColor = uColors.inkPrimary,
                        onClick = onOpenAiAssistant,
                        testTag = "aquarium_open_ai_button",
                        modifier = Modifier.weight(1f)
                    )
                }
                if (onOpenAiAssistant != null && (onOpenInspiration != null || onOpenRecommendations != null)) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(uColors.hairlineBorder)
                    )
                }
                if (onOpenInspiration != null) {
                    AquariumDockItem(
                        label = "Inspirasi",
                        icon = Icons.Outlined.Lightbulb,
                        tintColor = Color(0xFFE5A93B),
                        haloColor = Color(0xFFE5A93B).copy(alpha = 0.15f),
                        textColor = uColors.inkPrimary,
                        onClick = onOpenInspiration,
                        testTag = "aquarium_open_inspiration_button",
                        modifier = Modifier.weight(1f)
                    )
                }
                if (onOpenInspiration != null && onOpenRecommendations != null) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(26.dp)
                            .background(uColors.hairlineBorder)
                    )
                }
                if (onOpenRecommendations != null) {
                    AquariumDockItem(
                        label = "Rekomendasi",
                        icon = Icons.Outlined.AutoAwesome,
                        tintColor = Color(0xFF56A9E8),
                        haloColor = Color(0xFF56A9E8).copy(alpha = 0.15f),
                        textColor = uColors.inkPrimary,
                        onClick = onOpenRecommendations,
                        testTag = "aquarium_open_recommendations_button",
                        modifier = Modifier.weight(1.16f)
                    )
                }
            }
        }
    }
    }
}

private fun buildWaterPath(
    width: Float,
    height: Float,
    waterTopY: Float,
    wavePhase: Float,
    amplitude: Float
): Path = Path().apply {
    val segments = 28
    moveTo(0f, waterTopY)
    for (i in 0..segments) {
        val t = i.toFloat() / segments
        val x = width * t
        val y = waterTopY +
            sin(wavePhase + t * PI.toFloat() * 2.2f) * amplitude +
            sin(wavePhase * 0.65f + t * PI.toFloat() * 4.0f) * (amplitude * 0.35f)
        lineTo(x, y)
    }
    lineTo(width, height)
    lineTo(0f, height)
    close()
}

private fun DrawScope.drawWaveWaterFill(
    width: Float,
    height: Float,
    waterTopY: Float,
    wavePhase: Float,
    amplitude: Float,
    color: Color
) {
    val path = buildWaterPath(width, height, waterTopY, wavePhase, amplitude)
    drawPath(path = path, color = color)
}

private fun DrawScope.drawWaterCrest(
    width: Float,
    waterTopY: Float,
    wavePhase: Float,
    amplitude: Float
) {
    val segments = 28
    val path = Path().apply {
        for (i in 0..segments) {
            val t = i.toFloat() / segments
            val x = width * t
            val y = waterTopY +
                sin(wavePhase + t * PI.toFloat() * 2.2f) * amplitude +
                sin(wavePhase * 0.65f + t * PI.toFloat() * 4.0f) * (amplitude * 0.35f)
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.72f),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawSunbeams(
    w: Float,
    h: Float,
    waterTopY: Float,
    timeSec: Float,
    rayPulse: Float,
    sleepMix: Float
) {
    val intensity = (1f - sleepMix * 0.72f)
    val beams = listOf(
        Triple(0.18f, 0.14f, 0.20f),
        Triple(0.40f, 0.18f, 0.18f),
        Triple(0.62f, 0.13f, 0.14f),
        Triple(0.80f, 0.11f, 0.12f)
    )
    beams.forEachIndexed { idx, (topNorm, topWidthNorm, baseAlpha) ->
        val drift = sin(timeSec * 0.45f + idx * 1.4f) * w * 0.015f
        val shimmer = (0.72f + 0.28f * sin(timeSec * 0.85f + idx * 1.1f + rayPulse))
        val topX = w * topNorm + drift
        val topW = w * topWidthNorm
        val bottomShift = -w * 0.12f
        val beamPath = Path().apply {
            moveTo(topX, waterTopY)
            lineTo(topX + topW, waterTopY)
            lineTo(topX + topW * 1.45f + bottomShift, h * 0.90f)
            lineTo(topX - topW * 0.18f + bottomShift, h * 0.90f)
            close()
        }
        drawPath(
            path = beamPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = baseAlpha * shimmer * intensity),
                    Color.White.copy(alpha = baseAlpha * 0.35f * shimmer * intensity),
                    Color.Transparent
                ),
                startY = waterTopY,
                endY = h * 0.92f
            )
        )
    }
}

private fun DrawScope.drawSubmergedRuins(w: Float, h: Float, sleepMix: Float) {
    val ruinColor = lerp(TankRuinBlue, Color(0xFF3E63A3), sleepMix).copy(alpha = 0.62f)
    val highlight = lerp(TankRuinHighlight, Color(0xFF7298D4), sleepMix).copy(alpha = 0.48f)
    val baseY = h * 0.80f
    val topY = h * 0.48f
    val startX = w * 0.775f
    val colW = w * 0.025f
    val gap = w * 0.042f

    // Architrave top beam
    drawRoundRect(
        color = ruinColor,
        topLeft = Offset(startX - colW * 0.4f, topY - 8.dp.toPx()),
        size = Size(gap * 2 + colW * 1.8f, 10.dp.toPx()),
        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
    )
    drawLine(
        color = highlight,
        start = Offset(startX - colW * 0.2f, topY - 6.dp.toPx()),
        end = Offset(startX + gap * 2 + colW * 1.1f, topY - 6.dp.toPx()),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Three fluted columns
    for (i in 0..2) {
        val x = startX + i * gap
        drawRoundRect(
            color = ruinColor,
            topLeft = Offset(x, topY),
            size = Size(colW, baseY - topY),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        drawLine(
            color = highlight,
            start = Offset(x + colW * 0.28f, topY + 3.dp.toPx()),
            end = Offset(x + colW * 0.28f, baseY - 3.dp.toPx()),
            strokeWidth = 1.4.dp.toPx()
        )
    }
}

private fun DrawScope.drawBackTerrain(w: Float, h: Float, sleepMix: Float) {
    val rockCol = lerp(TankRockBack, Color(0xFF395D9E), sleepMix).copy(alpha = 0.72f)
    val leftRidge = Path().apply {
        moveTo(0f, h * 0.92f)
        lineTo(0f, h * 0.62f)
        cubicTo(w * 0.08f, h * 0.54f, w * 0.16f, h * 0.68f, w * 0.28f, h * 0.80f)
        lineTo(w * 0.34f, h * 0.95f)
        close()
    }
    drawPath(leftRidge, color = rockCol)

    val rightRidge = Path().apply {
        moveTo(w * 0.64f, h * 0.92f)
        cubicTo(w * 0.74f, h * 0.66f, w * 0.88f, h * 0.58f, w, h * 0.64f)
        lineTo(w, h)
        lineTo(w * 0.62f, h)
        close()
    }
    drawPath(rightRidge, color = rockCol)
}

private fun DrawScope.drawSandBed(w: Float, h: Float, sleepMix: Float) {
    val sandTop = lerp(TankSandTop, Color(0xFFAEC8EC), sleepMix)
    val sandBottom = lerp(TankSandBottom, Color(0xFF7CA0D4), sleepMix)
    val sandShadow = lerp(TankSandShadow, Color(0xFF5F84BF), sleepMix)

    val sandPath = Path().apply {
        moveTo(0f, h * 0.84f)
        cubicTo(
            w * 0.24f, h * 0.79f,
            w * 0.44f, h * 0.88f,
            w * 0.68f, h * 0.82f
        )
        cubicTo(
            w * 0.82f, h * 0.79f,
            w * 0.92f, h * 0.85f,
            w, h * 0.83f
        )
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(
        path = sandPath,
        brush = Brush.verticalGradient(
            colors = listOf(sandTop, sandBottom),
            startY = h * 0.79f,
            endY = h
        )
    )

    // Subtle soft sand ripple highlight
    val ripple = Path().apply {
        moveTo(w * 0.16f, h * 0.90f)
        quadraticTo(w * 0.36f, h * 0.86f, w * 0.54f, h * 0.91f)
    }
    drawPath(
        path = ripple,
        color = Color.White.copy(alpha = 0.55f),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    )
    drawOval(
        color = sandShadow.copy(alpha = 0.32f),
        topLeft = Offset(w * 0.40f, h * 0.89f),
        size = Size(w * 0.20f, h * 0.06f)
    )
}

private fun DrawScope.drawForegroundRocks(w: Float, h: Float, sleepMix: Float) {
    val rockMid = lerp(TankRockMid, Color(0xFF335591), sleepMix)
    val rockDark = lerp(TankRockDark, Color(0xFF284378), sleepMix)

    // Left rock cluster
    drawOval(
        color = rockDark,
        topLeft = Offset(-w * 0.04f, h * 0.74f),
        size = Size(w * 0.22f, h * 0.26f)
    )
    drawOval(
        color = rockMid,
        topLeft = Offset(w * 0.06f, h * 0.77f),
        size = Size(w * 0.19f, h * 0.20f)
    )
    drawOval(
        color = rockDark.copy(alpha = 0.85f),
        topLeft = Offset(w * 0.18f, h * 0.83f),
        size = Size(w * 0.11f, h * 0.14f)
    )

    // Right rock cluster
    drawOval(
        color = rockDark,
        topLeft = Offset(w * 0.79f, h * 0.73f),
        size = Size(w * 0.24f, h * 0.28f)
    )
    drawOval(
        color = rockMid,
        topLeft = Offset(w * 0.72f, h * 0.78f),
        size = Size(w * 0.17f, h * 0.18f)
    )
}

private fun DrawScope.drawKelpCluster(
    baseX: Float,
    baseY: Float,
    sway: Float,
    heightFactor: Float,
    leafColor: Color,
    accentColor: Color
) {
    val h = size.height
    val w = size.width
    val blades = listOf(
        Triple(-0.025f, 0.26f * heightFactor, leafColor),
        Triple(0.0f, 0.34f * heightFactor, accentColor),
        Triple(0.028f, 0.23f * heightFactor, leafColor)
    )
    blades.forEachIndexed { idx, (dxNorm, hNorm, col) ->
        val bladeSway = sway * (w * 0.018f) * (if (idx % 2 == 0) 1f else 0.75f)
        val bx = baseX + w * dxNorm
        val bladeH = h * hNorm
        val path = Path().apply {
            moveTo(bx, baseY)
            cubicTo(
                bx - 10.dp.toPx() + bladeSway * 0.5f, baseY - bladeH * 0.38f,
                bx + 12.dp.toPx() + bladeSway * 0.9f, baseY - bladeH * 0.72f,
                bx + bladeSway * 1.2f, baseY - bladeH
            )
        }
        drawPath(
            path = path,
            color = col,
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawForegroundSeaweed(
    baseX: Float,
    baseY: Float,
    sway: Float,
    heightRatio: Float,
    primaryColor: Color,
    highlightColor: Color
) {
    val h = size.height
    val w = size.width
    val blades = listOf(
        Triple(-0.035f, 0.72f, primaryColor),
        Triple(-0.012f, 1.0f, highlightColor),
        Triple(0.016f, 0.88f, primaryColor),
        Triple(0.038f, 0.62f, highlightColor)
    )
    blades.forEachIndexed { idx, (dxNorm, scaleH, color) ->
        val bladeH = h * heightRatio * scaleH
        val shift = sway * (w * 0.022f) * (0.6f + idx * 0.12f)
        val bx = baseX + w * dxNorm
        val widthPx = (7.dp.toPx() * (0.85f + (idx % 2) * 0.25f))
        val path = Path().apply {
            moveTo(bx - widthPx * 0.45f, baseY)
            cubicTo(
                bx - widthPx * 1.1f + shift * 0.35f, baseY - bladeH * 0.35f,
                bx - widthPx * 0.6f + shift * 0.8f, baseY - bladeH * 0.72f,
                bx + shift, baseY - bladeH
            )
            cubicTo(
                bx + widthPx * 0.75f + shift * 0.8f, baseY - bladeH * 0.72f,
                bx + widthPx * 0.9f + shift * 0.35f, baseY - bladeH * 0.35f,
                bx + widthPx * 0.45f, baseY
            )
            close()
        }
        drawPath(path = path, color = color)
    }
}

private fun DrawScope.drawCoralBranch(
    baseX: Float,
    baseY: Float,
    scale: Float,
    sway: Float,
    color: Color
) {
    val unit = 14.dp.toPx() * scale
    val sw = sway * 6.dp.toPx()
    val stroke = Stroke(width = 4.6.dp.toPx() * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val main = Path().apply {
        moveTo(baseX, baseY)
        quadraticTo(baseX + sw * 0.4f, baseY - unit * 1.2f, baseX + sw, baseY - unit * 2.5f)
    }
    val leftBranch = Path().apply {
        moveTo(baseX + sw * 0.35f, baseY - unit * 1.1f)
        quadraticTo(baseX - unit * 0.8f, baseY - unit * 1.6f, baseX - unit * 1.0f + sw * 0.7f, baseY - unit * 2.15f)
    }
    val rightBranch = Path().apply {
        moveTo(baseX + sw * 0.5f, baseY - unit * 1.35f)
        quadraticTo(baseX + unit * 0.7f, baseY - unit * 1.75f, baseX + unit * 0.95f + sw * 0.8f, baseY - unit * 2.25f)
    }
    drawPath(main, color = color, style = stroke)
    drawPath(leftBranch, color = color, style = stroke)
    drawPath(rightBranch, color = color, style = stroke)
}

private fun DrawScope.drawBlinkingStarfish(
    center: Offset,
    outerRadius: Float,
    twinkleAlpha: Float
) {
    // Soft ambient twinkle glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF2C2).copy(alpha = 0.45f * twinkleAlpha),
                Color.Transparent
            ),
            center = center,
            radius = outerRadius * 1.85f
        ),
        center = center,
        radius = outerRadius * 1.85f
    )
    val innerRadius = outerRadius * 0.48f
    val path = Path().apply {
        for (i in 0 until 5) {
            val outerAngle = (-90f + i * 72f) * (PI / 180.0)
            val innerAngle = (-90f + i * 72f + 36f) * (PI / 180.0)
            val ox = center.x + cos(outerAngle).toFloat() * outerRadius
            val oy = center.y + sin(outerAngle).toFloat() * outerRadius
            val ix = center.x + cos(innerAngle).toFloat() * innerRadius
            val iy = center.y + sin(innerAngle).toFloat() * innerRadius
            if (i == 0) moveTo(ox, oy) else lineTo(ox, oy)
            lineTo(ix, iy)
        }
        close()
    }
    drawPath(path = path, color = TankStarfishFill)
    drawPath(
        path = path,
        color = TankStarfishOutline,
        style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.55f + 0.35f * twinkleAlpha),
        radius = 2.dp.toPx(),
        center = Offset(center.x - outerRadius * 0.16f, center.y - outerRadius * 0.18f)
    )
}

private fun DrawScope.drawSeashell(center: Offset, radius: Float) {
    drawArc(
        color = Color(0xFFF3E2E8),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(center.x - radius, center.y - radius * 0.8f),
        size = Size(radius * 2f, radius * 1.6f)
    )
    drawArc(
        color = Color(0xFFD5B7C4),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(center.x - radius, center.y - radius * 0.8f),
        size = Size(radius * 2f, radius * 1.6f),
        style = Stroke(width = 1.dp.toPx())
    )
}

private fun DrawScope.drawGlossyBubble(center: Offset, radius: Float, alpha: Float) {
    drawCircle(
        color = Color.White.copy(alpha = 0.24f * alpha),
        radius = radius,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.86f * alpha),
        radius = radius,
        center = center,
        style = Stroke(width = 1.1.dp.toPx())
    )
    if (radius >= 2.6.dp.toPx()) {
        drawCircle(
            color = Color.White.copy(alpha = 0.92f * alpha),
            radius = radius * 0.26f,
            center = Offset(center.x - radius * 0.34f, center.y - radius * 0.34f)
        )
    }
}

private fun DrawScope.drawSleepCrescentMoon(center: Offset, radius: Float, alpha: Float) {
    // Soft moon aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFEAF3FF).copy(alpha = 0.42f * alpha), Color.Transparent),
            center = center,
            radius = radius * 2.1f
        ),
        center = center,
        radius = radius * 2.1f
    )
    val moonOuter = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = center.x - radius,
                top = center.y - radius,
                right = center.x + radius,
                bottom = center.y + radius
            )
        )
    }
    val cutout = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = center.x - radius * 0.45f,
                top = center.y - radius * 1.05f,
                right = center.x + radius * 1.25f,
                bottom = center.y + radius * 0.65f
            )
        )
    }
    val crescent = Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, moonOuter, cutout)
    drawPath(path = crescent, color = Color(0xFFF3F8FF).copy(alpha = alpha))
}

private fun DrawScope.drawReactionRays(
    origin: Offset,
    alpha: Float,
    color: Color,
    mirrorX: Boolean = false
) {
    val dir = if (mirrorX) -1f else 1f
    val angles = listOf(-40f, -15f, 12f)
    angles.forEachIndexed { idx, deg ->
        val len = (if (idx == 1) 12.dp.toPx() else 9.dp.toPx())
        rotate(degrees = deg * dir, pivot = origin) {
            drawLine(
                color = color.copy(alpha = alpha * 0.94f),
                start = Offset(origin.x + 2.dp.toPx() * dir, origin.y),
                end = Offset(origin.x + len * dir, origin.y),
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawFloatingHeart(center: Offset, size: Float, alpha: Float) {
    val half = size / 2f
    val path = Path().apply {
        moveTo(center.x, center.y + half * 0.85f)
        cubicTo(
            center.x - half * 1.2f, center.y + half * 0.1f,
            center.x - half * 1.0f, center.y - half * 0.95f,
            center.x, center.y - half * 0.25f
        )
        cubicTo(
            center.x + half * 1.0f, center.y - half * 0.95f,
            center.x + half * 1.2f, center.y + half * 0.1f,
            center.x, center.y + half * 0.85f
        )
        close()
    }
    drawPath(path = path, color = Color(0xFFFFF4F7).copy(alpha = alpha * 0.96f))
    drawPath(
        path = path,
        color = Color(0xFFFFB6CE).copy(alpha = alpha * 0.80f),
        style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawSleepZzz(origin: Offset, timeSec: Float, alpha: Float) {
    val items = listOf(
        Triple(0f, 0f, 8.dp.toPx()),
        Triple(10.dp.toPx(), -14.dp.toPx(), 10.dp.toPx()),
        Triple(21.dp.toPx(), -30.dp.toPx(), 12.dp.toPx())
    )
    items.forEachIndexed { idx, (dx, dy, s) ->
        val drift = ((timeSec * 0.45f + idx * 0.28f) % 1f)
        val localAlpha = alpha * sin(drift * PI.toFloat()).coerceIn(0.2f, 1f)
        val cx = origin.x + dx + sin(timeSec * 1.5f + idx) * 2.dp.toPx()
        val cy = origin.y + dy - drift * 8.dp.toPx()
        val zPath = Path().apply {
            moveTo(cx, cy)
            lineTo(cx + s, cy)
            lineTo(cx, cy + s)
            lineTo(cx + s, cy + s)
        }
        drawPath(
            path = zPath,
            color = Color.White.copy(alpha = localAlpha * 0.92f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private fun DrawScope.drawGlassReflections(w: Float, h: Float) {
    // Subtle angled glass specular ribbon left-upper
    val sheen = Path().apply {
        moveTo(w * 0.05f, h * 0.06f)
        lineTo(w * 0.14f, h * 0.06f)
        lineTo(w * 0.07f, h * 0.36f)
        lineTo(w * 0.02f, h * 0.36f)
        close()
    }
    drawPath(
        path = sheen,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.26f), Color.Transparent),
            startY = h * 0.05f,
            endY = h * 0.36f
        )
    )
    // Soft white sparkle glint upper-right
    drawLine(
        color = Color.White.copy(alpha = 0.32f),
        start = Offset(w * 0.93f, h * 0.08f),
        end = Offset(w * 0.955f, h * 0.20f),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round
    )
}

@Composable
private fun AquariumDockItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tintColor: Color,
    haloColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(haloColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tintColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    letterSpacing = 0.1.sp
                ),
                color = textColor,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}


package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ai.BubbleHorizontalEdge
import com.example.ai.BubblePositionNormalized
import com.example.ai.LiveAvatarState
import com.example.ai.LiveCallConnectionState
import com.example.ai.LiveCallUiState
import com.example.ai.LunariBubblePositionStore
import com.example.ai.SharedPageContext
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val BubbleSkyDeep = Color(0xFF132D63)
private val BubbleSkyPastel = Color(0xFF8CC8FF)
private val BubbleCyanGlow = Color(0xFF67E8F9)
private val BubbleSoftWhite = Color(0xFFF6FAFF)
private val BubbleMintStatus = Color(0xFF3EF0B1)
private val BubbleAmberStatus = Color(0xFFFFCF5C)
private val BubbleRedEnd = Color(0xFFE04843)

/**
 * In-app 2D draggable floating Live Call bubble + expandable mini control panel.
 * Transparent container guarantees zero touch interception outside the bubble/panel itself,
 * leaving WebView scrolling, links, lists, and navigation 100% responsive underneath.
 */
@Composable
fun LunariFloatingLiveBubbleOverlay(
    state: LiveCallUiState,
    bottomInsetOffset: Dp,
    sharedPageContext: SharedPageContext?,
    onToggleMiniPanel: () -> Unit,
    onCollapseMiniPanel: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onRetryCall: () -> Unit,
    onEndCall: () -> Unit,
    onOpenFullScreen: () -> Unit,
    onExplainSharedPage: () -> Unit,
    onLifecycleBackgroundChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.shouldShowFloatingBubble) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> onLifecycleBackgroundChanged(true)
                Lifecycle.Event.ON_START -> onLifecycleBackgroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val bubbleCoreSize = 72.dp
    val bubbleOuterSize = 80.dp
    val edgeMargin = 12.dp

    val topBarInsetPx = WindowInsets.statusBars.getTop(density).toFloat()
    val navBarInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("lunari_floating_live_overlay")
    ) {
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val viewportHeightPx = with(density) { maxHeight.toPx() }
        val bubblePx = with(density) { bubbleOuterSize.toPx() }
        val marginPx = with(density) { edgeMargin.toPx() }
        val bottomReservePx = navBarInsetPx + with(density) { bottomInsetOffset.toPx() }

        val minX = marginPx
        val maxX = maxOf(minX, viewportWidthPx - bubblePx - marginPx)
        val minY = topBarInsetPx + marginPx
        val maxY = maxOf(minY, viewportHeightPx - bubblePx - bottomReservePx)

        val initialNorm = remember { LunariBubblePositionStore.load(context) }
        val initialResolved = remember(minX, maxX, minY, maxY) {
            LunariBubblePositionStore.resolvePx(initialNorm, minX, maxX, minY, maxY)
        }

        val offsetX = remember { Animatable(initialResolved.first) }
        val offsetY = remember { Animatable(initialResolved.second) }
        var isDragging by remember { mutableStateOf(false) }
        var normalizedState by remember { mutableStateOf(initialNorm) }

        // Keep bubble within safe viewport bounds on rotation or mini-player height changes
        LaunchedEffect(minX, maxX, minY, maxY) {
            if (!isDragging) {
                val target = LunariBubblePositionStore.resolvePx(normalizedState, minX, maxX, minY, maxY)
                offsetX.snapTo(target.first)
                offsetY.snapTo(target.second)
            }
        }

        val dragScale by animateFloatAsState(
            targetValue = if (isDragging) 1.07f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
            label = "bubble_drag_scale"
        )

        // Expanded Mini Control Panel anchored near the bubble (never full-screen)
        val panelWidthDp = minOf(304.dp, maxWidth - 24.dp)
        val panelWidthPx = with(density) { panelWidthDp.toPx() }
        val estimatedPanelHeightPx = with(density) { 276.dp.toPx() }
        val panelX = if (offsetX.value < (minX + maxX) * 0.5f) {
            minX
        } else {
            (maxX + bubblePx - panelWidthPx).coerceAtLeast(minX)
        }
        val showPanelAbove = offsetY.value > (minY + maxY) * 0.52f
        val rawPanelY = if (showPanelAbove) {
            offsetY.value - estimatedPanelHeightPx - with(density) { 10.dp.toPx() }
        } else {
            offsetY.value + bubblePx + with(density) { 10.dp.toPx() }
        }
        val panelY = rawPanelY.coerceIn(minY, maxOf(minY, maxY + bubblePx - estimatedPanelHeightPx))

        AnimatedVisibility(
            visible = state.isMiniPanelExpanded,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.90f, animationSpec = spring()),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier.offset {
                IntOffset(panelX.roundToInt(), panelY.roundToInt())
            }
        ) {
            LiveMiniControlPanel(
                state = state,
                sharedPageContext = sharedPageContext,
                panelWidth = panelWidthDp,
                onCollapse = onCollapseMiniPanel,
                onToggleMute = onToggleMute,
                onTogglePause = onTogglePause,
                onToggleSpeaker = onToggleSpeaker,
                onRetry = onRetryCall,
                onEndCall = onEndCall,
                onOpenFullScreen = onOpenFullScreen,
                onExplainSharedPage = onExplainSharedPage
            )
        }

        // Draggable Floating Live Call Bubble (64–76dp visual core inside 80dp halo box)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
                .size(bubbleOuterSize)
                .graphicsLayer {
                    scaleX = dragScale
                    scaleY = dragScale
                }
                .pointerInput(minX, maxX, minY, maxY) {
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                        },
                        onDragEnd = {
                            isDragging = false
                            val currentX = offsetX.value
                            val currentY = offsetY.value.coerceIn(minY, maxY)
                            val edge = LunariBubblePositionStore.computeSnappedEdge(currentX, minX, maxX)
                            val snapX = if (edge == BubbleHorizontalEdge.LEFT) minX else maxX
                            val norm = LunariBubblePositionStore.computeNormalized(
                                xPx = snapX,
                                yPx = currentY,
                                minX = minX,
                                maxX = maxX,
                                minY = minY,
                                maxY = maxY,
                                edge = edge
                            )
                            normalizedState = norm
                            LunariBubblePositionStore.save(context, norm)
                            scope.launch {
                                offsetY.snapTo(currentY)
                                offsetX.animateTo(
                                    targetValue = snapX,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f)
                                )
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            val edge = LunariBubblePositionStore.computeSnappedEdge(offsetX.value, minX, maxX)
                            val snapX = if (edge == BubbleHorizontalEdge.LEFT) minX else maxX
                            scope.launch {
                                offsetX.animateTo(snapX, spring(dampingRatio = 0.75f, stiffness = 400f))
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val nx = (offsetX.value + dragAmount.x).coerceIn(minX, maxX)
                            val ny = (offsetY.value + dragAmount.y).coerceIn(minY, maxY)
                            scope.launch {
                                offsetX.snapTo(nx)
                                offsetY.snapTo(ny)
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggleMiniPanel
                )
                .semantics {
                    contentDescription = "Gelembung Live Call Lunari, ketuk untuk kontrol atau geser untuk memindahkan posisi"
                }
                .testTag("lunari_floating_live_bubble")
        ) {
            BubbleGlassBackdropAndStars(
                state = state,
                modifier = Modifier.fillMaxSize()
            )

            val activeSpeechAmp = when {
                state.isPaused -> 0f
                state.avatarState == LiveAvatarState.SPEAKING -> state.outputAmplitude
                state.avatarState == LiveAvatarState.LISTENING -> state.inputAmplitude
                else -> 0f
            }

            LunariAquariumView(
                animationState = state.avatarState.toLunariAnimationState(),
                speechAmplitude = activeSpeechAmp,
                size = bubbleCoreSize,
                showSplashDrops = false
            )

            // Status / Connection dot badge
            val badgeColor = when {
                state.connectionState == LiveCallConnectionState.ERROR ||
                    state.connectionState == LiveCallConnectionState.DISCONNECTED ||
                    state.avatarState == LiveAvatarState.ERROR ||
                    state.avatarState == LiveAvatarState.DISCONNECTED -> BubbleRedEnd
                state.isPaused -> BubbleAmberStatus
                state.connectionState == LiveCallConnectionState.CONNECTING ||
                    state.connectionState == LiveCallConnectionState.RECONNECTING ||
                    state.avatarState == LiveAvatarState.CONNECTING ||
                    state.avatarState == LiveAvatarState.RECONNECTING ||
                    state.avatarState == LiveAvatarState.THINKING -> BubbleAmberStatus
                state.avatarState == LiveAvatarState.SPEAKING ||
                    state.avatarState == LiveAvatarState.INTERRUPTED -> BubbleCyanGlow
                else -> BubbleMintStatus
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
                    .testTag("lunari_live_bubble_status_dot")
            )

            // Muted mic badge on bottom-left when muted
            if (state.isMuted && state.isCallActive) {
                Surface(
                    shape = CircleShape,
                    color = BubbleRedEnd,
                    border = BorderStroke(1.dp, Color.White),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 5.dp, bottom = 5.dp)
                        .size(20.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MicOff,
                            contentDescription = "Mikrofon dibisukan",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BubbleGlassBackdropAndStars(
    state: LiveCallUiState,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "bubble_aura")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "star_orbit"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val reactiveBoost = when {
        state.isPaused -> 0f
        state.avatarState == LiveAvatarState.SPEAKING -> state.outputAmplitude * 0.20f
        state.avatarState == LiveAvatarState.LISTENING -> state.inputAmplitude * 0.16f
        state.avatarState == LiveAvatarState.HAPPY -> 0.18f
        else -> 0f
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.45f
        val glowRadius = (baseRadius * (pulse + reactiveBoost)).coerceAtMost(size.minDimension * 0.50f)

        val glowColor = when {
            state.connectionState == LiveCallConnectionState.ERROR ||
                state.avatarState == LiveAvatarState.ERROR -> Color(0xFFFF7B74)
            state.avatarState == LiveAvatarState.SPEAKING -> BubbleCyanGlow
            state.avatarState == LiveAvatarState.INTERRUPTED ||
                state.avatarState == LiveAvatarState.HAPPY -> Color(0xFF9AF7D8)
            state.avatarState == LiveAvatarState.THINKING ||
                state.avatarState == LiveAvatarState.CONNECTING ||
                state.avatarState == LiveAvatarState.RECONNECTING -> BubbleAmberStatus
            else -> BubbleSkyPastel
        }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor.copy(alpha = 0.46f),
                    glowColor.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = center,
                radius = glowRadius
            ),
            radius = glowRadius,
            center = center
        )

        if (state.avatarState == LiveAvatarState.SPEAKING || state.avatarState == LiveAvatarState.LISTENING) {
            drawCircle(
                color = BubbleCyanGlow.copy(alpha = 0.42f),
                radius = glowRadius * 0.94f,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        // Subtle orbiting star particles (higher twinkle in HAPPY state)
        val starCount = if (state.avatarState == LiveAvatarState.HAPPY) 4 else 2
        for (i in 0 until starCount) {
            val theta = orbitAngle + i * ((2f * PI.toFloat()) / starCount)
            val rOrbit = size.minDimension * 0.44f
            val sx = center.x + cos(theta) * rOrbit
            val sy = center.y + sin(theta) * rOrbit
            val starSize = (if (state.avatarState == LiveAvatarState.HAPPY) 4.2.dp else 2.8.dp).toPx()
            val inner = starSize * 0.32f
            val path = Path().apply {
                moveTo(sx, sy - starSize)
                quadraticTo(sx + inner, sy - inner, sx + starSize, sy)
                quadraticTo(sx + inner, sy + inner, sx, sy + starSize)
                quadraticTo(sx - inner, sy + inner, sx - starSize, sy)
                quadraticTo(sx - inner, sy - inner, sx, sy - starSize)
                close()
            }
            drawPath(path, color = BubbleSoftWhite.copy(alpha = 0.86f))
        }
    }
}

@Composable
private fun LiveMiniControlPanel(
    state: LiveCallUiState,
    sharedPageContext: SharedPageContext?,
    panelWidth: Dp,
    onCollapse: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onRetry: () -> Unit,
    onEndCall: () -> Unit,
    onOpenFullScreen: () -> Unit,
    onExplainSharedPage: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = BubbleSkyDeep.copy(alpha = 0.95f),
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    BubbleSoftWhite.copy(alpha = 0.50f),
                    BubbleCyanGlow.copy(alpha = 0.55f)
                )
            )
        ),
        shadowElevation = 18.dp,
        modifier = Modifier
            .width(panelWidth)
            .testTag("lunari_live_mini_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF173672).copy(alpha = 0.96f),
                            Color(0xFF102552).copy(alpha = 0.98f)
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Lunari mini mascot + Name + Live status + Fullscreen & Minimize-to-bubble
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF2855A8),
                    border = BorderStroke(1.dp, BubbleCyanGlow.copy(alpha = 0.6f)),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LunariMascotView(
                            animationState = state.avatarState.toLunariAnimationState(),
                            speechAmplitude = maxOf(state.inputAmplitude, state.outputAmplitude),
                            size = 40.dp,
                            showAmbientHalo = false,
                            enableLottieEffects = false
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Lunari",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (state.isCallActive) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = BubbleCyanGlow.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = formatCallSeconds(state.callDurationSeconds),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BubbleSoftWhite,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = state.statusBannerText,
                        style = MaterialTheme.typography.bodySmall,
                        color = BubbleSkyPastel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("live_mini_panel_status")
                    )
                }

                IconButton(
                    onClick = onOpenFullScreen,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("live_bubble_fullscreen_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Buka tampilan penuh Live Call",
                        tint = BubbleSoftWhite.copy(alpha = 0.85f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("live_bubble_minimize_panel_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = "Perkecil panel ke bubble tanpa mengakhiri panggilan",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Live Audio Level Visualizer + Latest Transcript Line
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniPanelWaveform(
                        amplitude = if (state.isPaused) 0f else maxOf(state.inputAmplitude, state.outputAmplitude),
                        isActive = state.isCallActive && !state.isPaused
                    )
                    val lastTranscript = state.transcripts.lastOrNull()?.text
                    Text(
                        text = when {
                            !lastTranscript.isNullOrBlank() -> lastTranscript
                            state.isPaused -> "Panggilan dijeda sementara"
                            state.isMuted -> "Mikrofon dibisukan"
                            else -> "Bicara bebas sambil membuka halaman lain"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = BubbleSoftWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Opt-in Shared Page Context Pill (Privacy-by-consent)
            if (sharedPageContext != null && sharedPageContext.isShareable && state.isCallActive) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1B527A).copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, BubbleCyanGlow.copy(alpha = 0.48f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = BubbleCyanGlow,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = sharedPageContext.title.ifBlank { "Halaman dibagikan" },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onExplainSharedPage,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("live_bubble_explain_page_btn")
                        ) {
                            Text(
                                text = "Jelaskan",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = BubbleCyanGlow
                            )
                        }
                    }
                }
            }

            // Error / Retry Card when disconnected
            if (state.connectionState == LiveCallConnectionState.ERROR ||
                state.connectionState == LiveCallConnectionState.DISCONNECTED
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = state.errorMessage ?: "Koneksi Live Call terhenti.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFB4AE),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BubbleCyanGlow,
                            contentColor = BubbleSkyDeep
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("live_bubble_retry_btn")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Coba Lagi", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Control Row: Mute Mic | Pause/Resume | Speaker | End Call
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onToggleMute,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (state.isMuted) Color(0xFF475569) else Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("live_bubble_mute_btn")
                ) {
                    Icon(
                        imageVector = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (state.isMuted) "Aktifkan mikrofon" else "Bisukan mikrofon"
                    )
                }

                FilledIconButton(
                    onClick = onTogglePause,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (state.isPaused) BubbleAmberStatus.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.16f),
                        contentColor = if (state.isPaused) BubbleAmberStatus else Color.White
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("live_bubble_pause_btn")
                ) {
                    Icon(
                        imageVector = if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (state.isPaused) "Lanjutkan Live Call" else "Jeda Live Call"
                    )
                }

                FilledIconButton(
                    onClick = onToggleSpeaker,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.16f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("live_bubble_speaker_btn")
                ) {
                    Icon(
                        imageVector = if (state.isSpeakerOn) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        contentDescription = if (state.isSpeakerOn) "Matikan speakerphone" else "Aktifkan speakerphone"
                    )
                }

                FilledIconButton(
                    onClick = onEndCall,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = BubbleRedEnd,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("live_bubble_end_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = "Akhiri Live Call"
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPanelWaveform(
    amplitude: Float,
    isActive: Boolean
) {
    val hasRealAudio = isActive && amplitude >= 0.025f
    val infinite = rememberInfiniteTransition(label = "mini_panel_wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp)
    ) {
        val offsets = listOf(0f, 0.9f, 1.8f, 2.7f, 3.6f)
        offsets.forEach { shift ->
            val level = if (!hasRealAudio) {
                0f
            } else {
                amplitude.coerceIn(0f, 1f) * (0.35f + 0.65f * abs(sin(phase + shift)))
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((4.5f + level * 16f).dp)
                    .clip(CircleShape)
                    .background(BubbleCyanGlow.copy(alpha = if (hasRealAudio) 1f else 0.35f))
            )
        }
    }
}

private fun formatCallSeconds(totalSeconds: Long): String {
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

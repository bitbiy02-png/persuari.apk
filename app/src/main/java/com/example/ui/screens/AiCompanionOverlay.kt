package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ai.AiAssistantUiState
import com.example.ai.AiChatMessage
import com.example.ai.AiChatRole
import com.example.ai.AiRequestPhase
import com.example.ai.AiSpeechLanguage
import com.example.ai.BubbleHorizontalEdge
import com.example.ai.LunariAnimationState
import com.example.ai.LunariBubblePositionStore
import com.example.ai.PendingAiAction
import com.example.ai.SharedPageContext
import com.example.ui.components.BoundedAsyncImage
import com.example.ui.components.LunariAquariumView
import com.example.ui.components.LunariMarkdownText
import com.example.ui.components.LunariMascotView
import com.example.ui.components.rememberSafeImagePicker
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkCharcoal
import com.example.ui.theme.InkError
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PaperCardSurface
import com.example.ui.theme.Terracotta
import com.example.ui.theme.TerracottaSoft
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

// Cosmic Celestial Blue Palette (Reference Image 1 & 2)
private val CosmicSkyTop = Color(0xFF142856)
private val CosmicSkyMid = Color(0xFF3E6EC6)
private val CosmicSkyLower = Color(0xFF9AC0F5)
private val CosmicSkyMist = Color(0xFFD8E7FE)

private val HeroGlassTop = Color(0xFF1A3670)
private val HeroGlassMid = Color(0xFF3969BE)
private val HeroGlassBottom = Color(0xFF7CA9EE)

private val UserBubbleNavy = Color(0xFF1A315E)
private val AssistantBubbleWhite = Color(0xFFFCFDFF)
private val AssistantInkNavy = Color(0xFF16294C)
private val ListenPillBg = Color(0xFFDCE8FC)
private val ListenPillInk = Color(0xFF1D3E78)
private val SendBtnStart = Color(0xFF2855B2)
private val SendBtnEnd = Color(0xFF568AEF)
private val MantaAccentBlue = Color(0xFF56A8FF)
private val StatusMintGreen = Color(0xFF43E9A4)

@Composable
fun AiCompanionFloatingOverlay(
    state: AiAssistantUiState,
    bottomInsetOffset: Dp,
    onOpenAssistant: () -> Unit,
    onFloatingMascotTap: () -> Unit = onOpenAssistant,
    onCloseAssistant: () -> Unit,
    onMinimizeAssistant: () -> Unit,
    onToggleFloatingMinimized: (Boolean) -> Unit,
    onTogglePopupExpanded: () -> Unit,
    onInputDraftChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onAttachImage: (Uri) -> Unit = {},
    onClearPendingImage: () -> Unit = {},
    onCancelGeneration: () -> Unit = {},
    onRetryLastPrompt: () -> Unit,
    onClearConversation: () -> Unit,
    onMicClick: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onTtsPlayPause: (AiChatMessage?) -> Unit,
    onTtsStop: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleRestMode: () -> Unit = {},
    onMascotHeroTap: () -> Unit = {},
    onConfirmPendingAction: () -> Unit,
    onCancelPendingAction: () -> Unit,
    onDismissMicError: () -> Unit,
    onStartLiveCall: () -> Unit = {},
    onOpenVoiceSettings: () -> Unit = {},
    onMessageCopied: (String) -> Unit = {},
    onHideBubble: () -> Unit = {},
    onShowBubble: () -> Unit = {},
    sharedPageContext: SharedPageContext? = null,
    onToggleLunariView: () -> Unit = {},
    onClearSharedPageContext: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var doubleTapMenuOpen by remember { mutableStateOf(false) }
    var hiddenBubbleMenuOpen by remember { mutableStateOf(false) }

    val bubbleCallPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartLiveCall()
        } else {
            onMicPermissionDenied()
        }
    }

    val launchBubbleCall = {
        doubleTapMenuOpen = false
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onStartLiveCall()
        } else {
            bubbleCallPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(doubleTapMenuOpen, state.isOpen, state.isFloatingBubbleHidden) {
        if (state.isOpen || state.isFloatingBubbleHidden) {
            doubleTapMenuOpen = false
        } else if (doubleTapMenuOpen) {
            delay(5000L)
            doubleTapMenuOpen = false
        }
    }

    LaunchedEffect(hiddenBubbleMenuOpen, state.isOpen, state.isFloatingBubbleHidden) {
        if (state.isOpen || !state.isFloatingBubbleHidden) {
            hiddenBubbleMenuOpen = false
        } else if (hiddenBubbleMenuOpen) {
            delay(4500L)
            hiddenBubbleMenuOpen = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Discreet tiny mini bubble when Lunari is hidden so user can easily show/hide anytime
        AnimatedVisibility(
            visible = !state.isOpen && state.isFloatingBubbleHidden,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.8f, animationSpec = spring()),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.8f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 6.dp, bottom = bottomInsetOffset)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(
                    visible = hiddenBubbleMenuOpen,
                    enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.9f),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = {
                                hiddenBubbleMenuOpen = false
                                onShowBubble()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = CosmicSkyTop.copy(alpha = 0.95f),
                            border = BorderStroke(1.dp, MantaAccentBlue.copy(alpha = 0.55f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ai_floating_show_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = "Tampilkan Lunari",
                                    tint = MantaAccentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Tampilkan Lunari",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Surface(
                            onClick = {
                                hiddenBubbleMenuOpen = false
                                onOpenAssistant()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xE61F2937),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ai_floating_hidden_open_chat_chip")
                        ) {
                            Text(
                                text = "Buka Chat",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { hiddenBubbleMenuOpen = !hiddenBubbleMenuOpen }
                        .testTag("ai_floating_hidden_mini_bubble")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = CosmicSkyTop.copy(alpha = if (hiddenBubbleMenuOpen) 0.94f else 0.72f),
                        border = BorderStroke(
                            1.dp,
                            MantaAccentBlue.copy(alpha = if (hiddenBubbleMenuOpen) 0.8f else 0.45f)
                        ),
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = "Opsi tampilkan Lunari",
                                tint = if (hiddenBubbleMenuOpen) Color.White else Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2D Draggable Floating Companion (hidden when Lunari View sheet is open OR user chose Sembunyikan)
        if (!state.isOpen && !state.isFloatingBubbleHidden) {
            val bubbleOuterSize = 80.dp
            val edgeMargin = 12.dp
            val topBarInsetPx = WindowInsets.statusBars.getTop(density).toFloat()
            val navBarInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat()

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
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

                LaunchedEffect(minX, maxX, minY, maxY) {
                    if (!isDragging) {
                        val target = LunariBubblePositionStore.resolvePx(normalizedState, minX, maxX, minY, maxY)
                        offsetX.snapTo(target.first)
                        offsetY.snapTo(target.second)
                    }
                }

                val dragScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.08f else 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
                    label = "idle_bubble_drag_scale"
                )

                val isOnRightHalf = offsetX.value >= (minX + maxX) * 0.5f

                if (state.isFloatingMinimized) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 14.dp, bottom = bottomInsetOffset)
                    ) {
                        Surface(
                            onClick = onHideBubble,
                            shape = CircleShape,
                            color = CosmicSkyTop.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, MantaAccentBlue.copy(alpha = 0.45f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .testTag("ai_floating_hide_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = "Sembunyikan Lunari",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = onOpenAssistant,
                            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 12.dp, bottomEnd = 12.dp),
                            color = CosmicSkyTop.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MantaAccentBlue.copy(alpha = 0.50f)),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ai_floating_restore_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LunariMascotView(
                                    animationState = state.animationState,
                                    speechAmplitude = state.speechAmplitude,
                                    size = 32.dp,
                                    showAmbientHalo = false,
                                    enableLottieEffects = false
                                )
                                Text(
                                    text = stringResource(R.string.ai_companion_name),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                } else {
                    // Double-tap Quick Action Menu: EXACTLY 3 buttons (Sembunyikan, Call, On/Off Lunari View)
                    val menuWidthDp = 192.dp
                    val menuWidthPx = with(density) { menuWidthDp.toPx() }
                    val estimatedMenuHeightPx = with(density) { 156.dp.toPx() }
                    val menuX = if (isOnRightHalf) {
                        (maxX + bubblePx - menuWidthPx).coerceAtLeast(minX)
                    } else {
                        minX
                    }
                    val showMenuAbove = offsetY.value > (minY + maxY) * 0.45f
                    val rawMenuY = if (showMenuAbove) {
                        offsetY.value - estimatedMenuHeightPx - with(density) { 8.dp.toPx() }
                    } else {
                        offsetY.value + bubblePx + with(density) { 8.dp.toPx() }
                    }
                    val menuY = rawMenuY.coerceIn(minY, maxOf(minY, maxY + bubblePx - estimatedMenuHeightPx))

                    AnimatedVisibility(
                        visible = doubleTapMenuOpen,
                        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.88f, animationSpec = spring()),
                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.90f),
                        modifier = Modifier.offset {
                            IntOffset(menuX.roundToInt(), menuY.roundToInt())
                        }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = CosmicSkyTop.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .width(menuWidthDp)
                                .testTag("ai_floating_double_tap_menu")
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // 1. Sembunyikan
                                Surface(
                                    onClick = {
                                        doubleTapMenuOpen = false
                                        onHideBubble()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_floating_hide_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VisibilityOff,
                                            contentDescription = "Sembunyikan",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Sembunyikan",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                // 2. Call (Voice Live Call)
                                Surface(
                                    onClick = launchBubbleCall,
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF1F6E66).copy(alpha = 0.85f),
                                    border = BorderStroke(0.8.dp, Color(0xFF8FFFE5).copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_floating_call_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Call,
                                            contentDescription = "Call Lunari",
                                            tint = Color(0xFFA8FFEA),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Call Lunari",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                // 3. On/Off Lunari View
                                Surface(
                                    onClick = {
                                        onToggleLunariView()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (state.isLunariViewEnabled) {
                                        MantaAccentBlue.copy(alpha = 0.28f)
                                    } else {
                                        Color.White.copy(alpha = 0.10f)
                                    },
                                    border = BorderStroke(
                                        0.8.dp,
                                        if (state.isLunariViewEnabled) MantaAccentBlue.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.20f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_floating_view_toggle_chip")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (state.isLunariViewEnabled) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                            contentDescription = "Toggle Lunari View",
                                            tint = if (state.isLunariViewEnabled) StatusMintGreen else Color.White.copy(alpha = 0.75f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (state.isLunariViewEnabled) "Lunari View: ON" else "Lunari View: OFF",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2D Draggable Floating Bubble Core
                    Box(
                        contentAlignment = Alignment.TopEnd,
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
                                        doubleTapMenuOpen = false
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
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(top = 4.dp, end = 4.dp)
                                .size(74.dp)
                                .clip(CircleShape)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = {
                                            doubleTapMenuOpen = false
                                            onFloatingMascotTap()
                                            onOpenAssistant()
                                        },
                                        onDoubleTap = {
                                            doubleTapMenuOpen = !doubleTapMenuOpen
                                        }
                                    )
                                }
                                .testTag("ai_floating_mascot_btn")
                        ) {
                            LunariAquariumView(
                                animationState = if (doubleTapMenuOpen) LunariAnimationState.HAPPY else state.animationState,
                                speechAmplitude = state.speechAmplitude,
                                size = 74.dp,
                                showSplashDrops = false
                            )
                        }

                        // Collapse floating bubble into discreet side pill
                        Surface(
                            onClick = {
                                doubleTapMenuOpen = false
                                onToggleFloatingMinimized(true)
                            },
                            shape = CircleShape,
                            color = AssistantBubbleWhite.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, Color(0xFFBBD2F8)),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(26.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("ai_floating_collapse_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = stringResource(R.string.ai_minimize_assistant_desc),
                                    tint = CosmicSkyTop,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // Status dot: green when listening/Lunari View ON with page context, amber thinking, blue speaking
                        val dotColor = when {
                            state.isListening -> StatusMintGreen
                            state.isSpeaking -> MantaAccentBlue
                            state.isThinking -> Color(0xFFFFC857)
                            state.isLunariViewEnabled && sharedPageContext?.isShareable == true -> StatusMintGreen
                            !state.isLunariViewEnabled -> Color(0xFF94A3B8)
                            else -> null
                        }
                        if (dotColor != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(start = 6.dp, bottom = 6.dp)
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                    }
                }
            }
        }

        // Modal Scrim + Celestial Glass Chat Room Sheet
        AnimatedVisibility(
            visible = state.isOpen,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            BackHandler(enabled = state.isOpen) {
                onMinimizeAssistant()
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isCompact = maxWidth < 600.dp

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0A142D).copy(alpha = if (isCompact) 0.45f else 0.18f))
                        .clickable { onMinimizeAssistant() }
                )

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    val sheetMaxHeight = if (state.isPopupExpanded) maxHeight * 0.98f else maxHeight * 0.92f
                    val sheetMinHeight = minOf(240.dp, sheetMaxHeight)

                    AnimatedVisibility(
                        visible = state.isOpen,
                        enter = slideInVertically(
                            initialOffsetY = { it / 2 },
                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
                        ) + fadeIn(tween(180)),
                        exit = slideOutVertically(
                            targetOffsetY = { it / 2 },
                            animationSpec = tween(160)
                        ) + fadeOut(tween(140)),
                        modifier = if (isCompact) {
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .heightIn(min = sheetMinHeight, max = sheetMaxHeight)
                        } else {
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 20.dp, bottom = 16.dp, top = 12.dp)
                                .width(if (state.isPopupExpanded) 460.dp else 400.dp)
                                .heightIn(min = minOf(320.dp, maxHeight * 0.92f), max = maxHeight * 0.92f)
                        }
                    ) {
                        val panelShape = if (isCompact) {
                            RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                        } else {
                            RoundedCornerShape(28.dp)
                        }
                        Surface(
                            shape = panelShape,
                            color = CosmicSkyTop,
                            shadowElevation = 20.dp,
                            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.34f)),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("ai_assistant_sheet")
                        ) {
                            AiAssistantPanelContent(
                                state = state,
                                isCompact = isCompact,
                                onClose = onCloseAssistant,
                                onMinimize = onMinimizeAssistant,
                                onToggleExpand = onTogglePopupExpanded,
                                onInputDraftChange = onInputDraftChange,
                                onSendMessage = onSendMessage,
                                onAttachImage = onAttachImage,
                                onClearPendingImage = onClearPendingImage,
                                onCancelGeneration = onCancelGeneration,
                                onRetryLastPrompt = onRetryLastPrompt,
                                onClearConversation = onClearConversation,
                                onMicClick = onMicClick,
                                onMicPermissionDenied = onMicPermissionDenied,
                                onToggleAutoSpeak = onToggleAutoSpeak,
                                onTtsPlayPause = onTtsPlayPause,
                                onTtsStop = onTtsStop,
                                onToggleLanguage = onToggleLanguage,
                                onToggleRestMode = onToggleRestMode,
                                onMascotHeroTap = onMascotHeroTap,
                                onConfirmPendingAction = onConfirmPendingAction,
                                onCancelPendingAction = onCancelPendingAction,
                                onDismissMicError = onDismissMicError,
                                onStartLiveCall = onStartLiveCall,
                                onOpenVoiceSettings = onOpenVoiceSettings,
                                onMessageCopied = onMessageCopied,
                                sharedPageContext = sharedPageContext,
                                onToggleLunariView = onToggleLunariView,
                                onClearSharedPageContext = onClearSharedPageContext
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiAssistantPanelContent(
    state: AiAssistantUiState,
    isCompact: Boolean,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onToggleExpand: () -> Unit,
    onInputDraftChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onAttachImage: (Uri) -> Unit,
    onClearPendingImage: () -> Unit,
    onCancelGeneration: () -> Unit,
    onRetryLastPrompt: () -> Unit,
    onClearConversation: () -> Unit,
    onMicClick: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onTtsPlayPause: (AiChatMessage?) -> Unit,
    onTtsStop: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleRestMode: () -> Unit,
    onMascotHeroTap: () -> Unit,
    onConfirmPendingAction: () -> Unit,
    onCancelPendingAction: () -> Unit,
    onDismissMicError: () -> Unit,
    onStartLiveCall: () -> Unit,
    onOpenVoiceSettings: () -> Unit,
    onMessageCopied: (String) -> Unit,
    sharedPageContext: SharedPageContext? = null,
    onToggleLunariView: () -> Unit = {},
    onClearSharedPageContext: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val listState = rememberLazyListState()
    var showPermissionNotice by remember { mutableStateOf(false) }
    var photoPickerError by remember { mutableStateOf<String?>(null) }
    var zoomedImagePath by remember { mutableStateOf<String?>(null) }

    val safePhotoPicker = rememberSafeImagePicker(
        onImagePicked = { uri ->
            photoPickerError = null
            onAttachImage(uri)
        },
        onError = { err ->
            photoPickerError = err
        }
    )

    if (!zoomedImagePath.isNullOrBlank()) {
        Dialog(
            onDismissRequest = { zoomedImagePath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { zoomedImagePath = null }
            ) {
                BoundedAsyncImage(
                    model = File(zoomedImagePath!!),
                    contentDescription = "Pratinjau foto penuh",
                    contentScale = ContentScale.Fit,
                    preferRgb565 = false,
                    maxDecodePx = 1440,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { zoomedImagePath = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup pratinjau foto",
                        tint = Color.White
                    )
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showPermissionNotice = false
            onMicClick()
        } else {
            showPermissionNotice = true
            onMicPermissionDenied()
        }
    }

    val liveCallPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showPermissionNotice = false
            onStartLiveCall()
        } else {
            showPermissionNotice = true
            onMicPermissionDenied()
        }
    }

    val handleMicTap = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showPermissionNotice = false
            onMicClick()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val handleStartLiveCallTap = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            showPermissionNotice = false
            onStartLiveCall()
        } else {
            liveCallPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(
        state.messages.size,
        state.pendingAction,
        state.errorMessage,
        state.micError,
        isImeVisible
    ) {
        val visibleCount = state.messages.count { !(it.isStreaming && it.text.isBlank()) }
        val extraItems = (if (visibleCount == 0 && state.messages.isEmpty()) 1 else 0) +
            (if (state.isThinking) 1 else 0) +
            (if (state.pendingAction != null) 1 else 0) +
            (if (state.errorMessage != null) 1 else 0)
        val total = maxOf(listState.layoutInfo.totalItemsCount, visibleCount + extraItems)
        if (total > 0) {
            listState.scrollToItem(total - 1)
        }
    }

    val lastMsgLength = state.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(lastMsgLength) {
        if (state.requestPhase == AiRequestPhase.STREAMING) {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (total > 0 && lastVisible >= total - 2) {
                listState.scrollToItem(total - 1)
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        CosmicSkyTop,
                        CosmicSkyMid,
                        CosmicSkyLower,
                        CosmicSkyMist
                    )
                )
            )
    ) {
        val isCompactHeight = maxHeight < 540.dp
        // Subtle celestial clouds & stars backdrop (matching Reference Image 1)
        CosmicBackdropCanvas(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // 1. TOP WINDOW HANDLE & UTILITY ROW
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ai_overlay_back_btn")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Rest / Sleep quick toggle pill
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (state.isRestModeEnabled || state.animationState == LunariAnimationState.SLEEP) {
                            Color(0xFF7B8CE8).copy(alpha = 0.38f)
                        } else {
                            Color.White.copy(alpha = 0.14f)
                        },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("ai_rest_mode_toggle")
                            .clickable { onToggleRestMode() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = stringResource(R.string.ai_rest_mode_desc),
                                tint = Color(0xFFE3ECFF),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (state.isRestModeEnabled || state.animationState == LunariAnimationState.SLEEP) {
                                    "Bangunkan"
                                } else {
                                    "Istirahat"
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Minimalist Lunari View ON/OFF pill (always visible at top)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (state.isLunariViewEnabled) {
                            MantaAccentBlue.copy(alpha = 0.28f)
                        } else {
                            Color.White.copy(alpha = 0.12f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (state.isLunariViewEnabled) MantaAccentBlue.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.24f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("ai_lunari_view_status_pill")
                            .clickable { onToggleLunariView() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (state.isLunariViewEnabled) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = "Status Lunari View",
                                tint = if (state.isLunariViewEnabled) StatusMintGreen else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (state.isLunariViewEnabled) "View ON" else "View OFF",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                if (isCompact) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.35f))
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onOpenVoiceSettings,
                        modifier = Modifier
                            .size(36.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("ai_voice_settings_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.ai_voice_settings_desc),
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier
                            .size(36.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("ai_expand_button")
                    ) {
                        Icon(
                            imageVector = if (state.isPopupExpanded) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                            contentDescription = "Ubah ukuran panel",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(36.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("ai_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.ai_close_assistant_desc),
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // 2. COSMIC HERO GLASS CARD ("Lunari ✦" + Living Mascot + Pills + Playback/Clear Bar)
            val heroPaddingH = if (isImeVisible || isCompactHeight) 12.dp else 14.dp
            val compactHero = isImeVisible || isCompactHeight
            Surface(
                shape = RoundedCornerShape(if (compactHero) 22.dp else 26.dp),
                color = Color.Transparent,
                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.42f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = heroPaddingH, vertical = if (compactHero) 2.dp else 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    HeroGlassTop.copy(alpha = 0.90f),
                                    HeroGlassMid.copy(alpha = 0.84f),
                                    HeroGlassBottom.copy(alpha = 0.80f)
                                )
                            )
                        )
                ) {
                    HeroCardCloudOverlay(modifier = Modifier.matchParentSize())

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 14.dp,
                                end = 12.dp,
                                top = if (compactHero) 6.dp else 12.dp,
                                bottom = if (compactHero) 6.dp else 12.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(if (compactHero) 4.dp else 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(if (compactHero) 2.dp else 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.ai_companion_name),
                                        style = if (isImeVisible) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFFEAF4FF),
                                        modifier = Modifier.size(if (isImeVisible) 15.dp else 18.dp)
                                    )
                                }

                                val headerStatus = when (state.requestPhase) {
                                    AiRequestPhase.SENDING -> "Mengirim pesan..."
                                    AiRequestPhase.THINKING -> "Sedang berpikir..."
                                    AiRequestPhase.STREAMING -> "Menjawab langsung..."
                                    AiRequestPhase.IDLE -> state.animationState.statusText
                                }
                                val statusDotColor = when (state.animationState) {
                                    LunariAnimationState.LISTENING -> StatusMintGreen
                                    LunariAnimationState.SPEAKING -> Color(0xFF7AD4FF)
                                    LunariAnimationState.THINKING,
                                    LunariAnimationState.SPIN -> Color(0xFFFFD166)
                                    LunariAnimationState.SLEEP -> Color(0xFFC5B8FF)
                                    LunariAnimationState.SAD -> Color(0xFFB3C7F7)
                                    else -> StatusMintGreen
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(statusDotColor)
                                    )
                                    Text(
                                        text = headerStatus,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFEBF3FF),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("ai_status_text")
                                    )
                                }

                                // Frosted Quick Pills (single sleek row; collapses when typing on IME so chat stays roomy)
                                AnimatedVisibility(
                                    visible = !isImeVisible,
                                    enter = fadeIn(tween(150)) + expandVertically(),
                                    exit = fadeOut(tween(120)) + shrinkVertically()
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .horizontalScroll(rememberScrollState())
                                            .padding(top = 3.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color.White.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .testTag("ai_language_toggle")
                                                .clickable { onToggleLanguage() }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "Bahasa: ${state.language.displayLabel}",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = Color.White.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (state.autoSpeakEnabled) {
                                                Color(0xFF5FA8FF).copy(alpha = 0.35f)
                                            } else {
                                                Color.White.copy(alpha = 0.16f)
                                            },
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .testTag("ai_autospeak_toggle")
                                                .clickable { onToggleAutoSpeak() }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (state.autoSpeakEnabled) {
                                                        Icons.AutoMirrored.Rounded.VolumeUp
                                                    } else {
                                                        Icons.AutoMirrored.Rounded.VolumeOff
                                                    },
                                                    contentDescription = "Suara Otomatis",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = if (state.autoSpeakEnabled) "Suara Aktif" else "Bisu",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color.White.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .testTag("ai_voice_preset_pill")
                                                .clickable { onOpenVoiceSettings() }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Tune,
                                                    contentDescription = stringResource(R.string.ai_voice_settings_desc),
                                                    tint = Color(0xFFD5E6FF),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = state.voiceSettings.preset.geminiVoiceName,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color(0xFF1F6E66).copy(alpha = 0.78f),
                                            border = BorderStroke(1.dp, Color(0xFF8FFFE5).copy(alpha = 0.55f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .testTag("ai_live_call_shortcut_btn")
                                                .clickable { handleStartLiveCallTap() }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Call,
                                                    contentDescription = stringResource(R.string.ai_live_call_label),
                                                    tint = Color(0xFFA8FFEA),
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = stringResource(R.string.ai_live_call_label),
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }

                                // Subtle minimalist active page context strip with Stop button when shared & enabled
                                AnimatedVisibility(
                                    visible = !isImeVisible && state.isLunariViewEnabled && sharedPageContext?.isShareable == true,
                                    enter = fadeIn(tween(150)) + expandVertically(),
                                    exit = fadeOut(tween(120)) + shrinkVertically()
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF0F2654).copy(alpha = 0.55f),
                                        border = BorderStroke(0.8.dp, StatusMintGreen.copy(alpha = 0.45f)),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(StatusMintGreen)
                                            )
                                            Text(
                                                text = sharedPageContext?.title?.ifBlank { "Konteks halaman aktif" } ?: "",
                                                color = Color(0xFFE6F4FF),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Hentikan Lunari View pada halaman ini",
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onClearSharedPageContext() }
                                                    .padding(2.dp)
                                                    .testTag("ai_lunari_view_stop_context_btn")
                                            )
                                        }
                                    }
                                }
                            }

                            // Right Stage: Living Animated Lunari + Minimize Chevron Bubble (matching Reference Image 1)
                            Box(
                                modifier = Modifier.width(if (compactHero) 84.dp else 118.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = if (compactHero) 2.dp else 10.dp, end = 6.dp)
                                        .clip(CircleShape)
                                        .clickable { onMascotHeroTap() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    LunariMascotView(
                                        animationState = state.animationState,
                                        speechAmplitude = state.speechAmplitude,
                                        size = when {
                                            isImeVisible -> 52.dp
                                            isCompactHeight -> 68.dp
                                            else -> 94.dp
                                        },
                                        showAmbientHalo = true,
                                        enableLottieEffects = !isImeVisible
                                    )
                                }

                                // Circular frosted Minimize button at top-right of hero card (matching Reference 1)
                                Surface(
                                    onClick = onMinimize,
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.24f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(30.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("ai_minimize_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.ExpandMore,
                                            contentDescription = stringResource(R.string.ai_minimize_assistant_desc),
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Hero Bottom Glass Strip ("▶ Putar terakhir | 🗑 Bersihkan")
                        val lastAssistantMsg = state.messages.lastOrNull {
                            it.role == AiChatRole.ASSISTANT && !it.isStreaming && it.text.isNotBlank()
                        }
                        AnimatedVisibility(
                            visible = !isImeVisible && (state.messages.isNotEmpty() || state.isSpeaking || state.isTtsPaused),
                            enter = fadeIn(tween(150)) + expandVertically(),
                            exit = fadeOut(tween(120)) + shrinkVertically()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.36f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(
                                                enabled = lastAssistantMsg != null || state.isSpeaking || state.isTtsPaused
                                            ) { onTtsPlayPause(lastAssistantMsg) }
                                            .padding(horizontal = 4.dp, vertical = 4.dp)
                                            .testTag("ai_tts_play_pause_btn"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (state.isSpeaking) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (state.isSpeaking) "Jeda suara" else "Putar suara",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = when {
                                                state.isSpeaking -> "Membacakan..."
                                                state.isTtsPaused -> "Dijeda"
                                                else -> "Putar terakhir"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (state.isSpeaking || state.isTtsPaused) {
                                        IconButton(
                                            onClick = onTtsStop,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .testTag("ai_tts_stop_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Stop,
                                                contentDescription = "Hentikan suara",
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(18.dp)
                                            .background(Color.White.copy(alpha = 0.34f))
                                    )

                                    Row(
                                        modifier = Modifier
                                            .weight(0.85f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onClearConversation() }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .testTag("ai_clear_chat_btn"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteSweep,
                                            contentDescription = "Bersihkan percakapan",
                                            tint = Color.White.copy(alpha = 0.92f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Bersihkan",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. CONVERSATION AREA (Celestial mist background, Navy user bubble, Frosted White Lunari bubble)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("ai_chat_list")
                ) {
                    if (state.messages.isEmpty()) {
                        item(key = "welcome_card") {
                            AiWelcomeEmptyState(
                                onSuggestionClick = { suggestion -> onSendMessage(suggestion) }
                            )
                        }
                    }

                    val visibleMessages = state.messages.filterNot { it.isStreaming && it.text.isBlank() }
                    items(
                        items = visibleMessages,
                        key = { it.id }
                    ) { message ->
                        AiMessageBubble(
                            message = message,
                            mascotState = if (state.isSpeaking && state.activeSpeakingMessageId == message.id) {
                                LunariAnimationState.SPEAKING
                            } else {
                                LunariAnimationState.IDLE
                            },
                            speechAmplitude = state.speechAmplitude,
                            isCurrentlySpeaking = state.isSpeaking && state.activeSpeakingMessageId == message.id,
                            onSpeakClick = { onTtsPlayPause(message) },
                            onCopyClick = { textToCopy ->
                                clipboardManager.setText(AnnotatedString(textToCopy))
                                onMessageCopied(textToCopy)
                            },
                            onImageClick = { path -> zoomedImagePath = path }
                        )
                    }

                    val lastAssistant = state.messages.lastOrNull()
                    if (state.isThinking && (lastAssistant?.isStreaming != true || lastAssistant.text.isBlank())) {
                        item(key = "thinking_indicator") {
                            AiThinkingBubble(phase = state.requestPhase)
                        }
                    }

                    val pending = state.pendingAction
                    if (pending != null) {
                        item(key = "pending_confirmation_card") {
                            PendingActionConfirmationCard(
                                action = pending,
                                onConfirm = onConfirmPendingAction,
                                onCancel = onCancelPendingAction
                            )
                        }
                    }

                    val displayError = state.errorMessage ?: photoPickerError
                    if (displayError != null) {
                        item(key = "error_notice_card") {
                            AiErrorNoticeCard(
                                message = displayError,
                                canRetry = state.errorMessage != null &&
                                    (!state.lastFailedPrompt.isNullOrBlank() || !state.lastFailedImagePath.isNullOrBlank()),
                                onRetry = onRetryLastPrompt
                            )
                        }
                    }

                    if (showPermissionNotice || state.micError != null) {
                        item(key = "mic_notice_card") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = TerracottaSoft,
                                border = BorderStroke(1.dp, Terracotta.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_mic_notice")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = state.micError ?: stringResource(R.string.ai_mic_permission_rationale),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkCharcoal
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (showPermissionNotice) {
                                            TextButton(
                                                onClick = {
                                                    val intent = Intent(
                                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                        Uri.fromParts("package", context.packageName, null)
                                                    )
                                                    context.startActivity(intent)
                                                }
                                            ) {
                                                Text("Buka Pengaturan", color = Terracotta)
                                            }
                                        }
                                        TextButton(onClick = {
                                            showPermissionNotice = false
                                            onDismissMicError()
                                        }) {
                                            Text("Tutup", color = InkSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. BOTTOM CLOUD-BACKED INPUT DOCK (Matches Reference Image 1)
            Surface(
                color = Color(0xFFD5E5FE).copy(alpha = 0.90f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.72f)),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedVisibility(visible = state.isListening || state.isRecordingFallbackAudio || !state.voiceStatusText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, MantaAccentBlue.copy(alpha = 0.40f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_voice_status_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                VoiceWaveBars(amplitude = state.speechAmplitude)
                                Text(
                                    text = state.voiceStatusText ?: "Mendengarkan...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AssistantInkNavy,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (state.isListening || state.isRecordingFallbackAudio) {
                                    TextButton(
                                        onClick = onMicClick,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Selesai", color = SendBtnStart, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = state.isPreparingImage || !state.pendingImagePath.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, Color(0xFFBBD3FA)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_pending_image_preview")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFE7F0FF),
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (state.isPreparingImage) {
                                            CircularProgressIndicator(
                                                color = SendBtnStart,
                                                strokeWidth = 2.2.dp,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else if (!state.pendingImagePath.isNullOrBlank()) {
                                            BoundedAsyncImage(
                                                model = File(state.pendingImagePath),
                                                contentDescription = "Pratinjau foto siap dikirim",
                                                contentScale = ContentScale.Crop,
                                                maxDecodePx = 320,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (state.isPreparingImage) {
                                            "Menyiapkan foto..."
                                        } else {
                                            "Foto terlampir • Siap ditanyakan"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AssistantInkNavy,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!state.isPreparingImage && !state.pendingImagePath.isNullOrBlank()) {
                                        val quickPhotoPrompts = if (state.language == AiSpeechLanguage.ENGLISH) {
                                            listOf("What does this photo mean?", "Read text in image")
                                        } else {
                                            listOf("Apa maksud foto ini?", "Baca teks di gambar")
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState())
                                        ) {
                                            quickPhotoPrompts.forEach { qPrompt ->
                                                Surface(
                                                    onClick = {
                                                        if (!state.isThinking) {
                                                            onSendMessage(qPrompt)
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = ListenPillBg,
                                                    border = BorderStroke(1.dp, Color(0xFFBBD3FA)),
                                                    modifier = Modifier.testTag("ai_quick_photo_prompt_chip")
                                                ) {
                                                    Text(
                                                        text = qPrompt,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = ListenPillInk,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = onClearPendingImage,
                                    enabled = !state.isPreparingImage,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("ai_remove_pending_image_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus lampiran foto",
                                        tint = AssistantInkNavy
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Circular Frosted Mic Button
                        Surface(
                            shape = CircleShape,
                            color = if (state.isListening || state.isRecordingFallbackAudio) {
                                Terracotta
                            } else {
                                Color(0xFFE7F0FF)
                            },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
                            shadowElevation = 3.dp,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = handleMicTap,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("ai_mic_button")
                            ) {
                                Icon(
                                    imageVector = if (state.isListening || state.isRecordingFallbackAudio) {
                                        Icons.Rounded.GraphicEq
                                    } else {
                                        Icons.Rounded.Mic
                                    },
                                    contentDescription = "Input suara mikrofon",
                                    tint = if (state.isListening || state.isRecordingFallbackAudio) {
                                        Color.White
                                    } else {
                                        UserBubbleNavy
                                    }
                                )
                            }
                        }

                        // Circular Frosted Photo Picker Button (Zero-Permission PickVisualMedia)
                        Surface(
                            shape = CircleShape,
                            color = if (!state.pendingImagePath.isNullOrBlank()) {
                                SendBtnStart
                            } else {
                                Color(0xFFE7F0FF)
                            },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
                            shadowElevation = 3.dp,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = { safePhotoPicker.launchGallery() },
                                enabled = !state.isThinking && !state.isPreparingImage,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("ai_attach_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = "Kirim atau lampirkan foto",
                                    tint = if (!state.pendingImagePath.isNullOrBlank()) {
                                        Color.White
                                    } else {
                                        UserBubbleNavy
                                    }
                                )
                            }
                        }

                        // Rounded White Pill Chat Input
                        OutlinedTextField(
                            value = state.inputDraft,
                            onValueChange = onInputDraftChange,
                            placeholder = {
                                Text(
                                    text = when {
                                        !state.pendingImagePath.isNullOrBlank() && state.language == AiSpeechLanguage.INDONESIAN ->
                                            "Tanya maksud foto ini..."
                                        !state.pendingImagePath.isNullOrBlank() ->
                                            "Ask about this photo..."
                                        state.language == AiSpeechLanguage.INDONESIAN ->
                                            "Tanya Lunari..."
                                        else ->
                                            "Ask Lunari..."
                                    },
                                    color = Color(0xFF7B8EAD),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    val canSubmit = (state.inputDraft.isNotBlank() || !state.pendingImagePath.isNullOrBlank()) &&
                                        !state.isThinking &&
                                        !state.isPreparingImage
                                    if (canSubmit) {
                                        onSendMessage(state.inputDraft)
                                    }
                                }
                            ),
                            shape = RoundedCornerShape(26.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF7DA9F2),
                                unfocusedBorderColor = Color.White,
                                focusedContainerColor = Color.White.copy(alpha = 0.96f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.94f),
                                focusedTextColor = AssistantInkNavy,
                                unfocusedTextColor = AssistantInkNavy,
                                cursorColor = SendBtnStart
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_chat_input")
                        )

                        // Circular Gradient Send / Stop Button
                        val isGenerating = state.isThinking || state.requestPhase != AiRequestPhase.IDLE
                        if (isGenerating) {
                            FilledIconButton(
                                onClick = onCancelGeneration,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Terracotta,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("ai_cancel_generation_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Hentikan respons Lunari"
                                )
                            }
                        } else {
                            val canSend = (state.inputDraft.isNotBlank() || !state.pendingImagePath.isNullOrBlank()) &&
                                !state.isPreparingImage
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        brush = Brush.linearGradient(
                                            colors = if (canSend) {
                                                listOf(SendBtnStart, SendBtnEnd)
                                            } else {
                                                listOf(Color(0xFF7899D6), Color(0xFF9AB7EB))
                                            }
                                        )
                                    )
                                    .clickable(enabled = canSend) { onSendMessage(state.inputDraft) }
                                    .testTag("ai_send_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Kirim pesan ke Lunari",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CosmicBackdropCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle 4-point celestial sparkles across the sky
        val stars = listOf(
            Triple(0.14f, 0.42f, 5.dp.toPx()),
            Triple(0.88f, 0.36f, 6.dp.toPx()),
            Triple(0.10f, 0.72f, 8.dp.toPx()),
            Triple(0.92f, 0.68f, 7.dp.toPx()),
            Triple(0.24f, 0.85f, 4.dp.toPx())
        )
        stars.forEach { (xf, yf, r) ->
            val cx = w * xf
            val cy = h * yf
            val inner = r * 0.28f
            val path = Path().apply {
                moveTo(cx, cy - r)
                quadraticTo(cx + inner, cy - inner, cx + r, cy)
                quadraticTo(cx + inner, cy + inner, cx, cy + r)
                quadraticTo(cx - inner, cy + inner, cx - r, cy)
                quadraticTo(cx - inner, cy - inner, cx, cy - r)
                close()
            }
            drawPath(path, color = Color.White.copy(alpha = 0.55f))
        }

        // Soft translucent mist clouds near bottom (above input dock)
        val cloud1 = Path().apply {
            moveTo(0f, h * 0.90f)
            cubicTo(w * 0.22f, h * 0.84f, w * 0.42f, h * 0.93f, w * 0.68f, h * 0.87f)
            cubicTo(w * 0.84f, h * 0.83f, w * 0.95f, h * 0.88f, w, h * 0.86f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(cloud1, color = Color.White.copy(alpha = 0.30f))

        val cloud2 = Path().apply {
            moveTo(0f, h * 0.94f)
            cubicTo(w * 0.30f, h * 0.89f, w * 0.58f, h * 0.96f, w, h * 0.91f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(cloud2, color = Color.White.copy(alpha = 0.45f))
    }
}

@Composable
private fun HeroCardCloudOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle cloud swooshes across lower half of hero glass card
        val swoop = Path().apply {
            moveTo(0f, h * 0.72f)
            cubicTo(w * 0.24f, h * 0.60f, w * 0.54f, h * 0.80f, w * 0.82f, h * 0.66f)
            cubicTo(w * 0.92f, h * 0.61f, w * 0.98f, h * 0.66f, w, h * 0.68f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(swoop, color = Color.White.copy(alpha = 0.14f))

        // Tiny ambient stars inside hero card
        val cardStars = listOf(
            Triple(0.47f, 0.20f, 3.dp.toPx()),
            Triple(0.84f, 0.14f, 4.dp.toPx()),
            Triple(0.55f, 0.48f, 2.5.dp.toPx())
        )
        cardStars.forEach { (xf, yf, r) ->
            drawCircle(
                color = Color.White.copy(alpha = 0.60f),
                radius = r * 0.55f,
                center = Offset(w * xf, h * yf)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiWelcomeEmptyState(
    onSuggestionClick: (String) -> Unit
) {
    val suggestions = listOf(
        "Ringkas isi semestaku",
        "Buat tugas: Baca buku 20 menit",
        "Tulis jurnal refleksi malam ini",
        "Buka School Hub"
    )
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = AssistantBubbleWhite.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, Color.White),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_welcome_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = SendBtnStart,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Halo! Aku Lunari, sahabat Persuari.",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = AssistantInkNavy
                )
            }
            Text(
                text = "Tempat untuk berhenti sejenak. Ketik atau tekan mikrofon untuk membuat tugas, menulis jurnal, mencari catatan, atau membuka halaman di Persuari.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF3E5278),
                lineHeight = 19.sp
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEach { prompt ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ListenPillBg,
                        border = BorderStroke(1.dp, Color(0xFFBBD3FA)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSuggestionClick(prompt) }
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = ListenPillInk,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    mascotState: LunariAnimationState,
    speechAmplitude: Float,
    isCurrentlySpeaking: Boolean,
    onSpeakClick: () -> Unit,
    onCopyClick: (String) -> Unit,
    onImageClick: (String) -> Unit = {}
) {
    var recentlyCopied by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(recentlyCopied) {
        if (recentlyCopied) {
            delay(1800L)
            recentlyCopied = false
        }
    }

    val isUser = message.role == AiChatRole.USER
    if (isUser) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            Box {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = 20.dp,
                        bottomEnd = 6.dp
                    ),
                    color = UserBubbleNavy,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .padding(top = 6.dp, end = 6.dp)
                        .widthIn(max = 290.dp)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                if (message.text.isNotBlank()) {
                                    recentlyCopied = true
                                    onCopyClick(message.text)
                                }
                            }
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(
                            start = if (!message.imagePath.isNullOrBlank()) 10.dp else 16.dp,
                            end = if (!message.imagePath.isNullOrBlank()) 10.dp else 16.dp,
                            top = if (!message.imagePath.isNullOrBlank()) 10.dp else 12.dp,
                            bottom = 12.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val attachedPath = message.imagePath
                        if (!attachedPath.isNullOrBlank()) {
                            BoundedAsyncImage(
                                model = File(attachedPath),
                                contentDescription = "Foto yang dikirim ke Lunari",
                                contentScale = ContentScale.Crop,
                                maxDecodePx = 720,
                                preferRgb565 = false,
                                loadingBackgroundColor = Color(0xFF284376),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 120.dp, max = 220.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onImageClick(attachedPath) }
                                    .testTag("ai_message_image_${message.id}")
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                lineHeight = 20.sp,
                                modifier = Modifier.padding(
                                    horizontal = if (!attachedPath.isNullOrBlank()) 6.dp else 0.dp
                                )
                            )
                        }
                    }
                }

                // Signature splash marks at top-right of user bubble (matching Reference Image 1)
                SplashMarksBadge(
                    color = UserBubbleNavy,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp)
                )
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.Top
        ) {
            // Circular Lunari Avatar Badge on left edge (matching Reference Image 1)
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(44.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFEAF2FF),
                    border = BorderStroke(1.5.dp, Color.White),
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        LunariMascotView(
                            animationState = mascotState,
                            speechAmplitude = speechAmplitude,
                            size = 34.dp,
                            showAmbientHalo = false,
                            enableLottieEffects = false
                        )
                    }
                }
                SplashMarksBadge(
                    color = Color(0xFF4277D6),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(13.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Surface(
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = 6.dp,
                    bottomEnd = 20.dp
                ),
                color = AssistantBubbleWhite.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, Color.White),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .widthIn(max = 292.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = {
                            if (!message.isStreaming && message.text.isNotBlank()) {
                                recentlyCopied = true
                                onCopyClick(message.text)
                            }
                        }
                    )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!message.toolBadge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ListenPillBg
                        ) {
                            Text(
                                text = message.toolBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = ListenPillInk,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    LunariMarkdownText(
                        text = message.text,
                        isStreaming = message.isStreaming,
                        textColor = AssistantInkNavy,
                        baseFontSize = 14.5.sp,
                        baseLineHeight = 22.sp,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!message.isStreaming && message.text.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (recentlyCopied) Color(0xFFCFF7E5) else ListenPillBg,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        recentlyCopied = true
                                        onCopyClick(message.text)
                                    }
                                    .testTag("ai_copy_message_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (recentlyCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                        contentDescription = "Salin pesan Lunari",
                                        tint = ListenPillInk,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (recentlyCopied) "Tersalin" else "Salin",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ListenPillInk,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isCurrentlySpeaking) Color(0xFFC5DCFF) else ListenPillBg,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onSpeakClick() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentlySpeaking) {
                                            Icons.Rounded.Pause
                                        } else {
                                            Icons.AutoMirrored.Rounded.VolumeUp
                                        },
                                        contentDescription = "Putar suara pesan ini",
                                        tint = ListenPillInk,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isCurrentlySpeaking) "Sedang dibaca" else "Dengarkan",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ListenPillInk,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplashMarksBadge(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawLine(
            color = color,
            start = Offset(w * 0.25f, h * 0.72f),
            end = Offset(w * 0.48f, h * 0.16f),
            strokeWidth = 2.4.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.56f, h * 0.85f),
            end = Offset(w * 0.92f, h * 0.45f),
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun AiThinkingBubble(phase: AiRequestPhase = AiRequestPhase.THINKING) {
    val infinite = rememberInfiniteTransition(label = "thinking_dots")
    val pulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "thinking_alpha"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_thinking_bubble"),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFFEAF2FF),
            border = BorderStroke(1.5.dp, Color.White),
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                LunariMascotView(
                    animationState = LunariAnimationState.THINKING,
                    size = 30.dp,
                    showAmbientHalo = false,
                    enableLottieEffects = false
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 6.dp),
            color = AssistantBubbleWhite.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, Color.White),
            shadowElevation = 3.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(SendBtnEnd.copy(alpha = pulse))
                )
                Text(
                    text = if (phase == AiRequestPhase.SENDING) {
                        "Mengirim ke Lunari..."
                    } else {
                        "Lunari sedang berpikir..."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AssistantInkNavy
                )
            }
        }
    }
}

@Composable
private fun PendingActionConfirmationCard(
    action: PendingAiAction,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = PaperCardSurface,
        border = BorderStroke(1.5.dp, Terracotta.copy(alpha = 0.55f)),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_confirmation_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = action.summaryTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Terracotta
            )
            Text(
                text = action.summaryDescription,
                style = MaterialTheme.typography.bodySmall,
                color = InkCharcoal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("ai_cancel_action_btn")
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                    modifier = Modifier.testTag("ai_confirm_action_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Setujui")
                }
            }
        }
    }
}

@Composable
private fun AiErrorNoticeCard(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFFDECEB),
        border = BorderStroke(1.dp, InkError.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_error_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = InkError,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = InkCharcoal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (canRetry) {
                TextButton(
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("ai_retry_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = InkError,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Coba Lagi", color = InkError, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun VoiceWaveBars(amplitude: Float) {
    val infinite = rememberInfiniteTransition(label = "voice_wave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val barOffsets = listOf(0f, 1.1f, 2.2f, 3.3f, 4.4f)
        barOffsets.forEach { offset ->
            val factor = 0.3f + 0.7f * abs(sin(phase + offset)) * (0.35f + amplitude * 0.65f)
            val barHeight = (6f + factor * 18f).dp
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(barHeight)
                    .clip(CircleShape)
                    .background(SendBtnStart)
            )
        }
    }
}

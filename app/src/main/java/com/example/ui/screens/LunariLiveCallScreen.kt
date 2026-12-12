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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionDisabled
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.ai.AiChatRole
import com.example.ai.LiveAvatarState
import com.example.ai.LiveCallConnectionState
import com.example.ai.LiveCallUiState
import com.example.ai.LiveTranscriptLine
import com.example.ai.LunariDiagnosticsSnapshot
import com.example.ai.LunariPerformanceMonitor
import com.example.ui.components.MantaMascotView
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

private val LiveAbyssTop = Color(0xFF070D1A)
private val LiveAbyssMid = Color(0xFF0E1D36)
private val LiveAbyssBottom = Color(0xFF081021)
private val LiveHoloBlue = Color(0xFF4FB3FF)
private val LiveHoloMint = Color(0xFF5FE8C8)
private val LiveHoloSoft = Color(0xFFA9D6FF)
private val LiveCrimsonEnd = Color(0xFFD9433B)

@Composable
fun LunariLiveCallScreen(
    state: LiveCallUiState,
    autoStartOnLaunch: Boolean = true,
    diagnosticsSnapshot: LunariDiagnosticsSnapshot? = null,
    onResetDiagnostics: () -> Unit = { LunariPerformanceMonitor.reset() },
    onStartOrRetryCall: () -> Unit,
    onEndCallAndNavigateBack: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleTranscript: () -> Unit,
    onSwitchToTextChat: () -> Unit,
    onDockToBubble: () -> Unit = {},
    onLifecycleBackgroundChanged: (Boolean) -> Unit,
    onMicPermissionDenied: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val liveMonitorSnapshot by LunariPerformanceMonitor.snapshot.collectAsStateWithLifecycle()
    val effectiveDiagnostics = diagnosticsSnapshot ?: liveMonitorSnapshot
    var showPermissionPrompt by remember { mutableStateOf(false) }
    var developerUnlocked by remember { mutableStateOf(BuildConfig.DEBUG) }
    var voicePillTaps by remember { mutableIntStateOf(0) }
    var showDiagnosticsPanel by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showPermissionPrompt = false
            onStartOrRetryCall()
        } else {
            showPermissionPrompt = true
            onMicPermissionDenied()
        }
    }

    val ensureMicAndStart = {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            showPermissionPrompt = false
            onStartOrRetryCall()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(autoStartOnLaunch) {
        if (autoStartOnLaunch && state.connectionState == LiveCallConnectionState.IDLE) {
            ensureMicAndStart()
        }
    }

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

    BackHandler {
        onEndCallAndNavigateBack()
    }

    BoxWithConstraints(
        modifier = modifierIfRoot()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("lunari_live_call_screen")
    ) {
        val compactHeight = maxHeight < 660.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(horizontal = 18.dp, vertical = if (compactHeight) 6.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. TOP CALL HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onEndCallAndNavigateBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_live_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = Color.White
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.ai_companion_name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val timerText = formatCallDuration(state.callDurationSeconds)
                        Text(
                            text = if (state.connectionState == LiveCallConnectionState.CONNECTED ||
                                state.connectionState == LiveCallConnectionState.RECONNECTING
                            ) {
                                "Live Call • $timerText"
                            } else {
                                "Gemini Live Audio"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LiveHoloSoft
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (developerUnlocked) {
                        IconButton(
                            onClick = { showDiagnosticsPanel = !showDiagnosticsPanel },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("ai_live_diagnostics_toggle_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QueryStats,
                                contentDescription = "Developer Live Diagnostics",
                                tint = if (showDiagnosticsPanel) LiveHoloMint else LiveHoloSoft.copy(alpha = 0.78f)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDockToBubble,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("ai_live_dock_bubble_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                            contentDescription = "Perkecil ke Bubble Mengambang",
                            tint = LiveHoloSoft
                        )
                    }
                    IconButton(
                        onClick = onToggleTranscript,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("ai_live_transcript_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (state.showTranscript) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionDisabled,
                            contentDescription = stringResource(R.string.ai_live_transcript_desc),
                            tint = if (state.showTranscript) LiveHoloMint else Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Voice Profile Pill (also 5-tap unlocks Developer Diagnostics in release builds)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, LiveHoloBlue.copy(alpha = 0.28f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                        voicePillTaps++
                        if (voicePillTaps >= 5) {
                            developerUnlocked = true
                            showDiagnosticsPanel = true
                        }
                    }
                    .testTag("ai_live_voice_pill")
            ) {
                Text(
                    text = "Suara: ${state.activeVoiceName} • Tenang & Hangat",
                    style = MaterialTheme.typography.labelSmall,
                    color = LiveHoloSoft,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 14.dp))

            // 2. HOLOGRAPHIC MANTA-RAY AVATAR + STATUS
            val combinedEnergy = maxOf(
                if (state.isMuted) 0f else state.inputAmplitude,
                state.outputAmplitude
            )
            LiveHolographicAvatarStage(
                avatarState = state.avatarState,
                inputAmplitude = if (state.isMuted) 0f else state.inputAmplitude,
                outputAmplitude = state.outputAmplitude,
                stageSize = if (compactHeight) 144.dp else 210.dp,
                mascotSize = if (compactHeight) 104.dp else 144.dp,
                modifier = Modifier.testTag("ai_live_avatar_stage")
            )

            Spacer(modifier = Modifier.height(if (compactHeight) 6.dp else 12.dp))

            // Connection & Turn Status Badge
            val statusColor = when (state.avatarState) {
                LiveAvatarState.LISTENING -> LiveHoloMint
                LiveAvatarState.SPEAKING -> LiveHoloBlue
                LiveAvatarState.INTERRUPTED -> Color(0xFF67E8F9)
                LiveAvatarState.HAPPY -> Color(0xFF7CF7C9)
                LiveAvatarState.CONNECTING,
                LiveAvatarState.RECONNECTING,
                LiveAvatarState.THINKING -> Color(0xFFFFD166)
                LiveAvatarState.DISCONNECTED, LiveAvatarState.ERROR -> Color(0xFFFF8F85)
                LiveAvatarState.IDLE -> LiveHoloSoft
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("ai_live_status_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = state.statusBannerText,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!state.detailHintText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.detailHintText,
                    style = MaterialTheme.typography.bodySmall,
                    color = LiveHoloSoft.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. SUBTLE BIDIRECTIONAL WAVEFORM VISUALIZER
            LunariLiveWaveform(
                inputAmplitude = if (state.isMuted) 0f else state.inputAmplitude,
                outputAmplitude = state.outputAmplitude,
                isActive = state.connectionState == LiveCallConnectionState.CONNECTED ||
                    state.connectionState == LiveCallConnectionState.CONNECTING ||
                    state.connectionState == LiveCallConnectionState.RECONNECTING,
                isSpeaking = state.avatarState == LiveAvatarState.SPEAKING,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("ai_live_waveform")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 4. OPTIONAL TRANSCRIPT / PERMISSION / ERROR AREA
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showPermissionPrompt || !state.micPermissionGranted && state.connectionState == LiveCallConnectionState.ERROR) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF3A1F24),
                            border = BorderStroke(1.dp, Color(0xFFFF8F85).copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_live_permission_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.ai_mic_permission_rationale),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", context.packageName, null)
                                            )
                                            context.startActivity(intent)
                                        },
                                        border = BorderStroke(1.dp, LiveHoloSoft.copy(alpha = 0.5f))
                                    ) {
                                        Text("Buka Pengaturan", color = Color.White)
                                    }
                                    Button(
                                        onClick = { ensureMicAndStart() },
                                        colors = ButtonDefaults.buttonColors(containerColor = LiveHoloBlue)
                                    ) {
                                        Text("Coba Lagi", color = LiveAbyssTop, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else if (!state.errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF341C24),
                            border = BorderStroke(1.dp, Color(0xFFFF8F85).copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_live_error_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFFFDFDC),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TextButton(
                                    onClick = { ensureMicAndStart() },
                                    modifier = Modifier.testTag("ai_live_retry_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = LiveHoloMint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Coba Lagi", color = LiveHoloMint, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = state.showTranscript,
                        modifier = Modifier.weight(1f, fill = true)
                    ) {
                        LiveTranscriptPanel(
                            transcripts = state.transcripts,
                            combinedEnergy = combinedEnergy
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 5. CALL CONTROLS DOCK (Accessible >= 48dp targets)
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF101D34).copy(alpha = 0.92f),
                border = BorderStroke(1.dp, LiveHoloBlue.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Mute / Unmute Mic
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledIconButton(
                            onClick = onToggleMute,
                            enabled = state.isCallActive,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (state.isMuted) Color(0xFF5A2A2E) else Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White,
                                disabledContainerColor = Color.White.copy(alpha = 0.06f),
                                disabledContentColor = Color.White.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .size(54.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("ai_live_mute_btn")
                        ) {
                            Icon(
                                imageVector = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.ai_live_mute_desc)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (state.isMuted) "Dibisukan" else "Mikrofon",
                            style = MaterialTheme.typography.labelSmall,
                            color = LiveHoloSoft
                        )
                    }

                    // End Call / Re-dial
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (state.isCallActive) {
                            FilledIconButton(
                                onClick = onEndCallAndNavigateBack,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = LiveCrimsonEnd,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .size(64.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_live_end_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CallEnd,
                                    contentDescription = stringResource(R.string.ai_live_end_call_desc),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Akhiri",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFC1BC),
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            FilledIconButton(
                                onClick = { ensureMicAndStart() },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color(0xFF1F8A70),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .size(64.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_live_redial_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "Mulai ulang Live Call",
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Panggil",
                                style = MaterialTheme.typography.labelSmall,
                                color = LiveHoloMint,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Speakerphone / Earpiece toggle
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledIconButton(
                            onClick = onToggleSpeaker,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (state.isSpeakerOn) LiveHoloBlue.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(54.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("ai_live_speaker_btn")
                        ) {
                            Icon(
                                imageVector = if (state.isSpeakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = stringResource(R.string.ai_live_speaker_desc)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (state.isSpeakerOn) "Speaker" else "Earpiece",
                            style = MaterialTheme.typography.labelSmall,
                            color = LiveHoloSoft
                        )
                    }

                    // Switch to Normal Text Chat
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FilledIconButton(
                            onClick = onSwitchToTextChat,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(54.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("ai_live_switch_to_text_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Chat,
                                contentDescription = "Beralih ke Chat Teks"
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Teks",
                            style = MaterialTheme.typography.labelSmall,
                            color = LiveHoloSoft
                        )
                    }
                }
            }
        }

        if (developerUnlocked && showDiagnosticsPanel) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                LiveCallDiagnosticsPanel(
                    state = state,
                    snapshot = effectiveDiagnostics,
                    onResetDiagnostics = onResetDiagnostics,
                    onClose = { showDiagnosticsPanel = false }
                )
            }
        }
    }
}

@Composable
private fun LiveHolographicAvatarStage(
    avatarState: LiveAvatarState,
    inputAmplitude: Float,
    outputAmplitude: Float,
    stageSize: Dp = 210.dp,
    mascotSize: Dp = 144.dp,
    modifier: Modifier = Modifier
) {
    val activeAmp = maxOf(inputAmplitude, outputAmplitude)
    val smoothEnergy by animateFloatAsState(
        targetValue = activeAmp.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 380f),
        label = "live_avatar_energy"
    )
    val infinite = rememberInfiniteTransition(label = "live_holo_halo")
    val haloPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_pulse"
    )

    val ringTint = when (avatarState) {
        LiveAvatarState.LISTENING -> LiveHoloMint
        LiveAvatarState.SPEAKING -> LiveHoloBlue
        LiveAvatarState.INTERRUPTED -> Color(0xFF67E8F9)
        LiveAvatarState.HAPPY -> Color(0xFF7CF7C9)
        LiveAvatarState.THINKING,
        LiveAvatarState.CONNECTING,
        LiveAvatarState.RECONNECTING -> Color(0xFFFFD166)
        LiveAvatarState.ERROR -> Color(0xFFFF8F85)
        LiveAvatarState.DISCONNECTED -> Color(0xFF647CA8)
        LiveAvatarState.IDLE -> LiveHoloBlue
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(stageSize)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseRadius = size.minDimension * 0.36f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringTint.copy(alpha = 0.24f + smoothEnergy * 0.22f),
                        Color.Transparent
                    )
                ),
                radius = baseRadius * (1.35f + haloPhase * 0.12f)
            )
            drawCircle(
                color = ringTint.copy(alpha = 0.30f + smoothEnergy * 0.40f),
                radius = baseRadius * (1.06f + smoothEnergy * 0.18f),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = ringTint.copy(alpha = 0.14f + haloPhase * 0.16f),
                radius = baseRadius * (1.24f + haloPhase * 0.10f + smoothEnergy * 0.14f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        MantaMascotView(
            expression = avatarState.toMascotExpression(),
            speechAmplitude = activeAmp,
            size = mascotSize,
            showAmbientHalo = false
        )
    }
}

@Composable
private fun LunariLiveWaveform(
    inputAmplitude: Float,
    outputAmplitude: Float,
    isActive: Boolean,
    isSpeaking: Boolean,
    modifier: Modifier = Modifier
) {
    val activeAmp = maxOf(inputAmplitude, outputAmplitude).coerceIn(0f, 1f)
    val hasRealAudio = isActive && activeAmp >= 0.025f
    val smoothAmp by animateFloatAsState(
        targetValue = if (hasRealAudio) activeAmp else 0f,
        animationSpec = tween(durationMillis = 65),
        label = "waveform_amp"
    )
    val infinite = rememberInfiniteTransition(label = "live_wave_motion")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val barColor = if (isSpeaking) LiveHoloBlue else LiveHoloMint
    Canvas(modifier = modifier) {
        val barCount = 24
        val totalGap = size.width * 0.38f
        val barWidth = ((size.width - totalGap) / barCount).coerceAtLeast(3.dp.toPx())
        val step = size.width / barCount
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val env = 1f - abs((i - (barCount - 1) / 2f) / (barCount / 2f)) * 0.6f
            // Settle completely still when silent instead of simulating fake voice activity.
            val dynamicMod = if (smoothAmp > 0.01f) {
                0.35f + 0.65f * abs(sin(wavePhase + i * 0.55f))
            } else {
                0f
            }
            val barH = if (smoothAmp <= 0.01f) {
                4.dp.toPx()
            } else {
                (4.dp.toPx() + size.height * 0.88f * smoothAmp * dynamicMod * env)
                    .coerceIn(4.dp.toPx(), size.height)
            }
            val x = i * step + (step - barWidth) / 2f
            drawRoundRect(
                color = barColor.copy(alpha = 0.28f + smoothAmp * 0.68f),
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun LiveTranscriptPanel(
    transcripts: List<LiveTranscriptLine>,
    combinedEnergy: Float
) {
    val listState = rememberLazyListState()
    LaunchedEffect(transcripts.size, transcripts.lastOrNull()?.text?.length ?: 0) {
        if (transcripts.isNotEmpty()) {
            listState.scrollToItem(transcripts.size - 1)
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier
            .fillMaxSize()
            .heightIn(min = 90.dp)
            .testTag("ai_live_transcript_card")
    ) {
        if (transcripts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (combinedEnergy > 0.1f) {
                        "Mendengarkan percakapan langsung..."
                    } else {
                        "Mulai bicara kapan saja — kamu juga bisa memotong pembicaraan Lunari secara alami."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = LiveHoloSoft.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(transcripts, key = { it.id }) { line ->
                    val isUser = line.role == AiChatRole.USER
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                    ) {
                        Text(
                            text = if (isUser) "Kamu" else "Lunari",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) LiveHoloMint else LiveHoloBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isUser) {
                                LiveHoloMint.copy(alpha = 0.14f)
                            } else {
                                LiveHoloBlue.copy(alpha = 0.15f)
                            },
                            modifier = Modifier.widthIn(max = 280.dp)
                        ) {
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = if (line.isPartial) 0.82f else 0.96f),
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCallDiagnosticsPanel(
    state: LiveCallUiState,
    snapshot: LunariDiagnosticsSnapshot,
    onResetDiagnostics: () -> Unit,
    onClose: () -> Unit = {}
) {
    val ts = snapshot.lastTurnTimestamps
    val anchor = listOf(
        ts.micCaptureStartedMs,
        ts.audioTransmissionStartedMs,
        ts.userSpeechEndedMs,
        ts.firstServerResponseMs
    ).firstOrNull { it > 0L } ?: 0L

    fun fmtRel(valueMs: Long): String {
        if (valueMs <= 0L) return "-"
        if (anchor <= 0L) return "${valueMs}ms"
        return "+${(valueMs - anchor).coerceAtLeast(0L)}ms"
    }

    val modelLabel = snapshot.activeLiveModel.ifBlank { state.metrics.modelUsed.ifBlank { "-" } }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0A162C).copy(alpha = 0.97f),
        border = BorderStroke(1.dp, LiveHoloBlue.copy(alpha = 0.45f)),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .testTag("ai_live_diagnostics_panel")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Developer Voice Diagnostics (Non-PII)",
                    style = MaterialTheme.typography.labelMedium,
                    color = LiveHoloMint,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onResetDiagnostics,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("ai_live_diagnostics_reset_btn")
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = LiveHoloSoft)
                }
                TextButton(
                    onClick = onClose,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("ai_live_diagnostics_close_btn")
                ) {
                    Text("Tutup", style = MaterialTheme.typography.labelSmall, color = LiveHoloMint)
                }
            }
            DiagLine("Model", "$modelLabel • Setup=${state.metrics.setupCompleteReceived} • Resume=${snapshot.hasActiveResumptionHandle || state.metrics.hasResumptionHandle}")
            DiagLine(
                "Latency (ms)",
                "TTFA=${snapshot.lastLiveTtfaMs} (avg ${snapshot.avgLiveTtfaMs}) • Total=${snapshot.lastLiveTurnTotalMs} • WS=${snapshot.lastLiveConnectMs}"
            )
            DiagLine(
                "Pipeline (ms)",
                "AudioProc=${snapshot.lastLiveAudioProcessingMs} • TrackQ=${snapshot.lastLivePlaybackPipelineMs} • Interrupt=${snapshot.lastLiveInterruptMs} • Reconn=${snapshot.lastLiveReconnectDurationMs}"
            )
            DiagLine(
                "Timestamps",
                "Mic=${fmtRel(ts.micCaptureStartedMs)} Tx=${fmtRel(ts.audioTransmissionStartedMs)} End=${fmtRel(ts.userSpeechEndedMs)} Srv=${fmtRel(ts.firstServerResponseMs)}"
            )
            DiagLine(
                "Audio Marks",
                "RxChunk=${fmtRel(ts.firstAudioChunkReceivedMs)} Play=${fmtRel(ts.firstAudioPlaybackStartedMs)} Done=${fmtRel(ts.responseCompletedMs)}"
            )
            DiagLine(
                "Health",
                "TxPkt=${state.metrics.inputAudioPacketsSent} RxChk=${state.metrics.outputAudioChunksPlayed} Resamp=${snapshot.liveResampledChunksTotal} Drop=${snapshot.liveAudioDropoutsTotal} Reconn=${snapshot.liveReconnectsTotal} GoAway=${snapshot.liveGoAwayEventsTotal} Err=${snapshot.liveSessionErrorsTotal}"
            )
        }
    }
}

@Composable
private fun DiagLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = LiveHoloSoft,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.88f),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun modifierIfRoot(): Modifier = Modifier
    .fillMaxSize()
    .background(
        Brush.verticalGradient(
            colors = listOf(LiveAbyssTop, LiveAbyssMid, LiveAbyssBottom)
        )
    )

private fun formatCallDuration(seconds: Long): String {
    val mins = seconds / 60L
    val secs = seconds % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.ai.LunariDiagnosticsSnapshot
import com.example.ai.LunariPerformanceMonitor
import com.example.ai.LunariVoicePreset
import com.example.ai.LunariVoiceSettings

private val SheetDeepNavy = Color(0xFF0E1D3B)
private val SheetMidBlue = Color(0xFF1A356A)
private val SheetCardBg = Color(0xFF1F3E7A)
private val SheetAccentCyan = Color(0xFF63D8FF)
private val SheetMint = Color(0xFF4BE8B0)
private val SheetSoftInk = Color(0xFFD5E6FF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LunariVoiceSettingsSheet(
    settings: LunariVoiceSettings,
    isPreviewingVoice: Boolean,
    activeEngineLabel: String,
    diagnosticsSnapshot: LunariDiagnosticsSnapshot? = null,
    onResetDiagnostics: () -> Unit = { LunariPerformanceMonitor.reset() },
    onSelectPreset: (LunariVoicePreset) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onPreviewIndonesian: () -> Unit,
    onPreviewEnglish: () -> Unit,
    onStopPreview: () -> Unit,
    onResetDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val liveSnapshot by LunariPerformanceMonitor.snapshot.collectAsStateWithLifecycle()
    val effectiveSnapshot = diagnosticsSnapshot ?: liveSnapshot
    var developerUnlocked by remember { mutableStateOf(BuildConfig.DEBUG) }
    var tapUnlockCounter by remember { mutableIntStateOf(0) }
    var diagnosticsExpanded by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetDeepNavy,
        contentColor = Color.White,
        dragHandle = null
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(SheetMidBlue, SheetDeepNavy)
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .align(Alignment.Center)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .testTag("lunari_voice_settings_sheet"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.ai_voice_settings_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = stringResource(R.string.ai_voice_settings_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = SheetSoftInk.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_settings_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup pengaturan suara",
                            tint = Color.White
                        )
                    }
                }

                // Shared Voice Identity Pill (5-tap unlocks Developer Diagnostics in release builds)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SheetAccentCyan.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SheetAccentCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            tapUnlockCounter++
                            if (tapUnlockCounter >= 5) {
                                developerUnlocked = true
                                diagnosticsExpanded = true
                            }
                        }
                        .testTag("voice_settings_identity_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = SheetAccentCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Suara aktif: ${settings.preset.geminiVoiceName} • Sama di Chat AI & Live Call",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Voice Presets
                    Text(
                        text = "Karakter Suara Lunari",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LunariVoicePreset.entries.forEach { preset ->
                            val isSelected = settings.preset == preset
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) SheetAccentCyan.copy(alpha = 0.18f) else SheetCardBg.copy(alpha = 0.55f),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) SheetAccentCyan else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectPreset(preset) }
                                    .testTag("voice_preset_${preset.geminiVoiceName.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = preset.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            if (preset == LunariVoicePreset.ACHERNAR) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = SheetMint.copy(alpha = 0.20f)
                                                ) {
                                                    Text(
                                                        text = "Rekomendasi",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = SheetMint,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = preset.characterDescription,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SheetSoftInk.copy(alpha = 0.85f),
                                            lineHeight = 17.sp
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Terpilih",
                                            tint = SheetAccentCyan,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Speed & Volume Sliders
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = SheetCardBg.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Kecepatan Bicara",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                                Text(
                                    text = settings.speedLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SheetAccentCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = settings.speakingSpeed,
                                onValueChange = onSpeedChange,
                                valueRange = LunariVoiceSettings.MIN_SPEAKING_SPEED..LunariVoiceSettings.MAX_SPEAKING_SPEED,
                                steps = 6,
                                colors = SliderDefaults.colors(
                                    thumbColor = SheetAccentCyan,
                                    activeTrackColor = SheetAccentCyan,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier.testTag("voice_speed_slider")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = null,
                                        tint = SheetSoftInk,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Volume Suara",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = "${settings.volumePercent}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SheetMint,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = settings.volume,
                                onValueChange = onVolumeChange,
                                valueRange = LunariVoiceSettings.MIN_VOLUME..LunariVoiceSettings.MAX_VOLUME,
                                colors = SliderDefaults.colors(
                                    thumbColor = SheetMint,
                                    activeTrackColor = SheetMint,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier.testTag("voice_volume_slider")
                            )
                        }
                    }

                    // 3. Preview Controls
                    Text(
                        text = "Uji Coba Suara",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPreviewIndonesian,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SheetAccentCyan,
                                contentColor = SheetDeepNavy
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("voice_preview_id_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Tes Indonesia",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = onPreviewEnglish,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SheetCardBg,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("voice_preview_en_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Tes English",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        if (isPreviewingVoice) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFD9433B),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { onStopPreview() }
                                    .testTag("voice_preview_stop_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = "Hentikan pratinjau suara",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }

                    if (activeEngineLabel.isNotBlank()) {
                        Text(
                            text = "Engine aktif: $activeEngineLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = SheetMint
                        )
                    }

                    // 4. Transparent Live Voice Limitation Note
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = SheetSoftInk,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = LunariVoiceSettings.CUSTOM_VOICE_LIVE_LIMITATION_NOTE,
                                style = MaterialTheme.typography.bodySmall,
                                color = SheetSoftInk.copy(alpha = 0.88f),
                                lineHeight = 17.sp
                            )
                        }
                    }

                    // 5. Optional Collapsible Developer Diagnostics Panel (Non-PII)
                    if (developerUnlocked) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SheetDeepNavy.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, SheetAccentCyan.copy(alpha = 0.30f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_settings_diagnostics_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { diagnosticsExpanded = !diagnosticsExpanded }
                                        .testTag("voice_settings_diagnostics_toggle"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.QueryStats,
                                            contentDescription = null,
                                            tint = SheetMint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Developer Voice Diagnostics",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SheetMint,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = if (diagnosticsExpanded) "Tutup" else "Lihat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SheetAccentCyan
                                    )
                                }

                                if (diagnosticsExpanded) {
                                    val ts = effectiveSnapshot.lastTurnTimestamps
                                    Text(
                                        text = "Live Model: ${effectiveSnapshot.activeLiveModel.ifBlank { "-" }} • Handle=${effectiveSnapshot.hasActiveResumptionHandle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = "Live TTFA=${effectiveSnapshot.lastLiveTtfaMs}ms (avg ${effectiveSnapshot.avgLiveTtfaMs}ms) • Total=${effectiveSnapshot.lastLiveTurnTotalMs}ms • WS=${effectiveSnapshot.lastLiveConnectMs}ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SheetSoftInk,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = "Proc=${effectiveSnapshot.lastLiveAudioProcessingMs}ms • Intr=${effectiveSnapshot.lastLiveInterruptMs}ms • Reconn=${effectiveSnapshot.lastLiveReconnectDurationMs}ms (${effectiveSnapshot.liveReconnectsTotal})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SheetSoftInk,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = "Marks(ms): Mic=${ts.micCaptureStartedMs} Tx=${ts.audioTransmissionStartedMs} End=${ts.userSpeechEndedMs} Srv=${ts.firstServerResponseMs} Chk=${ts.firstAudioChunkReceivedMs} Play=${ts.firstAudioPlaybackStartedMs} Done=${ts.responseCompletedMs}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SheetSoftInk,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                    Text(
                                        text = "TTS TTFA=${effectiveSnapshot.lastTtsTtfaMs}ms (Gem=${effectiveSnapshot.ttsGeminiStreamHits}/Off=${effectiveSnapshot.ttsOfflineFallbacks}) • Drop=${effectiveSnapshot.liveAudioDropoutsTotal} • Resamp=${effectiveSnapshot.liveResampledChunksTotal}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SheetSoftInk,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = onResetDiagnostics,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.testTag("voice_settings_diagnostics_reset_btn")
                                        ) {
                                            Text("Reset Metrics", style = MaterialTheme.typography.labelSmall, color = SheetAccentCyan)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onResetDefault,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("voice_reset_default_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pulihkan Default",
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = SheetDeepNavy
                        ),
                        modifier = Modifier
                            .weight(0.75f)
                            .minimumInteractiveComponentSize()
                            .testTag("voice_settings_done_btn")
                    ) {
                        Text("Selesai", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

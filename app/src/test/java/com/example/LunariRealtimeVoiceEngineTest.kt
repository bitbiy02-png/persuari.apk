package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiChatRole
import com.example.ai.AiSpeechLanguage
import com.example.ai.AiUniverseToolBridge
import com.example.ai.LiveAvatarState
import com.example.ai.LiveCallAudioEngine
import com.example.ai.LiveCallConnectionState
import com.example.ai.LiveCallMetrics
import com.example.ai.LiveCallUiState
import com.example.ai.LiveTranscriptLine
import com.example.ai.LiveTurnTimestamps
import com.example.ai.LunariDiagnosticsSnapshot
import com.example.ai.LunariLiveCallCoordinator
import com.example.ai.LunariLiveCallRepository
import com.example.ai.LunariPerformanceMonitor
import com.example.ai.LunariVoicePreset
import com.example.ai.LunariVoiceSettings
import com.example.ui.components.LunariVoiceSettingsSheet
import com.example.ui.screens.LunariLiveCallScreen
import com.example.ui.theme.MyLittleUniverseTheme
import com.google.firebase.ai.type.TextPart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LunariRealtimeVoiceEngineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `pcm audio engine parses sample rates and linearly resamples mono 16bit audio accurately`() {
        assertEquals(16_000, LiveCallAudioEngine.INPUT_SAMPLE_RATE_HZ)
        assertEquals(24_000, LiveCallAudioEngine.OUTPUT_SAMPLE_RATE_HZ)
        assertEquals(640, LiveCallAudioEngine.INPUT_FRAME_BYTES)

        assertEquals(16_000, LiveCallAudioEngine.parsePcmSampleRateHz("audio/pcm;rate=16000"))
        assertEquals(24_000, LiveCallAudioEngine.parsePcmSampleRateHz("audio/pcm;rate=24000"))
        assertEquals(48_000, LiveCallAudioEngine.parsePcmSampleRateHz("audio/L16; rate=48000"))
        assertEquals(24_000, LiveCallAudioEngine.parsePcmSampleRateHz(null))

        // Generate 160 samples (10ms) of a 440Hz sine wave at 16kHz -> resample to 24kHz (240 samples)
        val srcSamples = 160
        val srcBytes = ByteArray(srcSamples * 2)
        for (i in 0 until srcSamples) {
            val sample = (12_000.0 * sin(2.0 * PI * 440.0 * i / 16_000.0)).roundToInt()
            srcBytes[i * 2] = (sample and 0xFF).toByte()
            srcBytes[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
        }

        val up24k = LiveCallAudioEngine.resamplePcm16Mono(srcBytes, 16_000, 24_000)
        assertEquals(240 * 2, up24k.size)
        assertTrue(LiveCallAudioEngine.computePcm16Rms(up24k) > 0.25f)

        // Downsample 48kHz (480 samples) -> 24kHz (240 samples)
        val src48 = ByteArray(480 * 2)
        for (i in 0 until 480) {
            val sample = (10_000.0 * sin(2.0 * PI * 440.0 * i / 48_000.0)).roundToInt()
            src48[i * 2] = (sample and 0xFF).toByte()
            src48[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
        }
        val down24k = LiveCallAudioEngine.resamplePcm16Mono(src48, 48_000, 24_000)
        assertEquals(240 * 2, down24k.size)
        assertTrue(LiveCallAudioEngine.computePcm16Rms(down24k) > 0.20f)

        // Quiet background floor computes low RMS cleanly
        val silence = ByteArray(640)
        assertEquals(0f, LiveCallAudioEngine.computePcm16Rms(silence), 0.0001f)
    }

    @Test
    fun `live system instruction adapts to slow fast normal speeds and warm Indonesian persona`() {
        val repo = LunariLiveCallRepository()

        val slowSys = repo.buildLiveSystemInstruction(
            contextSnippet = "Pengguna sedang menenangkan pikiran setelah kelas sore.",
            sharedPageContext = null,
            language = AiSpeechLanguage.INDONESIAN,
            voiceSettings = LunariVoiceSettings(LunariVoicePreset.ACHIRD, speakingSpeed = 0.85f)
        ).parts.joinToString("\n") { (it as? TextPart)?.text.orEmpty() }
        assertTrue(slowSys.contains("Lunari"))
        assertTrue(slowSys.contains("Persuari"))
        assertTrue(slowSys.contains("sedikit lebih santai dan tenang"))
        assertTrue(slowSys.contains("Utamakan Bahasa Indonesia sehari-hari"))
        assertTrue(slowSys.contains("Jika pengguna menyela"))

        val fastSys = repo.buildLiveSystemInstruction(
            contextSnippet = "",
            sharedPageContext = null,
            language = AiSpeechLanguage.INDONESIAN,
            voiceSettings = LunariVoiceSettings(LunariVoicePreset.ACHIRD, speakingSpeed = 1.25f)
        ).parts.joinToString("\n") { (it as? TextPart)?.text.orEmpty() }
        assertTrue(fastSys.contains("sedikit lebih sigap dan ringkas"))
    }

    @Test
    fun `recovery turns builder preserves alternating user-model context across disconnects`() {
        val transcripts = listOf(
            LiveTranscriptLine("0", AiChatRole.ASSISTANT, "Halo, aku Lunari!", isPartial = false),
            LiveTranscriptLine("1", AiChatRole.USER, "Halo Lunari, bantu ringkas materi fisika dong", isPartial = false),
            LiveTranscriptLine("2", AiChatRole.ASSISTANT, "Siap, bagian mana yang ingin kita bahas?", isPartial = false),
            LiveTranscriptLine("3", AiChatRole.USER, "Hukum Newton pertama", isPartial = false),
            LiveTranscriptLine("4", AiChatRole.USER, "tentang kelembaman", isPartial = false),
            LiveTranscriptLine("5", AiChatRole.ASSISTANT, "Masih mengetik...", isPartial = true)
        )

        val turns = LunariLiveCallRepository.buildRecoveryTurns(transcripts)
        // Leading unsolicited model line and trailing unfinished partial line are excluded;
        // consecutive finalized user fragments are merged cleanly.
        assertEquals(3, turns.size)
        assertEquals("user", turns[0].role)
        assertEquals("model", turns[1].role)
        assertEquals("user", turns[2].role)
        val mergedUserText = (turns[2].parts.first() as TextPart).text
        assertTrue(mergedUserText.contains("Hukum Newton pertama"))
        assertTrue(mergedUserText.contains("tentang kelembaman"))
    }

    @Test
    fun `transient error classification retries network outages and stops on hard auth errors`() {
        assertTrue(LunariLiveCallRepository.isTransientLiveError(IOException("WebSocket EOF during audio turn")))
        assertTrue(LunariLiveCallRepository.isTransientLiveError(RuntimeException("HTTP 503 service unavailable")))
        assertFalse(LunariLiveCallRepository.isTransientLiveError(SecurityException("HTTP 403 Forbidden")))
        assertFalse(LunariLiveCallRepository.isTransientLiveError(IllegalStateException("App Check token invalid")))
        assertTrue(LunariLiveCallRepository.isHardAuthError(IllegalStateException("App Check failed 401")))
    }

    @Test
    fun `performance monitor computes 7 timestamps and 5 durations accurately without PII`() {
        LunariPerformanceMonitor.reset()

        val turn1 = LiveTurnTimestamps(
            turnId = 1,
            micCaptureStartedMs = 1_000L,
            audioTransmissionStartedMs = 1_025L,
            userSpeechEndedMs = 2_000L,
            firstServerResponseMs = 2_210L,
            firstAudioChunkReceivedMs = 2_240L,
            firstAudioPlaybackStartedMs = 2_265L,
            responseCompletedMs = 3_400L
        )
        assertEquals(265L, turn1.ttfaMs)
        assertEquals(1_400L, turn1.totalResponseLatencyMs)
        assertEquals(240L, turn1.audioProcessingDurationMs)
        assertEquals(25L, turn1.playbackPipelineDelayMs)

        LunariPerformanceMonitor.recordLiveConnected(connectMs = 310L, modelUsed = "gemini-3.1-flash-live-preview")
        LunariPerformanceMonitor.recordLiveTurnTimestamps(turn1)

        val turn2 = LiveTurnTimestamps(
            turnId = 2,
            micCaptureStartedMs = 5_000L,
            audioTransmissionStartedMs = 5_020L,
            userSpeechEndedMs = 6_000L,
            firstServerResponseMs = 6_180L,
            firstAudioChunkReceivedMs = 6_200L,
            firstAudioPlaybackStartedMs = 6_225L,
            responseCompletedMs = 7_100L
        )
        LunariPerformanceMonitor.recordLiveTurnTimestamps(turn2)
        LunariPerformanceMonitor.recordLiveGoAway()
        LunariPerformanceMonitor.updateResumptionHandleAvailability(true)
        LunariPerformanceMonitor.recordLiveReconnect(durationMs = 480L)
        LunariPerformanceMonitor.recordAudioResampled()

        val snap = LunariPerformanceMonitor.snapshot.value
        assertEquals("gemini-3.1-flash-live-preview", snap.activeLiveModel)
        assertEquals(310L, snap.lastLiveConnectMs)
        assertEquals(2, snap.liveTurnsCompleted)
        assertEquals(225L, snap.lastLiveTtfaMs)
        assertEquals(245L, snap.avgLiveTtfaMs)
        assertEquals(1_100L, snap.lastLiveTurnTotalMs)
        assertEquals(200L, snap.lastLiveAudioProcessingMs)
        assertEquals(25L, snap.lastLivePlaybackPipelineMs)
        assertEquals(480L, snap.lastLiveReconnectDurationMs)
        assertEquals(1, snap.liveGoAwayEventsTotal)
        assertEquals(1, snap.liveReconnectsTotal)
        assertEquals(1L, snap.liveResampledChunksTotal)
        assertTrue(snap.hasActiveResumptionHandle)
        assertEquals(turn2, snap.lastTurnTimestamps)
    }

    @Test
    fun `coordinator handles mic permission denied background lifecycle mute and pause cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val coordinator = LunariLiveCallCoordinator(
            context = context,
            scope = scope,
            getLanguage = { AiSpeechLanguage.INDONESIAN },
            getConversationContextSnippet = { "" },
            getSharedPageContext = { null },
            getToolBridge = {
                object : AiUniverseToolBridge {
                    override suspend fun executeTool(call: com.google.firebase.ai.type.FunctionCallPart): com.example.ai.AiToolResult =
                        com.example.ai.AiToolResult(kotlinx.serialization.json.JsonObject(emptyMap()))
                }
            },
            onBeforeStartCall = {},
            onTranscriptsFinalized = {}
        )

        coordinator.onMicPermissionDenied()
        assertFalse(coordinator.uiState.value.micPermissionGranted)
        assertEquals(LiveCallConnectionState.ERROR, coordinator.uiState.value.connectionState)
        assertEquals(LiveAvatarState.ERROR, coordinator.uiState.value.avatarState)
        assertNotNull(coordinator.uiState.value.errorMessage)

        // When call is in ERROR/inactive state, background lifecycle change safely preserves state.
        coordinator.onBackgroundChanged(true)
        assertEquals(LiveCallConnectionState.ERROR, coordinator.uiState.value.connectionState)
        coordinator.onBackgroundChanged(false)
        assertEquals(LiveCallConnectionState.ERROR, coordinator.uiState.value.connectionState)

        coordinator.toggleMute()
        assertTrue(coordinator.uiState.value.isMuted)
        assertEquals("Mikrofon dibisukan", coordinator.uiState.value.statusBannerText)

        coordinator.togglePauseCall()
        assertTrue(coordinator.uiState.value.isPaused)
        assertEquals(LiveAvatarState.IDLE, coordinator.uiState.value.avatarState)
        assertEquals("Panggilan dijeda", coordinator.uiState.value.statusBannerText)

        coordinator.toggleTranscript()
        assertFalse(coordinator.uiState.value.showTranscript)

        coordinator.release()
        scope.cancel()
    }

    private fun sampleDiagnosticsSnapshot(): LunariDiagnosticsSnapshot = LunariDiagnosticsSnapshot(
        activeLiveModel = "gemini-3.1-flash-live-preview",
        lastLiveConnectMs = 295L,
        lastLiveTtfaMs = 240L,
        avgLiveTtfaMs = 255L,
        liveTurnsCompleted = 3,
        lastLiveTurnTotalMs = 1_120L,
        lastLiveAudioProcessingMs = 215L,
        lastLivePlaybackPipelineMs = 25L,
        lastLiveInterruptMs = 6L,
        lastLiveReconnectDurationMs = 420L,
        liveReconnectsTotal = 1,
        liveGoAwayEventsTotal = 1,
        liveResampledChunksTotal = 2L,
        hasActiveResumptionHandle = true,
        lastTurnTimestamps = LiveTurnTimestamps(
            turnId = 3,
            micCaptureStartedMs = 10_000L,
            audioTransmissionStartedMs = 10_020L,
            userSpeechEndedMs = 11_000L,
            firstServerResponseMs = 11_190L,
            firstAudioChunkReceivedMs = 11_215L,
            firstAudioPlaybackStartedMs = 11_240L,
            responseCompletedMs = 12_120L
        )
    )

    @Test
    fun `live call screen renders RECONNECTING state and collapsible developer diagnostics panel`() {
        val diagSnap = sampleDiagnosticsSnapshot()
        var resetCount = 0
        val liveState = LiveCallUiState(
            isScreenVisible = true,
            connectionState = LiveCallConnectionState.RECONNECTING,
            avatarState = LiveAvatarState.RECONNECTING,
            statusBannerText = "Menyambungkan ulang...",
            activeVoiceName = "Achird",
            metrics = LiveCallMetrics(
                modelUsed = "gemini-3.1-flash-live-preview",
                setupCompleteReceived = true,
                hasResumptionHandle = true,
                inputAudioPacketsSent = 140L,
                outputAudioChunksPlayed = 48L
            )
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LunariLiveCallScreen(
                    state = liveState,
                    autoStartOnLaunch = false,
                    diagnosticsSnapshot = diagSnap,
                    onResetDiagnostics = { resetCount++ },
                    onStartOrRetryCall = {},
                    onEndCallAndNavigateBack = {},
                    onToggleMute = {},
                    onToggleSpeaker = {},
                    onToggleTranscript = {},
                    onSwitchToTextChat = {},
                    onLifecycleBackgroundChanged = {},
                    onMicPermissionDenied = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Menyambungkan ulang...").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_live_diagnostics_toggle_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_live_diagnostics_panel").assertIsDisplayed()
        composeTestRule.onNodeWithText("Developer Voice Diagnostics (Non-PII)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_live_diagnostics_reset_btn").performClick()
        assertEquals(1, resetCount)
    }

    @Test
    fun `voice settings sheet expands developer diagnostics metrics without PII`() {
        val diagSnap = sampleDiagnosticsSnapshot()
        var resetCount = 0

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LunariVoiceSettingsSheet(
                    settings = LunariVoiceSettings(),
                    isPreviewingVoice = false,
                    activeEngineLabel = "Gemini TTS",
                    diagnosticsSnapshot = diagSnap,
                    onResetDiagnostics = { resetCount++ },
                    onSelectPreset = {},
                    onSpeedChange = {},
                    onVolumeChange = {},
                    onPreviewIndonesian = {},
                    onPreviewEnglish = {},
                    onStopPreview = {},
                    onResetDefault = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("voice_settings_diagnostics_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("voice_settings_diagnostics_reset_btn").performScrollTo().performClick()
        assertEquals(1, resetCount)
    }
}

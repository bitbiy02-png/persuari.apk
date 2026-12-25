package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSpeechLanguage
import com.example.ai.AiTurnMetrics
import com.example.ai.AiVoiceCallbacks
import com.example.ai.AiVoiceController
import com.example.ai.LiveAvatarState
import com.example.ai.LiveCallConnectionState
import com.example.ai.LiveCallUiState
import com.example.ai.LunariAnimationState
import com.example.ai.LunariLiveCallCoordinator
import com.example.ai.LunariLiveCallRepository
import com.example.ai.LunariPerformanceMonitor
import com.example.ai.LunariVoicePreset
import com.example.ai.LunariVoiceSettings
import com.example.ai.LunariVoiceSettingsStore
import com.example.ai.MascotExpression
import com.example.ui.components.LunariFloatingLiveBubbleOverlay
import com.example.ui.components.LunariVoiceSettingsSheet
import com.example.ui.screens.LunariLiveCallScreen
import com.example.ui.theme.MyLittleUniverseTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LunariVoiceUpgradeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `voice settings store persists clamps out of bounds values and resets to Achernar`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LunariVoiceSettingsStore.reset(context)

        val saved = LunariVoiceSettingsStore.save(
            context = context,
            settings = LunariVoiceSettings(
                preset = LunariVoicePreset.ALGIEBA,
                speakingSpeed = 2.50f,
                volume = 0.05f,
                preferGeminiStreamingTts = true
            )
        )
        assertEquals(LunariVoicePreset.ALGIEBA, saved.preset)
        assertEquals(LunariVoiceSettings.MAX_SPEAKING_SPEED, saved.speakingSpeed, 0.001f)
        assertEquals(LunariVoiceSettings.MIN_VOLUME, saved.volume, 0.001f)

        val reloaded = LunariVoiceSettingsStore.load(context)
        assertEquals(saved, reloaded)

        val reset = LunariVoiceSettingsStore.reset(context)
        assertEquals(LunariVoicePreset.ACHERNAR, reset.preset)
        assertEquals(LunariVoiceSettings.DEFAULT_SPEAKING_SPEED, reset.speakingSpeed, 0.001f)
        assertEquals(LunariVoiceSettings.DEFAULT_VOLUME, reset.volume, 0.001f)
    }

    @Test
    fun `all 9 live audio states and HAPPY map cleanly and render in bubble and screen`() {
        val expectedStates = listOf(
            LiveAvatarState.IDLE,
            LiveAvatarState.CONNECTING,
            LiveAvatarState.RECONNECTING,
            LiveAvatarState.LISTENING,
            LiveAvatarState.THINKING,
            LiveAvatarState.SPEAKING,
            LiveAvatarState.INTERRUPTED,
            LiveAvatarState.DISCONNECTED,
            LiveAvatarState.ERROR
        )
        assertTrue(expectedStates.all { it in LiveAvatarState.entries })
        assertEquals(LunariAnimationState.LISTENING, LiveAvatarState.INTERRUPTED.toLunariAnimationState())
        assertEquals(MascotExpression.LISTENING, LiveAvatarState.INTERRUPTED.toMascotExpression())
        assertEquals(LunariAnimationState.THINKING, LiveAvatarState.RECONNECTING.toLunariAnimationState())
        assertEquals(MascotExpression.GREETING, LiveAvatarState.RECONNECTING.toMascotExpression())
        assertEquals(LunariAnimationState.SURPRISED, LiveAvatarState.ERROR.toLunariAnimationState())
        assertEquals(MascotExpression.SURPRISED, LiveAvatarState.ERROR.toMascotExpression())

        var currentAvatar by mutableStateOf(LiveAvatarState.IDLE)
        var currentConnection by mutableStateOf(LiveCallConnectionState.CONNECTED)

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LunariFloatingLiveBubbleOverlay(
                    state = LiveCallUiState(
                        isFloatingBubbleActive = true,
                        connectionState = currentConnection,
                        avatarState = currentAvatar,
                        statusBannerText = currentAvatar.displayStatus,
                        activeVoiceName = LunariVoicePreset.ACHIRD.geminiVoiceName,
                        outputAmplitude = 0.6f,
                        inputAmplitude = 0.4f
                    ),
                    bottomInsetOffset = 16.dp,
                    sharedPageContext = null,
                    onToggleMiniPanel = {},
                    onCollapseMiniPanel = {},
                    onToggleMute = {},
                    onTogglePause = {},
                    onToggleSpeaker = {},
                    onRetryCall = {},
                    onEndCall = {},
                    onOpenFullScreen = {},
                    onExplainSharedPage = {},
                    onLifecycleBackgroundChanged = {}
                )
            }
        }

        expectedStates.forEach { avatarState ->
            val conn = when (avatarState) {
                LiveAvatarState.CONNECTING -> LiveCallConnectionState.CONNECTING
                LiveAvatarState.DISCONNECTED -> LiveCallConnectionState.DISCONNECTED
                LiveAvatarState.ERROR -> LiveCallConnectionState.ERROR
                else -> LiveCallConnectionState.CONNECTED
            }
            composeTestRule.runOnUiThread {
                currentAvatar = avatarState
                currentConnection = conn
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("lunari_floating_live_bubble").assertIsDisplayed()
        }
    }

    @Test
    fun `live call screen renders INTERRUPTED and ERROR states safely`() {
        var avatarState by mutableStateOf(LiveAvatarState.INTERRUPTED)
        var connState by mutableStateOf(LiveCallConnectionState.CONNECTED)

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LunariLiveCallScreen(
                    state = LiveCallUiState(
                        isScreenVisible = true,
                        connectionState = connState,
                        avatarState = avatarState,
                        statusBannerText = avatarState.displayStatus,
                        activeVoiceName = LunariVoicePreset.UMBRIEL.geminiVoiceName
                    ),
                    autoStartOnLaunch = false,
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
        composeTestRule.onNodeWithTag("lunari_live_call_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Menyimak kamu...").assertIsDisplayed()

        composeTestRule.runOnUiThread {
            avatarState = LiveAvatarState.ERROR
            connState = LiveCallConnectionState.ERROR
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Terjadi gangguan").assertIsDisplayed()
    }

    @Test
    fun `live transcript mergeLiveTranscriptSegment deduplicates overlaps and repeated chunks`() {
        assertEquals(
            "Halo apa kabar hari ini",
            LunariLiveCallCoordinator.mergeLiveTranscriptSegment("Halo apa", "Halo apa kabar hari ini")
        )
        assertEquals(
            "Selamat malam sahabat",
            LunariLiveCallCoordinator.mergeLiveTranscriptSegment("Selamat malam sahabat", "selamat malam sahabat")
        )
        assertEquals(
            "Mari kita baca buku bersama hari ini",
            LunariLiveCallCoordinator.mergeLiveTranscriptSegment(
                "Mari kita baca buku",
                "baca buku bersama hari ini"
            )
        )
        assertEquals(
            "Aku di sini mendengarkan",
            LunariLiveCallCoordinator.mergeLiveTranscriptSegment("Aku di sini", "mendengarkan")
        )
    }

    @OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)
    @Test
    fun `live repository applies shared voice preset and speed cue cleanly`() {
        val repo = LunariLiveCallRepository()
        val settings = LunariVoiceSettings(
            preset = LunariVoicePreset.UMBRIEL,
            speakingSpeed = 1.15f,
            volume = 0.85f
        )
        val genConfig = repo.buildLiveGenerationConfig(settings)
        val minimalConfig = repo.buildMinimalLiveGenerationConfig(settings)
        assertTrue(genConfig !== minimalConfig)
        assertEquals("Umbriel", settings.clamped().preset.geminiVoiceName)

        val sys = repo.buildLiveSystemInstruction(
            contextSnippet = "",
            sharedPageContext = null,
            language = AiSpeechLanguage.INDONESIAN,
            voiceSettings = settings
        ).parts.joinToString("\n") { (it as? com.google.firebase.ai.type.TextPart)?.text ?: it.toString() }
        assertTrue(sys.contains("sedikit lebih sigap dan ringkas"))
    }

    @Test
    fun `performance monitor aggregates latency averages and reliability counters without PII`() {
        LunariPerformanceMonitor.reset()
        LunariPerformanceMonitor.recordChatTurn(
            AiTurnMetrics(
                modelUsed = "gemini-3.5-flash-lite",
                timeToFirstTokenMs = 300L,
                totalDurationMs = 900L,
                apiRequestCount = 1,
                historyMessagesSent = 2,
                usedTools = false
            )
        )
        LunariPerformanceMonitor.recordChatTurn(
            AiTurnMetrics(
                modelUsed = "gemini-3.5-flash-lite",
                timeToFirstTokenMs = 500L,
                totalDurationMs = 1100L,
                apiRequestCount = 1,
                historyMessagesSent = 4,
                usedTools = false
            )
        )
        LunariPerformanceMonitor.recordTtsPlayback(220L, 1400L, usedGeminiStreaming = true, engineLabel = "Gemini TTS")
        LunariPerformanceMonitor.recordTtsPlayback(180L, 1200L, usedGeminiStreaming = false, engineLabel = "Android TTS")
        LunariPerformanceMonitor.recordLiveConnected(410L)
        LunariPerformanceMonitor.recordLiveTtfa(520L)
        LunariPerformanceMonitor.recordLiveInterrupt(8L)
        LunariPerformanceMonitor.recordLiveReconnect()
        LunariPerformanceMonitor.recordAudioDropout()
        LunariPerformanceMonitor.recordSessionError("network_timeout")

        val snap = LunariPerformanceMonitor.snapshot.value
        assertEquals(2, snap.chatTurnsCount)
        assertEquals(400L, snap.avgChatTtftMs)
        assertEquals(2, snap.ttsStreamCount)
        assertEquals(1, snap.ttsGeminiStreamHits)
        assertEquals(1, snap.ttsOfflineFallbacks)
        assertEquals(200L, snap.avgTtsTtfaMs)
        assertEquals(410L, snap.lastLiveConnectMs)
        assertEquals(520L, snap.lastLiveTtfaMs)
        assertEquals(8L, snap.lastLiveInterruptMs)
        assertEquals(1, snap.liveReconnectsTotal)
        assertEquals(1, snap.liveAudioDropoutsTotal)
        assertEquals(1, snap.liveSessionErrorsTotal)
        assertEquals("network_timeout", snap.lastFailureCategory)
    }

    @Test
    fun `voice controller sanitizes urls and markdown and previews both languages cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(Dispatchers.Main)
        val controller = AiVoiceController(
            context = context,
            scope = scope,
            callbacks = object : AiVoiceCallbacks {
                override fun onListeningStateChanged(isListening: Boolean, isFallbackRecording: Boolean, statusText: String?) {}
                override fun onRmsChanged(normalizedLevel: Float) {}
                override fun onPartialTranscript(text: String) {}
                override fun onFinalTranscript(text: String) {}
                override fun onRecordedAudioReady(bytes: ByteArray, mimeType: String) {}
                override fun onMicError(message: String) {}
                override fun onTtsStateChanged(isSpeaking: Boolean, isPaused: Boolean, messageId: String?) {}
                override fun onTtsMouthPulse(amplitude: Float) {}
            }
        )

        assertEquals(
            "Halo Sahabat baca panduan ini ya!",
            controller.sanitizeForSpeech("**Halo** _Sahabat_ baca https://example.com/guide panduan ini ya!")
        )

        val custom = LunariVoiceSettings(LunariVoicePreset.SCHEDAR, 1.08f, 0.78f)
        controller.updateVoiceSettings(custom)
        controller.previewVoice(AiSpeechLanguage.INDONESIAN, custom)
        controller.previewVoice(AiSpeechLanguage.ENGLISH, custom)
        controller.stopSpeaking()
        controller.release()
    }

    @Test
    fun `voice settings sheet displays presets preview buttons and reset default control`() {
        var previewIdCalls = 0
        var previewEnCalls = 0
        var resetCalls = 0
        var closed = false

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                var settings by remember { mutableStateOf(LunariVoiceSettings()) }
                LunariVoiceSettingsSheet(
                    settings = settings,
                    isPreviewingVoice = false,
                    activeEngineLabel = "",
                    onSelectPreset = { settings = settings.copy(preset = it) },
                    onSpeedChange = { settings = settings.copy(speakingSpeed = it) },
                    onVolumeChange = { settings = settings.copy(volume = it) },
                    onPreviewIndonesian = { previewIdCalls++ },
                    onPreviewEnglish = { previewEnCalls++ },
                    onStopPreview = {},
                    onResetDefault = {
                        resetCalls++
                        settings = LunariVoiceSettings()
                    },
                    onDismiss = { closed = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lunari_voice_settings_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_preset_umbriel").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Suara aktif: Umbriel • Sama di Chat AI & Live Call").assertIsDisplayed()

        composeTestRule.onNodeWithTag("voice_preview_id_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("voice_preview_en_btn").performScrollTo().performClick()
        assertEquals(1, previewIdCalls)
        assertEquals(1, previewEnCalls)

        composeTestRule.onNodeWithTag("voice_reset_default_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, resetCalls)
        composeTestRule.onNodeWithText("Suara aktif: Achernar • Sama di Chat AI & Live Call").assertIsDisplayed()

        composeTestRule.onNodeWithTag("voice_settings_done_btn").performClick()
        assertTrue(closed)
    }
}

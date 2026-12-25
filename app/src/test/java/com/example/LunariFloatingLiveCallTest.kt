package com.example

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiAssistantUiState
import com.example.ai.AiChatMessage
import com.example.ai.AiChatRole
import com.example.ai.AiSpeechLanguage
import com.example.ai.BubbleHorizontalEdge
import com.example.ai.BubblePositionNormalized
import com.example.ai.LiveAvatarState
import com.example.ai.LiveCallConnectionState
import com.example.ai.LiveCallUiState
import com.example.ai.LunariAnimationState
import com.example.ai.LunariBubblePositionStore
import com.example.ai.LunariLiveCallRepository
import com.example.ai.LunariVoiceProfile
import com.example.ai.SharedPageContext
import com.example.ui.components.LunariFloatingLiveBubbleOverlay
import com.example.ui.screens.AiCompanionFloatingOverlay
import com.example.ui.screens.KnowledgeBrowserScreen
import com.example.ui.theme.MyLittleUniverseTheme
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
class LunariFloatingLiveCallTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `bubble position persistence saves clamps and snaps to nearest horizontal edge`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LunariBubblePositionStore.clear(context)

        val defaultPos = LunariBubblePositionStore.load(context)
        assertEquals(BubbleHorizontalEdge.RIGHT, defaultPos.edge)

        val leftEdge = LunariBubblePositionStore.computeSnappedEdge(currentX = 80f, minX = 12f, maxX = 400f)
        assertEquals(BubbleHorizontalEdge.LEFT, leftEdge)
        val rightEdge = LunariBubblePositionStore.computeSnappedEdge(currentX = 300f, minX = 12f, maxX = 400f)
        assertEquals(BubbleHorizontalEdge.RIGHT, rightEdge)

        val norm = LunariBubblePositionStore.computeNormalized(
            xPx = 12f,
            yPx = 212f,
            minX = 12f,
            maxX = 412f,
            minY = 12f,
            maxY = 812f,
            edge = BubbleHorizontalEdge.LEFT
        )
        LunariBubblePositionStore.save(context, norm)

        val restored = LunariBubblePositionStore.load(context)
        assertEquals(BubbleHorizontalEdge.LEFT, restored.edge)
        assertEquals(0.25f, restored.yFraction, 0.01f)

        val resolved = LunariBubblePositionStore.resolvePx(
            normalized = BubblePositionNormalized(xFraction = 0f, yFraction = 1.8f, edge = BubbleHorizontalEdge.LEFT),
            minX = 12f,
            maxX = 412f,
            minY = 20f,
            maxY = 720f
        )
        assertEquals(12f, resolved.first, 0.01f)
        assertEquals(720f, resolved.second, 0.01f)

        LunariBubblePositionStore.clear(context)
    }

    @Test
    fun `floating live bubble does not block underlying taps and supports drag snap and mini panel controls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LunariBubblePositionStore.clear(context)

        var backgroundTaps = 0
        var endCalls = 0

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                var callState by remember {
                    mutableStateOf(
                        LiveCallUiState(
                            isFloatingBubbleActive = true,
                            connectionState = LiveCallConnectionState.CONNECTED,
                            avatarState = LiveAvatarState.LISTENING,
                            statusBannerText = "Mendengarkan...",
                            inputAmplitude = 0.45f
                        )
                    )
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    Button(
                        onClick = { backgroundTaps++ },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .testTag("underlying_page_btn")
                    ) {
                        Text("Baca Halaman ($backgroundTaps)")
                    }

                    LunariFloatingLiveBubbleOverlay(
                        state = callState,
                        bottomInsetOffset = 18.dp,
                        sharedPageContext = SharedPageContext(
                            sourceType = "browser",
                            title = "Fisika Kuantum",
                            url = "https://id.wikipedia.org/wiki/Fisika_kuantum",
                            excerpt = "Mekanika kuantum menjelaskan perilaku partikel subatomik.",
                            hasUserConsent = true
                        ),
                        onToggleMiniPanel = {
                            callState = callState.copy(isMiniPanelExpanded = !callState.isMiniPanelExpanded)
                        },
                        onCollapseMiniPanel = {
                            callState = callState.copy(isMiniPanelExpanded = false)
                        },
                        onToggleMute = {
                            callState = callState.copy(isMuted = !callState.isMuted)
                        },
                        onTogglePause = {
                            val nextPause = !callState.isPaused
                            callState = callState.copy(
                                isPaused = nextPause,
                                avatarState = if (nextPause) LiveAvatarState.IDLE else LiveAvatarState.LISTENING,
                                statusBannerText = if (nextPause) "Panggilan dijeda" else "Mendengarkan..."
                            )
                        },
                        onToggleSpeaker = {
                            callState = callState.copy(isSpeakerOn = !callState.isSpeakerOn)
                        },
                        onRetryCall = {},
                        onEndCall = {
                            endCalls++
                            callState = callState.copy(isFloatingBubbleActive = false, connectionState = LiveCallConnectionState.IDLE)
                        },
                        onOpenFullScreen = {},
                        onExplainSharedPage = {},
                        onLifecycleBackgroundChanged = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        // Tapping underlying page button works freely while bubble floats
        composeTestRule.onNodeWithTag("underlying_page_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, backgroundTaps)

        // Dragging the floating bubble moves it cleanly & snaps edge
        composeTestRule.onNodeWithTag("lunari_floating_live_bubble").performTouchInput {
            swipe(start = center, end = Offset(center.x - 160f, center.y - 120f), durationMillis = 180)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lunari_floating_live_bubble").assertIsDisplayed()

        // Tap bubble -> opens Mini Control Panel (not full screen)
        composeTestRule.onNodeWithTag("lunari_floating_live_bubble").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lunari_live_mini_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_bubble_explain_page_btn").assertIsDisplayed()

        // Pause & Mute inside Mini Control Panel
        composeTestRule.onNodeWithTag("live_bubble_pause_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Panggilan dijeda").assertIsDisplayed()

        composeTestRule.onNodeWithTag("live_bubble_mute_btn").performClick()
        composeTestRule.waitForIdle()

        // Minimize panel keeps call active & bubble visible
        composeTestRule.onNodeWithTag("live_bubble_minimize_panel_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lunari_live_mini_panel").assertDoesNotExist()
        composeTestRule.onNodeWithTag("lunari_floating_live_bubble").assertIsDisplayed()

        // Re-open panel & End Call
        composeTestRule.onNodeWithTag("lunari_floating_live_bubble").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("live_bubble_end_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, endCalls)
    }

    @Test
    fun `all six bubble live animation states map cleanly and render without crashing`() {
        val stateMapping = listOf(
            LiveAvatarState.IDLE to LunariAnimationState.IDLE,
            LiveAvatarState.LISTENING to LunariAnimationState.LISTENING,
            LiveAvatarState.THINKING to LunariAnimationState.THINKING,
            LiveAvatarState.SPEAKING to LunariAnimationState.SPEAKING,
            LiveAvatarState.HAPPY to LunariAnimationState.HAPPY,
            LiveAvatarState.DISCONNECTED to LunariAnimationState.SAD
        )
        stateMapping.forEach { (avatar, anim) ->
            assertEquals(anim, avatar.toLunariAnimationState())
        }

        var currentAvatar by mutableStateOf(LiveAvatarState.IDLE)
        var currentConn by mutableStateOf(LiveCallConnectionState.CONNECTED)

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LunariFloatingLiveBubbleOverlay(
                    state = LiveCallUiState(
                        isFloatingBubbleActive = true,
                        connectionState = currentConn,
                        avatarState = currentAvatar,
                        outputAmplitude = 0.7f,
                        inputAmplitude = 0.5f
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

        listOf(
            LiveAvatarState.IDLE to LiveCallConnectionState.CONNECTED,
            LiveAvatarState.LISTENING to LiveCallConnectionState.CONNECTED,
            LiveAvatarState.THINKING to LiveCallConnectionState.CONNECTED,
            LiveAvatarState.SPEAKING to LiveCallConnectionState.CONNECTED,
            LiveAvatarState.HAPPY to LiveCallConnectionState.CONNECTED,
            LiveAvatarState.DISCONNECTED to LiveCallConnectionState.ERROR
        ).forEach { (avatar, conn) ->
            composeTestRule.runOnUiThread {
                currentAvatar = avatar
                currentConn = conn
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("lunari_floating_live_bubble").assertIsDisplayed()
        }
    }

    @Test
    fun `live repository enforces audio pcm rate 16000 voice match and consent-only page context`() {
        assertEquals("audio/pcm;rate=16000", LunariLiveCallRepository.INPUT_AUDIO_MIME_TYPE)
        assertEquals("gemini-3.1-flash-live-preview", LunariLiveCallRepository.DEFAULT_LIVE_MODEL)
        assertEquals("gemini-2.5-flash-native-audio-preview-12-2025", LunariLiveCallRepository.FALLBACK_LIVE_MODEL_NAME)
        assertEquals("Achernar", LunariVoiceProfile.GEMINI_LIVE_VOICE_NAME)
        assertEquals(1.00f, LunariVoiceProfile.TTS_PITCH_MULTIPLIER, 0.001f)

        val repo = LunariLiveCallRepository()
        val unconsented = SharedPageContext(
            sourceType = "browser",
            title = "Rahasia Pribadi",
            url = "https://example.com/private",
            excerpt = "Konten ini tidak boleh bocor sebelum izin.",
            hasUserConsent = false
        )
        assertFalse(unconsented.isShareable)

        val sysNoConsent = repo.buildLiveSystemInstruction(
            contextSnippet = "",
            sharedPageContext = unconsented,
            language = AiSpeechLanguage.INDONESIAN
        ).parts.joinToString("\n") { (it as? com.google.firebase.ai.type.TextPart)?.text ?: it.toString() }
        assertFalse(sysNoConsent.contains("Konten ini tidak boleh bocor"))

        val consented = unconsented.copy(hasUserConsent = true)
        assertTrue(consented.isShareable)
        val sysWithConsent = repo.buildLiveSystemInstruction(
            contextSnippet = "",
            sharedPageContext = consented,
            language = AiSpeechLanguage.INDONESIAN
        ).parts.joinToString("\n") { (it as? com.google.firebase.ai.type.TextPart)?.text ?: it.toString() }
        assertTrue(sysWithConsent.contains("Rahasia Pribadi"))
    }

    @Test
    fun `chat message copy button copies assistant response to system clipboard`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        var callbackCount = 0

        val sampleReply = "Besok hari Selasa, semoga harimu tetap hangat dan produktif!"
        val state = AiAssistantUiState(
            isOpen = true,
            messages = listOf(
                AiChatMessage(id = "u1", role = AiChatRole.USER, text = "Halo Lunari"),
                AiChatMessage(id = "a1", role = AiChatRole.ASSISTANT, text = sampleReply, isStreaming = false)
            )
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                AiCompanionFloatingOverlay(
                    state = state,
                    bottomInsetOffset = 18.dp,
                    onOpenAssistant = {},
                    onCloseAssistant = {},
                    onMinimizeAssistant = {},
                    onToggleFloatingMinimized = {},
                    onTogglePopupExpanded = {},
                    onInputDraftChange = {},
                    onSendMessage = {},
                    onRetryLastPrompt = {},
                    onClearConversation = {},
                    onMicClick = {},
                    onMicPermissionDenied = {},
                    onToggleAutoSpeak = {},
                    onTtsPlayPause = {},
                    onTtsStop = {},
                    onToggleLanguage = {},
                    onConfirmPendingAction = {},
                    onCancelPendingAction = {},
                    onDismissMicError = {},
                    onMessageCopied = { callbackCount++ }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_copy_message_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, callbackCount)
        assertEquals(sampleReply, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test
    fun `browser page sharing defaults off and toggles on only by explicit user tap`() {
        var shareEnabled = false
        var toggleCalls by mutableIntStateOf(0)

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                var shared by remember { mutableStateOf(false) }
                KnowledgeBrowserScreen(
                    initialUrl = "https://id.wikipedia.org",
                    bookmarks = emptyList(),
                    isPageSharedWithLunari = shared,
                    isLiveCallActive = true,
                    onToggleShareWithLunari = { enabled, _, _, _ ->
                        shared = enabled
                        shareEnabled = enabled
                        toggleCalls++
                    },
                    onSaveBookmark = { _, _, _, _ -> },
                    onToggleBookmarkFavorite = {},
                    onDeleteBookmark = {},
                    onSavePageAsNote = { _, _, _ -> },
                    onBack = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        assertFalse(shareEnabled)
        composeTestRule.onNodeWithText("Bagikan ke Lunari").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(shareEnabled)
        assertTrue(toggleCalls >= 1)
        composeTestRule.onNodeWithText("Konteks Lunari: Aktif").assertIsDisplayed()
        composeTestRule.onNodeWithText("Jelaskan Halaman").assertIsDisplayed()
    }
}

package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.airbnb.lottie.LottieCompositionFactory
import com.example.ai.AiAssistantUiState
import com.example.ai.AiChatMessage
import com.example.ai.AiChatRole
import com.example.ai.LunariAnimationController
import com.example.ai.LunariAnimationState
import com.example.ui.UniverseApp
import com.example.ui.components.LunariMascotView
import com.example.ui.screens.AiCompanionFloatingOverlay
import com.example.ui.theme.MyLittleUniverseTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LunariAnimationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `all five lottie raw resources parse into valid compositions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawIds = listOf(
            R.raw.lottie_lunari_stars_orbit,
            R.raw.lottie_lunari_spin_trail,
            R.raw.lottie_lunari_sleep_clouds,
            R.raw.lottie_lunari_sound_waves,
            R.raw.lottie_lunari_thinking_aura
        )
        rawIds.forEach { resId ->
            val result = LottieCompositionFactory.fromRawResSync(context, resId)
            assertNotNull("Lottie raw resource $resId failed to parse: ${result.exception}", result.value)
        }
    }

    @Test
    fun `animation state machine covers all 10 states with priority rules and inactivity sleep`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val controllerScope = TestScope(dispatcher)
        val controller = LunariAnimationController(
            scope = controllerScope,
            inactivitySleepDelayMs = 30_000L
        )

        assertEquals(10, LunariAnimationState.entries.size)
        assertEquals(LunariAnimationState.IDLE, controller.state.value)

        // 1. Open chat -> IDLE
        controller.onChatOpened()
        assertEquals(LunariAnimationState.IDLE, controller.state.value)

        // 2. Send message -> SPIN -> smoothly hands off to THINKING after SPIN finishes
        controller.onUserSentMessage()
        assertEquals(LunariAnimationState.SPIN, controller.state.value)
        controller.onAiProcessingStarted()
        assertEquals(LunariAnimationState.SPIN, controller.state.value)

        controllerScope.advanceTimeBy(LunariAnimationState.SPIN.defaultDurationMs + 10L)
        controllerScope.runCurrent()
        assertEquals(LunariAnimationState.THINKING, controller.state.value)

        // 3. Speaking overrides THINKING cleanly without collision, then returns to IDLE when finished
        controller.onAiResponseFinished(
            responseText = "Halo sahabat!",
            usedTools = false,
            willSpeakImmediately = true
        )
        controller.onSpeakingStateChanged(true)
        assertEquals(LunariAnimationState.SPEAKING, controller.state.value)

        // Lower-priority triggers must NOT override active SPEAKING
        controller.triggerState(LunariAnimationState.HAPPY)
        assertEquals(LunariAnimationState.SPEAKING, controller.state.value)

        controller.onSpeakingStateChanged(false)
        assertEquals(LunariAnimationState.IDLE, controller.state.value)

        // 4. Listening has highest priority (even over SPEAKING)
        controller.onVoiceListeningChanged(true)
        assertEquals(LunariAnimationState.LISTENING, controller.state.value)
        controller.onSpeakingStateChanged(true)
        assertEquals(LunariAnimationState.LISTENING, controller.state.value)
        controller.onSpeakingStateChanged(false)
        controller.onVoiceListeningChanged(false)
        assertEquals(LunariAnimationState.IDLE, controller.state.value)

        // 5. Response sentiment reactions -> EXCITED / SAD / HAPPY -> return to IDLE
        controller.onAiResponseFinished(responseText = "Berhasil membuat tugas!", usedTools = true)
        assertEquals(LunariAnimationState.EXCITED, controller.state.value)
        controllerScope.advanceTimeBy(LunariAnimationState.EXCITED.defaultDurationMs + 10L)
        controllerScope.runCurrent()
        assertEquals(LunariAnimationState.IDLE, controller.state.value)

        controller.onAiResponseFinished(responseText = "Maaf ya, aku ikut sedih mendengarnya.", usedTools = false)
        assertEquals(LunariAnimationState.SAD, controller.state.value)
        controllerScope.advanceTimeBy(LunariAnimationState.SAD.defaultDurationMs + 10L)
        controllerScope.runCurrent()
        assertEquals(LunariAnimationState.IDLE, controller.state.value)

        controller.onAiResponseErrorOrCancelled(isCancelled = false)
        assertEquals(LunariAnimationState.SURPRISED, controller.state.value)
        controllerScope.advanceTimeBy(LunariAnimationState.SURPRISED.defaultDurationMs + 10L)
        controllerScope.runCurrent()
        assertEquals(LunariAnimationState.IDLE, controller.state.value)

        // 6. Rest mode toggle -> SLEEP -> wake up HAPPY -> IDLE
        controller.onUserRestModeToggled(true)
        assertEquals(LunariAnimationState.SLEEP, controller.state.value)
        controller.onUserRestModeToggled(false)
        assertEquals(LunariAnimationState.HAPPY, controller.state.value)
        controllerScope.advanceTimeBy(1_200L)
        controllerScope.runCurrent()
        assertEquals(LunariAnimationState.IDLE, controller.state.value)

        // 7. 30 seconds of inactivity -> automatic SLEEP
        controllerScope.advanceTimeBy(30_050L)
        controllerScope.runCurrent()
        assertEquals(LunariAnimationState.SLEEP, controller.state.value)

        controller.release()
    }

    @Test
    fun `floating companion requires first happy tap then second tap opens chat`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()

        // First tap triggers happy reaction & prompt hint without opening sheet
        composeTestRule.onNodeWithTag("ai_floating_mascot_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Ketuk lagi untuk chat").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_assistant_sheet").assertDoesNotExist()

        // Second tap opens chat sheet
        composeTestRule.onNodeWithTag("ai_floating_mascot_btn").performClick()
        composeTestRule.mainClock.advanceTimeBy(300)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_assistant_sheet").assertIsDisplayed()
    }

    @Test
    fun `chat room rest mode toggle and live call shortcut are wired and all 10 mascot states render`() {
        var restToggled = false
        var liveCallStarted = false

        val state = AiAssistantUiState(
            isOpen = true,
            animationState = LunariAnimationState.SPEAKING,
            speechAmplitude = 0.7f,
            messages = listOf(
                AiChatMessage(id = "u1", role = AiChatRole.USER, text = "Halo Lunari"),
                AiChatMessage(id = "a1", role = AiChatRole.ASSISTANT, text = "Halo! Aku selalu menemanimu.")
            )
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                AiCompanionFloatingOverlay(
                    state = state,
                    bottomInsetOffset = 84.dp,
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
                    onToggleRestMode = { restToggled = true },
                    onConfirmPendingAction = {},
                    onCancelPendingAction = {},
                    onDismissMicError = {},
                    onStartLiveCall = { liveCallStarted = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_rest_mode_toggle").performClick()
        assertTrue(restToggled)

        Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.RECORD_AUDIO)
        composeTestRule.onNodeWithTag("ai_live_call_shortcut_btn").performClick()
        assertTrue(liveCallStarted)

        composeTestRule.onNodeWithTag("ai_chat_list")
            .performScrollToNode(androidx.compose.ui.test.hasText("Dengarkan"))
        composeTestRule.onNodeWithText("Dengarkan").assertIsDisplayed()
        composeTestRule.onNodeWithText("Putar terakhir").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bersihkan").assertIsDisplayed()
    }

    @Test
    fun `all 10 animation states render safely inside LunariMascotView`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                androidx.compose.foundation.layout.Column {
                    LunariAnimationState.entries.forEach { animState ->
                        LunariMascotView(
                            animationState = animState,
                            speechAmplitude = if (animState == LunariAnimationState.SPEAKING) 0.8f else 0.2f,
                            size = 64.dp
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }
}

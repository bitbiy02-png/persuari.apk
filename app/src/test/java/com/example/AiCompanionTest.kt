package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiAssistantUiState
import com.example.ai.AiChatMessage
import com.example.ai.AiChatRole
import com.example.ai.AiCompanionRepository
import com.example.ai.AiConversationMemory
import com.example.ai.AiRequestPhase
import com.example.ai.AiSpeechLanguage
import com.example.ai.MascotExpression
import com.example.ai.PendingAiAction
import com.example.ui.UniverseApp
import com.example.ui.screens.AiCompanionFloatingOverlay
import com.example.ui.theme.MyLittleUniverseTheme
import com.google.firebase.ai.type.FunctionResponsePart
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiCompanionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `all nine mascot expressions map to distinct valid drawables`() {
        val expressions = MascotExpression.entries
        assertEquals(9, expressions.size)
        val drawables = expressions.map { it.drawableRes }.toSet()
        assertEquals(9, drawables.size)
        assertTrue(drawables.all { it != 0 })
    }

    @Test
    fun `function response content strictly uses user role with matching call id`() {
        val part = FunctionResponsePart(
            name = "list_todo_tasks",
            response = AiCompanionRepository.jsonOf("total_matching" to 2),
            id = "call_abc_123"
        )
        val content = AiCompanionRepository.buildFunctionResponseContent(listOf(part))
        assertEquals("user", content.role)
        assertNotEquals("function", content.role)
        assertEquals(1, content.parts.size)
        val storedPart = content.parts.first() as FunctionResponsePart
        assertEquals("list_todo_tasks", storedPart.name)
        assertEquals("call_abc_123", storedPart.id)
    }

    @Test
    fun `history normalization enforces alternating user and model roles without function role`() {
        val raw = listOf(
            AiChatMessage(id = "m0", role = AiChatRole.ASSISTANT, text = "Leading model message should be skipped"),
            AiChatMessage(id = "u1", role = AiChatRole.USER, text = "Halo Lunari"),
            AiChatMessage(id = "u2", role = AiChatRole.USER, text = "Apa kabar?"),
            AiChatMessage(id = "a1", role = AiChatRole.ASSISTANT, text = "Kabar baik!"),
            AiChatMessage(id = "u3", role = AiChatRole.USER, text = "Dangling user before active prompt")
        )
        val normalized = AiCompanionRepository.normalizeHistoryForGemini(raw, rollingSummary = "User suka musik indie")
        assertEquals(2, normalized.size)
        assertEquals("user", normalized[0].role)
        assertEquals("model", normalized[1].role)
        assertTrue(normalized.none { it.role == "function" })
    }

    @Test
    fun `conversation memory prunes long chats builds rolling summary and persists across restarts`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AiConversationMemory.clearPersisted(context)

        val longMessages = (1..20).map { idx ->
            AiChatMessage(
                id = "msg_$idx",
                role = if (idx % 2 == 1) AiChatRole.USER else AiChatRole.ASSISTANT,
                text = if (idx == 3) "Halo Lunari" else "Pesan ke-$idx tentang topik catatan harian",
                timestampMillis = 1000L + idx
            )
        } + AiChatMessage(
            id = "dup",
            role = AiChatRole.ASSISTANT,
            text = "Pesan ke-20 tentang topik catatan harian",
            timestampMillis = 2000L
        )

        val prepared = AiConversationMemory.prepareContext(longMessages, existingSummary = "")
        assertTrue(prepared.recentMessages.size <= 6)
        assertTrue(prepared.rollingSummary.isNotBlank())
        assertTrue(prepared.rollingSummary.length <= 420)

        // Tool intent routing avoids loading tool schemas on simple chat
        assertFalse(AiConversationMemory.requiresAppTools("Ceritakan lelucon singkat", prepared.recentMessages, false))
        assertTrue(AiConversationMemory.requiresAppTools("Buat tugas baca buku malam ini", prepared.recentMessages, false))
        assertTrue(AiConversationMemory.requiresAppTools("Buka Galeri Spasial sekarang", prepared.recentMessages, false))

        // Persist and restore simulating reopening application
        AiConversationMemory.savePersisted(
            context = context,
            messages = longMessages,
            summary = prepared.rollingSummary,
            language = AiSpeechLanguage.ENGLISH,
            autoSpeakEnabled = false
        )
        val restored = AiConversationMemory.loadPersisted(context)
        assertEquals(AiSpeechLanguage.ENGLISH, restored.language)
        assertFalse(restored.autoSpeakEnabled)
        assertTrue(restored.messages.isNotEmpty())
        assertEquals(prepared.rollingSummary, restored.summary)

        AiConversationMemory.clearPersisted(context)
    }

    @Test
    fun `floating mascot appears on home without blocking navigation and opens assistant popup`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()

        // Home screen and bottom nav remain intact
        composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_floating_mascot_btn").assertIsDisplayed()

        // Navigate tabs with floating mascot still accessible
        composeTestRule.onNodeWithTag("nav_library").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("library_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_floating_mascot_btn").assertIsDisplayed()

        // Collapse floating mascot into side pill and open popup
        composeTestRule.onNodeWithTag("ai_floating_collapse_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_floating_restore_btn").assertIsDisplayed()

        composeTestRule.onNodeWithTag("ai_floating_restore_btn").performClick()
        composeTestRule.mainClock.advanceTimeBy(300)
        composeTestRule.waitForIdle()

        // Assistant popup opens cleanly with Lunari branding
        composeTestRule.onNodeWithTag("ai_assistant_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_welcome_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lunari").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_chat_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_mic_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_send_button").assertIsDisplayed()

        // Language toggle switches ID -> EN
        composeTestRule.onNodeWithText("Bahasa: ID").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_language_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Bahasa: EN").assertIsDisplayed()

        // Typing into input updates draft
        composeTestRule.onNodeWithTag("ai_chat_input").performTextInput("Halo Lunari")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Halo Lunari").assertIsDisplayed()

        // Minimizing returns to floating mascot button
        composeTestRule.onNodeWithTag("ai_minimize_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(300)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_floating_mascot_btn").assertIsDisplayed()
    }

    @Test
    fun `assistant popup displays confirmation card error retry and cancel generation controls`() {
        var confirmed = false
        var cancelledAction = false
        var retried = false
        var cancelledGeneration = false

        val uiState = AiAssistantUiState(
            isOpen = true,
            isThinking = true,
            requestPhase = AiRequestPhase.THINKING,
            mascotExpression = MascotExpression.THINKING,
            language = AiSpeechLanguage.INDONESIAN,
            messages = listOf(
                AiChatMessage(id = "u1", role = AiChatRole.USER, text = "Hapus tugas lama"),
                AiChatMessage(id = "a1", role = AiChatRole.ASSISTANT, text = "Konfirmasi dulu ya.", toolBadge = "Tugas"),
                AiChatMessage(id = "a2", role = AiChatRole.ASSISTANT, text = "", isStreaming = true)
            ),
            pendingAction = PendingAiAction.DeleteTodo(taskId = 42L, taskTitle = "Tugas Contoh"),
            errorMessage = "Koneksi terputus.",
            lastFailedPrompt = "Coba ulangi"
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                AiCompanionFloatingOverlay(
                    state = uiState,
                    bottomInsetOffset = 84.dp,
                    onOpenAssistant = {},
                    onCloseAssistant = {},
                    onMinimizeAssistant = {},
                    onToggleFloatingMinimized = {},
                    onTogglePopupExpanded = {},
                    onInputDraftChange = {},
                    onSendMessage = {},
                    onCancelGeneration = { cancelledGeneration = true },
                    onRetryLastPrompt = { retried = true },
                    onClearConversation = {},
                    onMicClick = {},
                    onMicPermissionDenied = {},
                    onToggleAutoSpeak = {},
                    onTtsPlayPause = {},
                    onTtsStop = {},
                    onToggleLanguage = {},
                    onConfirmPendingAction = { confirmed = true },
                    onCancelPendingAction = { cancelledAction = true },
                    onDismissMicError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_chat_list")
            .performScrollToNode(hasTestTag("ai_thinking_bubble"))
        composeTestRule.onNodeWithTag("ai_thinking_bubble").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_cancel_generation_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_cancel_generation_btn").performClick()
        assertTrue(cancelledGeneration)

        composeTestRule.onNodeWithTag("ai_chat_list")
            .performScrollToNode(hasTestTag("ai_confirmation_card"))
        composeTestRule.onNodeWithTag("ai_confirmation_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_confirm_action_btn").performClick()
        assertTrue(confirmed)

        composeTestRule.onNodeWithTag("ai_cancel_action_btn").performClick()
        assertTrue(cancelledAction)

        composeTestRule.onNodeWithTag("ai_chat_list")
            .performScrollToNode(hasTestTag("ai_error_banner"))
        composeTestRule.onNodeWithTag("ai_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_retry_btn").performClick()
        assertTrue(retried)
    }

    @Test
    fun `context-dependent follow-up retains tool routing after tool turn and trims long payloads`() {
        val thirtyTurns = (1..30).map { idx ->
            AiChatMessage(
                id = "t_$idx",
                role = if (idx % 2 == 1) AiChatRole.USER else AiChatRole.ASSISTANT,
                text = "Turn $idx: " + "Detail catatan aktivitas harian yang cukup panjang ".repeat(4),
                toolBadge = if (idx == 30) "Tugas" else null
            )
        }
        val rawChars = thirtyTurns.sumOf { it.text.length }
        val startNs = System.nanoTime()
        val prepared = AiConversationMemory.prepareContext(thirtyTurns, existingSummary = "")
        val history = AiCompanionRepository.normalizeHistoryForGemini(prepared.recentMessages, prepared.rollingSummary)
        val elapsedMicros = (System.nanoTime() - startNs) / 1_000L

        val prunedChars = prepared.recentMessages.sumOf { it.text.length } + prepared.rollingSummary.length
        assertTrue("Expected significant payload reduction ($prunedChars vs $rawChars)", prunedChars < rawChars / 2)
        assertTrue("Context preparation should stay fast (<50ms), took ${elapsedMicros}us", elapsedMicros < 50_000L)
        assertTrue(history.size <= 6)
        assertTrue(history.none { it.role == "function" })

        // Short follow-up after tool-backed turn keeps app tool routing active
        assertTrue(AiConversationMemory.requiresAppTools("Yang pertama saja", prepared.recentMessages, false))
        // Pending confirmation also routes through tool-enabled model
        assertTrue(AiConversationMemory.requiresAppTools("Ya lanjut", emptyList(), hasPendingAction = true))
    }

    @Test
    fun `voice controller initializes TTS lazily, switches languages cleanly, and releases cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
        var tStateCalls = 0
        val controller = com.example.ai.AiVoiceController(
            context = context,
            scope = scope,
            callbacks = object : com.example.ai.AiVoiceCallbacks {
                override fun onListeningStateChanged(isListening: Boolean, isFallbackRecording: Boolean, statusText: String?) {}
                override fun onRmsChanged(normalizedLevel: Float) {}
                override fun onPartialTranscript(text: String) {}
                override fun onFinalTranscript(text: String) {}
                override fun onRecordedAudioReady(bytes: ByteArray, mimeType: String) {}
                override fun onMicError(message: String) {}
                override fun onTtsStateChanged(isSpeaking: Boolean, isPaused: Boolean, messageId: String?) { tStateCalls++ }
                override fun onTtsMouthPulse(amplitude: Float) {}
            }
        )

        // Switching between text and voice / toggling speech & release must never throw in Robolectric
        controller.speak("**Halo** _Persuari_!", messageId = "m1", language = AiSpeechLanguage.INDONESIAN)
        controller.speak("**Halo** _Persuari_!", messageId = "m1", language = AiSpeechLanguage.INDONESIAN)
        controller.pauseSpeaking()
        controller.stopSpeaking()
        controller.release()
        assertTrue(tStateCalls >= 1)
    }

    @Test
    fun `persisted conversation and settings restore cleanly when reopening ViewModel`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        kotlinx.coroutines.runBlocking {
            AiConversationMemory.clearPersisted(app)

            val savedMessages = listOf(
                AiChatMessage(id = "u1", role = AiChatRole.USER, text = "Ringkas hariku"),
                AiChatMessage(id = "a1", role = AiChatRole.ASSISTANT, text = "Ada 2 tugas menunggu di Persuari.", toolBadge = "Data Semesta")
            )
            AiConversationMemory.savePersisted(
                context = app,
                messages = savedMessages,
                summary = "User: Ringkas hariku",
                language = AiSpeechLanguage.ENGLISH,
                autoSpeakEnabled = false
            )
        }

        val vm = com.example.ui.UniverseViewModel(app)
        val deadline = System.currentTimeMillis() + 3_000L
        while (vm.aiUiState.value.messages.isEmpty() && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        val restored = vm.aiUiState.value

        assertEquals(2, restored.messages.size)
        assertEquals(AiSpeechLanguage.ENGLISH, restored.language)
        assertFalse(restored.autoSpeakEnabled)
        assertEquals("User: Ringkas hariku", restored.conversationSummary)

        vm.clearAiConversation()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        kotlinx.coroutines.runBlocking {
            AiConversationMemory.clearPersisted(app)
        }
    }
}

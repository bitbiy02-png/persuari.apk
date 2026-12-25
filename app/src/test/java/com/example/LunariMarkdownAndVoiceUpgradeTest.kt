package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiSpeechLanguage
import com.example.ai.LunariLiveCallRepository
import com.example.ai.LunariVoicePreset
import com.example.ai.LunariVoiceProfile
import com.example.ai.LunariVoiceSettings
import com.example.ai.LunariVoiceSettingsStore
import com.example.data.content.LiteraryQuotesLibrary
import com.example.data.iman.IslamicLearningAlgorithm
import com.example.data.iman.IslamicLearningCatalog
import com.example.ui.components.LunariMarkdownBlock
import com.example.ui.components.LunariMarkdownText
import com.example.ui.components.parseLunariInlineMarkdown
import com.example.ui.components.parseLunariMarkdownBlocks
import com.example.ui.describePersuariScreenForLunari
import com.example.ui.navigation.Routes
import com.example.ui.theme.MyLittleUniverseTheme
import com.google.firebase.ai.type.TextPart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
class LunariMarkdownAndVoiceUpgradeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `markdown parser eliminates raw asterisks and renders hadith callout plus bullet bold`() {
        val sample = """
            Maaf ya, ini versi yang sudah dirapikan:

            Hadis dari al-Hasan bin 'Ali radhiyallahu 'anhuma tersebut berbunyi: **"Tinggalkanlah apa yang meragukanmu menuju apa yang tidak meragukanmu."** (HR. At-Tirmidzi no. 2518; Arba'in an-Nawawi no. 11).

            ## Penjelasan Singkat
            * **Makna Inti:** Jika ragu apakah sesuatu itu halal atau haram, pilihlah yang jelas.
            * *Ketenangan:* Meninggalkan keraguan membawa kedamaian hati.
            1. Berhenti sejenak untuk memeriksa niat.
            > "Sesungguhnya perbuatan itu tergantung niatnya." (HR. Bukhari)
        """.trimIndent()

        val blocks = parseLunariMarkdownBlocks(sample, isStreaming = false)
        assertTrue(blocks.any { it is LunariMarkdownBlock.ReferenceCallout && !it.isBlockquote })
        assertTrue(blocks.any { it is LunariMarkdownBlock.ReferenceCallout && it.isBlockquote })
        assertTrue(blocks.any { it is LunariMarkdownBlock.Heading && it.level == 2 })
        assertEquals(2, blocks.count { it is LunariMarkdownBlock.BulletItem })
        assertEquals(1, blocks.count { it is LunariMarkdownBlock.NumberedItem })

        val quoteInline = parseLunariInlineMarkdown(
            """berbunyi: **"Tinggalkanlah apa yang meragukanmu."** (HR. At-Tirmidzi)""",
            isStreaming = false
        )
        assertFalse(quoteInline.text.contains('*'))
        assertTrue(quoteInline.spanStyles.any { it.item.fontWeight == FontWeight.Bold })

        val bulletInline = parseLunariInlineMarkdown("*Ketenangan:* tenang", isStreaming = false)
        assertFalse(bulletInline.text.contains('*'))
        assertTrue(bulletInline.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
    }

    @Test
    fun `streaming markdown hides unclosed trailing tokens cleanly`() {
        val partial = "Berikut poin penting: **sedang mengetik jawaban"
        val rendered = parseLunariInlineMarkdown(partial, isStreaming = true)
        assertFalse(rendered.text.contains("**"))
        assertTrue(rendered.text.contains("sedang mengetik jawaban"))
        assertTrue(rendered.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
    }

    @Test
    fun `markdown composable displays clean text and reference callout without asterisks`() {
        val message = """
            Hadis nabi: **"Tinggalkanlah yang meragukanmu."** (HR. At-Tirmidzi no. 2518).

            * **Makna Inti:** Utamakan ketenangan hati.
        """.trimIndent()

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LunariMarkdownText(
                    text = message,
                    isStreaming = false,
                    textColor = Color(0xFF16294C)
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lunari_markdown_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lunari_reference_callout").assertIsDisplayed()
        composeTestRule.onNodeWithText("Makna Inti: Utamakan ketenangan hati.").assertIsDisplayed()
    }

    @Test
    fun `achernar is default female voice across profile settings and live config with legacy migration`() {
        assertEquals("Achernar", LunariVoiceProfile.GEMINI_LIVE_VOICE_NAME)
        assertEquals(LunariVoicePreset.ACHERNAR, LunariVoiceSettings().preset)
        assertEquals(LunariVoicePreset.ACHERNAR, LunariVoicePreset.fromVoiceName(null))
        assertEquals(LunariVoicePreset.ACHERNAR, LunariVoicePreset.fromVoiceName("unknown-voice"))

        val directiveId = LunariVoiceSettings().buildSpeechStyleDirective(AiSpeechLanguage.INDONESIAN)
        assertTrue(directiveId.contains("female", ignoreCase = true))
        assertTrue(directiveId.contains("soft", ignoreCase = true))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("lunari_voice_settings", Context.MODE_PRIVATE)
        prefs.edit().clear().putString("voice_name", "Achird").commit()
        val migrated = LunariVoiceSettingsStore.load(context)
        assertEquals(LunariVoicePreset.ACHERNAR, migrated.preset)

        val repo = LunariLiveCallRepository()
        val sysText = repo.buildLiveSystemInstruction(
            contextSnippet = "",
            sharedPageContext = null,
            language = AiSpeechLanguage.INDONESIAN,
            voiceSettings = LunariVoiceSettings()
        ).parts.joinToString("\n") { (it as? TextPart)?.text.orEmpty() }
        assertTrue(sysText.contains("Achernar"))
        assertTrue(sysText.contains("perempuan", ignoreCase = true))
    }

    @Test
    fun `screen context mapper covers core Persuari routes`() {
        assertEquals("Kalender & Tugas", describePersuariScreenForLunari(Routes.PRODUCTIVITY))
        assertEquals("Explore • Ruang Iman", describePersuariScreenForLunari(Routes.EXPLORE))
        assertEquals("Dream Wall & Wishlist", describePersuariScreenForLunari(Routes.DREAM_WALL))
        assertEquals("Detail Jurnal", describePersuariScreenForLunari(Routes.JOURNAL_DETAIL))
        assertEquals("Browser Internal Persuari", describePersuariScreenForLunari(Routes.BROWSER))
    }

    @Test
    fun `marking Islamic topic read and advancing shuffle surfaces fresh unread topic first`() {
        val cal = Calendar.getInstance()
        val initial = IslamicLearningAlgorithm.rankTopics(
            allTopics = IslamicLearningCatalog.topics,
            readIds = emptySet(),
            calendar = cal,
            manualOffset = 0
        )
        val firstTopic = initial.first()
        val rotated = IslamicLearningAlgorithm.rankTopics(
            allTopics = IslamicLearningCatalog.topics,
            readIds = setOf(firstTopic.id),
            calendar = cal,
            manualOffset = 1
        )
        assertNotEquals(firstTopic.id, rotated.first().id)
    }

    @Test
    fun `literary quotes rotate to a different quote on each consecutive open offset`() {
        val cal = Calendar.getInstance()
        val q1 = LiteraryQuotesLibrary.pickQuote(calendar = cal, manualOffset = 0)
        val q2 = LiteraryQuotesLibrary.pickQuote(calendar = cal, manualOffset = 1)
        val q3 = LiteraryQuotesLibrary.pickQuote(calendar = cal, manualOffset = 2)
        assertNotEquals(q1.id, q2.id)
        assertNotEquals(q2.id, q3.id)
        assertNotEquals(q1.id, q3.id)
    }

    @Test
    fun `Lunari photo attachment persists in memory and attaches inlineData for multimodal Gemini history`() {
        kotlinx.coroutines.runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val imgFile = java.io.File(context.filesDir, "test_chat_photo_${System.nanoTime()}.jpg").apply {
                writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
            }

            val userMsg = com.example.ai.AiChatMessage(
                id = "m1",
                role = com.example.ai.AiChatRole.USER,
                text = "Apa maksud dari foto ini?",
                imagePath = imgFile.absolutePath
            )
            val assistantMsg = com.example.ai.AiChatMessage(
                id = "m2",
                role = com.example.ai.AiChatRole.ASSISTANT,
                text = "Ini adalah foto catatanmu."
            )

            com.example.ai.AiConversationMemory.savePersisted(
                context = context,
                messages = listOf(userMsg, assistantMsg),
                summary = "",
                language = AiSpeechLanguage.INDONESIAN,
                autoSpeakEnabled = false
            )
            val loaded = com.example.ai.AiConversationMemory.loadPersisted(context)
            assertEquals(2, loaded.messages.size)
            assertEquals(imgFile.absolutePath, loaded.messages[0].imagePath)

            val geminiHistory = com.example.ai.AiCompanionRepository.normalizeHistoryForGemini(loaded.messages)
            assertEquals(2, geminiHistory.size)
            assertTrue(geminiHistory[0].parts.any { it is com.google.firebase.ai.type.InlineDataPart })

            imgFile.delete()
            com.example.ai.AiConversationMemory.clearPersisted(context)
        }
    }

    @Test
    @org.robolectric.annotation.Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
    fun `Lunari chat panel renders photo attachment button, pending preview, and message photo bubble`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val imgFile = java.io.File(context.filesDir, "test_ui_photo_${System.nanoTime()}.jpg")
        val bmp = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        imgFile.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, it) }
        bmp.recycle()
        val state = com.example.ai.AiAssistantUiState(
            isOpen = true,
            pendingImagePath = imgFile.absolutePath,
            messages = listOf(
                com.example.ai.AiChatMessage(
                    id = "img_u1",
                    role = com.example.ai.AiChatRole.USER,
                    text = "Apa maksud foto ini?",
                    imagePath = imgFile.absolutePath
                )
            )
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                com.example.ui.screens.AiCompanionFloatingOverlay(
                    state = state,
                    bottomInsetOffset = androidx.compose.ui.unit.Dp(0f),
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
                    onDismissMicError = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_attach_photo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_pending_image_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_remove_pending_image_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_message_image_img_u1").assertIsDisplayed()

        imgFile.delete()
    }
}

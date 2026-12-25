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
import androidx.test.core.app.ApplicationProvider
import com.example.data.iman.*
import com.example.data.local.JournalEntryEntity
import com.example.ui.UniverseUiState
import com.example.ui.screens.iman.RuangImanExploreHost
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
class RuangImanExploreTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `QuranSurahCatalog contains exactly 114 surahs summing to 6236 verses`() {
        assertEquals(114, QuranSurahCatalog.surahs.size)
        assertEquals(6236, QuranSurahCatalog.surahs.sumOf { it.ayahCount })
    }

    @Test
    fun `streak increments once per day and requires 3 pages to recover after missed day`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        RuangImanStore.reset(context)

        // Day 1 complete
        val d1 = RuangImanStore.confirmPageRead(context, todayDateIso = "2026-05-01")
        assertEquals(1, d1.currentStreak)
        assertTrue(d1.isFlameActive)
        assertTrue(d1.todayCompleted)

        // Double completion on Day 1 MUST NOT double-count
        val d1Again = RuangImanStore.confirmPageRead(context, todayDateIso = "2026-05-01")
        assertEquals(1, d1Again.currentStreak)
        assertEquals(1, d1Again.missionHistory.size)

        // Day 2 consecutive complete -> streak = 2
        val d2 = RuangImanStore.confirmPageRead(context, todayDateIso = "2026-05-02")
        assertEquals(2, d2.currentStreak)
        assertEquals(2, d2.bestStreak)
        assertTrue(d2.isFlameActive)

        // Skip Day 3 -> on Day 4 flame turns off, recovery becomes available (never revives just by opening)
        val d4Open = RuangImanStore.load(context, todayDateIso = "2026-05-04")
        assertEquals(0, d4Open.currentStreak)
        assertFalse(d4Open.isFlameActive)
        assertTrue(d4Open.isRecoveryAvailable)
        assertEquals(2, d4Open.previousStreakBeforeBreak)

        // Recovery page 1 & 2 MUST NOT revive streak yet
        val rec1 = RuangImanStore.confirmPageRead(context, todayDateIso = "2026-05-04")
        assertEquals(0, rec1.currentStreak)
        assertFalse(rec1.isFlameActive)
        assertEquals(1, rec1.recoveryPagesCompleted)

        val rec2 = RuangImanStore.confirmPageRead(context, todayDateIso = "2026-05-04")
        assertEquals(0, rec2.currentStreak)
        assertFalse(rec2.isFlameActive)
        assertEquals(2, rec2.recoveryPagesCompleted)

        // Recovery page 3 restores previous streak (+1 for today's completed recovery day)
        val rec3 = RuangImanStore.confirmPageRead(context, todayDateIso = "2026-05-04")
        assertEquals(3, rec3.currentStreak)
        assertEquals(3, rec3.bestStreak)
        assertTrue(rec3.isFlameActive)
        assertFalse(rec3.isRecoveryAvailable)
        assertTrue(rec3.todayCompleted)
        assertEquals(1, rec3.recoveryHistory.size)
    }

    @Test
    fun `TanzilQuranRepository rejects partial or modified verse counts and preserves integrity`() {
        val partial = "1|1|بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"
        val res = TanzilQuranRepository.verifyAndParse(partial)
        assertTrue(res is QuranDatasetState.IntegrityError)

        val badOrder = "1|2|test"
        assertTrue(TanzilQuranRepository.verifyAndParse(badOrder) is QuranDatasetState.IntegrityError)

        // Verify valid full 6,236-verse synthetic format passes structural check untouched
        val sb = StringBuilder("# Tanzil Project\n")
        for (s in QuranSurahCatalog.surahs) {
            for (a in 1..s.ayahCount) {
                sb.append(s.number).append('|').append(a).append('|').append("V_${s.number}_$a").append('\n')
            }
        }
        val ok = TanzilQuranRepository.verifyAndParse(sb.toString())
        assertTrue(ok is QuranDatasetState.Ready)
        val ready = ok as QuranDatasetState.Ready
        assertEquals(6236, ready.totalVerses)
        assertEquals("V_1_1", ready.versesBySurah[1]?.first()?.text)
    }

    @Test
    fun `IslamicLearningCatalog covers all 6 required categories with verifiable references`() {
        val present = IslamicLearningCatalog.topics.map { it.category }.toSet()
        assertEquals(IslamicLearningCategory.entries.toSet(), present)
        assertTrue(IslamicLearningCatalog.topics.all { it.reference.isNotBlank() && it.content.isNotBlank() })
    }

    @Test
    fun `QuranSurahCatalog search finds surahs by number, latin name, meaning, and Arabic`() {
        assertEquals(36, QuranSurahCatalog.search("36").first().number)
        assertTrue(QuranSurahCatalog.search("kahf").any { it.number == 18 })
        assertTrue(QuranSurahCatalog.search("kelapangan").any { it.number == 94 })
        assertTrue(QuranSurahCatalog.search("يس").any { it.number == 36 })
    }

    @Test
    fun `IslamicLearningAlgorithm rotates topics with category diversity and unread priority`() {
        val morning = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 7) }
        val night = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 21) }
        val firstRun = IslamicLearningAlgorithm.rankTopics(calendar = morning, manualOffset = 0)
        val shuffled = IslamicLearningAlgorithm.rankTopics(calendar = morning, manualOffset = 3)
        val nightRun = IslamicLearningAlgorithm.rankTopics(calendar = night, manualOffset = 0)

        // All topics present, first items diverse across categories
        assertEquals(IslamicLearningCatalog.topics.size, firstRun.size)
        assertTrue(firstRun.take(4).map { it.category }.toSet().size >= 3)
        // Changes across manual refresh or time window
        assertTrue(firstRun.map { it.id } != shuffled.map { it.id } || firstRun.map { it.id } != nightRun.map { it.id })

        // Unread topics rank ahead when some are marked read
        val markedRead = setOf(firstRun.first().id)
        val afterRead = IslamicLearningAlgorithm.rankTopics(
            readIds = markedRead,
            calendar = morning,
            manualOffset = 0
        )
        assertFalse(afterRead.first().id in markedRead)
    }

    @Test
    fun `LiteraryQuotesLibrary provides authentic rotating quotes and Home includes Islamic study`() {
        val q1 = com.example.data.content.LiteraryQuotesLibrary.pickQuote(manualOffset = 0)
        val q2 = com.example.data.content.LiteraryQuotesLibrary.pickQuote(manualOffset = 1)
        assertTrue(q1.author.isNotBlank() && q1.text.isNotBlank())
        assertTrue(q1.id != q2.id)
        assertTrue(com.example.data.content.LiteraryQuotesLibrary.quotes.size >= 15)
        assertTrue(com.example.data.content.LiteraryQuotesLibrary.quotes.none { it.text.contains("semesta", ignoreCase = true) })

        val recs = com.example.ui.components.LunariAquariumDataProvider.dailyRecommendations(UniverseUiState())
        assertTrue(recs.any { it.kind == com.example.ui.components.LunariRecommendationKind.ISLAMIC_STUDY })
    }

    @Test
    fun `RuangImanExploreHost shows Create-inspired bento cards without Doa and navigates cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        RuangImanStore.reset(context)
        IslamicLearningAlgorithm.reset(context)
        var lunariOpenedWithPrompt: String? = "__unset__"
        var savedRefleksiTitle = ""
        var savedRefleksiBody = ""

        val existingRefleksi = JournalEntryEntity(
            id = 42L,
            title = "Belajar Sabar",
            body = "Hari ini mencoba lebih tenang.",
            dateMillis = System.currentTimeMillis(),
            tags = REFLEKSI_JOURNAL_TAG
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                RuangImanExploreHost(
                    state = UniverseUiState(journals = listOf(existingRefleksi)),
                    onOpenBrowser = {},
                    onOpenTanyaLunari = { lunariOpenedWithPrompt = it },
                    onSaveRefleksiJournal = { _, title, body, _, onSaved ->
                        savedRefleksiTitle = title
                        savedRefleksiBody = body
                        onSaved(99L)
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // All core cards visible, no Doa & Zikir
        val hubList = composeTestRule.onNodeWithTag("explore_ruang_iman_screen")
        composeTestRule.onNodeWithTag("explore_streak_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("explore_card_misi_iman").assertIsDisplayed()
        hubList.performScrollToNode(hasTestTag("explore_card_quran"))
        composeTestRule.onNodeWithTag("explore_card_quran").assertIsDisplayed()
        hubList.performScrollToNode(hasTestTag("explore_card_belajar_islam"))
        composeTestRule.onNodeWithTag("explore_card_belajar_islam").assertIsDisplayed()
        hubList.performScrollToNode(hasTestTag("explore_card_hadis"))
        composeTestRule.onNodeWithTag("explore_card_hadis").assertIsDisplayed()
        hubList.performScrollToNode(hasTestTag("explore_card_refleksi"))
        composeTestRule.onNodeWithTag("explore_card_refleksi").assertIsDisplayed()
        hubList.performScrollToNode(hasTestTag("explore_card_tanya_lunari"))
        composeTestRule.onNodeWithTag("explore_card_tanya_lunari").assertIsDisplayed()
        composeTestRule.onNodeWithText("Doa & Zikir", substring = true).assertDoesNotExist()

        // Tap Tanya Lunari -> triggers existing Lunari AI callback
        hubList.performScrollToNode(hasTestTag("explore_card_tanya_lunari"))
        composeTestRule.onNodeWithTag("explore_card_tanya_lunari").performClick()
        assertEquals(null, lunariOpenedWithPrompt)

        // Tap Belajar Islam -> opens 3D gallery stage
        hubList.performScrollToNode(hasTestTag("explore_card_belajar_islam"))
        composeTestRule.onNodeWithTag("explore_card_belajar_islam").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("belajar_islam_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("belajar_3d_pager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("iman_back_button").performClick()
        composeTestRule.waitForIdle()

        // Tap Refleksi -> shows existing entry and allows creating new entry
        composeTestRule.onNodeWithTag("explore_ruang_iman_screen")
            .performScrollToNode(hasTestTag("explore_card_refleksi"))
        composeTestRule.onNodeWithTag("explore_card_refleksi").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("refleksi_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Belajar Sabar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("refleksi_new_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("refleksi_title_input").performTextInput("Syukur Pagi")
        composeTestRule.onNodeWithTag("refleksi_body_input").performTextInput("Belajar satu halaman dengan tenang.")
        composeTestRule.onNodeWithTag("refleksi_save_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Syukur Pagi", savedRefleksiTitle)
        assertEquals("Belajar satu halaman dengan tenang.", savedRefleksiBody)
    }

    @Test
    fun `QuranSequentialPlanner schedules 20 verses per day from Al-Fatihah 1_1 to Khatam 6236`() {
        val day1 = QuranSequentialPlanner.planBatch(0)
        assertEquals(1, day1.dayNumber)
        assertEquals(312, day1.totalDays)
        assertEquals(20, day1.verseCount)
        assertEquals(2, day1.segments.size)
        assertEquals(1, day1.segments[0].surah.number)
        assertEquals(1, day1.segments[0].startAyah)
        assertEquals(7, day1.segments[0].endAyah)
        assertEquals(2, day1.segments[1].surah.number)
        assertEquals(1, day1.segments[1].startAyah)
        assertEquals(13, day1.segments[1].endAyah)
        assertFalse(day1.isFinalKhatamBatch)

        var cursor = 0
        var totalScheduled = 0
        var days = 0
        var lastEndSurah = 0
        var lastEndAyah = 0
        while (cursor < QuranSurahCatalog.TOTAL_VERSES) {
            val plan = QuranSequentialPlanner.planBatch(cursor)
            assertEquals(days + 1, plan.dayNumber)
            assertEquals(cursor, plan.startOffset)
            assertTrue(plan.verseCount in 1..DAILY_AYAT_TARGET)
            totalScheduled += plan.verseCount
            cursor = plan.endOffsetExclusive
            days++
            val lastSeg = plan.segments.last()
            lastEndSurah = lastSeg.surah.number
            lastEndAyah = lastSeg.endAyah
            if (cursor < QuranSurahCatalog.TOTAL_VERSES) {
                assertFalse(plan.isFinalKhatamBatch)
            } else {
                assertTrue(plan.isFinalKhatamBatch)
            }
        }
        assertEquals(312, days)
        assertEquals(6236, totalScheduled)
        assertEquals(114, lastEndSurah)
        assertEquals(6, lastEndAyah)

        val afterKhatam = QuranSequentialPlanner.planBatch(QuranSurahCatalog.TOTAL_VERSES)
        assertTrue(afterKhatam.isAlreadyKhatam)
        assertEquals(0, afterKhatam.verseCount)
        assertEquals(100, afterKhatam.progressPercent)
    }

    @Test
    fun `confirmPageRead advances 20 verses sequentially, bonus batch preserves streak, and Khatam resets cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        RuangImanStore.reset(context)

        // Day 1: completes first 20 verses (Al-Fatihah 1..7 + Al-Baqarah 1..13), next cursor at 2:14
        val d1 = RuangImanStore.confirmPageRead(context, todayDateIso = "2026-06-01")
        assertEquals(1, d1.currentStreak)
        assertEquals(20, d1.sequentialVersesRead)
        assertEquals(2, d1.lastSurahRead)
        assertEquals(14, d1.lastAyahRead)

        // Bonus 20-ayat batch on same day advances Khatam offset to 40 without incrementing daily streak
        val bonus = RuangImanStore.confirmBonusBatchRead(context, todayDateIso = "2026-06-01")
        assertEquals(1, bonus.currentStreak)
        assertEquals(40, bonus.sequentialVersesRead)
        assertEquals(2, bonus.lastSurahRead)
        assertEquals(34, bonus.lastAyahRead)

        // Simulate final 16 verses remaining before Khatam
        RuangImanStore.save(
            context,
            bonus.copy(sequentialVersesRead = QuranSurahCatalog.TOTAL_VERSES - 16)
        )
        val khatamDay = RuangImanStore.confirmPageRead(context, todayDateIso = "2026-06-02")
        assertEquals(2, khatamDay.currentStreak)
        assertEquals(QuranSurahCatalog.TOTAL_VERSES, khatamDay.sequentialVersesRead)
        assertTrue(khatamDay.isKhatamReached)
        assertEquals(1, khatamDay.khatamCount)
        assertEquals(0, khatamDay.remainingDaysToKhatam)

        // Starting a new Khatam cycle resets cursor to 1:1 while keeping streak and khatamCount
        val restarted = RuangImanStore.startNewKhatamCycle(context, todayDateIso = "2026-06-02")
        assertEquals(0, restarted.sequentialVersesRead)
        assertEquals(1, restarted.lastSurahRead)
        assertEquals(1, restarted.lastAyahRead)
        assertEquals(1, restarted.khatamCount)
        assertEquals(2, restarted.currentStreak)
    }
}

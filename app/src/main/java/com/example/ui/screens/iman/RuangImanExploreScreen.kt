package com.example.ui.screens.iman

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.iman.IslamicLearningAlgorithm
import com.example.data.iman.IslamicLearningCatalog
import com.example.data.iman.IslamicLearningCategory
import com.example.data.iman.QuranSurahCatalog
import com.example.data.iman.REFLEKSI_JOURNAL_TAG
import com.example.data.iman.RuangImanStore
import com.example.data.iman.RuangImanStreakState
import com.example.ui.UniverseUiState
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.PlayfairDisplayFamily

enum class RuangImanRoute {
    HUB,
    MISI_IMAN,
    STREAK_HISTORY,
    QURAN,
    BELAJAR_ISLAM,
    REFLEKSI
}

private enum class RuangImanHubFilter(val label: String) {
    ALL("Semua"),
    QURAN("Al-Qur'an"),
    BELAJAR("Belajar 3D"),
    REFLEKSI("Refleksi")
}

/**
 * Shared serene pastel palette for Ruang Iman that harmonizes with Persuari light/dark themes.
 */
internal data class ImanPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val ivoryCard: Color,
    val blueCard: Color,
    val lavenderCard: Color,
    val cardBorder: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val accentBlue: Color,
    val accentLavender: Color,
    val flameActive: Color,
    val flameInactive: Color,
    val pathStroke: Color
)

@Composable
internal fun rememberImanPalette(): ImanPalette {
    val uColors = LocalUniverseColors.current
    return remember(uColors.isDark, uColors.bg, uColors.cardSurfaceSolid, uColors.inkPrimary, uColors.primary) {
        if (uColors.isDark) {
            ImanPalette(
                bgTop = Color(0xFF152033),
                bgBottom = Color(0xFF1C2338),
                ivoryCard = Color(0xFF262D3B).copy(alpha = 0.94f),
                blueCard = Color(0xFF1F2F47).copy(alpha = 0.94f),
                lavenderCard = Color(0xFF2A2942).copy(alpha = 0.94f),
                cardBorder = Color(0xFFB5CCF0).copy(alpha = 0.16f),
                inkPrimary = Color(0xFFF1F5FD),
                inkSecondary = Color(0xFFB5C2D9),
                accentBlue = Color(0xFF8AB4F8),
                accentLavender = Color(0xFFB8B2F0),
                flameActive = Color(0xFFF6A868),
                flameInactive = Color(0xFF7D8AA1),
                pathStroke = Color(0xFFA9C3EB).copy(alpha = 0.24f)
            )
        } else {
            ImanPalette(
                bgTop = Color(0xFFDAE9FA),
                bgBottom = Color(0xFFECEAF8),
                ivoryCard = Color(0xFFFDFBF6).copy(alpha = 0.96f),
                blueCard = Color(0xFFEDF4FD).copy(alpha = 0.96f),
                lavenderCard = Color(0xFFF2EFFB).copy(alpha = 0.96f),
                cardBorder = Color(0xFFCFDDF2).copy(alpha = 0.72f),
                inkPrimary = Color(0xFF22304A),
                inkSecondary = Color(0xFF566785),
                accentBlue = Color(0xFF4F78B8),
                accentLavender = Color(0xFF716AB0),
                flameActive = Color(0xFFE58C45),
                flameInactive = Color(0xFF9AA5B8),
                pathStroke = Color(0xFF9DB9E2).copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
fun RuangImanExploreHost(
    state: UniverseUiState,
    onOpenBrowser: (String) -> Unit,
    onOpenTanyaLunari: (String?) -> Unit,
    onSaveRefleksiJournal: (
        id: Long,
        title: String,
        body: String,
        dateMillis: Long,
        onSaved: (Long) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier,
    initialTopicIdForGallery: String? = null
) {
    val context = LocalContext.current
    var currentRoute by rememberSaveable {
        mutableStateOf(
            if (!initialTopicIdForGallery.isNullOrBlank()) RuangImanRoute.BELAJAR_ISLAM
            else RuangImanRoute.HUB
        )
    }
    var pendingGalleryCategory by remember { mutableStateOf<IslamicLearningCategory?>(null) }
    var pendingGalleryTopicId by remember(initialTopicIdForGallery) { mutableStateOf(initialTopicIdForGallery) }
    var pendingQuranSurah by remember { mutableStateOf<Int?>(null) }
    var pendingQuranMissionMode by remember { mutableStateOf(false) }
    var streakState by remember { mutableStateOf(RuangImanStore.load(context)) }
    val palette = rememberImanPalette()

    val refreshStreak: () -> Unit = {
        streakState = RuangImanStore.load(context)
    }

    val refleksiJournals = remember(state.journals) {
        state.journals
            .filter { it.deletedAt == 0L && it.tags.contains(REFLEKSI_JOURNAL_TAG, ignoreCase = true) }
            .sortedByDescending { it.updatedAt }
    }

    BackHandler(enabled = currentRoute != RuangImanRoute.HUB) {
        currentRoute = RuangImanRoute.HUB
        pendingGalleryCategory = null
        pendingGalleryTopicId = null
        pendingQuranSurah = null
        pendingQuranMissionMode = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)))
    ) {
        Crossfade(targetState = currentRoute, label = "ruang_iman_route") { route ->
            when (route) {
                RuangImanRoute.HUB -> {
                    RuangImanHubScreen(
                        streakState = streakState,
                        refleksiCount = refleksiJournals.size,
                        palette = palette,
                        onOpenStreakHistory = {
                            refreshStreak()
                            currentRoute = RuangImanRoute.STREAK_HISTORY
                        },
                        onOpenMisiIman = {
                            refreshStreak()
                            currentRoute = RuangImanRoute.MISI_IMAN
                        },
                        onOpenQuran = { surahNum ->
                            refreshStreak()
                            pendingQuranMissionMode = false
                            pendingQuranSurah = surahNum
                            currentRoute = RuangImanRoute.QURAN
                        },
                        onOpenDailyMissionReader = {
                            refreshStreak()
                            pendingQuranMissionMode = true
                            pendingQuranSurah = streakState.currentBatchPlan.startSurahNumber
                            currentRoute = RuangImanRoute.QURAN
                        },
                        onOpenBelajarIslam = { cat, topicId ->
                            pendingGalleryCategory = cat
                            pendingGalleryTopicId = topicId
                            currentRoute = RuangImanRoute.BELAJAR_ISLAM
                        },
                        onOpenRefleksi = { currentRoute = RuangImanRoute.REFLEKSI },
                        onOpenTanyaLunari = { onOpenTanyaLunari(null) }
                    )
                }

                RuangImanRoute.MISI_IMAN -> {
                    MisiImanDetailScreen(
                        streakState = streakState,
                        palette = palette,
                        onBack = { currentRoute = RuangImanRoute.HUB },
                        onOpenQuranMission = {
                            pendingQuranMissionMode = true
                            pendingQuranSurah = streakState.currentBatchPlan.startSurahNumber
                            currentRoute = RuangImanRoute.QURAN
                        },
                        onOpenStreakHistory = { currentRoute = RuangImanRoute.STREAK_HISTORY },
                        onConfirmDailyBatch = {
                            streakState = RuangImanStore.confirmDailyMission(context)
                        },
                        onConfirmBonusBatch = {
                            streakState = RuangImanStore.confirmBonusBatchRead(context)
                        },
                        onStartNewKhatam = {
                            streakState = RuangImanStore.startNewKhatamCycle(context)
                        }
                    )
                }

                RuangImanRoute.STREAK_HISTORY -> {
                    StreakHistoryScreen(
                        streakState = streakState,
                        palette = palette,
                        onBack = { currentRoute = RuangImanRoute.HUB },
                        onOpenMisiIman = { currentRoute = RuangImanRoute.MISI_IMAN }
                    )
                }

                RuangImanRoute.QURAN -> {
                    QuranReaderScreen(
                        streakState = streakState,
                        palette = palette,
                        onBack = {
                            refreshStreak()
                            pendingQuranSurah = null
                            pendingQuranMissionMode = false
                            currentRoute = RuangImanRoute.HUB
                        },
                        onOpenBrowser = onOpenBrowser,
                        onBookmarkChanged = { surah, ayah ->
                            streakState = RuangImanStore.updateBookmark(context, surah, ayah)
                        },
                        onConfirmDailyBatch = {
                            streakState = RuangImanStore.confirmDailyMission(context)
                        },
                        onConfirmBonusBatch = {
                            streakState = RuangImanStore.confirmBonusBatchRead(context)
                        },
                        onStartNewKhatam = {
                            streakState = RuangImanStore.startNewKhatamCycle(context)
                        },
                        initialSurahNumber = pendingQuranSurah,
                        startInDailyMissionMode = pendingQuranMissionMode
                    )
                }

                RuangImanRoute.BELAJAR_ISLAM -> {
                    BelajarIslamScreen(
                        palette = palette,
                        onBack = {
                            pendingGalleryCategory = null
                            pendingGalleryTopicId = null
                            currentRoute = RuangImanRoute.HUB
                        },
                        onAskLunariAboutTopic = { topicTitle, topicRef ->
                            onOpenTanyaLunari(
                                "Bantu saya memahami materi \"$topicTitle\" (rujukan: $topicRef) dengan bahasa sederhana dan sertakan sumber jika mengutip. Jika ada perbedaan pendapat ulama, jelaskan dengan tenang."
                            )
                        },
                        initialCategory = pendingGalleryCategory,
                        initialTopicId = pendingGalleryTopicId,
                        onOpenQuranSurah = { surahNum ->
                            pendingQuranSurah = surahNum
                            currentRoute = RuangImanRoute.QURAN
                        }
                    )
                }

                RuangImanRoute.REFLEKSI -> {
                    RefleksiJurnalScreen(
                        refleksiEntries = refleksiJournals,
                        palette = palette,
                        onBack = { currentRoute = RuangImanRoute.HUB },
                        onSaveEntry = { id, title, body, dateMillis, onSaved ->
                            onSaveRefleksiJournal(id, title, body, dateMillis, onSaved)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Create-inspired Bento Explore Hub for Ruang Iman:
 * - Prominent Hero Card highlighting Misi Iman (1 halaman saja per hari)
 * - Horizontal butter-yellow capsule filter chips
 * - Asymmetric 2-column pastel masonry bento collage
 * - Quick searchable 114-surah picker directly from the Al-Qur'an card
 * - Adaptive rotating preview from IslamicLearningAlgorithm (Hadis, Al-Qur'an, Akidah, Fikih, ...)
 */
@Composable
private fun RuangImanHubScreen(
    streakState: RuangImanStreakState,
    refleksiCount: Int,
    palette: ImanPalette,
    onOpenStreakHistory: () -> Unit,
    onOpenMisiIman: () -> Unit,
    onOpenQuran: (Int?) -> Unit,
    onOpenDailyMissionReader: () -> Unit,
    onOpenBelajarIslam: (IslamicLearningCategory?, String?) -> Unit,
    onOpenRefleksi: () -> Unit,
    onOpenTanyaLunari: () -> Unit
) {
    val context = LocalContext.current
    val uColors = LocalUniverseColors.current
    val isDark = uColors.isDark

    var selectedFilter by rememberSaveable { mutableStateOf(RuangImanHubFilter.ALL) }
    var showQuickSurahSearch by remember { mutableStateOf(false) }
    var surahQuery by remember { mutableStateOf("") }
    var rotationSeed by remember { mutableIntStateOf(IslamicLearningAlgorithm.shuffleOffset(context)) }
    val readIds = remember(streakState.todayCompleted, rotationSeed) {
        IslamicLearningAlgorithm.readTopicIds(context)
    }

    val rotatingTopics = remember(readIds, rotationSeed) {
        IslamicLearningAlgorithm.rankTopics(
            allTopics = IslamicLearningCatalog.topics,
            readIds = readIds,
            manualOffset = rotationSeed
        )
    }
    val featuredLesson = rotatingTopics.firstOrNull()
    val featuredHadis = remember(readIds, rotationSeed) {
        IslamicLearningAlgorithm.rankTopics(
            allTopics = IslamicLearningCatalog.topics,
            readIds = readIds,
            manualOffset = rotationSeed,
            categoryFilter = IslamicLearningCategory.HADIS
        ).firstOrNull()
    }
    val timeWindow = remember { IslamicLearningAlgorithm.currentTimeWindow() }
    val quranSurah = QuranSurahCatalog.byNumber(streakState.lastSurahRead)

    if (showQuickSurahSearch) {
        val matches = remember(surahQuery) { QuranSurahCatalog.search(surahQuery) }
        AlertDialog(
            onDismissRequest = { showQuickSurahSearch = false },
            containerColor = palette.ivoryCard,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Cari Surah Al-Qur'an (114)",
                        color = palette.inkPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = surahQuery,
                        onValueChange = { surahQuery = it },
                        placeholder = { Text("Ketik nama, arti, atau nomor...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("explore_surah_search_input")
                    )
                }
            },
            text = {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(matches, key = { it.number }) { meta ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showQuickSurahSearch = false
                                    onOpenQuran(meta.number)
                                }
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${meta.number}. ${meta.latinName}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "${meta.indonesianMeaning} • ${meta.revelationType} • ${meta.ayahCount} ayat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                            Text(
                                text = meta.arabicName,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.accentBlue
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQuickSurahSearch = false }) {
                    Text("Tutup", color = palette.accentBlue)
                }
            }
        )
    }

    val showQuranCol = selectedFilter == RuangImanHubFilter.ALL || selectedFilter == RuangImanHubFilter.QURAN
    val showBelajarCol = selectedFilter == RuangImanHubFilter.ALL || selectedFilter == RuangImanHubFilter.BELAJAR
    val showRefleksiCol = selectedFilter == RuangImanHubFilter.ALL || selectedFilter == RuangImanHubFilter.REFLEKSI

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .widthIn(max = 720.dp)
            .testTag("explore_ruang_iman_screen"),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header echoing CreateScreen: clean emblem + bold heading + clickable flame streak pill
        item(key = "iman_top_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Mosque,
                                contentDescription = "Ruang Iman",
                                tint = palette.accentBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = "RUANG IMAN",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = palette.accentBlue
                    )
                }

                // Clickable Flame Streak Pill
                Surface(
                    onClick = onOpenStreakHistory,
                    shape = CircleShape,
                    color = palette.ivoryCard,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("explore_streak_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (streakState.isFlameActive) {
                                Icons.Rounded.LocalFireDepartment
                            } else {
                                Icons.Outlined.LocalFireDepartment
                            },
                            contentDescription = "Riwayat streak",
                            tint = if (streakState.isFlameActive) palette.flameActive else palette.flameInactive,
                            modifier = Modifier.size(19.dp)
                        )
                        Column {
                            Text(
                                text = if (streakState.isRecoveryAvailable) "Padam" else "${streakState.currentStreak} hari",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp
                                ),
                                color = palette.inkPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = if (streakState.isRecoveryAvailable) "Pulihkan" else "Streak",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = palette.inkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Bold heading echoing CreateScreen ("Ruang Kreasi")
        item(key = "iman_heading") {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Ruang Iman",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 34.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.8).sp
                    ),
                    color = palette.inkPrimary
                )
                Text(
                    text = "Ruang kecil untuk belajar dan memperbaiki diri • ${timeWindow.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }
        }

        // Horizontal capsule filter chips with butter-yellow active state matching CreateScreen
        item(key = "iman_filter_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(RuangImanHubFilter.entries, key = { it.name }) { filter ->
                    val selected = filter == selectedFilter
                    Surface(
                        onClick = { selectedFilter = filter },
                        shape = CircleShape,
                        color = when {
                            selected -> Color(0xFFFFF176)
                            isDark -> Color.White.copy(alpha = 0.14f)
                            else -> Color.White.copy(alpha = 0.62f)
                        },
                        border = if (selected) null else BorderStroke(0.9.dp, palette.cardBorder),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("explore_filter_${filter.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) Color(0xFF1A2530) else palette.inkPrimary
                            )
                        }
                    }
                }
            }
        }

        // PROMINENT HERO CARD: Misi Iman (20 Ayat Berurutan Menuju Khatam)
        item(key = "iman_hero_misi") {
            val batchPlan = streakState.currentBatchPlan
            val khatamPct = (streakState.khatamProgressFraction * 100f).toInt().coerceIn(0, 100)
            val shape = RoundedCornerShape(28.dp)
            val heroBrush = if (isDark) {
                Brush.linearGradient(listOf(Color(0xFF332D26), Color(0xFF233247)))
            } else {
                Brush.linearGradient(listOf(Color(0xFFFFF7E3), Color(0xFFECF3FD)))
            }
            Surface(
                onClick = onOpenMisiIman,
                shape = shape,
                color = Color.Transparent,
                border = BorderStroke(
                    1.2.dp,
                    if (streakState.isFlameActive) palette.flameActive.copy(alpha = 0.55f) else palette.cardBorder
                ),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("explore_card_misi_iman")
            ) {
                Column(
                    modifier = Modifier
                        .background(heroBrush)
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(17.dp))
                                    .background(
                                        (if (streakState.isFlameActive) palette.flameActive else palette.flameInactive)
                                            .copy(alpha = 0.16f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Misi Iman",
                                    tint = if (streakState.isFlameActive) palette.flameActive else palette.flameInactive,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Misi Iman",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontFamily = PlayfairDisplayFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 22.sp
                                        ),
                                        color = palette.inkPrimary
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (streakState.todayCompleted || streakState.isKhatamReached) {
                                            Color(0xFF4F8776)
                                        } else {
                                            palette.flameActive.copy(alpha = 0.18f)
                                        }
                                    ) {
                                        Text(
                                            text = when {
                                                streakState.isKhatamReached -> "Khatam"
                                                streakState.todayCompleted -> "Selesai"
                                                streakState.isRecoveryAvailable -> "Pemulihan"
                                                else -> "${batchPlan.verseCount} Ayat"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (streakState.todayCompleted || streakState.isKhatamReached) Color.White else palette.flameActive,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = when {
                                        streakState.isKhatamReached ->
                                            "Alhamdulillah, seluruh 6.236 ayat tuntas (${streakState.khatamCount}x Khatam)."
                                        streakState.isRecoveryAvailable ->
                                            "Baca ${streakState.recoveryTargetPages} sesi 20 ayat (${streakState.recoveryPagesCompleted}/${streakState.recoveryTargetPages}) untuk pulihkan streak."
                                        streakState.todayCompleted ->
                                            "${streakState.todayAyatRead} ayat hari ini selesai. Lanjut: ${batchPlan.rangeLabel}."
                                        else ->
                                            "Hari ${batchPlan.dayNumber}/${batchPlan.totalDays}: ${batchPlan.rangeLabel}"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp
                                    ),
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { streakState.khatamProgressFraction },
                            color = palette.accentBlue,
                            trackColor = palette.cardBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Progres Khatam: ${streakState.sequentialVersesRead}/${QuranSurahCatalog.TOTAL_VERSES} ayat ($khatamPct%)",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = palette.inkSecondary
                            )
                            Text(
                                text = if (streakState.isKhatamReached) "Tuntas" else "Sisa ${streakState.remainingDaysToKhatam} hari",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp),
                                color = palette.accentBlue
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenDailyMissionReader,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accentBlue,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.25f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (streakState.isKhatamReached) "Buka Mushaf" else "Baca ${batchPlan.verseCount} Ayat",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenMisiIman,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, palette.cardBorder),
                            modifier = Modifier
                                .weight(0.95f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Detail Misi", color = palette.inkPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        // Asymmetric 2-Column Pastel Masonry Bento Collage (echoing CreateScreen!)
        item(key = "iman_bento_grid") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                // LEFT COLUMN: Al-Qur'an (with instant surah search) + Hadis Pilihan
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showQuranCol) {
                        ImanBentoQuranCard(
                            currentSurah = quranSurah.latinName,
                            currentSurahNo = quranSurah.number,
                            lastAyah = streakState.lastAyahRead,
                            isDark = isDark,
                            onOpenReader = { onOpenQuran(streakState.lastSurahRead) },
                            onOpenSearch = { showQuickSurahSearch = true }
                        )
                    }
                    if (showBelajarCol) {
                        ImanBentoHadisCard(
                            title = featuredHadis?.title ?: "Setiap Amal Bergantung pada Niat",
                            badge = featuredHadis?.badgeHint?.ifBlank { "Hadis" } ?: "Hadis",
                            isDark = isDark,
                            onClick = { onOpenBelajarIslam(IslamicLearningCategory.HADIS, featuredHadis?.id) }
                        )
                    }
                }

                // RIGHT COLUMN: Belajar Islam 3D (dynamic algorithm pick) + Refleksi + Tanya Lunari
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showBelajarCol) {
                        ImanBentoGallery3DCard(
                            topicTitle = featuredLesson?.title ?: "Jelajahi Galeri Islam",
                            categoryLabel = featuredLesson?.category?.label ?: "Rekomendasi",
                            isDark = isDark,
                            onOpenGallery = { onOpenBelajarIslam(null, null) },
                            onShuffle = {
                                rotationSeed = IslamicLearningAlgorithm.advanceShuffle(context)
                            }
                        )
                    }
                    if (showRefleksiCol) {
                        ImanBentoRefleksiCard(
                            entryCount = refleksiCount,
                            isDark = isDark,
                            onClick = onOpenRefleksi
                        )
                    }
                    ImanBentoTanyaLunariCard(
                        isDark = isDark,
                        onClick = onOpenTanyaLunari
                    )
                }
            }
        }

        // Frosted Category Shortcuts echoing CreateScreen's "Studio & Pintasan"
        item(key = "iman_shortcuts_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ruang Belajar 3D",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = palette.inkPrimary
                )
                Text(
                    text = "${IslamicLearningCatalog.topics.size} materi",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary
                )
            }
        }

        val quickCategories = listOf(
            Triple(IslamicLearningCategory.AKIDAH, "Fondasi iman & tauhid harian", Color(0xFF4B7BB6)),
            Triple(IslamicLearningCategory.FIKIH, "Bersuci, salat & ragam mazhab", Color(0xFF3F8776)),
            Triple(IslamicLearningCategory.AKHLAK, "Adab, sabar, jujur & syukur", Color(0xFF8C5B8B)),
            Triple(IslamicLearningCategory.KISAH_NABI, "Teladan para nabi dalam Al-Qur'an", Color(0xFF9C7244)),
            Triple(IslamicLearningCategory.SEJARAH_ISLAM, "Hijrah & tradisi keilmuan Islam", Color(0xFF566B9C))
        )

        items(quickCategories, key = { it.first.name }) { (cat, subtitle, tint) ->
            ImanFrostedShortcutRow(
                title = cat.label,
                subtitle = subtitle,
                icon = Icons.Outlined.AutoStories,
                tintColor = tint,
                isDark = isDark,
                onClick = { onOpenBelajarIslam(cat, null) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun ImanBentoQuranCard(
    currentSurah: String,
    currentSurahNo: Int,
    lastAyah: Int,
    isDark: Boolean,
    onOpenReader: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF234263), Color(0xFF1A314A)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFD5ECFD), Color(0xFFECF6FF)))
    }
    val ink = if (isDark) Color(0xFFEAF5FF) else Color(0xFF1C4669)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, Color.White.copy(alpha = if (isDark) 0.22f else 0.78f), shape)
            .clickable(onClick = onOpenReader)
            .padding(14.dp)
            .testTag("explore_card_quran"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color.White.copy(alpha = if (isDark) 0.14f else 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = "Al-Qur'an",
                    tint = ink,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = "114 SURAH",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.6.sp
                ),
                color = ink.copy(alpha = 0.78f)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "Al-Qur'an",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = ink
            )
            Text(
                text = "Terakhir: $currentSurahNo. $currentSurah • Ayat $lastAyah",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = ink.copy(alpha = 0.80f),
                maxLines = 2
            )
        }

        // Direct interactive search bar button inside the card
        Surface(
            onClick = onOpenSearch,
            shape = CircleShape,
            color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.84f),
            border = BorderStroke(0.8.dp, ink.copy(alpha = 0.16f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("explore_quran_search_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = "Cari surah",
                    tint = ink.copy(alpha = 0.8f),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Cari surah...",
                    style = MaterialTheme.typography.labelMedium,
                    color = ink.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ImanBentoHadisCard(
    title: String,
    badge: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF285247), Color(0xFF1E3E36)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFB7E3D5), Color(0xFFD5F0E7)))
    }
    val ink = if (isDark) Color(0xFFE9FBF5) else Color(0xFF143A31)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 148.dp)
            .clip(shape)
            .background(bgBrush)
            .border(0.9.dp, Color.White.copy(alpha = if (isDark) 0.2f else 0.6f), shape)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("explore_card_hadis"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = if (isDark) 0.14f else 0.56f)
        ) {
            Text(
                text = badge.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.6.sp
                ),
                color = ink,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Hadis Pilihan",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = ink
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                color = ink.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ImanBentoGallery3DCard(
    topicTitle: String,
    categoryLabel: String,
    isDark: Boolean,
    onOpenGallery: () -> Unit,
    onShuffle: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF423661), Color(0xFF312848)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFDDD2F7), Color(0xFFEBE4FA)))
    }
    val ink = if (isDark) Color(0xFFF3ECFF) else Color(0xFF3A2D66)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 166.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, Color.White.copy(alpha = if (isDark) 0.22f else 0.72f), shape)
            .clickable(onClick = onOpenGallery)
            .padding(14.dp)
            .testTag("explore_card_belajar_islam"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = if (isDark) 0.16f else 0.65f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Outlined.ViewInAr,
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Galeri 3D",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = ink
                    )
                }
            }
            IconButton(
                onClick = onShuffle,
                modifier = Modifier.testTag("explore_belajar_shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Ganti rekomendasi",
                    tint = ink,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Belajar Islam",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                ),
                color = ink
            )
            Text(
                text = "$categoryLabel • $topicTitle",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp, fontSize = 11.5.sp),
                color = ink.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ImanBentoRefleksiCard(
    entryCount: Int,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF424E2D), Color(0xFF333D23)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFAF3DC), Color(0xFFF3EAD0)))
    }
    val ink = if (isDark) Color(0xFFEAF4CF) else Color(0xFF5A502E)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 118.dp)
            .clip(shape)
            .background(bgBrush)
            .border(0.9.dp, Color.White.copy(alpha = if (isDark) 0.2f else 0.7f), shape)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("explore_card_refleksi"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = Icons.Outlined.EditNote,
            contentDescription = "Refleksi",
            tint = ink,
            modifier = Modifier.size(24.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Refleksi",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = ink
            )
            Text(
                text = if (entryCount > 0) "$entryCount catatan" else "Mulai menulis",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = ink.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun ImanBentoTanyaLunariCard(
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val bgBrush = if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xFF3A447B), Color(0xFF474E8A)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFB7C6F8), Color(0xFFC5C7F9)))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 74.dp)
            .clip(shape)
            .background(bgBrush)
            .border(0.9.dp, Color.White.copy(alpha = if (isDark) 0.22f else 0.65f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("explore_card_tanya_lunari"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.24f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.ChatBubbleOutline,
                contentDescription = "Tanya Lunari",
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Tanya Lunari",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = "Diskusi tenang",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ImanFrostedShortcutRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tintColor: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (isDark) Color(0xFF172436).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.68f),
        border = BorderStroke(0.9.dp, Color.White.copy(alpha = if (isDark) 0.16f else 0.78f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(tintColor.copy(alpha = if (isDark) 0.28f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isDark) Color.White else tintColor,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isDark) Color(0xFFF1F7FD) else Color(0xFF1B3043),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = if (isDark) Color(0xFFB3C7DC) else Color(0xFF4B647A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isDark) Color(0xFFA9C0D6) else Color(0xFF5A758D),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

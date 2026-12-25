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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.content.ExploreCatalog
import com.example.data.content.LiteraryQuotesLibrary
import com.example.data.iman.IslamicLearningAlgorithm
import com.example.data.local.CuratedKinds
import com.example.ui.UniverseUiState
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.PlayfairDisplayFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyInspirationItem(
    val dateLabel: String,
    val quote: String,
    val authorOrSource: String,
    val sourceNote: String = "",
    val eraOrRegion: String = "",
    val reflectionBody: String,
    val writingPrompt: String
)

enum class LunariRecommendationKind(val label: String) {
    ISLAMIC_STUDY("Belajar Islam"),
    BOOK("Buku"),
    MUSIC("Musik"),
    MOVIE("Film"),
    JOURNAL("Jurnal"),
    ARTICLE("Esai"),
    EXPLORE("Wawasan")
}

data class LunariRecommendationItem(
    val id: String,
    val kind: LunariRecommendationKind,
    val title: String,
    val subtitle: String,
    val targetId: Long = 0L,
    val targetKey: String = ""
)

object LunariAquariumDataProvider {

    private val writingPrompts = listOf(
        "Ceritakan satu momen kecil hari ini yang diam-diam membuat hatimu lebih tenang.",
        "Jika hari ini adalah sebuah bab dalam buku, apa judul yang paling pas untuknya?",
        "Tuliskan tiga hal sederhana yang ingin kamu syukuri sebelum malam tiba.",
        "Pesan hangat apa yang ingin kamu sampaikan kepada dirimu sendiri minggu depan?",
        "Suara, aroma, atau warna apa yang paling berkesan untukmu hari ini?",
        "Hal baru apa yang sedang kamu pelajari atau ingin pahami lebih dalam?"
    )

    private val reflectionNotes = listOf(
        "Beri ruang sejenak bagi pikiran untuk mengendap; tidak semua pertanyaan harus terjawab hari ini.",
        "Langkah kecil yang konsisten selalu lebih jujur daripada rencana besar yang terus ditunda.",
        "Menuliskan perasaan membantu otak mengurai benang kusut menjadi kalimat yang bisa dipahami.",
        "Istirahat bukan tanda berhenti bertumbuh, melainkan cara agar cahaya tetap menyala panjang.",
        "Setiap buku, lagu, dan kenangan yang kamu simpan adalah peta kecil menuju siapa dirimu.",
        "Hadir sepenuhnya pada satu momen sederhana sering kali jauh lebih bermakna dari sekadar sibuk."
    )

    /**
     * Time-rotating literary inspiration sourced from authentic quotes of famous authors,
     * philosophers, and Islamic thinkers. Rotates every hour and supports manual cycling.
     */
    fun dailyInspiration(
        state: UniverseUiState,
        calendar: Calendar = Calendar.getInstance(),
        manualOffset: Int = 0
    ): DailyInspirationItem {
        val picked = LiteraryQuotesLibrary.pickQuote(calendar = calendar, manualOffset = manualOffset)
        val dateLabel = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID"))
            .format(Date(calendar.timeInMillis))
            .replaceFirstChar { it.uppercase() }

        return DailyInspirationItem(
            dateLabel = dateLabel,
            quote = picked.text,
            authorOrSource = picked.author,
            sourceNote = picked.sourceNote,
            eraOrRegion = picked.eraOrRegion,
            reflectionBody = picked.reflectionHint,
            writingPrompt = picked.writingPrompt
        )
    }

    /**
     * Builds deterministic recommendations backed strictly by real database records
     * (and existing ExploreCatalog entries only as a fallback when personal archives are empty).
     */
    fun dailyRecommendations(
        state: UniverseUiState,
        calendar: Calendar = Calendar.getInstance(),
        readIslamicIds: Set<String> = emptySet(),
        islamicShuffleOffset: Int = 0
    ): List<LunariRecommendationItem> {
        val daySeed = calendar.get(Calendar.YEAR) * 366 + calendar.get(Calendar.DAY_OF_YEAR)
        val picks = mutableListOf<LunariRecommendationItem>()

        // 0. Rotating Islamic learning recommendations from Ruang Iman algorithm (always visible!)
        val imanTopics = IslamicLearningAlgorithm.recommendedForHome(
            readIds = readIslamicIds,
            calendar = calendar,
            manualOffset = islamicShuffleOffset,
            count = 2
        )
        imanTopics.forEach { topic ->
            picks.add(
                LunariRecommendationItem(
                    id = "rec_iman_${topic.id}",
                    kind = LunariRecommendationKind.ISLAMIC_STUDY,
                    title = topic.title,
                    subtitle = "${topic.category.label} • ${topic.estimatedMinutes} menit baca",
                    targetKey = topic.id
                )
            )
        }

        // 1. User's Books (CuratedKinds.BOOK) or bundled literature topics
        val userBooks = state.curatedItems.filter { it.kind == CuratedKinds.BOOK }
        if (userBooks.isNotEmpty()) {
            val book = userBooks[daySeed % userBooks.size]
            picks.add(
                LunariRecommendationItem(
                    id = "rec_book_${book.id}",
                    kind = LunariRecommendationKind.BOOK,
                    title = book.title,
                    subtitle = book.creatorOrSubtitle.ifBlank { "Dari rak buku pribadimu" },
                    targetId = book.id,
                    targetKey = "curated_${book.id}"
                )
            )
        } else {
            val topics = ExploreCatalog.literaryTopics
            if (topics.isNotEmpty()) {
                val topic = topics[daySeed % topics.size]
                picks.add(
                    LunariRecommendationItem(
                        id = "rec_lit_${topic.id}",
                        kind = LunariRecommendationKind.BOOK,
                        title = topic.title,
                        subtitle = topic.author.ifBlank { topic.category },
                        targetKey = "topic_${topic.id}"
                    )
                )
            }
        }

        // 2. User's Music Archive
        if (state.audioItems.isNotEmpty()) {
            val track = state.audioItems[daySeed % state.audioItems.size]
            picks.add(
                LunariRecommendationItem(
                    id = "rec_music_${track.id}",
                    kind = LunariRecommendationKind.MUSIC,
                    title = track.title.ifBlank { "Trek Musik" },
                    subtitle = track.description.ifBlank { "Arsip musik pribadimu" },
                    targetId = track.id
                )
            )
        }

        // 3. User's Movie Archive
        if (state.personalMovies.isNotEmpty()) {
            val movie = state.personalMovies[daySeed % state.personalMovies.size]
            val meta = listOfNotNull(
                movie.directorOrCreator.takeIf { it.isNotBlank() },
                movie.releaseYear.takeIf { it > 0 }?.toString()
            ).joinToString(" • ").ifBlank { "Dari katalog film pribadimu" }
            picks.add(
                LunariRecommendationItem(
                    id = "rec_movie_${movie.id}",
                    kind = LunariRecommendationKind.MOVIE,
                    title = movie.title,
                    subtitle = meta,
                    targetId = movie.id
                )
            )
        }

        // 4. User's Journal Entry
        if (state.journals.isNotEmpty()) {
            val journal = state.journals[daySeed % state.journals.size]
            picks.add(
                LunariRecommendationItem(
                    id = "rec_journal_${journal.id}",
                    kind = LunariRecommendationKind.JOURNAL,
                    title = journal.title.ifBlank { "Jurnal Harian" },
                    subtitle = journal.mood.ifBlank { "Tersimpan di arsip jurnalmu" },
                    targetId = journal.id
                )
            )
        }

        // 5. User's Essay / Article
        if (state.articles.isNotEmpty()) {
            val article = state.articles[daySeed % state.articles.size]
            picks.add(
                LunariRecommendationItem(
                    id = "rec_article_${article.id}",
                    kind = LunariRecommendationKind.ARTICLE,
                    title = article.title.ifBlank { "Esai Pilihan" },
                    subtitle = article.category.ifBlank { "Dari arsip esaimu" },
                    targetId = article.id
                )
            )
        }

        // 6. Real Cosmos/Explore topic if we have fewer than 4 items
        if (picks.size < 4 && ExploreCatalog.cosmosTopics.isNotEmpty()) {
            val cosmos = ExploreCatalog.cosmosTopics[daySeed % ExploreCatalog.cosmosTopics.size]
            picks.add(
                LunariRecommendationItem(
                    id = "rec_explore_${cosmos.id}",
                    kind = LunariRecommendationKind.EXPLORE,
                    title = cosmos.title,
                    subtitle = cosmos.subtitle,
                    targetKey = cosmos.id
                )
            )
        }

        return picks.take(5)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyInspirationDetailSheet(
    inspiration: DailyInspirationItem,
    onWriteJournal: () -> Unit,
    onAskLunari: () -> Unit,
    onDismiss: () -> Unit,
    onNextQuote: (() -> Unit)? = null
) {
    val uColors = LocalUniverseColors.current
    val sheetBg = if (uColors.isDark) Color(0xFF0E1B2A) else uColors.cardSurfaceSolid
    val softHeaderBrush = if (uColors.isDark) {
        Brush.verticalGradient(listOf(Color(0xFF173654), Color(0xFF0E1B2A)))
    } else {
        Brush.verticalGradient(listOf(uColors.primarySoft, uColors.cardSurfaceSolid))
    }
    val inkMain = if (uColors.isDark) Color(0xFFF0F6FC) else uColors.inkPrimary
    val inkSub = if (uColors.isDark) Color(0xFF9FBAD4) else uColors.inkSecondary
    val accent = if (uColors.isDark) Color(0xFF6AB9F7) else uColors.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = sheetBg,
        contentColor = inkMain,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .testTag("lunari_inspiration_sheet")
        ) {
            // Soft serene ocean header featuring Lunari mascot
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(softHeaderBrush)
                    .padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (uColors.isDark) 0.10f else 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        LunariCharacterCanvas(
                            state = com.example.ai.LunariAnimationState.HAPPY,
                            floatPhase = 0f,
                            wingPhase = 0.2f,
                            blinkClosure = 0f,
                            speechAmplitude = 0f,
                            spinProgress = 0f,
                            gazeOffset = 0f,
                            showDecorations = false,
                            showOrbitBase = false,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "INSPIRASI HARIAN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                fontSize = 10.sp
                            ),
                            color = accent
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Catatan Pagi dari Lunari",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = inkMain
                        )
                        Text(
                            text = inspiration.dateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = inkSub
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = inkSub)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Editorial frameless quote block with delicate vertical accent line
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(78.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = 0.75f))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "“${inspiration.quote}”",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 21.sp,
                                lineHeight = 30.sp
                            ),
                            color = inkMain
                        )
                        Text(
                            text = "— ${inspiration.authorOrSource}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = inkMain
                        )
                        val metaLine = listOfNotNull(
                            inspiration.sourceNote.takeIf { it.isNotBlank() },
                            inspiration.eraOrRegion.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = inkSub
                            )
                        }
                        if (onNextQuote != null) {
                            Spacer(Modifier.height(2.dp))
                            Surface(
                                onClick = onNextQuote,
                                shape = CircleShape,
                                color = accent.copy(alpha = if (uColors.isDark) 0.16f else 0.12f),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .testTag("inspiration_next_quote_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Ganti kutipan",
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Kutipan lain",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = accent
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = inkSub.copy(alpha = 0.16f))

                // Airy reflection prose directly on canvas
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Refleksi Hari Ini",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = inkMain
                    )
                    Text(
                        text = inspiration.reflectionBody,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                        color = inkSub
                    )
                }

                // Tonal soft-glass writing prompt pill
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = accent.copy(alpha = if (uColors.isDark) 0.12f else 0.09f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "IDE MENULIS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                fontSize = 10.sp
                            ),
                            color = accent
                        )
                        Text(
                            text = inspiration.writingPrompt,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            color = inkMain
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onAskLunari()
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("inspiration_ask_lunari_button")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Diskusi", fontSize = 13.sp, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onWriteJournal()
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = if (uColors.isDark) Color(0xFF0A1929) else Color.White
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("inspiration_write_journal_button")
                    ) {
                        Icon(Icons.Outlined.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tulis di Jurnal", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LunariRecommendationSheet(
    recommendations: List<LunariRecommendationItem>,
    onSelectRecommendation: (LunariRecommendationItem) -> Unit,
    onAskLunari: () -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val sheetBg = if (uColors.isDark) Color(0xFF0E1B2A) else uColors.cardSurfaceSolid
    val softHeaderBrush = if (uColors.isDark) {
        Brush.verticalGradient(listOf(Color(0xFF173654), Color(0xFF0E1B2A)))
    } else {
        Brush.verticalGradient(listOf(uColors.primarySoft, uColors.cardSurfaceSolid))
    }
    val inkMain = if (uColors.isDark) Color(0xFFF0F6FC) else uColors.inkPrimary
    val inkSub = if (uColors.isDark) Color(0xFF9FBAD4) else uColors.inkSecondary
    val accent = if (uColors.isDark) Color(0xFF6AB9F7) else uColors.primary
    val rowBg = if (uColors.isDark) Color(0xFF13263B) else uColors.bg.copy(alpha = 0.72f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = sheetBg,
        contentColor = inkMain,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .testTag("lunari_recommendation_sheet")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(softHeaderBrush)
                    .padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (uColors.isDark) 0.10f else 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        LunariCharacterCanvas(
                            state = com.example.ai.LunariAnimationState.IDLE,
                            floatPhase = 0f,
                            wingPhase = 0.3f,
                            blinkClosure = 0f,
                            speechAmplitude = 0f,
                            spinProgress = 0f,
                            gazeOffset = 0f,
                            showDecorations = false,
                            showOrbitBase = false,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PILIHAN LUNARI",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                fontSize = 10.sp
                            ),
                            color = accent
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Untuk Kamu Hari Ini",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = inkMain
                        )
                        Text(
                            text = "Dipilih langsung dari arsip & pustaka yang tersimpan",
                            style = MaterialTheme.typography.bodySmall,
                            color = inkSub
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = inkSub)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (recommendations.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = rowBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Arsipmu masih sepi hari ini",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = inkMain
                            )
                            Text(
                                text = "Tambahkan buku, film, musik, atau jurnal agar Lunari dapat memilihkan rekomendasi langsung dari koleksimu.",
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                                color = inkSub
                            )
                        }
                    }
                } else {
                    recommendations.forEach { item ->
                        val (icon, tint) = when (item.kind) {
                            LunariRecommendationKind.ISLAMIC_STUDY -> Icons.Outlined.Mosque to Color(0xFF6B65C2)
                            LunariRecommendationKind.BOOK -> Icons.Outlined.AutoStories to Color(0xFF4CA8E8)
                            LunariRecommendationKind.MUSIC -> Icons.Outlined.MusicNote to Color(0xFF9C7CE8)
                            LunariRecommendationKind.MOVIE -> Icons.Outlined.Movie to Color(0xFFE58C5A)
                            LunariRecommendationKind.JOURNAL -> Icons.Outlined.Book to Color(0xFF56B89A)
                            LunariRecommendationKind.ARTICLE -> Icons.Outlined.Description to Color(0xFF6B9CE8)
                            LunariRecommendationKind.EXPLORE -> Icons.Outlined.Explore to Color(0xFFE5B34A)
                        }
                        Surface(
                            onClick = {
                                onDismiss()
                                onSelectRecommendation(item)
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = rowBg,
                            border = BorderStroke(0.8.dp, inkSub.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 66.dp)
                                .testTag("lunari_rec_item_${item.id}")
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
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(tint.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = item.kind.label,
                                        tint = tint,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.kind.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = tint
                                    )
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = PlayfairDisplayFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        ),
                                        color = inkMain,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = inkSub,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Buka ${item.title}",
                                    tint = inkSub.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = {
                        onDismiss()
                        onAskLunari()
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = if (uColors.isDark) Color(0xFF0A1929) else Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("recommendation_ask_lunari_button")
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tanya Rekomendasi ke Lunari", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

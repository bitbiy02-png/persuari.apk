package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.content.ExploreCatalog
import com.example.data.content.ExploreTopic
import com.example.ui.UniverseUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class ExploreUniverseFilter(val label: String) {
    COSMOS("Kosmos"),
    LITERARY("Sastra"),
    ALL("Semua")
}

private data class ExplorePalette(
    val heroTitleColor: Color,
    val heroSubtitleColor: Color,
    val headerCircleBorder: Color,
    val headerCircleFill: Color,
    val headerIconTint: Color,
    val activeChipBg: Color,
    val activeChipInk: Color,
    val inactiveChipBg: Color,
    val inactiveChipInk: Color,
    val inactiveChipBorder: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val cardActiveBorder: Color,
    val cardTitleInk: Color,
    val cardBodyInk: Color,
    val cardMutedInk: Color,
    val badgeBg: Color,
    val badgeInk: Color,
    val accentBarColor: Color,
    val searchBarBg: Color,
    val searchBarBorder: Color,
    val searchPlaceholderInk: Color,
    val searchTextInk: Color,
    val searchActionBg: Color,
    val searchActionInk: Color,
    val ctaBg: Color,
    val ctaInk: Color
)

@Composable
private fun rememberExplorePalette(): ExplorePalette {
    val activeTheme = LocalUniverseActiveTheme.current
    val uColors = LocalUniverseColors.current
    return remember(activeTheme.id, uColors) {
        when (activeTheme.id) {
            DefaultThemes.CLOUD_BLUE_ID -> ExplorePalette(
                heroTitleColor = Color.White,
                heroSubtitleColor = Color.White.copy(alpha = 0.86f),
                headerCircleBorder = Color(0xFF4A6FA0).copy(alpha = 0.34f),
                headerCircleFill = Color.White.copy(alpha = 0.24f),
                headerIconTint = Color(0xFF284874),
                activeChipBg = Color.White,
                activeChipInk = Color(0xFF264978),
                inactiveChipBg = Color.White.copy(alpha = 0.34f),
                inactiveChipInk = Color(0xFF335584),
                inactiveChipBorder = Color.White.copy(alpha = 0.44f),
                cardBg = Color(0xFFF6F9FE),
                cardBorder = Color(0xFFD5E4F7),
                cardActiveBorder = Color(0xFF4B7BB6),
                cardTitleInk = Color(0xFF213A5E),
                cardBodyInk = Color(0xFF567297),
                cardMutedInk = Color(0xFF7B95B8),
                badgeBg = Color(0xFFD9E8FA),
                badgeInk = Color(0xFF2D5488),
                accentBarColor = Color(0xFF9EBBE0),
                searchBarBg = Color(0xFFF8FBFF),
                searchBarBorder = Color(0xFFD5E4F7),
                searchPlaceholderInk = Color(0xFF7690B2),
                searchTextInk = Color(0xFF213A5E),
                searchActionBg = Color(0xFFF8FBFF),
                searchActionInk = Color(0xFF2D5488),
                ctaBg = Color(0xFF3A6EA5),
                ctaInk = Color.White
            )

            DefaultThemes.BLUSH_PINK_ID -> ExplorePalette(
                heroTitleColor = Color.White,
                heroSubtitleColor = Color.White.copy(alpha = 0.88f),
                headerCircleBorder = Color(0xFF7A3A58).copy(alpha = 0.28f),
                headerCircleFill = Color.White.copy(alpha = 0.30f),
                headerIconTint = Color(0xFF5C2840),
                activeChipBg = Color.White,
                activeChipInk = Color(0xFF7D2E50),
                inactiveChipBg = Color.White.copy(alpha = 0.40f),
                inactiveChipInk = Color(0xFF5C2840),
                inactiveChipBorder = Color.White.copy(alpha = 0.52f),
                cardBg = Color(0xFFF8F4EE),
                cardBorder = Color(0xFFE7D4DD),
                cardActiveBorder = Color(0xFFAD416E),
                cardTitleInk = Color(0xFF3A2430),
                cardBodyInk = Color(0xFF725162),
                cardMutedInk = Color(0xFF9B798A),
                badgeBg = Color(0xFFF3D6E2),
                badgeInk = Color(0xFF8B3056),
                accentBarColor = Color(0xFFDFA3BC),
                searchBarBg = Color(0xFFFAF7F4),
                searchBarBorder = Color(0xFFE7D4DD),
                searchPlaceholderInk = Color(0xFF967586),
                searchTextInk = Color(0xFF3A2430),
                searchActionBg = Color(0xFFFAF7F4),
                searchActionInk = Color(0xFF8B3056),
                ctaBg = Color(0xFFAD416E),
                ctaInk = Color.White
            )

            DefaultThemes.CLOUD_PINK_BLUE_ID -> ExplorePalette(
                heroTitleColor = Color(0xFF2B3556),
                heroSubtitleColor = Color(0xFF50597B),
                headerCircleBorder = Color(0xFF6B6E9C).copy(alpha = 0.30f),
                headerCircleFill = Color.White.copy(alpha = 0.48f),
                headerIconTint = Color(0xFF434873),
                activeChipBg = Color.White,
                activeChipInk = Color(0xFF555992),
                inactiveChipBg = Color.White.copy(alpha = 0.48f),
                inactiveChipInk = Color(0xFF454C75),
                inactiveChipBorder = Color.White.copy(alpha = 0.65f),
                cardBg = Color(0xFFFCFBFD),
                cardBorder = Color(0xFFDFD5EC),
                cardActiveBorder = Color(0xFF6D74B2),
                cardTitleInk = Color(0xFF282E4A),
                cardBodyInk = Color(0xFF5B6282),
                cardMutedInk = Color(0xFF858BA8),
                badgeBg = Color(0xFFF2E2F1),
                badgeInk = Color(0xFF6A4E8E),
                accentBarColor = Color(0xFFC5B4DE),
                searchBarBg = Color(0xFFFEFCFF),
                searchBarBorder = Color(0xFFDCD3EB),
                searchPlaceholderInk = Color(0xFF8389A6),
                searchTextInk = Color(0xFF282E4A),
                searchActionBg = Color(0xFFFEFCFF),
                searchActionInk = Color(0xFF5D6BA8),
                ctaBg = Color(0xFF5D6BA8),
                ctaInk = Color.White
            )

            DefaultThemes.CLOUD_YELLOW_BLUE_ID -> ExplorePalette(
                heroTitleColor = Color(0xFF1F2A3A),
                heroSubtitleColor = Color(0xFF4E5E73),
                headerCircleBorder = Color(0xFF3A6EA5).copy(alpha = 0.24f),
                headerCircleFill = Color.White.copy(alpha = 0.78f),
                headerIconTint = Color(0xFF2E5480),
                activeChipBg = Color(0xFF3A6EA5),
                activeChipInk = Color.White,
                inactiveChipBg = Color.White.copy(alpha = 0.86f),
                inactiveChipInk = Color(0xFF2C425E),
                inactiveChipBorder = Color(0xFFD8E4F0),
                cardBg = Color.White,
                cardBorder = Color(0xFFDCE6F2),
                cardActiveBorder = Color(0xFF3A6EA5),
                cardTitleInk = Color(0xFF1F2A3A),
                cardBodyInk = Color(0xFF4D5E75),
                cardMutedInk = Color(0xFF7D8FA6),
                badgeBg = Color(0xFFFFF5D4),
                badgeInk = Color(0xFF7D5C16),
                accentBarColor = Color(0xFF72B0F2),
                searchBarBg = Color.White,
                searchBarBorder = Color(0xFFD9E4F0),
                searchPlaceholderInk = Color(0xFF7C8EA5),
                searchTextInk = Color(0xFF1F2A3A),
                searchActionBg = Color.White,
                searchActionInk = Color(0xFF3A6EA5),
                ctaBg = Color(0xFF3A6EA5),
                ctaInk = Color.White
            )

            else -> {
                val isDark = uColors.isDark
                ExplorePalette(
                    heroTitleColor = if (isDark) Color.White else uColors.inkPrimary,
                    heroSubtitleColor = if (isDark) Color.White.copy(alpha = 0.78f) else uColors.inkSecondary,
                    headerCircleBorder = if (isDark) Color.White.copy(alpha = 0.26f) else uColors.hairlineBorder,
                    headerCircleFill = if (isDark) Color.White.copy(alpha = 0.12f) else uColors.cardSurface,
                    headerIconTint = if (isDark) Color.White else uColors.inkPrimary,
                    activeChipBg = if (isDark) Color.White else uColors.primary,
                    activeChipInk = if (isDark) Color(0xFF0A2A3B) else Color.White,
                    inactiveChipBg = if (isDark) Color.White.copy(alpha = 0.12f) else uColors.cardSurface,
                    inactiveChipInk = if (isDark) Color.White.copy(alpha = 0.88f) else uColors.inkSecondary,
                    inactiveChipBorder = if (isDark) Color.White.copy(alpha = 0.22f) else uColors.hairlineBorder,
                    cardBg = uColors.cardSurfaceSolid.copy(alpha = if (isDark) 0.90f else 0.98f),
                    cardBorder = uColors.hairlineBorder,
                    cardActiveBorder = uColors.primary,
                    cardTitleInk = uColors.inkPrimary,
                    cardBodyInk = uColors.inkSecondary,
                    cardMutedInk = uColors.inkMuted,
                    badgeBg = uColors.primarySoft,
                    badgeInk = if (isDark) uColors.primaryDeep else uColors.primary,
                    accentBarColor = uColors.primary.copy(alpha = 0.45f),
                    searchBarBg = uColors.cardSurfaceSolid.copy(alpha = if (isDark) 0.94f else 0.99f),
                    searchBarBorder = uColors.hairlineBorder,
                    searchPlaceholderInk = uColors.inkMuted,
                    searchTextInk = uColors.inkPrimary,
                    searchActionBg = uColors.primary,
                    searchActionInk = if (isDark) Color(0xFF062330) else Color.White,
                    ctaBg = uColors.primary,
                    ctaInk = if (isDark) Color(0xFF062330) else Color.White
                )
            }
        }
    }
}

@Composable
fun ExploreScreen(
    state: UniverseUiState,
    onOpenTopic: (String) -> Unit,
    onOpenJournal: (Long) -> Unit,
    onOpenArticle: (Long) -> Unit,
    onOpenBrowser: (String) -> Unit,
    onOpenWebClips: () -> Unit = {},
    onOpenTanyaLunari: (String?) -> Unit = {},
    onSaveRefleksiJournal: (
        id: Long,
        title: String,
        body: String,
        dateMillis: Long,
        onSaved: (Long) -> Unit
    ) -> Unit = { _, _, _, _, _ -> }
) {
    com.example.ui.screens.iman.RuangImanExploreHost(
        state = state,
        onOpenBrowser = onOpenBrowser,
        onOpenTanyaLunari = onOpenTanyaLunari,
        onSaveRefleksiJournal = onSaveRefleksiJournal,
        modifier = Modifier.testTag("explore_screen")
    )
    return
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val palette = rememberExplorePalette()

    var universeFilter by remember { mutableStateOf(ExploreUniverseFilter.COSMOS) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTopicId by remember { mutableStateOf<String?>(null) }
    var randomDiscoveryBanner by remember { mutableStateOf<RandomDiscovery?>(null) }

    val baseTopics = remember(universeFilter) {
        when (universeFilter) {
            ExploreUniverseFilter.ALL -> ExploreCatalog.cosmosTopics + ExploreCatalog.literaryTopics
            ExploreUniverseFilter.COSMOS -> ExploreCatalog.cosmosTopics
            ExploreUniverseFilter.LITERARY -> ExploreCatalog.literaryTopics
        }
    }

    val displayedTopics = remember(baseTopics, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) {
            baseTopics
        } else {
            baseTopics.filter { t ->
                t.title.lowercase().contains(q) ||
                    t.category.lowercase().contains(q) ||
                    t.subtitle.lowercase().contains(q) ||
                    t.body.lowercase().contains(q) ||
                    t.author.lowercase().contains(q)
            }
        }
    }

    val activeTopic = remember(displayedTopics, selectedTopicId) {
        displayedTopics.firstOrNull { it.id == selectedTopicId } ?: displayedTopics.firstOrNull()
    }

    LaunchedEffect(displayedTopics) {
        if (displayedTopics.isEmpty()) {
            selectedTopicId = null
        } else if (selectedTopicId == null || displayedTopics.none { it.id == selectedTopicId }) {
            selectedTopicId = displayedTopics.first().id
        }
    }

    val listState = rememberLazyListState()

    val heroTitle = when (universeFilter) {
        ExploreUniverseFilter.COSMOS -> "Jelajah\nsemesta."
        ExploreUniverseFilter.LITERARY -> "Ruang\nsastra."
        ExploreUniverseFilter.ALL -> "Katalog\npenjelajah."
    }
    val heroSubtitle = when (universeFilter) {
        ExploreUniverseFilter.COSMOS -> "Planet, nebula, dan catatan langitmu."
        ExploreUniverseFilter.LITERARY -> "Kisah, puisi, dan filsafat pilihan."
        ExploreUniverseFilter.ALL -> "Semua topik kosmos & sastra tersimpan."
    }
    val searchPlaceholder = when (universeFilter) {
        ExploreUniverseFilter.COSMOS -> "Cari planet, nebula, atau web..."
        ExploreUniverseFilter.LITERARY -> "Cari sastra, puisi, atau web..."
        ExploreUniverseFilter.ALL -> "Cari topik atau jelajah web..."
    }

    ThemeAtmosphereBackdrop(
        modifier = Modifier
            .fillMaxSize()
            .testTag("explore_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Clean Editorial Header matching reference screenshot
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = heroTitle,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 33.sp,
                                lineHeight = 35.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.8).sp
                            ),
                            color = palette.heroTitleColor
                        )
                        Text(
                            text = heroSubtitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            ),
                            color = palette.heroSubtitleColor
                        )
                    }

                    // Thin circular outline icon buttons matching mockup top-right
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExploreOutlineCircleButton(
                            icon = Icons.Outlined.AutoAwesome,
                            contentDescription = "Temuan acak",
                            palette = palette,
                            modifier = Modifier.testTag("random_discovery_button"),
                            onClick = {
                                randomDiscoveryBanner = pickRandomDiscovery(state, universeFilter)
                            }
                        )
                        Box {
                            ExploreOutlineCircleButton(
                                icon = Icons.Outlined.FolderSpecial,
                                contentDescription = "Catatan Penjelajahan Web",
                                palette = palette,
                                modifier = Modifier.testTag("explore_open_web_clips_button"),
                                onClick = onOpenWebClips
                            )
                            if (state.webClipNotes.isNotEmpty()) {
                                Surface(
                                    shape = CircleShape,
                                    color = palette.ctaBg,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-2).dp, y = 2.dp)
                                ) {
                                    Text(
                                        text = state.webClipNotes.size.coerceAtMost(99).toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.ctaInk,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Clean Filter Pills (Solid white active, soft frosted inactive)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExploreUniverseFilter.entries.forEach { filter ->
                        val selected = universeFilter == filter
                        Surface(
                            onClick = {
                                universeFilter = filter
                                searchQuery = ""
                                selectedTopicId = null
                                scope.launch { listState.scrollToItem(0) }
                            },
                            shape = CircleShape,
                            color = if (selected) palette.activeChipBg else palette.inactiveChipBg,
                            border = BorderStroke(
                                width = if (selected) 0.dp else 1.dp,
                                color = if (selected) Color.Transparent else palette.inactiveChipBorder
                            ),
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("explore_filter_${filter.label.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp
                                    ),
                                    color = if (selected) palette.activeChipInk else palette.inactiveChipInk
                                )
                            }
                        }
                    }

                    // Compact quick chip to open Web Notes archive from strip too
                    Surface(
                        onClick = onOpenWebClips,
                        shape = CircleShape,
                        color = palette.inactiveChipBg,
                        border = BorderStroke(1.dp, palette.inactiveChipBorder),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                tint = palette.inactiveChipInk,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Catatan Web (${state.webClipNotes.size})",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.5.sp
                                ),
                                color = palette.inactiveChipInk
                            )
                        }
                    }
                }

                // Optional Random Discovery spotlight card
                AnimatedVisibility(
                    visible = randomDiscoveryBanner != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    randomDiscoveryBanner?.let { discovery ->
                        Surface(
                            onClick = {
                                when (discovery.type) {
                                    DiscoveryType.TOPIC -> onOpenTopic(discovery.idStr)
                                    DiscoveryType.JOURNAL -> onOpenJournal(discovery.idLong)
                                    DiscoveryType.ARTICLE -> onOpenArticle(discovery.idLong)
                                }
                            },
                            shape = RoundedCornerShape(22.dp),
                            color = palette.cardBg,
                            border = BorderStroke(1.2.dp, palette.cardActiveBorder),
                            shadowElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "TEMUAN ACAK • ${discovery.badge.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = palette.badgeInk
                                    )
                                    Text(
                                        text = discovery.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.cardTitleInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = discovery.snippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.cardBodyInk,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { randomDiscoveryBanner = null },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Tutup temuan acak",
                                        tint = palette.cardMutedInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Main Editorial Card Stack (pure white/cream rounded cards, zero overlap!)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                if (displayedTopics.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = palette.cardBg,
                            border = BorderStroke(1.dp, palette.cardBorder),
                            shadowElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = palette.badgeBg,
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (universeFilter == ExploreUniverseFilter.LITERARY) {
                                                Icons.Outlined.MenuBook
                                            } else {
                                                Icons.Outlined.TravelExplore
                                            },
                                            contentDescription = "Cari di web",
                                            tint = palette.badgeInk,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Topik “${searchQuery.trim()}” belum ada di katalog ${universeFilter.label}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.cardTitleInk,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Buka langsung di Browser Ilmu untuk menjelajahi artikel dan referensi dari web.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.cardBodyInk,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = { onOpenBrowser(searchQuery.trim()) },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.ctaBg,
                                        contentColor = palette.ctaInk
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Cari di Browser Ilmu", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("explore_thumbnail_strip"),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(
                            items = displayedTopics,
                            key = { _, topic -> topic.id }
                        ) { _, topic ->
                            val isSelected = activeTopic?.id == topic.id
                            ExploreEditorialSplitCard(
                                topic = topic,
                                isSelected = isSelected,
                                palette = palette,
                                onSelect = {
                                    if (isSelected) {
                                        onOpenTopic(topic.id)
                                    } else {
                                        selectedTopicId = topic.id
                                    }
                                },
                                onOpenDetail = { onOpenTopic(topic.id) },
                                onOpenBrowser = { onOpenBrowser(topic.title) }
                            )
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                    }
                }
            }

            // 3. Docked Pill Search Bar + Circular Web Button (exact right mockup bottom rhythm)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.searchBarBg,
                    border = BorderStroke(1.dp, palette.searchBarBorder),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Cari topik",
                            tint = palette.searchPlaceholderInk,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = searchPlaceholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.searchPlaceholderInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = palette.searchTextInk,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(palette.ctaBg),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboard?.hide()
                                        onOpenBrowser(searchQuery.trim())
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("explore_browser_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Hapus pencarian",
                                    tint = palette.searchPlaceholderInk,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Circular Web Browser launch button (mirroring circular '+' button in mockup)
                Surface(
                    onClick = {
                        keyboard?.hide()
                        onOpenBrowser(searchQuery.trim())
                    },
                    shape = CircleShape,
                    color = palette.searchActionBg,
                    border = BorderStroke(1.dp, palette.searchBarBorder),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("explore_open_browser_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = "Buka Browser Ilmu",
                            tint = palette.searchActionInk,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreOutlineCircleButton(
    icon: ImageVector,
    contentDescription: String,
    palette: ExplorePalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(palette.headerCircleFill)
                .border(1.dp, palette.headerCircleBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = palette.headerIconTint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ExploreEditorialSplitCard(
    topic: ExploreTopic,
    isSelected: Boolean,
    palette: ExplorePalette,
    onSelect: () -> Unit,
    onOpenDetail: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    val badgeText = topic.yearLabel.ifBlank {
        if (topic.universe == "LITERARY") "Sastra" else "Kosmos"
    }

    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(24.dp),
        color = palette.cardBg,
        border = BorderStroke(
            width = if (isSelected) 1.6.dp else 1.dp,
            color = if (isSelected) palette.cardActiveBorder else palette.cardBorder
        ),
        shadowElevation = if (isSelected) 5.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("explore_thumb_${topic.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Editorial text stack matching mockup
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Tiny category row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = topicCategoryIcon(topic),
                        contentDescription = null,
                        tint = palette.cardMutedInk,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = topic.category,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp
                        ),
                        color = palette.cardMutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Bold navy/plum card headline
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 17.5.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.25).sp
                    ),
                    color = palette.cardTitleInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Concise subtitle
                Text(
                    text = topic.subtitle.ifBlank { topic.body },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    ),
                    color = palette.cardBodyInk,
                    maxLines = if (isSelected) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(2.dp))

                // Bottom metadata badge + minimalist wave ornament (matching mockup!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.badgeBg
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.1.sp
                            ),
                            color = palette.badgeInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    if (isSelected) {
                        Surface(
                            onClick = onOpenDetail,
                            shape = CircleShape,
                            color = palette.ctaBg,
                            modifier = Modifier
                                .heightIn(min = 28.dp)
                                .testTag("explore_read_detail_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Baca",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = palette.ctaInk
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = palette.ctaInk,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onOpenBrowser,
                            shape = CircleShape,
                            color = palette.badgeBg,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Box(
                                modifier = Modifier.size(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowOutward,
                                    contentDescription = "Jelajah di browser",
                                    tint = palette.badgeInk,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    } else {
                        ExploreMiniWaveAccent(
                            color = palette.accentBarColor,
                            seed = topic.id.hashCode(),
                            modifier = Modifier
                                .width(52.dp)
                                .height(16.dp)
                        )
                    }
                }
            }

            // Right: Clean rounded square image thumbnail matching mockup
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.badgeBg,
                modifier = Modifier
                    .size(width = 104.dp, height = 110.dp)
                    .clickable(onClick = onOpenDetail)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (topic.imageUrl.isNotBlank()) {
                        BoundedAsyncImage(
                            model = topic.imageUrl,
                            contentDescription = topic.title,
                            contentScale = ContentScale.Crop,
                            maxDecodePx = 320,
                            modifier = Modifier.fillMaxSize(),
                            fallbackContent = {
                                ExploreTopicFallbackArtwork(
                                    topic = topic,
                                    compact = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        )
                    } else {
                        ExploreTopicFallbackArtwork(
                            topic = topic,
                            compact = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.38f))
                                .border(1.dp, Color.White.copy(alpha = 0.72f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Buka topik",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreMiniWaveAccent(
    color: Color,
    seed: Int,
    modifier: Modifier = Modifier
) {
    val heights = remember(seed) {
        val rng = Random(seed)
        List(12) { 0.25f + rng.nextFloat() * 0.75f }
    }
    Canvas(modifier = modifier) {
        val barCount = heights.size
        val step = size.width / barCount
        val barW = (step * 0.48f).coerceAtLeast(2f)
        heights.forEachIndexed { idx, frac ->
            val bh = size.height * frac
            drawRoundRect(
                color = color,
                topLeft = Offset(idx * step, (size.height - bh) / 2f),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun ExploreTopicFallbackArtwork(
    topic: ExploreTopic,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val accent = remember(topic.accentColorHex) { parseTopicAccentColor(topic.accentColorHex) }
    val isLiterary = topic.universe == "LITERARY"

    Canvas(
        modifier = modifier.background(
            if (isLiterary) Color(0xFF3E2940) else Color(0xFF163252)
        )
    ) {
        if (isLiterary) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE49CB9), Color(0xFF915B78), Color(0xFF3B2433))
                )
            )
            val centerX = size.width * 0.50f
            val centerY = size.height * (if (compact) 0.50f else 0.37f)
            val glowRadius = minOf(size.width, size.height) * (if (compact) 0.62f else 0.45f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(centerX, centerY),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(centerX, centerY)
            )
            val bookW = minOf(size.width, size.height) * (if (compact) 0.48f else 0.36f)
            val bookH = bookW * 0.62f
            drawRoundRect(
                color = Color(0xFFF8F4EE).copy(alpha = 0.78f),
                topLeft = Offset(centerX - bookW * 0.5f, centerY - bookH * 0.5f),
                size = Size(bookW, bookH),
                cornerRadius = CornerRadius(8f, 8f)
            )
        } else {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF5A8AC4), Color(0xFF284874), Color(0xFF12233A))
                )
            )
            val starCount = if (compact) 12 else 42
            val rng = Random(topic.id.hashCode())
            repeat(starCount) {
                val sx = rng.nextFloat() * size.width
                val sy = rng.nextFloat() * size.height * 0.8f
                val r = (if (compact) 1.2f else 2.2f) * (0.4f + rng.nextFloat() * 0.8f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f + rng.nextFloat() * 0.55f),
                    radius = r,
                    center = Offset(sx, sy)
                )
            }
            val cx = size.width * 0.52f
            val cy = size.height * (if (compact) 0.50f else 0.36f)
            val planetRadius = minOf(size.width, size.height) * (if (compact) 0.28f else 0.23f)

            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(accent, Color(0xFF1D3554)),
                    start = Offset(cx - planetRadius, cy - planetRadius),
                    end = Offset(cx + planetRadius, cy + planetRadius)
                ),
                radius = planetRadius,
                center = Offset(cx, cy)
            )
            if (topic.id.contains("j1407") || topic.category.contains("Ring", ignoreCase = true) || topic.id.contains("planet")) {
                rotate(degrees = -16f, pivot = Offset(cx, cy)) {
                    drawOval(
                        color = Color.White.copy(alpha = 0.72f),
                        topLeft = Offset(cx - planetRadius * 1.85f, cy - planetRadius * 0.34f),
                        size = Size(planetRadius * 3.7f, planetRadius * 0.68f),
                        style = Stroke(width = if (compact) 2f else 4.5f)
                    )
                }
            }
        }
    }
}

@Composable
fun ExploreDetailScreen(
    topic: ExploreTopic?,
    onBack: () -> Unit,
    onOpenBrowser: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current
    val appearance = LocalUniverseAppearance.current

    ThemeAtmosphereBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            EditorialTopBar(
                title = topic?.category ?: "Eksplorasi",
                subtitle = if (topic?.universe == "LITERARY") "Sastra & Filsafat" else "Katalog Kosmos",
                onBack = onBack
            )
            if (topic == null) {
                EmptyUniverseState(
                    icon = Icons.Outlined.Explore,
                    title = "Topik tidak ditemukan",
                    description = "Silakan pilih topik lain dari halaman Explore.",
                    actionText = "Kembali",
                    onAction = onBack
                )
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, uColors.hairlineBorder),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (topic.imageUrl.isNotBlank()) {
                                BoundedAsyncImage(
                                    model = topic.imageUrl,
                                    contentDescription = topic.title,
                                    contentScale = ContentScale.Crop,
                                    maxDecodePx = 960,
                                    modifier = Modifier.fillMaxSize(),
                                    fallbackContent = {
                                        ExploreTopicFallbackArtwork(topic = topic, modifier = Modifier.fillMaxSize())
                                    }
                                )
                            } else {
                                ExploreTopicFallbackArtwork(topic = topic, modifier = Modifier.fillMaxSize())
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color(0x9906101B))
                                        )
                                    )
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF0A1422).copy(alpha = 0.72f),
                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = topic.author.ifBlank { topic.category },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(uColors.cardCorner),
                        color = uColors.cardSurfaceSolid,
                        border = BorderStroke(1.dp, uColors.hairlineBorder),
                        shadowElevation = 2.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = (if (topic.universe == "COSMOS") "KOSMOS" else "SASTRA & FILSAFAT") + " • ${topic.category.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = uColors.primary
                            )
                            Text(
                                text = topic.title,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontSize = (28f * appearance.typographyScale.scaleFactor).sp
                                ),
                                color = uColors.inkPrimary
                            )
                            Text(
                                text = "“${topic.subtitle}”",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontStyle = FontStyle.Italic,
                                    fontFamily = PlayfairDisplayFamily
                                ),
                                color = uColors.inkSecondary
                            )
                            HorizontalDivider(thickness = 0.6.dp, color = uColors.hairlineBorder)
                            Text(
                                text = topic.body,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = (16f * appearance.typographyScale.scaleFactor).sp,
                                    lineHeight = (26f * appearance.typographyScale.scaleFactor).sp
                                ),
                                color = uColors.inkPrimary
                            )
                            Surface(
                                color = uColors.primarySoft,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, uColors.primary.copy(alpha = 0.25f))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "CATATAN FAKTA",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = uColors.primaryDeep
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = topic.keyFact,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                        color = uColors.inkPrimary
                                    )
                                }
                            }
                            Button(
                                onClick = { onOpenBrowser(topic.title) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = uColors.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Jelajahi di Browser Ilmu")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

private fun topicCategoryIcon(topic: ExploreTopic): ImageVector {
    val c = topic.category.lowercase()
    return when {
        c.contains("ring") -> Icons.Outlined.Brightness3
        c.contains("solar") || c.contains("tata surya") -> Icons.Outlined.Public
        c.contains("moon") -> Icons.Outlined.DarkMode
        c.contains("nebula") || c.contains("bintang") -> Icons.Outlined.AutoAwesome
        c.contains("galaksi") -> Icons.Outlined.BlurOn
        c.contains("lubang hitam") -> Icons.Outlined.Adjust
        topic.universe == "LITERARY" -> Icons.Outlined.MenuBook
        else -> Icons.Outlined.Explore
    }
}

private fun parseTopicAccentColor(hex: String): Color {
    return runCatching {
        val clean = hex.trim().removePrefix("#")
        val value = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000L or value)
            8 -> Color(value)
            else -> Color(0xFF5EC8F2)
        }
    }.getOrDefault(Color(0xFF5EC8F2))
}

private enum class DiscoveryType { TOPIC, JOURNAL, ARTICLE }

private data class RandomDiscovery(
    val type: DiscoveryType,
    val idStr: String = "",
    val idLong: Long = 0L,
    val badge: String,
    val title: String,
    val snippet: String
)

private fun pickRandomDiscovery(
    state: UniverseUiState,
    filter: ExploreUniverseFilter = ExploreUniverseFilter.ALL
): RandomDiscovery {
    val pool = mutableListOf<RandomDiscovery>()
    val scopedTopics = when (filter) {
        ExploreUniverseFilter.COSMOS -> ExploreCatalog.cosmosTopics
        ExploreUniverseFilter.LITERARY -> ExploreCatalog.literaryTopics
        ExploreUniverseFilter.ALL -> ExploreCatalog.allTopics
    }
    scopedTopics.forEach { t ->
        pool.add(
            RandomDiscovery(
                type = DiscoveryType.TOPIC,
                idStr = t.id,
                badge = "${t.universe} • ${t.category}",
                title = t.title,
                snippet = t.keyFact
            )
        )
    }
    if (filter != ExploreUniverseFilter.COSMOS) {
        state.journals.forEach { j ->
            pool.add(
                RandomDiscovery(
                    type = DiscoveryType.JOURNAL,
                    idLong = j.id,
                    badge = "Jurnal Pribadi",
                    title = j.title,
                    snippet = RichTextCodec.toPlainText(j.body).take(120)
                )
            )
        }
        state.articles.forEach { a ->
            pool.add(
                RandomDiscovery(
                    type = DiscoveryType.ARTICLE,
                    idLong = a.id,
                    badge = "Artikel Pribadi",
                    title = a.title,
                    snippet = a.subtitle.ifBlank { RichTextCodec.toPlainText(a.body).take(120) }
                )
            )
        }
    }
    return pool[Random.nextInt(pool.size)]
}

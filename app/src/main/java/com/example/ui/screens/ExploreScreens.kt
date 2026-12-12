package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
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
    ALL("Semua"),
    COSMOS("Kosmos"),
    LITERARY("Sastra")
}

@Composable
fun ExploreScreen(
    state: UniverseUiState,
    onOpenTopic: (String) -> Unit,
    onOpenJournal: (Long) -> Unit,
    onOpenArticle: (Long) -> Unit,
    onOpenBrowser: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var universeFilter by remember { mutableStateOf(ExploreUniverseFilter.COSMOS) }
    var searchQuery by remember { mutableStateOf("") }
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

    val isLiteraryTheme = universeFilter == ExploreUniverseFilter.LITERARY
    val themeBackdropColor = if (isLiteraryTheme) Color(0xFF120D18) else Color(0xFF060B14)
    val themeAccentColor = if (isLiteraryTheme) Color(0xFFF5C77E) else Color(0xFF7DD3FC)
    val searchPlaceholder = when (universeFilter) {
        ExploreUniverseFilter.COSMOS -> "Cari planet, nebula, atau galaksi..."
        ExploreUniverseFilter.LITERARY -> "Cari sastra, puisi, atau filsafat..."
        ExploreUniverseFilter.ALL -> "Cari planet, tata surya, atau sastra..."
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { displayedTopics.size.coerceAtLeast(1) }
    )
    val thumbListState = rememberLazyListState()

    LaunchedEffect(displayedTopics.size, universeFilter, searchQuery) {
        if (displayedTopics.isNotEmpty() && pagerState.currentPage >= displayedTopics.size) {
            pagerState.scrollToPage(0)
        }
    }

    val activeIndex = pagerState.currentPage.coerceIn(0, (displayedTopics.size - 1).coerceAtLeast(0))
    LaunchedEffect(activeIndex, displayedTopics.size) {
        if (displayedTopics.isNotEmpty()) {
            thumbListState.animateScrollToItem(activeIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(themeBackdropColor)
            .testTag("explore_screen")
    ) {
        if (displayedTopics.isEmpty()) {
            // Empty search result -> instant Web Knowledge Browser launch
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = if (isLiteraryTheme) {
                                listOf(Color(0xFF1F1629), Color(0xFF281D2B), Color(0xFF120D18))
                            } else {
                                listOf(Color(0xFF0A1424), Color(0xFF12233A), Color(0xFF060B14))
                            }
                        )
                    )
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = (if (isLiteraryTheme) Color(0xFF1D1626) else Color(0xFF0F1B2E)).copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (isLiteraryTheme) Icons.Outlined.MenuBook else Icons.Outlined.TravelExplore,
                            contentDescription = "Cari di web",
                            tint = themeAccentColor,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Topik “${searchQuery.trim()}” belum ada di katalog ${universeFilter.label}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Buka langsung di Browser Ilmu Persuari untuk menjelajahi artikel dan referensi dari web.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = { onOpenBrowser(searchQuery.trim()) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = themeAccentColor,
                                contentColor = Color(0xFF0F141D)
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
            // Full-bleed interactive world stage
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("explore_hero_pager")
            ) { pageIdx ->
                val topic = displayedTopics.getOrNull(pageIdx) ?: return@HorizontalPager
                ExploreFullBleedTopicStage(
                    topic = topic,
                    onOpenTopic = { onOpenTopic(topic.id) },
                    onOpenBrowser = { onOpenBrowser(topic.title) }
                )
            }
        }

        // Top Floating Frosted Search Pill + Compact Filter Strip
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExploreFloatingSearchBar(
                query = searchQuery,
                placeholder = searchPlaceholder,
                accentColor = themeAccentColor,
                onQueryChange = { searchQuery = it },
                onSubmitBrowser = {
                    keyboard?.hide()
                    onOpenBrowser(searchQuery.trim())
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExploreUniverseFilter.entries.forEach { filter ->
                    val selected = universeFilter == filter
                    ExploreFrostedChip(
                        label = filter.label,
                        selected = selected,
                        accentColor = when (filter) {
                            ExploreUniverseFilter.LITERARY -> Color(0xFFF5C77E)
                            ExploreUniverseFilter.COSMOS -> Color(0xFF7DD3FC)
                            ExploreUniverseFilter.ALL -> Color.White
                        },
                        onClick = {
                            universeFilter = filter
                            searchQuery = ""
                            scope.launch { pagerState.scrollToPage(0) }
                        }
                    )
                }

                Spacer(Modifier.width(2.dp))

                Surface(
                    onClick = { randomDiscoveryBanner = pickRandomDiscovery(state, universeFilter) },
                    shape = CircleShape,
                    color = (if (isLiteraryTheme) Color(0xFF1D1528) else Color(0xFF0E1B2A)).copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, themeAccentColor.copy(alpha = 0.56f)),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("random_discovery_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Temuan acak",
                            tint = themeAccentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Temuan Acak",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }
            }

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
                        shape = RoundedCornerShape(20.dp),
                        color = (if (isLiteraryTheme) Color(0xFF1B1424) else Color(0xFF0E1B2C)).copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "TEMUAN ACAK • ${discovery.badge.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF7DD3FC)
                                )
                                Text(
                                    text = discovery.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = discovery.snippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { randomDiscoveryBanner = null },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Tutup temuan acak",
                                    tint = Color.White.copy(alpha = 0.75f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Interactive Thumbnail Strip synced with HorizontalPager
        if (displayedTopics.isNotEmpty()) {
            LazyRow(
                state = thumbListState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp)
                    .testTag("explore_thumbnail_strip"),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(
                    items = displayedTopics,
                    key = { _, topic -> topic.id }
                ) { idx, topic ->
                    val isSelected = idx == activeIndex
                    ExploreBottomThumbnailCard(
                        topic = topic,
                        selected = isSelected,
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreFloatingSearchBar(
    query: String,
    placeholder: String,
    accentColor: Color,
    onQueryChange: (String) -> Unit,
    onSubmitBrowser: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF14181F).copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Cari topik",
                tint = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(accentColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitBrowser() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_browser_input")
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Hapus pencarian",
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Surface(
                onClick = onSubmitBrowser,
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.16f),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("explore_open_browser_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Public,
                        contentDescription = "Buka browser",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Web",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ExploreFrostedChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) {
            accentColor.copy(alpha = 0.24f)
        } else {
            Color(0xFF0E1624).copy(alpha = 0.56f)
        },
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.8.dp,
            color = if (selected) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.24f)
        ),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .testTag("explore_filter_${label.lowercase()}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = Color.White
            )
        }
    }
}

@Composable
private fun ExploreFullBleedTopicStage(
    topic: ExploreTopic,
    onOpenTopic: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    val accent = remember(topic.accentColorHex) { parseTopicAccentColor(topic.accentColorHex) }
    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed verified NASA / Wikimedia Commons web image with cosmic vector fallback
        if (topic.imageUrl.isNotBlank()) {
            BoundedAsyncImage(
                model = topic.imageUrl,
                contentDescription = topic.title,
                contentScale = ContentScale.Crop,
                maxDecodePx = 1080,
                modifier = Modifier.fillMaxSize(),
                fallbackContent = {
                    ExploreTopicFallbackArtwork(topic = topic, modifier = Modifier.fillMaxSize())
                }
            )
        } else {
            ExploreTopicFallbackArtwork(topic = topic, modifier = Modifier.fillMaxSize())
        }

        // Top + lower vignette gradient scrim for editorial legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x88050A12),
                        0.28f to Color(0x18050A12),
                        0.55f to Color(0x66050A12),
                        0.78f to Color(0xD8050A12),
                        1.0f to Color(0xFA04080F)
                    )
                )
        )

        // Lower Editorial Content Block (positioned cleanly above the bottom thumbnail strip)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Frosted category pill badge matching screenshot style
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF151C26).copy(alpha = 0.72f),
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = topicCategoryIcon(topic),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = topic.category,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.94f)
                    )
                    if (topic.yearLabel.isNotBlank()) {
                        Text(
                            text = "• ${topic.yearLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            // Bold headline
            Text(
                text = topic.title,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 31.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Crisp editorial summary
            Text(
                text = topic.body,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 20.5.sp
                ),
                color = Color.White.copy(alpha = 0.86f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            // Action pills for deep reading & web exploration
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenTopic,
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = 0.92f),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("explore_read_detail_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Baca Selengkapnya",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF07131E)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color(0xFF07131E),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    onClick = onOpenBrowser,
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.34f)),
                    modifier = Modifier.heightIn(min = 42.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Jelajah Web",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreBottomThumbnailCard(
    topic: ExploreTopic,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 0.96f,
        label = "explore_thumb_scale"
    )
    val accent = remember(topic.accentColorHex) { parseTopicAccentColor(topic.accentColorHex) }
    val shape = RoundedCornerShape(14.dp)

    Surface(
        onClick = onClick,
        shape = shape,
        color = Color(0xFF111A27),
        border = BorderStroke(
            width = if (selected) 2.dp else 0.9.dp,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.28f)
        ),
        modifier = Modifier
            .width(84.dp)
            .height(58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("explore_thumb_${topic.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (topic.imageUrl.isNotBlank()) {
                BoundedAsyncImage(
                    model = topic.imageUrl,
                    contentDescription = topic.title,
                    contentScale = ContentScale.Crop,
                    maxDecodePx = 256,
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

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xCC060C16)
                            )
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (selected) accent else Color.Transparent)
            )

            Text(
                text = topic.title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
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
            if (isLiterary) Color(0xFF150E1E) else Color(0xFF070F1B)
        )
    ) {
        if (isLiterary) {
            // Literary & Philosophy theme fallback: warm lamp-lit grand archive & open manuscript
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF241831), Color(0xFF191220), Color(0xFF0E0A14))
                )
            )
            val centerX = size.width * 0.50f
            val centerY = size.height * (if (compact) 0.48f else 0.37f)
            val glowRadius = minOf(size.width, size.height) * (if (compact) 0.60f else 0.45f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.36f), Color(0x22EAB676), Color.Transparent),
                    center = Offset(centerX, centerY),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(centerX, centerY)
            )

            // Architectural library arch silhouette behind the open book
            val archW = minOf(size.width, size.height) * (if (compact) 0.52f else 0.46f)
            val archH = archW * 1.18f
            drawOval(
                color = Color.White.copy(alpha = 0.08f),
                topLeft = Offset(centerX - archW * 0.5f, centerY - archH * 0.56f),
                size = androidx.compose.ui.geometry.Size(archW, archH),
                style = Stroke(width = if (compact) 1.6f else 3f)
            )

            // Open illustrated manuscript book silhouette
            val bookW = minOf(size.width, size.height) * (if (compact) 0.44f else 0.36f)
            val bookH = bookW * 0.62f
            val leftPage = androidx.compose.ui.graphics.Path().apply {
                moveTo(centerX, centerY + bookH * 0.42f)
                cubicTo(
                    centerX - bookW * 0.25f, centerY + bookH * 0.25f,
                    centerX - bookW * 0.45f, centerY + bookH * 0.35f,
                    centerX - bookW * 0.52f, centerY + bookH * 0.28f
                )
                lineTo(centerX - bookW * 0.48f, centerY - bookH * 0.32f)
                cubicTo(
                    centerX - bookW * 0.28f, centerY - bookH * 0.26f,
                    centerX - bookW * 0.12f, centerY - bookH * 0.34f,
                    centerX, centerY - bookH * 0.22f
                )
                close()
            }
            val rightPage = androidx.compose.ui.graphics.Path().apply {
                moveTo(centerX, centerY + bookH * 0.42f)
                cubicTo(
                    centerX + bookW * 0.25f, centerY + bookH * 0.25f,
                    centerX + bookW * 0.45f, centerY + bookH * 0.35f,
                    centerX + bookW * 0.52f, centerY + bookH * 0.28f
                )
                lineTo(centerX + bookW * 0.48f, centerY - bookH * 0.32f)
                cubicTo(
                    centerX + bookW * 0.28f, centerY - bookH * 0.26f,
                    centerX + bookW * 0.12f, centerY - bookH * 0.34f,
                    centerX, centerY - bookH * 0.22f
                )
                close()
            }
            drawPath(
                path = leftPage,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFF6E7CA).copy(alpha = 0.22f), accent.copy(alpha = 0.28f))
                )
            )
            drawPath(
                path = rightPage,
                brush = Brush.linearGradient(
                    colors = listOf(accent.copy(alpha = 0.32f), Color(0xFFF6E7CA).copy(alpha = 0.18f))
                )
            )
            drawPath(path = leftPage, color = accent.copy(alpha = 0.72f), style = Stroke(width = if (compact) 1.5f else 2.5f))
            drawPath(path = rightPage, color = accent.copy(alpha = 0.72f), style = Stroke(width = if (compact) 1.5f else 2.5f))

            // Warm ink / candlelight motes instead of cosmic planets
            val rng = Random(topic.id.hashCode())
            val moteCount = if (compact) 10 else 28
            repeat(moteCount) {
                val mx = rng.nextFloat() * size.width
                val my = rng.nextFloat() * size.height * 0.72f
                val r = (if (compact) 1.2f else 2.4f) * (0.4f + rng.nextFloat() * 0.8f)
                drawCircle(
                    color = accent.copy(alpha = 0.25f + rng.nextFloat() * 0.45f),
                    radius = r,
                    center = Offset(mx, my)
                )
            }
        } else {
            // Cosmos theme fallback: deep space nebula, stars, and ringed/radiant planet
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF183654), Color(0xFF0A1626), Color(0xFF050A12))
                )
            )

            val starCount = if (compact) 14 else 42
            val rng = Random(topic.id.hashCode())
            repeat(starCount) {
                val sx = rng.nextFloat() * size.width
                val sy = rng.nextFloat() * size.height * 0.72f
                val r = (if (compact) 1.2f else 2.2f) * (0.4f + rng.nextFloat() * 0.8f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f + rng.nextFloat() * 0.55f),
                    radius = r,
                    center = Offset(sx, sy)
                )
            }

            val cx = size.width * 0.52f
            val cy = size.height * (if (compact) 0.48f else 0.36f)
            val planetRadius = minOf(size.width, size.height) * (if (compact) 0.28f else 0.23f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.48f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = planetRadius * 2.2f
                ),
                radius = planetRadius * 2.2f,
                center = Offset(cx, cy)
            )

            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(accent, Color(0xFF0C1A2A)),
                    start = Offset(cx - planetRadius, cy - planetRadius),
                    end = Offset(cx + planetRadius, cy + planetRadius)
                ),
                radius = planetRadius,
                center = Offset(cx, cy)
            )

            if (topic.id.contains("j1407") || topic.category.contains("Ring", ignoreCase = true) || topic.id.contains("planet")) {
                rotate(degrees = -16f, pivot = Offset(cx, cy)) {
                    drawOval(
                        color = accent.copy(alpha = 0.65f),
                        topLeft = Offset(cx - planetRadius * 1.9f, cy - planetRadius * 0.36f),
                        size = androidx.compose.ui.geometry.Size(planetRadius * 3.8f, planetRadius * 0.72f),
                        style = Stroke(width = if (compact) 2f else 5f)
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

    ReflectAtmosphereBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            ReflectTopBar(
                title = topic?.category ?: "Eksplorasi",
                onBack = onBack,
                useLightHeroInk = true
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
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, uColors.reflectGlassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp)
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
                                            colors = listOf(Color.Transparent, Color(0xAA06101B))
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

                    ReflectGlassCard(strong = true) {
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

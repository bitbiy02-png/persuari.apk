package com.example.ui.screens.iman

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.iman.IslamicLearningAlgorithm
import com.example.data.iman.IslamicLearningCatalog
import com.example.data.iman.IslamicLearningCategory
import com.example.data.iman.IslamicLearningTopic
import com.example.data.iman.QuranSurahCatalog
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.TerracottaSoft
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun BelajarIslamGalleryRouteEntry(
    initialTopicId: String? = null,
    onBack: () -> Unit,
    onAskLunariAboutTopic: (title: String, reference: String) -> Unit,
    onOpenQuranExplore: () -> Unit = onBack
) {
    val palette = rememberImanPalette()
    BelajarIslamScreen(
        palette = palette,
        onBack = onBack,
        onAskLunariAboutTopic = onAskLunariAboutTopic,
        initialTopicId = initialTopicId,
        onOpenQuranSurah = { _ -> onOpenQuranExplore() }
    )
}

@Composable
internal fun BelajarIslamScreen(
    palette: ImanPalette,
    onBack: () -> Unit,
    onAskLunariAboutTopic: (title: String, reference: String) -> Unit,
    initialCategory: IslamicLearningCategory? = null,
    initialTopicId: String? = null,
    onOpenQuranSurah: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var openedTopic by remember(initialTopicId) {
        mutableStateOf(initialTopicId?.let { IslamicLearningCatalog.byId(it) })
    }
    var readIds by remember { mutableStateOf(IslamicLearningAlgorithm.readTopicIds(context)) }
    var bookmarkIds by remember { mutableStateOf(IslamicLearningAlgorithm.bookmarkTopicIds(context)) }
    var shuffleOffset by remember { mutableIntStateOf(IslamicLearningAlgorithm.shuffleOffset(context)) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var filterBookmarksOnly by remember { mutableStateOf(false) }
    var justMarkedReadTopicId by remember { mutableStateOf<String?>(null) }
    var shouldScrollToFreshTop by remember { mutableStateOf(false) }

    // 3D card expand transition matching SpatialWritingGalleryScreen
    var expandingTopic by remember { mutableStateOf<IslamicLearningTopic?>(null) }

    val timeWindow = remember(shuffleOffset) { IslamicLearningAlgorithm.currentTimeWindow() }

    val topics = remember(selectedCategory, readIds, bookmarkIds, shuffleOffset, searchQuery, filterBookmarksOnly) {
        val ranked = IslamicLearningAlgorithm.rankTopics(
            allTopics = IslamicLearningCatalog.topics,
            readIds = readIds,
            manualOffset = shuffleOffset,
            categoryFilter = selectedCategory
        )
        val q = searchQuery.trim().lowercase()
        ranked.filter { topic ->
            (!filterBookmarksOnly || bookmarkIds.contains(topic.id)) &&
                (q.isBlank() ||
                    topic.title.lowercase().contains(q) ||
                    topic.summary.lowercase().contains(q) ||
                    topic.reference.lowercase().contains(q) ||
                    topic.category.label.lowercase().contains(q))
        }
    }

    if (openedTopic != null) {
        val topic = openedTopic!!
        val closeReaderAndRotate: () -> Unit = {
            if (justMarkedReadTopicId == topic.id) {
                shuffleOffset = IslamicLearningAlgorithm.advanceShuffle(context)
                shouldScrollToFreshTop = true
                justMarkedReadTopicId = null
            }
            if (initialTopicId != null && topics.size <= 1) {
                onBack()
            } else {
                openedTopic = null
            }
        }
        BackHandler { closeReaderAndRotate() }
        BelajarIslamDetailReader(
            topic = topic,
            isRead = readIds.contains(topic.id),
            isBookmarked = bookmarkIds.contains(topic.id),
            palette = palette,
            onBack = closeReaderAndRotate,
            onMarkRead = {
                readIds = IslamicLearningAlgorithm.markTopicRead(context, topic.id)
                justMarkedReadTopicId = topic.id
            },
            onToggleBookmark = {
                bookmarkIds = IslamicLearningAlgorithm.toggleBookmark(context, topic.id)
            },
            onOpenSurah = onOpenQuranSurah,
            onAskLunari = { onAskLunariAboutTopic(topic.title, topic.reference) }
        )
        return
    }

    // 3D Entrance animation matching SpatialWritingGalleryScreen
    val enterRotationY = remember { Animatable(-20f) }
    val enterScale = remember { Animatable(0.88f) }
    val enterAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { enterAlpha.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) }
        launch {
            enterScale.animateTo(
                1f,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            enterRotationY.animateTo(
                0f,
                spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val pagerState = rememberPagerState(pageCount = { topics.size.coerceAtLeast(1) })
    val scope = rememberCoroutineScope()

    LaunchedEffect(selectedCategory, shuffleOffset, topics.size, shouldScrollToFreshTop) {
        if (shouldScrollToFreshTop || pagerState.currentPage >= topics.size.coerceAtLeast(1)) {
            pagerState.scrollToPage(0)
            shouldScrollToFreshTop = false
        }
    }

    val activeTopic = topics.getOrNull(pagerState.currentPage)
    val canPrev = topics.size > 1 && pagerState.currentPage > 0
    val canNext = topics.size > 1 && pagerState.currentPage < topics.lastIndex

    val triggerOpenTopic: (IslamicLearningTopic) -> Unit = { topic ->
        if (expandingTopic == null) {
            expandingTopic = topic
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("belajar_islam_screen")
    ) {
        // Warm Atmospheric Museum Backdrop inspired by SpatialWritingGalleryScreen
        ImanMuseumBackdrop(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(8.dp))

            // Floating Dark Frosted Glass Header Pill
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xCC332E2A),
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.28f)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("iman_back_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = "Galeri Islam 3D",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${timeWindow.label} • ${topics.size} materi",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { showSearchBar = !showSearchBar },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("belajar_search_toggle")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (showSearchBar) 0.28f else 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Cari materi",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            shuffleOffset = IslamicLearningAlgorithm.advanceShuffle(context)
                            scope.launch { pagerState.animateScrollToPage(0) }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("belajar_shuffle_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Putar ulang rekomendasi",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { filterBookmarksOnly = !filterBookmarksOnly },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("belajar_bookmark_filter")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filterBookmarksOnly) Color(0xFF6B8FD1).copy(alpha = 0.85f)
                                    else Color.White.copy(alpha = 0.10f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (filterBookmarksOnly) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Filter simpanan",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Horizontal Glass Category Chips: Untuk Kamu | Hadis | Al-Qur'an | Akidah | Fikih | ...
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ImanGalleryCategoryChip(
                    label = "Untuk Kamu",
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    testTag = "belajar_cat_all"
                )
                IslamicLearningCategory.entries.forEach { cat ->
                    ImanGalleryCategoryChip(
                        label = cat.label,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        testTag = "belajar_cat_${cat.name.lowercase()}"
                    )
                }
            }

            // Expandable Frosted Search Bar
            AnimatedVisibility(visible = showSearchBar) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC2A2622),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f))
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Cari hadis, surah, akidah, fikih...",
                                color = Color.White.copy(alpha = 0.6f)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.75f)
                            )
                        },
                        trailingIcon = {
                            IconButton(onClick = {
                                searchQuery = ""
                                showSearchBar = false
                            }) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Tutup pencarian",
                                    tint = Color.White.copy(alpha = 0.75f)
                                )
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            cursorColor = Color(0xFF9AC5F4)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("belajar_search_input")
                    )
                }
            }

            // Main 3D Carousel Stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer {
                        rotationY = enterRotationY.value
                        scaleX = enterScale.value
                        scaleY = enterScale.value
                        alpha = enterAlpha.value
                        cameraDistance = 16f * density
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    },
                contentAlignment = Alignment.Center
            ) {
                if (topics.isEmpty()) {
                    ImanEmptyGalleryStage(
                        hasFilter = filterBookmarksOnly || searchQuery.isNotBlank(),
                        onClearFilter = {
                            filterBookmarksOnly = false
                            searchQuery = ""
                            selectedCategory = null
                        }
                    )
                } else {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 40.dp),
                        beyondViewportPageCount = 1,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("belajar_3d_pager")
                    ) { page ->
                        val topic = topics.getOrNull(page) ?: return@HorizontalPager
                        val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        val absOffset = abs(pageOffset).coerceIn(0f, 3f)
                        val isCenter = absOffset < 0.35f

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(12f - absOffset)
                                .graphicsLayer {
                                    scaleX = (1f - 0.13f * absOffset).coerceAtLeast(0.66f)
                                    scaleY = (1f - 0.10f * absOffset).coerceAtLeast(0.70f)
                                    rotationY = (-pageOffset * 18f).coerceIn(-28f, 28f)
                                    translationX = pageOffset * -28.dp.toPx()
                                    alpha = (1f - 0.24f * absOffset).coerceIn(0.32f, 1f)
                                    cameraDistance = 14f * density
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            ImanHeroGalleryCard(
                                topic = topic,
                                isCenter = isCenter,
                                isRead = readIds.contains(topic.id),
                                isBookmarked = bookmarkIds.contains(topic.id),
                                onOpen = { triggerOpenTopic(topic) },
                                onToggleBookmark = {
                                    bookmarkIds = IslamicLearningAlgorithm.toggleBookmark(context, topic.id)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(0.84f)
                            )
                        }
                    }
                }
            }

            // Bottom Floating Glass Navigation Capsule
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xCC332E2A),
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.28f)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (canPrev) {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = pagerState.currentPage - 1,
                                        animationSpec = tween(380, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        },
                        enabled = canPrev,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("belajar_scroll_left")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (canPrev) 0.18f else 0.06f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Geser ke kiri",
                                tint = if (canPrev) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable(enabled = activeTopic != null) {
                                activeTopic?.let { triggerOpenTopic(it) }
                            }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = activeTopic?.title ?: "Materi Kosong",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (activeTopic != null) {
                                "${pagerState.currentPage + 1} / ${topics.size} • ${activeTopic.category.label} • ${activeTopic.estimatedMinutes} mnt"
                            } else {
                                "Coba ubah filter atau kata kunci"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            if (canNext) {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = pagerState.currentPage + 1,
                                        animationSpec = tween(380, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        },
                        enabled = canNext,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("belajar_scroll_right")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (canNext) 0.18f else 0.06f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Geser ke kanan",
                                tint = if (canNext) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Page indicator pills
            if (topics.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val maxDots = topics.size.coerceAtMost(7)
                    val activeDot = if (topics.size <= 7) {
                        pagerState.currentPage
                    } else {
                        ((pagerState.currentPage.toFloat() / (topics.size - 1).coerceAtLeast(1)) * 6).toInt()
                    }
                    repeat(maxDots) { idx ->
                        val active = idx == activeDot
                        Box(
                            modifier = Modifier
                                .width(if (active) 20.dp else 6.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.32f))
                        )
                    }
                }
            }
        }

        // 3D Expand Opening Overlay when opening a card
        expandingTopic?.let { topic ->
            ImanTopicExpandOverlay(
                topic = topic,
                onAnimationFinished = {
                    expandingTopic = null
                    openedTopic = topic
                }
            )
        }
    }
}

@Composable
private fun ImanGalleryCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) Color(0xFFFFF176) else Color(0x992D2925),
        border = BorderStroke(
            0.8.dp,
            if (selected) Color.Transparent else Color.White.copy(alpha = 0.24f)
        ),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) Color(0xFF1F242B) else Color.White.copy(alpha = 0.86f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ImanHeroGalleryCard(
    topic: IslamicLearningTopic,
    isCenter: Boolean,
    isRead: Boolean,
    isBookmarked: Boolean,
    onOpen: () -> Unit,
    onToggleBookmark: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .shadow(elevation = if (isCenter) 18.dp else 6.dp, shape = RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .clickable(enabled = isCenter) { onOpen() }
            .testTag("belajar_topic_${topic.id}"),
        shape = RoundedCornerShape(26.dp),
        color = Color(0xD92B2825),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.16f)
                )
            )
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Minimalist Islamic Architectural Canvas Half
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.54f)
            ) {
                IslamicGalleryArtworkCanvas(
                    category = topic.category,
                    paletteIndex = topic.artPaletteIndex,
                    modifier = Modifier.fillMaxSize()
                )

                // Soft atmospheric vignette into glass text panel
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.22f),
                                    Color.Transparent,
                                    Color(0xD9262320)
                                )
                            )
                        )
                )

                // Top Pill Overlay Row: [Category]   [⤢ Baca]   [Bookmark]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.42f),
                        border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = topic.category.label,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.3.sp),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.24f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(enabled = isCenter) { onOpen() }
                            .testTag("belajar_card_expand_${topic.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.OpenInFull,
                                contentDescription = "Baca materi",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Baca",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }

                    IconButton(
                        onClick = { if (isCenter) onToggleBookmark() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.40f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Simpan materi",
                                tint = if (isBookmarked) Color(0xFFFFE082) else Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                // Bottom-left quiet metadata badge on artwork
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (topic.badgeHint.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.36f)
                        ) {
                            Text(
                                text = topic.badgeHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (isRead) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF3E7262).copy(alpha = 0.85f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = "Sudah dibaca",
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Dibaca",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Frosted Dark Editorial Glass Info Half
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.46f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xE6282522),
                                Color(0xF21E1C1A)
                            )
                        )
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 19.sp,
                            lineHeight = 24.sp
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = topic.summary,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 20.sp
                        ),
                        color = Color(0xFFE7E2D9),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = topic.reference,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (topic.linkedSurah > 0) {
                                "${topic.estimatedMinutes} mnt • Surah ${topic.linkedSurah}"
                            } else {
                                "${topic.estimatedMinutes} menit baca"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.56f)
                        )
                        Text(
                            text = "Ketuk untuk baca →",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TerracottaSoft
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BelajarIslamDetailReader(
    topic: IslamicLearningTopic,
    isRead: Boolean,
    isBookmarked: Boolean,
    palette: ImanPalette,
    onBack: () -> Unit,
    onMarkRead: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenSurah: (Int) -> Unit,
    onAskLunari: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("belajar_islam_detail_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ImanSubScreenHeader(
                title = topic.category.label,
                subtitle = "${topic.estimatedMinutes} menit baca • Ruang Iman",
                palette = palette,
                onBack = onBack,
                trailing = {
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Simpan materi",
                            tint = if (isBookmarked) palette.accentBlue else palette.inkPrimary
                        )
                    }
                }
            )
        }

        // Architectural Hero Banner Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                IslamicGalleryArtworkCanvas(
                    category = topic.category,
                    paletteIndex = topic.artPaletteIndex,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.16f), Color.Black.copy(alpha = 0.62f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (topic.badgeHint.isNotBlank()) {
                        Text(
                            text = topic.badgeHint.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 28.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = palette.ivoryCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = topic.summary,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 22.sp
                        ),
                        color = palette.accentBlue
                    )
                    HorizontalDivider(color = palette.cardBorder)
                    Text(
                        text = topic.content,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            lineHeight = 24.sp
                        ),
                        color = palette.inkPrimary
                    )
                }
            }
        }

        if (topic.linkedSurah in 1..114) {
            val surah = QuranSurahCatalog.byNumber(topic.linkedSurah)
            item {
                Surface(
                    onClick = { onOpenSurah(topic.linkedSurah) },
                    shape = RoundedCornerShape(18.dp),
                    color = palette.blueCard,
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("belajar_open_linked_surah_button")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = palette.accentBlue,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Buka Surah Terkait",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.accentBlue
                            )
                            Text(
                                text = "QS. ${surah.latinName} (${surah.number}) • ${surah.indonesianMeaning}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.inkPrimary
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Buka surah",
                            tint = palette.accentBlue
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.lavenderCard,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Referensi & Catatan Sumber",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.inkPrimary
                    )
                    Text(
                        text = topic.reference,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkPrimary
                    )
                    if (topic.sourceNote.isNotBlank()) {
                        Text(
                            text = topic.sourceNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onMarkRead,
                enabled = !isRead,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, if (isRead) palette.cardBorder else palette.accentBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("belajar_mark_read_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (isRead) palette.inkSecondary else palette.accentBlue
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isRead) "Sudah selesai dibaca" else "Tandai Selesai Dibaca",
                    color = if (isRead) palette.inkSecondary else palette.accentBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        item {
            Button(
                onClick = onAskLunari,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accentLavender,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("belajar_ask_lunari_button")
            ) {
                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Tanya Lunari tentang materi ini", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ImanEmptyGalleryStage(
    hasFilter: Boolean,
    onClearFilter: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 42.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.66f),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xDD2A2724),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.36f)),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.MenuBook,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (hasFilter) "Tidak ada materi yang cocok" else "Belum ada materi",
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = PlayfairDisplayFamily),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Coba ubah kata kunci pencarian atau pilih kategori lain.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onClearFilter,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF1E2228)
                    )
                ) {
                    Text("Tampilkan Semua")
                }
            }
        }
    }
}

@Composable
private fun ImanTopicExpandOverlay(
    topic: IslamicLearningTopic,
    onAnimationFinished: () -> Unit
) {
    val currentOnDone by rememberUpdatedState(onAnimationFinished)
    val rotY = remember(topic.id) { Animatable(0f) }
    val scale = remember(topic.id) { Animatable(0.92f) }
    val alpha = remember(topic.id) { Animatable(0.25f) }

    LaunchedEffect(topic.id) {
        launch { alpha.animateTo(0.85f, tween(160)) }
        launch { scale.animateTo(1.10f, tween(170, easing = FastOutSlowInEasing)) }
        rotY.animateTo(-16f, tween(170, easing = FastOutSlowInEasing))
        currentOnDone()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = alpha.value * 0.6f))
            .zIndex(50f),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .fillMaxHeight(0.60f)
                .graphicsLayer {
                    rotationY = rotY.value
                    scaleX = scale.value
                    scaleY = scale.value
                    cameraDistance = 14f * density
                },
            shape = RoundedCornerShape(26.dp),
            color = Color(0xEB262320),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                IslamicGalleryArtworkCanvas(
                    category = topic.category,
                    paletteIndex = topic.artPaletteIndex,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.36f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = PlayfairDisplayFamily),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ImanMuseumBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Warm atmospheric museum gallery tones matching SpatialWritingGalleryScreen
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF42434A),
                    Color(0xFF565864),
                    Color(0xFF44414B),
                    Color(0xFF28262C)
                )
            )
        )
        val wallHorizonY = h * 0.72f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0x331B1714),
                    Color(0x881D1A22)
                )
            ),
            topLeft = Offset(0f, wallHorizonY),
            size = Size(w, h - wallHorizonY)
        )
        // Perspective ceiling & gallery pilasters
        drawLine(
            color = Color.White.copy(alpha = 0.08f),
            start = Offset(0f, h * 0.14f),
            end = Offset(w * 0.25f, h * 0.22f),
            strokeWidth = 2f
        )
        drawLine(
            color = Color.White.copy(alpha = 0.08f),
            start = Offset(w, h * 0.14f),
            end = Offset(w * 0.75f, h * 0.22f),
            strokeWidth = 2f
        )
        drawLine(
            color = Color.White.copy(alpha = 0.07f),
            start = Offset(w * 0.18f, h * 0.20f),
            end = Offset(w * 0.18f, wallHorizonY),
            strokeWidth = 1.5f
        )
        drawLine(
            color = Color.White.copy(alpha = 0.07f),
            start = Offset(w * 0.82f, h * 0.20f),
            end = Offset(w * 0.82f, wallHorizonY),
            strokeWidth = 1.5f
        )
        // Soft radial studio spotlight behind center card
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x4DCAE0FA),
                    Color(0x16CAE0FA),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.44f),
                radius = w * 0.65f
            ),
            radius = w * 0.65f,
            center = Offset(w * 0.5f, h * 0.44f)
        )
    }
}

@Composable
private fun IslamicGalleryArtworkCanvas(
    category: IslamicLearningCategory,
    paletteIndex: Int,
    modifier: Modifier = Modifier
) {
    val palettes = remember {
        listOf(
            Triple(Color(0xFF1D3557), Color(0xFF457B9D), Color(0xFFE9C46A)), // Deep Indigo & Gold
            Triple(Color(0xFF283618), Color(0xFF52796F), Color(0xFFE9C46A)), // Sage Emerald & Brass
            Triple(Color(0xFF3E345A), Color(0xFF6B659E), Color(0xFFDCE4FA)), // Dusk Lavender & Pearl
            Triple(Color(0xFF3D2C2E), Color(0xFF8C5B65), Color(0xFFF2CC8F)), // Warm Plum & Sand
            Triple(Color(0xFF1E3A4C), Color(0xFF3E6B89), Color(0xFFA8DADC))  // Serene Slate Blue
        )
    }
    val (c1, c2, c3) = palettes[abs(paletteIndex + category.ordinal) % palettes.size]

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(c1, c2, c1.copy(alpha = 0.92f)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
        // Soft luminous radial glow upper right
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c3.copy(alpha = 0.55f), c3.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(w * 0.72f, h * 0.28f),
                radius = w * 0.36f
            ),
            radius = w * 0.36f,
            center = Offset(w * 0.72f, h * 0.28f)
        )
        // Subtle minimalist Islamic pointed arch silhouette
        val archPath = Path().apply {
            moveTo(w * 0.20f, h)
            lineTo(w * 0.20f, h * 0.54f)
            quadraticTo(w * 0.20f, h * 0.24f, w * 0.50f, h * 0.14f)
            quadraticTo(w * 0.80f, h * 0.24f, w * 0.80f, h * 0.54f)
            lineTo(w * 0.80f, h)
            close()
        }
        drawPath(
            path = archPath,
            color = Color.White.copy(alpha = 0.08f)
        )
        drawPath(
            path = archPath,
            color = c3.copy(alpha = 0.28f),
            style = Stroke(width = 2.2f)
        )
        // Inner delicate geometric ring
        drawCircle(
            color = Color.White.copy(alpha = 0.18f),
            radius = w * 0.16f,
            center = Offset(w * 0.50f, h * 0.44f),
            style = Stroke(width = 2.0f)
        )
        drawCircle(
            color = c3.copy(alpha = 0.22f),
            radius = w * 0.24f,
            center = Offset(w * 0.50f, h * 0.44f),
            style = Stroke(width = 1.4f)
        )
    }
}

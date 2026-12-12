package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.data.local.CollectionEntity
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.LocalUniverseAppearance
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.ThemeAtmosphereBackdrop
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

/**
 * Interactive 3D Scrapbook / Flipbook Viewer modeled after the attached Paper Store video:
 * - Matte slate-indigo stage with soft book cast shadow
 * - Cover-to-Open-Spread 3D transition
 * - Fanned stack of neighboring pages peeking left & right
 * - Swipeable HorizontalPager with 3D page-turn hinge & center spine fold
 * - Floating circular top pills & bottom floating action dock
 */
@Composable
fun MediaArchiveFlipbookExperience(
    items: List<MediaItemEntity>,
    collections: List<CollectionEntity>,
    archiveTitle: String,
    initialMediaId: Long? = null,
    startInCoverMode: Boolean = false,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onEditItem: (MediaItemEntity) -> Unit,
    onRequestDeleteItem: (MediaItemEntity) -> Unit,
    onAddNewMedia: () -> Unit,
    onSwitchToGrid: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onActiveItemChanged: (MediaItemEntity) -> Unit = {}
) {
    val uColors = LocalUniverseColors.current
    val appearance = LocalUniverseAppearance.current
    val reduceMotion = LocalReduceMotion.current
    val isVideoArchive = remember(items) { items.isNotEmpty() && items.all { it.type == MediaTypes.VIDEO } }
    val isPhotoArchive = remember(items) { items.isNotEmpty() && items.all { it.type == MediaTypes.PHOTO } }
    val enable3D = appearance.enablePageFlipAnimation && !reduceMotion && !isVideoArchive

    // 0 = Semua, 1 = Landscape, 2 = Portrait (only used for Photo Archive)
    var photoGroupFilter by remember(archiveTitle) { mutableIntStateOf(0) }
    val displayedItems = remember(items, isPhotoArchive, photoGroupFilter) {
        if (!isPhotoArchive || photoGroupFilter == 0) {
            items
        } else if (photoGroupFilter == 1) {
            items.filter { resolvePhotoOrientation(it) == MediaOrientation.LANDSCAPE }
        } else {
            items.filter { resolvePhotoOrientation(it) != MediaOrientation.LANDSCAPE }
        }
    }

    val initialIndex = remember(displayedItems, initialMediaId) {
        if (initialMediaId == null) 0
        else displayedItems.indexOfFirst { it.id == initialMediaId }.coerceAtLeast(0)
    }

    var isBookOpened by remember(initialMediaId, startInCoverMode, isVideoArchive) {
        mutableStateOf(isVideoArchive || !startInCoverMode)
    }
    var lightboxItem by remember { mutableStateOf<MediaItemEntity?>(null) }

    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { displayedItems.size.coerceAtLeast(1) }
    )
    val scope = rememberCoroutineScope()

    val currentItem = displayedItems.getOrNull(pagerState.currentPage)
    LaunchedEffect(currentItem?.id) {
        if (currentItem != null) {
            onActiveItemChanged(currentItem)
        }
    }

    // 3D opening reveal animation when launching straight into an item
    val openAnimScale = remember(initialMediaId) { Animatable(if (enable3D) 0.86f else 1f) }
    val openAnimRotY = remember(initialMediaId) { Animatable(if (enable3D) -22f else 0f) }
    val openAnimAlpha = remember(initialMediaId) { Animatable(0f) }

    LaunchedEffect(initialMediaId, isBookOpened) {
        openAnimAlpha.snapTo(0f)
        if (enable3D) {
            openAnimScale.snapTo(0.86f)
            openAnimRotY.snapTo(-22f)
        }
        launch { openAnimAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
        launch { openAnimScale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) }
        launch { openAnimRotY.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)) }
    }

    lightboxItem?.let { photo ->
        Dialog(
            onDismissRequest = { lightboxItem = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { lightboxItem = null }
            ) {
                LocalFileImage(
                    path = photo.filePath,
                    contentDescription = photo.title,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentScale = ContentScale.Fit
                )
                IconButton(
                    onClick = { lightboxItem = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup pratinjau penuh",
                        tint = Color.White
                    )
                }
            }
        }
    }

    ThemeAtmosphereBackdrop(
        modifier = Modifier
            .fillMaxSize()
            .testTag("media_archive_flipbook")
    ) {
        // Subtle studio book shadow cast onto the matte indigo desk
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val shadowPath = Path().apply {
                moveTo(w * 0.16f, h * 0.34f)
                lineTo(w * 0.86f, h * 0.34f)
                lineTo(w * 0.96f, h * 0.82f)
                lineTo(w * 0.24f, h * 0.82f)
                close()
            }
            drawPath(
                path = shadowPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.24f),
                        Color.Black.copy(alpha = 0.04f)
                    )
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar matching the video header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        FlipbookCircleButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            onClick = onBack,
                            testTag = "top_bar_back_button"
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FlipbookModePillIcon(
                                icon = Icons.Outlined.AutoStories,
                                selected = isBookOpened,
                                contentDescription = "Mode Buka Spread",
                                onClick = { isBookOpened = true }
                            )
                            FlipbookModePillIcon(
                                icon = if (onSwitchToGrid != null) Icons.Outlined.GridView else Icons.Outlined.MenuBook,
                                selected = !isBookOpened,
                                contentDescription = if (onSwitchToGrid != null) "Tampilan Grid" else "Tutup Sampul",
                                onClick = {
                                    if (onSwitchToGrid != null) onSwitchToGrid()
                                    else isBookOpened = false
                                }
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentItem != null) {
                        FlipbookCircleButton(
                            icon = if (currentItem.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorit",
                            tint = if (currentItem.isFavorite) Color(0xFFFF8370) else Color.White,
                            onClick = { onToggleFavorite(currentItem) },
                            testTag = "flipbook_favorite_btn"
                        )
                        FlipbookCircleButton(
                            icon = Icons.Outlined.Edit,
                            contentDescription = "Sunting metadata",
                            onClick = { onEditItem(currentItem) },
                            testTag = "edit_media_button"
                        )
                    }
                }
            }

            // Centered Album Header: "Arsip Foto 📎" + "13 Halaman"
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = currentItem?.let {
                            if (it.title.isNotBlank() && isBookOpened) it.title else archiveTitle
                        } ?: archiveTitle,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Outlined.AttachFile,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoStories,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (displayedItems.isEmpty()) {
                            "Belum ada foto di kelompok ini"
                        } else if (isBookOpened) {
                            "Halaman ${pagerState.currentPage + 1} dari ${displayedItems.size}  •  Geser untuk membalik"
                        } else {
                            "${displayedItems.size} Halaman  •  Ketuk sampul untuk membuka"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                if (isPhotoArchive && initialMediaId == null) {
                    val landscapeCount = remember(items) {
                        items.count { resolvePhotoOrientation(it) == MediaOrientation.LANDSCAPE }
                    }
                    val portraitCount = items.size - landscapeCount
                    Row(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0 to "Semua (${items.size})",
                            1 to "Landscape ($landscapeCount)",
                            2 to "Portrait ($portraitCount)"
                        ).forEach { (idx, label) ->
                            val selected = photoGroupFilter == idx
                            Surface(
                                modifier = Modifier.clickable {
                                    photoGroupFilter = idx
                                    scope.launch { pagerState.scrollToPage(0) }
                                },
                                shape = RoundedCornerShape(50),
                                color = if (selected) uColors.primary else Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) uColors.primary else Color.White.copy(alpha = 0.25f)
                                )
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Main Stage: Cover or Open 3D Fanned-Deck HorizontalPager
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = isBookOpened,
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(initialScale = 0.90f)) togetherWith
                            (fadeOut(tween(180)) + scaleOut(targetScale = 0.92f))
                    },
                    label = "flipbook_cover_spread_transition"
                ) { opened ->
                    if (displayedItems.isEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = "Kosong",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(38.dp)
                            )
                            Text(
                                text = "Belum ada foto di kelompok ini",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Button(
                                onClick = onAddNewMedia,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = uColors.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text("Unggah Foto")
                            }
                        }
                    } else if (!opened && currentItem != null) {
                        FlipbookCoverCard(
                            archiveTitle = archiveTitle,
                            pageCount = displayedItems.size,
                            coverItem = displayedItems.first(),
                            onOpenBook = { isBookOpened = true },
                            modifier = Modifier.graphicsLayer {
                                alpha = openAnimAlpha.value
                                scaleX = openAnimScale.value
                                scaleY = openAnimScale.value
                            }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = openAnimAlpha.value
                                    scaleX = openAnimScale.value
                                    scaleY = openAnimScale.value
                                    rotationY = openAnimRotY.value
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    cameraDistance = 18f * density
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = if (isVideoArchive) 1 else 3,
                                contentPadding = PaddingValues(horizontal = if (isVideoArchive) 16.dp else 22.dp),
                                pageSpacing = if (isVideoArchive) 14.dp else (-18).dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("flipbook_pager")
                            ) { page ->
                                val item = displayedItems.getOrNull(page) ?: return@HorizontalPager
                                val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                                val clampedOffset = rawOffset.coerceIn(-3f, 3f)
                                val absOffset = abs(clampedOffset)
                                val isCurrentPage = page == pagerState.currentPage

                                val colName = collections.firstOrNull { it.id == item.collectionId }?.title.orEmpty()

                                if (item.type == MediaTypes.VIDEO) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        StackedVideoArchiveSlide(
                                            item = item,
                                            pageNumber = page + 1,
                                            totalPages = displayedItems.size,
                                            collectionName = colName,
                                            isActivePage = isCurrentPage,
                                            onToggleFavorite = { onToggleFavorite(item) }
                                        )
                                    }
                                } else {
                                    val dimInfo = rememberImageDimensionInfo(item.filePath)
                                    val resolvedOrientation = resolvePhotoOrientation(item, dimInfo)
                                    val isLandscape = resolvedOrientation == MediaOrientation.LANDSCAPE

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .zIndex(20f - absOffset)
                                            .graphicsLayer {
                                                if (enable3D && !isLandscape) {
                                                    val scale = (1f - 0.068f * absOffset).coerceAtLeast(0.76f)
                                                    scaleX = scale
                                                    scaleY = scale
                                                    translationX = -clampedOffset * 26.dp.toPx()
                                                    translationY = absOffset * 5.dp.toPx()
                                                    rotationY = (-clampedOffset * 20f).coerceIn(-40f, 40f)
                                                    cameraDistance = 16f * density
                                                    alpha = (1f - absOffset * 0.14f).coerceIn(0.45f, 1f)
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isLandscape) {
                                            val landscapeAspect = dimInfo?.aspectRatio?.takeIf { it > 1.05f } ?: (16f / 9f)
                                            AdaptivePhotoArchiveCard(
                                                item = item,
                                                orientation = MediaOrientation.LANDSCAPE,
                                                aspectRatio = landscapeAspect,
                                                pageNumber = page + 1,
                                                totalPages = displayedItems.size,
                                                collectionName = colName,
                                                onImageClick = { lightboxItem = item },
                                                onToggleFavorite = { onToggleFavorite(item) },
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                                            )
                                        } else {
                                            FlipbookTwoPageSpread(
                                                item = item,
                                                pageNumber = page + 1,
                                                totalPages = displayedItems.size,
                                                collectionName = colName,
                                                isActivePage = isCurrentPage,
                                                pageTurnShadowFraction = absOffset.coerceIn(0f, 1f),
                                                onImageClick = { lightboxItem = item },
                                                onToggleFavorite = { onToggleFavorite(item) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Prev/Next & Page Dots when opened
            if (isBookOpened && displayedItems.size > 1) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = {
                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                            scope.launch { pagerState.animateScrollToPage(prev) }
                        },
                        enabled = pagerState.currentPage > 0,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("flipbook_prev_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronLeft,
                            contentDescription = "Halaman sebelumnya",
                            tint = Color.White.copy(alpha = if (pagerState.currentPage > 0) 0.9f else 0.3f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val maxDots = minOf(displayedItems.size, 8)
                        val startDot = (pagerState.currentPage - 3).coerceIn(0, (displayedItems.size - maxDots).coerceAtLeast(0))
                        for (i in startDot until (startDot + maxDots)) {
                            val active = i == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .width(if (active) 18.dp else 6.dp)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(if (active) Color.White else Color.White.copy(alpha = 0.35f))
                                    .clickable { scope.launch { pagerState.animateScrollToPage(i) } }
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val next = (pagerState.currentPage + 1).coerceAtMost(displayedItems.lastIndex)
                            scope.launch { pagerState.animateScrollToPage(next) }
                        },
                        enabled = pagerState.currentPage < displayedItems.lastIndex,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("flipbook_next_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Halaman berikutnya",
                            tint = Color.White.copy(alpha = if (pagerState.currentPage < displayedItems.lastIndex) 0.9f else 0.3f)
                        )
                    }
                }
            }

            // Bottom Floating Pill Dock matching video (`...`, fav/close, delete, `+`)
            Surface(
                modifier = Modifier.padding(bottom = 18.dp, top = 4.dp),
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlipbookDockActionIcon(
                        icon = Icons.Outlined.MoreHoriz,
                        contentDescription = "Detail & Sunting",
                        onClick = { if (currentItem != null) onEditItem(currentItem) }
                    )
                    FlipbookDockActionIcon(
                        icon = if (isBookOpened) Icons.Outlined.MenuBook else Icons.Outlined.AutoStories,
                        contentDescription = if (isBookOpened) "Tutup sampul" else "Buka halaman",
                        onClick = { isBookOpened = !isBookOpened }
                    )
                    FlipbookDockActionIcon(
                        icon = Icons.Outlined.Delete,
                        contentDescription = "Hapus item",
                        onClick = { if (currentItem != null) onRequestDeleteItem(currentItem) },
                        testTag = "delete_media_button"
                    )
                    FlipbookDockActionIcon(
                        icon = Icons.Filled.Add,
                        contentDescription = "Tambah media baru",
                        onClick = onAddNewMedia,
                        filled = true
                    )
                }
            }
        }
    }
}

@Composable
private fun FlipbookCoverCard(
    archiveTitle: String,
    pageCount: Int,
    coverItem: MediaItemEntity,
    onOpenBook: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val previewPath = if (coverItem.type == MediaTypes.VIDEO && coverItem.thumbnailPath.isNotBlank()) {
        coverItem.thumbnailPath
    } else {
        coverItem.filePath
    }
    Surface(
        modifier = modifier
            .width(268.dp)
            .height(384.dp)
            .shadow(22.dp, RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp, topStart = 6.dp, bottomStart = 6.dp))
            .clickable(onClick = onOpenBook)
            .testTag("flipbook_cover_card"),
        shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp, topStart = 6.dp, bottomStart = 6.dp),
        color = uColors.flipbookPaperBg,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val file = File(previewPath)
            if (file.exists()) {
                LocalFileImage(
                    path = previewPath,
                    contentDescription = archiveTitle,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xCC243547),
                                Color(0x661C2836),
                                Color(0xD91A222D)
                            )
                        )
                    )
            )
            // Left Spine Crease like a hardcover book
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(16.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.35f),
                                Color.Black.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        )
                    )
            )
            // Top-right open-spread button badge matching video 00:00
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp),
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.38f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoStories,
                    contentDescription = "Buka buku",
                    tint = Color.White,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(18.dp)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 26.dp, end = 18.dp, bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "KOLEKSI ARSIP • $pageCount HALAMAN",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        letterSpacing = 1.2.sp
                    ),
                    color = Color.White.copy(alpha = 0.80f)
                )
                Text(
                    text = archiveTitle,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
                Text(
                    text = "Ketuk sampul untuk membuka halaman & geser",
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = Color.White.copy(alpha = 0.86f)
                )
            }
        }
    }
}

@Composable
private fun FlipbookTwoPageSpread(
    item: MediaItemEntity,
    pageNumber: Int,
    totalPages: Int,
    collectionName: String,
    isActivePage: Boolean,
    pageTurnShadowFraction: Float,
    onImageClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val file = remember(item.filePath) { File(item.filePath) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 360.dp, max = 440.dp)
            .shadow(18.dp, RoundedCornerShape(18.dp))
            .testTag("photo_portrait_card"),
        shape = RoundedCornerShape(18.dp),
        color = uColors.flipbookPaperBg,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle lined notebook grid & paper tone across right half + center spine crease
            Canvas(modifier = Modifier.fillMaxSize()) {
                val midX = size.width * 0.5f
                drawRect(
                    color = uColors.flipbookPaperAltBg,
                    topLeft = Offset(midX, 0f),
                    size = androidx.compose.ui.geometry.Size(midX, size.height)
                )
                // Ruled lines on right half like the video's notebook pages
                val lineColor = uColors.flipbookPaperInk.copy(alpha = 0.06f)
                var y = 44.dp.toPx()
                while (y < size.height - 20.dp.toPx()) {
                    drawLine(
                        color = lineColor,
                        start = Offset(midX + 14.dp.toPx(), y),
                        end = Offset(size.width - 14.dp.toPx(), y),
                        strokeWidth = 1f
                    )
                    y += 24.dp.toPx()
                }
            }

            Row(modifier = Modifier.fillMaxSize()) {
                // LEFT SPREAD PAGE: Visual Photo or Live Video
                Box(
                    modifier = Modifier
                        .weight(1.12f)
                        .fillMaxHeight()
                        .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(enabled = item.type != MediaTypes.VIDEO, onClick = onImageClick),
                        shape = RoundedCornerShape(12.dp),
                        color = if (item.type == MediaTypes.VIDEO) Color.Black else uColors.cardSurface,
                        border = BorderStroke(1.dp, uColors.flipbookPaperInk.copy(alpha = 0.12f))
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (!file.exists()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BrokenImage,
                                        contentDescription = "Berkas tidak ditemukan",
                                        tint = uColors.inkMuted,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Berkas lokal tidak tersedia",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = uColors.inkMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                LocalFileImage(
                                    path = item.filePath,
                                    contentDescription = item.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp),
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.42f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ZoomOutMap,
                                        contentDescription = "Perbesar foto",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(6.dp)
                                            .size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Aesthetic scrapbook masking tape strip at top center
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-4).dp)
                            .width(46.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF9AC5AF).copy(alpha = 0.72f))
                    )
                }

                // RIGHT SPREAD PAGE: Editorial Scrapbook Story, Date & Tags
                Column(
                    modifier = Modifier
                        .weight(0.88f)
                        .fillMaxHeight()
                        .padding(start = 10.dp, end = 14.dp, top = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatShortDate(item.createdAt).uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 10.sp
                                ),
                                color = uColors.primary
                            )
                            Icon(
                                imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorit",
                                tint = if (item.isFavorite) uColors.primary else uColors.inkMuted,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable(onClick = onToggleFavorite)
                            )
                        }

                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                                lineHeight = 23.sp
                            ),
                            color = uColors.flipbookPaperInk,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (collectionName.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = uColors.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = collectionName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = uColors.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = item.description.ifBlank {
                                if (item.type == MediaTypes.VIDEO) {
                                    "Rekaman momen bergerak tersimpan rapi dalam arsip lokal."
                                } else {
                                    "Potret kenangan visual yang tersimpan di halaman arsip ini."
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                            color = uColors.flipbookPaperInk.copy(alpha = 0.78f)
                        )

                        if (item.tags.isNotBlank()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                item.tags.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                    .forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = uColors.flipbookPaperInk.copy(alpha = 0.08f)
                                        ) {
                                            Text(
                                                text = "#$tag",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                color = uColors.flipbookPaperInk.copy(alpha = 0.72f),
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (item.type == MediaTypes.VIDEO) "VIDEO" else "FOTO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 9.sp
                            ),
                            color = uColors.inkMuted
                        )
                        Text(
                            text = "$pageNumber / $totalPages",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp
                            ),
                            color = uColors.flipbookPaperInk.copy(alpha = 0.65f)
                        )
                    }
                }
            }

            // Center Book Spine Crease & Page-Turn Shadow Overlay
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight()
                    .width(20.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.14f + 0.12f * pageTurnShadowFraction),
                                Color.Black.copy(alpha = 0.05f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun FlipbookCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Surface(
        modifier = Modifier
            .size(40.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun FlipbookModePillIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) Color(0xFF283044) else Color.White,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun FlipbookDockActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    filled: Boolean = false,
    testTag: String? = null
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(CircleShape)
            .background(if (filled) Color.White else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (filled) Color(0xFF283044) else Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

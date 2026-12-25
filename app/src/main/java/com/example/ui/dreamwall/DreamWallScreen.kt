package com.example.ui.dreamwall

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.data.local.DreamStatuses
import com.example.data.local.DreamWallEntity
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class DreamSlotSpec(
    val xFraction: Float,
    val yDp: Float,
    val widthFraction: Float,
    val rotationDeg: Float
)

private val CuratedWallSlots = listOf(
    DreamSlotSpec(xFraction = 0.04f, yDp = 12f, widthFraction = 0.44f, rotationDeg = -4.2f),
    DreamSlotSpec(xFraction = 0.52f, yDp = 26f, widthFraction = 0.44f, rotationDeg = 3.5f),
    DreamSlotSpec(xFraction = 0.06f, yDp = 212f, widthFraction = 0.43f, rotationDeg = -2.8f),
    DreamSlotSpec(xFraction = 0.53f, yDp = 232f, widthFraction = 0.43f, rotationDeg = 2.6f),
    DreamSlotSpec(xFraction = 0.05f, yDp = 414f, widthFraction = 0.45f, rotationDeg = -1.9f),
    DreamSlotSpec(xFraction = 0.54f, yDp = 428f, widthFraction = 0.42f, rotationDeg = 4.1f)
)

@Composable
fun DreamWallScreen(
    items: List<DreamWallEntity>,
    onSaveItem: (
        id: Long,
        title: String,
        description: String,
        reason: String,
        personalNotes: String,
        paperType: String,
        targetTimeLabel: String,
        unlockDateMillis: Long,
        status: String,
        newPhotoUri: Uri?,
        removeExistingPhoto: Boolean,
        onSaved: (Long) -> Unit
    ) -> Unit,
    onChangeStatus: (Long, String) -> Unit,
    onDeleteItem: (Long, () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val nowMillis = remember { System.currentTimeMillis() }

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<DreamWallEntity?>(null) }
    var activeDetailItemId by remember { mutableStateOf<Long?>(null) }
    var deleteCandidate by remember { mutableStateOf<DreamWallEntity?>(null) }

    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val paperCenters = remember { mutableStateMapOf<Long, Offset>() }
    val liftOrigin = remember { mutableStateOf<Offset?>(null) }
    val liftRotation = remember { mutableStateOf(0f) }
    val detailProgress = remember { Animatable(0f) }

    val activeDetailItem = remember(activeDetailItemId, items) {
        activeDetailItemId?.let { id -> items.firstOrNull { it.id == id } }
    }

    fun openDetailFor(item: DreamWallEntity, rotationDeg: Float) {
        val center = paperCenters[item.id]
        liftOrigin.value = center
        liftRotation.value = rotationDeg
        activeDetailItemId = item.id
        scope.launch {
            detailProgress.snapTo(0f)
            detailProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
    }

    fun closeDetail() {
        if (activeDetailItemId == null) return
        scope.launch {
            detailProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            )
            activeDetailItemId = null
        }
    }

    BackHandler(enabled = true) {
        when {
            deleteCandidate != null -> deleteCandidate = null
            showEditorSheet -> {
                showEditorSheet = false
                editingItem = null
            }
            activeDetailItem != null -> closeDetail()
            else -> onBack()
        }
    }

    val achievedCount = remember(items) { items.count { it.status == DreamStatuses.TERWUJUD } }
    val wallPages = remember(items) {
        if (items.isEmpty()) emptyList() else items.chunked(CuratedWallSlots.size)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOrigin = coords.positionInRoot()
                rootSize = coords.size
            }
            .testTag("dream_wall_screen")
    ) {
        // 1. Sunlit lavender-blue room wall backdrop with windowpanes, lower books & foliage
        DreamWallRoomBackdrop(modifier = Modifier.fillMaxSize())

        // 2. Scrollable wall content (header + shelf + static sleeping Lunari + pinned papers)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(bottom = 112.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) {
                // Header row + upper sunlit shelf with static resting Lunari (clean top-right with no circle badge)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(234.dp)
                ) {
                    // Shelf props matching reference: two-tone sunlit left cube with shadow + layered right potted plant
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val shelfY = size.height - 18.dp.toPx()
                        // Left sunlit cube + rightward cast shadow
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0x52485B88), Color.Transparent),
                                startX = 28.dp.toPx(),
                                endX = 62.dp.toPx()
                            ),
                            topLeft = Offset(28.dp.toPx(), shelfY - 12.dp.toPx()),
                            size = Size(34.dp.toPx(), 12.dp.toPx())
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xE0D7E2F7), Color(0xC8A8B9DF)),
                                startY = shelfY - 48.dp.toPx(),
                                endY = shelfY
                            ),
                            topLeft = Offset(0f, shelfY - 48.dp.toPx()),
                            size = Size(24.dp.toPx(), 48.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                        drawRect(
                            color = Color(0xC28799C2),
                            topLeft = Offset(22.dp.toPx(), shelfY - 47.dp.toPx()),
                            size = Size(7.dp.toPx(), 47.dp.toPx())
                        )

                        // Layered dusty-sage potted leaves peeking on upper-right edge behind shelf
                        drawOval(
                            color = Color(0x58365265),
                            topLeft = Offset(size.width * 0.855f, shelfY - 64.dp.toPx()),
                            size = Size(48.dp.toPx(), 24.dp.toPx())
                        )
                        drawOval(
                            color = Color(0x4C446677),
                            topLeft = Offset(size.width * 0.895f, shelfY - 88.dp.toPx()),
                            size = Size(34.dp.toPx(), 42.dp.toPx())
                        )
                        drawOval(
                            color = Color(0x422B4354),
                            topLeft = Offset(size.width * 0.91f, shelfY - 56.dp.toPx()),
                            size = Size(36.dp.toPx(), 20.dp.toPx())
                        )
                        drawRect(
                            color = Color(0x706D7FA5),
                            topLeft = Offset(size.width * 0.92f, shelfY - 38.dp.toPx()),
                            size = Size(28.dp.toPx(), 38.dp.toPx())
                        )
                    }

                    // Clean top-left typography ("Persuari" + "My Little\nDream Wall") with no top-right round icon
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onBack)
                                    .testTag("dream_wall_back_button"),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Kembali",
                                        tint = DreamWallPalette.HeaderWhite,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Persuari",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.2.sp
                                ),
                                color = DreamWallPalette.HeaderWhite.copy(alpha = 0.96f)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "My Little\nDream Wall",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 31.sp,
                                lineHeight = 36.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = (-0.3).sp
                            ),
                            color = DreamWallPalette.HeaderWhite,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        if (achievedCount > 0) {
                            Surface(
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.22f),
                                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.38f))
                            ) {
                                Text(
                                    text = "$achievedCount impian terwujud",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = DreamWallPalette.HeaderWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Static sleeping Lunari matching the exact attached reference illustration
                    StaticShelfSleepingLunari(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 22.dp, bottom = 14.dp)
                            .size(width = 148.dp, height = 64.dp)
                    )

                    // Minimalist edge-to-edge shelf ledge with realistic soft cast shadow
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(DreamWallPalette.ShelfTop)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .background(DreamWallPalette.ShelfEdge)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            DreamWallPalette.ShelfShadow.copy(alpha = 0.45f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }
                }

                // Wall body: empty guidance or curated multi-page pinned paper layout
                if (items.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 96.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = DreamWallPalette.HeaderWhite.copy(alpha = 0.72f),
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "Dinding impianmu masih tenang.",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = DreamWallPalette.HeaderWhite.copy(alpha = 0.94f),
                            textAlign = TextAlign.Center
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0x4D32436E),
                            border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.34f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .clickable {
                                    editingItem = null
                                    showEditorSheet = true
                                }
                                .testTag("dream_wall_empty_hint")
                        ) {
                            Text(
                                text = "Tap + untuk menempelkan impianmu ✨",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = DreamWallPalette.HeaderWhite,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                            )
                        }
                    }
                } else {
                    wallPages.forEachIndexed { pageIndex, pageItems ->
                        DreamWallPageCanvas(
                            pageItems = pageItems,
                            pageOffsetIndex = pageIndex * CuratedWallSlots.size,
                            nowMillis = nowMillis,
                            hiddenItemId = if (detailProgress.value > 0.02f) activeDetailItemId else null,
                            onItemPositioned = { id, center, _ ->
                                paperCenters[id] = center
                            },
                            onItemClick = { item, rotationDeg ->
                                openDetailFor(item, rotationDeg)
                            }
                        )
                        if (pageIndex < wallPages.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 12.dp)
                                    .height(1.dp)
                                    .background(Color.White.copy(alpha = 0.18f))
                            )
                        }
                    }
                }
            }
        }

        // 3. Bottom-right floating circular "+" button
        FloatingActionButton(
            onClick = {
                editingItem = null
                showEditorSheet = true
            },
            shape = CircleShape,
            containerColor = DreamWallPalette.PaperPolaroid,
            contentColor = DreamWallPalette.InkNavy,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 8.dp,
                pressedElevation = 12.dp
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 22.dp)
                .size(58.dp)
                .testTag("dream_wall_add_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Tambah impian ke Dream Wall",
                modifier = Modifier.size(28.dp)
            )
        }

        // 4. Smooth 300-400ms lift-off & return Modern Cloud Blue Detail overlay
        val currentDetail = activeDetailItem
        val p = detailProgress.value
        if (currentDetail != null && (p > 0.001f || detailProgress.isRunning)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1A2D4A).copy(alpha = 0.46f * p))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { closeDetail() }
                    )
                    .padding(horizontal = 14.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                val centerInRoot = Offset(
                    x = rootOrigin.x + rootSize.width / 2f,
                    y = rootOrigin.y + rootSize.height / 2f
                )
                val origin = liftOrigin.value ?: centerInRoot
                val startTx = origin.x - centerInRoot.x
                val startTy = origin.y - centerInRoot.y

                DreamWallDetailContent(
                    item = currentDetail,
                    nowMillis = nowMillis,
                    onChangeStatus = { newStatus ->
                        onChangeStatus(currentDetail.id, newStatus)
                    },
                    onEdit = {
                        editingItem = currentDetail
                        closeDetail()
                        showEditorSheet = true
                    },
                    onDeleteRequest = {
                        deleteCandidate = currentDetail
                    },
                    onClose = { closeDetail() },
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .graphicsLayer {
                            translationX = lerp(startTx, 0f, p)
                            translationY = lerp(startTy, 0f, p)
                            val sc = lerp(0.55f, 1f, p)
                            scaleX = sc
                            scaleY = sc
                            rotationZ = lerp(liftRotation.value, 0f, p)
                            alpha = p.coerceIn(0f, 1f)
                        }
                )
            }
        }
    }

    if (showEditorSheet) {
        DreamWallEditorSheet(
            editingItem = editingItem,
            onSave = { id, title, desc, reason, notes, type, target, unlock, status, uri, removePhoto ->
                onSaveItem(
                    id, title, desc, reason, notes, type, target, unlock, status, uri, removePhoto
                ) {
                    showEditorSheet = false
                    editingItem = null
                }
            },
            onDismiss = {
                showEditorSheet = false
                editingItem = null
            }
        )
    }

    deleteCandidate?.let { candidate ->
        DreamWallDeleteDialog(
            title = candidate.title,
            onConfirm = {
                val idToDelete = candidate.id
                deleteCandidate = null
                activeDetailItemId = null
                scope.launch { detailProgress.snapTo(0f) }
                onDeleteItem(idToDelete) {}
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}

@Composable
private fun DreamWallPageCanvas(
    pageItems: List<DreamWallEntity>,
    pageOffsetIndex: Int,
    nowMillis: Long,
    hiddenItemId: Long?,
    onItemPositioned: (Long, Offset, IntSize) -> Unit,
    onItemClick: (DreamWallEntity, Float) -> Unit
) {
    val rowsNeeded = ((pageItems.size + 1) / 2).coerceAtLeast(1)
    val pageHeight = when (rowsNeeded) {
        1 -> 240.dp
        2 -> 446.dp
        else -> 640.dp
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(pageHeight)
            .padding(horizontal = 10.dp)
    ) {
        val totalWidth = maxWidth
        pageItems.forEachIndexed { localIdx, item ->
            val slot = CuratedWallSlots[localIdx % CuratedWallSlots.size]
            val cardWidth = totalWidth * slot.widthFraction
            val offsetX = totalWidth * slot.xFraction
            val offsetY = slot.yDp.dp

            DreamWallPaperCard(
                item = item,
                slotIndex = pageOffsetIndex + localIdx,
                rotationDeg = slot.rotationDeg,
                nowMillis = nowMillis,
                isHiddenForLift = hiddenItemId == item.id,
                onPositioned = { center, size -> onItemPositioned(item.id, center, size) },
                onClick = { onItemClick(item, slot.rotationDeg) },
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = offsetX.toPx().roundToInt(),
                            y = offsetY.toPx().roundToInt()
                        )
                    }
                    .width(cardWidth)
            )
        }
    }
}

@Composable
private fun DreamWallRoomBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to DreamWallPalette.WallTop,
                    0.26f to DreamWallPalette.WallMid,
                    0.78f to DreamWallPalette.WallLower,
                    1.0f to DreamWallPalette.WallShadow
                )
            )
        )

        val upperBottom = size.height * 0.275f
        drawRect(
            color = Color(0x183A4B75),
            topLeft = Offset(size.width * 0.26f, 0f),
            size = Size(size.width * 0.055f, upperBottom)
        )
        drawRect(
            color = Color(0x123A4B75),
            topLeft = Offset(size.width * 0.57f, 0f),
            size = Size(size.width * 0.025f, upperBottom)
        )

        // Sunlit angled windowpane grid shadow on the upper-right wall matching reference
        val paneColor = Color(0x28FFF9EF)
        val pane1 = Path().apply {
            moveTo(size.width * 0.62f, 0f)
            lineTo(size.width * 0.77f, 0f)
            lineTo(size.width * 0.72f, size.height * 0.08f)
            lineTo(size.width * 0.57f, size.height * 0.08f)
            close()
        }
        drawPath(pane1, color = paneColor)

        val pane2 = Path().apply {
            moveTo(size.width * 0.80f, 0f)
            lineTo(size.width * 0.96f, 0f)
            lineTo(size.width * 0.91f, size.height * 0.08f)
            lineTo(size.width * 0.75f, size.height * 0.08f)
            close()
        }
        drawPath(pane2, color = paneColor)

        val pane3 = Path().apply {
            moveTo(size.width * 0.55f, size.height * 0.10f)
            lineTo(size.width * 0.70f, size.height * 0.10f)
            lineTo(size.width * 0.63f, size.height * 0.21f)
            lineTo(size.width * 0.48f, size.height * 0.21f)
            close()
        }
        drawPath(pane3, color = Color(0x22FFF9EF))

        val pane4 = Path().apply {
            moveTo(size.width * 0.73f, size.height * 0.10f)
            lineTo(size.width * 0.89f, size.height * 0.10f)
            lineTo(size.width * 0.82f, size.height * 0.21f)
            lineTo(size.width * 0.66f, size.height * 0.21f)
            close()
        }
        drawPath(pane4, color = Color(0x22FFF9EF))

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2AE6EEFF), Color.Transparent),
                center = Offset(size.width * 0.86f, size.height * 0.14f),
                radius = size.width * 0.46f
            ),
            radius = size.width * 0.46f,
            center = Offset(size.width * 0.86f, size.height * 0.14f)
        )

        // Warm lower desk ledge + 3-book stack with cream page-edges + layered foreground dark-sage leaves (Lampiran 3)
        val deskTop = size.height * 0.942f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x66A9A0B3), Color(0x88746F88)),
                startY = deskTop,
                endY = size.height
            ),
            topLeft = Offset(0f, deskTop),
            size = Size(size.width, size.height - deskTop)
        )
        drawRect(
            color = Color(0x52ECE8F0),
            topLeft = Offset(0f, deskTop),
            size = Size(size.width, 2.dp.toPx())
        )

        val bookBaseX = size.width * 0.08f
        // Rightward cast shadow from stacked books onto wall & desk ledge
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0x4E414F75), Color.Transparent),
                startX = bookBaseX + 76.dp.toPx(),
                endX = bookBaseX + 128.dp.toPx()
            ),
            topLeft = Offset(bookBaseX + 74.dp.toPx(), deskTop - 18.dp.toPx()),
            size = Size(54.dp.toPx(), 18.dp.toPx())
        )

        // Bottom book: slate cover + recessed pale-cream page block
        drawRoundRect(
            color = Color(0xB86A7BA4),
            topLeft = Offset(bookBaseX, deskTop - 18.dp.toPx()),
            size = Size(82.dp.toPx(), 18.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        drawRect(
            color = Color(0xB8DCD7D0),
            topLeft = Offset(bookBaseX + 26.dp.toPx(), deskTop - 15.dp.toPx()),
            size = Size(52.dp.toPx(), 12.dp.toPx())
        )

        // Middle book: muted steel-blue cover + cream pages
        drawRoundRect(
            color = Color(0xB08293BA),
            topLeft = Offset(bookBaseX + 6.dp.toPx(), deskTop - 32.dp.toPx()),
            size = Size(70.dp.toPx(), 14.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        drawRect(
            color = Color(0xC0E6E1DA),
            topLeft = Offset(bookBaseX + 24.dp.toPx(), deskTop - 29.5.dp.toPx()),
            size = Size(48.dp.toPx(), 9.dp.toPx())
        )

        // Top book: compact slate-blue book + light pages
        drawRoundRect(
            color = Color(0xA89BAAD0),
            topLeft = Offset(bookBaseX + 12.dp.toPx(), deskTop - 42.dp.toPx()),
            size = Size(52.dp.toPx(), 10.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        drawRect(
            color = Color(0xB5EDE9E2),
            topLeft = Offset(bookBaseX + 22.dp.toPx(), deskTop - 40.dp.toPx()),
            size = Size(38.dp.toPx(), 6.dp.toPx())
        )

        // Foreground soft botanical sage-green leaves framing the lower-left edge
        val leafBack = Path().apply {
            moveTo(0f, size.height * 0.77f)
            quadraticTo(size.width * 0.14f, size.height * 0.75f, size.width * 0.18f, size.height * 0.88f)
            quadraticTo(size.width * 0.08f, size.height * 0.90f, 0f, size.height * 0.87f)
            close()
        }
        drawPath(leafBack, color = Color(0x6E2C4757))

        val leafMid = Path().apply {
            moveTo(0f, size.height * 0.84f)
            quadraticTo(size.width * 0.17f, size.height * 0.82f, size.width * 0.21f, size.height * 0.92f)
            quadraticTo(size.width * 0.09f, size.height * 0.94f, 0f, size.height * 0.92f)
            close()
        }
        drawPath(leafMid, color = Color(0x7C3A5C6D))

        val leafLower = Path().apply {
            moveTo(size.width * 0.02f, size.height * 0.96f)
            quadraticTo(size.width * 0.15f, size.height * 0.87f, size.width * 0.23f, size.height * 0.91f)
            quadraticTo(size.width * 0.15f, size.height * 0.99f, size.width * 0.04f, size.height)
            close()
        }
        drawPath(leafLower, color = Color(0x68486D7C))

        val leafForeground = Path().apply {
            moveTo(0f, size.height * 0.90f)
            quadraticTo(size.width * 0.10f, size.height * 0.91f, size.width * 0.12f, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(leafForeground, color = Color(0x88243E4E))
    }
}

package com.example.ui.dreamwall

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DreamPaperTypes
import com.example.data.local.DreamStatuses
import com.example.data.local.DreamWallEntity
import com.example.ui.components.LocalFileImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object DreamWallPalette {
    val WallTop = Color(0xFFA0AED4)
    val WallMid = Color(0xFF8C9EC9)
    val WallLower = Color(0xFF7D90BE)
    val WallShadow = Color(0xFF6B7EAD)
    val ShelfTop = Color(0xFFDDE4F5)
    val ShelfEdge = Color(0xFFB5C2DF)
    val ShelfShadow = Color(0xFF4F608B)
    val InkNavy = Color(0xFF2B3A64)
    val InkSlate = Color(0xFF485A87)
    val InkMuted = Color(0xFF6D7DA4)
    val PushpinBlue = Color(0xFF5D6FA0)
    val PushpinHighlight = Color(0xFFB1C0E5)
    val TapeColor = Color(0xA8ECF1FC)
    val PaperIvory = Color(0xFFF6F0E8)
    val PaperIvoryEdge = Color(0xFFE7DFD3)
    val PaperPolaroid = Color(0xFFF9FAFE)
    val PaperLetter = Color(0xFFF5F0E7)
    val PaperStickyLavender = Color(0xFFDDE1F6)
    val PaperStickyWarm = Color(0xFFF2E6D7)
    val MadeItStamp = Color(0xFF3A6EA5)
    val ProgressAmber = Color(0xFFD2934C)
    val HeaderWhite = Color(0xFFF7FAFF)

    // Reference Lunari palette
    val LunariOutline = Color(0xFF2E4074)
    val LunariDeep = Color(0xFF4B67AA)
    val LunariMid = Color(0xFF617EC0)
    val LunariHighlight = Color(0xFF93ACE6)
    val LunariBelly = Color(0xFFF2F6FE)
    val LunariBellyShadow = Color(0xFFD7E2F7)
    val LunariBlush = Color(0xFFB9C6EC)

    // Cloud Blue theme tokens for modern detail modal
    val CloudBgTop = Color(0xFFDCE8F8)
    val CloudBgBottom = Color(0xFFF4F8FE)
    val CloudSurface = Color(0xFFF9FCFF)
    val CloudCard = Color(0xFFFFFFFF)
    val CloudPrimary = Color(0xFF3A6EA5)
    val CloudPrimarySoft = Color(0xFFE5EFFB)
    val CloudBorder = Color(0xFFD2E1F4)
    val CloudInkPrimary = Color(0xFF213A5E)
    val CloudInkSecondary = Color(0xFF557096)
    val CloudDanger = Color(0xFFB84C5E)
    val CloudDangerSoft = Color(0xFFFCEEEF)
}

// Organic uneven deckled torn top & bottom paper edges matching the reference sticky note
private val DeckledStickyShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val topOffsets = floatArrayOf(2.5f, 0.4f, 3.2f, 1.0f, 3.8f, 0.8f, 2.9f, 0.2f, 3.4f, 1.2f, 3.1f, 0.5f, 2.4f)
    val botOffsets = floatArrayOf(2.2f, 0.6f, 3.4f, 1.1f, 3.9f, 0.4f, 2.8f, 1.3f, 3.5f, 0.5f, 2.9f, 0.9f, 2.1f)
    moveTo(0f, topOffsets[0])
    val topStep = w / (topOffsets.size - 1)
    for (i in 1 until topOffsets.size) {
        lineTo(i * topStep, topOffsets[i])
    }
    lineTo(w - 1.5f, h * 0.48f)
    lineTo(w, h - botOffsets.last())
    val botStep = w / (botOffsets.size - 1)
    for (i in botOffsets.size - 2 downTo 0) {
        lineTo(i * botStep, h - botOffsets[i])
    }
    lineTo(1.2f, h * 0.52f)
    close()
}

internal fun formatDreamDateShort(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(millis))
}

internal fun formatDreamCountdown(unlockMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val diff = unlockMillis - nowMillis
    if (diff <= 0L) return "Siap dibuka"
    val days = (diff / 86_400_000L).coerceAtLeast(1L)
    return if (days >= 365L) {
        val years = days / 365L
        "Terbuka dalam $years thn"
    } else if (days >= 30L) {
        val months = days / 30L
        "Terbuka dalam $months bln"
    } else {
        "Terbuka dalam $days hari"
    }
}

@Composable
internal fun DreamWallPaperCard(
    item: DreamWallEntity,
    slotIndex: Int,
    rotationDeg: Float,
    nowMillis: Long,
    isHiddenForLift: Boolean,
    onPositioned: (Offset, IntSize) -> Unit,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.95f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "dream_press_scale"
    )
    val pressElevation = if (isPressed) 13.dp else 9.dp
    val usesPushpin = item.paperType == DreamPaperTypes.LETTER ||
        (item.paperType == DreamPaperTypes.STICKY_NOTE && slotIndex % 2 == 0)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                rotationZ = rotationDeg
                alpha = if (isHiddenForLift) 0.08f else 1f
            }
            .onGloballyPositioned { coords ->
                val topLeft = coords.positionInRoot()
                val size = coords.size
                onPositioned(
                    Offset(topLeft.x + size.width / 2f, topLeft.y + size.height / 2f),
                    size
                )
            }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .testTag("dream_wall_paper_${item.id}")
    ) {
        val paperShape = if (item.paperType == DreamPaperTypes.STICKY_NOTE && slotIndex % 2 == 0) {
            DeckledStickyShape
        } else {
            RoundedCornerShape(3.5.dp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
        ) {
            // Directional bottom-right sunlit wall cast shadow layers matching Lampiran 2 & 3
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = 6.dp, y = 8.dp)
                    .clip(paperShape)
                    .background(DreamWallPalette.ShelfShadow.copy(alpha = 0.22f))
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(x = 2.5.dp, y = 4.dp)
                    .clip(paperShape)
                    .background(DreamWallPalette.InkNavy.copy(alpha = 0.16f))
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = pressElevation,
                        shape = paperShape,
                        ambientColor = DreamWallPalette.ShelfShadow.copy(alpha = 0.65f),
                        spotColor = DreamWallPalette.InkNavy.copy(alpha = 0.45f)
                    )
            ) {
                when (item.paperType) {
                    DreamPaperTypes.POLAROID -> PolaroidDreamPaper(item = item)
                    DreamPaperTypes.LETTER -> LetterDreamPaper(item = item, nowMillis = nowMillis)
                    DreamPaperTypes.STICKY_NOTE -> StickyNotePaper(item = item, slotIndex = slotIndex)
                    else -> DreamNotePaper(item = item)
                }

                if (item.isAchieved) {
                    MadeItStampBadge(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 7.dp, bottom = 7.dp)
                            .rotate(-12f)
                    )
                } else if (item.status == DreamStatuses.SEDANG_DIUSAHAKAN) {
                    ProgressDotBadge(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                    )
                }
            }
        }

        if (usesPushpin) {
            SlatePushpin(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 0.dp)
            )
        } else {
            MaskingTapeStrip(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-2).dp)
                    .rotate(if (rotationDeg < 0f) 2f else -2f)
            )
        }
    }
}

@Composable
private fun DreamNotePaper(item: DreamWallEntity) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(3.5.dp),
        color = DreamWallPalette.PaperIvory,
        border = BorderStroke(0.6.dp, Color(0x22FFFFFF))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFFAF5EE),
                            DreamWallPalette.PaperIvory,
                            DreamWallPalette.PaperIvoryEdge
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Medium,
                        fontSize = 19.sp,
                        lineHeight = 24.sp
                    ),
                    color = DreamWallPalette.InkNavy,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.targetTimeLabel.isNotBlank()) {
                    Text(
                        text = item.targetTimeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = DreamWallPalette.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 13.dp, bottom = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                HandDrawnTwigDoodle(
                    color = DreamWallPalette.InkSlate.copy(alpha = 0.68f),
                    modifier = Modifier.size(width = 22.dp, height = 18.dp)
                )
                HandDrawnHeartDoodle(
                    color = DreamWallPalette.InkSlate.copy(alpha = 0.80f),
                    modifier = Modifier
                        .padding(bottom = 3.dp)
                        .size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun PolaroidDreamPaper(item: DreamWallEntity) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(3.5.dp),
        color = DreamWallPalette.PaperPolaroid,
        border = BorderStroke(0.5.dp, Color(0x28FFFFFF))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFFFFFF), DreamWallPalette.PaperPolaroid, Color(0xFFEDF0F8))
                    )
                )
                .padding(start = 9.dp, end = 9.dp, top = 9.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.0f)
                    .clip(RoundedCornerShape(1.5.dp))
                    .border(0.7.dp, Color(0x222B3A64), RoundedCornerShape(1.5.dp))
            ) {
                if (item.photoPath.isNotBlank()) {
                    LocalFileImage(
                        path = item.photoPath,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    DreamHorizonPlaceholder(modifier = Modifier.fillMaxSize())
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 15.sp
                ),
                color = DreamWallPalette.InkNavy,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LetterDreamPaper(item: DreamWallEntity, nowMillis: Long) {
    val isLocked = item.isLockedAt(nowMillis)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(3.5.dp),
        color = DreamWallPalette.PaperLetter,
        border = BorderStroke(0.5.dp, Color(0x1E2B3A64))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFF9F4EC), DreamWallPalette.PaperLetter, Color(0xFFEBE4D8))
                    )
                )
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                // Punched spiral holes along left margin letting wall blue peek through
                val holeX = 11.5.dp.toPx()
                val holeStep = 16.dp.toPx()
                var hy = 15.dp.toPx()
                while (hy < size.height - 10.dp.toPx()) {
                    drawCircle(
                        color = DreamWallPalette.WallMid.copy(alpha = 0.85f),
                        radius = 3.4.dp.toPx(),
                        center = Offset(holeX, hy)
                    )
                    drawCircle(
                        color = Color(0x452B3A64),
                        radius = 3.4.dp.toPx(),
                        center = Offset(holeX, hy),
                        style = Stroke(width = 1.dp.toPx())
                    )
                    hy += holeStep
                }
                // Vertical notebook margin line
                drawLine(
                    color = Color(0x28C48B98),
                    start = Offset(22.dp.toPx(), 10.dp.toPx()),
                    end = Offset(22.dp.toPx(), size.height - 10.dp.toPx()),
                    strokeWidth = 1f
                )
                // Horizontal ruled notebook lines
                var ly = 28.dp.toPx()
                val lineStep = 19.dp.toPx()
                while (ly < size.height - 10.dp.toPx()) {
                    drawLine(
                        color = Color(0x28586B9B),
                        start = Offset(24.dp.toPx(), ly),
                        end = Offset(size.width - 10.dp.toPx(), ly),
                        strokeWidth = 1f
                    )
                    ly += lineStep
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 26.dp, end = 12.dp, top = 24.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isLocked || item.unlockDateMillis > 0L) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Outlined.Lock else Icons.Outlined.MailOutline,
                            contentDescription = if (isLocked) "Surat terkunci" else "Surat masa depan",
                            tint = DreamWallPalette.InkSlate,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isLocked) "Terkunci" else "Surat",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = DreamWallPalette.InkSlate
                        )
                    }
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        lineHeight = 20.sp
                    ),
                    color = DreamWallPalette.InkNavy,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.unlockDateMillis > 0L) {
                    Text(
                        text = formatDreamDateShort(item.unlockDateMillis),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = DreamWallPalette.InkMuted,
                        maxLines = 1
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        HandDrawnHeartDoodle(
                            color = DreamWallPalette.InkSlate.copy(alpha = 0.78f),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StickyNotePaper(item: DreamWallEntity, slotIndex: Int) {
    val isWarmDeckled = slotIndex % 2 == 0
    val bgBrush = if (isWarmDeckled) {
        Brush.linearGradient(listOf(Color(0xFFF7ECE0), DreamWallPalette.PaperStickyWarm, Color(0xFFE9D8C5)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFE7EBFB), DreamWallPalette.PaperStickyLavender, Color(0xFFCED4EF)))
    }
    val shape = if (isWarmDeckled) DeckledStickyShape else RoundedCornerShape(3.5.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(0.5.dp, Color(0x22FFFFFF))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(horizontal = 14.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    lineHeight = 20.sp
                ),
                color = DreamWallPalette.InkNavy,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (item.targetTimeLabel.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = DreamWallPalette.InkMuted,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = item.targetTimeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = DreamWallPalette.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (!isWarmDeckled) {
                // Mount Fuji sketch with soft slate-lavender fill, snow cap & sun rays matching Lampiran 3
                Canvas(
                    modifier = Modifier
                        .width(78.dp)
                        .height(28.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val mountainFill = Path().apply {
                        moveTo(w * 0.06f, h * 0.90f)
                        quadraticTo(w * 0.28f, h * 0.64f, w * 0.39f, h * 0.30f)
                        lineTo(w * 0.59f, h * 0.30f)
                        quadraticTo(w * 0.70f, h * 0.64f, w * 0.94f, h * 0.86f)
                        quadraticTo(w * 0.50f, h * 0.96f, w * 0.06f, h * 0.90f)
                        close()
                    }
                    drawPath(
                        path = mountainFill,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF9FB0DA),
                                Color(0xFF7D90BE)
                            ),
                            startY = h * 0.30f,
                            endY = h * 0.94f
                        )
                    )
                    val snowCap = Path().apply {
                        moveTo(w * 0.39f, h * 0.30f)
                        lineTo(w * 0.59f, h * 0.30f)
                        lineTo(w * 0.66f, h * 0.49f)
                        lineTo(w * 0.56f, h * 0.43f)
                        lineTo(w * 0.49f, h * 0.52f)
                        lineTo(w * 0.42f, h * 0.43f)
                        lineTo(w * 0.33f, h * 0.48f)
                        close()
                    }
                    drawPath(path = snowCap, color = Color(0xFFEAF0FC))
                    val ridgeStroke = Path().apply {
                        moveTo(w * 0.06f, h * 0.90f)
                        quadraticTo(w * 0.28f, h * 0.64f, w * 0.39f, h * 0.30f)
                        lineTo(w * 0.59f, h * 0.30f)
                        quadraticTo(w * 0.70f, h * 0.64f, w * 0.94f, h * 0.86f)
                    }
                    drawPath(
                        path = ridgeStroke,
                        color = DreamWallPalette.InkSlate.copy(alpha = 0.74f),
                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Delicate rays above summit
                    drawLine(
                        color = DreamWallPalette.InkSlate.copy(alpha = 0.42f),
                        start = Offset(w * 0.49f, h * 0.19f),
                        end = Offset(w * 0.49f, h * 0.08f),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = DreamWallPalette.InkSlate.copy(alpha = 0.42f),
                        start = Offset(w * 0.37f, h * 0.21f),
                        end = Offset(w * 0.31f, h * 0.11f),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = DreamWallPalette.InkSlate.copy(alpha = 0.42f),
                        start = Offset(w * 0.61f, h * 0.21f),
                        end = Offset(w * 0.67f, h * 0.11f),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            } else {
                // Soft hand-drawn underline & heart matching reference center note
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Canvas(modifier = Modifier.width(64.dp).height(4.dp)) {
                        val line = Path().apply {
                            moveTo(0f, size.height * 0.8f)
                            quadraticTo(size.width * 0.5f, 0f, size.width, size.height * 0.7f)
                        }
                        drawPath(
                            line,
                            color = DreamWallPalette.InkSlate.copy(alpha = 0.24f),
                            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    HandDrawnHeartDoodle(
                        color = DreamWallPalette.InkSlate.copy(alpha = 0.72f),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun HandDrawnHeartDoodle(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.86f)
            cubicTo(w * 0.12f, h * 0.60f, w * 0.05f, h * 0.26f, w * 0.28f, h * 0.18f)
            cubicTo(w * 0.42f, h * 0.13f, w * 0.49f, h * 0.26f, w * 0.5f, h * 0.34f)
            cubicTo(w * 0.51f, h * 0.26f, w * 0.58f, h * 0.13f, w * 0.72f, h * 0.18f)
            cubicTo(w * 0.95f, h * 0.26f, w * 0.88f, h * 0.60f, w * 0.5f, h * 0.86f)
            close()
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
internal fun HandDrawnTwigDoodle(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stem = Path().apply {
            moveTo(w * 0.16f, h * 0.90f)
            quadraticTo(w * 0.44f, h * 0.54f, w * 0.78f, h * 0.18f)
        }
        drawPath(
            path = stem,
            color = color,
            style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
        )
        val leftLeaf = Path().apply {
            moveTo(w * 0.36f, h * 0.64f)
            quadraticTo(w * 0.08f, h * 0.42f, w * 0.14f, h * 0.20f)
            quadraticTo(w * 0.44f, h * 0.24f, w * 0.36f, h * 0.64f)
            close()
        }
        val rightLeaf = Path().apply {
            moveTo(w * 0.56f, h * 0.46f)
            quadraticTo(w * 0.92f, h * 0.32f, w * 0.88f, h * 0.58f)
            quadraticTo(w * 0.64f, h * 0.64f, w * 0.56f, h * 0.46f)
            close()
        }
        drawPath(
            path = leftLeaf,
            color = color,
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = rightLeaf,
            color = color,
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun MaskingTapeStrip(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 48.dp, height = 15.dp)) {
        val w = size.width
        val h = size.height - 2.dp.toPx()
        val tapePath = Path().apply {
            moveTo(1.5.dp.toPx(), 0f)
            lineTo(w - 1.dp.toPx(), 0.6.dp.toPx())
            lineTo(w, h * 0.35f)
            lineTo(w - 1.4.dp.toPx(), h * 0.68f)
            lineTo(w - 0.3.dp.toPx(), h)
            lineTo(1.dp.toPx(), h - 0.5.dp.toPx())
            lineTo(0f, h * 0.6f)
            lineTo(1.2.dp.toPx(), h * 0.3f)
            close()
        }
        // Soft shadow cast directly beneath the tape strip onto the paper top
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x28344672), Color.Transparent),
                startY = h - 1.dp.toPx(),
                endY = size.height + 1.5.dp.toPx()
            ),
            topLeft = Offset(2.dp.toPx(), h - 1.dp.toPx()),
            size = Size(w - 3.dp.toPx(), 3.dp.toPx())
        )
        drawPath(
            path = tapePath,
            brush = Brush.horizontalGradient(
                listOf(
                    DreamWallPalette.TapeColor.copy(alpha = 0.50f),
                    DreamWallPalette.TapeColor.copy(alpha = 0.80f),
                    DreamWallPalette.TapeColor.copy(alpha = 0.54f)
                )
            )
        )
        drawPath(
            path = tapePath,
            color = Color(0x5CFFFFFF),
            style = Stroke(width = 0.65.dp.toPx())
        )
    }
}

@Composable
private fun SlatePushpin(modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(width = 20.dp, height = 22.dp)) {
        // Soft drop shadow cast down-right onto the paper
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(14.dp)
                .clip(CircleShape)
                .background(DreamWallPalette.InkNavy.copy(alpha = 0.28f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(16.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            DreamWallPalette.PushpinHighlight,
                            DreamWallPalette.PushpinBlue,
                            DreamWallPalette.InkNavy
                        ),
                        center = Offset(9f, 7f),
                        radius = 28f
                    )
                )
        )
    }
}

@Composable
internal fun MadeItStampBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = DreamWallPalette.CloudSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.2.dp, DreamWallPalette.MadeItStamp.copy(alpha = 0.85f))
    ) {
        Text(
            text = "Made It!",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.4.sp
            ),
            color = DreamWallPalette.MadeItStamp,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ProgressDotBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(DreamWallPalette.ProgressAmber)
            .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
    )
}

@Composable
internal fun DreamHorizonPlaceholder(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF7292CE),
                    Color(0xFFA0BAE4),
                    Color(0xFFE0D7DF),
                    Color(0xFF728EBB)
                )
            )
        )
        val horizonY = size.height * 0.68f
        drawCircle(
            color = Color(0xCCFFF8E9),
            radius = size.minDimension * 0.13f,
            center = Offset(size.width * 0.52f, horizonY - size.height * 0.08f)
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF9AB0D8), Color(0xFF5A74A7)),
                startY = horizonY,
                endY = size.height
            ),
            topLeft = Offset(0f, horizonY)
        )
        drawCircle(
            color = Color(0x60FFFFFF),
            radius = size.minDimension * 0.18f,
            center = Offset(size.width * 0.25f, size.height * 0.34f)
        )
        drawCircle(
            color = Color(0x4EFFFFFF),
            radius = size.minDimension * 0.22f,
            center = Offset(size.width * 0.72f, size.height * 0.28f)
        )
    }
}

/**
 * Static resting Lunari matching the exact silhouette, sweeping left manta wingtip,
 * tucked right lower fin fold, periwinkle-sky shading, and calm closed-eye smile
 * of the attached reference illustration.
 */
@Composable
internal fun StaticShelfSleepingLunari(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val shelfY = h * 0.94f

        // Soft directional cast shadow extending back-left onto wall & shelf matching Lampiran 2
        val wallShadowPath = Path().apply {
            moveTo(w * 0.01f, h * 0.66f)
            cubicTo(w * 0.08f, h * 0.50f, w * 0.23f, h * 0.49f, w * 0.33f, h * 0.34f)
            cubicTo(w * 0.43f, h * 0.16f, w * 0.60f, h * 0.16f, w * 0.72f, h * 0.31f)
            cubicTo(w * 0.83f, h * 0.47f, w * 0.94f, h * 0.58f, w * 0.92f, shelfY)
            lineTo(w * 0.10f, shelfY)
            close()
        }
        drawPath(
            path = wallShadowPath,
            color = DreamWallPalette.ShelfShadow.copy(alpha = 0.22f)
        )
        drawOval(
            color = DreamWallPalette.ShelfShadow.copy(alpha = 0.30f),
            topLeft = Offset(w * 0.06f, shelfY - h * 0.06f),
            size = Size(w * 0.89f, h * 0.11f)
        )

        // Asymmetric manta-ray body: long sweeping left wingtip + curved right wing resting flat
        val bodyPath = Path().apply {
            moveTo(w * 0.03f, h * 0.62f)
            // Upper-left long wing ridge sweeping cleanly to off-center dome crest
            cubicTo(w * 0.10f, h * 0.45f, w * 0.25f, h * 0.45f, w * 0.35f, h * 0.30f)
            cubicTo(w * 0.45f, h * 0.12f, w * 0.63f, h * 0.12f, w * 0.75f, h * 0.28f)
            // Right wing descending smoothly and curling onto shelf
            cubicTo(w * 0.87f, h * 0.45f, w * 0.98f, h * 0.54f, w * 0.97f, h * 0.74f)
            cubicTo(w * 0.96f, h * 0.88f, w * 0.89f, shelfY, w * 0.81f, shelfY)
            // Flat underside resting cleanly on shelf back toward left wing
            cubicTo(w * 0.56f, shelfY + h * 0.02f, w * 0.26f, shelfY, w * 0.14f, h * 0.88f)
            cubicTo(w * 0.07f, h * 0.81f, w * 0.01f, h * 0.71f, w * 0.03f, h * 0.62f)
            close()
        }

        // Crisp pale-ice outer sticker rim matching Lampiran 2
        drawPath(
            path = bodyPath,
            color = Color(0xBAEBF2FF),
            style = Stroke(width = 4.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Main periwinkle-indigo mantle gradient
        drawPath(
            path = bodyPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    DreamWallPalette.LunariHighlight,
                    DreamWallPalette.LunariMid,
                    DreamWallPalette.LunariDeep
                ),
                startY = h * 0.12f,
                endY = shelfY
            )
        )

        // Cream/ice-white belly & rounded facial cheek bulge matching the reference
        val bellyPath = Path().apply {
            moveTo(w * 0.09f, h * 0.77f)
            cubicTo(w * 0.18f, h * 0.73f, w * 0.28f, h * 0.65f, w * 0.38f, h * 0.50f)
            cubicTo(w * 0.47f, h * 0.38f, w * 0.61f, h * 0.38f, w * 0.70f, h * 0.52f)
            cubicTo(w * 0.77f, h * 0.64f, w * 0.86f, h * 0.74f, w * 0.89f, h * 0.89f)
            cubicTo(w * 0.85f, shelfY, w * 0.79f, shelfY, w * 0.72f, shelfY)
            cubicTo(w * 0.48f, shelfY + h * 0.02f, w * 0.24f, shelfY, w * 0.13f, h * 0.86f)
            close()
        }
        drawPath(
            path = bellyPath,
            brush = Brush.verticalGradient(
                colors = listOf(DreamWallPalette.LunariBelly, DreamWallPalette.LunariBellyShadow),
                startY = h * 0.40f,
                endY = shelfY
            )
        )

        // Soft upper-left sky highlight arc along the dome ridge
        val highlightArc = Path().apply {
            moveTo(w * 0.09f, h * 0.60f)
            cubicTo(w * 0.21f, h * 0.50f, w * 0.33f, h * 0.38f, w * 0.44f, h * 0.22f)
            cubicTo(w * 0.53f, h * 0.14f, w * 0.63f, h * 0.15f, w * 0.72f, h * 0.26f)
        }
        drawPath(
            path = highlightArc,
            color = Color.White.copy(alpha = 0.28f),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
        )

        // Small tucked dark-blue lower-right fin curl resting on the shelf (distinctive reference detail!)
        val tuckedFin = Path().apply {
            moveTo(w * 0.63f, shelfY - h * 0.01f)
            cubicTo(w * 0.66f, h * 0.83f, w * 0.72f, h * 0.83f, w * 0.75f, shelfY - h * 0.01f)
            close()
        }
        drawPath(path = tuckedFin, color = DreamWallPalette.LunariDeep)
        drawPath(
            path = tuckedFin,
            color = DreamWallPalette.LunariOutline,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Outer crisp navy outline
        drawPath(
            path = bodyPath,
            color = DreamWallPalette.LunariOutline,
            style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Soft dot-blush marks beside eyes
        drawCircle(
            color = DreamWallPalette.LunariBlush.copy(alpha = 0.9f),
            radius = 1.8.dp.toPx(),
            center = Offset(w * 0.37f, h * 0.60f)
        )
        drawCircle(
            color = DreamWallPalette.LunariBlush.copy(alpha = 0.75f),
            radius = 1.5.dp.toPx(),
            center = Offset(w * 0.39f, h * 0.62f)
        )
        drawCircle(
            color = DreamWallPalette.LunariBlush.copy(alpha = 0.9f),
            radius = 1.8.dp.toPx(),
            center = Offset(w * 0.67f, h * 0.60f)
        )
        drawCircle(
            color = DreamWallPalette.LunariBlush.copy(alpha = 0.75f),
            radius = 1.5.dp.toPx(),
            center = Offset(w * 0.69f, h * 0.62f)
        )

        // Closed downward curved sleeping eyes
        val leftEye = Path().apply {
            moveTo(w * 0.405f, h * 0.525f)
            quadraticTo(w * 0.445f, h * 0.605f, w * 0.485f, h * 0.525f)
        }
        val rightEye = Path().apply {
            moveTo(w * 0.575f, h * 0.525f)
            quadraticTo(w * 0.615f, h * 0.605f, w * 0.655f, h * 0.525f)
        }
        drawPath(
            path = leftEye,
            color = DreamWallPalette.LunariOutline,
            style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = rightEye,
            color = DreamWallPalette.LunariOutline,
            style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
        )

        // Tiny sweet smile right between eyes
        val smile = Path().apply {
            moveTo(w * 0.505f, h * 0.59f)
            quadraticTo(w * 0.530f, h * 0.635f, w * 0.555f, h * 0.59f)
        }
        drawPath(
            path = smile,
            color = DreamWallPalette.LunariOutline,
            style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

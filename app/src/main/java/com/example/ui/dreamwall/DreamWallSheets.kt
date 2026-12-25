package com.example.ui.dreamwall

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.DreamPaperTypes
import com.example.data.local.DreamStatuses
import com.example.data.local.DreamWallEntity
import com.example.ui.components.LocalFileImage
import com.example.ui.components.rememberSafeImagePicker
import java.util.Calendar

@Composable
internal fun DreamWallDetailContent(
    item: DreamWallEntity,
    nowMillis: Long,
    onChangeStatus: (String) -> Unit,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLocked = item.isLockedAt(nowMillis)
    val typeIcon = when (item.paperType) {
        DreamPaperTypes.POLAROID -> Icons.Outlined.PhotoCamera
        DreamPaperTypes.LETTER -> Icons.Outlined.MailOutline
        DreamPaperTypes.STICKY_NOTE -> Icons.Outlined.StickyNote2
        else -> Icons.Outlined.AutoAwesome
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 480.dp),
        shape = RoundedCornerShape(28.dp),
        color = DreamWallPalette.CloudSurface,
        border = BorderStroke(1.dp, DreamWallPalette.CloudBorder),
        shadowElevation = 24.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            // 1. Modern Cloud Blue Hero Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                DreamWallPalette.CloudBgTop,
                                Color(0xFFE9F1FC),
                                DreamWallPalette.CloudSurface
                            )
                        )
                    )
                    .padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = DreamWallPalette.CloudCard.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, DreamWallPalette.CloudBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = typeIcon,
                                        contentDescription = null,
                                        tint = DreamWallPalette.CloudPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = DreamPaperTypes.labelOf(item.paperType),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = DreamWallPalette.CloudInkPrimary
                                    )
                                }
                            }
                            if (item.isAchieved) {
                                MadeItStampBadge(modifier = Modifier.rotate(-4f))
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onEdit)
                                    .testTag("dream_detail_edit_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    modifier = Modifier.size(34.dp),
                                    shape = CircleShape,
                                    color = DreamWallPalette.CloudCard.copy(alpha = 0.92f),
                                    border = BorderStroke(1.dp, DreamWallPalette.CloudBorder)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit impian",
                                            tint = DreamWallPalette.CloudPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onDeleteRequest)
                                    .testTag("dream_detail_delete_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    modifier = Modifier.size(34.dp),
                                    shape = CircleShape,
                                    color = DreamWallPalette.CloudDangerSoft,
                                    border = BorderStroke(1.dp, DreamWallPalette.CloudDanger.copy(alpha = 0.28f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Hapus impian",
                                            tint = DreamWallPalette.CloudDanger,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onClose)
                                    .testTag("dream_detail_close_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    modifier = Modifier.size(34.dp),
                                    shape = CircleShape,
                                    color = DreamWallPalette.CloudCard.copy(alpha = 0.92f),
                                    border = BorderStroke(1.dp, DreamWallPalette.CloudBorder)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Tutup detail impian",
                                            tint = DreamWallPalette.CloudInkPrimary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = DreamWallPalette.CloudInkPrimary
                    )

                    if (item.targetTimeLabel.isNotBlank() || item.createdAt > 0L) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.targetTimeLabel.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = DreamWallPalette.CloudPrimary.copy(alpha = 0.12f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            tint = DreamWallPalette.CloudPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = item.targetTimeLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = DreamWallPalette.CloudPrimary
                                        )
                                    }
                                }
                            }
                            if (item.createdAt > 0L) {
                                Text(
                                    text = "Disematkan ${formatDreamDateShort(item.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DreamWallPalette.CloudInkSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 2. Body Content Cards
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (item.photoPath.isNotBlank() && !isLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.42f)
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        LocalFileImage(
                            path = item.photoPath,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (isLocked) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = DreamWallPalette.CloudCard,
                        border = BorderStroke(1.dp, DreamWallPalette.CloudBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(48.dp),
                                shape = CircleShape,
                                color = DreamWallPalette.CloudPrimarySoft
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = "Surat terkunci",
                                        tint = DreamWallPalette.CloudPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Surat untuk Diri Masa Depan",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = DreamWallPalette.CloudInkPrimary
                            )
                            Text(
                                text = "Disegel hingga ${formatDreamDateShort(item.unlockDateMillis)} • ${formatDreamCountdown(item.unlockDateMillis, nowMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = DreamWallPalette.CloudInkSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val hasAnyBody = item.description.isNotBlank() ||
                        item.reason.isNotBlank() ||
                        item.personalNotes.isNotBlank()

                    if (item.paperType == DreamPaperTypes.LETTER && hasAnyBody) {
                        LetterReadingPaperCard(
                            title = item.title,
                            body = item.description,
                            reason = item.reason,
                            personalNotes = item.personalNotes,
                            unlockDateMillis = item.unlockDateMillis
                        )
                    } else {
                        if (item.description.isNotBlank()) {
                            CloudBlueDetailCard(
                                icon = Icons.Outlined.AutoAwesome,
                                label = "Cerita Impian",
                                text = item.description
                            )
                        }
                        if (item.reason.isNotBlank()) {
                            CloudBlueDetailCard(
                                icon = Icons.Outlined.FavoriteBorder,
                                label = "Mengapa Ini Penting",
                                text = item.reason
                            )
                        }
                        if (item.personalNotes.isNotBlank()) {
                            CloudBlueDetailCard(
                                icon = Icons.Outlined.EditNote,
                                label = "Catatan Pribadi",
                                text = item.personalNotes
                            )
                        }
                    }
                    if (!hasAnyBody && item.photoPath.isBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = DreamWallPalette.CloudCard,
                            border = BorderStroke(1.dp, DreamWallPalette.CloudBorder)
                        ) {
                            Text(
                                text = "Ketuk ikon edit di kanan atas untuk menambahkan cerita, alasan, atau foto pendukung impianmu.",
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                color = DreamWallPalette.CloudInkSecondary,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                }

                // 3. Modern Segmented Status Pill Track (Cloud Blue)
                Text(
                    text = "Progres Impian",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = DreamWallPalette.CloudInkPrimary,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = DreamWallPalette.CloudPrimarySoft,
                    border = BorderStroke(1.dp, DreamWallPalette.CloudBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DreamStatuses.all.forEach { status ->
                            val selected = item.status == status
                            val shortLabel = when (status) {
                                DreamStatuses.SEDANG_DIUSAHAKAN -> "Proses"
                                DreamStatuses.TERWUJUD -> "Terwujud"
                                else -> "Harapan"
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clickable { onChangeStatus(status) }
                                    .testTag("dream_status_chip_$status"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) DreamWallPalette.CloudPrimary else Color.Transparent,
                                shadowElevation = if (selected) 2.dp else 0.dp
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 11.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = shortLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) Color.White else DreamWallPalette.CloudInkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LetterReadingPaperCard(
    title: String,
    body: String,
    reason: String,
    personalNotes: String,
    unlockDateMillis: Long
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFFFDFBF7),
        border = BorderStroke(1.dp, DreamWallPalette.CloudBorder),
        shadowElevation = 3.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle lined stationary texture for a warm, immersive letter reading feel
            Canvas(modifier = Modifier.matchParentSize()) {
                val marginX = 24.dp.toPx()
                drawLine(
                    color = Color(0x28D492A1),
                    start = Offset(marginX, 14.dp.toPx()),
                    end = Offset(marginX, size.height - 14.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                var ly = 44.dp.toPx()
                val step = 28.dp.toPx()
                while (ly < size.height - 16.dp.toPx()) {
                    drawLine(
                        color = Color(0x1E6582B4),
                        start = Offset(14.dp.toPx(), ly),
                        end = Offset(size.width - 14.dp.toPx(), ly),
                        strokeWidth = 0.8.dp.toPx()
                    )
                    ly += step
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 34.dp, end = 20.dp, top = 20.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Untuk diriku — $title",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = DreamWallPalette.CloudPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (unlockDateMillis > 0L) {
                        Text(
                            text = formatDreamDateShort(unlockDateMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = DreamWallPalette.CloudInkSecondary
                        )
                    }
                }
                if (body.isNotBlank()) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.Serif,
                            fontSize = 16.5.sp,
                            lineHeight = 28.sp,
                            letterSpacing = 0.15.sp
                        ),
                        color = DreamWallPalette.CloudInkPrimary
                    )
                }
                if (reason.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Harapan di Balik Surat Ini",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = DreamWallPalette.CloudPrimary
                        )
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Serif,
                                fontSize = 15.sp,
                                lineHeight = 25.sp
                            ),
                            color = DreamWallPalette.CloudInkPrimary
                        )
                    }
                }
                if (personalNotes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DreamWallPalette.CloudPrimarySoft.copy(alpha = 0.65f),
                        border = BorderStroke(0.8.dp, DreamWallPalette.CloudBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Catatan Tambahan",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = DreamWallPalette.CloudPrimary
                            )
                            Text(
                                text = personalNotes,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                color = DreamWallPalette.CloudInkPrimary
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HandDrawnHeartDoodle(
                        color = DreamWallPalette.CloudPrimary.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudBlueDetailCard(
    icon: ImageVector,
    label: String,
    text: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = DreamWallPalette.CloudCard,
        border = BorderStroke(1.dp, DreamWallPalette.CloudBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.size(26.dp),
                    shape = CircleShape,
                    color = DreamWallPalette.CloudPrimarySoft
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = DreamWallPalette.CloudPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp
                    ),
                    color = DreamWallPalette.CloudPrimary
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = DreamWallPalette.CloudInkPrimary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DreamWallEditorSheet(
    editingItem: DreamWallEntity?,
    onSave: (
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
        removeExistingPhoto: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(editingItem) { mutableStateOf(editingItem?.title.orEmpty()) }
    var description by remember(editingItem) { mutableStateOf(editingItem?.description.orEmpty()) }
    var reason by remember(editingItem) { mutableStateOf(editingItem?.reason.orEmpty()) }
    var personalNotes by remember(editingItem) { mutableStateOf(editingItem?.personalNotes.orEmpty()) }
    var targetTimeLabel by remember(editingItem) { mutableStateOf(editingItem?.targetTimeLabel.orEmpty()) }
    var paperType by remember(editingItem) { mutableStateOf(editingItem?.paperType ?: DreamPaperTypes.DREAM_NOTE) }
    var status by remember(editingItem) { mutableStateOf(editingItem?.status ?: DreamStatuses.BELUM_TERWUJUD) }
    var unlockDateMillis by remember(editingItem) { mutableLongStateOf(editingItem?.unlockDateMillis ?: 0L) }
    var pickedPhotoUri by remember(editingItem) { mutableStateOf<Uri?>(null) }
    var removeExistingPhoto by remember(editingItem) { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }

    var showReasonField by remember(editingItem) { mutableStateOf(!editingItem?.reason.isNullOrBlank()) }
    var showNotesField by remember(editingItem) { mutableStateOf(!editingItem?.personalNotes.isNullOrBlank()) }
    var showTargetField by remember(editingItem) { mutableStateOf(!editingItem?.targetTimeLabel.isNullOrBlank()) }

    val imagePicker = rememberSafeImagePicker(
        onImagePicked = { uri ->
            pickedPhotoUri = uri
            removeExistingPhoto = false
        }
    )

    if (showDatePicker) {
        val defaultDate = remember(unlockDateMillis) {
            if (unlockDateMillis > 0L) unlockDateMillis
            else Calendar.getInstance().apply { add(Calendar.MONTH, 6) }.timeInMillis
        }
        val dateState = rememberDatePickerState(initialSelectedDateMillis = defaultDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { unlockDateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    val previewPaperColor = when (paperType) {
        DreamPaperTypes.POLAROID -> DreamWallPalette.PaperPolaroid
        DreamPaperTypes.LETTER -> DreamWallPalette.PaperLetter
        DreamPaperTypes.STICKY_NOTE -> DreamWallPalette.PaperStickyLavender
        else -> DreamWallPalette.PaperIvory
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DreamWallPalette.CloudSurface,
        contentColor = DreamWallPalette.CloudInkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = if (editingItem == null) "Rangkai Impianmu" else "Sunting Kertas Impian",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = DreamWallPalette.CloudInkPrimary
                )
                Text(
                    text = "Pilih kertas dan lihat pratinjaunya langsung di dinding",
                    style = MaterialTheme.typography.bodySmall,
                    color = DreamWallPalette.CloudInkSecondary
                )
            }

            // 1. Live Interactive Paper Preview Stage
            LivePaperPreviewStage(
                title = title,
                paperType = paperType,
                targetTimeLabel = targetTimeLabel,
                unlockDateMillis = unlockDateMillis,
                status = status,
                pickedPhotoUri = pickedPhotoUri,
                existingPhotoPath = if (removeExistingPhoto) "" else editingItem?.photoPath.orEmpty()
            )

            // 2. Visual Paper Type Selector Cards (Shows mini-previews of all 4 paper styles)
            Text(
                text = "Pilih Jenis Kertas",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = DreamWallPalette.CloudInkPrimary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DreamPaperTypes.all.forEach { type ->
                    PaperTypePreviewOptionCard(
                        paperType = type,
                        selected = paperType == type,
                        onClick = { paperType = type }
                    )
                }
            }

            // 3. Tactile Stationery Writing Canvas
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = previewPaperColor,
                border = BorderStroke(
                    width = if (titleError) 1.4.dp else 1.dp,
                    color = if (titleError) DreamWallPalette.CloudDanger else DreamWallPalette.CloudBorder
                ),
                shadowElevation = 2.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (paperType == DreamPaperTypes.LETTER) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            var ly = 54.dp.toPx()
                            while (ly < size.height - 14.dp.toPx()) {
                                drawLine(
                                    color = Color(0x1E586B9B),
                                    start = Offset(16.dp.toPx(), ly),
                                    end = Offset(size.width - 16.dp.toPx(), ly),
                                    strokeWidth = 1f
                                )
                                ly += 26.dp.toPx()
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val hasExistingPhoto = !removeExistingPhoto && !editingItem?.photoPath.isNullOrBlank()
                        if (pickedPhotoUri != null || hasExistingPhoto) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(136.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                if (pickedPhotoUri != null) {
                                    AsyncImage(
                                        model = pickedPhotoUri,
                                        contentDescription = "Foto impian",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    LocalFileImage(
                                        path = editingItem?.photoPath.orEmpty(),
                                        contentDescription = "Foto impian",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            pickedPhotoUri = null
                                            removeExistingPhoto = true
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xAA1F2B4C)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Hapus foto",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .padding(5.dp)
                                                .size(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Tuliskan judul impianmu...",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Serif,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 19.sp
                                    ),
                                    color = DreamWallPalette.InkMuted.copy(alpha = 0.72f)
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = {
                                    title = it
                                    if (titleError && it.isNotBlank()) titleError = false
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 19.sp,
                                    color = DreamWallPalette.InkNavy
                                ),
                                cursorBrush = SolidColor(DreamWallPalette.CloudPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dream_editor_title_input")
                            )
                        }
                        if (titleError) {
                            Text(
                                text = "Tulis judul impianmu dulu ya.",
                                style = MaterialTheme.typography.labelSmall,
                                color = DreamWallPalette.CloudDanger
                            )
                        }

                        HorizontalDivider(color = DreamWallPalette.InkNavy.copy(alpha = 0.12f))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            if (description.isEmpty()) {
                                Text(
                                    text = if (paperType == DreamPaperTypes.LETTER) {
                                        "Tulis pesan hangat untuk dirimu di masa depan..."
                                    } else {
                                        "Ceritakan sedikit tentang impian ini atau hal indah yang ingin kamu wujudkan..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                    color = DreamWallPalette.InkMuted.copy(alpha = 0.74f)
                                )
                            }
                            BasicTextField(
                                value = description,
                                onValueChange = { description = it },
                                minLines = 3,
                                maxLines = 6,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    lineHeight = 22.sp,
                                    color = DreamWallPalette.InkNavy
                                ),
                                cursorBrush = SolidColor(DreamWallPalette.CloudPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dream_editor_description_input")
                            )
                        }
                    }
                }
            }

            // 4. Optional Keepsake Attachments
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OptionalDetailPill(
                    icon = Icons.Outlined.AddPhotoAlternate,
                    label = if (pickedPhotoUri != null || (!removeExistingPhoto && !editingItem?.photoPath.isNullOrBlank())) "Ganti Foto" else "Foto",
                    active = pickedPhotoUri != null || (!removeExistingPhoto && !editingItem?.photoPath.isNullOrBlank()),
                    onClick = { imagePicker.launchGallery() },
                    modifier = Modifier.testTag("dream_editor_photo_button")
                )
                OptionalDetailPill(
                    icon = Icons.Outlined.FavoriteBorder,
                    label = "Alasan",
                    active = showReasonField || reason.isNotBlank(),
                    onClick = { showReasonField = !showReasonField }
                )
                OptionalDetailPill(
                    icon = Icons.Outlined.EditNote,
                    label = "Catatan",
                    active = showNotesField || personalNotes.isNotBlank(),
                    onClick = { showNotesField = !showNotesField }
                )
                OptionalDetailPill(
                    icon = Icons.Outlined.Schedule,
                    label = targetTimeLabel.ifBlank { "Target waktu" },
                    active = showTargetField || targetTimeLabel.isNotBlank(),
                    onClick = { showTargetField = !showTargetField }
                )
                if (paperType == DreamPaperTypes.LETTER) {
                    OptionalDetailPill(
                        icon = Icons.Outlined.CalendarToday,
                        label = if (unlockDateMillis > 0L) formatDreamDateShort(unlockDateMillis) else "Tanggal buka",
                        active = unlockDateMillis > 0L,
                        onClick = { showDatePicker = true },
                        modifier = Modifier.testTag("dream_editor_unlock_date_button")
                    )
                }
            }

            AnimatedVisibility(visible = showReasonField) {
                StationeryInlineNoteRow(
                    label = "Mengapa ini penting?",
                    placeholder = "Karena ini membuat hidup terasa lebih bermakna...",
                    value = reason,
                    onValueChange = { reason = it },
                    modifier = Modifier.testTag("dream_editor_reason_input")
                )
            }

            AnimatedVisibility(visible = showNotesField) {
                StationeryInlineNoteRow(
                    label = "Catatan kecil untuk diri sendiri",
                    placeholder = "Langkah kecil yang bisa dimulai minggu ini...",
                    value = personalNotes,
                    onValueChange = { personalNotes = it },
                    modifier = Modifier.testTag("dream_editor_notes_input")
                )
            }

            AnimatedVisibility(visible = showTargetField) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Tahun ini", "Akhir 2027", "Suatu hari nanti").forEach { preset ->
                            FilterChip(
                                selected = targetTimeLabel == preset,
                                onClick = { targetTimeLabel = if (targetTimeLabel == preset) "" else preset },
                                label = { Text(preset, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DreamWallPalette.CloudPrimary,
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White,
                                    labelColor = DreamWallPalette.CloudInkSecondary
                                )
                            )
                        }
                    }
                    StationeryInlineNoteRow(
                        label = "Atau tulis target waktumu",
                        placeholder = "Mis. Musim semi tahun depan",
                        value = targetTimeLabel,
                        onValueChange = { targetTimeLabel = it },
                        singleLine = true,
                        modifier = Modifier.testTag("dream_editor_target_input")
                    )
                }
            }

            if (editingItem != null) {
                Text(
                    text = "Status Impian",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = DreamWallPalette.CloudInkPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DreamStatuses.all.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(DreamStatuses.labelOf(st), maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DreamWallPalette.CloudPrimary,
                                selectedLabelColor = Color.White,
                                containerColor = Color.White,
                                labelColor = DreamWallPalette.CloudInkSecondary
                            )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(0.36f)
                        .height(48.dp)
                        .testTag("dream_editor_cancel_button"),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, DreamWallPalette.CloudBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DreamWallPalette.CloudInkSecondary)
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            titleError = true
                            return@Button
                        }
                        onSave(
                            editingItem?.id ?: 0L,
                            title,
                            description,
                            reason,
                            personalNotes,
                            paperType,
                            targetTimeLabel,
                            unlockDateMillis,
                            status,
                            pickedPhotoUri,
                            removeExistingPhoto
                        )
                    },
                    modifier = Modifier
                        .weight(0.64f)
                        .height(48.dp)
                        .testTag("dream_editor_save_button"),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DreamWallPalette.CloudPrimary,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (editingItem == null) "Tempelkan ke Wall" else "Simpan Perubahan")
                }
            }
        }
    }
}

@Composable
private fun LivePaperPreviewStage(
    title: String,
    paperType: String,
    targetTimeLabel: String,
    unlockDateMillis: Long,
    status: String,
    pickedPhotoUri: Uri?,
    existingPhotoPath: String
) {
    val previewTitle = title.trim().ifBlank {
        when (paperType) {
            DreamPaperTypes.POLAROID -> "Kenangan masa depan"
            DreamPaperTypes.LETTER -> "Surat untuk diriku"
            DreamPaperTypes.STICKY_NOTE -> "Harapan kecil"
            else -> "Hope"
        }
    }
    val previewEntity = remember(
        previewTitle,
        paperType,
        targetTimeLabel,
        unlockDateMillis,
        status,
        existingPhotoPath
    ) {
        DreamWallEntity(
            id = -1L,
            title = previewTitle,
            paperType = paperType,
            targetTimeLabel = targetTimeLabel,
            unlockDateMillis = unlockDateMillis,
            status = status,
            photoPath = existingPhotoPath,
            slotIndex = 1
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        DreamWallPalette.WallTop,
                        DreamWallPalette.WallMid,
                        DreamWallPalette.WallLower
                    )
                )
            )
            .padding(vertical = 14.dp, horizontal = 16.dp)
            .testTag("dream_editor_live_preview"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val beam = Path().apply {
                moveTo(size.width * 0.55f, 0f)
                lineTo(size.width * 0.80f, 0f)
                lineTo(size.width, size.height)
                lineTo(size.width * 0.72f, size.height)
                close()
            }
            drawPath(beam, color = Color(0x22FFF9EE))
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.width(156.dp)) {
                if (paperType == DreamPaperTypes.POLAROID && pickedPhotoUri != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .rotate(-2.5f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .shadow(7.dp, RoundedCornerShape(3.5.dp))
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(3.5.dp),
                                color = DreamWallPalette.PaperPolaroid,
                                border = BorderStroke(0.5.dp, Color(0x1A2E3C62))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AsyncImage(
                                        model = pickedPhotoUri,
                                        contentDescription = previewTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1.0f)
                                            .clip(RoundedCornerShape(1.5.dp))
                                    )
                                    Text(
                                        text = previewTitle,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Serif,
                                            fontStyle = FontStyle.Italic,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp
                                        ),
                                        color = DreamWallPalette.InkNavy,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .width(42.dp)
                                .height(12.dp)
                                .background(DreamWallPalette.TapeColor, RoundedCornerShape(1.dp))
                        )
                    }
                } else {
                    DreamWallPaperCard(
                        item = previewEntity,
                        slotIndex = if (paperType == DreamPaperTypes.STICKY_NOTE) 1 else 0,
                        rotationDeg = -2.5f,
                        nowMillis = System.currentTimeMillis(),
                        isHiddenForLift = false,
                        onPositioned = { _, _ -> },
                        onClick = null
                    )
                }
            }

            Text(
                text = "Pratinjau ${DreamPaperTypes.labelOf(paperType)}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = DreamWallPalette.HeaderWhite.copy(alpha = 0.92f)
            )
        }
    }
}

@Composable
private fun PaperTypePreviewOptionCard(
    paperType: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val label = DreamPaperTypes.labelOf(paperType)
    Surface(
        modifier = Modifier
            .width(92.dp)
            .clickable(onClick = onClick)
            .testTag("dream_paper_type_chip_$paperType"),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Color.White else DreamWallPalette.CloudPrimarySoft,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) DreamWallPalette.CloudPrimary else DreamWallPalette.CloudBorder
        ),
        shadowElevation = if (selected) 4.dp else 0.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                PaperMiniThumbnail(paperType = paperType)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    color = if (selected) DreamWallPalette.CloudPrimary else DreamWallPalette.CloudInkSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(DreamWallPalette.CloudPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PaperMiniThumbnail(paperType: String) {
    Box(
        modifier = Modifier.size(width = 58.dp, height = 46.dp),
        contentAlignment = Alignment.Center
    ) {
        when (paperType) {
            DreamPaperTypes.POLAROID -> {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 44.dp)
                        .rotate(3f)
                        .shadow(2.dp, RoundedCornerShape(2.dp))
                        .background(DreamWallPalette.PaperPolaroid, RoundedCornerShape(2.dp))
                        .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 10.dp)
                ) {
                    DreamHorizonPlaceholder(modifier = Modifier.fillMaxSize())
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(width = 16.dp, height = 5.dp)
                        .background(DreamWallPalette.TapeColor)
                )
            }
            DreamPaperTypes.LETTER -> {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 42.dp)
                        .rotate(-2f)
                        .shadow(2.dp, RoundedCornerShape(2.dp))
                        .background(DreamWallPalette.PaperLetter, RoundedCornerShape(2.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        for (i in 0..3) {
                            drawCircle(
                                color = DreamWallPalette.WallMid,
                                radius = 1.6.dp.toPx(),
                                center = Offset(4.dp.toPx(), 7.dp.toPx() + i * 9.dp.toPx())
                            )
                        }
                        for (i in 0..2) {
                            drawLine(
                                color = Color(0x45586B9B),
                                start = Offset(9.dp.toPx(), 12.dp.toPx() + i * 10.dp.toPx()),
                                end = Offset(size.width - 5.dp.toPx(), 12.dp.toPx() + i * 10.dp.toPx()),
                                strokeWidth = 1f
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(DreamWallPalette.PushpinBlue)
                )
            }
            DreamPaperTypes.STICKY_NOTE -> {
                Box(
                    modifier = Modifier
                        .size(width = 44.dp, height = 40.dp)
                        .rotate(3f)
                        .shadow(2.dp, RoundedCornerShape(2.dp))
                        .background(DreamWallPalette.PaperStickyLavender, RoundedCornerShape(2.dp))
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val path = Path().apply {
                            moveTo(6.dp.toPx(), size.height - 6.dp.toPx())
                            lineTo(size.width * 0.4f, size.height - 14.dp.toPx())
                            lineTo(size.width * 0.56f, size.height - 18.dp.toPx())
                            lineTo(size.width * 0.72f, size.height - 13.dp.toPx())
                            lineTo(size.width - 6.dp.toPx(), size.height - 6.dp.toPx())
                        }
                        drawPath(
                            path = path,
                            color = DreamWallPalette.InkSlate.copy(alpha = 0.45f),
                            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(width = 16.dp, height = 5.dp)
                        .background(DreamWallPalette.TapeColor)
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .size(width = 46.dp, height = 38.dp)
                        .rotate(-3f)
                        .shadow(2.dp, RoundedCornerShape(2.dp))
                        .background(DreamWallPalette.PaperIvory, RoundedCornerShape(2.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    HandDrawnHeartDoodle(
                        color = DreamWallPalette.InkSlate,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(width = 16.dp, height = 5.dp)
                        .background(DreamWallPalette.TapeColor)
                )
            }
        }
    }
}

@Composable
private fun OptionalDetailPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (active) DreamWallPalette.CloudPrimarySoft else Color.White,
        border = BorderStroke(
            width = 1.dp,
            color = if (active) DreamWallPalette.CloudPrimary else DreamWallPalette.CloudBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) DreamWallPalette.CloudPrimary else DreamWallPalette.CloudInkSecondary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (active) DreamWallPalette.CloudPrimary else DreamWallPalette.CloudInkSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StationeryInlineNoteRow(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, DreamWallPalette.CloudBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = DreamWallPalette.CloudPrimary
            )
            Box(modifier = Modifier.fillMaxWidth()) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodySmall,
                        color = DreamWallPalette.CloudInkSecondary.copy(alpha = 0.68f)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    maxLines = if (singleLine) 1 else 4,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = DreamWallPalette.CloudInkPrimary),
                    cursorBrush = SolidColor(DreamWallPalette.CloudPrimary),
                    modifier = modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
internal fun DreamWallDeleteDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DreamWallPalette.CloudSurface,
        titleContentColor = DreamWallPalette.CloudInkPrimary,
        textContentColor = DreamWallPalette.CloudInkSecondary,
        title = { Text("Lepas dari Dream Wall?") },
        text = { Text("Impian “$title” akan dihapus secara permanen dari dindingmu.") },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("dream_delete_confirm_button")
            ) {
                Text("Hapus", color = DreamWallPalette.CloudDanger, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = DreamWallPalette.CloudInkSecondary)
            }
        }
    )
}

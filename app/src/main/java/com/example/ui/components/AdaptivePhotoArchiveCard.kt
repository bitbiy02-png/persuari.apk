package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ZoomOutMap
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MediaItemEntity
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File

/**
 * Adaptive Photo Card (Part 2):
 * Displays Landscape photos horizontally (full width top, editorial notes stacked cleanly below)
 * and Square photos in a balanced 1:1 composition so wide memories are never compressed into a
 * narrow vertical slot.
 */
@Composable
fun AdaptivePhotoArchiveCard(
    item: MediaItemEntity,
    orientation: MediaOrientation,
    aspectRatio: Float,
    pageNumber: Int,
    totalPages: Int,
    collectionName: String,
    onImageClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    scrollableContent: Boolean = true
) {
    val uColors = LocalUniverseColors.current
    val file = remember(item.filePath) { File(item.filePath) }
    val fileExists = remember(item.filePath) { item.filePath.isNotBlank() && file.exists() }
    val frameAspect = when (orientation) {
        MediaOrientation.LANDSCAPE -> aspectRatio.coerceIn(1.22f, 2.10f)
        MediaOrientation.SQUARE -> 1.0f
        MediaOrientation.PORTRAIT -> aspectRatio.coerceIn(0.65f, 0.88f)
    }
    val cardTag = when (orientation) {
        MediaOrientation.LANDSCAPE -> "photo_landscape_card"
        MediaOrientation.SQUARE -> "photo_square_card"
        MediaOrientation.PORTRAIT -> "photo_portrait_card"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(20.dp))
            .testTag(cardTag),
        shape = RoundedCornerShape(20.dp),
        color = uColors.flipbookPaperBg,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.38f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (scrollableContent) Modifier.verticalScroll(rememberScrollState())
                    else Modifier
                )
        ) {
            // Top: Full-width Horizontal / Square Frame preserving original composition
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(frameAspect)
                        .clickable(enabled = fileExists, onClick = onImageClick),
                    shape = RoundedCornerShape(14.dp),
                    color = uColors.cardSurfaceSolid,
                    border = BorderStroke(1.dp, uColors.flipbookPaperInk.copy(alpha = 0.14f))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (!fileExists) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BrokenImage,
                                    contentDescription = "Berkas foto tidak tersedia",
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
                                color = Color.Black.copy(alpha = 0.48f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ZoomOutMap,
                                    contentDescription = "Perbesar foto",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .padding(6.dp)
                                        .size(15.dp)
                                )
                            }
                        }
                    }
                }

                // Subtle masking tape accent at top center
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-4).dp)
                        .width(52.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF9AC5AF).copy(alpha = 0.72f))
                )
            }

            // Bottom: Editorial Story, Date, Tags & Counter
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(uColors.flipbookPaperAltBg)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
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
                            .size(18.dp)
                            .clickable(onClick = onToggleFavorite)
                    )
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        lineHeight = 25.sp
                    ),
                    color = uColors.flipbookPaperInk,
                    maxLines = 2,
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
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = item.description.ifBlank {
                        "Potret kenangan lanskap yang tersimpan di halaman arsip ini."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = uColors.flipbookPaperInk.copy(alpha = 0.80f),
                    maxLines = if (scrollableContent) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis
                )

                if (item.tags.isNotBlank()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (orientation == MediaOrientation.LANDSCAPE) "FOTO LANSKAP" else "FOTO",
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
                        color = uColors.flipbookPaperInk.copy(alpha = 0.70f)
                    )
                }
            }
        }
    }
}

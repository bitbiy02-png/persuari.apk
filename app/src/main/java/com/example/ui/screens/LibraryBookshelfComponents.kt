package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CuratedItemEntity
import com.example.ui.components.BoundedAsyncImage
import com.example.ui.components.LocalFileImage
import com.example.ui.components.UniverseTagChip
import com.example.ui.components.formatShortDate
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

data class BookshelfItemUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String = "",
    val imagePath: String = "",
    val accentHint: Color? = null,
    val testTag: String? = null,
    val isAddTile: Boolean = false,
    val onClick: () -> Unit
)

data class BookshelfRowUi(
    val id: String,
    val title: String,
    val countLabel: String,
    val glassColor: Color,
    val items: List<BookshelfItemUi>,
    val onHeaderClick: () -> Unit
)

val ShelfGlassAmber = Color(0xFFF0A64B)
val ShelfGlassBlue = Color(0xFF56A1F2)
val ShelfGlassPink = Color(0xFFE575BC)
val ShelfGlassRed = Color(0xFFEB5D5D)
val ShelfGlassSage = Color(0xFF4BA886)
val ShelfGlassIndigo = Color(0xFF7B7DE2)

private data class CoverPalette(
    val bg: Color,
    val accent: Color,
    val accentAlt: Color,
    val textColor: Color,
    val styleIndex: Int
)

private val curatedCoverPalettes = listOf(
    CoverPalette(Color(0xFFF5F1E6), Color(0xFFD93B2B), Color(0xFF1E509E), Color(0xFF18191C), 0), // Bauhaus cream
    CoverPalette(Color(0xFFE43B26), Color(0xFF151618), Color(0xFFF6EFE4), Color(0xFF141517), 1), // Dieter Rams red
    CoverPalette(Color(0xFFF0B228), Color(0xFFC73322), Color(0xFF202226), Color(0xFF191B1E), 2), // Ochre kettle
    CoverPalette(Color(0xFF1A4388), Color(0xFF69B0F5), Color(0xFFF7F5EF), Color(0xFFF9F8F4), 3), // Cobalt blue
    CoverPalette(Color(0xFF1B1C22), Color(0xFFD67E3B), Color(0xFFEAE3D5), Color(0xFFF6F2E9), 4), // Editorial dark
    CoverPalette(Color(0xFFEFECE4), Color(0xFF426A5A), Color(0xFFC86D4B), Color(0xFF1E2224), 5)  // Paper serif
)

private fun coverPaletteForKey(key: String, overrideAccent: Color? = null): CoverPalette {
    val hash = abs(key.hashCode())
    val base = curatedCoverPalettes[hash % curatedCoverPalettes.size]
    return if (overrideAccent != null && hash % 3 == 0) {
        base.copy(accent = overrideAccent)
    } else {
        base
    }
}

@Composable
fun GlassBookshelfSection(
    shelf: BookshelfRowUi,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val canScrollLeft by remember { derivedStateOf { listState.canScrollBackward } }
    val canScrollRight by remember { derivedStateOf { listState.canScrollForward } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp)
    ) {
        // Section Header: Category title on left, "<count>  <  >" on right (matching video exactly)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = shelf.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                ),
                color = Color(0xFF191B1E),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable { shelf.onHeaderClick() }
                    .padding(vertical = 4.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = shelf.countLabel,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = Color(0xFF7D7B75),
                    modifier = Modifier
                        .clickable { shelf.onHeaderClick() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                IconButton(
                    onClick = {
                        scope.launch {
                            listState.animateScrollBy(-360f)
                        }
                    },
                    enabled = canScrollLeft,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Geser rak ${shelf.title} ke kiri",
                        tint = if (canScrollLeft) Color(0xFF3E3D3A) else Color(0xFFB8B5AE),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = {
                        scope.launch {
                            listState.animateScrollBy(360f)
                        }
                    },
                    enabled = canScrollRight,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Geser rak ${shelf.title} ke kanan",
                        tint = if (canScrollRight) Color(0xFF3E3D3A) else Color(0xFFB8B5AE),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Books + Translucent Glass Shelf Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(166.dp)
        ) {
            // Soft cast shadow beneath the shelf bar onto the wall
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(20.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.14f),
                                Color.Black.copy(alpha = 0.04f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // Horizontal sliding book covers sitting behind the glass shelf
            LazyRow(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .padding(bottom = 14.dp),
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                items(
                    items = shelf.items,
                    key = { it.id },
                    contentType = { if (it.isAddTile) "add_tile" else "book_cover" }
                ) { item ->
                    ShelfBookCoverCard(item = item)
                }
            }

            // Signature Foreground Translucent Colored Glass Shelf + Metallic Pins
            TranslucentGlassShelfBar(
                glassColor = shelf.glassColor,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 6.dp)
            )
        }
    }
}

@Composable
private fun TranslucentGlassShelfBar(
    glassColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        glassColor.copy(alpha = 0.36f),
                        glassColor.copy(alpha = 0.50f),
                        glassColor.copy(alpha = 0.62f)
                    )
                )
            )
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.06f),
                        Color.White.copy(alpha = 0.20f)
                    )
                )
            )
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f),
                        glassColor.copy(alpha = 0.45f)
                    )
                ),
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        // Top specular glass highlight edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .align(Alignment.TopCenter)
                .background(Color.White.copy(alpha = 0.52f))
        )

        // Left metallic silver mounting pin
        SilverShelfPin(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp)
        )

        // Right metallic silver mounting pin
        SilverShelfPin(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp)
        )
    }
}

@Composable
private fun SilverShelfPin(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(9.dp)
            .shadow(2.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFF4F5F7),
                        Color(0xFF9EA4AD),
                        Color(0xFFDCE0E6)
                    )
                )
            )
            .border(0.6.dp, Color(0xFF6B7078), CircleShape)
    )
}

@Composable
fun ShelfBookCoverCard(
    item: BookshelfItemUi,
    modifier: Modifier = Modifier
) {
    val cardModifier = modifier
        .width(102.dp)
        .height(148.dp)
        .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier)
        .shadow(elevation = 6.dp, shape = RoundedCornerShape(3.dp), clip = false)
        .clip(RoundedCornerShape(3.dp))
        .clickable { item.onClick() }

    if (item.isAddTile) {
        Surface(
            modifier = cardModifier,
            shape = RoundedCornerShape(3.dp),
            color = Color(0xFFFDFBF6),
            border = BorderStroke(1.dp, Color(0xFFD5CEC2))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                BookSpineCreaseOverlay()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF141414)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = item.title,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = InkCharcoal,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.subtitle.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.2.sp),
                            color = InkMuted,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        return
    }

    val hasRealImage = remember(item.imagePath) {
        item.imagePath.isNotBlank() && File(item.imagePath).exists()
    }
    if (hasRealImage) {
        Box(modifier = cardModifier.background(Color(0xFF202226))) {
            LocalFileImage(
                path = item.imagePath,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.68f)
                            )
                        )
                    )
            )
            BookSpineCreaseOverlay()
            if (item.badge.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = item.badge.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.6.sp),
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 8.dp, end = 8.dp, bottom = 36.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        BookCoverVisual(
            title = item.title,
            subtitle = item.subtitle,
            badge = item.badge,
            accentOverride = item.accentHint,
            modifier = cardModifier
        )
    }
}

@Composable
fun BookCoverVisual(
    title: String,
    subtitle: String,
    badge: String = "",
    accentOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val palette = remember(title, subtitle, accentOverride) {
        coverPaletteForKey("$title|$subtitle", accentOverride)
    }

    Box(
        modifier = modifier
            .background(palette.bg)
    ) {
        // Bauhaus / Swiss editorial graphic composition behind typography
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (palette.styleIndex) {
                0 -> {
                    // Bauhaus blocks (like cover 1 in video)
                    drawRect(
                        color = palette.accent,
                        topLeft = Offset(w * 0.52f, h * 0.14f),
                        size = Size(w * 0.48f, h * 0.36f)
                    )
                    drawRect(
                        color = palette.accentAlt,
                        topLeft = Offset(w * 0.22f, h * 0.50f),
                        size = Size(w * 0.42f, h * 0.24f)
                    )
                    drawRect(
                        color = Color(0xFF18191C),
                        topLeft = Offset(w * 0.64f, h * 0.62f),
                        size = Size(w * 0.22f, h * 0.12f)
                    )
                }
                1 -> {
                    // Dieter Rams / Swiss bold band
                    drawRect(
                        color = palette.accentAlt.copy(alpha = 0.14f),
                        topLeft = Offset(0f, h * 0.72f),
                        size = Size(w, h * 0.28f)
                    )
                    drawCircle(
                        color = palette.accent,
                        radius = w * 0.08f,
                        center = Offset(w * 0.80f, h * 0.16f)
                    )
                }
                2 -> {
                    // Warm ochre graphic with circular seal
                    drawCircle(
                        color = palette.accent,
                        radius = w * 0.24f,
                        center = Offset(w * 0.62f, h * 0.68f)
                    )
                    drawLine(
                        color = palette.accentAlt.copy(alpha = 0.5f),
                        start = Offset(w * 0.14f, h * 0.44f),
                        end = Offset(w * 0.86f, h * 0.44f),
                        strokeWidth = 2f
                    )
                }
                3 -> {
                    // Cobalt monograph frame
                    drawRect(
                        color = palette.accent,
                        topLeft = Offset(w * 0.16f, h * 0.22f),
                        size = Size(w * 0.68f, h * 0.48f)
                    )
                }
                4 -> {
                    // Dark cosmic monograph with sun/planet disc
                    drawCircle(
                        color = palette.accent,
                        radius = w * 0.26f,
                        center = Offset(w * 0.50f, h * 0.32f)
                    )
                    drawRect(
                        color = palette.accentAlt.copy(alpha = 0.12f),
                        topLeft = Offset(w * 0.14f, h * 0.64f),
                        size = Size(w * 0.72f, h * 0.02f)
                    )
                }
                else -> {
                    // Classic ivory serif monograph with terracotta dot
                    drawCircle(
                        color = palette.accentAlt,
                        radius = w * 0.12f,
                        center = Offset(w * 0.76f, h * 0.20f)
                    )
                    drawRect(
                        color = palette.accent.copy(alpha = 0.22f),
                        topLeft = Offset(0f, h * 0.72f),
                        size = Size(w, h * 0.28f)
                    )
                }
            }
        }

        // Physical left book spine shading
        BookSpineCreaseOverlay()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 11.dp, end = 9.dp, top = 11.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (badge.isNotBlank()) {
                Text(
                    text = badge.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textColor.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Spacer(Modifier.height(4.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = if (palette.styleIndex == 0 || palette.styleIndex == 5 || palette.styleIndex == 4) {
                        MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            lineHeight = 16.sp
                        )
                    } else {
                        MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            lineHeight = 15.5.sp
                        )
                    },
                    color = palette.textColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            letterSpacing = 0.2.sp
                        ),
                        color = palette.textColor.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BookSpineCreaseOverlay() {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(6.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.26f),
                        Color.Transparent
                    )
                )
            )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBookBottomSheet(
    onSaveBook: (
        title: String,
        author: String,
        shelfGenre: String,
        status: String,
        notes: String,
        coverUri: Uri?,
        isFavorite: Boolean
    ) -> Unit,
    onQuickAction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Tambah Buku, 1 = Menu Pustaka
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("Desain") }
    var status by remember { mutableStateOf("Sedang Dibaca") }
    var notes by remember { mutableStateOf("") }
    var coverUri by remember { mutableStateOf<Uri?>(null) }
    var isFavorite by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) coverUri = uri
    }

    val genrePresets = listOf("Desain", "Psikologi", "Novel", "Misteri", "Filsafat", "Sastra", "Sains")
    val statusPresets = listOf("Sedang Dibaca", "Ingin Dibaca", "Selesai")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PaperCardSurface,
        contentColor = InkCharcoal
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Tambah ke Pustaka",
                style = MaterialTheme.typography.headlineMedium,
                color = InkCharcoal
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UniverseTagChip(
                    label = "Tambah Buku",
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 }
                )
                UniverseTagChip(
                    label = "Konten Pustaka Lain",
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeTab == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(78.dp)
                                .height(114.dp)
                                .shadow(5.dp, RoundedCornerShape(4.dp))
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                        ) {
                            if (coverUri != null) {
                                BoundedAsyncImage(
                                    model = coverUri,
                                    contentDescription = "Pratinjau sampul",
                                    contentScale = ContentScale.Crop,
                                    maxDecodePx = 480,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                BookCoverVisual(
                                    title = title.ifBlank { "Judul Buku" },
                                    subtitle = author.ifBlank { "Penulis" },
                                    badge = genre,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Judul Buku") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_book_title_input"),
                                colors = universeTextFieldColors()
                            )
                            OutlinedTextField(
                                value = author,
                                onValueChange = { author = it },
                                label = { Text("Penulis") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_book_author_input"),
                                colors = universeTextFieldColors()
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, HairlineBorder)
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, tint = InkCharcoal, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (coverUri != null) "Ganti Gambar Sampul ✓" else "Pilih Foto Sampul dari Galeri (Opsional)",
                            color = InkCharcoal
                        )
                    }

                    Text("Pilih Rak / Genre", style = MaterialTheme.typography.labelLarge, color = InkCharcoal)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        genrePresets.forEach { preset ->
                            UniverseTagChip(
                                label = preset,
                                selected = genre.equals(preset, ignoreCase = true),
                                onClick = { genre = preset }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = genre,
                        onValueChange = { genre = it },
                        label = { Text("Atau tulis nama rak kustom") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = universeTextFieldColors()
                    )

                    Text("Status Baca", style = MaterialTheme.typography.labelLarge, color = InkCharcoal)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        statusPresets.forEach { st ->
                            UniverseTagChip(
                                label = st,
                                selected = status == st,
                                onClick = { status = st }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Catatan atau Kutipan (Opsional)") },
                        minLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = universeTextFieldColors()
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.clickable { isFavorite = !isFavorite }
                    ) {
                        Checkbox(
                            checked = isFavorite,
                            onCheckedChange = { isFavorite = it },
                            colors = CheckboxDefaults.colors(checkedColor = Color(0xFF141414))
                        )
                        Text("Tandai sebagai buku favorit", color = InkCharcoal, style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    val quickLinks = listOf(
                        Triple("JOURNAL", "Tulis Jurnal Pribadi", Icons.Outlined.Book),
                        Triple("ARTICLE", "Tulis Artikel & Esai", Icons.AutoMirrored.Outlined.Article),
                        Triple("NOTE", "Catat Ide Singkat", Icons.AutoMirrored.Outlined.StickyNote2),
                        Triple("PHOTO", "Unggah Foto ke Arsip", Icons.Outlined.PhotoLibrary),
                        Triple("VIDEO", "Unggah Video ke Arsip", Icons.Outlined.VideoLibrary),
                        Triple("SKETCH", "Buka Buku Sketsa", Icons.Outlined.Brush),
                        Triple("COLLECTION", "Buat Koleksi Baru", Icons.Outlined.CollectionsBookmark),
                        Triple("PRODUCTIVITY", "Tugas & Kalender", Icons.AutoMirrored.Outlined.EventNote),
                        Triple("BROWSER", "Browser Pengetahuan", Icons.Outlined.Public)
                    )
                    quickLinks.forEachIndexed { idx, (key, label, icon) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onQuickAction(key) }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SandSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = null, tint = InkCharcoal, modifier = Modifier.size(20.dp))
                            }
                            Text(label, style = MaterialTheme.typography.titleMedium, color = InkCharcoal, modifier = Modifier.weight(1f))
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = InkMuted)
                        }
                        if (idx < quickLinks.lastIndex) {
                            HorizontalDivider(thickness = 0.5.dp, color = HairlineBorder)
                        }
                    }
                }
            }

            if (activeTab == 0) {
                Button(
                    onClick = {
                        onSaveBook(
                            title,
                            author,
                            genre.ifBlank { "Buku Pilihan" },
                            status,
                            notes,
                            coverUri,
                            isFavorite
                        )
                    },
                    enabled = title.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF141414),
                        contentColor = Color.White,
                        disabledContainerColor = WarmStone,
                        disabledContentColor = InkMuted
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_book_button")
                ) {
                    Text("Simpan ke Rak Buku", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailBottomSheet(
    book: CuratedItemEntity,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val parts = book.statusOrTag.split("•").map { it.trim() }.filter { it.isNotBlank() }
    val shelfName = parts.getOrNull(0) ?: "Buku Pilihan"
    val readStatus = parts.getOrNull(1) ?: ""

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PaperCardSurface,
        contentColor = InkCharcoal
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .width(104.dp)
                        .height(152.dp)
                        .shadow(8.dp, RoundedCornerShape(4.dp))
                        .clip(RoundedCornerShape(4.dp))
                ) {
                    val hasBookImage = remember(book.imagePath) {
                        book.imagePath.isNotBlank() && File(book.imagePath).exists()
                    }
                    if (hasBookImage) {
                        LocalFileImage(
                            path = book.imagePath,
                            contentDescription = book.title,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        BookCoverVisual(
                            title = book.title,
                            subtitle = book.creatorOrSubtitle,
                            badge = shelfName,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UniverseTagChip(label = shelfName, selected = true)
                        if (readStatus.isNotBlank()) {
                            UniverseTagChip(label = readStatus, selected = false)
                        }
                    }
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkCharcoal
                    )
                    if (book.creatorOrSubtitle.isNotBlank()) {
                        Text(
                            text = "Oleh ${book.creatorOrSubtitle}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                    }
                    Text(
                        text = "Disimpan ${formatShortDate(book.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
            }

            if (book.notes.isNotBlank()) {
                Surface(
                    color = PaperCreamBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "CATATAN & KUTIPAN",
                            style = MaterialTheme.typography.labelSmall,
                            color = Terracotta
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = book.notes,
                            style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                            color = InkCharcoal
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleFavorite,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (book.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorit",
                        tint = if (book.isFavorite) Terracotta else InkCharcoal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (book.isFavorite) "Difavoritkan" else "Favorit", color = InkCharcoal)
                }

                Button(
                    onClick = onEdit,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF141414), contentColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sunting")
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(InkError.copy(alpha = 0.1f))
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Hapus buku", tint = InkError)
                }
            }
        }
    }
}

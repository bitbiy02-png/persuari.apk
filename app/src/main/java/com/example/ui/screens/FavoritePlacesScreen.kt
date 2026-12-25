package com.example.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.collections.PlaceMediaArchive
import com.example.data.collections.PlaceMediaDraft
import com.example.data.collections.PlaceMediaItem
import com.example.data.local.CuratedItemEntity
import com.example.data.local.CuratedKinds
import com.example.ui.UniverseUiState
import com.example.ui.collections.OceanBlueBackground
import com.example.ui.collections.OceanBlueColors
import com.example.ui.collections.OceanPalette
import com.example.ui.collections.rememberOceanPalette
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LocalFileImage
import com.example.ui.components.StudioFloatingTopBar
import com.example.ui.components.formatFullDate
import com.example.ui.components.formatShortDate
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File
import java.util.Locale

private val DEFAULT_CITY_SUGGESTIONS = listOf("Bandung", "Surabaya", "Yogyakarta", "Jakarta", "Bali", "Malang")
private val PLACE_MOOD_PRESETS = listOf("Tenang", "Nostalgia", "Favorit", "Pernah Dikunjungi", "Senja", "Impian")

internal fun CuratedItemEntity.placeMediaItems(): List<PlaceMediaItem> =
    PlaceMediaArchive.parseExistingFiles(this)

internal fun CuratedItemEntity.hasPlaceVideo(): Boolean =
    PlaceMediaArchive.parse(this).any { it.isVideo && File(it.path).exists() }

internal fun CuratedItemEntity.hasPlacePhoto(): Boolean =
    PlaceMediaArchive.parse(this).any { !it.isVideo && File(it.path).exists() } ||
        (imagePath.isNotBlank() && File(imagePath).exists())

internal fun CuratedItemEntity.placeCityLabel(): String =
    creatorOrSubtitle.trim().ifBlank { "Lainnya" }

internal fun CuratedItemEntity.placeMemoryDateMillis(): Long =
    if (unlockDateMillis > 0L) unlockDateMillis else createdAt

data class PlaceCityAlbum(
    val cityName: String,
    val count: Int,
    val videoCount: Int,
    val coverImagePath: String,
    val latestTitle: String
)

internal fun buildPlaceCityAlbums(places: List<CuratedItemEntity>): List<PlaceCityAlbum> {
    return places
        .groupBy { it.placeCityLabel() }
        .entries
        .map { (city, items) ->
            val sorted = items.sortedByDescending { it.placeMemoryDateMillis() }
            val cover = sorted.firstNotNullOfOrNull { entity ->
                val media = PlaceMediaArchive.parseExistingFiles(entity)
                val fromMedia = PlaceMediaArchive.primaryCoverPath(media)
                when {
                    fromMedia.isNotBlank() && File(fromMedia).exists() -> fromMedia
                    entity.imagePath.isNotBlank() && File(entity.imagePath).exists() -> entity.imagePath
                    else -> null
                }
            }.orEmpty()
            val totalVideos = items.sumOf { entity ->
                PlaceMediaArchive.parseExistingFiles(entity).count { it.isVideo }
            }
            PlaceCityAlbum(
                cityName = city,
                count = items.size,
                videoCount = totalVideos,
                coverImagePath = cover,
                latestTitle = sorted.firstOrNull()?.title.orEmpty()
            )
        }
        .sortedWith(
            compareByDescending<PlaceCityAlbum> { it.count }
                .thenBy { it.cityName.lowercase(Locale.ROOT) }
        )
}

@Composable
fun FavoritePlacesScreen(
    state: UniverseUiState,
    onSavePlaceMemory: (
        id: Long,
        title: String,
        cityOrRegion: String,
        meaningNotes: String,
        moodOrTag: String,
        visitDateMillis: Long,
        mediaDrafts: List<PlaceMediaDraft>,
        isFavorite: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onToggleFavorite: (CuratedItemEntity) -> Unit,
    onDeletePlace: (CuratedItemEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = rememberOceanPalette()

    val allPlaces = remember(state.curatedItems) {
        state.curatedItems
            .filter { it.kind == CuratedKinds.PLACE }
            .sortedByDescending { it.placeMemoryDateMillis() }
    }

    val cityAlbums = remember(allPlaces) {
        buildPlaceCityAlbums(allPlaces)
    }

    var selectedCity by rememberSaveable { mutableStateOf("Semua") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPlaceId by remember { mutableStateOf<Long?>(null) }
    var selectedMediaIndex by remember { mutableIntStateOf(0) }
    var showComposer by remember { mutableStateOf(false) }
    var editingPlace by remember { mutableStateOf<CuratedItemEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<CuratedItemEntity?>(null) }

    // If user deletes or renames the active city so it disappears, gently fall back to "Semua"
    LaunchedEffect(cityAlbums, selectedCity) {
        if (selectedCity != "Semua" && cityAlbums.none { it.cityName.equals(selectedCity, ignoreCase = true) }) {
            selectedCity = "Semua"
        }
    }

    val filteredPlaces = remember(allPlaces, selectedCity, favoritesOnly, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        allPlaces.filter { place ->
            val matchesCity = selectedCity == "Semua" ||
                place.placeCityLabel().equals(selectedCity, ignoreCase = true)
            val matchesFav = !favoritesOnly || place.isFavorite
            val matchesQuery = q.isEmpty() ||
                place.title.lowercase(Locale.ROOT).contains(q) ||
                place.creatorOrSubtitle.lowercase(Locale.ROOT).contains(q) ||
                place.notes.lowercase(Locale.ROOT).contains(q) ||
                place.statusOrTag.lowercase(Locale.ROOT).contains(q)
            matchesCity && matchesFav && matchesQuery
        }
    }

    val selectedPlace = remember(allPlaces, selectedPlaceId) {
        selectedPlaceId?.let { id -> allPlaces.firstOrNull { it.id == id } }
    }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        ConfirmDeleteDialog(
            title = "Hapus Tempat Kenangan?",
            message = "“${target.title}” beserta seluruh foto, video, dan tulisannya akan dihapus dari arsipmu.",
            onConfirm = {
                if (selectedPlaceId == target.id) selectedPlaceId = null
                onDeletePlace(target)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    if (selectedPlace != null) {
        PlaceMemoryDetailDialog(
            place = selectedPlace,
            initialMediaIndex = selectedMediaIndex,
            palette = palette,
            onToggleFavorite = { onToggleFavorite(selectedPlace) },
            onEdit = {
                val toEdit = selectedPlace
                selectedPlaceId = null
                editingPlace = toEdit
                showComposer = true
            },
            onDelete = { pendingDelete = selectedPlace },
            onDismiss = { selectedPlaceId = null }
        )
    }

    if (showComposer) {
        val existingCities = remember(cityAlbums) {
            cityAlbums.map { it.cityName }.filter { it != "Lainnya" }
        }
        PlaceMemoryComposerSheet(
            existing = editingPlace,
            suggestedCities = (existingCities + DEFAULT_CITY_SUGGESTIONS).distinct(),
            palette = palette,
            onSave = { id, title, city, meaning, mood, dateMillis, mediaDrafts, isFav ->
                onSavePlaceMemory(
                    id,
                    title,
                    city,
                    meaning,
                    mood,
                    dateMillis,
                    mediaDrafts,
                    isFav
                ) {
                    showComposer = false
                    editingPlace = null
                }
            },
            onDismiss = {
                showComposer = false
                editingPlace = null
            }
        )
    }

    OceanBlueBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("favorite_places_screen")
        ) {
            // Minimalist Editorial Ocean Blue Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = palette.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tempat Kenangan",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 23.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val cityCount = cityAlbums.count { it.cityName != "Lainnya" }.let { named ->
                        if (named > 0) named else cityAlbums.size
                    }
                    Text(
                        text = if (allPlaces.isEmpty()) "Album ruang, kota & cerita yang ingin diingat"
                        else "${allPlaces.size} kenangan • $cityCount kota",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
                IconButton(
                    onClick = { showSearch = !showSearch },
                    modifier = Modifier.testTag("places_toggle_search")
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = "Cari tempat kenangan",
                        tint = palette.textPrimary
                    )
                }
                IconButton(
                    onClick = {
                        editingPlace = null
                        showComposer = true
                    },
                    modifier = Modifier.testTag("places_add_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.activePillBg,
                        border = BorderStroke(0.8.dp, OceanBlueColors.SkyBlue.copy(alpha = 0.6f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Tambah tempat kenangan",
                                tint = palette.activePillText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Cari kota, nama tempat, atau potongan cerita...",
                            color = palette.textMuted,
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Hapus pencarian", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedContainerColor = palette.surface.copy(alpha = 0.72f),
                        unfocusedContainerColor = palette.surface.copy(alpha = 0.50f),
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // City Filter Pills Strip
                if (allPlaces.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CityFilterPill(
                                label = "Semua",
                                count = allPlaces.size,
                                selected = selectedCity == "Semua" && !favoritesOnly,
                                palette = palette,
                                testTag = "places_city_all",
                                onClick = {
                                    selectedCity = "Semua"
                                    favoritesOnly = false
                                }
                            )
                            cityAlbums.forEach { album ->
                                CityFilterPill(
                                    label = album.cityName,
                                    count = album.count,
                                    selected = selectedCity.equals(album.cityName, ignoreCase = true),
                                    palette = palette,
                                    testTag = "places_city_${album.cityName.lowercase(Locale.ROOT).replace(" ", "_")}",
                                    onClick = {
                                        selectedCity = if (selectedCity.equals(album.cityName, ignoreCase = true)) "Semua" else album.cityName
                                        favoritesOnly = false
                                    }
                                )
                            }
                            CityFilterPill(
                                label = "Favorit",
                                count = allPlaces.count { it.isFavorite },
                                selected = favoritesOnly,
                                palette = palette,
                                testTag = "places_filter_favorites",
                                onClick = { favoritesOnly = !favoritesOnly }
                            )
                        }
                    }
                }

                // Visual City Album Cards when browsing "Semua"
                if (cityAlbums.isNotEmpty() && selectedCity == "Semua" && !favoritesOnly && searchQuery.isBlank()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "ALBUM KOTA",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = palette.accent
                                )
                                Text(
                                    text = "${cityAlbums.size} wilayah",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(cityAlbums, key = { it.cityName }) { album ->
                                    CityAlbumCard(
                                        album = album,
                                        palette = palette,
                                        onClick = { selectedCity = album.cityName }
                                    )
                                }
                            }
                        }
                    }
                }

                // Active city header with gentle subtitle
                if (filteredPlaces.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = when {
                                        favoritesOnly && selectedCity != "Semua" -> "FAVORIT DI ${selectedCity.uppercase(Locale.ROOT)}"
                                        favoritesOnly -> "TEMPAT PALING DISUKAI"
                                        selectedCity != "Semua" -> "KENANGAN DI ${selectedCity.uppercase(Locale.ROOT)}"
                                        else -> "CATATAN PERJALANAN"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = palette.accent
                                )
                                if (selectedCity != "Semua") {
                                    Text(
                                        text = "${filteredPlaces.size} tempat tersimpan di sini",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                            if (selectedCity != "Semua" || favoritesOnly) {
                                TextButton(
                                    onClick = {
                                        selectedCity = "Semua"
                                        favoritesOnly = false
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Tampilkan semua", color = palette.accent, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // Empty State or Editorial Memory Postcards
                if (filteredPlaces.isEmpty()) {
                    item {
                        PlacesEmptyState(
                            hasAnyPlaces = allPlaces.isNotEmpty(),
                            palette = palette,
                            onAddFirst = {
                                editingPlace = null
                                showComposer = true
                            },
                            onResetFilter = {
                                selectedCity = "Semua"
                                favoritesOnly = false
                                searchQuery = ""
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                } else {
                    items(filteredPlaces, key = { it.id }) { place ->
                        PlaceMemoryPostcard(
                            place = place,
                            palette = palette,
                            onClick = { mediaIdx ->
                                selectedMediaIndex = mediaIdx
                                selectedPlaceId = place.id
                            },
                            onToggleFavorite = { onToggleFavorite(place) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CityFilterPill(
    label: String,
    count: Int,
    selected: Boolean,
    palette: OceanPalette,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) palette.activePillBg else palette.glassSurface.copy(alpha = 0.6f),
        border = BorderStroke(
            width = if (selected) 1.dp else 0.7.dp,
            color = if (selected) palette.accent.copy(alpha = 0.75f) else palette.border
        ),
        modifier = Modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) palette.activePillText else palette.textPrimary
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) palette.activePillText.copy(alpha = 0.8f) else palette.textMuted
            )
        }
    }
}

@Composable
private fun CityAlbumCard(
    album: PlaceCityAlbum,
    palette: OceanPalette,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(0.7.dp, palette.accent.copy(alpha = 0.28f)),
        shadowElevation = 4.dp,
        modifier = Modifier
            .width(148.dp)
            .height(176.dp)
            .clickable(onClick = onClick)
            .testTag("city_album_card_${album.cityName.lowercase(Locale.ROOT).replace(" ", "_")}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (album.coverImagePath.isNotBlank() && File(album.coverImagePath).exists()) {
                LocalFileImage(
                    path = album.coverImagePath,
                    contentDescription = album.cityName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                OceanAtmospherePlaceArt(title = album.cityName, modifier = Modifier.fillMaxSize())
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x2006121F),
                                Color(0x4506121F),
                                Color(0xE6061322)
                            )
                        )
                    )
            )
            if (album.videoCount > 0) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0x99061322),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = OceanBlueColors.IceBlue,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = album.videoCount.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = OceanBlueColors.IceBlue
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = album.cityName,
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${album.count} kenangan",
                    style = MaterialTheme.typography.labelSmall,
                    color = OceanBlueColors.IceBlue.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun PlaceMemoryPostcard(
    place: CuratedItemEntity,
    palette: OceanPalette,
    onClick: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mediaItems = remember(place.id, place.externalUrl, place.imagePath) {
        val existing = place.placeMediaItems()
        if (existing.isNotEmpty()) existing
        else if (place.imagePath.isNotBlank() && File(place.imagePath).exists()) {
            listOf(PlaceMediaItem(path = place.imagePath, isVideo = false))
        } else {
            emptyList()
        }
    }
    val photoCount = mediaItems.count { !it.isVideo }
    val videoCount = mediaItems.count { it.isVideo }
    val city = place.placeCityLabel()
    val dateLabel = formatShortDate(place.placeMemoryDateMillis())

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.glassSurface.copy(alpha = 0.72f),
        border = BorderStroke(0.7.dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick(0) }
            .testTag("place_memory_card_${place.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Adaptive Multi-Media Gallery Album Mosaic
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            ) {
                PlaceGalleryMosaic(
                    placeTitle = place.title,
                    mediaItems = mediaItems,
                    onMediaClick = { index -> onClick(index) }
                )

                // Soft top & bottom gradient scrims for crisp overlay pills
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x8806121F), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xB8071626))
                            )
                        )
                )

                // Top-left City badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0x99061322),
                    border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Place,
                            contentDescription = null,
                            tint = OceanBlueColors.IceBlue,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = city,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.3.sp
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                // Favorite heart button (48dp touch target)
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0x88061322)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (place.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Tandai favorit",
                            tint = if (place.isFavorite) OceanBlueColors.StarGold else Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // Bottom-left date anchor
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                )

                // Bottom-right album media count summary pill
                if (mediaItems.isNotEmpty()) {
                    val countSummary = buildList {
                        if (photoCount > 0) add("$photoCount Foto")
                        if (videoCount > 0) add("$videoCount Video")
                    }.joinToString(" • ")
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xB3071626),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (mediaItems.size > 1) Icons.Outlined.PhotoLibrary else if (videoCount > 0) Icons.Outlined.Videocam else Icons.Outlined.Photo,
                                contentDescription = null,
                                tint = OceanBlueColors.IceBlue,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = countSummary,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = OceanBlueColors.IceBlue
                            )
                        }
                    }
                }
            }

            // Editorial Writing Space underneath media
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = place.title,
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        lineHeight = 25.sp,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (place.notes.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .heightIn(min = 24.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(palette.accent.copy(alpha = 0.72f))
                        )
                        Text(
                            text = place.notes,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontStyle = FontStyle.Italic,
                                lineHeight = 22.sp,
                                fontSize = 14.sp
                            ),
                            color = palette.textSecondary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Text(
                        text = "Ketuk untuk menuliskan makna & cerita di balik tempat ini...",
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = palette.textMuted
                    )
                }

                if (place.statusOrTag.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = place.statusOrTag,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp),
                            color = palette.accent
                        )
                        Text(
                            text = "Buka album →",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.textMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceGalleryMosaic(
    placeTitle: String,
    mediaItems: List<PlaceMediaItem>,
    onMediaClick: (Int) -> Unit
) {
    val gap = 3.dp
    when (mediaItems.size) {
        0 -> {
            OceanAtmospherePlaceArt(
                title = placeTitle,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            )
        }
        1 -> {
            PlaceMosaicTile(
                item = mediaItems[0],
                contentDescription = placeTitle,
                onClick = { onMediaClick(0) },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
            )
        }
        2 -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(206.dp),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                mediaItems.forEachIndexed { idx, item ->
                    PlaceMosaicTile(
                        item = item,
                        contentDescription = "$placeTitle ${idx + 1}",
                        onClick = { onMediaClick(idx) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
        3 -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(228.dp),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                PlaceMosaicTile(
                    item = mediaItems[0],
                    contentDescription = "$placeTitle 1",
                    onClick = { onMediaClick(0) },
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    PlaceMosaicTile(
                        item = mediaItems[1],
                        contentDescription = "$placeTitle 2",
                        onClick = { onMediaClick(1) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    PlaceMosaicTile(
                        item = mediaItems[2],
                        contentDescription = "$placeTitle 3",
                        onClick = { onMediaClick(2) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
        4 -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(248.dp),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    PlaceMosaicTile(
                        item = mediaItems[0],
                        contentDescription = "$placeTitle 1",
                        onClick = { onMediaClick(0) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    PlaceMosaicTile(
                        item = mediaItems[1],
                        contentDescription = "$placeTitle 2",
                        onClick = { onMediaClick(1) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    PlaceMosaicTile(
                        item = mediaItems[2],
                        contentDescription = "$placeTitle 3",
                        onClick = { onMediaClick(2) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    PlaceMosaicTile(
                        item = mediaItems[3],
                        contentDescription = "$placeTitle 4",
                        onClick = { onMediaClick(3) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
        else -> {
            val extraCount = mediaItems.size - 5
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(266.dp),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1.12f),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    PlaceMosaicTile(
                        item = mediaItems[0],
                        contentDescription = "$placeTitle 1",
                        onClick = { onMediaClick(0) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    PlaceMosaicTile(
                        item = mediaItems[1],
                        contentDescription = "$placeTitle 2",
                        onClick = { onMediaClick(1) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.95f),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    PlaceMosaicTile(
                        item = mediaItems[2],
                        contentDescription = "$placeTitle 3",
                        onClick = { onMediaClick(2) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    PlaceMosaicTile(
                        item = mediaItems[3],
                        contentDescription = "$placeTitle 4",
                        onClick = { onMediaClick(3) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    PlaceMosaicTile(
                        item = mediaItems[4],
                        contentDescription = "$placeTitle 5",
                        extraOverlayCount = extraCount,
                        onClick = { onMediaClick(4) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaceMosaicTile(
    item: PlaceMediaItem,
    contentDescription: String,
    modifier: Modifier = Modifier,
    extraOverlayCount: Int = 0,
    onClick: () -> Unit
) {
    val palette = rememberOceanPalette()
    Box(
        modifier = modifier
            .background(if (palette.isDark) Color(0xFF0A1D30) else palette.accentSoft)
            .clickable(onClick = onClick)
    ) {
        val displayImagePath = if (item.isVideo) item.thumbPath else item.path
        if (displayImagePath.isNotBlank() && File(displayImagePath).exists()) {
            LocalFileImage(
                path = displayImagePath,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            OceanAtmospherePlaceArt(title = contentDescription, modifier = Modifier.fillMaxSize())
        }

        if (item.isVideo && extraOverlayCount <= 0) {
            Surface(
                shape = CircleShape,
                color = Color(0xAA071626),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Putar video",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (extraOverlayCount > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x9E061322)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+$extraOverlayCount",
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun PlaceMemoryDetailDialog(
    place: CuratedItemEntity,
    initialMediaIndex: Int,
    palette: OceanPalette,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val mediaItems = remember(place.id, place.externalUrl, place.imagePath) {
            val existing = place.placeMediaItems()
            if (existing.isNotEmpty()) existing
            else if (place.imagePath.isNotBlank() && File(place.imagePath).exists()) {
                listOf(PlaceMediaItem(path = place.imagePath, isVideo = false))
            } else {
                emptyList()
            }
        }
        var selectedIndex by remember(place.id, initialMediaIndex) {
            mutableIntStateOf(initialMediaIndex.coerceIn(0, (mediaItems.size - 1).coerceAtLeast(0)))
        }
        val activeMedia = mediaItems.getOrNull(selectedIndex)
        var fullscreenPhotoPath by remember { mutableStateOf<String?>(null) }

        var isPlaying by remember(place.id, selectedIndex) { mutableStateOf(true) }
        var isMuted by remember(place.id) { mutableStateOf(false) }
        var videoViewRef by remember(place.id, selectedIndex) { mutableStateOf<VideoView?>(null) }
        var mediaPlayerRef by remember(place.id, selectedIndex) { mutableStateOf<MediaPlayer?>(null) }

        LaunchedEffect(isMuted, mediaPlayerRef) {
            val vol = if (isMuted) 0f else 1f
            runCatching { mediaPlayerRef?.setVolume(vol, vol) }
        }

        DisposableEffect(selectedIndex, place.id) {
            onDispose {
                runCatching { videoViewRef?.stopPlayback() }
            }
        }

        if (fullscreenPhotoPath != null) {
            Dialog(
                onDismissRequest = { fullscreenPhotoPath = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .clickable { fullscreenPhotoPath = null }
                ) {
                    LocalFileImage(
                        path = fullscreenPhotoPath!!,
                        contentDescription = place.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = { fullscreenPhotoPath = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(12.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0x9906121F))
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup foto", tint = Color.White)
                    }
                }
            }
        }

        OceanBlueBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .testTag("place_detail_dialog")
            ) {
                // Full-width Cinematic Media Showcase (switches cleanly between all album photos & videos)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    when {
                        activeMedia != null && activeMedia.isVideo -> {
                            key(activeMedia.path) {
                                AndroidView(
                                    factory = { ctx ->
                                        VideoView(ctx).apply {
                                            setVideoPath(activeMedia.path)
                                            setOnPreparedListener { mp ->
                                                mediaPlayerRef = mp
                                                mp.isLooping = true
                                                val vol = if (isMuted) 0f else 1f
                                                mp.setVolume(vol, vol)
                                                start()
                                                isPlaying = true
                                            }
                                            setOnErrorListener { _, _, _ -> true }
                                            videoViewRef = this
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = { isMuted = !isMuted },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x9906121F))
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (isMuted) "Nyalakan suara" else "Bisukan suara",
                                        tint = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val vv = videoViewRef
                                        if (vv != null) {
                                            if (isPlaying) {
                                                vv.pause()
                                                isPlaying = false
                                            } else {
                                                vv.start()
                                                isPlaying = true
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x9906121F))
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (isPlaying) "Jeda video" else "Putar video",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                        activeMedia != null -> {
                            LocalFileImage(
                                path = activeMedia.path,
                                contentDescription = place.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { fullscreenPhotoPath = activeMedia.path }
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0x8806121F),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(14.dp)
                                    .clickable { fullscreenPhotoPath = activeMedia.path }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Outlined.ZoomOutMap, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text("Layar penuh", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                        else -> {
                            OceanAtmospherePlaceArt(title = place.title, modifier = Modifier.fillMaxSize())
                        }
                    }

                    // Bottom gradient melting smoothly into Ocean canvas
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, palette.bgTop)
                                )
                            )
                    )

                    // Media index badge if multiple
                    if (mediaItems.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0x9906121F),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "${selectedIndex + 1} / ${mediaItems.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Top overlay navigation bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0x7006121F))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali",
                                tint = Color.White
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = onToggleFavorite,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x7006121F))
                            ) {
                                Icon(
                                    imageVector = if (place.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Favorit",
                                    tint = if (place.isFavorite) OceanBlueColors.StarGold else Color.White
                                )
                            }
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x7006121F))
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Sunting kenangan", tint = Color.White)
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x7006121F))
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus kenangan", tint = Color(0xFFFFB4AB))
                            }
                        }
                    }
                }

                // Editorial Reading Space + Gallery Album Grid
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (mediaItems.size > 1) {
                        val photoCount = mediaItems.count { !it.isVideo }
                        val videoCount = mediaItems.count { it.isVideo }
                        val albumLabel = buildList {
                            if (photoCount > 0) add("$photoCount FOTO")
                            if (videoCount > 0) add("$videoCount VIDEO")
                        }.joinToString(" • ")

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "GALERI ALBUM  •  $albumLabel",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.3.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.accent
                            )
                            mediaItems.chunked(3).forEachIndexed { rowIdx, rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowItems.forEachIndexed { colIdx, item ->
                                        val globalIdx = rowIdx * 3 + colIdx
                                        val isActive = globalIdx == selectedIndex
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (palette.isDark) Color(0xFF0A1D30) else palette.accentSoft,
                                            border = BorderStroke(
                                                width = if (isActive) 2.dp else 0.6.dp,
                                                color = if (isActive) palette.accent else palette.border.copy(alpha = 0.4f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { selectedIndex = globalIdx }
                                                .testTag("place_detail_album_tile_$globalIdx")
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize()) {
                                                val img = if (item.isVideo) item.thumbPath else item.path
                                                if (img.isNotBlank() && File(img).exists()) {
                                                    LocalFileImage(
                                                        path = img,
                                                        contentDescription = "${place.title} ${globalIdx + 1}",
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    OceanAtmospherePlaceArt(
                                                        title = "${place.title} ${globalIdx + 1}",
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                if (item.isVideo) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.Center)
                                                            .size(32.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xAA06121F)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.PlayArrow,
                                                            contentDescription = "Putar video",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Place,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${place.placeCityLabel().uppercase(Locale.ROOT)}  •  ${formatFullDate(place.placeMemoryDateMillis())}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.3.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.accent
                        )
                    }

                    Text(
                        text = place.title,
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        lineHeight = 34.sp,
                        color = palette.textPrimary
                    )

                    if (place.statusOrTag.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.glassSurface,
                            border = BorderStroke(0.6.dp, palette.border)
                        ) {
                            Text(
                                text = place.statusOrTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = palette.border.copy(alpha = 0.55f), thickness = 0.7.dp)

                    if (place.notes.isNotBlank()) {
                        Text(
                            text = "MAKNA & KENANGAN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.4.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textMuted
                        )
                        Text(
                            text = place.notes,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 16.5.sp,
                                lineHeight = 29.sp,
                                letterSpacing = 0.1.sp
                            ),
                            color = palette.textPrimary.copy(alpha = 0.92f)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onEdit)
                                .padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Belum ada tulisan makna untuk tempat ini",
                                fontFamily = PlayfairDisplayFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 17.sp,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Ketuk untuk menambahkan cerita atau perasaan yang kamu simpan di sini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PlaceMemoryComposerSheet(
    existing: CuratedItemEntity?,
    suggestedCities: List<String>,
    palette: OceanPalette,
    onSave: (
        id: Long,
        title: String,
        cityOrRegion: String,
        meaningNotes: String,
        moodOrTag: String,
        visitDateMillis: Long,
        mediaDrafts: List<PlaceMediaDraft>,
        isFavorite: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var city by rememberSaveable(existing?.id) { mutableStateOf(existing?.creatorOrSubtitle.orEmpty()) }
    var meaning by rememberSaveable(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    var mood by rememberSaveable(existing?.id) { mutableStateOf(existing?.statusOrTag.orEmpty().ifBlank { "Tenang" }) }
    var visitDateMillis by rememberSaveable(existing?.id) {
        mutableLongStateOf(existing?.placeMemoryDateMillis() ?: System.currentTimeMillis())
    }
    var isFavorite by rememberSaveable(existing?.id) { mutableStateOf(existing?.isFavorite ?: false) }

    val mediaDrafts = remember(existing?.id) {
        mutableStateListOf<PlaceMediaDraft>().apply {
            if (existing != null) {
                PlaceMediaArchive.parseExistingFiles(existing).forEach {
                    add(PlaceMediaDraft.Existing(it))
                }
            }
        }
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(15)
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            mediaDrafts.add(PlaceMediaDraft.NewMedia(uri = uri, isVideo = false))
        }
    }

    val multiVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(8)
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            mediaDrafts.add(PlaceMediaDraft.NewMedia(uri = uri, isVideo = true))
        }
    }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = visitDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = palette.surfaceElevated),
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { visitDateMillis = it }
                    showDatePicker = false
                }) { Text("Pilih", color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal", color = palette.textSecondary) }
            }
        ) { DatePicker(state = dpState) }
    }

    val draftPhotoCount = mediaDrafts.count {
        when (it) {
            is PlaceMediaDraft.Existing -> !it.item.isVideo
            is PlaceMediaDraft.NewMedia -> !it.isVideo
        }
    }
    val draftVideoCount = mediaDrafts.size - draftPhotoCount

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.bgBottom,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            StudioFloatingTopBar(
                title = if (existing == null) "Simpan Kenangan" else "Sunting Kenangan",
                subtitle = if (city.isNotBlank()) "Album $city" else "Tempat favoritmu",
                backIcon = Icons.Outlined.Close,
                useStatusBarPadding = false,
                onBack = onDismiss,
                saveLabel = "Simpan",
                saveEnabled = title.isNotBlank(),
                saveTestTag = "save_place_memory_button",
                onSave = {
                    onSave(
                        existing?.id ?: 0L,
                        title.trim(),
                        city.trim(),
                        meaning.trim(),
                        mood.trim(),
                        visitDateMillis,
                        mediaDrafts.toList(),
                        isFavorite
                    )
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Multi-Photo & Multi-Video Album Stage
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = palette.glassSurface.copy(alpha = 0.65f),
                    border = BorderStroke(0.8.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "ALBUM FOTO & VIDEO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.2.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = palette.accent
                                )
                                Text(
                                    text = if (mediaDrafts.isEmpty()) {
                                        "Pilih beberapa foto atau video sekaligus"
                                    } else {
                                        "$draftPhotoCount Foto • $draftVideoCount Video • Ketuk foto untuk jadikan sampul"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }

                        if (mediaDrafts.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0x45061322)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoLibrary,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Text(
                                        text = "Susun seperti album galeri",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        } else {
                            // 3-column Interactive Album Grid Preview
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                mediaDrafts.chunked(3).forEachIndexed { rowIdx, rowEntries ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowEntries.forEachIndexed { colIdx, draft ->
                                            val index = rowIdx * 3 + colIdx
                                            val isVideo = when (draft) {
                                                is PlaceMediaDraft.Existing -> draft.item.isVideo
                                                is PlaceMediaDraft.NewMedia -> draft.isVideo
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(if (palette.isDark) Color(0xFF0A1D30) else palette.accentSoft)
                                                    .clickable {
                                                        if (index > 0) {
                                                            val picked = mediaDrafts.removeAt(index)
                                                            mediaDrafts.add(0, picked)
                                                        }
                                                    }
                                            ) {
                                                when (draft) {
                                                    is PlaceMediaDraft.Existing -> {
                                                        val img = if (draft.item.isVideo) draft.item.thumbPath else draft.item.path
                                                        if (img.isNotBlank() && File(img).exists()) {
                                                            LocalFileImage(
                                                                path = img,
                                                                contentDescription = "Media ${index + 1}",
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier.fillMaxSize()
                                                            )
                                                        } else {
                                                            OceanAtmospherePlaceArt(title = "Media $index", modifier = Modifier.fillMaxSize())
                                                        }
                                                    }
                                                    is PlaceMediaDraft.NewMedia -> {
                                                        AsyncImage(
                                                            model = draft.uri,
                                                            contentDescription = null,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    }
                                                }

                                                if (isVideo) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.Center)
                                                            .size(30.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xAA06121F)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                                    }
                                                }

                                                if (index == 0) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = OceanBlueColors.SkyBlue,
                                                        modifier = Modifier
                                                            .align(Alignment.BottomStart)
                                                            .padding(5.dp)
                                                    ) {
                                                        Text(
                                                            text = "Sampul",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            color = Color(0xFF061320),
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }

                                                IconButton(
                                                    onClick = { mediaDrafts.removeAt(index) },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(48.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xCC061320)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Close,
                                                            contentDescription = "Hapus media",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        repeat(3 - rowEntries.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        // Multi-Add Action Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xC9081B2E),
                                border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        multiPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("place_pick_photo_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                                ) {
                                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                                    Text(
                                        text = if (draftPhotoCount > 0) "Tambah Foto ($draftPhotoCount)" else "Pilih Foto",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (draftVideoCount > 0) palette.accent.copy(alpha = 0.85f) else Color(0xC9081B2E),
                                border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        multiVideoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    }
                                    .testTag("place_pick_video_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Videocam,
                                        contentDescription = null,
                                        tint = if (draftVideoCount > 0) Color(0xFF061320) else Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = if (draftVideoCount > 0) "Tambah Video ($draftVideoCount)" else "Pilih Video",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (draftVideoCount > 0) Color(0xFF061320) else Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Borderless Playfair Place Title Input
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (title.isEmpty()) {
                        Text(
                            text = "Nama tempatnya...",
                            fontFamily = PlayfairDisplayFamily,
                            fontSize = 24.sp,
                            color = palette.textMuted.copy(alpha = 0.7f)
                        )
                    }
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 24.sp,
                            color = palette.textPrimary
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("place_title_input")
                    )
                }

                HorizontalDivider(color = palette.border.copy(alpha = 0.45f), thickness = 0.7.dp)

                // City / Region Grouping Picker (Bandung, Surabaya, etc. + custom)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "KELOMPOK KOTA / WILAYAH",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Place, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (city.isEmpty()) {
                                Text(
                                    text = "Ketik kota (mis. Bandung, Surabaya...)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textMuted
                                )
                            }
                            BasicTextField(
                                value = city,
                                onValueChange = { city = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary
                                ),
                                cursorBrush = SolidColor(palette.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("place_city_input")
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(suggestedCities, key = { it }) { preset ->
                            val selected = city.equals(preset, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) palette.activePillBg else palette.glassSurface.copy(alpha = 0.55f),
                                border = BorderStroke(0.7.dp, if (selected) palette.accent else palette.border),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { city = preset }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) palette.activePillText else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Date + Favorite Toggle Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.glassSurface.copy(alpha = 0.6f),
                        border = BorderStroke(0.7.dp, palette.border),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { showDatePicker = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.Event, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = formatShortDate(visitDateMillis),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isFavorite) OceanBlueColors.StarGold.copy(alpha = 0.18f) else palette.glassSurface.copy(alpha = 0.6f),
                        border = BorderStroke(0.7.dp, if (isFavorite) OceanBlueColors.StarGold else palette.border),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { isFavorite = !isFavorite }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                tint = if (isFavorite) OceanBlueColors.StarGold else palette.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Favorit",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary
                            )
                        }
                    }
                }

                // Mood presets
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PLACE_MOOD_PRESETS.forEach { preset ->
                        val selected = mood.equals(preset, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) palette.accent.copy(alpha = 0.22f) else Color.Transparent,
                            border = BorderStroke(0.7.dp, if (selected) palette.accent else palette.border.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { mood = preset }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) palette.textPrimary else palette.textMuted
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.border.copy(alpha = 0.45f), thickness = 0.7.dp)

                // Generous Borderless Meaning / Story Writing Canvas
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "MAKNA & TULISAN KENANGAN",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp)
                            .padding(vertical = 4.dp)
                    ) {
                        if (meaning.isEmpty()) {
                            Text(
                                text = "Tuliskan cerita, suasana langit, aroma, atau alasan mengapa tempat ini selalu tinggal di ingatanmu...",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontStyle = FontStyle.Italic,
                                    lineHeight = 25.sp
                                ),
                                color = palette.textMuted.copy(alpha = 0.8f)
                            )
                        }
                        BasicTextField(
                            value = meaning,
                            onValueChange = { meaning = it },
                            textStyle = TextStyle(
                                fontSize = 16.sp,
                                lineHeight = 26.sp,
                                color = palette.textPrimary
                            ),
                            cursorBrush = SolidColor(palette.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("place_meaning_input")
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PlacesEmptyState(
    hasAnyPlaces: Boolean,
    palette: OceanPalette,
    onAddFirst: () -> Unit,
    onResetFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.28f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        if (palette.isDark) {
                            listOf(
                                OceanBlueColors.DeepSea.copy(alpha = 0.72f),
                                Color(0xFF0A1D30).copy(alpha = 0.88f)
                            )
                        } else {
                            listOf(
                                palette.surface,
                                palette.surfaceElevated
                            )
                        }
                    )
                )
                .padding(horizontal = 24.dp, vertical = 34.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .width(62.dp)
                            .height(78.dp)
                            .shadow(6.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = if (palette.isDark) OceanBlueColors.IceBlue else palette.accent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                    )
                }

                Text(
                    text = if (!hasAnyPlaces) "Abadikan Tempat Berarti" else "Tidak ada kenangan yang cocok",
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 21.sp,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (!hasAnyPlaces) {
                        "Simpan foto atau video dari sudut kota favoritmu — Bandung, Surabaya, atau di mana pun — lengkap dengan tulisan makna yang ingin kamu jaga."
                    } else {
                        "Coba pilih kota lain atau hapus kata kunci pencarian."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = if (!hasAnyPlaces) onAddFirst else onResetFilter,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.activePillBg,
                        contentColor = palette.activePillText
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("empty_add_place_button")
                ) {
                    Icon(
                        imageVector = if (!hasAnyPlaces) Icons.Filled.Add else Icons.Outlined.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (!hasAnyPlaces) "Simpan Kenangan Pertama" else "Reset Filter",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun OceanAtmospherePlaceArt(
    title: String,
    modifier: Modifier = Modifier
) {
    val palette = rememberOceanPalette()
    val palettes = if (palette.isDark) {
        listOf(
            listOf(Color(0xFF1A466B), Color(0xFF0C243B)),
            listOf(Color(0xFF163D5C), Color(0xFF091B2E)),
            listOf(Color(0xFF215278), Color(0xFF0D2842)),
            listOf(Color(0xFF143550), Color(0xFF081726))
        )
    } else {
        listOf(
            listOf(palette.accent.copy(alpha = 0.72f), palette.accent),
            listOf(palette.accent.copy(alpha = 0.56f), palette.bgBottom),
            listOf(palette.accent, palette.textPrimary.copy(alpha = 0.76f)),
            listOf(palette.accentSoft, palette.accent)
        )
    }
    val grad = palettes[(title.hashCode().let { if (it < 0) -it else it }) % palettes.size]
    Box(
        modifier = modifier.background(Brush.verticalGradient(grad)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Landscape,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.30f),
            modifier = Modifier.size(56.dp)
        )
    }
}

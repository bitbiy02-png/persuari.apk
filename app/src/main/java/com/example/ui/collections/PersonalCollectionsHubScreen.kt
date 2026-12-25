package com.example.ui.collections

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.collections.CollectionCategory
import com.example.data.local.CollectionEngineItemEntity
import com.example.data.local.CollectionEntity
import com.example.data.local.CollectionMetaEntity
import com.example.data.local.CuratedKinds
import com.example.ui.UniverseUiState
import com.example.ui.components.LocalFileImage
import com.example.ui.components.rememberSafeImagePicker
import com.example.ui.navigation.LibrarySections
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File

@Composable
fun PersonalCollectionsHubScreen(
    state: UniverseUiState,
    collectionMetas: List<CollectionMetaEntity>,
    collectionEngineItems: List<CollectionEngineItemEntity>,
    onOpenMoviesCatalog: () -> Unit,
    onOpenLibrarySection: (String) -> Unit,
    onOpenCollectionDetail: (Long) -> Unit,
    onCreateCategorizedCollection: (title: String, description: String, category: CollectionCategory, coverUri: Uri?) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = rememberOceanPalette()

    var selectedCategoryKey by rememberSaveable { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val metaByCollectionId = remember(collectionMetas) {
        collectionMetas.associateBy { it.collectionId }
    }
    val engineCountByCollection = remember(collectionEngineItems) {
        collectionEngineItems.groupingBy { it.collectionId }.eachCount()
    }
    val legacyRefCountByCollection = remember(state.collectionCrossRefs) {
        state.collectionCrossRefs.groupingBy { it.collectionId }.eachCount()
    }

    val filteredCollections = remember(state.collections, metaByCollectionId, selectedCategoryKey) {
        if (selectedCategoryKey == "ALL") state.collections
        else state.collections.filter { col ->
            val catKey = metaByCollectionId[col.id]?.categoryKey ?: CollectionCategory.CUSTOM.key
            catKey.equals(selectedCategoryKey, ignoreCase = true)
        }
    }

    val curatedCounts = remember(state.personalMovies, state.audioItems, state.curatedItems, state.photos, state.videos, state.journals) {
        mapOf(
            CollectionCategory.MOVIE to state.personalMovies.size + state.curatedItems.count { it.kind == CuratedKinds.FILM },
            CollectionCategory.MUSIC to state.audioItems.size + state.curatedItems.count { it.kind == CuratedKinds.MUSIC },
            CollectionCategory.BOOK to state.curatedItems.count { it.kind == CuratedKinds.BOOK },
            CollectionCategory.PLACE to state.curatedItems.count { it.kind == CuratedKinds.PLACE },
            CollectionCategory.PHOTOGRAPHY to state.photos.size + state.videos.size,
            CollectionCategory.MEMORY to state.journals.size + state.timelineEvents.size
        )
    }

    if (showCreateDialog) {
        CreateCategorizedCollectionDialog(
            onSave = { title, desc, category, uri ->
                showCreateDialog = false
                onCreateCategorizedCollection(title, desc, category, uri)
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    OceanBlueBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("collections_hub_screen")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = palette.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Koleksi Pribadi",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Rak visual lintas kategori di semestamu",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
                IconButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("collections_hub_create_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Buat koleksi baru", tint = palette.accent)
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Core System Shelves (always backed by real local Room counts)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "Rak Utama",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }
                item {
                    CategoryShelfCard(
                        title = "Film & Sinema",
                        count = curatedCounts[CollectionCategory.MOVIE] ?: 0,
                        icon = Icons.Outlined.Movie,
                        palette = palette,
                        onClick = onOpenMoviesCatalog
                    )
                }
                item {
                    CategoryShelfCard(
                        title = "Buku & Bacaan",
                        count = curatedCounts[CollectionCategory.BOOK] ?: 0,
                        icon = Icons.Outlined.AutoStories,
                        palette = palette,
                        onClick = { onOpenLibrarySection(LibrarySections.BOOKS) }
                    )
                }
                item {
                    CategoryShelfCard(
                        title = "Musik & Audio",
                        count = curatedCounts[CollectionCategory.MUSIC] ?: 0,
                        icon = Icons.Outlined.MusicNote,
                        palette = palette,
                        onClick = { onOpenLibrarySection(LibrarySections.MUSIC) }
                    )
                }
                item {
                    CategoryShelfCard(
                        title = "Tempat Favorit",
                        count = curatedCounts[CollectionCategory.PLACE] ?: 0,
                        icon = Icons.Outlined.Place,
                        palette = palette,
                        onClick = { onOpenLibrarySection(LibrarySections.PLACES) }
                    )
                }
                item {
                    CategoryShelfCard(
                        title = "Fotografi",
                        count = curatedCounts[CollectionCategory.PHOTOGRAPHY] ?: 0,
                        icon = Icons.Outlined.PhotoLibrary,
                        palette = palette,
                        onClick = { onOpenLibrarySection(LibrarySections.PHOTOS) }
                    )
                }
                item {
                    CategoryShelfCard(
                        title = "Kenangan & Jurnal",
                        count = curatedCounts[CollectionCategory.MEMORY] ?: 0,
                        icon = Icons.Outlined.Book,
                        palette = palette,
                        onClick = { onOpenLibrarySection(LibrarySections.JOURNAL) }
                    )
                }

                // Custom Collections Filter + Grid
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        Text(
                            text = "Koleksi Kustom (${state.collections.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedCategoryKey == "ALL",
                                onClick = { selectedCategoryKey = "ALL" },
                                label = { Text("Semua", fontSize = 11.sp) }
                            )
                            CollectionCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategoryKey == cat.key,
                                    onClick = { selectedCategoryKey = cat.key },
                                    label = { Text(cat.shortLabel, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }

                if (filteredCollections.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.glassSurface,
                            border = BorderStroke(0.7.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Belum ada koleksi di kategori ini", color = palette.textPrimary, fontWeight = FontWeight.Medium)
                                Button(
                                    onClick = { showCreateDialog = true },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.activePillBg,
                                        contentColor = palette.activePillText
                                    )
                                ) {
                                    Text("Buat Koleksi Baru")
                                }
                            }
                        }
                    }
                } else {
                    items(filteredCollections, key = { it.id }) { col ->
                        val cat = CollectionCategory.fromKey(metaByCollectionId[col.id]?.categoryKey)
                        val count = (engineCountByCollection[col.id] ?: 0) + (legacyRefCountByCollection[col.id] ?: 0)
                        CustomCollectionTile(
                            collection = col,
                            categoryLabel = cat.shortLabel,
                            itemCount = count,
                            palette = palette,
                            onClick = { onOpenCollectionDetail(col.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryShelfCard(
    title: String,
    count: Int,
    icon: ImageVector,
    palette: OceanPalette,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.glassSurface,
        border = BorderStroke(0.7.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$count item",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        }
    }
}

@Composable
private fun CustomCollectionTile(
    collection: CollectionEntity,
    categoryLabel: String,
    itemCount: Int,
    palette: OceanPalette,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.glassSurface,
        border = BorderStroke(0.7.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                if (collection.coverImagePath.isNotBlank() && File(collection.coverImagePath).exists()) {
                    LocalFileImage(
                        path = collection.coverImagePath,
                        contentDescription = collection.title,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    OceanPosterPlaceholder(
                        title = collection.title,
                        showIconOnly = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = categoryLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = palette.accent
                )
                Text(
                    text = collection.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$itemCount item",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreateCategorizedCollectionDialog(
    onSave: (String, String, CollectionCategory, Uri?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = rememberOceanPalette()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(CollectionCategory.CUSTOM) }
    var coverUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val picker = rememberSafeImagePicker(
        onImagePicked = { coverUri = it },
        onError = { msg -> android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show() }
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.bgBottom,
        contentColor = palette.textPrimary,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            com.example.ui.components.StudioFloatingTopBar(
                title = "Koleksi Baru",
                subtitle = "Ruang kurasi personalmu",
                backIcon = Icons.Outlined.Close,
                useStatusBarPadding = false,
                onBack = onDismiss,
                saveLabel = "Buat",
                saveEnabled = title.isNotBlank(),
                onSave = { onSave(title, description, category, coverUri) }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                com.example.ui.components.StudioHeroStageCard {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { picker.launchGallery() }
                        ) {
                            if (coverUri != null) {
                                com.example.ui.components.BoundedAsyncImage(
                                    model = coverUri,
                                    contentDescription = "Sampul koleksi",
                                    contentScale = ContentScale.Crop,
                                    maxDecodePx = 720,
                                    modifier = Modifier.fillMaxSize()
                                )
                                com.example.ui.components.StudioReplacePill(
                                    label = "Ganti sampul",
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                )
                            } else {
                                com.example.ui.components.StudioArtworkPlaceholder(
                                    icon = Icons.Outlined.AddPhotoAlternate,
                                    label = "Pilih Sampul Koleksi",
                                    hint = "Opsional",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        com.example.ui.components.StudioHeroTitleField(
                            overline = "Nama Koleksi",
                            value = title,
                            placeholder = "Beri nama koleksimu...",
                            onValueChange = { title = it },
                            inputTestTag = "new_collection_title_input"
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    com.example.ui.components.StudioEyebrowLabel("Kategori")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CollectionCategory.entries.forEach { cat ->
                            val selected = category == cat
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) palette.activePillBg else palette.glassSurface,
                                border = BorderStroke(
                                    width = if (selected) 1.dp else 0.7.dp,
                                    color = if (selected) palette.accent.copy(alpha = 0.78f) else palette.border
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { category = cat }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cat.shortLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (selected) palette.activePillText else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                com.example.ui.components.StudioReflectionCard(
                    heading = "Deskripsi Singkat",
                    value = description,
                    placeholder = "Cerita atau tema yang menyatukan koleksi ini...",
                    onValueChange = { description = it },
                    minTextHeightDp = 78
                )

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

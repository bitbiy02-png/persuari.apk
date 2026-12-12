package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.R
import com.example.data.local.CuratedKinds
import com.example.data.local.MediaTypes
import com.example.data.local.UserProfileEntity
import com.example.data.storage.BackupSummary
import com.example.ui.UniverseUiState
import com.example.ui.components.*
import com.example.ui.navigation.LibrarySections
import com.example.ui.theme.*
import java.io.File

private data class ProfilePalette(
    val bg: Color,
    val surface: Color,
    val buttonSurface: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val linkAccent: Color,
    val redBadge: Color,
    val floatingBubble: Color,
    val avatarPlusBg: Color,
    val avatarPlusTint: Color,
    val ringBorder: Color
)

@Composable
private fun rememberProfilePalette(): ProfilePalette {
    val uColors = LocalUniverseColors.current
    return if (uColors.isDark) {
        ProfilePalette(
            bg = Color(0xFF0B0D10),
            surface = Color(0xFF191C22),
            buttonSurface = Color(0xFF252830),
            border = Color(0xFF2C303A),
            textPrimary = Color(0xFFF5F7FA),
            textSecondary = Color(0xFFA0A6B2),
            linkAccent = Color(0xFF8FB3FF),
            redBadge = Color(0xFFFF3B5C),
            floatingBubble = Color(0xFF23262E),
            avatarPlusBg = Color.White,
            avatarPlusTint = Color.Black,
            ringBorder = Color(0xFF424753)
        )
    } else {
        ProfilePalette(
            bg = uColors.bg,
            surface = uColors.cardSurface,
            buttonSurface = uColors.sandSurface,
            border = uColors.hairlineBorder,
            textPrimary = uColors.inkPrimary,
            textSecondary = uColors.inkSecondary,
            linkAccent = uColors.primary,
            redBadge = Color(0xFFE53955),
            floatingBubble = uColors.cardSurface,
            avatarPlusBg = uColors.inkPrimary,
            avatarPlusTint = uColors.cardSurface,
            ringBorder = uColors.hairlineBorder
        )
    }
}

private data class ProfileHighlightItem(
    val label: String,
    val imagePath: String,
    val fallbackIcon: ImageVector,
    val accentColor: Color,
    val onClick: () -> Unit
)

private sealed class ArchiveGridTile(val key: String) {
    data class VisualMedia(
        val id: Long,
        val title: String,
        val path: String,
        val isVideo: Boolean,
        val onClick: () -> Unit
    ) : ArchiveGridTile("media_$id")

    data class QuoteEntry(
        val id: String,
        val title: String,
        val excerpt: String,
        val meta: String,
        val authorHandle: String,
        val tagLabel: String,
        val gradient: List<Color>,
        val onClick: () -> Unit
    ) : ArchiveGridTile(id)

    data class PosterCard(
        val id: String,
        val title: String,
        val subtitle: String,
        val imagePath: String,
        val icon: ImageVector,
        val gradient: List<Color>,
        val onClick: () -> Unit
    ) : ArchiveGridTile(id)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: UniverseUiState,
    onEditProfile: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenCreate: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenLibrarySection: (String) -> Unit,
    onOpenMediaDetail: (Long) -> Unit,
    onOpenCollectionDetail: (Long) -> Unit,
    onOpenJournalDetail: (Long) -> Unit = {},
    onOpenArticleReader: (Long) -> Unit = {},
    onOpenBrowser: (String) -> Unit = {},
    onOpenSpatialGallery: () -> Unit = {},
    onOpenProductivity: () -> Unit = {},
    onOpenVoiceSettings: () -> Unit = {},
    onOpenPersonalization: () -> Unit = {},
    onOpenThemeStudio: () -> Unit = {},
    onOpenLunariStudio: () -> Unit = {}
) {
    val palette = rememberProfilePalette()
    val uColors = LocalUniverseColors.current
    val profile = state.profile

    val favoritePhotos = remember(state.photos) {
        state.photos.filter { it.isFavorite }.ifEmpty { state.photos }
    }
    val favoriteFilms = remember(state.curatedItems) {
        state.curatedItems.filter { it.kind == CuratedKinds.FILM }
    }
    val books = remember(state.curatedItems) {
        state.curatedItems.filter { it.kind == CuratedKinds.BOOK }
    }
    val totalPostsCount = state.journals.size + state.photos.size + state.videos.size + state.sketches.size
    val writingsAndBooksCount = state.articles.size + state.notes.size + books.size
    val totalCollectionsCount = state.collections.size + favoriteFilms.size
    val totalArchiveCount = totalPostsCount + writingsAndBooksCount + state.collections.size
    val activeTodoCount = remember(state.todoTasks) { state.todoTasks.count { !it.isCompleted } }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showMenuSheet by remember { mutableStateOf(false) }

    val primaryBookmarkUrl = state.webBookmarks.firstOrNull()?.url?.takeIf { it.isNotBlank() }
    val linkDisplayText = primaryBookmarkUrl ?: "mylittleuniverse.local/pustaka"

    val highlights = remember(
        state.journals,
        favoritePhotos,
        state.sketches,
        favoriteFilms,
        books,
        state.collections
    ) {
        listOf(
            ProfileHighlightItem(
                label = "Jurnal",
                imagePath = "",
                fallbackIcon = Icons.Outlined.EditNote,
                accentColor = Color(0xFF425B76),
                onClick = { onOpenLibrarySection(LibrarySections.JOURNAL) }
            ),
            ProfileHighlightItem(
                label = "Sorotan",
                imagePath = favoritePhotos.firstOrNull()?.filePath.orEmpty(),
                fallbackIcon = Icons.Outlined.PhotoLibrary,
                accentColor = Color(0xFF6B4C62),
                onClick = { onOpenLibrarySection(LibrarySections.PHOTOS) }
            ),
            ProfileHighlightItem(
                label = "Sketsa",
                imagePath = state.sketches.firstOrNull()?.imagePath.orEmpty(),
                fallbackIcon = Icons.Outlined.Brush,
                accentColor = Color(0xFF4F6B5D),
                onClick = { onOpenLibrarySection(LibrarySections.SKETCHBOOK) }
            ),
            ProfileHighlightItem(
                label = "Film",
                imagePath = favoriteFilms.firstOrNull()?.imagePath.orEmpty(),
                fallbackIcon = Icons.Outlined.Movie,
                accentColor = Color(0xFF6D5847),
                onClick = { onOpenLibrarySection(LibrarySections.FILMS) }
            ),
            ProfileHighlightItem(
                label = "Buku",
                imagePath = books.firstOrNull()?.imagePath.orEmpty(),
                fallbackIcon = Icons.Outlined.MenuBook,
                accentColor = Color(0xFF3E5E68),
                onClick = { onOpenLibrarySection(LibrarySections.BOOKS) }
            ),
            ProfileHighlightItem(
                label = "Koleksi",
                imagePath = state.collections.firstOrNull()?.coverImagePath.orEmpty(),
                fallbackIcon = Icons.Outlined.CollectionsBookmark,
                accentColor = Color(0xFF56516E),
                onClick = { onOpenLibrarySection(LibrarySections.COLLECTIONS) }
            )
        )
    }

    // Build grid items per tab
    val tabTiles: List<ArchiveGridTile> = remember(
        selectedTab,
        state.photos,
        state.videos,
        state.journals,
        state.sketches,
        state.articles,
        state.notes,
        favoriteFilms,
        books,
        state.collections,
        profile.handle
    ) {
        when (selectedTab) {
            0 -> {
                // Mixed Instagram-style grid (Photos + Quote Journal Cards + Sketches + Videos)
                val mediaTiles = (state.photos + state.videos).sortedByDescending { it.createdAt }.map { m ->
                    val path = if (m.type == MediaTypes.VIDEO && m.thumbnailPath.isNotBlank()) m.thumbnailPath else m.filePath
                    ArchiveGridTile.VisualMedia(
                        id = m.id,
                        title = m.title,
                        path = path,
                        isVideo = m.type == MediaTypes.VIDEO,
                        onClick = { onOpenMediaDetail(m.id) }
                    )
                }
                val journalTiles = state.journals.mapIndexed { idx, j ->
                    ArchiveGridTile.QuoteEntry(
                        id = "journal_${j.id}",
                        title = j.title,
                        excerpt = RichTextCodec.toPlainText(j.body).ifBlank { "Catatan pribadi" },
                        meta = formatShortDate(j.dateMillis),
                        authorHandle = profile.handle,
                        tagLabel = j.mood.ifBlank { "Jurnal" },
                        gradient = if (idx % 2 == 0) listOf(Color(0xFF282C35), Color(0xFF14171D))
                        else listOf(Color(0xFF2D2532), Color(0xFF15141B)),
                        onClick = { onOpenJournalDetail(j.id) }
                    )
                }
                val sketchTiles = state.sketches.map { sk ->
                    ArchiveGridTile.VisualMedia(
                        id = sk.id + 100_000L,
                        title = sk.title,
                        path = sk.imagePath,
                        isVideo = false,
                        onClick = { onOpenLibrarySection(LibrarySections.SKETCHBOOK) }
                    )
                }
                // Interleave visually like Instagram feed (media, quote card, media...)
                val result = mutableListOf<ArchiveGridTile>()
                val maxLen = maxOf(mediaTiles.size, journalTiles.size, sketchTiles.size)
                for (i in 0 until maxLen) {
                    if (i < mediaTiles.size) result.add(mediaTiles[i])
                    if (i < journalTiles.size) result.add(journalTiles[i])
                    if (i < sketchTiles.size) result.add(sketchTiles[i])
                }
                result
            }
            1 -> {
                // Videos + Films + Photos
                val films = favoriteFilms.map { film ->
                    ArchiveGridTile.PosterCard(
                        id = "film_${film.id}",
                        title = film.title,
                        subtitle = film.creatorOrSubtitle.ifBlank { "Film Favorit" },
                        imagePath = film.imagePath,
                        icon = Icons.Outlined.Movie,
                        gradient = listOf(Color(0xFF3E312B), Color(0xFF1B1614)),
                        onClick = { onOpenLibrarySection(LibrarySections.FILMS) }
                    )
                }
                val vids = (state.videos + state.photos).map { m ->
                    val path = if (m.type == MediaTypes.VIDEO && m.thumbnailPath.isNotBlank()) m.thumbnailPath else m.filePath
                    ArchiveGridTile.VisualMedia(
                        id = m.id,
                        title = m.title,
                        path = path,
                        isVideo = m.type == MediaTypes.VIDEO,
                        onClick = { onOpenMediaDetail(m.id) }
                    )
                }
                films + vids
            }
            2 -> {
                // Reposts / Writings / Quote Cards (Articles, Notes, Journals)
                val artTiles = (state.articles + state.notes).mapIndexed { idx, w ->
                    ArchiveGridTile.QuoteEntry(
                        id = "writing_${w.id}",
                        title = w.title,
                        excerpt = RichTextCodec.toPlainText(w.body).ifBlank { w.subtitle },
                        meta = formatShortDate(w.updatedAt),
                        authorHandle = profile.handle,
                        tagLabel = w.category.ifBlank { w.type },
                        gradient = if (idx % 2 == 0) listOf(Color(0xFF233242), Color(0xFF121821))
                        else listOf(Color(0xFF332929), Color(0xFF181416)),
                        onClick = { onOpenArticleReader(w.id) }
                    )
                }
                val jTiles = state.journals.map { j ->
                    ArchiveGridTile.QuoteEntry(
                        id = "j2_${j.id}",
                        title = j.title,
                        excerpt = RichTextCodec.toPlainText(j.body),
                        meta = formatShortDate(j.dateMillis),
                        authorHandle = profile.handle,
                        tagLabel = j.mood.ifBlank { "Jurnal" },
                        gradient = listOf(Color(0xFF2A2D36), Color(0xFF16181D)),
                        onClick = { onOpenJournalDetail(j.id) }
                    )
                }
                artTiles + jTiles
            }
            else -> {
                // Collections & Books
                val cols = state.collections.map { col ->
                    ArchiveGridTile.PosterCard(
                        id = "col_${col.id}",
                        title = col.title,
                        subtitle = col.description.ifBlank { "Koleksi Pribadi" },
                        imagePath = col.coverImagePath,
                        icon = Icons.Outlined.CollectionsBookmark,
                        gradient = listOf(Color(0xFF2E3D4B), Color(0xFF151C24)),
                        onClick = { onOpenCollectionDetail(col.id) }
                    )
                }
                val bookTiles = books.map { b ->
                    ArchiveGridTile.PosterCard(
                        id = "book_${b.id}",
                        title = b.title,
                        subtitle = b.creatorOrSubtitle.ifBlank { "Buku" },
                        imagePath = b.imagePath,
                        icon = Icons.Outlined.MenuBook,
                        gradient = listOf(Color(0xFF3A483E), Color(0xFF171E19)),
                        onClick = { onOpenLibrarySection(LibrarySections.BOOKS) }
                    )
                }
                cols + bookTiles
            }
        }
    }
    val tabTileRows = remember(tabTiles) { tabTiles.chunked(3) }

    if (showMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMenuSheet = false },
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Menu & Arsip Semesta",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.Palette,
                    label = "Theme Studio",
                    subtitle = "Pilih 6 tema atau buat tema kustom dengan editor warna",
                    palette = palette,
                    modifier = Modifier.testTag("profile_theme_studio_menu_item"),
                    onClick = {
                        showMenuSheet = false
                        onOpenThemeStudio()
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.AutoAwesome,
                    label = "Lunari Studio",
                    subtitle = "Kostum, topi, ornamen & dekorasi akuarium Lunari",
                    palette = palette,
                    modifier = Modifier.testTag("profile_lunari_studio_menu_item"),
                    onClick = {
                        showMenuSheet = false
                        onOpenLunariStudio()
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.Tune,
                    label = "Personalisasi & Mode Tampilan",
                    subtitle = if (uColors.isDark) "Mode Gelap aktif • Atur skala & animasi" else "Mode Terang aktif • Atur skala & animasi",
                    palette = palette,
                    modifier = Modifier.testTag("profile_personalization_menu_item"),
                    onClick = {
                        showMenuSheet = false
                        onOpenPersonalization()
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.Backup,
                    label = "Cadangan & Pemulihan (.zip)",
                    subtitle = "Ekspor dan pulihkan seluruh arsip lokal",
                    palette = palette,
                    onClick = {
                        showMenuSheet = false
                        onOpenBackup()
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.Edit,
                    label = "Sunting Profil & Fokus Intelektual",
                    subtitle = profile.intellectualFocus.ifBlank { "Atur nama, bio & kutipan" },
                    palette = palette,
                    onClick = {
                        showMenuSheet = false
                        onEditProfile()
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.RecordVoiceOver,
                    label = "Suara & Identitas Lunari",
                    subtitle = "Atur karakter suara, kecepatan & volume",
                    palette = palette,
                    onClick = {
                        showMenuSheet = false
                        onOpenVoiceSettings()
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.ViewCarousel,
                    label = "Galeri Spasial 3D",
                    subtitle = "Ruang kurasi jurnal, esai & catatan",
                    palette = palette,
                    onClick = {
                        showMenuSheet = false
                        onOpenSpatialGallery()
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.EventNote,
                    label = "Tugas & Kalender",
                    subtitle = "$activeTodoCount tugas aktif tersisa",
                    palette = palette,
                    onClick = {
                        showMenuSheet = false
                        onOpenProductivity()
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.Public,
                    label = "Browser Ilmu & Markah",
                    subtitle = "${state.webBookmarks.size} tautan tersimpan",
                    palette = palette,
                    onClick = {
                        showMenuSheet = false
                        onOpenBrowser(primaryBookmarkUrl.orEmpty())
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.Psychology,
                    label = "Perjalanan Intelektual",
                    subtitle = "Catatan fokus, gagasan & surat masa depan",
                    palette = palette,
                    onClick = {
                        showMenuSheet = false
                        onOpenLibrarySection(LibrarySections.JOURNEY)
                    }
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("profile_screen"),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // 1. Instagram-style Top Action Bar (+ on left, @ badge + Settings + menu on right)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenCreate,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Buat arsip baru",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onOpenLibrarySection(LibrarySections.FUTURE_SELF) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AlternateEmail,
                                contentDescription = "Surat masa depan & catatan",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(23.dp)
                            )
                            val badgeCount = (activeTodoCount + state.journals.size.coerceAtMost(9)).coerceAtLeast(1)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .clip(CircleShape)
                                    .background(palette.redBadge)
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenPersonalization,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("profile_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Pengaturan & Personalisasi Tampilan",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        IconButton(
                            onClick = { showMenuSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("profile_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Menu,
                                contentDescription = "Menu profil",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }
                }
            }

            // 2. Avatar with floating speech/note bubble + Handle + 3-Column Stats
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Left Avatar + Floating Note Bubble + '+' Badge
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .height(98.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, palette.border, CircleShape)
                                    .clickable(onClick = onEditProfile)
                            ) {
                                LocalFileImage(
                                    path = profile.avatarPath,
                                    contentDescription = profile.displayName,
                                    fallbackDrawableRes = R.drawable.img_avatar_default,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Floating note pill overlapping top-left like Instagram Notes
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .widthIn(max = 92.dp)
                                    .clickable { onEditProfile() },
                                shape = RoundedCornerShape(14.dp),
                                color = palette.floatingBubble,
                                border = BorderStroke(0.8.dp, palette.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = profile.quote.ifBlank { "Catatan" },
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = palette.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Bottom-right '+' edit avatar badge
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 6.dp, bottom = 2.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(palette.avatarPlusBg)
                                    .border(2.dp, palette.bg, CircleShape)
                                    .clickable(onClick = onEditProfile),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Ubah foto profil",
                                    tint = palette.avatarPlusTint,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        // Right Handle + Display Name + 3 Stats
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clickable(onClick = onEditProfile),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = profile.handle.ifBlank { "penjelajah" },
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp
                                    ),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (profile.intellectualFocus.isNotBlank()) {
                                    Text(
                                        text = "  ${profile.intellectualFocus.split(" ").take(2).joinToString(" ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                ProfileStatCell(
                                    label = "arsip",
                                    value = totalPostsCount.toString(),
                                    palette = palette,
                                    onClick = { onOpenLibrarySection(LibrarySections.TIMELINE) }
                                )
                                ProfileStatCell(
                                    label = "bacaan",
                                    value = writingsAndBooksCount.toString(),
                                    palette = palette,
                                    onClick = { onOpenLibrarySection(LibrarySections.ARTICLES) }
                                )
                                ProfileStatCell(
                                    label = "koleksi",
                                    value = totalCollectionsCount.toString(),
                                    palette = palette,
                                    onClick = { onOpenLibrarySection(LibrarySections.COLLECTIONS) }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // 3. Bio, Quote, @Mention & Link
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (profile.quote.isNotBlank()) {
                            Text(
                                text = "“${profile.quote}”",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                        if (profile.bio.isNotBlank()) {
                            Text(
                                text = profile.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                        Text(
                            text = "@${profile.handle} • ${profile.interests.ifBlank { "Literasi & Refleksi" }}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = palette.linkAccent,
                            modifier = Modifier.clickable { onOpenLibrarySection(LibrarySections.JOURNEY) }
                        )

                        // Link row
                        Row(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clickable {
                                    if (primaryBookmarkUrl != null) onOpenBrowser(primaryBookmarkUrl)
                                    else onOpenLibrary()
                                },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = "Tautan pustaka",
                                tint = palette.linkAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = linkDisplayText,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = palette.linkAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // 4. "Dasbor semestamu" Card + quick Personalization chip
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenLibrarySection(LibrarySections.TIMELINE) },
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surface,
                        border = BorderStroke(0.6.dp, palette.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Dasbor semestamu",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "$totalArchiveCount arsip tersimpan lokal • ${state.todoTasks.count { it.isCompleted }} tugas selesai.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenPersonalization)
                                    .testTag("profile_theme_quick_chip"),
                                shape = RoundedCornerShape(50),
                                color = palette.buttonSurface,
                                border = BorderStroke(0.6.dp, palette.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (uColors.isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                                        contentDescription = "Personalisasi tema",
                                        tint = palette.linkAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (uColors.isDark) "Gelap" else "Terang",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 5. Action Buttons Row: [Sunting profil] [Cadangan ZIP] [Personalisasi]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onEditProfile,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.buttonSurface,
                                contentColor = palette.textPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("edit_profile_button")
                        ) {
                            Text(
                                text = "Sunting profil",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = onOpenBackup,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.buttonSurface,
                                contentColor = palette.textPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("profile_backup_button")
                        ) {
                            Text(
                                text = "Cadangan ZIP",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.buttonSurface)
                                .clickable(onClick = onOpenPersonalization)
                                .testTag("profile_personalization_icon_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = "Personalisasi Tampilan",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }

            // 6. Story Highlights Circular Row
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(highlights, key = { it.label }) { item ->
                        Column(
                            modifier = Modifier
                                .width(68.dp)
                                .clickable(onClick = item.onClick),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, palette.ringBorder, CircleShape)
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(item.accentColor),
                                contentAlignment = Alignment.Center
                            ) {
                                val hasHighlightImage = remember(item.imagePath) {
                                    item.imagePath.isNotBlank() && File(item.imagePath).exists()
                                }
                                if (hasHighlightImage) {
                                    LocalFileImage(
                                        path = item.imagePath,
                                        contentDescription = item.label,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = item.fallbackIcon,
                                        contentDescription = item.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            // 7. 4-Icon Archive Tab Bar (Grid, Media/Film, Writings/Reposts, Collections/Books)
            item {
                val tabs = listOf(
                    Triple(0, Icons.Filled.GridOn, "Semua Arsip"),
                    Triple(1, Icons.Outlined.Movie, "Media & Film"),
                    Triple(2, Icons.Outlined.Repeat, "Tulisan & Kutipan"),
                    Triple(3, Icons.Outlined.AccountBox, "Koleksi & Buku")
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        tabs.forEach { (idx, icon, desc) ->
                            val isSelected = selectedTab == idx
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { selectedTab = idx },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Spacer(Modifier.height(2.dp))
                                Icon(
                                    imageVector = icon,
                                    contentDescription = desc,
                                    tint = if (isSelected) palette.textPrimary else palette.textSecondary,
                                    modifier = Modifier.size(23.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(2.dp)
                                        .background(if (isSelected) palette.textPrimary else Color.Transparent)
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = palette.border)
                    Spacer(Modifier.height(2.dp))
                }
            }

            // 8. 3-Column Instagram Archive Grid
            if (tabTiles.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Belum ada arsip di tab ini",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Simpan foto, jurnal, sketsa, atau koleksi pribadimu untuk memenuhi kisi arsip.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onOpenCreate,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.buttonSurface,
                                contentColor = palette.textPrimary
                            )
                        ) {
                            Text("Buat Arsip Baru")
                        }
                    }
                }
            } else {
                items(
                    items = tabTileRows,
                    key = { row -> row.joinToString("|") { it.key } },
                    contentType = { "archive_row" }
                ) { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        rowItems.forEach { tile ->
                            ArchiveGridCell(
                                tile = tile,
                                palette = palette,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.76f)
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.76f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveGridCell(
    tile: ArchiveGridTile,
    palette: ProfilePalette,
    modifier: Modifier = Modifier
) {
    when (tile) {
        is ArchiveGridTile.VisualMedia -> {
            Box(
                modifier = modifier
                    .background(palette.surface)
                    .clickable(onClick = tile.onClick)
            ) {
                LocalFileImage(
                    path = tile.path,
                    contentDescription = tile.title,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0x99000000))
                            )
                        )
                )
                if (tile.isVideo) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(18.dp)
                    )
                }
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                )
            }
        }

        is ArchiveGridTile.QuoteEntry -> {
            Box(
                modifier = modifier
                    .background(Brush.verticalGradient(tile.gradient))
                    .clickable(onClick = tile.onClick)
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = tile.title,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                lineHeight = 13.sp
                            ),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tile.excerpt,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 9.5.sp,
                                lineHeight = 12.sp
                            ),
                            color = Color(0xFFC4C9D4),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "@${tile.authorHandle} • ${tile.meta}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = Color(0xFF9098A6),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color.Black.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 5.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    tint = Color(0xFF8FB3FF),
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = tile.tagLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        is ArchiveGridTile.PosterCard -> {
            Box(
                modifier = modifier
                    .background(Brush.verticalGradient(tile.gradient))
                    .clickable(onClick = tile.onClick)
            ) {
                if (tile.imagePath.isNotBlank() && File(tile.imagePath).exists()) {
                    LocalFileImage(
                        path = tile.imagePath,
                        contentDescription = tile.title,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = tile.title,
                        tint = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(36.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xCC0C0F14))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = tile.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tile.subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = Color(0xFFA0A6B2),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileMenuSheetItem(
    icon: ImageVector,
    label: String,
    subtitle: String,
    palette: ProfilePalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = palette.textPrimary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary
        )
    }
}

@Composable
private fun ProfileStatCell(
    label: String,
    value: String,
    palette: ProfilePalette,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary
        )
    }
}


@Composable
fun ProfileEditScreen(
    profile: UserProfileEntity,
    isBusy: Boolean,
    onSave: (
        displayName: String,
        handle: String,
        bio: String,
        quote: String,
        interests: String,
        intellectualFocus: String,
        avatarUri: Uri?,
        coverUri: Uri?
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val uColors = LocalUniverseColors.current
    var displayName by remember(profile.updatedAt) { mutableStateOf(profile.displayName) }
    var handle by remember(profile.updatedAt) { mutableStateOf(profile.handle) }
    var bio by remember(profile.updatedAt) { mutableStateOf(profile.bio) }
    var quote by remember(profile.updatedAt) { mutableStateOf(profile.quote) }
    var interests by remember(profile.updatedAt) { mutableStateOf(profile.interests) }
    var intellectualFocus by remember(profile.updatedAt) { mutableStateOf(profile.intellectualFocus) }
    var avatarUri by remember { mutableStateOf<Uri?>(null) }
    var coverUri by remember { mutableStateOf<Uri?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) avatarUri = uri }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) coverUri = uri }

    UniverseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            EditorialTopBar(
                title = "Sunting Profil",
                subtitle = "Identitas Pribadi",
                onBack = onBack
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = {
                            avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, uColors.hairlineBorder)
                    ) {
                        Text(if (avatarUri != null) "Foto Profil Dipilih ✓" else "Ubah Foto Profil", color = uColors.primary)
                    }
                    OutlinedButton(
                        onClick = {
                            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, uColors.hairlineBorder)
                    ) {
                        Text(if (coverUri != null) "Sampul Dipilih ✓" else "Ubah Sampul", color = uColors.primary)
                    }
                }
                if (avatarUri != null) {
                    BoundedAsyncImage(
                        model = avatarUri,
                        contentDescription = "Pratinjau avatar",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        maxDecodePx = 360
                    )
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Nama Tampilan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("Nama Panggilan / Handle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = quote,
                    onValueChange = { quote = it },
                    label = { Text("Kutipan Pribadi") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Biografi Singkat") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = interests,
                    onValueChange = { interests = it },
                    label = { Text("Minat Utama") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = intellectualFocus,
                    onValueChange = { intellectualFocus = it },
                    label = { Text("Fokus Perjalanan Intelektual") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )
            }
            Surface(
                color = uColors.bg,
                border = BorderStroke(0.5.dp, uColors.hairlineBorder)
            ) {
                Button(
                    onClick = {
                        onSave(displayName, handle, bio, quote, interests, intellectualFocus, avatarUri, coverUri)
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = uColors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Simpan Profil")
                }
            }
        }
    }
}

@Composable
fun BackupRestoreScreen(
    state: UniverseUiState,
    onExportBackup: (Uri, (Result<BackupSummary>) -> Unit) -> Unit,
    onRestoreBackup: (Uri, (Result<BackupSummary>) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var lastStatusMessage by remember { mutableStateOf<String?>(null) }
    var lastStatusIsError by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportBackup(uri) { res ->
                res.onSuccess { summary ->
                    lastStatusIsError = false
                    lastStatusMessage =
                        "Ekspor berhasil: ${summary.journalCount} jurnal, ${summary.writingCount} tulisan, ${summary.mediaCount} media, ${summary.sketchCount} sketsa, dan ${summary.mediaFilesCount} berkas tersimpan dalam ZIP."
                }.onFailure { err ->
                    lastStatusIsError = true
                    lastStatusMessage = "Ekspor gagal: ${err.localizedMessage}"
                }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    if (pendingRestoreUri != null) {
        ConfirmDeleteDialog(
            title = "Timpa Data Saat Ini?",
            message = "Memulihkan cadangan akan menggantikan seluruh jurnal, tulisan, koleksi, foto, dan video yang ada saat ini dengan isi berkas cadangan. Lanjutkan?",
            confirmText = "Pulihkan Sekarang",
            onConfirm = {
                val uriToRestore = pendingRestoreUri!!
                pendingRestoreUri = null
                onRestoreBackup(uriToRestore) { res ->
                    res.onSuccess { summary ->
                        lastStatusIsError = false
                        lastStatusMessage =
                            "Pemulihan berhasil: ${summary.journalCount} jurnal, ${summary.writingCount} tulisan, ${summary.mediaCount} media, dan ${summary.mediaFilesCount} berkas media dipulihkan lengkap beserta relasinya."
                    }.onFailure { err ->
                        lastStatusIsError = true
                        lastStatusMessage = "Pemulihan gagal: ${err.localizedMessage}"
                    }
                }
            },
            onDismiss = { pendingRestoreUri = null }
        )
    }

    UniverseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            EditorialTopBar(
                title = "Cadangan & Pemulihan",
                subtitle = "Perlindungan Data Lokal",
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = uColors.primarySoft,
                    border = BorderStroke(1.dp, uColors.primary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "PERINGATAN PENYIMPANAN LOKAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = uColors.primary
                        )
                        Text(
                            text = "Seluruh data dan media pribadimu disimpan 100% di dalam perangkat (SQLite & penyimpanan internal privat) tanpa server cloud. Jika aplikasi dihapus (uninstall) atau perangkat rusak tanpa membuat cadangan, seluruh data lokal dapat hilang secara permanen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = uColors.inkPrimary
                        )
                    }
                }

                EditorialCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Ringkasan Arsip Saat Ini", style = MaterialTheme.typography.titleMedium, color = uColors.inkPrimary)
                        Text(
                            text = "${state.journals.size} Jurnal • ${state.articles.size + state.notes.size} Tulisan • ${state.photos.size} Foto • ${state.videos.size} Video • ${state.collections.size} Koleksi • ${state.sketches.size} Sketsa • ${state.todoTasks.size} Tugas",
                            style = MaterialTheme.typography.bodySmall,
                            color = uColors.inkSecondary
                        )
                    }
                }

                Button(
                    onClick = {
                        exportLauncher.launch("my-little-universe-backup-${System.currentTimeMillis()}.zip")
                    },
                    enabled = !state.isBusy,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("export_backup_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = uColors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Ekspor Cadangan Lengkap (.zip)")
                }

                OutlinedButton(
                    onClick = {
                        restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    },
                    enabled = !state.isBusy,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("restore_backup_button"),
                    border = BorderStroke(1.dp, uColors.primary)
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, tint = uColors.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Pulihkan dari Berkas Cadangan (.zip)", color = uColors.primary)
                }

                if (state.isBusy) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = uColors.primary)
                        Text("Memproses berkas cadangan...", color = uColors.inkSecondary)
                    }
                }

                if (lastStatusMessage != null) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (lastStatusIsError) InkError.copy(alpha = 0.12f) else InkSuccess.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, if (lastStatusIsError) InkError else InkSuccess)
                    ) {
                        Text(
                            text = lastStatusMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = uColors.inkPrimary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}

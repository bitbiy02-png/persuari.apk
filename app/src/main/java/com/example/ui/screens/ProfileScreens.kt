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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CuratedKinds
import com.example.data.local.MediaItemEntity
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
    onOpenLunariStudio: () -> Unit = {},
    onOpenLunariChess: () -> Unit = {},
    onOpenWidgetsHub: () -> Unit = {},
    onOpenMoviesCatalog: () -> Unit = { onOpenLibrarySection(LibrarySections.FILMS) },
    onOpenMovieDetail: (Long) -> Unit = { onOpenLibrarySection(LibrarySections.FILMS) },
    onOpenMovieDiary: () -> Unit = { onOpenLibrarySection(LibrarySections.FILMS) },
    onOpenCollectionsHub: () -> Unit = { onOpenLibrarySection(LibrarySections.COLLECTIONS) },
    currentPlayingTrackId: Long? = null,
    isMusicPlaying: Boolean = false,
    currentPlayingTitle: String = "",
    currentPlayingArtist: String = "",
    currentPlayingCoverPath: String = "",
    onToggleProfileMusic: ((MediaItemEntity) -> Unit)? = null,
    isLunariBubbleHidden: Boolean = false,
    onToggleLunariBubbleHidden: () -> Unit = {}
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
    val totalPostsCount = state.journals.size + state.photos.size + state.videos.size
    val writingsAndBooksCount = state.articles.size + state.notes.size + books.size
    val totalCollectionsCount = state.collections.size + favoriteFilms.size
    val totalArchiveCount = totalPostsCount + writingsAndBooksCount + state.collections.size
    val activeTodoCount = remember(state.todoTasks) { state.todoTasks.count { !it.isCompleted } }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showActivityDialog by remember { mutableStateOf(false) }
    val todayEventCount = remember(state.calendarEvents) {
        val cal = java.util.Calendar.getInstance()
        val y = cal.get(java.util.Calendar.YEAR)
        val d = cal.get(java.util.Calendar.DAY_OF_YEAR)
        state.calendarEvents.count { ev ->
            val evCal = java.util.Calendar.getInstance().apply { timeInMillis = ev.dateMillis }
            evCal.get(java.util.Calendar.YEAR) == y && evCal.get(java.util.Calendar.DAY_OF_YEAR) == d
        }
    }
    val notificationCount = activeTodoCount + todayEventCount

    val primaryBookmarkUrl = state.webBookmarks.firstOrNull()?.url?.takeIf { it.isNotBlank() }
    val linkDisplayText = primaryBookmarkUrl ?: "mylittleuniverse.local/pustaka"

    val highlights = remember(
        state.journals,
        favoritePhotos,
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
        state.articles,
        state.notes,
        favoriteFilms,
        books,
        state.collections,
        profile.handle
    ) {
        when (selectedTab) {
            0 -> {
                // Mixed Instagram-style grid (Photos + Quote Journal Cards + Videos)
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
                        gradient = if (uColors.isDark) {
                            if (idx % 2 == 0) listOf(Color(0xFF282C35), Color(0xFF14171D))
                            else listOf(Color(0xFF2D2532), Color(0xFF15141B))
                        } else {
                            if (idx % 2 == 0) listOf(uColors.cardSurfaceSolid, uColors.primarySoft)
                            else listOf(uColors.sandSurface, uColors.backgroundSecondary)
                        },
                        onClick = { onOpenJournalDetail(j.id) }
                    )
                }
                // Interleave visually (media, quote card, media...)
                val result = mutableListOf<ArchiveGridTile>()
                val maxLen = maxOf(mediaTiles.size, journalTiles.size)
                for (i in 0 until maxLen) {
                    if (i < mediaTiles.size) result.add(mediaTiles[i])
                    if (i < journalTiles.size) result.add(journalTiles[i])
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
                        gradient = if (uColors.isDark) listOf(Color(0xFF3E312B), Color(0xFF1B1614))
                        else listOf(uColors.primary.copy(alpha = 0.72f), uColors.inkPrimary.copy(alpha = 0.88f)),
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
                        gradient = if (uColors.isDark) {
                            if (idx % 2 == 0) listOf(Color(0xFF233242), Color(0xFF121821))
                            else listOf(Color(0xFF332929), Color(0xFF181416))
                        } else {
                            if (idx % 2 == 0) listOf(uColors.cardSurfaceSolid, uColors.primarySoft)
                            else listOf(uColors.sandSurface, uColors.backgroundSecondary)
                        },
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
                        gradient = if (uColors.isDark) listOf(Color(0xFF2A2D36), Color(0xFF16181D))
                        else listOf(uColors.cardSurfaceSolid, uColors.primarySoft),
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
                        gradient = if (uColors.isDark) listOf(Color(0xFF2E3D4B), Color(0xFF151C24))
                        else listOf(uColors.secondary.copy(alpha = 0.78f), uColors.primary.copy(alpha = 0.88f)),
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
                        gradient = if (uColors.isDark) listOf(Color(0xFF3A483E), Color(0xFF171E19))
                        else listOf(uColors.primary.copy(alpha = 0.78f), uColors.inkPrimary.copy(alpha = 0.88f)),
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
                    .verticalScroll(rememberScrollState())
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
                    icon = Icons.Outlined.Notifications,
                    label = "Aktivitas & Notifikasi Hari Ini",
                    subtitle = if (notificationCount > 0) {
                        "$activeTodoCount tugas aktif • $todayEventCount agenda hari ini"
                    } else {
                        "Semua agenda hari ini sudah selesai"
                    },
                    palette = palette,
                    modifier = Modifier.testTag("profile_notifications_menu_item"),
                    onClick = {
                        showMenuSheet = false
                        showActivityDialog = true
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.Palette,
                    label = "Theme Studio",
                    subtitle = "Pilih tema atau buat tema kustom dengan editor warna",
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
                    icon = Icons.Outlined.Extension,
                    label = "Lunari Chess Arena",
                    subtitle = "Tantang Lunari dalam permainan catur 4 tingkat",
                    palette = palette,
                    modifier = Modifier.testTag("profile_lunari_chess_menu_item"),
                    onClick = {
                        showMenuSheet = false
                        onOpenLunariChess()
                    }
                )
                ProfileMenuSheetItem(
                    icon = if (isLunariBubbleHidden) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    label = if (isLunariBubbleHidden) "Tampilkan Gelembung Lunari" else "Sembunyikan Gelembung Lunari",
                    subtitle = if (isLunariBubbleHidden) "Gelembung sedang disembunyikan • ketuk untuk memunculkan" else "Sembunyikan agar tidak mengganggu tombol lain",
                    palette = palette,
                    modifier = Modifier.testTag("profile_toggle_lunari_bubble_item"),
                    onClick = {
                        showMenuSheet = false
                        onToggleLunariBubbleHidden()
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.Widgets,
                    label = "Persuari Widgets",
                    subtitle = "Kalender, To-Do, Galeri, Jurnal & Lunari di layar utama",
                    palette = palette,
                    modifier = Modifier.testTag("profile_widgets_hub_menu_item"),
                    onClick = {
                        showMenuSheet = false
                        onOpenWidgetsHub()
                    }
                )
                ProfileMenuSheetItem(
                    icon = Icons.Outlined.Movie,
                    label = "Film & Movie Diary",
                    subtitle = "${state.personalMovies.size} film • ${state.movieDiaryEntries.size} catatan diary",
                    palette = palette,
                    modifier = Modifier.testTag("profile_movies_menu_item"),
                    onClick = {
                        showMenuSheet = false
                        onOpenMoviesCatalog()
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

    if (showActivityDialog) {
        AlertDialog(
            onDismissRequest = { showActivityDialog = false },
            containerColor = uColors.cardSurfaceSolid,
            titleContentColor = uColors.inkPrimary,
            textContentColor = uColors.inkSecondary,
            title = {
                Text("Aktivitas Semesta Hari Ini", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Halo, ${profile.displayName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = uColors.primary
                    )
                    Text(
                        text = "“${state.dailyReflection}”",
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = uColors.inkPrimary
                    )
                    HorizontalDivider(color = uColors.hairlineBorder)
                    Text(
                        text = "• $activeTodoCount tugas menunggu diselesaikan\n• $todayEventCount agenda dijadwalkan hari ini\n• $totalArchiveCount arsip lokal tersimpan aman",
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.inkSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showActivityDialog = false
                        onOpenProductivity()
                    },
                    modifier = Modifier.testTag("profile_notifications_open_schedule_button")
                ) {
                    Text("Buka Jadwal", color = uColors.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showActivityDialog = false }) {
                    Text("Tutup", color = uColors.inkMuted)
                }
            }
        )
    }

    com.example.ui.collections.OceanProfileContent(
        state = state,
        onEditProfile = onEditProfile,
        onOpenPersonalization = onOpenPersonalization,
        onOpenMenu = { showMenuSheet = true },
        onOpenCreate = onOpenCreate,
        onOpenLibrarySection = onOpenLibrarySection,
        onOpenMediaDetail = onOpenMediaDetail,
        onOpenCollectionDetail = onOpenCollectionDetail,
        onOpenJournalDetail = onOpenJournalDetail,
        onOpenArticleReader = onOpenArticleReader,
        onOpenSpatialGallery = onOpenSpatialGallery,
        onOpenThemeStudio = onOpenThemeStudio,
        onOpenLunariStudio = onOpenLunariStudio,
        onOpenWidgetsHub = onOpenWidgetsHub,
        onOpenMoviesCatalog = onOpenMoviesCatalog,
        onOpenMovieDetail = onOpenMovieDetail,
        onOpenMovieDiary = onOpenMovieDiary,
        onOpenCollectionsHub = onOpenCollectionsHub,
        currentPlayingTrackId = currentPlayingTrackId,
        isMusicPlaying = isMusicPlaying,
        currentPlayingTitle = currentPlayingTitle,
        currentPlayingArtist = currentPlayingArtist,
        currentPlayingCoverPath = currentPlayingCoverPath,
        onToggleProfileMusic = onToggleProfileMusic
    )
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
            val uColors = LocalUniverseColors.current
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
                            color = if (uColors.isDark) Color.White else uColors.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tile.excerpt,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 9.5.sp,
                                lineHeight = 12.sp
                            ),
                            color = if (uColors.isDark) Color(0xFFC4C9D4) else uColors.inkSecondary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "@${tile.authorHandle} • ${tile.meta}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = if (uColors.isDark) Color(0xFF9098A6) else uColors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (uColors.isDark) Color.Black.copy(alpha = 0.45f) else uColors.primary.copy(alpha = 0.14f)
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
                                    tint = if (uColors.isDark) Color(0xFF8FB3FF) else uColors.primary,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = tile.tagLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = if (uColors.isDark) Color.White else uColors.inkPrimary,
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

    val context = LocalContext.current
    val uColors = LocalUniverseColors.current
    var displayName by remember(profile.updatedAt) { mutableStateOf(profile.displayName) }
    var handle by remember(profile.updatedAt) { mutableStateOf(profile.handle) }
    var bio by remember(profile.updatedAt) { mutableStateOf(profile.bio) }
    var quote by remember(profile.updatedAt) { mutableStateOf(profile.quote) }
    var interests by remember(profile.updatedAt) { mutableStateOf(profile.interests) }
    var intellectualFocus by remember(profile.updatedAt) { mutableStateOf(profile.intellectualFocus) }
    var avatarUri by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Uri?>(null) }
    var coverUri by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Uri?>(null) }

    val avatarPicker = rememberSafeImagePicker(
        onImagePicked = { uri -> avatarUri = uri },
        onError = { msg -> android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show() }
    )

    val coverPicker = rememberSafeImagePicker(
        onImagePicked = { uri -> coverUri = uri },
        onError = { msg -> android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show() }
    )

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
                        onClick = { avatarPicker.launchGallery() },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, uColors.hairlineBorder)
                    ) {
                        Text(if (avatarUri != null) "Foto Profil Dipilih ✓" else "Ubah Foto Profil", color = uColors.primary)
                    }
                    OutlinedButton(
                        onClick = { coverPicker.launchGallery() },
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
                            text = "${state.journals.size} Jurnal • ${state.articles.size + state.notes.size} Tulisan • ${state.photos.size} Foto • ${state.videos.size} Video • ${state.collections.size} Koleksi • ${state.todoTasks.size} Tugas",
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

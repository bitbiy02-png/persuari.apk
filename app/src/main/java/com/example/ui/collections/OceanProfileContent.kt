package com.example.ui.collections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.example.data.local.PersonalMovieEntity
import com.example.ui.UniverseUiState
import com.example.ui.components.LocalFileImage
import com.example.ui.components.RichTextCodec
import com.example.ui.components.formatShortDate
import com.example.ui.navigation.LibrarySections
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import com.example.ui.components.LiquidGlassAlbumCoverVisual
import com.example.ui.theme.LocalUniverseColors
import org.json.JSONArray
import org.json.JSONObject
import com.example.ui.theme.CaveatFamily
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File

private data class ProfileSocialLink(
    val id: String,
    val platform: String,
    val label: String,
    val url: String
)

private object ProfileSocialLinksStore {
    private const val PREFS_NAME = "persuari_profile_social_links"
    private const val KEY_LINKS = "links_json"

    fun load(context: Context): List<ProfileSocialLink> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LINKS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { "link_$i" }
                    val platform = obj.optString("platform", "Website")
                    val label = obj.optString("label").ifBlank { platform }
                    val url = obj.optString("url")
                    if (url.isNotBlank()) add(ProfileSocialLink(id, platform, label, url))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, links: List<ProfileSocialLink>) {
        val arr = JSONArray()
        links.forEach { link ->
            arr.put(
                JSONObject()
                    .put("id", link.id)
                    .put("platform", link.platform)
                    .put("label", link.label)
                    .put("url", link.url)
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LINKS, arr.toString())
            .apply()
    }

    fun normalizeUrl(platform: String, rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        val handle = trimmed.removePrefix("@").trim()
        return when (platform.lowercase()) {
            "instagram" -> if (trimmed.contains("instagram.com", true)) "https://$trimmed" else "https://instagram.com/$handle"
            "tiktok" -> if (trimmed.contains("tiktok.com", true)) "https://$trimmed" else "https://tiktok.com/@$handle"
            "x", "twitter" -> if (trimmed.contains(".")) "https://$trimmed" else "https://x.com/$handle"
            "youtube" -> if (trimmed.contains("youtu", true)) "https://$trimmed" else "https://youtube.com/@$handle"
            "spotify" -> if (trimmed.contains("spotify.com", true)) "https://$trimmed" else "https://open.spotify.com/search/$handle"
            else -> "https://$trimmed"
        }
    }
}

private data class CollectionShelfTile(
    val id: String,
    val title: String,
    val count: Int,
    val imagePath: String,
    val fallbackIcon: ImageVector,
    val accentTop: Color,
    val accentBottom: Color,
    val onClick: () -> Unit,
    val onMore: () -> Unit
)

private data class PersonalBadge(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val earned: Boolean,
    val progressLabel: String
)

private data class PrivateRoomItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun OceanProfileContent(
    state: UniverseUiState,
    onEditProfile: () -> Unit,
    onOpenPersonalization: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenCreate: () -> Unit,
    onOpenLibrarySection: (String) -> Unit,
    onOpenMediaDetail: (Long) -> Unit,
    onOpenCollectionDetail: (Long) -> Unit,
    onOpenJournalDetail: (Long) -> Unit,
    onOpenArticleReader: (Long) -> Unit,
    onOpenSpatialGallery: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenLunariStudio: () -> Unit,
    onOpenWidgetsHub: () -> Unit,
    onOpenMoviesCatalog: () -> Unit,
    onOpenMovieDetail: (Long) -> Unit,
    onOpenMovieDiary: () -> Unit,
    onOpenCollectionsHub: () -> Unit,
    currentPlayingTrackId: Long? = null,
    isMusicPlaying: Boolean = false,
    currentPlayingTitle: String = "",
    currentPlayingArtist: String = "",
    currentPlayingCoverPath: String = "",
    onToggleProfileMusic: ((MediaItemEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val uColors = LocalUniverseColors.current
    val palette = rememberOceanPalette()
    val profile = state.profile
    var socialLinks by remember { mutableStateOf(ProfileSocialLinksStore.load(context)) }
    var showSocialLinksDialog by remember { mutableStateOf(false) }

    val books = remember(state.curatedItems) {
        state.curatedItems.filter { it.kind == CuratedKinds.BOOK }
    }
    val legacyFilms = remember(state.curatedItems) {
        state.curatedItems.filter { it.kind == CuratedKinds.FILM }
    }
    val places = remember(state.curatedItems) {
        state.curatedItems.filter { it.kind == CuratedKinds.PLACE }
    }

    val totalMoviesCount = state.personalMovies.size + legacyFilms.size
    val totalMemoriesCount = state.photos.size + state.videos.size
    val totalCollectionsCount = state.collections.size
    val favoriteOrLatestAudio = remember(state.audioItems) {
        state.audioItems.firstOrNull { it.isFavorite }
            ?: state.audioItems.maxByOrNull { it.createdAt }
    }
    val displayedAudio = remember(currentPlayingTrackId, state.audioItems, favoriteOrLatestAudio) {
        currentPlayingTrackId?.let { id -> state.audioItems.firstOrNull { it.id == id } }
            ?: favoriteOrLatestAudio
    }
    val isDisplayedAudioPlaying = isMusicPlaying && displayedAudio != null && currentPlayingTrackId == displayedAudio.id

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabLabels = remember { listOf("Shelves", "Posts", "Reposts", "Badges", "Rooms") }

    val shelfCards = remember(
        totalMoviesCount,
        state.audioItems,
        books,
        places,
        state.personalMovies,
        legacyFilms,
        state.collections
    ) {
        buildList {
            add(
                CollectionShelfTile(
                    id = "shelf_movies",
                    title = "Movies & Series",
                    count = totalMoviesCount,
                    imagePath = state.personalMovies.firstOrNull { it.effectivePosterModel.isNotBlank() }?.effectivePosterModel
                        ?: legacyFilms.firstOrNull()?.imagePath.orEmpty(),
                    fallbackIcon = Icons.Outlined.Movie,
                    accentTop = if (palette.isDark) Color(0xFF285C87) else palette.accent,
                    accentBottom = if (palette.isDark) Color(0xFF102A43) else palette.bgBottom,
                    onClick = onOpenMoviesCatalog,
                    onMore = onOpenMovieDiary
                )
            )
            add(
                CollectionShelfTile(
                    id = "shelf_music",
                    title = "Music",
                    count = state.audioItems.size,
                    imagePath = state.audioItems.firstOrNull()?.thumbnailPath.orEmpty(),
                    fallbackIcon = Icons.Outlined.MusicNote,
                    accentTop = if (palette.isDark) Color(0xFF204B72) else palette.accent.copy(alpha = 0.85f),
                    accentBottom = if (palette.isDark) Color(0xFF0D2134) else palette.bgBottom,
                    onClick = { onOpenLibrarySection(LibrarySections.MUSIC) },
                    onMore = { onOpenLibrarySection(LibrarySections.MUSIC) }
                )
            )
            add(
                CollectionShelfTile(
                    id = "shelf_books",
                    title = "Books",
                    count = books.size,
                    imagePath = books.firstOrNull()?.imagePath.orEmpty(),
                    fallbackIcon = Icons.Outlined.AutoStories,
                    accentTop = if (palette.isDark) Color(0xFF33678D) else palette.accent.copy(alpha = 0.92f),
                    accentBottom = if (palette.isDark) Color(0xFF14314A) else palette.bgBottom,
                    onClick = { onOpenLibrarySection(LibrarySections.BOOKS) },
                    onMore = { onOpenLibrarySection(LibrarySections.BOOKS) }
                )
            )
            add(
                CollectionShelfTile(
                    id = "shelf_places",
                    title = "Favorite Places",
                    count = places.size,
                    imagePath = places.firstOrNull()?.imagePath.orEmpty(),
                    fallbackIcon = Icons.Outlined.Place,
                    accentTop = if (palette.isDark) Color(0xFF3B769E) else palette.accent,
                    accentBottom = if (palette.isDark) Color(0xFF163752) else palette.bgBottom,
                    onClick = { onOpenLibrarySection(LibrarySections.PLACES) },
                    onMore = { onOpenLibrarySection(LibrarySections.PLACES) }
                )
            )
            state.collections.take(4).forEach { col ->
                val count = state.collectionCrossRefs.count { it.collectionId == col.id } +
                    state.collectionEngineItems.count { it.collectionId == col.id }
                add(
                    CollectionShelfTile(
                        id = "col_${col.id}",
                        title = col.title,
                        count = count,
                        imagePath = col.coverImagePath,
                        fallbackIcon = Icons.Outlined.CollectionsBookmark,
                        accentTop = if (palette.isDark) Color(0xFF24557D) else palette.accent,
                        accentBottom = if (palette.isDark) Color(0xFF10283E) else palette.bgBottom,
                        onClick = { onOpenCollectionDetail(col.id) },
                        onMore = { onOpenCollectionDetail(col.id) }
                    )
                )
            }
        }
    }

    val badges = remember(state.journals, state.personalMovies, books, totalMemoriesCount, state.todoTasks) {
        val watched = state.personalMovies.count { it.isWatched }
        val completedTodos = state.todoTasks.count { it.isCompleted }
        listOf(
            PersonalBadge(
                id = "badge_journal",
                title = "Penulis Sunyi",
                subtitle = "Tulis jurnal pertamamu",
                icon = Icons.Outlined.EditNote,
                earned = state.journals.isNotEmpty(),
                progressLabel = "${state.journals.size} / 1 jurnal"
            ),
            PersonalBadge(
                id = "badge_film",
                title = "Penjelajah Sinema",
                subtitle = "Tandai 3 film ditonton",
                icon = Icons.Outlined.Movie,
                earned = watched >= 3,
                progressLabel = "$watched / 3 film"
            ),
            PersonalBadge(
                id = "badge_books",
                title = "Kurator Pustaka",
                subtitle = "Arsipkan 3 buku pilihan",
                icon = Icons.Outlined.AutoStories,
                earned = books.size >= 3,
                progressLabel = "${books.size} / 3 buku"
            ),
            PersonalBadge(
                id = "badge_memories",
                title = "Penjaga Kenangan",
                subtitle = "Simpan 5 foto atau video",
                icon = Icons.Outlined.PhotoLibrary,
                earned = totalMemoriesCount >= 5,
                progressLabel = "$totalMemoriesCount / 5 memori"
            ),
            PersonalBadge(
                id = "badge_tasks",
                title = "Ritme Teratur",
                subtitle = "Selesaikan 5 tugas pribadi",
                icon = Icons.Outlined.TaskAlt,
                earned = completedTodos >= 5,
                progressLabel = "$completedTodos / 5 selesai"
            )
        )
    }

    val privateRooms = remember(onOpenLibrarySection, onOpenMovieDiary, onOpenSpatialGallery, onOpenWidgetsHub, onOpenLunariStudio, onOpenThemeStudio) {
        listOf(
            PrivateRoomItem("Jurnal Pribadi", "Catatan harian & refleksi sunyi", Icons.Outlined.Book) {
                onOpenLibrarySection(LibrarySections.JOURNAL)
            },
            PrivateRoomItem("Movie Diary", "Linimasa tontonan & statistik", Icons.Outlined.CalendarMonth, onOpenMovieDiary),
            PrivateRoomItem("Galeri Spasial 3D", "Ruang kurasi visual tulisanmu", Icons.Outlined.ViewCarousel, onOpenSpatialGallery),
            PrivateRoomItem("Persuari Widgets", "Widget kalender, tugas & Lunari", Icons.Outlined.Widgets, onOpenWidgetsHub),
            PrivateRoomItem("Lunari Studio", "Kostum & dekorasi akuarium", Icons.Outlined.AutoAwesome, onOpenLunariStudio),
            PrivateRoomItem("Theme Studio", "Palet & suasana tampilan", Icons.Outlined.Palette, onOpenThemeStudio)
        )
    }

    val repostQuotes = remember(state.personalMovies, state.articles, state.notes, state.journals) {
        buildList {
            state.personalMovies
                .filter { it.shortQuote.isNotBlank() || it.personalReview.isNotBlank() }
                .forEach { m ->
                    add(
                        Triple(
                            "Film • ${m.title}",
                            m.shortQuote.ifBlank { m.personalReview },
                            { onOpenMovieDetail(m.id) }
                        )
                    )
                }
            state.journals.take(6).forEach { j ->
                val text = RichTextCodec.toPlainText(j.body)
                if (text.isNotBlank()) {
                    add(
                        Triple(
                            "Jurnal • ${j.title}",
                            text,
                            { onOpenJournalDetail(j.id) }
                        )
                    )
                }
            }
            (state.articles + state.notes).take(6).forEach { w ->
                val text = RichTextCodec.toPlainText(w.body).ifBlank { w.subtitle }
                if (text.isNotBlank()) {
                    add(
                        Triple(
                            "${if (w.type == "ARTICLE") "Artikel" else "Catatan"} • ${w.title}",
                            text,
                            { onOpenArticleReader(w.id) }
                        )
                    )
                }
            }
        }
    }

    val visualMemories = remember(state.photos, state.videos) {
        (state.photos + state.videos).sortedByDescending { it.createdAt }.map { m ->
            val path = if (m.type == MediaTypes.VIDEO && m.thumbnailPath.isNotBlank()) m.thumbnailPath else m.filePath
            Triple(m.title, path, { onOpenMediaDetail(m.id) })
        }
    }

    OceanBlueBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("profile_screen"),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // 1. Seamless Gradient-Blended Cover + Compact Top Bar (Edit pencil next to Settings) + Avatar
            item {
                val blendTarget = uColors.bg
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(198.dp)
                ) {
                    // Cover artwork seamlessly dissolving into the active theme background
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(198.dp)
                            .clickable(onClick = onEditProfile)
                    ) {
                        if (profile.coverPath.isNotBlank() && File(profile.coverPath).exists()) {
                            LocalFileImage(
                                path = profile.coverPath,
                                contentDescription = "Sampul profil",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_profile_cover),
                                contentDescription = "Sampul profil",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        // Soft top readability scrim so white header icons stay crisp on bright covers
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = if (palette.isDark) 0.42f else 0.24f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        // Seamless multi-stop bottom dissolve into theme background (no hard dividing edge)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.36f to blendTarget.copy(alpha = 0.14f),
                                        0.62f to blendTarget.copy(alpha = 0.52f),
                                        0.84f to blendTarget.copy(alpha = 0.88f),
                                        1.0f to blendTarget
                                    )
                                )
                        )
                    }

                    // Compact Top Bar with Edit Pencil right next to Settings
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.mascot_idle),
                                contentDescription = "Lunari",
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Persuari",
                                fontFamily = PlayfairDisplayFamily,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 22.sp,
                                color = Color.White
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onEditProfile,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("edit_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Sunting profil",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            IconButton(
                                onClick = onOpenPersonalization,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("profile_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Pengaturan",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            IconButton(
                                onClick = onOpenMenu,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("profile_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Menu,
                                    contentDescription = "Menu profil",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // Avatar cleanly seated in lower-left over the dissolved cover edge (no large Lunari mascot on right)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 20.dp, bottom = 2.dp)
                            .size(90.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(CircleShape)
                                .border(2.2.dp, uColors.bg.copy(alpha = 0.92f), CircleShape)
                                .border(1.2.dp, uColors.primary.copy(alpha = 0.72f), CircleShape)
                                .padding(2.5.dp)
                                .clip(CircleShape)
                                .background(palette.surface)
                                .clickable(onClick = onEditProfile)
                        ) {
                            LocalFileImage(
                                path = profile.avatarPath,
                                contentDescription = profile.displayName,
                                fallbackDrawableRes = R.drawable.img_avatar_default,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(palette.activePillBg)
                                .border(1.5.dp, uColors.bg, CircleShape)
                                .clickable(onClick = onEditProfile),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "Ubah foto profil",
                                tint = palette.activePillText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // 2. Identity + Social Links Row (Instagram, TikTok, custom) + Quote (compact vertical rhythm)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = profile.displayName,
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 25.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "@${profile.handle.ifBlank { "persuari" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Social Links Menu (Instagram, TikTok, custom links) right under @handle
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("profile_social_links_row"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        socialLinks.forEach { link ->
                            val chipIcon = when (link.platform.lowercase()) {
                                "instagram" -> Icons.Outlined.PhotoCamera
                                "tiktok" -> Icons.Outlined.MusicVideo
                                "youtube" -> Icons.Outlined.PlayCircle
                                "spotify" -> Icons.Outlined.GraphicEq
                                else -> Icons.Outlined.Link
                            }
                            Surface(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link.url)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }.onFailure {
                                        Toast.makeText(context, "Tidak dapat membuka tautan", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = uColors.cardSurface.copy(alpha = if (uColors.isDark) 0.55f else 0.72f),
                                border = BorderStroke(0.7.dp, uColors.hairlineBorder),
                                modifier = Modifier.heightIn(min = 34.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = chipIcon,
                                        contentDescription = link.platform,
                                        tint = uColors.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = link.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = palette.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Compact "+ Tautan" / Manage chip for Instagram, TikTok, and custom links
                        Surface(
                            onClick = { showSocialLinksDialog = true },
                            shape = RoundedCornerShape(50),
                            color = uColors.primary.copy(alpha = if (uColors.isDark) 0.16f else 0.10f),
                            border = BorderStroke(0.7.dp, uColors.primary.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .testTag("profile_manage_social_links_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (socialLinks.isEmpty()) Icons.Filled.Add else Icons.Outlined.Edit,
                                    contentDescription = "Kelola tautan sosial",
                                    tint = uColors.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (socialLinks.isEmpty()) "Instagram / TikTok" else "Atur Tautan",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = uColors.primary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Quote directly below Social Links
                    Spacer(Modifier.height(6.dp))
                    val displayQuote = profile.quote.ifBlank { "Mengumpulkan kepingan kecil kehidupan." }
                    Text(
                        text = "“$displayQuote”",
                        fontFamily = PlayfairDisplayFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp,
                        color = palette.textSecondary
                    )
                    Canvas(
                        modifier = Modifier
                            .width(112.dp)
                            .height(6.dp)
                    ) {
                        val path = Path().apply {
                            moveTo(0f, size.height * 0.65f)
                            quadraticTo(size.width * 0.25f, 0f, size.width * 0.52f, size.height * 0.62f)
                            quadraticTo(size.width * 0.78f, size.height, size.width, size.height * 0.45f)
                        }
                        drawPath(
                            path = path,
                            color = uColors.primary.copy(alpha = 0.52f),
                            style = Stroke(width = 2f, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // 3. Refined Liquid Glass Music Track Widget (directly below quote, above stats card)
            item {
                Spacer(Modifier.height(8.dp))
                val barTitle = when {
                    isDisplayedAudioPlaying && currentPlayingTitle.isNotBlank() -> currentPlayingTitle
                    displayedAudio != null -> displayedAudio.title
                    else -> "Arsip Musik • Tambah lagu favoritmu"
                }
                val barSubtitle = when {
                    isDisplayedAudioPlaying -> "Sedang diputar • ${currentPlayingArtist.ifBlank { "Offline" }}"
                    displayedAudio?.isFavorite == true -> "Favorit • ${displayedAudio.description.ifBlank { "Siap diputar" }}"
                    displayedAudio != null -> displayedAudio.description.ifBlank { displayedAudio.tags.takeIf { it.isNotBlank() } ?: "Arsip Musik Offline" }
                    else -> null
                }
                val barCoverPath = when {
                    isDisplayedAudioPlaying && currentPlayingCoverPath.isNotBlank() -> currentPlayingCoverPath
                    displayedAudio != null -> displayedAudio.thumbnailPath
                    else -> ""
                }
                val glassShape = RoundedCornerShape(24.dp)
                val glassTop = if (uColors.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.68f)
                val glassMid = if (uColors.isDark) uColors.primary.copy(alpha = 0.12f) else uColors.cardSurface.copy(alpha = 0.44f)
                val glassBot = if (uColors.isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.24f)
                val glassRim = Brush.linearGradient(
                    colors = if (uColors.isDark) {
                        listOf(
                            Color.White.copy(alpha = 0.36f),
                            Color.White.copy(alpha = 0.08f),
                            uColors.primary.copy(alpha = 0.32f)
                        )
                    } else {
                        listOf(
                            Color.White.copy(alpha = 0.92f),
                            Color.White.copy(alpha = 0.36f),
                            uColors.primary.copy(alpha = 0.38f)
                        )
                    }
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .shadow(
                            elevation = if (uColors.isDark) 10.dp else 6.dp,
                            shape = glassShape,
                            ambientColor = uColors.primary.copy(alpha = 0.24f),
                            spotColor = uColors.primary.copy(alpha = 0.18f)
                        )
                        .clip(glassShape)
                        .background(Brush.verticalGradient(listOf(glassTop, glassMid, glassBot)))
                        .border(1.1.dp, glassRim, glassShape)
                        .testTag("profile_music_bar")
                ) {
                    // Subtle glossy liquid highlight sheen across upper lip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (uColors.isDark) 0.12f else 0.48f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenLibrarySection(LibrarySections.MUSIC) }
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                        ) {
                            LiquidGlassAlbumCoverVisual(
                                coverPath = barCoverPath,
                                title = barTitle,
                                isPlaying = isDisplayedAudioPlaying,
                                sizeDp = 42.dp,
                                cornerRadiusDp = 12.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = barTitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (displayedAudio != null) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (displayedAudio != null) palette.textPrimary else palette.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (barSubtitle != null) {
                                    Text(
                                        text = barSubtitle,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                        color = if (isDisplayedAudioPlaying) uColors.primary else palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (displayedAudio != null) {
                            IconButton(
                                onClick = {
                                    if (onToggleProfileMusic != null) {
                                        onToggleProfileMusic(displayedAudio)
                                    } else {
                                        onOpenLibrarySection(LibrarySections.MUSIC)
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("profile_music_play_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isDisplayedAudioPlaying) {
                                                Brush.linearGradient(listOf(uColors.primary, uColors.secondary))
                                            } else {
                                                Brush.linearGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = if (uColors.isDark) 0.22f else 0.78f),
                                                        uColors.primary.copy(alpha = if (uColors.isDark) 0.28f else 0.18f)
                                                    )
                                                )
                                            }
                                        )
                                        .border(
                                            0.9.dp,
                                            Color.White.copy(alpha = if (uColors.isDark) 0.35f else 0.85f),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isDisplayedAudioPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (isDisplayedAudioPlaying) "Jeda musik" else "Putar musik",
                                        tint = if (isDisplayedAudioPlaying) Color.White else uColors.primary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        } else {
                            IconButton(
                                onClick = { onOpenLibrarySection(LibrarySections.MUSIC) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("profile_music_open_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Buka arsip musik",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Translucent 4-Column Real Stats Bar (now below the Liquid Glass music widget)
            item {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.glassSurface,
                    border = BorderStroke(0.8.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 8.dp, start = 8.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OceanStatColumn(
                                icon = Icons.Outlined.AutoAwesome,
                                value = state.journals.size.toString(),
                                label = "Journals",
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenLibrarySection(LibrarySections.JOURNAL) }
                            )
                            Box(Modifier.width(0.8.dp).height(34.dp).background(palette.border))
                            OceanStatColumn(
                                icon = Icons.Outlined.AutoStories,
                                value = books.size.toString(),
                                label = "Books",
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenLibrarySection(LibrarySections.BOOKS) }
                            )
                            Box(Modifier.width(0.8.dp).height(34.dp).background(palette.border))
                            OceanStatColumn(
                                icon = Icons.Outlined.GridView,
                                value = totalCollectionsCount.toString(),
                                label = "Collections",
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenCollectionsHub
                            )
                            Box(Modifier.width(0.8.dp).height(34.dp).background(palette.border))
                            OceanStatColumn(
                                icon = Icons.Outlined.PhotoLibrary,
                                value = totalMemoriesCount.toString(),
                                label = "Memories",
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenLibrarySection(LibrarySections.PHOTOS) }
                            )
                        }
                        HorizontalDivider(
                            color = palette.border.copy(alpha = 0.55f),
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        val watchedMoviesCount = remember(state.personalMovies) {
                            state.personalMovies.count { it.isWatched }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenMoviesCatalog() }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$watchedMoviesCount film ditonton",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Text("•", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenLibrarySection(LibrarySections.MUSIC) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${state.audioItems.size} musik",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Text("•", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenLibrarySection(LibrarySections.NOTES) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${state.notes.size} catatan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 5. Five Horizontal Pill Tabs: Shelves, Posts, Reposts, Badges, Rooms
            item {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabLabels.forEachIndexed { idx, label ->
                        val selected = selectedTab == idx
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) palette.activePillBg else palette.glassSurface,
                            border = BorderStroke(
                                width = if (selected) 1.dp else 0.7.dp,
                                color = if (selected) palette.accent.copy(alpha = 0.75f) else palette.border
                            ),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedTab = idx }
                                .testTag("profile_tab_${label.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = 13.sp
                                    ),
                                    color = if (selected) palette.activePillText else palette.textSecondary
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // 6. Tab Content
            when (selectedTab) {
                0 -> {
                    // My Collections Horizontal Carousel
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "My Collections",
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 20.sp,
                                color = palette.textPrimary
                            )
                            TextButton(
                                onClick = onOpenCollectionsHub,
                                modifier = Modifier.testTag("profile_see_all_collections")
                            ) {
                                Text("See all →", color = palette.accent, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(shelfCards, key = { it.id }) { card ->
                                CollectionCarouselCard(card = card, palette = palette)
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                    }

                    // Movies Shelf Preview Container
                    item {
                        MoviesPreviewShelfCard(
                            movies = state.personalMovies,
                            totalCount = totalMoviesCount,
                            palette = palette,
                            onOpenCatalog = onOpenMoviesCatalog,
                            onOpenMovieDetail = onOpenMovieDetail
                        )
                        Spacer(Modifier.height(14.dp))
                    }

                    // Photos Shelf Preview Container directly underneath Movies rack
                    item {
                        PhotosPreviewShelfCard(
                            photos = state.photos,
                            palette = palette,
                            onOpenPhotosArchive = { onOpenLibrarySection(LibrarySections.PHOTOS) },
                            onOpenPhotoDetail = onOpenMediaDetail
                        )
                        Spacer(Modifier.height(14.dp))
                    }

                    // Real Personal Activity Snippet (movies, collections, notes, journals)
                    item {
                        val latestActivity = remember(state.personalMovies, state.collections, state.notes, state.journals) {
                            val items = mutableListOf<Triple<Long, String, () -> Unit>>()
                            state.personalMovies.maxByOrNull { it.updatedAt }?.let {
                                items.add(Triple(it.updatedAt, "Film: ${it.title} • ${formatShortDate(it.updatedAt)}", { onOpenMovieDetail(it.id) }))
                            }
                            state.collections.maxByOrNull { it.updatedAt }?.let {
                                items.add(Triple(it.updatedAt, "Koleksi: ${it.title} • ${formatShortDate(it.updatedAt)}", { onOpenCollectionDetail(it.id) }))
                            }
                            state.notes.maxByOrNull { it.updatedAt }?.let {
                                items.add(Triple(it.updatedAt, "Catatan: ${it.title} • ${formatShortDate(it.updatedAt)}", { onOpenArticleReader(it.id) }))
                            }
                            state.journals.maxByOrNull { it.updatedAt }?.let {
                                items.add(Triple(it.updatedAt, "Jurnal: ${it.title} • ${formatShortDate(it.updatedAt)}", { onOpenJournalDetail(it.id) }))
                            }
                            items.sortedByDescending { it.first }.take(4)
                        }
                        if (latestActivity.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = palette.glassSurface,
                                border = BorderStroke(0.7.dp, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Aktivitas Terkini",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    latestActivity.forEach { (_, text, action) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(onClick = action)
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = text,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = palette.textMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Posts (Visual Memories 3-Column Grid)
                    if (visualMemories.isEmpty()) {
                        item {
                            EmptyTabSurface(
                                icon = Icons.Outlined.PhotoLibrary,
                                title = "Belum ada memori visual",
                                description = "Simpan foto atau video ke arsip lokal untuk mengisinya.",
                                ctaLabel = "Tambah Arsip",
                                palette = palette,
                                onClick = onOpenCreate
                            )
                        }
                    } else {
                        items(visualMemories.chunked(3)) { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { (title, path, click) ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.surfaceElevated,
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.86f)
                                            .clickable(onClick = click)
                                    ) {
                                        Box(Modifier.fillMaxSize()) {
                                            LocalFileImage(
                                                path = path,
                                                contentDescription = title,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(36.dp)
                                                    .align(Alignment.BottomCenter)
                                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC061320))))
                                            )
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                                            )
                                        }
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }

                2 -> {
                    // Reposts (Private Quotes from Movies, Journals & Writings)
                    if (repostQuotes.isEmpty()) {
                        item {
                            EmptyTabSurface(
                                icon = Icons.Outlined.FormatQuote,
                                title = "Belum ada kutipan tersimpan",
                                description = "Tambahkan kutipan favorit pada film, jurnal, atau catatanmu.",
                                ctaLabel = "Buka Katalog Film",
                                palette = palette,
                                onClick = onOpenMoviesCatalog
                            )
                        }
                    } else {
                        items(repostQuotes) { (source, quote, click) ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.glassSurface,
                                border = BorderStroke(0.7.dp, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 5.dp)
                                    .clickable(onClick = click)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "“$quote”",
                                        fontFamily = PlayfairDisplayFamily,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 15.sp,
                                        color = palette.textPrimary,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = source,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // Badges (Real local milestones)
                    items(badges, key = { it.id }) { badge ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.glassSurface,
                            border = BorderStroke(
                                width = if (badge.earned) 1.dp else 0.7.dp,
                                color = if (badge.earned) palette.accent.copy(alpha = 0.65f) else palette.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 5.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (badge.earned) palette.activePillBg else palette.surfaceElevated,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = badge.icon,
                                            contentDescription = badge.title,
                                            tint = if (badge.earned) palette.activePillText else palette.textMuted,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = badge.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (badge.earned) palette.textPrimary else palette.textSecondary
                                    )
                                    Text(
                                        text = badge.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                                Text(
                                    text = if (badge.earned) "Tercapai" else badge.progressLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (badge.earned) palette.accent else palette.textMuted
                                )
                            }
                        }
                    }
                }

                else -> {
                    // Rooms (Private Personal Spaces)
                    items(privateRooms.chunked(2)) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { room ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = palette.glassSurface,
                                    border = BorderStroke(0.7.dp, palette.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(98.dp)
                                        .clickable(onClick = room.onClick)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Icon(room.icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                                        Column {
                                            Text(
                                                text = room.title,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = room.subtitle,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    if (showSocialLinksDialog) {
        ProfileSocialLinksDialog(
            links = socialLinks,
            onSaveLinks = { updated ->
                socialLinks = updated
                ProfileSocialLinksStore.save(context, updated)
            },
            onDismiss = { showSocialLinksDialog = false }
        )
    }
}

@Composable
private fun ProfileSocialLinksDialog(
    links: List<ProfileSocialLink>,
    onSaveLinks: (List<ProfileSocialLink>) -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val platforms = remember { listOf("Instagram", "TikTok", "YouTube", "Spotify", "Tautan") }
    var selectedPlatform by remember { mutableStateOf("Instagram") }
    var inputLabel by remember { mutableStateOf("") }
    var inputValue by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurfaceSolid,
        titleContentColor = uColors.inkPrimary,
        title = {
            Text(
                text = "Tautan Sosial & Web",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("profile_social_links_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    platforms.forEach { plat ->
                        val active = selectedPlatform == plat
                        Surface(
                            onClick = { selectedPlatform = plat },
                            shape = RoundedCornerShape(50),
                            color = if (active) uColors.primary else uColors.cardSurface,
                            border = BorderStroke(0.8.dp, if (active) uColors.primary else uColors.hairlineBorder)
                        ) {
                            Text(
                                text = plat,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) Color.White else uColors.inkSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = inputLabel,
                    onValueChange = { inputLabel = it },
                    label = { Text("Label (opsional, mis. @username)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = inputValue,
                    onValueChange = { inputValue = it },
                    label = {
                        Text(
                            when (selectedPlatform) {
                                "Instagram", "TikTok", "YouTube" -> "Username atau URL"
                                else -> "URL lengkap (mis. https://...)"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_social_link_input")
                )
                Button(
                    onClick = {
                        val normalized = ProfileSocialLinksStore.normalizeUrl(selectedPlatform, inputValue)
                        if (normalized.isNotBlank()) {
                            val displayLabel = inputLabel.trim().ifBlank {
                                val trimmed = inputValue.trim()
                                if (trimmed.startsWith("http", ignoreCase = true)) selectedPlatform else trimmed.removePrefix("@").ifBlank { selectedPlatform }
                            }
                            val newLink = ProfileSocialLink(
                                id = "${System.currentTimeMillis()}",
                                platform = selectedPlatform,
                                label = displayLabel,
                                url = normalized
                            )
                            onSaveLinks(links + newLink)
                            inputLabel = ""
                            inputValue = ""
                        }
                    },
                    enabled = inputValue.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = uColors.primary, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_social_link_add_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah Tautan")
                }

                if (links.isNotEmpty()) {
                    HorizontalDivider(color = uColors.hairlineBorder.copy(alpha = 0.5f))
                    links.forEach { link ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = uColors.cardSurface,
                            border = BorderStroke(0.6.dp, uColors.hairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${link.platform} • ${link.label}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = uColors.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = link.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = uColors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onSaveLinks(links.filterNot { it.id == link.id }) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Hapus tautan",
                                        tint = uColors.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Selesai", color = uColors.primary)
            }
        }
    )
}

@Composable
private fun OceanStatColumn(
    icon: ImageVector,
    value: String,
    label: String,
    palette: OceanPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
            color = palette.textPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = palette.textMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun CollectionCarouselCard(
    card: CollectionShelfTile,
    palette: OceanPalette
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(0.7.dp, palette.border),
        modifier = Modifier
            .width(126.dp)
            .height(152.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = card.onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (card.imagePath.isNotBlank()) {
                MoviePosterImage(
                    model = card.imagePath,
                    title = card.title,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(card.accentTop, card.accentBottom))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = card.fallbackIcon,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.50f),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x18071422),
                                Color(0x48071422),
                                Color(0xD6071422)
                            )
                        )
                    )
            )
            IconButton(
                onClick = card.onMore,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreHoriz,
                    contentDescription = "Opsi ${card.title}",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = card.title,
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${card.count} items",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White.copy(alpha = 0.82f)
                )
            }
        }
    }
}

@Composable
private fun MoviesPreviewShelfCard(
    movies: List<PersonalMovieEntity>,
    totalCount: Int,
    palette: OceanPalette,
    onOpenCatalog: () -> Unit,
    onOpenMovieDetail: (Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.glassSurface,
        border = BorderStroke(0.8.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("profile_movies_shelf_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Movies",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "• $totalCount items",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(
                        onClick = onOpenCatalog,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (totalCount > 3) "Lihat semua →" else "Kelola",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent
                        )
                    }
                }
            }

            if (movies.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surfaceElevated,
                    border = BorderStroke(0.6.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenCatalog)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Movie,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Rak film masih kosong",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Simpan poster, rating, dan catatan film favoritmu di sini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                        Icon(Icons.Filled.Add, contentDescription = null, tint = palette.accent)
                    }
                }
            } else {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(movies, key = { it.id }) { movie ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.surfaceElevated,
                            border = BorderStroke(0.6.dp, palette.border),
                            modifier = Modifier
                                .width(102.dp)
                                .aspectRatio(2f / 3f)
                                .clickable { onOpenMovieDetail(movie.id) }
                        ) {
                            MoviePosterImage(
                                model = movie.effectivePosterModel,
                                title = movie.title,
                                releaseYear = movie.releaseYear,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    item(key = "add_movie_tile") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.surfaceElevated.copy(alpha = 0.45f),
                            border = BorderStroke(0.6.dp, palette.border),
                            modifier = Modifier
                                .width(102.dp)
                                .aspectRatio(2f / 3f)
                                .clickable(onClick = onOpenCatalog)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Tambah film", tint = palette.accent)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Tambah",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotosPreviewShelfCard(
    photos: List<MediaItemEntity>,
    palette: OceanPalette,
    onOpenPhotosArchive: () -> Unit,
    onOpenPhotoDetail: (Long) -> Unit
) {
    val orderedPhotos = remember(photos) {
        photos.sortedByDescending { it.createdAt }
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.glassSurface,
        border = BorderStroke(0.8.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("profile_photos_shelf_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Arsip Foto",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "• ${photos.size} foto",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textMuted
                    )
                }
                TextButton(
                    onClick = onOpenPhotosArchive,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("profile_photos_shelf_manage_button")
                ) {
                    Text(
                        text = if (photos.size > 3) "Lihat semua →" else "Kelola",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                }
            }

            if (orderedPhotos.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surfaceElevated,
                    border = BorderStroke(0.6.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenPhotosArchive)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Rak foto masih kosong",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Simpan momen dan potret pilihanmu di arsip foto.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                        Icon(Icons.Filled.Add, contentDescription = null, tint = palette.accent)
                    }
                }
            } else {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(orderedPhotos, key = { it.id }) { photo ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.surfaceElevated,
                            border = BorderStroke(0.6.dp, palette.border),
                            modifier = Modifier
                                .width(110.dp)
                                .aspectRatio(4f / 5f)
                                .clickable { onOpenPhotoDetail(photo.id) }
                                .testTag("profile_photo_shelf_item_${photo.id}")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                LocalFileImage(
                                    path = photo.thumbnailPath.ifBlank { photo.filePath },
                                    contentDescription = photo.title.ifBlank { "Foto arsip" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (photo.title.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp)
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color(0xCC061320))
                                                )
                                            )
                                    )
                                    Text(
                                        text = photo.title,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(horizontal = 7.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                    item(key = "add_photo_tile") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.surfaceElevated.copy(alpha = 0.45f),
                            border = BorderStroke(0.6.dp, palette.border),
                            modifier = Modifier
                                .width(110.dp)
                                .aspectRatio(4f / 5f)
                                .clickable(onClick = onOpenPhotosArchive)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Tambah foto", tint = palette.accent)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Tambah",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTabSurface(
    icon: ImageVector,
    title: String,
    description: String,
    ctaLabel: String,
    palette: OceanPalette,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.glassSurface,
        border = BorderStroke(0.7.dp, palette.border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(30.dp))
            Text(title, fontFamily = PlayfairDisplayFamily, fontSize = 18.sp, color = palette.textPrimary)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onClick,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.activePillBg,
                    contentColor = palette.activePillText
                )
            ) {
                Text(ctaLabel)
            }
        }
    }
}

package com.example.ui.collections

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.collections.MovieDiaryStatsCalculator
import com.example.data.local.MovieDiaryEntryEntity
import com.example.data.local.MovieStatusFlags
import com.example.data.local.PersonalMovieEntity
import com.example.ui.theme.PlayfairDisplayFamily
import java.util.Locale

enum class MovieSortOption(val label: String) {
    RECENTLY_ADDED("Terbaru Ditambahkan"),
    RECENTLY_WATCHED("Terbaru Ditonton"),
    ALPHABETICAL("Judul A–Z"),
    HIGHEST_RATING("Rating Tertinggi"),
    RELEASE_YEAR("Tahun Rilis")
}

@Composable
fun MoviesCatalogScreen(
    movies: List<PersonalMovieEntity>,
    diaryEntries: List<MovieDiaryEntryEntity>,
    onOpenMovieDetail: (Long) -> Unit,
    onAddMovie: () -> Unit,
    onOpenDiary: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = rememberOceanPalette()

    var statusFilter by rememberSaveable { mutableStateOf(MovieStatusFlags.ALL) }
    var selectedGenre by rememberSaveable { mutableStateOf("") }
    var sortOption by rememberSaveable { mutableStateOf(MovieSortOption.RECENTLY_ADDED) }
    var showSortMenu by remember { mutableStateOf(false) }
    var localSearchQuery by rememberSaveable { mutableStateOf("") }

    val stats = remember(movies, diaryEntries) {
        MovieDiaryStatsCalculator.compute(movies, diaryEntries)
    }

    val availableGenres = remember(movies) {
        movies.flatMap { it.genres }
            .distinct()
            .sorted()
    }

    val filteredMovies = remember(movies, statusFilter, selectedGenre, sortOption, localSearchQuery) {
        val q = localSearchQuery.trim().lowercase(Locale.ROOT)
        val filtered = movies.filter { movie ->
            val matchesStatus = when (statusFilter) {
                MovieStatusFlags.WATCHED -> movie.isWatched
                MovieStatusFlags.WATCHLIST -> movie.isWatchlist
                MovieStatusFlags.FAVORITES -> movie.isFavorite
                else -> true
            }
            val matchesGenre = selectedGenre.isBlank() || movie.genres.any { it.equals(selectedGenre, ignoreCase = true) }
            val matchesQuery = q.isEmpty() ||
                movie.title.lowercase(Locale.ROOT).contains(q) ||
                movie.originalTitle.lowercase(Locale.ROOT).contains(q) ||
                movie.directorOrCreator.lowercase(Locale.ROOT).contains(q)
            matchesStatus && matchesGenre && matchesQuery
        }
        when (sortOption) {
            MovieSortOption.RECENTLY_ADDED -> filtered.sortedByDescending { it.addedAt }
            MovieSortOption.RECENTLY_WATCHED -> filtered.sortedByDescending {
                if (it.watchedDateMillis > 0L) it.watchedDateMillis else it.updatedAt
            }
            MovieSortOption.ALPHABETICAL -> filtered.sortedBy { it.title.lowercase(Locale.ROOT) }
            MovieSortOption.HIGHEST_RATING -> filtered.sortedWith(
                compareByDescending<PersonalMovieEntity> { it.personalRating }
                    .thenByDescending { it.updatedAt }
            )
            MovieSortOption.RELEASE_YEAR -> filtered.sortedWith(
                compareByDescending<PersonalMovieEntity> { it.releaseYear }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
        }
    }

    OceanBlueBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("movies_catalog_screen")
        ) {
            // Top bar — clean editorial header with Diary & primary Add button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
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
                        text = "Film & Sinema",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 23.sp,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (movies.isEmpty()) "Arsip tontonan pribadimu"
                        else "${movies.size} film • ${stats.totalWatched} ditonton",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
                IconButton(
                    onClick = onOpenDiary,
                    modifier = Modifier.testTag("movies_open_diary_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = "Movie Diary",
                        tint = palette.textPrimary
                    )
                }
                IconButton(
                    onClick = onAddMovie,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("movies_add_manual_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.activePillBg,
                        border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.6f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Catat film baru",
                                tint = palette.activePillText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Atmospheric Summary Strip + Diary Shortcut
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.glassSurface,
                        border = BorderStroke(0.8.dp, palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenDiary)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MovieMiniStat("Ditonton", stats.totalWatched.toString(), palette)
                            Box(Modifier.width(0.8.dp).height(26.dp).background(palette.border))
                            MovieMiniStat("Watchlist", stats.watchlistCount.toString(), palette)
                            Box(Modifier.width(0.8.dp).height(26.dp).background(palette.border))
                            MovieMiniStat("Favorit", stats.favoritesCount.toString(), palette)
                            Box(Modifier.width(0.8.dp).height(26.dp).background(palette.border))
                            MovieMiniStat(
                                "Rata-rata",
                                stats.averagePersonalRating?.let { String.format(Locale.US, "%.1f★", it) } ?: "—",
                                palette
                            )
                        }
                    }
                }

                // Inline local filter search + sort (shown once user has movies)
                if (movies.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = localSearchQuery,
                                onValueChange = { localSearchQuery = it },
                                placeholder = { Text("Cari judul atau sutradara...", color = palette.textMuted, fontSize = 13.sp) },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary,
                                    focusedContainerColor = palette.surface.copy(alpha = 0.75f),
                                    unfocusedContainerColor = palette.surface.copy(alpha = 0.55f),
                                    focusedBorderColor = palette.accent,
                                    unfocusedBorderColor = palette.border
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = palette.surface.copy(alpha = 0.75f),
                                    border = BorderStroke(0.8.dp, palette.border),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { showSortMenu = true }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                                            contentDescription = "Urutkan film",
                                            tint = palette.textPrimary
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                    containerColor = palette.surfaceElevated
                                ) {
                                    MovieSortOption.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = option.label,
                                                    color = if (sortOption == option) palette.accent else palette.textPrimary,
                                                    fontWeight = if (sortOption == option) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                            },
                                            leadingIcon = {
                                                if (sortOption == option) {
                                                    Icon(Icons.Filled.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                                                }
                                            },
                                            onClick = {
                                                sortOption = option
                                                showSortMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Filter tabs: All / Watched / Watchlist / Favorites
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val tabs = listOf(
                        MovieStatusFlags.ALL to "Semua",
                        MovieStatusFlags.WATCHED to "Ditonton",
                        MovieStatusFlags.WATCHLIST to "Watchlist",
                        MovieStatusFlags.FAVORITES to "Favorit"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tabs.forEach { (key, label) ->
                            val selected = statusFilter == key
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) palette.activePillBg else palette.glassSurface,
                                border = BorderStroke(
                                    width = if (selected) 1.dp else 0.7.dp,
                                    color = if (selected) palette.accent.copy(alpha = 0.7f) else palette.border
                                ),
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { statusFilter = key }
                                    .testTag("movie_filter_${key.lowercase(Locale.ROOT)}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) palette.activePillText else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Dynamic genre filter chips (real genres from user's movies)
                if (availableGenres.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedGenre.isBlank(),
                                    onClick = { selectedGenre = "" },
                                    label = { Text("Semua Genre", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent.copy(alpha = 0.22f),
                                        selectedLabelColor = palette.textPrimary,
                                        labelColor = palette.textMuted
                                    )
                                )
                            }
                            items(availableGenres, key = { it }) { genre ->
                                FilterChip(
                                    selected = selectedGenre.equals(genre, ignoreCase = true),
                                    onClick = {
                                        selectedGenre = if (selectedGenre.equals(genre, ignoreCase = true)) "" else genre
                                    },
                                    label = { Text(genre, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent.copy(alpha = 0.22f),
                                        selectedLabelColor = palette.textPrimary,
                                        labelColor = palette.textMuted
                                    )
                                )
                            }
                        }
                    }
                }

                // Active filter transparency banner when filters hide some movies
                val hasActiveFilter = statusFilter != MovieStatusFlags.ALL || selectedGenre.isNotBlank() || localSearchQuery.isNotBlank()
                if (hasActiveFilter && filteredMovies.size != movies.size) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.accent.copy(alpha = 0.14f),
                            border = BorderStroke(0.6.dp, palette.accent.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Menampilkan ${filteredMovies.size} dari ${movies.size} film",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary
                                )
                                TextButton(
                                    onClick = {
                                        statusFilter = MovieStatusFlags.ALL
                                        selectedGenre = ""
                                        localSearchQuery = ""
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Reset", color = palette.accent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                // Content Grid or Dreamy Ocean Blue Empty State
                if (filteredMovies.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = Color.Transparent,
                            border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            if (palette.isDark) {
                                                listOf(
                                                    OceanBlueColors.DeepSea.copy(alpha = 0.72f),
                                                    Color(0xFF0A1D30).copy(alpha = 0.85f)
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
                                    // Miniature triptych poster silhouette artwork
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(44.dp)
                                                .height(62.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.accent.copy(alpha = 0.16f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(56.dp)
                                                .height(82.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(palette.accent.copy(alpha = 0.24f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Movie,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(44.dp)
                                                .height(62.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.accent.copy(alpha = 0.16f))
                                        )
                                    }

                                    Text(
                                        text = if (movies.isEmpty()) "Rak Filmmu Menunggu Cerita" else "Tidak ada film yang cocok",
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 20.sp,
                                        color = palette.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = if (movies.isEmpty()) {
                                            "Simpan poster pilihan, beri bintang, dan tulis kesan setelah kredit berakhir dalam suasana yang tenang."
                                        } else {
                                            "Coba ubah filter status, genre, atau kata kunci pencarian."
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontStyle = FontStyle.Normal,
                                            lineHeight = 19.sp
                                        ),
                                        color = palette.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    if (movies.isEmpty()) {
                                        Spacer(Modifier.height(4.dp))
                                        Button(
                                            onClick = onAddMovie,
                                            shape = RoundedCornerShape(50),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.activePillBg,
                                                contentColor = palette.activePillText
                                            ),
                                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("empty_add_manual_movie_button")
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Catat Film Pertamamu", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredMovies, key = { it.id }) { movie ->
                        MoviePosterGridTile(
                            movie = movie,
                            palette = palette,
                            onClick = { onOpenMovieDetail(movie.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MovieMiniStat(
    label: String,
    value: String,
    palette: OceanPalette
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = palette.textMuted
        )
    }
}

@Composable
private fun MoviePosterGridTile(
    movie: PersonalMovieEntity,
    palette: OceanPalette,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("movie_poster_tile_${movie.id}"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(0.6.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                MoviePosterImage(
                    model = movie.effectivePosterModel,
                    title = movie.title,
                    releaseYear = movie.releaseYear,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xD8061320))
                            )
                        )
                )
                // Micro status indicators
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (movie.isFavorite) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color(0xB80A1927)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Favorite,
                                contentDescription = "Favorit",
                                tint = palette.starColor,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                    if (movie.isWatched) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color(0xB80A1927)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Ditonton",
                                tint = if (palette.isDark) OceanBlueColors.SkyBlue else Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                if (movie.personalRating > 0f) {
                    MovieRatingStarsRow(
                        rating = movie.personalRating,
                        starSize = 10.dp,
                        tint = palette.starColor,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 6.dp, vertical = 5.dp)
                    )
                }
            }
        }
        Text(
            text = movie.title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

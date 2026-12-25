package com.example.ui.collections

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CollectionEntity
import com.example.data.local.MovieDiaryEntryEntity
import com.example.data.local.PersonalMovieEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.formatFullDate
import com.example.ui.components.formatShortDate
import com.example.ui.theme.PlayfairDisplayFamily
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MovieDetailScreen(
    movie: PersonalMovieEntity?,
    diaryEntries: List<MovieDiaryEntryEntity>,
    collections: List<CollectionEntity>,
    onUpdateMovie: (PersonalMovieEntity) -> Unit,
    onLogDiary: (movieId: Long, watchedDateMillis: Long, rating: Float, note: String, isRewatch: Boolean) -> Unit,
    onDeleteDiaryEntry: (Long) -> Unit,
    onAddToCollection: (collectionId: Long, movie: PersonalMovieEntity) -> Unit,
    onEditMovie: (Long) -> Unit,
    onDeleteMovie: (PersonalMovieEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = rememberOceanPalette()

    if (movie == null) {
        OceanBlueBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Film tidak ditemukan", fontFamily = PlayfairDisplayFamily, fontSize = 20.sp, color = palette.textPrimary)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack) { Text("Kembali") }
            }
        }
        return
    }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCollectionPicker by remember { mutableStateOf(false) }
    var showDiaryLogDialog by remember { mutableStateOf(false) }

    val movieDiary = remember(diaryEntries, movie.id) {
        diaryEntries.filter { it.movieId == movie.id }.sortedByDescending { it.watchedDateMillis }
    }

    if (showDeleteDialog) {
        ConfirmDeleteDialog(
            title = "Hapus Film?",
            message = "“${movie.title}” beserta catatan diary terkait akan dihapus dari koleksimu.",
            onConfirm = {
                showDeleteDialog = false
                onDeleteMovie(movie)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showCollectionPicker) {
        AlertDialog(
            onDismissRequest = { showCollectionPicker = false },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            title = { Text("Simpan ke Koleksi") },
            text = {
                if (collections.isEmpty()) {
                    Text(
                        "Belum ada koleksi kustom. Buat koleksi dulu dari halaman Koleksi.",
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        collections.forEach { col ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.surface,
                                border = BorderStroke(0.6.dp, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddToCollection(col.id, movie)
                                        showCollectionPicker = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(col.title, color = palette.textPrimary, style = MaterialTheme.typography.bodyMedium)
                                    Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCollectionPicker = false }) {
                    Text("Tutup", color = palette.accent)
                }
            }
        )
    }

    if (showDiaryLogDialog) {
        var note by remember { mutableStateOf("") }
        var logRating by remember { mutableFloatStateOf(movie.personalRating) }
        var isRewatch by remember { mutableStateOf(movieDiary.isNotEmpty()) }
        var logDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var pickLogDate by remember { mutableStateOf(false) }
        if (pickLogDate) {
            val dpState = rememberDatePickerState(initialSelectedDateMillis = logDate)
            DatePickerDialog(
                onDismissRequest = { pickLogDate = false },
                confirmButton = {
                    TextButton(onClick = {
                        dpState.selectedDateMillis?.let { logDate = it }
                        pickLogDate = false
                    }) { Text("Pilih", color = palette.accent) }
                },
                dismissButton = {
                    TextButton(onClick = { pickLogDate = false }) { Text("Batal") }
                }
            ) { DatePicker(state = dpState) }
        }
        AlertDialog(
            onDismissRequest = { showDiaryLogDialog = false },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            title = { Text("Catat ke Movie Diary", fontFamily = PlayfairDisplayFamily) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { pickLogDate = true }) {
                        Text("Tanggal Tonton: ${formatFullDate(logDate)}", color = palette.accent)
                    }
                    InteractiveHalfStarRating(rating = logRating, onRatingChange = { logRating = it })
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Catatan Tontonan") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isRewatch, onCheckedChange = { isRewatch = it })
                        Text("Tonton ulang (rewatch)", color = palette.textPrimary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLogDiary(movie.id, logDate, logRating, note, isRewatch)
                        showDiaryLogDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.activePillBg,
                        contentColor = palette.activePillText
                    )
                ) { Text("Catat") }
            },
            dismissButton = {
                TextButton(onClick = { showDiaryLogDialog = false }) { Text("Batal", color = palette.textSecondary) }
            }
        )
    }

    OceanBlueBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .testTag("movie_detail_screen")
        ) {
            // Cinematic backdrop + overlapping poster
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
            ) {
                MoviePosterImage(
                    model = movie.effectiveBackdropModel,
                    title = movie.title,
                    releaseYear = movie.releaseYear,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x9906121F),
                                    Color(0x3306121F),
                                    palette.bgTop
                                )
                            )
                        )
                )
                // Top bar overlay
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0x6606121F))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = Color.White
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { onEditMovie(movie.id) },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x6606121F))
                                .testTag("movie_edit_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Sunting film", tint = Color.White)
                        }
                        IconButton(
                            onClick = { showCollectionPicker = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x6606121F))
                        ) {
                            Icon(Icons.Outlined.LibraryAdd, contentDescription = "Tambah ke koleksi", tint = Color.White)
                        }
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0x6606121F))
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus film", tint = Color(0xFFFFB4AB))
                        }
                    }
                }

                // Poster + main headline overlapping bottom of backdrop
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surfaceElevated,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .width(96.dp)
                            .aspectRatio(2f / 3f)
                    ) {
                        MoviePosterImage(
                            model = movie.effectivePosterModel,
                            title = movie.title,
                            releaseYear = movie.releaseYear,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = movie.title,
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            lineHeight = 26.sp,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (movie.originalTitle.isNotBlank() && movie.originalTitle != movie.title) {
                            Text(
                                text = movie.originalTitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val meta = buildList {
                            if (movie.releaseYear > 0) add(movie.releaseYear.toString())
                            if (movie.runtimeMinutes > 0) add("${movie.runtimeMinutes} mnt")
                            if (movie.directorOrCreator.isNotBlank()) add(movie.directorOrCreator)
                        }.joinToString(" • ")
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Genre & language chips (personal metadata only)
                if (movie.genres.isNotEmpty() || movie.displayLanguageLabel.isNotBlank()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (movie.displayLanguageLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.glassSurface,
                                border = BorderStroke(0.6.dp, palette.border)
                            ) {
                                Text(
                                    text = movie.displayLanguageLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        movie.genres.forEach { genre ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.glassSurface,
                                border = BorderStroke(0.6.dp, palette.border)
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Multi-status toggles (Watched + Favorite + Watchlist safely supported!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MovieStatusToggleButton(
                        label = "Ditonton",
                        active = movie.isWatched,
                        icon = if (movie.isWatched) Icons.Filled.Check else Icons.Outlined.Visibility,
                        palette = palette,
                        modifier = Modifier.weight(1f).testTag("movie_toggle_watched"),
                        onClick = {
                            val next = !movie.isWatched
                            val date = if (next && movie.watchedDateMillis <= 0L) System.currentTimeMillis() else movie.watchedDateMillis
                            onUpdateMovie(movie.copy(isWatched = next, watchedDateMillis = date))
                        }
                    )
                    MovieStatusToggleButton(
                        label = "Watchlist",
                        active = movie.isWatchlist,
                        icon = if (movie.isWatchlist) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        palette = palette,
                        modifier = Modifier.weight(1f).testTag("movie_toggle_watchlist"),
                        onClick = {
                            onUpdateMovie(movie.copy(isWatchlist = !movie.isWatchlist))
                        }
                    )
                    MovieStatusToggleButton(
                        label = "Favorit",
                        active = movie.isFavorite,
                        icon = if (movie.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        palette = palette,
                        modifier = Modifier.weight(1f).testTag("movie_toggle_favorite"),
                        onClick = {
                            onUpdateMovie(movie.copy(isFavorite = !movie.isFavorite))
                        }
                    )
                }

                // Synopsis
                if (movie.overview.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Sinopsis",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = movie.overview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            lineHeight = 22.sp
                        )
                    }
                }

                HorizontalDivider(color = palette.border.copy(alpha = 0.65f), thickness = 0.7.dp)

                // Read-Only Personal Reflection & Rating Section (tight spacing, edits via top Pen button only)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "CATATAN PRIBADI",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.4.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.accent
                        )
                        val metaLine = buildList {
                            if (movie.watchedDateMillis > 0L) add(formatFullDate(movie.watchedDateMillis))
                            if (movieDiary.size > 1) add("${movieDiary.size}× ditonton")
                        }.joinToString(" • ")
                        if (metaLine.isNotEmpty()) {
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                    }

                    // Compact read-only star rating row (no inline edit pills or whitespace)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("movie_readonly_rating_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MovieRatingStarsRow(
                            rating = movie.personalRating,
                            starSize = 18.dp,
                            tint = palette.starColor
                        )
                        Text(
                            text = if (movie.personalRating > 0f) {
                                String.format(Locale.US, "%.1f / 5", movie.personalRating)
                            } else {
                                "Belum dinilai"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (movie.personalRating > 0f) palette.textPrimary else palette.textMuted
                        )
                    }

                    val hasContent = movie.shortQuote.isNotBlank() || movie.personalReview.isNotBlank()
                    if (movie.shortQuote.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .heightIn(min = 32.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(palette.accent.copy(alpha = 0.85f))
                            )
                            Text(
                                text = "“${movie.shortQuote.trim()}”",
                                fontFamily = PlayfairDisplayFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 17.sp,
                                lineHeight = 24.sp,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (movie.personalReview.isNotBlank()) {
                        Text(
                            text = movie.personalReview,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.5.sp,
                                lineHeight = 25.sp,
                                letterSpacing = 0.1.sp
                            ),
                            color = palette.textPrimary.copy(alpha = 0.90f),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (!hasContent) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.glassSurface.copy(alpha = 0.55f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Belum ada catatan setelah layar meredup",
                                fontFamily = PlayfairDisplayFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 15.5.sp,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Ketuk tombol pena di kanan atas untuk menyunting rating dan catatan pribadimu.",
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = palette.textMuted
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showDiaryLogDialog = true },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("movie_log_diary_button")
                        ) {
                            Icon(Icons.Outlined.HistoryEdu, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Catat Diary", color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Vertical Editorial Diary Timeline for this movie
                if (movieDiary.isNotEmpty()) {
                    HorizontalDivider(color = palette.border.copy(alpha = 0.55f), thickness = 0.7.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "JEJAK TONTONAN (${movieDiary.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.4.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.accent
                        )
                        Spacer(Modifier.height(4.dp))
                        movieDiary.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                    )
                                    if (idx < movieDiary.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .width(1.2.dp)
                                                .height(54.dp)
                                                .background(palette.border.copy(alpha = 0.8f))
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = formatFullDate(entry.watchedDateMillis),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.textPrimary
                                            )
                                            if (entry.isRewatch) {
                                                Text(
                                                    text = "Tonton ulang",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.accent
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeleteDiaryEntry(entry.id) }) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = "Hapus entri diary",
                                                tint = palette.textMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (entry.rating > 0f) {
                                        MovieRatingStarsRow(rating = entry.rating, starSize = 12.dp, tint = palette.starColor)
                                    }
                                    if (entry.note.isNotBlank()) {
                                        Text(
                                            text = entry.note,
                                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun MovieStatusToggleButton(
    label: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    palette: OceanPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (active) palette.activePillBg else palette.glassSurface,
        border = BorderStroke(
            width = if (active) 1.dp else 0.7.dp,
            color = if (active) palette.accent else palette.border
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) palette.activePillText else palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) palette.activePillText else palette.textSecondary,
                maxLines = 1
            )
        }
    }
}

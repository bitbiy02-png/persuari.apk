package com.example.ui.collections

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.PersonalMovieEntity
import com.example.ui.components.formatFullDate
import com.example.ui.components.rememberSafeImagePicker
import com.example.ui.theme.PlayfairDisplayFamily
import java.util.Locale

private val CURATED_MOVIE_GENRES = listOf(
    "Drama", "Romance", "Sci-Fi", "Animation", "Fantasy",
    "Slice of Life", "Mystery", "Thriller", "Comedy",
    "Documentary", "Adventure", "Horror", "History", "Music", "Action"
)

private fun ratingMoodLabel(rating: Float): String = when {
    rating <= 0f -> "Ketuk bintang untuk memberi nilai"
    rating <= 1.0f -> "Kurang cocok di hati"
    rating <= 2.0f -> "Cukup, ada beberapa momen"
    rating <= 3.0f -> "Menyenangkan untuk ditonton"
    rating <= 4.0f -> "Sangat berkesan"
    rating <= 4.5f -> "Hampir sempurna"
    else -> "Karya favorit sepanjang masa"
}

/**
 * Full-screen Ocean Blue editorial film studio for adding and editing movies manually.
 * Designed as a personal cinema scrapbook instead of a generic form dialog.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManualMovieStudioScreen(
    existingMovie: PersonalMovieEntity? = null,
    onSave: (
        id: Long,
        title: String,
        originalTitle: String,
        originalLanguage: String,
        year: Int,
        runtime: Int,
        genresCsv: String,
        overview: String,
        director: String,
        posterUri: Uri?,
        removeExistingPoster: Boolean,
        isWatched: Boolean,
        isWatchlist: Boolean,
        isFavorite: Boolean,
        rating: Float,
        review: String,
        shortQuote: String,
        watchedDateMillis: Long
    ) -> Unit,
    onBack: () -> Unit,
    onOpenBrowser: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = rememberOceanPalette()

    val isEditing = existingMovie != null

    var title by rememberSaveable(existingMovie?.id) { mutableStateOf(existingMovie?.title.orEmpty()) }
    var originalTitle by rememberSaveable(existingMovie?.id) { mutableStateOf(existingMovie?.originalTitle.orEmpty()) }
    var originalLanguage by rememberSaveable(existingMovie?.id) { mutableStateOf(existingMovie?.originalLanguage.orEmpty()) }
    var yearText by rememberSaveable(existingMovie?.id) {
        mutableStateOf(existingMovie?.releaseYear?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var runtimeText by rememberSaveable(existingMovie?.id) {
        mutableStateOf(existingMovie?.runtimeMinutes?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var director by rememberSaveable(existingMovie?.id) { mutableStateOf(existingMovie?.directorOrCreator.orEmpty()) }
    var selectedGenres by remember(existingMovie?.id) {
        mutableStateOf(existingMovie?.genres?.toSet().orEmpty())
    }
    var customGenreInput by remember { mutableStateOf("") }
    var showCustomGenreField by remember { mutableStateOf(false) }

    var overview by rememberSaveable(existingMovie?.id) { mutableStateOf(existingMovie?.overview.orEmpty()) }
    var showSynopsisField by remember(existingMovie?.id) { mutableStateOf(!existingMovie?.overview.isNullOrBlank()) }

    var isWatched by rememberSaveable(existingMovie?.id) { mutableStateOf(existingMovie?.isWatched ?: true) }
    var isWatchlist by rememberSaveable(existingMovie?.id) { mutableStateOf(existingMovie?.isWatchlist ?: false) }
    var isFavorite by rememberSaveable(existingMovie?.id) { mutableStateOf(existingMovie?.isFavorite ?: false) }
    var rating by rememberSaveable(existingMovie?.id) { mutableFloatStateOf(existingMovie?.personalRating ?: 0f) }
    var review by rememberSaveable(existingMovie?.id) { mutableStateOf(existingMovie?.personalReview.orEmpty()) }
    var quote by rememberSaveable(existingMovie?.id) { mutableStateOf(existingMovie?.shortQuote.orEmpty()) }

    var watchedDateMillis by rememberSaveable(existingMovie?.id) {
        mutableLongStateOf(
            existingMovie?.watchedDateMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    var pickedPosterUri by rememberSaveable(existingMovie?.id) { mutableStateOf<Uri?>(null) }
    var removeExistingPoster by rememberSaveable(existingMovie?.id) { mutableStateOf(false) }

    val existingPosterModel = remember(existingMovie?.localPosterPath, existingMovie?.posterUrlCache, removeExistingPoster) {
        if (removeExistingPoster) "" else existingMovie?.effectivePosterModel.orEmpty()
    }

    val posterPicker = rememberSafeImagePicker(
        onImagePicked = {
            pickedPosterUri = it
            removeExistingPoster = false
        },
        onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_LONG).show() }
    )

    val allAvailableGenres = remember(selectedGenres) {
        (CURATED_MOVIE_GENRES + selectedGenres).distinct()
    }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = watchedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = palette.surfaceElevated),
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { watchedDateMillis = it }
                    showDatePicker = false
                }) { Text("Pilih", color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal", color = palette.textSecondary)
                }
            }
        ) { DatePicker(state = dpState) }
    }

    OceanBlueBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
                .testTag("manual_movie_studio_screen")
        ) {
            // Minimal floating editorial top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("movie_studio_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = palette.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEditing) "Sunting Film" else "Catat Film Baru",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Arsip sinema pribadimu",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onSave(
                                existingMovie?.id ?: 0L,
                                title.trim(),
                                originalTitle.trim(),
                                originalLanguage.trim().uppercase(Locale.ROOT),
                                yearText.toIntOrNull() ?: 0,
                                runtimeText.toIntOrNull() ?: 0,
                                selectedGenres.joinToString(", "),
                                overview.trim(),
                                director.trim(),
                                pickedPosterUri,
                                removeExistingPoster,
                                isWatched,
                                isWatchlist,
                                isFavorite,
                                rating,
                                review.trim(),
                                quote.trim(),
                                if (isWatched) watchedDateMillis else 0L
                            )
                        }
                    },
                    enabled = title.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.activePillBg,
                        contentColor = palette.activePillText,
                        disabledContainerColor = palette.surfaceElevated.copy(alpha = 0.5f),
                        disabledContentColor = palette.textMuted
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("manual_movie_save_button")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan", fontWeight = FontWeight.SemiBold)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Hero Live Poster & Title Stage
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    border = BorderStroke(0.8.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = if (palette.isDark) {
                                        listOf(
                                            OceanBlueColors.DeepSea.copy(alpha = 0.92f),
                                            Color(0xFF0E2942),
                                            Color(0xFF0A1D30)
                                        )
                                    } else {
                                        listOf(
                                            palette.surfaceElevated,
                                            palette.surface,
                                            palette.bgBottom.copy(alpha = 0.92f)
                                        )
                                    }
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Interactive 2:3 Poster Frame
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(114.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (palette.isDark) Color(0xFF0A1927) else palette.accentSoft)
                                        .clickable { posterPicker.launchGallery() }
                                        .testTag("movie_studio_poster_picker")
                                ) {
                                    when {
                                        pickedPosterUri != null -> {
                                            AsyncImage(
                                                model = pickedPosterUri,
                                                contentDescription = "Poster film terpilih",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        existingPosterModel.isNotBlank() -> {
                                            MoviePosterImage(
                                                model = existingPosterModel,
                                                title = title.ifBlank { "Film" },
                                                releaseYear = yearText.toIntOrNull() ?: 0,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        else -> {
                                            // Atmospheric placeholder canvas inviting user to tap
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            if (palette.isDark) {
                                                                listOf(
                                                                    OceanBlueColors.OceanBlue.copy(alpha = 0.35f),
                                                                    OceanBlueColors.DeepSea.copy(alpha = 0.85f)
                                                                )
                                                            } else {
                                                                listOf(
                                                                    palette.accentSoft,
                                                                    palette.surfaceElevated
                                                                )
                                                            }
                                                        )
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Canvas(modifier = Modifier.fillMaxSize()) {
                                                    drawCircle(
                                                        color = palette.accent.copy(alpha = 0.16f),
                                                        radius = size.minDimension * 0.42f,
                                                        center = Offset(size.width * 0.82f, size.height * 0.22f)
                                                    )
                                                }
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier.padding(10.dp)
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = palette.accent.copy(alpha = 0.20f),
                                                        modifier = Modifier.size(38.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                                                contentDescription = "Pilih poster dari galeri",
                                                                tint = palette.accent,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = "Tambah\nPoster",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            lineHeight = 13.sp,
                                                            fontWeight = FontWeight.Medium
                                                        ),
                                                        color = palette.textPrimary,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Micro edit pill when poster exists
                                    if (pickedPosterUri != null || existingPosterModel.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = Color(0xB8071422),
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Outlined.PhotoCamera,
                                                    contentDescription = null,
                                                    tint = OceanBlueColors.IceBlue,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    "Ganti",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                                    color = OceanBlueColors.IceBlue
                                                )
                                            }
                                        }
                                    }
                                }

                                if (pickedPosterUri != null || existingPosterModel.isNotBlank()) {
                                    Text(
                                        text = "Hapus poster",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = palette.accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                pickedPosterUri = null
                                                removeExistingPoster = true
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            // Borderless Editorial Title, Original Title & Director
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "JUDUL FILM",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            letterSpacing = 1.4.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = palette.accent
                                    )
                                    com.example.ui.components.PinterestIconButton(
                                        testTag = "movie_pinterest_shortcut",
                                        onClick = {
                                            com.example.ui.components.openPinterestApp(
                                                context = context,
                                                query = title,
                                                suffix = "movie poster"
                                            )
                                        }
                                    )
                                }
                                BasicTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    textStyle = TextStyle(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 23.sp,
                                        lineHeight = 27.sp,
                                        color = palette.textPrimary
                                    ),
                                    cursorBrush = SolidColor(palette.accent),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Next
                                    ),
                                    decorationBox = { inner ->
                                        if (title.isEmpty()) {
                                            Text(
                                                text = "Tulis judul...",
                                                fontFamily = PlayfairDisplayFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 23.sp,
                                                color = palette.textMuted.copy(alpha = 0.65f)
                                            )
                                        }
                                        inner()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_movie_title_input")
                                )

                                HorizontalDivider(
                                    color = palette.border.copy(alpha = 0.65f),
                                    thickness = 0.8.dp
                                )

                                BasicTextField(
                                    value = originalTitle,
                                    onValueChange = { originalTitle = it },
                                    textStyle = TextStyle(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = 14.sp,
                                        color = palette.textSecondary
                                    ),
                                    cursorBrush = SolidColor(palette.accent),
                                    singleLine = true,
                                    decorationBox = { inner ->
                                        if (originalTitle.isEmpty()) {
                                            Text(
                                                text = "Judul asli (opsional)",
                                                fontFamily = PlayfairDisplayFamily,
                                                fontStyle = FontStyle.Italic,
                                                fontSize = 13.5.sp,
                                                color = palette.textMuted.copy(alpha = 0.72f)
                                            )
                                        }
                                        inner()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.MovieCreation,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    BasicTextField(
                                        value = director,
                                        onValueChange = { director = it },
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            color = palette.textPrimary,
                                            fontSize = 13.sp
                                        ),
                                        cursorBrush = SolidColor(palette.accent),
                                        singleLine = true,
                                        decorationBox = { inner ->
                                            if (director.isEmpty()) {
                                                Text(
                                                    text = "Sutradara",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textMuted.copy(alpha = 0.72f)
                                                )
                                            }
                                            inner()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Live miniature rating/status badge preview
                                if (rating > 0f || isFavorite || isWatched) {
                                    Spacer(Modifier.height(2.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (rating > 0f) {
                                            MovieRatingStarsRow(
                                                rating = rating,
                                                starSize = 12.dp,
                                                tint = palette.starColor
                                            )
                                        }
                                        if (isFavorite) {
                                            Icon(
                                                Icons.Filled.Favorite,
                                                contentDescription = null,
                                                tint = palette.starColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Status Pills + Optional Watch Date
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioSectionHeading("Status Koleksi")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioStatusPill(
                            label = "Ditonton",
                            active = isWatched,
                            icon = if (isWatched) Icons.Filled.Check else Icons.Outlined.Visibility,
                            activeAccent = palette.accent,
                            palette = palette,
                            modifier = Modifier.weight(1f).testTag("movie_studio_status_watched"),
                            onClick = { isWatched = !isWatched }
                        )
                        StudioStatusPill(
                            label = "Watchlist",
                            active = isWatchlist,
                            icon = if (isWatchlist) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            activeAccent = palette.accent,
                            palette = palette,
                            modifier = Modifier.weight(1f).testTag("movie_studio_status_watchlist"),
                            onClick = { isWatchlist = !isWatchlist }
                        )
                        StudioStatusPill(
                            label = "Favorit",
                            active = isFavorite,
                            icon = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            activeAccent = palette.starColor,
                            palette = palette,
                            modifier = Modifier.weight(1f).testTag("movie_studio_status_favorite"),
                            onClick = { isFavorite = !isFavorite }
                        )
                    }

                    AnimatedVisibility(visible = isWatched) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.glassSurface,
                            border = BorderStroke(0.7.dp, palette.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showDatePicker = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Event,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Tanggal Tonton",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Text(
                                    text = formatFullDate(watchedDateMillis),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }

                // 3. Tactile Rating Card with Poetic Feedback
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.glassSurface,
                    border = BorderStroke(0.8.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kesan & Rating",
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp,
                                color = palette.textPrimary
                            )
                            Text(
                                text = ratingMoodLabel(rating),
                                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                color = if (rating > 0f) palette.starColor else palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        InteractiveHalfStarRating(
                            rating = rating,
                            onRatingChange = { rating = it }
                        )
                    }
                }

                // 4. Compact Airy Metadata Pills (Tahun, Durasi, Bahasa)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioSectionHeading("Detail Singkat")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CompactStudioField(
                            label = "Tahun",
                            value = yearText,
                            placeholder = "2024",
                            keyboardType = KeyboardType.Number,
                            onValueChange = { if (it.length <= 4) yearText = it.filter(Char::isDigit) },
                            palette = palette,
                            modifier = Modifier.weight(1f)
                        )
                        CompactStudioField(
                            label = "Durasi",
                            value = runtimeText,
                            placeholder = "120 mnt",
                            keyboardType = KeyboardType.Number,
                            onValueChange = { if (it.length <= 4) runtimeText = it.filter(Char::isDigit) },
                            palette = palette,
                            modifier = Modifier.weight(1f)
                        )
                        CompactStudioField(
                            label = "Bahasa",
                            value = originalLanguage,
                            placeholder = "ID / JA",
                            keyboardType = KeyboardType.Text,
                            onValueChange = { if (it.length <= 3) originalLanguage = it.uppercase(Locale.ROOT) },
                            palette = palette,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }

                // 5. Visual Genre Chip Picker (zero CSV typing!)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StudioSectionHeading("Suasana & Genre")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allAvailableGenres.forEach { genre ->
                            val selected = selectedGenres.contains(genre)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) palette.activePillBg else palette.glassSurface,
                                border = BorderStroke(
                                    width = if (selected) 1.dp else 0.7.dp,
                                    color = if (selected) palette.accent.copy(alpha = 0.75f) else palette.border
                                ),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        selectedGenres = if (selected) selectedGenres - genre else selectedGenres + genre
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = genre,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (selected) palette.activePillText else palette.textSecondary
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.accentSoft,
                            border = BorderStroke(0.7.dp, palette.accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { showCustomGenreField = !showCustomGenreField }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    if (showCustomGenreField) Icons.Filled.Close else Icons.Filled.Add,
                                    contentDescription = "Tambah genre lain",
                                    tint = palette.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Genre lain",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accent
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showCustomGenreField) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.surface.copy(alpha = 0.72f),
                                border = BorderStroke(0.7.dp, palette.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                BasicTextField(
                                    value = customGenreInput,
                                    onValueChange = { customGenreInput = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                                    cursorBrush = SolidColor(palette.accent),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = {
                                        val clean = customGenreInput.trim()
                                        if (clean.isNotEmpty()) {
                                            selectedGenres = selectedGenres + clean
                                            customGenreInput = ""
                                            showCustomGenreField = false
                                        }
                                    }),
                                    decorationBox = { inner ->
                                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                            if (customGenreInput.isEmpty()) {
                                                Text("Mis. Arthouse, Noir...", color = palette.textMuted, style = MaterialTheme.typography.bodyMedium)
                                            }
                                            inner()
                                        }
                                    }
                                )
                            }
                            Button(
                                onClick = {
                                    val clean = customGenreInput.trim()
                                    if (clean.isNotEmpty()) {
                                        selectedGenres = selectedGenres + clean
                                        customGenreInput = ""
                                        showCustomGenreField = false
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.activePillBg),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("Tambah") }
                        }
                    }
                }

                // 6. Diary Reflection & Quote Scrapbook Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = palette.glassSurface,
                    border = BorderStroke(0.8.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Catatan & Kutipan",
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                                color = palette.textPrimary
                            )
                            Canvas(
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(7.dp)
                            ) {
                                val path = Path().apply {
                                    moveTo(0f, size.height * 0.65f)
                                    quadraticTo(size.width * 0.25f, 0f, size.width * 0.52f, size.height * 0.62f)
                                    quadraticTo(size.width * 0.78f, size.height, size.width, size.height * 0.45f)
                                }
                                drawPath(
                                    path = path,
                                    color = palette.accent.copy(alpha = 0.65f),
                                    style = Stroke(width = 2f, cap = StrokeCap.Round)
                                )
                            }
                        }

                        // Borderless quote line in serif italic
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "“",
                                fontFamily = PlayfairDisplayFamily,
                                fontSize = 28.sp,
                                color = palette.accent.copy(alpha = 0.75f),
                                lineHeight = 24.sp
                            )
                            BasicTextField(
                                value = quote,
                                onValueChange = { quote = it },
                                textStyle = TextStyle(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 15.5.sp,
                                    lineHeight = 22.sp,
                                    color = palette.textPrimary
                                ),
                                cursorBrush = SolidColor(palette.accent),
                                decorationBox = { inner ->
                                    Box(modifier = Modifier.padding(top = 4.dp)) {
                                        if (quote.isEmpty()) {
                                            Text(
                                                text = "Satu kutipan yang paling kamu ingat...",
                                                fontFamily = PlayfairDisplayFamily,
                                                fontStyle = FontStyle.Italic,
                                                fontSize = 14.5.sp,
                                                color = palette.textMuted.copy(alpha = 0.75f)
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        HorizontalDivider(color = palette.border.copy(alpha = 0.6f), thickness = 0.6.dp)

                        // Borderless flowing diary reflection
                        BasicTextField(
                            value = review,
                            onValueChange = { review = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = palette.textPrimary,
                                lineHeight = 22.sp
                            ),
                            cursorBrush = SolidColor(palette.accent),
                            decorationBox = { inner ->
                                Box(modifier = Modifier.heightIn(min = 96.dp)) {
                                    if (review.isEmpty()) {
                                        Text(
                                            text = "Apa yang masih terasa setelah film berakhir? Tulis refleksi pribadimu di sini...",
                                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                            color = palette.textMuted.copy(alpha = 0.75f)
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // 7. Optional Collapsible Synopsis
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surfaceElevated.copy(alpha = 0.55f),
                    border = BorderStroke(0.6.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { showSynopsisField = !showSynopsisField }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Sinopsis singkat (opsional)",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = palette.textSecondary
                                )
                            }
                            Icon(
                                imageVector = if (showSynopsisField) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = palette.textMuted
                            )
                        }
                        AnimatedVisibility(visible = showSynopsisField) {
                            BasicTextField(
                                value = overview,
                                onValueChange = { overview = it },
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    color = palette.textPrimary,
                                    lineHeight = 20.sp
                                ),
                                cursorBrush = SolidColor(palette.accent),
                                decorationBox = { inner ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                                            .heightIn(min = 64.dp)
                                    ) {
                                        if (overview.isEmpty()) {
                                            Text(
                                                text = "Ringkasan alur cerita film...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textMuted.copy(alpha = 0.75f)
                                            )
                                        }
                                        inner()
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun StudioSectionHeading(text: String) {
    val palette = rememberOceanPalette()
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp
        ),
        color = palette.textMuted
    )
}

@Composable
private fun StudioStatusPill(
    label: String,
    active: Boolean,
    icon: ImageVector,
    activeAccent: Color,
    palette: OceanPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) palette.activePillBg else palette.glassSurface,
        border = BorderStroke(
            width = if (active) 1.dp else 0.7.dp,
            color = if (active) activeAccent.copy(alpha = 0.75f) else palette.border
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeAccent else palette.textSecondary,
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

@Composable
private fun CompactStudioField(
    label: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    onValueChange: (String) -> Unit,
    palette: OceanPalette,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.glassSurface,
        border = BorderStroke(0.7.dp, palette.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = palette.textMuted
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                ),
                cursorBrush = SolidColor(palette.accent),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted.copy(alpha = 0.55f)
                        )
                    }
                    inner()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

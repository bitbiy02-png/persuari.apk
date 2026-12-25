package com.example.ui.collections

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.collections.MovieDiaryStatsCalculator
import com.example.data.local.MovieDiaryEntryEntity
import com.example.data.local.PersonalMovieEntity
import com.example.ui.components.formatShortDate
import com.example.ui.theme.PlayfairDisplayFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MovieDiaryScreen(
    movies: List<PersonalMovieEntity>,
    diaryEntries: List<MovieDiaryEntryEntity>,
    onOpenMovieDetail: (Long) -> Unit,
    onDeleteDiaryEntry: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = rememberOceanPalette()

    val movieMap = remember(movies) { movies.associateBy { it.id } }
    val stats = remember(movies, diaryEntries) {
        MovieDiaryStatsCalculator.compute(movies, diaryEntries)
    }

    val monthFormatter = remember { SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID")) }
    val groupedDiary = remember(diaryEntries, movieMap) {
        diaryEntries
            .sortedByDescending { it.watchedDateMillis }
            .groupBy { entry -> monthFormatter.format(Date(entry.watchedDateMillis)) }
    }

    OceanBlueBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("movie_diary_screen")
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
                        text = "Movie Diary",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Jurnal kronologis tontonan & statistik nyata",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("movie_diary_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Honest Real Stats Overview
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.glassSurface,
                        border = BorderStroke(0.8.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Statistik Pribadi",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                DiaryStatBlock("Bulan Ini", stats.watchedThisMonth.toString(), palette)
                                DiaryStatBlock("Tahun Ini", stats.watchedThisYear.toString(), palette)
                                DiaryStatBlock("Total", stats.totalWatched.toString(), palette)
                                DiaryStatBlock(
                                    "Rata-rata",
                                    stats.averagePersonalRating?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                    palette
                                )
                            }

                            // Favorite genres from real records
                            if (stats.topGenres.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Genre Favorit",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                    val maxCount = stats.topGenres.maxOf { it.second }.coerceAtLeast(1)
                                    stats.topGenres.forEach { (genre, count) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = genre,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary,
                                                modifier = Modifier.width(104.dp),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(7.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(palette.surfaceElevated)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxHeight()
                                                        .fillMaxWidth((count.toFloat() / maxCount).coerceIn(0.08f, 1f))
                                                        .clip(RoundedCornerShape(50))
                                                        .background(palette.accent)
                                                )
                                            }
                                            Text(
                                                text = count.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted
                                            )
                                        }
                                    }
                                }
                            }

                            // Rating distribution histogram when data exists
                            if (stats.ratedMoviesCount > 0) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Distribusi Rating (${stats.ratedMoviesCount} film dinilai)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                    val maxBucket = stats.ratingDistribution.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        MovieDiaryStatsCalculator.RATING_BUCKETS.forEach { bucket ->
                                            val count = stats.ratingDistribution[bucket] ?: 0
                                            val frac = if (count == 0) 0.08f else (count.toFloat() / maxBucket).coerceIn(0.18f, 1f)
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight(frac)
                                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                                    .background(
                                                        if (count > 0) palette.starColor.copy(alpha = 0.85f)
                                                        else palette.surfaceElevated
                                                    )
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("0.5★", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = palette.textMuted)
                                        Text("5.0★", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = palette.textMuted)
                                    }
                                }
                            }
                        }
                    }
                }

                if (groupedDiary.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = palette.glassSurface,
                            border = BorderStroke(0.7.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "Diary tontonan masih kosong",
                                    fontFamily = PlayfairDisplayFamily,
                                    fontSize = 18.sp,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Buka detail film dan tekan “Catat Diary” untuk mulai membangun linimasa sinemamu.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                } else {
                    groupedDiary.forEach { (monthLabel, entries) ->
                        item(key = "header_$monthLabel") {
                            Text(
                                text = monthLabel,
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                                color = palette.textPrimary,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                        items(entries, key = { it.id }) { entry ->
                            val movie = movieMap[entry.movieId]
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.glassSurface,
                                border = BorderStroke(0.7.dp, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { if (movie != null) onOpenMovieDetail(movie.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    MoviePosterImage(
                                        model = movie?.effectivePosterModel.orEmpty(),
                                        title = movie?.title ?: "Film",
                                        releaseYear = movie?.releaseYear ?: 0,
                                        modifier = Modifier
                                            .width(52.dp)
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = formatShortDate(entry.watchedDateMillis),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.accent
                                            )
                                            if (entry.isRewatch) {
                                                Text(
                                                    text = "Rewatch",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.textMuted
                                                )
                                            }
                                        }
                                        Text(
                                            text = movie?.title ?: "Film tidak tersedia",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (entry.rating > 0f) {
                                            MovieRatingStarsRow(
                                                rating = entry.rating,
                                                starSize = 13.dp,
                                                tint = palette.starColor
                                            )
                                        }
                                        if (entry.note.isNotBlank()) {
                                            Text(
                                                text = entry.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDeleteDiaryEntry(entry.id) }
                                    ) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = "Hapus entri diary",
                                            tint = palette.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryStatBlock(
    label: String,
    value: String,
    palette: OceanPalette
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontFamily = PlayfairDisplayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = palette.textPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = palette.textMuted
        )
    }
}

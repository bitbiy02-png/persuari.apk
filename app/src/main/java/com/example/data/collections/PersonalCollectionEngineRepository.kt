package com.example.data.collections

import android.net.Uri
import com.example.data.local.*
import com.example.data.storage.InternalMediaStorage
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

data class MovieDiaryStats(
    val totalWatched: Int = 0,
    val watchedThisMonth: Int = 0,
    val watchedThisYear: Int = 0,
    val watchlistCount: Int = 0,
    val favoritesCount: Int = 0,
    val totalDiaryLogs: Int = 0,
    val averagePersonalRating: Float? = null,
    val ratedMoviesCount: Int = 0,
    val topGenres: List<Pair<String, Int>> = emptyList(),
    val ratingDistribution: Map<Float, Int> = emptyMap()
)

object MovieDiaryStatsCalculator {
    val RATING_BUCKETS: List<Float> = listOf(0.5f, 1f, 1.5f, 2f, 2.5f, 3f, 3.5f, 4f, 4.5f, 5f)

    fun compute(
        movies: List<PersonalMovieEntity>,
        diaryEntries: List<MovieDiaryEntryEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): MovieDiaryStats {
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentYear = nowCal.get(Calendar.YEAR)
        val currentMonth = nowCal.get(Calendar.MONTH)

        val watchedMovies = movies.filter { it.isWatched }
        val ratedMovies = movies.filter { it.personalRating >= 0.5f }
        val avgRating = if (ratedMovies.isNotEmpty()) {
            (ratedMovies.sumOf { it.personalRating.toDouble() } / ratedMovies.size).toFloat()
        } else {
            null
        }

        // Count this month/year from actual dated diary entries first, falling back to watchedDateMillis on movies without diary rows
        val movieIdsWithDiary = diaryEntries.map { it.movieId }.toSet()
        val undatedByMovieFallback = watchedMovies.filter {
            it.id !in movieIdsWithDiary && it.watchedDateMillis > 0L
        }.map { it.watchedDateMillis }
        val allWatchDates = diaryEntries.map { it.watchedDateMillis } + undatedByMovieFallback

        val cal = Calendar.getInstance()
        var thisMonth = 0
        var thisYear = 0
        for (ts in allWatchDates) {
            if (ts <= 0L) continue
            cal.timeInMillis = ts
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH)
            if (y == currentYear) {
                thisYear++
                if (m == currentMonth) thisMonth++
            }
        }

        val genreCounts = LinkedHashMap<String, Int>()
        for (movie in movies) {
            for (g in movie.genres) {
                genreCounts[g] = (genreCounts[g] ?: 0) + 1
            }
        }
        val topGenres = genreCounts.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key to it.value }

        val dist = LinkedHashMap<Float, Int>()
        RATING_BUCKETS.forEach { dist[it] = 0 }
        ratedMovies.forEach { movie ->
            val bucket = ((movie.personalRating * 2f).toInt().coerceIn(1, 10)) / 2f
            dist[bucket] = (dist[bucket] ?: 0) + 1
        }

        return MovieDiaryStats(
            totalWatched = watchedMovies.size,
            watchedThisMonth = thisMonth,
            watchedThisYear = thisYear,
            watchlistCount = movies.count { it.isWatchlist },
            favoritesCount = movies.count { it.isFavorite },
            totalDiaryLogs = diaryEntries.size,
            averagePersonalRating = avgRating,
            ratedMoviesCount = ratedMovies.size,
            topGenres = topGenres,
            ratingDistribution = dist
        )
    }
}

sealed interface UpsertMovieResult {
    data class Added(val movie: PersonalMovieEntity) : UpsertMovieResult
    data class AlreadyExists(val movie: PersonalMovieEntity) : UpsertMovieResult
}

class PersonalCollectionEngineRepository(
    private val database: UniverseDatabase,
    private val mediaStorage: InternalMediaStorage
) {
    private val movieDao = database.personalMovieDao()
    private val diaryDao = database.movieDiaryDao()
    private val engineDao = database.collectionEngineDao()
    private val collectionDao = database.collectionDao()

    val movies: Flow<List<PersonalMovieEntity>> = movieDao.observeAll()
    val movieDiaryEntries: Flow<List<MovieDiaryEntryEntity>> = diaryDao.observeAll()
    val collectionMetas: Flow<List<CollectionMetaEntity>> = engineDao.observeAllMeta()
    val collectionEngineItems: Flow<List<CollectionEngineItemEntity>> = engineDao.observeAllEngineItems()

    suspend fun findByTmdbId(tmdbId: Int): PersonalMovieEntity? = movieDao.getByTmdbId(tmdbId)

    /**
     * Duplicate-safe insert from an external provider item (e.g., TMDB).
     * Never creates duplicate rows for the same TMDB ID.
     */
    suspend fun addMovieFromCatalog(
        item: ExternalCatalogItem,
        markWatched: Boolean = false,
        markWatchlist: Boolean = true,
        markFavorite: Boolean = false,
        watchedDateMillis: Long = 0L,
        personalRating: Float = 0f,
        personalReview: String = "",
        shortQuote: String = ""
    ): Result<UpsertMovieResult> = runCatching {
        val tmdbId = item.externalId.toIntOrNull()
        if (tmdbId != null) {
            val existing = movieDao.getByTmdbId(tmdbId)
            if (existing != null) {
                return@runCatching UpsertMovieResult.AlreadyExists(existing)
            }
        }
        val now = System.currentTimeMillis()
        val effectiveWatchDate = if (markWatched && watchedDateMillis <= 0L) now else watchedDateMillis
        val candidate = PersonalMovieEntity(
            tmdbId = tmdbId,
            title = item.title.trim(),
            originalTitle = item.originalTitle.trim(),
            originalLanguage = item.originalLanguage.trim(),
            releaseYear = item.year,
            releaseDate = item.releaseDate.trim(),
            runtimeMinutes = item.runtimeMinutes,
            genresCsv = item.genres.joinToString(", "),
            overview = item.overview.trim(),
            directorOrCreator = item.subtitle.substringBefore("•").trim().takeIf { it != item.year.toString() }.orEmpty(),
            posterPath = item.posterPath,
            backdropPath = item.backdropPath,
            posterUrlCache = item.posterUrl,
            backdropUrlCache = item.backdropUrl,
            tmdbVoteAverage = item.communityRating,
            isWatched = markWatched,
            isWatchlist = markWatchlist,
            isFavorite = markFavorite,
            personalRating = personalRating.coerceIn(0f, 5f),
            personalReview = personalReview.trim(),
            shortQuote = shortQuote.trim(),
            watchedDateMillis = effectiveWatchDate,
            addedAt = now,
            updatedAt = now
        )
        val insertedId = movieDao.insertIgnore(candidate)
        if (insertedId <= 0L && tmdbId != null) {
            val existing = movieDao.getByTmdbId(tmdbId)
                ?: throw IllegalStateException("Film sudah ada di koleksi.")
            return@runCatching UpsertMovieResult.AlreadyExists(existing)
        }
        val saved = movieDao.getById(insertedId) ?: candidate.copy(id = insertedId)
        if (markWatched && effectiveWatchDate > 0L) {
            diaryDao.insert(
                MovieDiaryEntryEntity(
                    movieId = saved.id,
                    watchedDateMillis = effectiveWatchDate,
                    rating = saved.personalRating,
                    note = saved.personalReview,
                    isRewatch = false,
                    createdAt = now
                )
            )
        }
        UpsertMovieResult.Added(saved)
    }

    suspend fun saveManualMovie(
        id: Long = 0L,
        title: String,
        originalTitle: String = "",
        originalLanguage: String = "",
        releaseYear: Int = 0,
        runtimeMinutes: Int = 0,
        genresCsv: String = "",
        overview: String = "",
        directorOrCreator: String = "",
        localPosterUri: Uri? = null,
        removeExistingPoster: Boolean = false,
        isWatched: Boolean = false,
        isWatchlist: Boolean = false,
        isFavorite: Boolean = false,
        personalRating: Float = 0f,
        personalReview: String = "",
        shortQuote: String = "",
        watchedDateMillis: Long = 0L
    ): Result<PersonalMovieEntity> = runCatching {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Judul film tidak boleh kosong." }
        val existing = if (id != 0L) movieDao.getById(id) else null
        var posterFilePath = existing?.localPosterPath.orEmpty()
        if (removeExistingPoster && localPosterUri == null && posterFilePath.isNotBlank()) {
            mediaStorage.deleteFileSafely(posterFilePath)
            posterFilePath = ""
        }
        if (localPosterUri != null) {
            val savedPath = mediaStorage.copyAndCompressImage(
                sourceUri = localPosterUri,
                customSubdir = InternalMediaStorage.FOLDER_PHOTOS,
                maxDim = 900,
                quality = 84
            ).getOrThrow()
            if (posterFilePath.isNotBlank() && posterFilePath != savedPath) {
                mediaStorage.deleteFileSafely(posterFilePath)
            }
            posterFilePath = savedPath
        }
        val now = System.currentTimeMillis()
        val effectiveWatchDate = if (isWatched && watchedDateMillis <= 0L) {
            existing?.watchedDateMillis?.takeIf { it > 0L } ?: now
        } else {
            watchedDateMillis
        }
        val roundedRating = if (personalRating <= 0f) 0f
        else ((personalRating * 2f).toInt().coerceIn(1, 10)) / 2f

        val entity = (existing ?: PersonalMovieEntity(title = cleanTitle, tmdbId = null, addedAt = now)).copy(
            title = cleanTitle,
            tmdbId = existing?.tmdbId?.takeIf { it > 0 },
            originalTitle = originalTitle.trim(),
            originalLanguage = originalLanguage.trim().uppercase(),
            releaseYear = releaseYear.coerceAtLeast(0),
            runtimeMinutes = runtimeMinutes.coerceAtLeast(0),
            genresCsv = genresCsv.trim(),
            overview = overview.trim(),
            directorOrCreator = directorOrCreator.trim(),
            localPosterPath = posterFilePath,
            isWatched = isWatched,
            isWatchlist = isWatchlist,
            isFavorite = isFavorite,
            personalRating = roundedRating,
            personalReview = personalReview.trim(),
            shortQuote = shortQuote.trim(),
            watchedDateMillis = effectiveWatchDate,
            updatedAt = now
        )
        if (existing == null) {
            val newId = movieDao.insert(entity.copy(tmdbId = null))
            check(newId > 0L) { "Gagal menyimpan film ke penyimpanan lokal." }
            val saved = movieDao.getById(newId) ?: entity.copy(id = newId, tmdbId = null)
            if (isWatched && effectiveWatchDate > 0L) {
                diaryDao.insert(
                    MovieDiaryEntryEntity(
                        movieId = saved.id,
                        watchedDateMillis = effectiveWatchDate,
                        rating = saved.personalRating,
                        note = saved.personalReview,
                        isRewatch = false,
                        createdAt = now
                    )
                )
            }
            saved
        } else {
            movieDao.update(entity)
            entity
        }
    }

    suspend fun updateMovie(movie: PersonalMovieEntity): Result<Unit> = runCatching {
        movieDao.update(movie.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateMovieMetadataFromDetail(movieId: Long, detail: ExternalCatalogItem): Result<PersonalMovieEntity?> =
        runCatching {
            val existing = movieDao.getById(movieId) ?: return@runCatching null
            val updated = existing.copy(
                originalTitle = detail.originalTitle.ifBlank { existing.originalTitle },
                originalLanguage = detail.originalLanguage.ifBlank { existing.originalLanguage },
                releaseYear = detail.year.takeIf { it > 0 } ?: existing.releaseYear,
                releaseDate = detail.releaseDate.ifBlank { existing.releaseDate },
                runtimeMinutes = detail.runtimeMinutes.takeIf { it > 0 } ?: existing.runtimeMinutes,
                genresCsv = detail.genres.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: existing.genresCsv,
                overview = detail.overview.ifBlank { existing.overview },
                directorOrCreator = detail.subtitle.substringBefore("•").trim()
                    .takeIf { it.isNotBlank() && it != detail.year.toString() }
                    ?: existing.directorOrCreator,
                posterPath = detail.posterPath.ifBlank { existing.posterPath },
                backdropPath = detail.backdropPath.ifBlank { existing.backdropPath },
                posterUrlCache = detail.posterUrl.ifBlank { existing.posterUrlCache },
                backdropUrlCache = detail.backdropUrl.ifBlank { existing.backdropUrlCache },
                tmdbVoteAverage = detail.communityRating.takeIf { it > 0.0 } ?: existing.tmdbVoteAverage,
                updatedAt = System.currentTimeMillis()
            )
            movieDao.update(updated)
            updated
        }

    suspend fun deleteMovie(movie: PersonalMovieEntity): Result<Unit> = runCatching {
        if (movie.localPosterPath.isNotBlank()) {
            mediaStorage.deleteFileSafely(movie.localPosterPath)
        }
        diaryDao.deleteByMovieId(movie.id)
        engineDao.deleteItemsByRef(CollectionCategoryKeys.MOVIE, movie.id)
        movieDao.deleteById(movie.id)
    }

    suspend fun logMovieDiary(
        movieId: Long,
        watchedDateMillis: Long,
        rating: Float,
        note: String,
        isRewatch: Boolean
    ): Result<MovieDiaryEntryEntity> = runCatching {
        val movie = movieDao.getById(movieId)
            ?: throw IllegalStateException("Film tidak ditemukan.")
        val roundedRating = if (rating <= 0f) 0f
        else ((rating * 2f).toInt().coerceIn(1, 10)) / 2f
        val now = System.currentTimeMillis()
        val entry = MovieDiaryEntryEntity(
            movieId = movieId,
            watchedDateMillis = if (watchedDateMillis > 0L) watchedDateMillis else now,
            rating = roundedRating,
            note = note.trim(),
            isRewatch = isRewatch,
            createdAt = now
        )
        val newId = diaryDao.insert(entry)
        val updatedMovie = movie.copy(
            isWatched = true,
            watchedDateMillis = maxOf(movie.watchedDateMillis, entry.watchedDateMillis),
            personalRating = if (roundedRating > 0f) roundedRating else movie.personalRating,
            rewatchCount = if (isRewatch) movie.rewatchCount + 1 else movie.rewatchCount,
            updatedAt = now
        )
        movieDao.update(updatedMovie)
        entry.copy(id = newId)
    }

    suspend fun deleteDiaryEntry(entryId: Long): Result<Unit> = runCatching {
        diaryDao.deleteById(entryId)
    }

    suspend fun setCollectionCategory(
        collectionId: Long,
        category: CollectionCategory,
        accentHex: String = "#559FCE",
        sortOrder: Int = 0
    ): Result<Unit> = runCatching {
        engineDao.upsertMeta(
            CollectionMetaEntity(
                collectionId = collectionId,
                categoryKey = category.key,
                sortOrder = sortOrder,
                accentHex = accentHex,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun addMovieToCustomCollection(collectionId: Long, movie: PersonalMovieEntity): Result<Boolean> =
        runCatching {
            val externalKey = movie.tmdbId?.toString() ?: "local_${movie.id}"
            val provider = if (movie.tmdbId != null) "tmdb" else "manual"
            val item = CollectionEngineItemEntity(
                collectionId = collectionId,
                categoryKey = CollectionCategoryKeys.MOVIE,
                title = movie.title,
                subtitle = movie.releaseYear.takeIf { it > 0 }?.toString().orEmpty(),
                artworkUrl = movie.effectivePosterModel,
                localImagePath = movie.localPosterPath,
                externalProvider = provider,
                externalId = externalKey,
                refEntityId = movie.id,
                note = movie.shortQuote,
                addedAt = System.currentTimeMillis()
            )
            val id = engineDao.insertItemIgnore(item)
            id > 0L
        }

    suspend fun addCustomEngineItem(
        collectionId: Long,
        category: CollectionCategory,
        title: String,
        subtitle: String = "",
        note: String = "",
        artworkUrl: String = "",
        localImageUri: Uri? = null
    ): Result<CollectionEngineItemEntity> = runCatching {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Judul item tidak boleh kosong." }
        var savedLocal = ""
        if (localImageUri != null) {
            savedLocal = mediaStorage.copyAndCompressImage(
                sourceUri = localImageUri,
                customSubdir = InternalMediaStorage.FOLDER_PHOTOS,
                maxDim = 900,
                quality = 84
            ).getOrThrow()
        }
        val now = System.currentTimeMillis()
        val item = CollectionEngineItemEntity(
            collectionId = collectionId,
            categoryKey = category.key,
            title = cleanTitle,
            subtitle = subtitle.trim(),
            artworkUrl = artworkUrl.trim(),
            localImagePath = savedLocal,
            externalProvider = "manual",
            externalId = "manual_$now",
            note = note.trim(),
            addedAt = now
        )
        val newId = engineDao.insertItemIgnore(item)
        item.copy(id = newId)
    }

    suspend fun removeEngineItem(itemId: Long): Result<Unit> = runCatching {
        engineDao.deleteItemById(itemId)
    }

    suspend fun deleteCollectionWithMeta(collection: CollectionEntity): Result<Unit> = runCatching {
        if (collection.coverImagePath.isNotBlank()) {
            mediaStorage.deleteFileSafely(collection.coverImagePath)
        }
        engineDao.deleteItemsForCollection(collection.id)
        engineDao.deleteMeta(collection.id)
        collectionDao.removeAllCrossRefsForCollection(collection.id)
        collectionDao.deleteById(collection.id)
    }
}

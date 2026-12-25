package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object MovieStatusFlags {
    const val ALL = "ALL"
    const val WATCHED = "WATCHED"
    const val WATCHLIST = "WATCHLIST"
    const val FAVORITES = "FAVORITES"
}

object CollectionCategoryKeys {
    const val MOVIE = "MOVIE"
    const val TV_SHOW = "TV_SHOW"
    const val MUSIC = "MUSIC"
    const val BOOK = "BOOK"
    const val PLACE = "PLACE"
    const val PHOTOGRAPHY = "PHOTOGRAPHY"
    const val MEMORY = "MEMORY"
    const val CUSTOM = "CUSTOM"
}

@Entity(
    tableName = "personal_movies",
    indices = [
        Index(value = ["tmdbId"], unique = true),
        Index(value = ["isWatched"]),
        Index(value = ["isWatchlist"]),
        Index(value = ["isFavorite"])
    ]
)
data class PersonalMovieEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tmdbId: Int? = null,
    val title: String,
    val originalTitle: String = "",
    val originalLanguage: String = "",
    val releaseYear: Int = 0,
    val releaseDate: String = "",
    val runtimeMinutes: Int = 0,
    val genresCsv: String = "",
    val overview: String = "",
    val directorOrCreator: String = "",
    val posterPath: String = "",
    val backdropPath: String = "",
    val posterUrlCache: String = "",
    val backdropUrlCache: String = "",
    val localPosterPath: String = "",
    val tmdbVoteAverage: Double = 0.0,
    val isWatched: Boolean = false,
    val isWatchlist: Boolean = false,
    val isFavorite: Boolean = false,
    val personalRating: Float = 0f,
    val personalReview: String = "",
    val shortQuote: String = "",
    val watchedDateMillis: Long = 0L,
    val rewatchCount: Int = 0,
    val tagsCsv: String = "",
    val addedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val genres: List<String>
        get() = genresCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    val tags: List<String>
        get() = tagsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    val displayLanguageLabel: String
        get() = originalLanguage.trim().uppercase()

    val effectivePosterModel: String
        get() = when {
            localPosterPath.isNotBlank() -> localPosterPath
            posterUrlCache.isNotBlank() -> posterUrlCache
            posterPath.startsWith("http", ignoreCase = true) -> posterPath
            posterPath.isNotBlank() -> "https://image.tmdb.org/t/p/w500${if (posterPath.startsWith("/")) posterPath else "/$posterPath"}"
            else -> ""
        }

    val effectiveBackdropModel: String
        get() = when {
            backdropUrlCache.isNotBlank() -> backdropUrlCache
            backdropPath.startsWith("http", ignoreCase = true) -> backdropPath
            backdropPath.isNotBlank() -> "https://image.tmdb.org/t/p/w780${if (backdropPath.startsWith("/")) backdropPath else "/$backdropPath"}"
            else -> effectivePosterModel
        }
}

@Entity(
    tableName = "movie_diary_entries",
    indices = [
        Index(value = ["movieId"]),
        Index(value = ["watchedDateMillis"])
    ]
)
data class MovieDiaryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val movieId: Long,
    val watchedDateMillis: Long,
    val rating: Float = 0f,
    val note: String = "",
    val isRewatch: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "collection_metadata")
data class CollectionMetaEntity(
    @PrimaryKey val collectionId: Long,
    val categoryKey: String = CollectionCategoryKeys.CUSTOM,
    val sortOrder: Int = 0,
    val accentHex: String = "#559FCE",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "collection_engine_items",
    indices = [
        Index(value = ["collectionId"]),
        Index(value = ["categoryKey"]),
        Index(value = ["collectionId", "categoryKey", "externalProvider", "externalId"], unique = true)
    ]
)
data class CollectionEngineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val collectionId: Long,
    val categoryKey: String,
    val title: String,
    val subtitle: String = "",
    val artworkUrl: String = "",
    val localImagePath: String = "",
    val externalProvider: String = "manual",
    val externalId: String = "",
    val refEntityId: Long = 0L,
    val note: String = "",
    val sortOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

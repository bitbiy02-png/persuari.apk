package com.example.data.collections

import com.example.data.local.CollectionCategoryKeys

/**
 * Reusable categories for Persuari's Personal Collection Engine.
 * Designed so new external catalog providers (TV, Music, Books, Places) can plug in
 * cleanly without rewriting the UI shell or Room tables.
 */
enum class CollectionCategory(
    val key: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val supportsExternalSearch: Boolean = false
) {
    MOVIE(
        key = CollectionCategoryKeys.MOVIE,
        label = "Film & Sinema",
        shortLabel = "Film",
        description = "Katalog film, watchlist, favorit, rating, dan diary tontonan.",
        supportsExternalSearch = true
    ),
    TV_SHOW(
        key = CollectionCategoryKeys.TV_SHOW,
        label = "Serial TV",
        shortLabel = "Serial",
        description = "Daftar serial pilihan dan musim favorit (siap integrasi provider).",
        supportsExternalSearch = false
    ),
    MUSIC(
        key = CollectionCategoryKeys.MUSIC,
        label = "Musik & Album",
        shortLabel = "Musik",
        description = "Lagu, album, dan arsip audio yang menemani keseharianmu.",
        supportsExternalSearch = false
    ),
    BOOK(
        key = CollectionCategoryKeys.BOOK,
        label = "Buku & Bacaan",
        shortLabel = "Buku",
        description = "Buku yang sedang dibaca, catatan bacaan, dan kutipan penting.",
        supportsExternalSearch = false
    ),
    PLACE(
        key = CollectionCategoryKeys.PLACE,
        label = "Tempat Bermakna",
        shortLabel = "Tempat",
        description = "Kota, kafe sunyi, laut, dan ruang yang ingin dikenang.",
        supportsExternalSearch = false
    ),
    PHOTOGRAPHY(
        key = CollectionCategoryKeys.PHOTOGRAPHY,
        label = "Fotografi",
        shortLabel = "Foto",
        description = "Kumpulan bidikan visual dan suasana cahaya favorit.",
        supportsExternalSearch = false
    ),
    MEMORY(
        key = CollectionCategoryKeys.MEMORY,
        label = "Kenangan Pribadi",
        shortLabel = "Kenangan",
        description = "Momen hidup, catatan kecil, dan arsip nostalgia pribadi.",
        supportsExternalSearch = false
    ),
    CUSTOM(
        key = CollectionCategoryKeys.CUSTOM,
        label = "Koleksi Kustom",
        shortLabel = "Kustom",
        description = "Ruang kurasi bebas sesuai minat dan duniamu sendiri.",
        supportsExternalSearch = false
    );

    companion object {
        fun fromKey(key: String?): CollectionCategory =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CUSTOM
    }
}

sealed interface CatalogResult<out T> {
    data class Success<T>(val data: T) : CatalogResult<T>
    data object Empty : CatalogResult<Nothing>
    data class MissingCredentials(val message: String) : CatalogResult<Nothing>
    data class RateLimited(val retryAfterSeconds: Int? = null, val message: String) : CatalogResult<Nothing>
    data class NetworkError(val message: String) : CatalogResult<Nothing>
    data class ApiError(val code: Int, val message: String) : CatalogResult<Nothing>
}

data class ExternalCatalogItem(
    val externalId: String,
    val providerId: String,
    val category: CollectionCategory,
    val title: String,
    val originalTitle: String = "",
    val originalLanguage: String = "",
    val year: Int = 0,
    val releaseDate: String = "",
    val subtitle: String = "",
    val overview: String = "",
    val genres: List<String> = emptyList(),
    val runtimeMinutes: Int = 0,
    val posterPath: String = "",
    val backdropPath: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val communityRating: Double = 0.0
)

/**
 * Common interface for all current and future external metadata providers
 * (TMDB Movies, TMDB TV, Music providers, Books providers, Places providers).
 */
interface CatalogProvider {
    val providerId: String
    val displayName: String
    val category: CollectionCategory
    fun isConfigured(): Boolean
    suspend fun search(query: String, page: Int = 1): CatalogResult<List<ExternalCatalogItem>>
    suspend fun fetchDetails(externalId: String): CatalogResult<ExternalCatalogItem>
}

// Future-ready specialized provider contracts (no fake UI buttons exposed until implemented).
interface TvShowCatalogProvider : CatalogProvider
interface MusicCatalogProvider : CatalogProvider
interface BookCatalogProvider : CatalogProvider
interface PlaceCatalogProvider : CatalogProvider

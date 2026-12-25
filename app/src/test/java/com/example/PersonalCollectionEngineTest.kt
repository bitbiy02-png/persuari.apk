package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.collections.CollectionCategory
import com.example.data.collections.MovieDiaryStatsCalculator
import com.example.data.collections.PersonalCollectionEngineRepository
import com.example.data.local.CollectionCategoryKeys
import com.example.data.local.CollectionEntity
import com.example.data.local.MovieDiaryEntryEntity
import com.example.data.local.PersonalMovieEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.UniverseDatabase
import com.example.data.storage.InternalMediaStorage
import com.example.ui.UniverseUiState
import com.example.ui.collections.ManualMovieStudioScreen
import com.example.ui.collections.MovieDetailScreen
import com.example.ui.collections.MovieDiaryScreen
import com.example.ui.collections.MoviesCatalogScreen
import com.example.ui.collections.OceanProfileContent
import com.example.ui.theme.MyLittleUniverseTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersonalCollectionEngineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var database: UniverseDatabase
    private lateinit var mediaStorage: InternalMediaStorage
    private lateinit var repository: PersonalCollectionEngineRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.filesDir, "test_collection_engine_${System.nanoTime()}.db")
        database = Room.databaseBuilder(context, UniverseDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        mediaStorage = InternalMediaStorage(context)
        repository = PersonalCollectionEngineRepository(database, mediaStorage)
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
        File(context.filesDir, InternalMediaStorage.MEDIA_ROOT_FOLDER).deleteRecursively()
    }

    @Test
    fun `saveManualMovie creates and updates movie with multi-status, language, and rounded rating`() = runBlocking {
        val created = repository.saveManualMovie(
            title = "Spirited Away",
            originalTitle = "Sen to Chihiro no Kamikakushi",
            originalLanguage = "ja",
            releaseYear = 2001,
            runtimeMinutes = 125,
            genresCsv = "Animation, Fantasy",
            overview = "Perjalanan Chihiro di dunia arwah.",
            directorOrCreator = "Hayao Miyazaki",
            isWatched = true,
            isWatchlist = true,
            isFavorite = true,
            personalRating = 4.6f,
            personalReview = "Visualnya tenang dan selalu membekas.",
            shortQuote = "Sekali terjadi, tak pernah benar-benar dilupakan."
        ).getOrThrow()

        assertTrue(created.id > 0L)
        assertNull(created.tmdbId)
        assertEquals("JA", created.displayLanguageLabel)
        assertEquals(2001, created.releaseYear)
        assertEquals(125, created.runtimeMinutes)
        assertEquals("Hayao Miyazaki", created.directorOrCreator)
        assertTrue(created.isWatched)
        assertTrue(created.isWatchlist)
        assertTrue(created.isFavorite)
        assertEquals(4.5f, created.personalRating, 0.01f)

        val edited = repository.saveManualMovie(
            id = created.id,
            title = "Spirited Away",
            originalTitle = "Sen to Chihiro no Kamikakushi",
            originalLanguage = "ja",
            releaseYear = 2001,
            runtimeMinutes = 125,
            genresCsv = "Animation, Fantasy, Drama",
            overview = "Perjalanan Chihiro di dunia arwah.",
            directorOrCreator = "Hayao Miyazaki",
            isWatched = true,
            isWatchlist = false,
            isFavorite = true,
            personalRating = 5.0f,
            personalReview = "Tontonan ulang malam hujan.",
            shortQuote = "Sekali terjadi, tak pernah benar-benar dilupakan."
        ).getOrThrow()

        assertEquals(created.id, edited.id)
        val allMovies = repository.movies.first()
        assertEquals(1, allMovies.size)
        val reloaded = database.personalMovieDao().getById(created.id)
        assertNotNull(reloaded)
        assertFalse(reloaded!!.isWatchlist)
        assertEquals(5.0f, reloaded.personalRating, 0.01f)
        assertEquals("Tontonan ulang malam hujan.", reloaded.personalReview)
        assertTrue(reloaded.genres.contains("Drama"))
    }

    @Test
    fun `custom collection links and removes movie engine items without duplicates`() = runBlocking {
        val colId = database.collectionDao().insert(
            CollectionEntity(title = "Film Malam Laut", description = "Favorit tenang")
        )
        val savedMovie = repository.saveManualMovie(
            title = "Interstellar",
            releaseYear = 2014,
            directorOrCreator = "Christopher Nolan",
            isWatched = true
        ).getOrThrow()

        repository.setCollectionCategory(colId, CollectionCategory.MOVIE).getOrThrow()
        val linkedFirst = repository.addMovieToCustomCollection(colId, savedMovie).getOrThrow()
        val linkedSecond = repository.addMovieToCustomCollection(colId, savedMovie).getOrThrow()

        assertTrue(linkedFirst)
        assertFalse(linkedSecond)

        val items = repository.collectionEngineItems.first()
        assertEquals(1, items.size)
        assertEquals(CollectionCategoryKeys.MOVIE, items.first().categoryKey)
        assertEquals(savedMovie.id, items.first().refEntityId)

        repository.removeEngineItem(items.first().id).getOrThrow()
        assertTrue(repository.collectionEngineItems.first().isEmpty())
    }

    @Test
    fun `MovieDiaryStatsCalculator returns null average when unrated and accurate real counts`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sameMonth = nowCal.timeInMillis
        val sameYearDiffMonth = Calendar.getInstance().apply {
            set(2026, Calendar.FEBRUARY, 10, 12, 0, 0)
        }.timeInMillis
        val previousYear = Calendar.getInstance().apply {
            set(2025, Calendar.DECEMBER, 20, 12, 0, 0)
        }.timeInMillis

        val unratedMovies = listOf(
            PersonalMovieEntity(id = 1, title = "Unrated Film", isWatched = true, genresCsv = "Drama, Sci-Fi", personalRating = 0f),
            PersonalMovieEntity(id = 2, title = "Watchlist Film", isWatchlist = true, genresCsv = "Drama", personalRating = 0f)
        )
        val emptyStats = MovieDiaryStatsCalculator.compute(unratedMovies, emptyList(), nowCal.timeInMillis)
        assertNull(emptyStats.averagePersonalRating)
        assertEquals(1, emptyStats.totalWatched)
        assertEquals(1, emptyStats.watchlistCount)

        val ratedMovies = listOf(
            PersonalMovieEntity(id = 1, title = "A", isWatched = true, isFavorite = true, genresCsv = "Drama, Fantasy", personalRating = 4.5f),
            PersonalMovieEntity(id = 2, title = "B", isWatched = true, genresCsv = "Drama", personalRating = 3.5f),
            PersonalMovieEntity(id = 3, title = "C", isWatchlist = true, genresCsv = "Sci-Fi", personalRating = 0f)
        )
        val diaryLogs = listOf(
            MovieDiaryEntryEntity(id = 10, movieId = 1, watchedDateMillis = sameMonth, rating = 4.5f),
            MovieDiaryEntryEntity(id = 11, movieId = 2, watchedDateMillis = sameYearDiffMonth, rating = 3.5f),
            MovieDiaryEntryEntity(id = 12, movieId = 1, watchedDateMillis = previousYear, rating = 4.5f, isRewatch = true)
        )
        val stats = MovieDiaryStatsCalculator.compute(ratedMovies, diaryLogs, nowCal.timeInMillis)
        assertEquals(2, stats.totalWatched)
        assertEquals(1, stats.watchedThisMonth)
        assertEquals(2, stats.watchedThisYear)
        assertEquals(1, stats.favoritesCount)
        assertEquals(1, stats.watchlistCount)
        assertEquals(4.0f, stats.averagePersonalRating ?: -1f, 0.001f)
        assertEquals("Drama", stats.topGenres.first().first)
        assertEquals(2, stats.topGenres.first().second)
        assertEquals(1, stats.ratingDistribution[4.5f])
        assertEquals(1, stats.ratingDistribution[3.5f])
    }

    @Test
    fun `OceanProfileContent renders real stats, switches 5 tabs, and avoids mock music label`() {
        val fakeState = UniverseUiState(
            profile = UserProfileEntity(
                displayName = "Wika Utami",
                handle = "wika.utami",
                quote = "Collecting little pieces of life."
            ),
            personalMovies = listOf(
                PersonalMovieEntity(id = 1, title = "Past Lives", releaseYear = 2023, isWatched = true, personalRating = 4.5f)
            )
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                OceanProfileContent(
                    state = fakeState,
                    onEditProfile = {},
                    onOpenPersonalization = {},
                    onOpenMenu = {},
                    onOpenCreate = {},
                    onOpenLibrarySection = {},
                    onOpenMediaDetail = {},
                    onOpenCollectionDetail = {},
                    onOpenJournalDetail = {},
                    onOpenArticleReader = {},
                    onOpenSpatialGallery = {},
                    onOpenThemeStudio = {},
                    onOpenLunariStudio = {},
                    onOpenWidgetsHub = {},
                    onOpenMoviesCatalog = {},
                    onOpenMovieDetail = {},
                    onOpenMovieDiary = {},
                    onOpenCollectionsHub = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Wika Utami").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lofi Girl", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("profile_movies_shelf_card"))
        composeTestRule.onNodeWithTag("profile_movies_shelf_card").assertIsDisplayed()

        // Switch across all 5 pill tabs
        listOf("posts", "reposts", "badges", "rooms", "shelves").forEach { tab ->
            composeTestRule.onNodeWithTag("profile_screen")
                .performScrollToNode(hasTestTag("profile_tab_$tab"))
            composeTestRule.onNodeWithTag("profile_tab_$tab").performClick()
            composeTestRule.waitForIdle()
        }
    }

    @Test
    fun `MoviesCatalogScreen shows movies, switches filter tabs, and triggers manual add`() {
        var addClicked = false
        val movies = listOf(
            PersonalMovieEntity(id = 1, title = "Arrival", releaseYear = 2016, isWatched = true, isFavorite = true, personalRating = 5.0f),
            PersonalMovieEntity(id = 2, title = "Dune", releaseYear = 2021, isWatchlist = true)
        )
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                MoviesCatalogScreen(
                    movies = movies,
                    diaryEntries = emptyList(),
                    onOpenMovieDetail = {},
                    onAddMovie = { addClicked = true },
                    onOpenDiary = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("movies_catalog_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("movie_poster_tile_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("movie_poster_tile_2").assertIsDisplayed()

        composeTestRule.onNodeWithTag("movie_filter_favorites").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("movie_poster_tile_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("movie_poster_tile_2").assertDoesNotExist()

        composeTestRule.onNodeWithTag("movie_filter_watchlist").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("movie_poster_tile_2").assertIsDisplayed()

        composeTestRule.onNodeWithTag("movies_add_manual_button").performClick()
        assertTrue(addClicked)
    }

    @Test
    fun `MovieDiaryScreen renders real chronological entry and rating stats`() {
        val now = System.currentTimeMillis()
        val movie = PersonalMovieEntity(
            id = 7,
            title = "In the Mood for Love",
            releaseYear = 2000,
            genresCsv = "Drama, Romance",
            isWatched = true,
            personalRating = 5.0f
        )
        val entry = MovieDiaryEntryEntity(
            id = 77,
            movieId = 7,
            watchedDateMillis = now,
            rating = 5.0f,
            note = "Warna dan musiknya luar biasa tenang."
        )
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                MovieDiaryScreen(
                    movies = listOf(movie),
                    diaryEntries = listOf(entry),
                    onOpenMovieDetail = {},
                    onDeleteDiaryEntry = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("movie_diary_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("5.00").assertIsDisplayed()
        composeTestRule.onNodeWithTag("movie_diary_list")
            .performScrollToNode(hasText("In the Mood for Love"))
        composeTestRule.onNodeWithText("In the Mood for Love").assertIsDisplayed()
    }

    @Test
    fun `ManualMovieStudioScreen saves title, favorite status, and selected genre`() {
        var savedTitle = ""
        var savedGenres = ""
        var savedFavorite = false

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                ManualMovieStudioScreen(
                    onSave = { _, title, _, _, _, _, genresCsv, _, _, _, _, _, _, isFavorite, _, _, _, _ ->
                        savedTitle = title
                        savedGenres = genresCsv
                        savedFavorite = isFavorite
                    },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Catat Film Baru").assertIsDisplayed()
        composeTestRule.onNodeWithTag("manual_movie_title_input").performTextInput("Past Lives")
        composeTestRule.onNodeWithTag("movie_studio_status_favorite").performClick()
        composeTestRule.onNodeWithText("Drama").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("manual_movie_save_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Past Lives", savedTitle)
        assertTrue(savedGenres.contains("Drama"))
        assertTrue(savedFavorite)
    }

    @Test
    fun `saveManualMovie persists more than 3 manual movies without dropping rows`() = runBlocking {
        val titles = listOf(
            "Spirited Away",
            "In the Mood for Love",
            "Past Lives",
            "Arrival",
            "Interstellar",
            "Your Name"
        )
        val savedIds = titles.mapIndexed { idx, title ->
            repository.saveManualMovie(
                title = title,
                releaseYear = 2000 + idx * 4,
                isWatched = true,
                personalRating = 4.0f
            ).getOrThrow().id
        }

        assertEquals(6, savedIds.distinct().size)
        val allMovies = repository.movies.first()
        assertEquals(6, allMovies.size)
        titles.forEach { expected ->
            assertTrue("Missing movie: $expected", allMovies.any { it.title == expected })
        }
    }

    @Test
    fun `MovieDetailScreen allows editing only via top pen button and removes inline editor`() {
        var editedMovieId = -1L
        val movie = PersonalMovieEntity(
            id = 12L,
            title = "Past Lives",
            releaseYear = 2023,
            directorOrCreator = "Celine Song",
            isWatched = true,
            personalRating = 4.5f,
            personalReview = "Sunyi dan menyentuh."
        )
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                MovieDetailScreen(
                    movie = movie,
                    diaryEntries = emptyList(),
                    collections = emptyList(),
                    onUpdateMovie = {},
                    onLogDiary = { _, _, _, _, _ -> },
                    onDeleteDiaryEntry = {},
                    onAddToCollection = { _, _ -> },
                    onEditMovie = { editedMovieId = it },
                    onDeleteMovie = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("movie_detail_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("movie_edit_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("movie_readonly_rating_row").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sunting catatan").assertDoesNotExist()
        composeTestRule.onNodeWithText("+0.5").assertDoesNotExist()
        composeTestRule.onNodeWithTag("movie_edit_button").performClick()
        assertEquals(12L, editedMovieId)
    }
}

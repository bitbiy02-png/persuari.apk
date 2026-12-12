package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.repository.UniverseRepository
import com.example.data.storage.BackupManager
import com.example.data.storage.InternalMediaStorage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UniversePersistenceTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var mediaStorage: InternalMediaStorage

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.filesDir, "test_universe_${System.nanoTime()}.db")
        mediaStorage = InternalMediaStorage(context)
    }

    @After
    fun tearDown() {
        dbFile.delete()
        File(context.filesDir, InternalMediaStorage.MEDIA_ROOT_FOLDER).deleteRecursively()
    }

    private fun openDb(): UniverseDatabase {
        return Room.databaseBuilder(context, UniverseDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
    }

    private fun createRepo(db: UniverseDatabase): UniverseRepository {
        val backup = BackupManager(context, db, mediaStorage)
        return UniverseRepository(db, mediaStorage, backup)
    }

    @Test
    fun `test 1 journal persistence across database close and reopen`() = runBlocking {
        val db1 = openDb()
        val repo1 = createRepo(db1)
        val savedId = repo1.saveJournal(
            title = "Malam di Beranda",
            body = "Langit bersih malam ini, bintang tampak jelas di ufuk selatan.",
            dateMillis = 1764700000000L,
            mood = "Tenang",
            tags = "malam, bintang",
            isFavorite = true
        )
        assertTrue(savedId > 0L)
        db1.close()

        // Simulate app restart with a fresh Room instance
        val db2 = openDb()
        val repo2 = createRepo(db2)
        val entries = repo2.journals.first()
        assertEquals(1, entries.size)
        assertEquals("Malam di Beranda", entries.first().title)
        assertEquals("Tenang", entries.first().mood)
        assertTrue(entries.first().isFavorite)
        db2.close()
    }

    @Test
    fun `test 2 photo persistence in permanent internal storage`() = runBlocking {
        val tempSource = File(context.cacheDir, "sample_photo.jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4))
        }
        val db1 = openDb()
        val repo1 = createRepo(db1)
        val uploaded = repo1.uploadMedia(
            sourceUri = Uri.fromFile(tempSource),
            isVideo = false,
            title = "Senja di Pelabuhan",
            description = "Foto senja berwarna merah muda temaram",
            tags = "senja, laut",
            collectionId = null,
            isFavorite = true
        ).getOrThrow()

        // Delete original source to prove permanent internal copy is independent
        tempSource.delete()
        db1.close()

        val db2 = openDb()
        val repo2 = createRepo(db2)
        val photos = repo2.photos.first()
        assertEquals(1, photos.size)
        val restored = photos.first()
        assertEquals("Senja di Pelabuhan", restored.title)
        val storedFile = File(restored.filePath)
        assertTrue(storedFile.exists())
        assertTrue(storedFile.absolutePath.startsWith(mediaStorage.rootMediaDir.absolutePath))
        assertEquals(8L, storedFile.length())
        db2.close()
    }

    @Test
    fun `test 3 video persistence in permanent internal storage`() = runBlocking {
        val tempVideo = File(context.cacheDir, "sample_video.mp4").apply {
            writeBytes(ByteArray(64) { (it + 1).toByte() })
        }
        val db1 = openDb()
        val repo1 = createRepo(db1)
        repo1.uploadMedia(
            sourceUri = Uri.fromFile(tempVideo),
            isVideo = true,
            title = "Hujan Sore",
            description = "Rekaman rintik hujan di halaman",
            tags = "hujan",
            collectionId = null,
            isFavorite = false
        ).getOrThrow()
        tempVideo.delete()
        db1.close()

        val db2 = openDb()
        val repo2 = createRepo(db2)
        val videos = repo2.videos.first()
        assertEquals(1, videos.size)
        val restoredVideo = videos.first()
        assertEquals(MediaTypes.VIDEO, restoredVideo.type)
        assertTrue(File(restoredVideo.filePath).exists())
        assertEquals(64L, File(restoredVideo.filePath).length())
        db2.close()
    }

    @Test
    fun `test 4 editing journal persists updated content`() = runBlocking {
        val db1 = openDb()
        val repo1 = createRepo(db1)
        val id = repo1.saveJournal(
            title = "Judul Awal",
            body = "Isi awal catatan.",
            dateMillis = 1764700000000L,
            mood = "Reflektif",
            tags = "awal",
            isFavorite = false
        )
        repo1.saveJournal(
            id = id,
            title = "Judul Diperbarui",
            body = "Isi catatan telah direvisi dengan lebih tenang.",
            dateMillis = 1764700000000L,
            mood = "Syukur",
            tags = "revisi",
            isFavorite = true
        )
        db1.close()

        val db2 = openDb()
        val repo2 = createRepo(db2)
        val entries = repo2.journals.first()
        assertEquals(1, entries.size)
        assertEquals("Judul Diperbarui", entries.first().title)
        assertEquals("Isi catatan telah direvisi dengan lebih tenang.", entries.first().body)
        assertEquals("Syukur", entries.first().mood)
        db2.close()
    }

    @Test
    fun `test 5 deleting journal and media removes record and internal file`() = runBlocking {
        val tempSource = File(context.cacheDir, "delete_me.jpg").apply {
            writeBytes(byteArrayOf(10, 20, 30, 40))
        }
        val db = openDb()
        val repo = createRepo(db)

        val jId = repo.saveJournal(
            title = "Akan Dihapus",
            body = "Isi",
            dateMillis = 1764700000000L,
            mood = "",
            tags = "",
            isFavorite = false
        )
        val media = repo.uploadMedia(
            Uri.fromFile(tempSource),
            isVideo = false,
            title = "Foto Sementara",
            description = "",
            tags = "",
            collectionId = null,
            isFavorite = false
        ).getOrThrow()
        tempSource.delete()

        assertTrue(File(media.filePath).exists())

        repo.deleteJournal(jId)
        repo.deleteMedia(media)

        assertTrue(repo.journals.first().isEmpty())
        assertTrue(repo.photos.first().isEmpty())
        assertFalse(File(media.filePath).exists())
        db.close()
    }

    @Test
    fun `test 6 full backup export and restore preserves records media and collection links`() = runBlocking {
        val tempSource = File(context.cacheDir, "backup_photo.jpg").apply {
            writeBytes(byteArrayOf(1, 3, 5, 7, 9, 11))
        }
        val db = openDb()
        val repo = createRepo(db)

        val colId = repo.saveCollection(
            title = "Langit & Kata",
            description = "Koleksi uji cadangan",
            coverUri = null,
            isFavorite = true
        ).getOrThrow()

        val journalId = repo.saveJournal(
            title = "Catatan Cadangan",
            body = "Memastikan seluruh relasi ikut pulih.",
            dateMillis = 1764700000000L,
            mood = "Tenang",
            tags = "backup",
            isFavorite = true
        )
        repo.addItemToCollection(colId, CollectionItemTypes.JOURNAL, journalId)

        val photo = repo.uploadMedia(
            sourceUri = Uri.fromFile(tempSource),
            isVideo = false,
            title = "Foto Cadangan",
            description = "Masuk ke koleksi",
            tags = "uji",
            collectionId = colId,
            isFavorite = true
        ).getOrThrow()
        tempSource.delete()

        val zipBytes = ByteArrayOutputStream()
        val exportSummary = repo.exportBackupToStream(zipBytes).getOrThrow()
        assertEquals(1, exportSummary.journalCount)
        assertEquals(1, exportSummary.mediaCount)
        assertEquals(1, exportSummary.collectionCount)
        assertEquals(1, exportSummary.mediaFilesCount)

        // Wipe everything to simulate fresh install before restore
        repo.deleteMedia(photo)
        repo.deleteJournal(journalId)
        assertTrue(repo.journals.first().isEmpty())
        assertTrue(repo.photos.first().isEmpty())

        val restoreSummary = repo.restoreBackupFromStream(ByteArrayInputStream(zipBytes.toByteArray())).getOrThrow()
        assertEquals(1, restoreSummary.journalCount)
        assertEquals(1, restoreSummary.mediaCount)
        assertEquals(1, restoreSummary.collectionCount)

        val restoredJournals = repo.journals.first()
        val restoredPhotos = repo.photos.first()
        val restoredCollections = repo.collections.first()
        val restoredRefs = repo.collectionCrossRefs.first()

        assertEquals(1, restoredJournals.size)
        assertEquals("Catatan Cadangan", restoredJournals.first().title)
        assertEquals(1, restoredPhotos.size)
        assertEquals("Foto Cadangan", restoredPhotos.first().title)
        assertTrue(File(restoredPhotos.first().filePath).exists())
        assertEquals(6L, File(restoredPhotos.first().filePath).length())
        assertEquals(1, restoredCollections.size)
        assertEquals(2, restoredRefs.size) // 1 journal + 1 photo linked to collection

        db.close()
    }

    @Test
    fun `test 7 todo task and calendar event persistence across database close and reopen`() = runBlocking {
        val db1 = openDb()
        val repo1 = createRepo(db1)

        val dueMillis = 1764700000000L
        val todoId = repo1.saveTodoTask(
            title = "Baca Filsafat Alam",
            notes = "Selesaikan bab 1 dan catat kutipan penting",
            category = "Belajar",
            priority = TodoPriorities.HIGH,
            dueDateMillis = dueMillis,
            isCompleted = false
        )
        assertTrue(todoId > 0L)

        val savedTask = repo1.todoTasks.first().first()
        repo1.toggleTodoCompleted(savedTask)

        val eventId = repo1.saveCalendarEvent(
            title = "Sesi Riset Kosmologi",
            description = "Menjelajahi artikel NASA & catatan pribadi",
            dateMillis = dueMillis,
            timeLabel = "20:00 - 21:00",
            category = "Riset"
        )
        assertTrue(eventId > 0L)
        db1.close()

        val db2 = openDb()
        val repo2 = createRepo(db2)
        val restoredTodos = repo2.todoTasks.first()
        val restoredEvents = repo2.calendarEvents.first()

        assertEquals(1, restoredTodos.size)
        assertEquals("Baca Filsafat Alam", restoredTodos.first().title)
        assertEquals(TodoPriorities.HIGH, restoredTodos.first().priority)
        assertTrue(restoredTodos.first().isCompleted)

        assertEquals(1, restoredEvents.size)
        assertEquals("Sesi Riset Kosmologi", restoredEvents.first().title)
        assertEquals("20:00 - 21:00", restoredEvents.first().timeLabel)
        db2.close()
    }

    @Test
    fun `test 8 web bookmark persistence and favorite toggle across reopen`() = runBlocking {
        val db1 = openDb()
        val repo1 = createRepo(db1)

        val bmId = repo1.saveBookmark(
            title = "Stanford Encyclopedia of Philosophy",
            url = "https://plato.stanford.edu",
            category = "Filsafat",
            notes = "Referensi utama epistemologi",
            isFavorite = false
        )
        assertTrue(bmId > 0L)
        val inserted = repo1.webBookmarks.first().first()
        repo1.toggleBookmarkFavorite(inserted)
        db1.close()

        val db2 = openDb()
        val repo2 = createRepo(db2)
        val bookmarks = repo2.webBookmarks.first()
        assertEquals(1, bookmarks.size)
        assertEquals("https://plato.stanford.edu", bookmarks.first().url)
        assertEquals("Filsafat", bookmarks.first().category)
        assertTrue(bookmarks.first().isFavorite)
        db2.close()
    }

    @Test
    fun `test 9 backup export and restore preserves todo tasks calendar events and bookmarks`() = runBlocking {
        val db = openDb()
        val repo = createRepo(db)

        val todoId = repo.saveTodoTask(
            title = "Rangkum Artikel",
            notes = "Dari Wikipedia",
            category = "Riset",
            priority = TodoPriorities.MEDIUM,
            dueDateMillis = 1764700000000L,
            isCompleted = false
        )
        val eventId = repo.saveCalendarEvent(
            title = "Menulis Esai",
            description = "Draft awal",
            dateMillis = 1764700000000L,
            timeLabel = "19:00",
            category = "Menulis"
        )
        val bmId = repo.saveBookmark(
            title = "NASA Science",
            url = "https://science.nasa.gov",
            category = "Astronomi",
            notes = "Artikel galaksi",
            isFavorite = true
        )

        val zipBytes = ByteArrayOutputStream()
        val exportSummary = repo.exportBackupToStream(zipBytes).getOrThrow()
        assertEquals(1, exportSummary.todoCount)
        assertEquals(1, exportSummary.calendarEventCount)
        assertEquals(1, exportSummary.bookmarkCount)

        repo.deleteTodoTask(todoId)
        repo.deleteCalendarEvent(eventId)
        repo.deleteBookmark(bmId)
        assertTrue(repo.todoTasks.first().isEmpty())
        assertTrue(repo.calendarEvents.first().isEmpty())
        assertTrue(repo.webBookmarks.first().isEmpty())

        val restoreSummary = repo.restoreBackupFromStream(ByteArrayInputStream(zipBytes.toByteArray())).getOrThrow()
        assertEquals(1, restoreSummary.todoCount)
        assertEquals(1, restoreSummary.calendarEventCount)
        assertEquals(1, restoreSummary.bookmarkCount)

        assertEquals("Rangkum Artikel", repo.todoTasks.first().first().title)
        assertEquals("Menulis Esai", repo.calendarEvents.first().first().title)
        assertEquals("https://science.nasa.gov", repo.webBookmarks.first().first().url)
        db.close()
    }

    @Test
    fun `test 10 browser input resolves urls and search queries properly`() {
        assertEquals(
            "https://id.wikipedia.org",
            com.example.ui.screens.resolveBrowserInputToUrl("")
        )
        assertEquals(
            "https://plato.stanford.edu",
            com.example.ui.screens.resolveBrowserInputToUrl("plato.stanford.edu")
        )
        assertEquals(
            "https://science.nasa.gov/universe",
            com.example.ui.screens.resolveBrowserInputToUrl("https://science.nasa.gov/universe")
        )
        assertEquals(
            "https://www.google.com/search?q=filsafat+stoikisme",
            com.example.ui.screens.resolveBrowserInputToUrl("filsafat stoikisme")
        )
    }

    @Test
    fun `test 11 rich text codec preserves font spans colors and plain text fallback`() {
        val codec = com.example.ui.components.RichTextCodec
        // Plain text with default font encodes cleanly without wrapper markup
        assertEquals("Teks biasa.", codec.encode("lora", "Teks biasa.", emptyList()))

        val spans = listOf(
            com.example.ui.components.RichSpan(start = 0, end = 6, bold = true, italic = false, colorHex = "#B84A39"),
            com.example.ui.components.RichSpan(start = 7, end = 12, bold = false, italic = true, colorHex = "#2E6CA4")
        )
        val raw = codec.encode("caveat", "Langit malam penuh bintang.", spans)
        val decoded = codec.decode(raw)

        assertEquals("caveat", decoded.fontId)
        assertEquals("Langit malam penuh bintang.", decoded.plainText)
        assertEquals("Langit malam penuh bintang.", codec.toPlainText(raw))
        assertEquals(2, decoded.spans.size)
        assertTrue(decoded.spans[0].bold)
        assertEquals("#B84A39", decoded.spans[0].colorHex)
        assertTrue(decoded.spans[1].italic)
        assertEquals("#2E6CA4", decoded.spans[1].colorHex)

        // Incremental text edit preserves later spans shifted by delta
        val editedSpans = codec.updateSpansOnTextChange(
            oldText = decoded.plainText,
            newText = "Langit biru malam penuh bintang.",
            oldSpans = decoded.spans,
            activeBold = false,
            activeItalic = false,
            activeColorHex = ""
        )
        assertEquals(12, editedSpans[1].start)
        assertEquals(17, editedSpans[1].end)
    }
}

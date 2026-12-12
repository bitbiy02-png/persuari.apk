package com.example.data.repository

import android.graphics.Bitmap
import android.net.Uri
import com.example.data.local.*
import com.example.data.storage.BackupManager
import com.example.data.storage.BackupSummary
import com.example.data.storage.InternalMediaStorage
import com.example.ui.components.MediaOrientation
import com.example.ui.components.readImageDimensionInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.InputStream
import java.io.OutputStream

class UniverseRepository(
    private val database: UniverseDatabase,
    private val mediaStorage: InternalMediaStorage,
    private val backupManager: BackupManager
) {
    private val journalDao = database.journalDao()
    private val writingDao = database.writingDao()
    private val noteFolderDao = database.noteFolderDao()
    private val mediaDao = database.mediaDao()
    private val collectionDao = database.collectionDao()
    private val sketchDao = database.sketchDao()
    private val timelineDao = database.timelineDao()
    private val curatedDao = database.curatedItemDao()
    private val profileDao = database.userProfileDao()
    private val todoDao = database.todoTaskDao()
    private val calendarEventDao = database.calendarEventDao()
    private val bookmarkDao = database.webBookmarkDao()

    val noteFolders: Flow<List<NoteFolderEntity>> = noteFolderDao.observeAll()
    val journals: Flow<List<JournalEntryEntity>> = journalDao.observeAll()
    val archivedJournals: Flow<List<JournalEntryEntity>> = journalDao.observeArchived()
    val trashedJournals: Flow<List<JournalEntryEntity>> = journalDao.observeTrashed()
    val notes: Flow<List<WritingEntryEntity>> = writingDao.observeByType(WritingTypes.NOTE)
    val articles: Flow<List<WritingEntryEntity>> = writingDao.observeByType(WritingTypes.ARTICLE)
    val allWritings: Flow<List<WritingEntryEntity>> = writingDao.observeAll()
    val archivedWritings: Flow<List<WritingEntryEntity>> = writingDao.observeArchived()
    val trashedWritings: Flow<List<WritingEntryEntity>> = writingDao.observeTrashed()
    val recentlyViewedArticles: Flow<List<WritingEntryEntity>> = writingDao.observeRecentlyViewedArticles()
    val photos: Flow<List<MediaItemEntity>> = mediaDao.observeByType(MediaTypes.PHOTO)
    val videos: Flow<List<MediaItemEntity>> = mediaDao.observeByType(MediaTypes.VIDEO)
    val allMedia: Flow<List<MediaItemEntity>> = mediaDao.observeAll()
    val collections: Flow<List<CollectionEntity>> = collectionDao.observeAll()
    val collectionCrossRefs: Flow<List<CollectionItemCrossRef>> = collectionDao.observeAllCrossRefs()
    val sketches: Flow<List<SketchEntity>> = sketchDao.observeAll()
    val timelineEvents: Flow<List<TimelineEventEntity>> = timelineDao.observeAll()
    val allCuratedItems: Flow<List<CuratedItemEntity>> = curatedDao.observeAll()
    val profile: Flow<UserProfileEntity> = profileDao.observeProfile().map { it ?: UserProfileEntity() }
    val todoTasks: Flow<List<TodoTaskEntity>> = todoDao.observeAll()
    val calendarEvents: Flow<List<CalendarEventEntity>> = calendarEventDao.observeAll()
    val webBookmarks: Flow<List<WebBookmarkEntity>> = bookmarkDao.observeAll()

    suspend fun ensureDefaultProfile() {
        if (profileDao.getProfileOnce() == null) {
            profileDao.upsert(UserProfileEntity())
        }
    }

    suspend fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        quote: String,
        interests: String,
        intellectualFocus: String,
        newAvatarUri: Uri?,
        newCoverUri: Uri?
    ): Result<Unit> = runCatching {
        val existing = profileDao.getProfileOnce() ?: UserProfileEntity()
        var avatarPath = existing.avatarPath
        var coverPath = existing.coverPath

        if (newAvatarUri != null) {
            val savedPath = mediaStorage.copyAndCompressImage(
                sourceUri = newAvatarUri,
                customSubdir = InternalMediaStorage.FOLDER_PROFILE,
                maxDim = 720,
                quality = 84
            ).getOrThrow()
            if (existing.avatarPath.isNotBlank() && existing.avatarPath != savedPath) {
                mediaStorage.deleteFileSafely(existing.avatarPath)
            }
            avatarPath = savedPath
        }

        if (newCoverUri != null) {
            val savedPath = mediaStorage.copyAndCompressImage(
                sourceUri = newCoverUri,
                customSubdir = InternalMediaStorage.FOLDER_PROFILE,
                maxDim = 1200,
                quality = 84
            ).getOrThrow()
            if (existing.coverPath.isNotBlank() && existing.coverPath != savedPath) {
                mediaStorage.deleteFileSafely(existing.coverPath)
            }
            coverPath = savedPath
        }

        profileDao.upsert(
            existing.copy(
                displayName = displayName.trim().ifBlank { "Penjelajah Sunyi" },
                handle = handle.trim().ifBlank { "my.little.universe" },
                bio = bio.trim(),
                quote = quote.trim(),
                avatarPath = avatarPath,
                coverPath = coverPath,
                interests = interests.trim(),
                intellectualFocus = intellectualFocus.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // Note Folders CRUD
    suspend fun saveNoteFolder(
        id: Long = 0L,
        name: String,
        colorHex: String = "#5B8FA8",
        iconKey: String = "folder"
    ): Long {
        val cleanName = name.trim().ifBlank { "Folder Baru" }
        return if (id == 0L) {
            noteFolderDao.insert(
                NoteFolderEntity(
                    name = cleanName,
                    colorHex = colorHex,
                    iconKey = iconKey,
                    sortOrder = noteFolderDao.getAllOnce().size
                )
            )
        } else {
            val existing = noteFolderDao.getById(id)
            noteFolderDao.update(
                NoteFolderEntity(
                    id = id,
                    name = cleanName,
                    colorHex = colorHex,
                    iconKey = iconKey,
                    sortOrder = existing?.sortOrder ?: 0,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
            )
            id
        }
    }

    suspend fun deleteNoteFolder(id: Long) {
        writingDao.clearFolderId(id)
        noteFolderDao.deleteById(id)
    }

    suspend fun copyRichImageFromUri(uri: Uri): Result<String> =
        mediaStorage.copyAndCompressImage(uri, customSubdir = InternalMediaStorage.FOLDER_PHOTOS)

    // Journal CRUD
    suspend fun saveJournal(
        id: Long = 0,
        title: String,
        body: String,
        dateMillis: Long,
        mood: String,
        tags: String,
        isFavorite: Boolean,
        coverImagePath: String? = null,
        coverImageUri: Uri? = null,
        coverConfigJson: String? = null,
        collagesJson: String? = null,
        folderId: Long? = null,
        isPinned: Boolean? = null
    ): Long {
        val now = System.currentTimeMillis()
        val existing = if (id != 0L) journalDao.getById(id) else null
        val previousCoverPath = existing?.coverImagePath.orEmpty()
        var finalCoverPath = coverImagePath ?: previousCoverPath
        if (coverImageUri != null) {
            val saved = mediaStorage.copyAndCompressImage(
                sourceUri = coverImageUri,
                customSubdir = InternalMediaStorage.FOLDER_PHOTOS,
                maxDim = 1080,
                quality = 82
            ).getOrThrow()
            finalCoverPath = saved
        }
        if (previousCoverPath.isNotBlank() && previousCoverPath != finalCoverPath) {
            mediaStorage.deleteFileSafely(previousCoverPath)
        }
        return if (id == 0L) {
            journalDao.insert(
                JournalEntryEntity(
                    title = title.trim(),
                    body = body.trim(),
                    dateMillis = dateMillis,
                    mood = mood.trim(),
                    tags = tags.trim(),
                    isFavorite = isFavorite,
                    createdAt = now,
                    updatedAt = now,
                    coverImagePath = finalCoverPath,
                    coverConfigJson = coverConfigJson ?: "",
                    collagesJson = collagesJson ?: "[]",
                    folderId = folderId,
                    isPinned = isPinned ?: false
                )
            )
        } else {
            journalDao.update(
                JournalEntryEntity(
                    id = id,
                    title = title.trim(),
                    body = body.trim(),
                    dateMillis = dateMillis,
                    mood = mood.trim(),
                    tags = tags.trim(),
                    isFavorite = isFavorite,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                    coverImagePath = finalCoverPath,
                    coverConfigJson = coverConfigJson ?: (existing?.coverConfigJson ?: ""),
                    collagesJson = collagesJson ?: (existing?.collagesJson ?: "[]"),
                    folderId = folderId ?: existing?.folderId,
                    isPinned = isPinned ?: (existing?.isPinned ?: false),
                    isArchived = existing?.isArchived ?: false,
                    deletedAt = existing?.deletedAt ?: 0L
                )
            )
            id
        }
    }

    suspend fun toggleJournalFavorite(entry: JournalEntryEntity) {
        journalDao.update(entry.copy(isFavorite = !entry.isFavorite, updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleJournalPin(entry: JournalEntryEntity) {
        journalDao.update(entry.copy(isPinned = !entry.isPinned, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteJournal(id: Long) {
        collectionDao.removeAllCrossRefsForItem(CollectionItemTypes.JOURNAL, id)
        journalDao.deleteById(id)
    }

    // Notes & Articles CRUD
    suspend fun saveWriting(
        id: Long = 0,
        type: String,
        title: String,
        subtitle: String,
        body: String,
        category: String,
        coverImageUri: Uri? = null,
        isFavorite: Boolean = false,
        coverImagePathOverride: String? = null,
        coverConfigJson: String? = null,
        collagesJson: String? = null,
        folderId: Long? = null,
        tags: String? = null,
        isPinned: Boolean? = null
    ): Result<Long> = runCatching {
        val now = System.currentTimeMillis()
        val existing = if (id != 0L) writingDao.getById(id) else null
        val previousCoverPath = existing?.coverImagePath.orEmpty()
        var coverPath = coverImagePathOverride ?: previousCoverPath
        if (coverImageUri != null) {
            val saved = mediaStorage.copyAndCompressImage(
                sourceUri = coverImageUri,
                customSubdir = InternalMediaStorage.FOLDER_PHOTOS,
                maxDim = 1080,
                quality = 82
            ).getOrThrow()
            coverPath = saved
        }
        if (previousCoverPath.isNotBlank() && previousCoverPath != coverPath) {
            val stillReferenced = writingDao.getAllOnce().any {
                it.id != id && it.coverImagePath == previousCoverPath
            }
            if (!stillReferenced) {
                mediaStorage.deleteFileSafely(previousCoverPath)
            }
        }

        if (id == 0L) {
            writingDao.insert(
                WritingEntryEntity(
                    type = type,
                    title = title.trim(),
                    subtitle = subtitle.trim(),
                    body = body.trim(),
                    category = category.trim(),
                    coverImagePath = coverPath,
                    isFavorite = isFavorite,
                    createdAt = now,
                    updatedAt = now,
                    folderId = folderId,
                    tags = tags?.trim() ?: "",
                    isPinned = isPinned ?: false,
                    coverConfigJson = coverConfigJson ?: "",
                    collagesJson = collagesJson ?: "[]"
                )
            )
        } else {
            writingDao.update(
                WritingEntryEntity(
                    id = id,
                    type = type,
                    title = title.trim(),
                    subtitle = subtitle.trim(),
                    body = body.trim(),
                    category = category.trim(),
                    coverImagePath = coverPath,
                    isFavorite = isFavorite,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                    lastViewedAt = existing?.lastViewedAt ?: 0L,
                    folderId = folderId ?: existing?.folderId,
                    tags = tags?.trim() ?: (existing?.tags ?: ""),
                    isPinned = isPinned ?: (existing?.isPinned ?: false),
                    isArchived = existing?.isArchived ?: false,
                    deletedAt = existing?.deletedAt ?: 0L,
                    coverConfigJson = coverConfigJson ?: (existing?.coverConfigJson ?: ""),
                    collagesJson = collagesJson ?: (existing?.collagesJson ?: "[]")
                )
            )
            id
        }
    }

    suspend fun markArticleViewed(id: Long) {
        writingDao.markViewed(id, System.currentTimeMillis())
    }

    suspend fun toggleWritingFavorite(entry: WritingEntryEntity) {
        writingDao.update(entry.copy(isFavorite = !entry.isFavorite, updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleWritingPin(entry: WritingEntryEntity) {
        writingDao.update(entry.copy(isPinned = !entry.isPinned, updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleWritingArchive(entry: WritingEntryEntity) {
        writingDao.update(entry.copy(isArchived = !entry.isArchived, updatedAt = System.currentTimeMillis()))
    }

    suspend fun moveWritingToFolder(entry: WritingEntryEntity, folderId: Long?) {
        writingDao.update(entry.copy(folderId = folderId, updatedAt = System.currentTimeMillis()))
    }

    suspend fun duplicateWriting(entry: WritingEntryEntity): Long {
        val now = System.currentTimeMillis()
        return writingDao.insert(
            entry.copy(
                id = 0L,
                title = "${entry.title.ifBlank { "Catatan" }} (Salinan)",
                isPinned = false,
                isArchived = false,
                deletedAt = 0L,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun softDeleteWriting(entry: WritingEntryEntity) {
        writingDao.update(entry.copy(deletedAt = System.currentTimeMillis(), isPinned = false))
    }

    suspend fun restoreWriting(entry: WritingEntryEntity) {
        writingDao.update(entry.copy(deletedAt = 0L, isArchived = false, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteWriting(entry: WritingEntryEntity) {
        val itemType = if (entry.type == WritingTypes.ARTICLE) CollectionItemTypes.ARTICLE else CollectionItemTypes.NOTE
        collectionDao.removeAllCrossRefsForItem(itemType, entry.id)
        if (entry.coverImagePath.isNotBlank()) {
            mediaStorage.deleteFileSafely(entry.coverImagePath)
        }
        writingDao.deleteById(entry.id)
    }

    // Photos & Videos CRUD
    suspend fun uploadMedia(
        sourceUri: Uri,
        isVideo: Boolean,
        title: String,
        description: String,
        tags: String,
        collectionId: Long?,
        isFavorite: Boolean,
        orientation: String = PhotoOrientations.AUTO
    ): Result<MediaItemEntity> = runCatching {
        val saved = mediaStorage.copyMediaToPermanentStorage(sourceUri, isVideo).getOrThrow()
        if (!mediaStorage.fileExists(saved.filePath)) {
            throw IllegalStateException("Berkas media gagal diverifikasi di penyimpanan internal.")
        }
        val now = System.currentTimeMillis()
        val type = if (isVideo) MediaTypes.VIDEO else MediaTypes.PHOTO
        val resolvedOrientation = if (isVideo) {
            PhotoOrientations.AUTO
        } else {
            when {
                orientation.equals(PhotoOrientations.LANDSCAPE, ignoreCase = true) -> PhotoOrientations.LANDSCAPE
                orientation.equals(PhotoOrientations.PORTRAIT, ignoreCase = true) -> PhotoOrientations.PORTRAIT
                else -> {
                    if (readImageDimensionInfo(saved.filePath)?.orientation == MediaOrientation.LANDSCAPE) {
                        PhotoOrientations.LANDSCAPE
                    } else {
                        PhotoOrientations.PORTRAIT
                    }
                }
            }
        }
        val entity = MediaItemEntity(
            type = type,
            filePath = saved.filePath,
            thumbnailPath = saved.thumbnailPath,
            title = title.trim(),
            description = description.trim(),
            tags = tags.trim(),
            collectionId = collectionId,
            isFavorite = isFavorite,
            orientation = resolvedOrientation,
            createdAt = now,
            updatedAt = now
        )
        val newId = mediaDao.insert(entity)
        val inserted = entity.copy(id = newId)
        if (collectionId != null) {
            collectionDao.insertCrossRef(
                CollectionItemCrossRef(
                    collectionId = collectionId,
                    itemType = type,
                    itemId = newId
                )
            )
        }
        inserted
    }

    suspend fun updateMediaMetadata(
        item: MediaItemEntity,
        title: String,
        description: String,
        tags: String,
        collectionId: Long?,
        isFavorite: Boolean,
        orientation: String = item.orientation
    ) {
        val normalizedOrientation = if (item.type == MediaTypes.VIDEO) {
            PhotoOrientations.AUTO
        } else {
            when {
                orientation.equals(PhotoOrientations.LANDSCAPE, ignoreCase = true) -> PhotoOrientations.LANDSCAPE
                orientation.equals(PhotoOrientations.PORTRAIT, ignoreCase = true) -> PhotoOrientations.PORTRAIT
                else -> item.orientation
            }
        }
        val updated = item.copy(
            title = title.trim(),
            description = description.trim(),
            tags = tags.trim(),
            collectionId = collectionId,
            isFavorite = isFavorite,
            orientation = normalizedOrientation,
            updatedAt = System.currentTimeMillis()
        )
        mediaDao.update(updated)
        if (item.collectionId != collectionId) {
            if (item.collectionId != null) {
                collectionDao.removeCrossRef(item.collectionId, item.type, item.id)
            }
            if (collectionId != null) {
                collectionDao.insertCrossRef(
                    CollectionItemCrossRef(
                        collectionId = collectionId,
                        itemType = item.type,
                        itemId = item.id
                    )
                )
            }
        }
    }

    suspend fun toggleMediaFavorite(item: MediaItemEntity) {
        mediaDao.update(item.copy(isFavorite = !item.isFavorite, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteMedia(item: MediaItemEntity) {
        collectionDao.removeAllCrossRefsForItem(item.type, item.id)
        mediaStorage.deleteFileSafely(item.filePath)
        if (item.thumbnailPath.isNotBlank()) {
            mediaStorage.deleteFileSafely(item.thumbnailPath)
        }
        mediaDao.deleteById(item.id)
    }

    // Collections CRUD
    suspend fun saveCollection(
        id: Long = 0,
        title: String,
        description: String,
        coverUri: Uri?,
        isFavorite: Boolean
    ): Result<Long> = runCatching {
        val now = System.currentTimeMillis()
        val existing = if (id != 0L) collectionDao.getById(id) else null
        var coverPath = existing?.coverImagePath ?: ""
        if (coverUri != null) {
            val savedPath = mediaStorage.copyAndCompressImage(
                sourceUri = coverUri,
                customSubdir = InternalMediaStorage.FOLDER_COLLECTIONS,
                maxDim = 1080,
                quality = 82
            ).getOrThrow()
            if (coverPath.isNotBlank() && coverPath != savedPath) mediaStorage.deleteFileSafely(coverPath)
            coverPath = savedPath
        }
        if (id == 0L) {
            collectionDao.insert(
                CollectionEntity(
                    title = title.trim(),
                    description = description.trim(),
                    coverImagePath = coverPath,
                    isFavorite = isFavorite,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            collectionDao.update(
                CollectionEntity(
                    id = id,
                    title = title.trim(),
                    description = description.trim(),
                    coverImagePath = coverPath,
                    isFavorite = isFavorite,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
            )
            id
        }
    }

    suspend fun toggleCollectionFavorite(collection: CollectionEntity) {
        collectionDao.update(
            collection.copy(isFavorite = !collection.isFavorite, updatedAt = System.currentTimeMillis())
        )
    }

    suspend fun addItemToCollection(collectionId: Long, itemType: String, itemId: Long) {
        collectionDao.insertCrossRef(
            CollectionItemCrossRef(collectionId = collectionId, itemType = itemType, itemId = itemId)
        )
    }

    suspend fun removeItemFromCollection(collectionId: Long, itemType: String, itemId: Long) {
        collectionDao.removeCrossRef(collectionId, itemType, itemId)
    }

    suspend fun deleteCollection(collection: CollectionEntity) {
        collectionDao.removeAllCrossRefsForCollection(collection.id)
        if (collection.coverImagePath.isNotBlank()) {
            mediaStorage.deleteFileSafely(collection.coverImagePath)
        }
        collectionDao.deleteById(collection.id)
    }

    // Sketches CRUD
    suspend fun saveSketch(
        title: String,
        note: String,
        bitmap: Bitmap
    ): Result<Long> = runCatching {
        val path = mediaStorage.saveBitmapAsPermanentPng(bitmap).getOrThrow()
        sketchDao.insert(
            SketchEntity(
                title = title.trim().ifBlank { "Sketsa Tanpa Judul" },
                note = note.trim(),
                imagePath = path
            )
        )
    }

    suspend fun toggleSketchFavorite(sketch: SketchEntity) {
        sketchDao.update(sketch.copy(isFavorite = !sketch.isFavorite))
    }

    suspend fun deleteSketch(sketch: SketchEntity) {
        mediaStorage.deleteFileSafely(sketch.imagePath)
        sketchDao.deleteById(sketch.id)
    }

    // Timeline CRUD
    suspend fun saveTimelineEvent(
        id: Long = 0,
        title: String,
        description: String,
        eventDateMillis: Long,
        category: String,
        imageUri: Uri? = null
    ): Result<Long> = runCatching {
        val existing = if (id != 0L) timelineDao.getById(id) else null
        var imgPath = existing?.imagePath ?: ""
        if (imageUri != null) {
            val savedPath = mediaStorage.copyAndCompressImage(
                sourceUri = imageUri,
                customSubdir = InternalMediaStorage.FOLDER_PHOTOS,
                maxDim = 1080,
                quality = 82
            ).getOrThrow()
            if (imgPath.isNotBlank() && imgPath != savedPath) mediaStorage.deleteFileSafely(imgPath)
            imgPath = savedPath
        }
        if (id == 0L) {
            timelineDao.insert(
                TimelineEventEntity(
                    title = title.trim(),
                    description = description.trim(),
                    eventDateMillis = eventDateMillis,
                    category = category.trim(),
                    imagePath = imgPath
                )
            )
        } else {
            timelineDao.update(
                TimelineEventEntity(
                    id = id,
                    title = title.trim(),
                    description = description.trim(),
                    eventDateMillis = eventDateMillis,
                    category = category.trim(),
                    imagePath = imgPath,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
            )
            id
        }
    }

    suspend fun deleteTimelineEvent(event: TimelineEventEntity) {
        if (event.imagePath.isNotBlank()) mediaStorage.deleteFileSafely(event.imagePath)
        timelineDao.deleteById(event.id)
    }

    // Curated Items (Books, Films, Music, Places, Interests, Intellectual Journey, Future Self)
    suspend fun saveCuratedItem(
        id: Long = 0,
        kind: String,
        title: String,
        creatorOrSubtitle: String,
        notes: String,
        externalUrl: String,
        statusOrTag: String,
        unlockDateMillis: Long = 0L,
        imageUri: Uri? = null,
        isFavorite: Boolean = false
    ): Result<Long> = runCatching {
        val existing = if (id != 0L) curatedDao.getById(id) else null
        var imgPath = existing?.imagePath ?: ""
        if (imageUri != null) {
            val savedPath = mediaStorage.copyAndCompressImage(
                sourceUri = imageUri,
                customSubdir = InternalMediaStorage.FOLDER_PHOTOS,
                maxDim = 1080,
                quality = 82
            ).getOrThrow()
            if (imgPath.isNotBlank() && imgPath != savedPath) mediaStorage.deleteFileSafely(imgPath)
            imgPath = savedPath
        }
        if (id == 0L) {
            curatedDao.insert(
                CuratedItemEntity(
                    kind = kind,
                    title = title.trim(),
                    creatorOrSubtitle = creatorOrSubtitle.trim(),
                    notes = notes.trim(),
                    externalUrl = externalUrl.trim(),
                    imagePath = imgPath,
                    statusOrTag = statusOrTag.trim(),
                    unlockDateMillis = unlockDateMillis,
                    isFavorite = isFavorite
                )
            )
        } else {
            curatedDao.update(
                CuratedItemEntity(
                    id = id,
                    kind = kind,
                    title = title.trim(),
                    creatorOrSubtitle = creatorOrSubtitle.trim(),
                    notes = notes.trim(),
                    externalUrl = externalUrl.trim(),
                    imagePath = imgPath,
                    statusOrTag = statusOrTag.trim(),
                    unlockDateMillis = unlockDateMillis,
                    isFavorite = isFavorite,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
            )
            id
        }
    }

    suspend fun toggleCuratedFavorite(item: CuratedItemEntity) {
        curatedDao.update(item.copy(isFavorite = !item.isFavorite))
    }

    suspend fun deleteCuratedItem(item: CuratedItemEntity) {
        if (item.imagePath.isNotBlank()) mediaStorage.deleteFileSafely(item.imagePath)
        curatedDao.deleteById(item.id)
    }

    // Todo Tasks CRUD
    suspend fun saveTodoTask(
        id: Long = 0,
        title: String,
        notes: String,
        category: String,
        priority: String,
        dueDateMillis: Long,
        isCompleted: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        return if (id == 0L) {
            todoDao.insert(
                TodoTaskEntity(
                    title = title.trim(),
                    notes = notes.trim(),
                    category = category.trim().ifBlank { "Pribadi" },
                    priority = priority.ifBlank { TodoPriorities.MEDIUM },
                    dueDateMillis = dueDateMillis,
                    isCompleted = isCompleted,
                    completedAt = if (isCompleted) now else 0L,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            val existing = todoDao.getById(id)
            todoDao.update(
                TodoTaskEntity(
                    id = id,
                    title = title.trim(),
                    notes = notes.trim(),
                    category = category.trim().ifBlank { "Pribadi" },
                    priority = priority.ifBlank { TodoPriorities.MEDIUM },
                    dueDateMillis = dueDateMillis,
                    isCompleted = isCompleted,
                    completedAt = if (isCompleted) (existing?.completedAt ?: now) else 0L,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
            )
            id
        }
    }

    suspend fun toggleTodoCompleted(task: TodoTaskEntity) {
        val now = System.currentTimeMillis()
        val nextCompleted = !task.isCompleted
        todoDao.update(
            task.copy(
                isCompleted = nextCompleted,
                completedAt = if (nextCompleted) now else 0L,
                updatedAt = now
            )
        )
    }

    suspend fun deleteTodoTask(id: Long) {
        todoDao.deleteById(id)
    }

    // Calendar Events CRUD
    suspend fun saveCalendarEvent(
        id: Long = 0,
        title: String,
        description: String,
        dateMillis: Long,
        timeLabel: String,
        category: String
    ): Long {
        return if (id == 0L) {
            calendarEventDao.insert(
                CalendarEventEntity(
                    title = title.trim(),
                    description = description.trim(),
                    dateMillis = dateMillis,
                    timeLabel = timeLabel.trim(),
                    category = category.trim().ifBlank { "Jadwal" }
                )
            )
        } else {
            val existing = calendarEventDao.getById(id)
            calendarEventDao.update(
                CalendarEventEntity(
                    id = id,
                    title = title.trim(),
                    description = description.trim(),
                    dateMillis = dateMillis,
                    timeLabel = timeLabel.trim(),
                    category = category.trim().ifBlank { "Jadwal" },
                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
            )
            id
        }
    }

    suspend fun deleteCalendarEvent(id: Long) {
        calendarEventDao.deleteById(id)
    }

    // Web Bookmarks CRUD
    suspend fun saveBookmark(
        id: Long = 0,
        title: String,
        url: String,
        category: String,
        notes: String,
        isFavorite: Boolean = false
    ): Long {
        return if (id == 0L) {
            bookmarkDao.insert(
                WebBookmarkEntity(
                    title = title.trim().ifBlank { url.trim() },
                    url = url.trim(),
                    category = category.trim().ifBlank { "Pengetahuan" },
                    notes = notes.trim(),
                    isFavorite = isFavorite
                )
            )
        } else {
            val existing = bookmarkDao.getById(id)
            bookmarkDao.update(
                WebBookmarkEntity(
                    id = id,
                    title = title.trim().ifBlank { url.trim() },
                    url = url.trim(),
                    category = category.trim().ifBlank { "Pengetahuan" },
                    notes = notes.trim(),
                    isFavorite = isFavorite,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
            )
            id
        }
    }

    suspend fun toggleBookmarkFavorite(bookmark: WebBookmarkEntity) {
        bookmarkDao.update(bookmark.copy(isFavorite = !bookmark.isFavorite))
    }

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.deleteById(id)
    }

    // Backup & Restore
    suspend fun exportBackup(uri: Uri): Result<BackupSummary> = backupManager.exportBackupToUri(uri)
    suspend fun restoreBackup(uri: Uri): Result<BackupSummary> = backupManager.restoreBackupFromUri(uri)
    suspend fun exportBackupToStream(out: OutputStream): Result<BackupSummary> = backupManager.exportBackupToStream(out)
    suspend fun restoreBackupFromStream(input: InputStream): Result<BackupSummary> = backupManager.restoreBackupFromStream(input)
}

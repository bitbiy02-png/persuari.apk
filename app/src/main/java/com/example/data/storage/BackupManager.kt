package com.example.data.storage

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSummary(
    val journalCount: Int,
    val writingCount: Int,
    val mediaCount: Int,
    val collectionCount: Int,
    val sketchCount: Int,
    val timelineCount: Int,
    val curatedCount: Int,
    val mediaFilesCount: Int,
    val todoCount: Int = 0,
    val calendarEventCount: Int = 0,
    val bookmarkCount: Int = 0,
    val movieCount: Int = 0,
    val movieDiaryCount: Int = 0
)

class BackupManager(
    private val context: Context,
    private val database: UniverseDatabase,
    private val mediaStorage: InternalMediaStorage
) {

    suspend fun exportBackupToUri(uri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Tidak dapat membuka lokasi tujuan cadangan.")
            out.use { stream ->
                exportBackupToStream(stream).getOrThrow()
            }
        }
    }

    suspend fun restoreBackupFromUri(uri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Tidak dapat membaca berkas cadangan yang dipilih.")
            input.use { stream ->
                restoreBackupFromStream(stream).getOrThrow()
            }
        }
    }

    suspend fun exportBackupToStream(outputStream: OutputStream): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val journals = database.journalDao().getAllOnce()
                val writings = database.writingDao().getAllOnce()
                val noteFolders = database.noteFolderDao().getAllOnce()
                val mediaItems = database.mediaDao().getAllOnce()
                val collections = database.collectionDao().getAllOnce()
                val crossRefs = database.collectionDao().getAllCrossRefsOnce()
                val sketches = database.sketchDao().getAllOnce()
                val timeline = database.timelineDao().getAllOnce()
                val curated = database.curatedItemDao().getAllOnce()
                val profile = database.userProfileDao().getProfileOnce()
                val todos = database.todoTaskDao().getAllOnce()
                val calendarEvents = database.calendarEventDao().getAllOnce()
                val bookmarks = database.webBookmarkDao().getAllOnce()
                val movies = database.personalMovieDao().getAllOnce()
                val movieDiary = database.movieDiaryDao().getAllOnce()
                val collectionMetas = database.collectionEngineDao().getAllMetaOnce()
                val collectionEngineItems = database.collectionEngineDao().getAllEngineItemsOnce()

                val filesToInclude = linkedMapOf<String, File>()
                fun registerPath(absPath: String): String {
                    if (absPath.isBlank()) return ""
                    val file = File(absPath)
                    if (!file.exists() || !file.isFile) return ""
                    val rel = mediaStorage.toRelativeMediaPath(absPath)
                    filesToInclude[rel] = file
                    return rel
                }

                val rootJson = JSONObject().apply {
                    put("schemaVersion", 4)
                    put("exportedAt", System.currentTimeMillis())

                    put("noteFolders", JSONArray().apply {
                        noteFolders.forEach { f ->
                            put(JSONObject().apply {
                                put("id", f.id)
                                put("name", f.name)
                                put("colorHex", f.colorHex)
                                put("iconKey", f.iconKey)
                                put("sortOrder", f.sortOrder)
                                put("createdAt", f.createdAt)
                            })
                        }
                    })

                    put("journals", JSONArray().apply {
                        journals.forEach { j ->
                            put(JSONObject().apply {
                                put("id", j.id)
                                put("title", j.title)
                                put("body", j.body)
                                put("dateMillis", j.dateMillis)
                                put("mood", j.mood)
                                put("tags", j.tags)
                                put("isFavorite", j.isFavorite)
                                put("createdAt", j.createdAt)
                                put("updatedAt", j.updatedAt)
                                put("coverImageRelPath", registerPath(j.coverImagePath))
                                put("coverConfigJson", j.coverConfigJson)
                                put("collagesJson", j.collagesJson)
                                put("folderId", j.folderId ?: JSONObject.NULL)
                                put("isPinned", j.isPinned)
                                put("isArchived", j.isArchived)
                                put("deletedAt", j.deletedAt)
                            })
                        }
                    })

                    put("writings", JSONArray().apply {
                        writings.forEach { w ->
                            put(JSONObject().apply {
                                put("id", w.id)
                                put("type", w.type)
                                put("title", w.title)
                                put("subtitle", w.subtitle)
                                put("body", w.body)
                                put("category", w.category)
                                put("coverImageRelPath", registerPath(w.coverImagePath))
                                put("isFavorite", w.isFavorite)
                                put("createdAt", w.createdAt)
                                put("updatedAt", w.updatedAt)
                                put("lastViewedAt", w.lastViewedAt)
                                put("folderId", w.folderId ?: JSONObject.NULL)
                                put("tags", w.tags)
                                put("isPinned", w.isPinned)
                                put("isArchived", w.isArchived)
                                put("deletedAt", w.deletedAt)
                                put("coverConfigJson", w.coverConfigJson)
                                put("collagesJson", w.collagesJson)
                            })
                        }
                    })

                    put("mediaItems", JSONArray().apply {
                        mediaItems.forEach { m ->
                            put(JSONObject().apply {
                                put("id", m.id)
                                put("type", m.type)
                                put("fileRelPath", registerPath(m.filePath))
                                put("thumbnailRelPath", registerPath(m.thumbnailPath))
                                put("title", m.title)
                                put("description", m.description)
                                put("tags", m.tags)
                                put("collectionId", m.collectionId ?: JSONObject.NULL)
                                put("isFavorite", m.isFavorite)
                                put("orientation", m.orientation)
                                put("createdAt", m.createdAt)
                                put("updatedAt", m.updatedAt)
                            })
                        }
                    })

                    put("collections", JSONArray().apply {
                        collections.forEach { c ->
                            put(JSONObject().apply {
                                put("id", c.id)
                                put("title", c.title)
                                put("description", c.description)
                                put("coverImageRelPath", registerPath(c.coverImagePath))
                                put("isFavorite", c.isFavorite)
                                put("createdAt", c.createdAt)
                                put("updatedAt", c.updatedAt)
                            })
                        }
                    })

                    put("collectionItems", JSONArray().apply {
                        crossRefs.forEach { ref ->
                            put(JSONObject().apply {
                                put("id", ref.id)
                                put("collectionId", ref.collectionId)
                                put("itemType", ref.itemType)
                                put("itemId", ref.itemId)
                                put("addedAt", ref.addedAt)
                            })
                        }
                    })

                    put("sketches", JSONArray().apply {
                        sketches.forEach { s ->
                            put(JSONObject().apply {
                                put("id", s.id)
                                put("title", s.title)
                                put("note", s.note)
                                put("imageRelPath", registerPath(s.imagePath))
                                put("isFavorite", s.isFavorite)
                                put("createdAt", s.createdAt)
                            })
                        }
                    })

                    put("timeline", JSONArray().apply {
                        timeline.forEach { t ->
                            put(JSONObject().apply {
                                put("id", t.id)
                                put("title", t.title)
                                put("description", t.description)
                                put("eventDateMillis", t.eventDateMillis)
                                put("category", t.category)
                                put("imageRelPath", registerPath(t.imagePath))
                                put("createdAt", t.createdAt)
                            })
                        }
                    })

                    put("curatedItems", JSONArray().apply {
                        curated.forEach { item ->
                            put(JSONObject().apply {
                                put("id", item.id)
                                put("kind", item.kind)
                                put("title", item.title)
                                put("creatorOrSubtitle", item.creatorOrSubtitle)
                                put("notes", item.notes)
                                put("externalUrl", item.externalUrl)
                                put("imageRelPath", registerPath(item.imagePath))
                                put("statusOrTag", item.statusOrTag)
                                put("unlockDateMillis", item.unlockDateMillis)
                                put("isFavorite", item.isFavorite)
                                put("createdAt", item.createdAt)
                            })
                        }
                    })

                    if (profile != null) {
                        put("profile", JSONObject().apply {
                            put("id", profile.id)
                            put("displayName", profile.displayName)
                            put("handle", profile.handle)
                            put("bio", profile.bio)
                            put("quote", profile.quote)
                            put("avatarRelPath", registerPath(profile.avatarPath))
                            put("coverRelPath", registerPath(profile.coverPath))
                            put("interests", profile.interests)
                            put("intellectualFocus", profile.intellectualFocus)
                            put("updatedAt", profile.updatedAt)
                        })
                    }

                    put("todoTasks", JSONArray().apply {
                        todos.forEach { t ->
                            put(JSONObject().apply {
                                put("id", t.id)
                                put("title", t.title)
                                put("notes", t.notes)
                                put("category", t.category)
                                put("priority", t.priority)
                                put("dueDateMillis", t.dueDateMillis)
                                put("isCompleted", t.isCompleted)
                                put("completedAt", t.completedAt)
                                put("createdAt", t.createdAt)
                                put("updatedAt", t.updatedAt)
                            })
                        }
                    })

                    put("calendarEvents", JSONArray().apply {
                        calendarEvents.forEach { e ->
                            put(JSONObject().apply {
                                put("id", e.id)
                                put("title", e.title)
                                put("description", e.description)
                                put("dateMillis", e.dateMillis)
                                put("timeLabel", e.timeLabel)
                                put("category", e.category)
                                put("createdAt", e.createdAt)
                            })
                        }
                    })

                    put("webBookmarks", JSONArray().apply {
                        bookmarks.forEach { b ->
                            put(JSONObject().apply {
                                put("id", b.id)
                                put("title", b.title)
                                put("url", b.url)
                                put("category", b.category)
                                put("notes", b.notes)
                                put("isFavorite", b.isFavorite)
                                put("createdAt", b.createdAt)
                            })
                        }
                    })

                    put("personalMovies", JSONArray().apply {
                        movies.forEach { m ->
                            put(JSONObject().apply {
                                put("id", m.id)
                                put("tmdbId", m.tmdbId ?: JSONObject.NULL)
                                put("title", m.title)
                                put("originalTitle", m.originalTitle)
                                put("originalLanguage", m.originalLanguage)
                                put("releaseYear", m.releaseYear)
                                put("releaseDate", m.releaseDate)
                                put("runtimeMinutes", m.runtimeMinutes)
                                put("genresCsv", m.genresCsv)
                                put("overview", m.overview)
                                put("directorOrCreator", m.directorOrCreator)
                                put("posterPath", m.posterPath)
                                put("backdropPath", m.backdropPath)
                                put("posterUrlCache", m.posterUrlCache)
                                put("backdropUrlCache", m.backdropUrlCache)
                                put("localPosterRelPath", registerPath(m.localPosterPath))
                                put("tmdbVoteAverage", m.tmdbVoteAverage)
                                put("isWatched", m.isWatched)
                                put("isWatchlist", m.isWatchlist)
                                put("isFavorite", m.isFavorite)
                                put("personalRating", m.personalRating.toDouble())
                                put("personalReview", m.personalReview)
                                put("shortQuote", m.shortQuote)
                                put("watchedDateMillis", m.watchedDateMillis)
                                put("rewatchCount", m.rewatchCount)
                                put("tagsCsv", m.tagsCsv)
                                put("addedAt", m.addedAt)
                                put("updatedAt", m.updatedAt)
                            })
                        }
                    })

                    put("movieDiaryEntries", JSONArray().apply {
                        movieDiary.forEach { d ->
                            put(JSONObject().apply {
                                put("id", d.id)
                                put("movieId", d.movieId)
                                put("watchedDateMillis", d.watchedDateMillis)
                                put("rating", d.rating.toDouble())
                                put("note", d.note)
                                put("isRewatch", d.isRewatch)
                                put("createdAt", d.createdAt)
                            })
                        }
                    })

                    put("collectionMeta", JSONArray().apply {
                        collectionMetas.forEach { meta ->
                            put(JSONObject().apply {
                                put("collectionId", meta.collectionId)
                                put("categoryKey", meta.categoryKey)
                                put("sortOrder", meta.sortOrder)
                                put("accentHex", meta.accentHex)
                                put("updatedAt", meta.updatedAt)
                            })
                        }
                    })

                    put("collectionEngineItems", JSONArray().apply {
                        collectionEngineItems.forEach { item ->
                            put(JSONObject().apply {
                                put("id", item.id)
                                put("collectionId", item.collectionId)
                                put("categoryKey", item.categoryKey)
                                put("title", item.title)
                                put("subtitle", item.subtitle)
                                put("artworkUrl", item.artworkUrl)
                                put("localImageRelPath", registerPath(item.localImagePath))
                                put("externalProvider", item.externalProvider)
                                put("externalId", item.externalId)
                                put("refEntityId", item.refEntityId)
                                put("note", item.note)
                                put("sortOrder", item.sortOrder)
                                put("addedAt", item.addedAt)
                            })
                        }
                    })
                }

                ZipOutputStream(outputStream).use { zip ->
                    zip.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
                    zip.write(rootJson.toString(2).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()

                    filesToInclude.forEach { (relPath, file) ->
                        val sanitizedRel = relPath.replace('\\', '/').trimStart('/')
                        zip.putNextEntry(ZipEntry("$MEDIA_ZIP_PREFIX$sanitizedRel"))
                        file.inputStream().use { input -> input.copyTo(zip) }
                        zip.closeEntry()
                    }
                    zip.finish()
                }

                BackupSummary(
                    journalCount = journals.size,
                    writingCount = writings.size,
                    mediaCount = mediaItems.size,
                    collectionCount = collections.size,
                    sketchCount = sketches.size,
                    timelineCount = timeline.size,
                    curatedCount = curated.size,
                    mediaFilesCount = filesToInclude.size,
                    todoCount = todos.size,
                    calendarEventCount = calendarEvents.size,
                    bookmarkCount = bookmarks.size,
                    movieCount = movies.size,
                    movieDiaryCount = movieDiary.size
                )
            }
        }

    suspend fun restoreBackupFromStream(inputStream: InputStream): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            val stagingDir = File(context.filesDir, "universe_restore_tmp_${System.currentTimeMillis()}")
            stagingDir.mkdirs()
            try {
                var backupJsonString: String? = null
                var restoredMediaCount = 0
                val stagingCanonical = stagingDir.canonicalPath

                ZipInputStream(inputStream).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val name = entry.name
                            if (name == BACKUP_JSON_ENTRY) {
                                val buffer = ByteArrayOutputStream()
                                zip.copyTo(buffer)
                                backupJsonString = buffer.toString(Charsets.UTF_8.name())
                            } else if (name.startsWith(MEDIA_ZIP_PREFIX)) {
                                val relPath = name.removePrefix(MEDIA_ZIP_PREFIX)
                                val targetFile = File(stagingDir, relPath)
                                // Guard against Zip Path Traversal
                                if (targetFile.canonicalPath.startsWith(stagingCanonical + File.separator)) {
                                    targetFile.parentFile?.mkdirs()
                                    FileOutputStream(targetFile).use { out ->
                                        zip.copyTo(out)
                                    }
                                    restoredMediaCount++
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }

                val jsonText = backupJsonString
                    ?: throw IllegalArgumentException("Berkas cadangan tidak valid: universe_backup.json tidak ditemukan.")
                val root = JSONObject(jsonText)

                fun restoreRelPath(relPath: String): String {
                    if (relPath.isBlank()) return ""
                    val clean = relPath.replace('\\', '/').trimStart('/')
                    val staged = File(stagingDir, clean)
                    val dest = File(mediaStorage.rootMediaDir, clean)
                    if (staged.exists() && staged.isFile) {
                        dest.parentFile?.mkdirs()
                        staged.copyTo(dest, overwrite = true)
                        return dest.absolutePath
                    }
                    return ""
                }

                // Clear current media only after JSON & staging succeeded
                mediaStorage.clearAllMediaFiles()

                val noteFolders = mutableListOf<NoteFolderEntity>()
                root.optJSONArray("noteFolders")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        noteFolders.add(
                            NoteFolderEntity(
                                id = o.getLong("id"),
                                name = o.getString("name"),
                                colorHex = o.optString("colorHex", "#5B8FA8"),
                                iconKey = o.optString("iconKey", "folder"),
                                sortOrder = o.optInt("sortOrder", 0),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val journals = mutableListOf<JournalEntryEntity>()
                root.optJSONArray("journals")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val folderId = if (o.isNull("folderId")) null else o.optLong("folderId")
                        journals.add(
                            JournalEntryEntity(
                                id = o.getLong("id"),
                                title = o.getString("title"),
                                body = o.getString("body"),
                                dateMillis = o.getLong("dateMillis"),
                                mood = o.optString("mood", ""),
                                tags = o.optString("tags", ""),
                                isFavorite = o.optBoolean("isFavorite", false),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                                coverImagePath = restoreRelPath(o.optString("coverImageRelPath", "")),
                                coverConfigJson = o.optString("coverConfigJson", ""),
                                collagesJson = o.optString("collagesJson", "[]"),
                                folderId = folderId,
                                isPinned = o.optBoolean("isPinned", false),
                                isArchived = o.optBoolean("isArchived", false),
                                deletedAt = o.optLong("deletedAt", 0L)
                            )
                        )
                    }
                }

                val writings = mutableListOf<WritingEntryEntity>()
                root.optJSONArray("writings")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val folderId = if (o.isNull("folderId")) null else o.optLong("folderId")
                        writings.add(
                            WritingEntryEntity(
                                id = o.getLong("id"),
                                type = o.getString("type"),
                                title = o.getString("title"),
                                subtitle = o.optString("subtitle", ""),
                                body = o.getString("body"),
                                category = o.optString("category", ""),
                                coverImagePath = restoreRelPath(o.optString("coverImageRelPath", "")),
                                isFavorite = o.optBoolean("isFavorite", false),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                                lastViewedAt = o.optLong("lastViewedAt", 0L),
                                folderId = folderId,
                                tags = o.optString("tags", ""),
                                isPinned = o.optBoolean("isPinned", false),
                                isArchived = o.optBoolean("isArchived", false),
                                deletedAt = o.optLong("deletedAt", 0L),
                                coverConfigJson = o.optString("coverConfigJson", ""),
                                collagesJson = o.optString("collagesJson", "[]")
                            )
                        )
                    }
                }

                val mediaItems = mutableListOf<MediaItemEntity>()
                root.optJSONArray("mediaItems")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val colId = if (o.isNull("collectionId")) null else o.getLong("collectionId")
                        mediaItems.add(
                            MediaItemEntity(
                                id = o.getLong("id"),
                                type = o.getString("type"),
                                filePath = restoreRelPath(o.optString("fileRelPath", "")),
                                thumbnailPath = restoreRelPath(o.optString("thumbnailRelPath", "")),
                                title = o.getString("title"),
                                description = o.optString("description", ""),
                                tags = o.optString("tags", ""),
                                collectionId = colId,
                                isFavorite = o.optBoolean("isFavorite", false),
                                orientation = o.optString("orientation", ""),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val collections = mutableListOf<CollectionEntity>()
                root.optJSONArray("collections")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        collections.add(
                            CollectionEntity(
                                id = o.getLong("id"),
                                title = o.getString("title"),
                                description = o.optString("description", ""),
                                coverImagePath = restoreRelPath(o.optString("coverImageRelPath", "")),
                                isFavorite = o.optBoolean("isFavorite", false),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val crossRefs = mutableListOf<CollectionItemCrossRef>()
                root.optJSONArray("collectionItems")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        crossRefs.add(
                            CollectionItemCrossRef(
                                id = o.getLong("id"),
                                collectionId = o.getLong("collectionId"),
                                itemType = o.getString("itemType"),
                                itemId = o.getLong("itemId"),
                                addedAt = o.optLong("addedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val sketches = mutableListOf<SketchEntity>()
                root.optJSONArray("sketches")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        sketches.add(
                            SketchEntity(
                                id = o.getLong("id"),
                                title = o.getString("title"),
                                note = o.optString("note", ""),
                                imagePath = restoreRelPath(o.optString("imageRelPath", "")),
                                isFavorite = o.optBoolean("isFavorite", false),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val timeline = mutableListOf<TimelineEventEntity>()
                root.optJSONArray("timeline")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        timeline.add(
                            TimelineEventEntity(
                                id = o.getLong("id"),
                                title = o.getString("title"),
                                description = o.optString("description", ""),
                                eventDateMillis = o.getLong("eventDateMillis"),
                                category = o.optString("category", ""),
                                imagePath = restoreRelPath(o.optString("imageRelPath", "")),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val curated = mutableListOf<CuratedItemEntity>()
                root.optJSONArray("curatedItems")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        curated.add(
                            CuratedItemEntity(
                                id = o.getLong("id"),
                                kind = o.getString("kind"),
                                title = o.getString("title"),
                                creatorOrSubtitle = o.optString("creatorOrSubtitle", ""),
                                notes = o.optString("notes", ""),
                                externalUrl = o.optString("externalUrl", ""),
                                imagePath = restoreRelPath(o.optString("imageRelPath", "")),
                                statusOrTag = o.optString("statusOrTag", ""),
                                unlockDateMillis = o.optLong("unlockDateMillis", 0L),
                                isFavorite = o.optBoolean("isFavorite", false),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val profileObj = root.optJSONObject("profile")
                val profile = profileObj?.let { o ->
                    UserProfileEntity(
                        id = 1,
                        displayName = o.optString("displayName", "Penjelajah Sunyi"),
                        handle = o.optString("handle", "my.little.universe"),
                        bio = o.optString("bio", ""),
                        quote = o.optString("quote", ""),
                        avatarPath = restoreRelPath(o.optString("avatarRelPath", "")),
                        coverPath = restoreRelPath(o.optString("coverRelPath", "")),
                        interests = o.optString("interests", ""),
                        intellectualFocus = o.optString("intellectualFocus", ""),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                }

                val todos = mutableListOf<TodoTaskEntity>()
                root.optJSONArray("todoTasks")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        todos.add(
                            TodoTaskEntity(
                                id = o.getLong("id"),
                                title = o.getString("title"),
                                notes = o.optString("notes", ""),
                                category = o.optString("category", "Pribadi"),
                                priority = o.optString("priority", TodoPriorities.MEDIUM),
                                dueDateMillis = o.optLong("dueDateMillis", 0L),
                                isCompleted = o.optBoolean("isCompleted", false),
                                completedAt = o.optLong("completedAt", 0L),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val calendarEvents = mutableListOf<CalendarEventEntity>()
                root.optJSONArray("calendarEvents")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        calendarEvents.add(
                            CalendarEventEntity(
                                id = o.getLong("id"),
                                title = o.getString("title"),
                                description = o.optString("description", ""),
                                dateMillis = o.getLong("dateMillis"),
                                timeLabel = o.optString("timeLabel", ""),
                                category = o.optString("category", "Jadwal"),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val bookmarks = mutableListOf<WebBookmarkEntity>()
                root.optJSONArray("webBookmarks")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        bookmarks.add(
                            WebBookmarkEntity(
                                id = o.getLong("id"),
                                title = o.getString("title"),
                                url = o.getString("url"),
                                category = o.optString("category", "Pengetahuan"),
                                notes = o.optString("notes", ""),
                                isFavorite = o.optBoolean("isFavorite", false),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val movies = mutableListOf<PersonalMovieEntity>()
                root.optJSONArray("personalMovies")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val tmdbId = if (o.isNull("tmdbId")) null else o.optInt("tmdbId")
                        movies.add(
                            PersonalMovieEntity(
                                id = o.getLong("id"),
                                tmdbId = tmdbId,
                                title = o.getString("title"),
                                originalTitle = o.optString("originalTitle", ""),
                                originalLanguage = o.optString("originalLanguage", ""),
                                releaseYear = o.optInt("releaseYear", 0),
                                releaseDate = o.optString("releaseDate", ""),
                                runtimeMinutes = o.optInt("runtimeMinutes", 0),
                                genresCsv = o.optString("genresCsv", ""),
                                overview = o.optString("overview", ""),
                                directorOrCreator = o.optString("directorOrCreator", ""),
                                posterPath = o.optString("posterPath", ""),
                                backdropPath = o.optString("backdropPath", ""),
                                posterUrlCache = o.optString("posterUrlCache", ""),
                                backdropUrlCache = o.optString("backdropUrlCache", ""),
                                localPosterPath = restoreRelPath(o.optString("localPosterRelPath", "")),
                                tmdbVoteAverage = o.optDouble("tmdbVoteAverage", 0.0),
                                isWatched = o.optBoolean("isWatched", false),
                                isWatchlist = o.optBoolean("isWatchlist", false),
                                isFavorite = o.optBoolean("isFavorite", false),
                                personalRating = o.optDouble("personalRating", 0.0).toFloat(),
                                personalReview = o.optString("personalReview", ""),
                                shortQuote = o.optString("shortQuote", ""),
                                watchedDateMillis = o.optLong("watchedDateMillis", 0L),
                                rewatchCount = o.optInt("rewatchCount", 0),
                                tagsCsv = o.optString("tagsCsv", ""),
                                addedAt = o.optLong("addedAt", System.currentTimeMillis()),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val movieDiary = mutableListOf<MovieDiaryEntryEntity>()
                root.optJSONArray("movieDiaryEntries")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        movieDiary.add(
                            MovieDiaryEntryEntity(
                                id = o.getLong("id"),
                                movieId = o.getLong("movieId"),
                                watchedDateMillis = o.getLong("watchedDateMillis"),
                                rating = o.optDouble("rating", 0.0).toFloat(),
                                note = o.optString("note", ""),
                                isRewatch = o.optBoolean("isRewatch", false),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val collectionMetas = mutableListOf<CollectionMetaEntity>()
                root.optJSONArray("collectionMeta")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        collectionMetas.add(
                            CollectionMetaEntity(
                                collectionId = o.getLong("collectionId"),
                                categoryKey = o.optString("categoryKey", CollectionCategoryKeys.CUSTOM),
                                sortOrder = o.optInt("sortOrder", 0),
                                accentHex = o.optString("accentHex", "#559FCE"),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                val collectionEngineItems = mutableListOf<CollectionEngineItemEntity>()
                root.optJSONArray("collectionEngineItems")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        collectionEngineItems.add(
                            CollectionEngineItemEntity(
                                id = o.getLong("id"),
                                collectionId = o.getLong("collectionId"),
                                categoryKey = o.optString("categoryKey", CollectionCategoryKeys.CUSTOM),
                                title = o.getString("title"),
                                subtitle = o.optString("subtitle", ""),
                                artworkUrl = o.optString("artworkUrl", ""),
                                localImagePath = restoreRelPath(o.optString("localImageRelPath", "")),
                                externalProvider = o.optString("externalProvider", "manual"),
                                externalId = o.optString("externalId", ""),
                                refEntityId = o.optLong("refEntityId", 0L),
                                note = o.optString("note", ""),
                                sortOrder = o.optInt("sortOrder", 0),
                                addedAt = o.optLong("addedAt", System.currentTimeMillis())
                            )
                        )
                    }
                }

                database.withTransaction {
                    database.noteFolderDao().deleteAll()
                    database.journalDao().deleteAll()
                    database.writingDao().deleteAll()
                    database.mediaDao().deleteAll()
                    database.collectionDao().deleteAllCrossRefs()
                    database.collectionDao().deleteAll()
                    database.sketchDao().deleteAll()
                    database.timelineDao().deleteAll()
                    database.curatedItemDao().deleteAll()
                    database.userProfileDao().deleteAll()
                    database.todoTaskDao().deleteAll()
                    database.calendarEventDao().deleteAll()
                    database.webBookmarkDao().deleteAll()
                    database.personalMovieDao().deleteAll()
                    database.movieDiaryDao().deleteAll()
                    database.collectionEngineDao().deleteAllMeta()
                    database.collectionEngineDao().deleteAllItems()

                    database.noteFolderDao().insertAll(noteFolders)
                    database.journalDao().insertAll(journals)
                    database.writingDao().insertAll(writings)
                    database.mediaDao().insertAll(mediaItems)
                    database.collectionDao().insertAll(collections)
                    database.collectionDao().insertAllCrossRefs(crossRefs)
                    database.sketchDao().insertAll(sketches)
                    database.timelineDao().insertAll(timeline)
                    database.curatedItemDao().insertAll(curated)
                    database.todoTaskDao().insertAll(todos)
                    database.calendarEventDao().insertAll(calendarEvents)
                    database.webBookmarkDao().insertAll(bookmarks)
                    database.personalMovieDao().insertAll(movies)
                    database.movieDiaryDao().insertAll(movieDiary)
                    database.collectionEngineDao().insertAllMeta(collectionMetas)
                    database.collectionEngineDao().insertAllItems(collectionEngineItems)
                    if (profile != null) {
                        database.userProfileDao().upsert(profile)
                    } else {
                        database.userProfileDao().upsert(UserProfileEntity())
                    }
                }

                Result.success(
                    BackupSummary(
                        journalCount = journals.size,
                        writingCount = writings.size,
                        mediaCount = mediaItems.size,
                        collectionCount = collections.size,
                        sketchCount = sketches.size,
                        timelineCount = timeline.size,
                        curatedCount = curated.size,
                        mediaFilesCount = restoredMediaCount,
                        todoCount = todos.size,
                        calendarEventCount = calendarEvents.size,
                        bookmarkCount = bookmarks.size,
                        movieCount = movies.size,
                        movieDiaryCount = movieDiary.size
                    )
                )
            } catch (t: Throwable) {
                Result.failure(t)
            } finally {
                stagingDir.deleteRecursively()
            }
        }

    companion object {
        private const val BACKUP_JSON_ENTRY = "universe_backup.json"
        private const val MEDIA_ZIP_PREFIX = "media/"
    }
}

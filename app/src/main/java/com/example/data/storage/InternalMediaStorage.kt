package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class SavedMediaResult(
    val filePath: String,
    val thumbnailPath: String = ""
)

class InternalMediaStorage(private val context: Context) {

    val rootMediaDir: File
        get() = File(context.filesDir, MEDIA_ROOT_FOLDER).apply { if (!exists()) mkdirs() }

    private fun subdir(name: String): File =
        File(rootMediaDir, name).apply { if (!exists()) mkdirs() }

    suspend fun copyMediaToPermanentStorage(
        sourceUri: Uri,
        isVideo: Boolean,
        customSubdir: String? = null
    ): Result<SavedMediaResult> = withContext(Dispatchers.IO) {
        runCatching {
            val targetFolder = customSubdir ?: if (isVideo) FOLDER_VIDEOS else FOLDER_PHOTOS
            val dir = subdir(targetFolder)
            val extension = resolveExtension(sourceUri, isVideo)
            val prefix = if (isVideo) "vid_" else "img_"
            val destinationFile = File(dir, "$prefix${UUID.randomUUID()}.$extension")

            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Tidak dapat membuka berkas media yang dipilih.")

            inputStream.use { input ->
                FileOutputStream(destinationFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                    }
                    output.flush()
                    output.fd.sync()
                }
            }

            if (!destinationFile.exists() || destinationFile.length() <= 0L) {
                destinationFile.delete()
                throw IllegalStateException("Verifikasi gagal: berkas media tidak tersimpan di penyimpanan internal.")
            }

            val thumbnailPath = if (isVideo) {
                extractAndSaveVideoThumbnail(destinationFile)
            } else {
                ""
            }

            SavedMediaResult(
                filePath = destinationFile.absolutePath,
                thumbnailPath = thumbnailPath
            )
        }
    }

    suspend fun saveBitmapAsPermanentPng(
        bitmap: Bitmap,
        folder: String = FOLDER_SKETCHES,
        prefix: String = "sketch_"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = subdir(folder)
            val file = File(dir, "$prefix${UUID.randomUUID()}.png")
            FileOutputStream(file).use { out ->
                val compressed = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                if (!compressed) {
                    throw IllegalStateException("Gagal mengompresi sketsa ke format PNG.")
                }
                out.flush()
                out.fd.sync()
            }
            if (!file.exists() || file.length() <= 0L) {
                file.delete()
                throw IllegalStateException("Verifikasi gagal: sketsa tidak ditemukan setelah disimpan.")
            }
            file.absolutePath
        }
    }

    suspend fun copyAndCompressImage(
        sourceUri: Uri,
        customSubdir: String = FOLDER_PHOTOS,
        maxDim: Int = 1280,
        quality: Int = 84
    ): Result<String> = withContext(Dispatchers.IO) {
        val dir = subdir(customSubdir)
        val compressedFile = File(dir, "img_opt_${UUID.randomUUID()}.jpg")
        val directResult = com.example.ui.components.SafeImageProcessor.downsampleAndCompressUri(
            context = context,
            sourceUri = sourceUri,
            destinationFile = compressedFile,
            maxDimensionPx = maxDim,
            jpegQuality = quality,
            preferRgb565 = true
        )
        if (directResult.isSuccess) {
            return@withContext Result.success(compressedFile.absolutePath)
        }
        runCatching { compressedFile.delete() }
        val primaryError = directResult.exceptionOrNull()
        // Only fall back to raw copy if the underlying failure was NOT permission/missing-file,
        // and verify the raw copied file is actually a valid decodable image.
        if (primaryError is SecurityException || primaryError?.cause is SecurityException) {
            return@withContext Result.failure(primaryError)
        }
        val rawCopy = copyMediaToPermanentStorage(
            sourceUri = sourceUri,
            isVideo = false,
            customSubdir = customSubdir
        )
        rawCopy.mapCatching { saved ->
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(saved.filePath, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) {
                runCatching { File(saved.filePath).delete() }
                throw primaryError ?: IllegalStateException("Format gambar tidak dapat dibaca.")
            }
            saved.filePath
        }
    }

    data class SavedAudioResult(
        val filePath: String,
        val artworkPath: String = "",
        val title: String = "",
        val artist: String = "",
        val durationMs: Long = 0L
    )

    suspend fun copyAudioToPermanentStorage(
        sourceUri: Uri
    ): Result<SavedAudioResult> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = subdir(FOLDER_AUDIO)
            val ext = resolveAudioExtension(sourceUri)
            val destinationFile = File(dir, "aud_${UUID.randomUUID()}.$ext")

            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Tidak dapat membuka berkas audio yang dipilih.")

            inputStream.use { input ->
                FileOutputStream(destinationFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                    }
                    output.flush()
                    output.fd.sync()
                }
            }

            if (!destinationFile.exists() || destinationFile.length() <= 0L) {
                runCatching { destinationFile.delete() }
                throw IllegalStateException("Berkas audio tidak tersimpan di penyimpanan internal.")
            }

            var extractedTitle = ""
            var extractedArtist = ""
            var durationMs = 0L
            var artworkPath = ""

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(destinationFile.absolutePath)
                extractedTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim()
                    .orEmpty()
                extractedArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim()
                    .orEmpty()
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val embeddedBytes = retriever.embeddedPicture
                if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
                    val artFile = File(subdir(FOLDER_MUSIC_ART), "art_${UUID.randomUUID()}.jpg")
                    com.example.ui.components.SafeImageProcessor.compressBytesToJpeg(
                        bytes = embeddedBytes,
                        destinationFile = artFile,
                        maxDimensionPx = 900,
                        jpegQuality = 84
                    ).onSuccess {
                        artworkPath = it.absolutePath
                    }
                }
            } catch (_: Throwable) {
                // Embedded metadata is optional; continue with saved audio file
            } finally {
                runCatching { retriever.release() }
            }

            if (extractedTitle.isBlank()) {
                extractedTitle = queryDisplayName(sourceUri)
                    ?.substringBeforeLast('.')
                    ?.trim()
                    .orEmpty()
            }

            SavedAudioResult(
                filePath = destinationFile.absolutePath,
                artworkPath = artworkPath,
                title = extractedTitle,
                artist = extractedArtist,
                durationMs = durationMs
            )
        }
    }

    suspend fun copyMusicCoverImage(sourceUri: Uri): Result<String> =
        copyAndCompressImage(
            sourceUri = sourceUri,
            customSubdir = FOLDER_MUSIC_ART,
            maxDim = 900,
            quality = 85
        )

    data class SavedPdfResult(
        val filePath: String,
        val displayTitle: String
    )

    suspend fun copyPdfToInternalStorage(
        sourceUri: Uri,
        fallbackTitle: String = "Dokumen PDF"
    ): Result<SavedPdfResult> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = subdir(FOLDER_PDFS)
            val destinationFile = File(dir, "doc_${UUID.randomUUID()}.pdf")
            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Tidak dapat membuka berkas PDF yang dipilih.")

            inputStream.use { input ->
                FileOutputStream(destinationFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                    }
                    output.flush()
                    output.fd.sync()
                }
            }

            if (!destinationFile.exists() || destinationFile.length() <= 0L) {
                runCatching { destinationFile.delete() }
                throw IllegalStateException("Berkas PDF tidak tersimpan di penyimpanan internal.")
            }

            val rawName = queryDisplayName(sourceUri)
                ?.substringBeforeLast('.')
                ?.replace('_', ' ')
                ?.trim()
                .orEmpty()

            SavedPdfResult(
                filePath = destinationFile.absolutePath,
                displayTitle = rawName.ifBlank { fallbackTitle.ifBlank { "Dokumen PDF" } }
            )
        }
    }

    fun fileExists(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val file = File(path)
        return file.exists() && file.length() > 0L
    }

    fun toRelativeMediaPath(absolutePath: String): String {
        if (absolutePath.isBlank()) return ""
        val rootPath = rootMediaDir.absolutePath
        return if (absolutePath.startsWith(rootPath)) {
            absolutePath.removePrefix(rootPath).trimStart(File.separatorChar)
        } else {
            File(absolutePath).name
        }
    }

    fun fromRelativeMediaPath(relativePath: String): String {
        if (relativePath.isBlank()) return ""
        return File(rootMediaDir, relativePath).absolutePath
    }

    suspend fun deleteFileSafely(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        val file = File(path)
        // Only delete files inside our private filesDir/universe_media
        if (file.exists() && file.absolutePath.startsWith(rootMediaDir.absolutePath)) {
            file.delete()
        }
    }

    suspend fun saveBytesAsFile(
        bytes: ByteArray,
        folder: String,
        prefix: String,
        extension: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = subdir(folder)
            val file = File(dir, "$prefix${UUID.randomUUID()}.$extension")
            FileOutputStream(file).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            if (!file.exists() || file.length() <= 0L) {
                file.delete()
                throw IllegalStateException("Gagal menyimpan berkas internal.")
            }
            file.absolutePath
        }
    }

    suspend fun clearAllMediaFiles() = withContext(Dispatchers.IO) {
        if (rootMediaDir.exists()) {
            rootMediaDir.deleteRecursively()
        }
        rootMediaDir.mkdirs()
    }

    private fun extractAndSaveVideoThumbnail(videoFile: File): String {
        return try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(videoFile.absolutePath)
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L)
            retriever.release()
            if (frame != null) {
                val thumbDir = subdir(FOLDER_THUMBNAILS)
                val thumbFile = File(thumbDir, "thumb_${UUID.randomUUID()}.jpg")
                FileOutputStream(thumbFile).use { out ->
                    frame.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    out.flush()
                }
                frame.recycle()
                if (thumbFile.exists() && thumbFile.length() > 0L) thumbFile.absolutePath else ""
            } else {
                ""
            }
        } catch (_: Throwable) {
            ""
        }
    }

    private fun resolveExtension(uri: Uri, isVideo: Boolean): String {
        val mime = context.contentResolver.getType(uri)
        val fromMime = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        if (!fromMime.isNullOrBlank()) return fromMime
        val pathExt = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
        if (!pathExt.isNullOrBlank() && pathExt.length <= 5 && pathExt.all { it.isLetterOrDigit() }) {
            return pathExt
        }
        return if (isVideo) "mp4" else "jpg"
    }

    private fun resolveAudioExtension(uri: Uri): String {
        val mime = context.contentResolver.getType(uri)
        val fromMime = mime?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        if (!fromMime.isNullOrBlank()) return fromMime
        val displayExt = queryDisplayName(uri)?.substringAfterLast('.', "")?.lowercase()
        if (!displayExt.isNullOrBlank() && displayExt.length <= 5 && displayExt.all { it.isLetterOrDigit() }) {
            return displayExt
        }
        val pathExt = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
        if (!pathExt.isNullOrBlank() && pathExt.length <= 5 && pathExt.all { it.isLetterOrDigit() }) {
            return pathExt
        }
        return "mp3"
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
            }
        }.getOrNull()
    }

    companion object {
        const val MEDIA_ROOT_FOLDER = "universe_media"
        const val FOLDER_PHOTOS = "photos"
        const val FOLDER_VIDEOS = "videos"
        const val FOLDER_THUMBNAILS = "thumbnails"
        const val FOLDER_SKETCHES = "sketches"
        const val FOLDER_PROFILE = "profile"
        const val FOLDER_COLLECTIONS = "collections"
        const val FOLDER_AUDIO = "music_audio"
        const val FOLDER_MUSIC_ART = "music_art"
        const val FOLDER_PDFS = "pdfs"
    }
}

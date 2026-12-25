package com.example.ui.screens

import androidx.core.content.FileProvider
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.database.Cursor
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.browser.PersuariAdBlocker
import com.example.data.collections.BrowserShortcut
import com.example.data.collections.BrowserShortcutsStore
import kotlinx.coroutines.launch
import com.example.data.local.NoteFolderEntity
import com.example.data.local.WebBookmarkEntity
import com.example.data.local.WritingEntryEntity
import com.example.ui.collections.OceanBlueColors
import com.example.ui.collections.rememberOceanPalette
import com.example.ui.components.*
import com.example.ui.theme.*
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

internal data class ParsedDataUrlDownload(
    val mimeType: String,
    val bytes: ByteArray
)

internal data class BrowserDownloadEntry(
    val id: Long,
    val title: String,
    val status: Int,
    val bytesDownloaded: Long,
    val bytesTotal: Long,
    val mimeType: String,
    val localUri: String,
    val isInAppEntry: Boolean = false
)

internal object PersuariBrowserDownloads {
    private const val PREFS_NAME = "persuari_browser_downloads"
    private const val KEY_ENTRIES = "entries_json"
    private val nextId = AtomicLong(-100L)
    val entries = CopyOnWriteArrayList<BrowserDownloadEntry>()
    @Volatile
    private var loadedFromPrefs = false
    var revision by mutableIntStateOf(0)
        private set

    @Synchronized
    fun loadIfNeeded(context: Context) {
        if (loadedFromPrefs) return
        loadedFromPrefs = true
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_ENTRIES, null).orEmpty()
            if (raw.isBlank()) return
            val arr = org.json.JSONArray(raw)
            val restored = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val localUri = obj.optString("localUri")
                    if (localUri.isBlank()) continue
                    add(
                        BrowserDownloadEntry(
                            id = obj.optLong("id", nextId.decrementAndGet()),
                            title = obj.optString("title").ifBlank { "Unduhan Persuari" },
                            status = obj.optInt("status", DownloadManager.STATUS_SUCCESSFUL),
                            bytesDownloaded = obj.optLong("bytesDownloaded", 0L),
                            bytesTotal = obj.optLong("bytesTotal", -1L),
                            mimeType = obj.optString("mimeType"),
                            localUri = localUri,
                            isInAppEntry = true
                        )
                    )
                }
            }
            if (restored.isNotEmpty()) {
                val existingIds = entries.map { it.id }.toSet()
                restored.filter { it.id !in existingIds }.forEach { entries.add(it) }
                revision++
            }
        }
    }

    private fun persist(context: Context) {
        runCatching {
            val arr = org.json.JSONArray()
            entries
                .filter { it.status == DownloadManager.STATUS_SUCCESSFUL && it.localUri.isNotBlank() }
                .take(40)
                .forEach { e ->
                    arr.put(
                        org.json.JSONObject().apply {
                            put("id", e.id)
                            put("title", e.title)
                            put("status", e.status)
                            put("bytesDownloaded", e.bytesDownloaded)
                            put("bytesTotal", e.bytesTotal)
                            put("mimeType", e.mimeType)
                            put("localUri", e.localUri)
                        }
                    )
                }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ENTRIES, arr.toString())
                .apply()
        }
    }

    fun createPending(title: String, mimeType: String): Long {
        val id = nextId.decrementAndGet()
        entries.add(
            0,
            BrowserDownloadEntry(
                id = id,
                title = title,
                status = DownloadManager.STATUS_RUNNING,
                bytesDownloaded = 0L,
                bytesTotal = -1L,
                mimeType = mimeType,
                localUri = "",
                isInAppEntry = true
            )
        )
        revision++
        return id
    }

    fun update(
        id: Long,
        title: String? = null,
        status: Int? = null,
        bytesDownloaded: Long? = null,
        bytesTotal: Long? = null,
        mimeType: String? = null,
        localUri: String? = null,
        context: Context? = null
    ) {
        val idx = entries.indexOfFirst { it.id == id }
        if (idx >= 0) {
            val cur = entries[idx]
            entries[idx] = cur.copy(
                title = title ?: cur.title,
                status = status ?: cur.status,
                bytesDownloaded = bytesDownloaded ?: cur.bytesDownloaded,
                bytesTotal = bytesTotal ?: cur.bytesTotal,
                mimeType = mimeType ?: cur.mimeType,
                localUri = localUri ?: cur.localUri
            )
            if (context != null) persist(context)
            revision++
        }
    }

    fun remove(id: Long) {
        if (entries.removeAll { it.id == id }) {
            revision++
        }
    }
}

private val DOWNLOADABLE_EXTENSIONS = setOf(
    "mp3", "m4a", "wav", "flac", "ogg", "aac", "opus", "wma",
    "mp4", "mkv", "webm", "mov",
    "zip", "rar", "7z", "tar", "gz",
    "pdf", "epub", "mobi", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "apk"
)

private val KNOWN_VALID_FILE_EXTENSIONS = DOWNLOADABLE_EXTENSIONS + setOf(
    "jpg", "jpeg", "png", "gif", "webp", "svg", "txt", "csv", "json", "xml", "srt", "vtt", "m4v", "avi", "3gp"
)

private val GENERIC_OR_SCRAPED_EXTENSIONS = setOf("bin", "tmp", "dat", "php", "asp", "aspx", "jsp", "html", "htm", "xhtml")

internal data class DetectedBinaryType(
    val extension: String,
    val mimeType: String
)

internal fun detectFileTypeFromMagicBytes(header: ByteArray, length: Int): DetectedBinaryType? {
    if (length < 4) return null
    fun matchesAscii(offset: Int, text: String): Boolean {
        if (offset + text.length > length) return false
        for (i in text.indices) {
            if (header[offset + i].toInt().toChar() != text[i]) return false
        }
        return true
    }

    // Check HTML text payloads first so fake/redirect HTML pages are never saved as mystery files
    val headText = runCatching {
        String(header, 0, minOf(length, 256), Charsets.UTF_8).trimStart().lowercase(Locale.US)
    }.getOrDefault("")
    if (
        headText.startsWith("<!doctype html") ||
        headText.startsWith("<html") ||
        headText.startsWith("<head") ||
        headText.startsWith("<script") ||
        (headText.startsWith("<?xml") && headText.contains("<html"))
    ) {
        return DetectedBinaryType("html", "text/html")
    }

    // ISO Base Media / MP4 / M4A (`....ftyp`)
    if (length >= 12 && matchesAscii(4, "ftyp")) {
        val brand = String(header, 8, 4, Charsets.US_ASCII)
        return if (brand.equals("M4A ", ignoreCase = true) || brand.equals("M4B ", ignoreCase = true)) {
            DetectedBinaryType("m4a", "audio/mp4")
        } else {
            DetectedBinaryType("mp4", "video/mp4")
        }
    }
    // MP3 (ID3 tag or MPEG ADTS/MP3 frame sync)
    if (matchesAscii(0, "ID3")) {
        return DetectedBinaryType("mp3", "audio/mpeg")
    }
    val b0 = header[0].toInt() and 0xFF
    val b1 = header[1].toInt() and 0xFF
    val b2 = header[2].toInt() and 0xFF
    val b3 = header[3].toInt() and 0xFF
    if (b0 == 0xFF && (b1 and 0xE0) == 0xE0 && (b1 and 0x06) != 0) {
        return if ((b1 and 0x06) == 0x02 || (b1 and 0x06) == 0x04) {
            DetectedBinaryType("mp3", "audio/mpeg")
        } else {
            DetectedBinaryType("aac", "audio/aac")
        }
    }
    if (matchesAscii(0, "OggS")) return DetectedBinaryType("ogg", "audio/ogg")
    if (matchesAscii(0, "fLaC")) return DetectedBinaryType("flac", "audio/flac")
    if (length >= 12 && matchesAscii(0, "RIFF") && matchesAscii(8, "WAVE")) {
        return DetectedBinaryType("wav", "audio/wav")
    }
    if (length >= 12 && matchesAscii(0, "RIFF") && matchesAscii(8, "WEBP")) {
        return DetectedBinaryType("webp", "image/webp")
    }
    if (b0 == 0x1A && b1 == 0x45 && b2 == 0xDF && b3 == 0xA3) {
        return DetectedBinaryType("webm", "video/webm")
    }
    if (matchesAscii(0, "%PDF-")) return DetectedBinaryType("pdf", "application/pdf")
    if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) {
        return DetectedBinaryType("png", "image/png")
    }
    if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) {
        return DetectedBinaryType("jpg", "image/jpeg")
    }
    if (matchesAscii(0, "GIF8")) return DetectedBinaryType("gif", "image/gif")
    if (b0 == 0x50 && b1 == 0x4B && (b2 == 0x03 || b2 == 0x05) && (b3 == 0x04 || b3 == 0x06)) {
        return DetectedBinaryType("zip", "application/zip")
    }
    return null
}

internal fun inferMimeTypeFromFileName(fileName: String, currentMime: String? = null): String {
    val cleanCurrent = currentMime?.substringBefore(';')?.trim().orEmpty()
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
    val byExt = when (ext) {
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "ogg", "opus" -> "audio/ogg"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "mov" -> "video/quicktime"
        "pdf" -> "application/pdf"
        "epub" -> "application/epub+zip"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "zip" -> "application/zip"
        "apk" -> "application/vnd.android.package-archive"
        else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext).orEmpty()
    }
    if (byExt.isNotBlank()) return byExt
    if (cleanCurrent.isNotBlank() &&
        !cleanCurrent.equals("application/octet-stream", ignoreCase = true) &&
        !cleanCurrent.equals("binary/octet-stream", ignoreCase = true)
    ) {
        return cleanCurrent
    }
    return "*/*"
}

internal fun isDirectDownloadableFileUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return false
    if (trimmed.startsWith("blob:", ignoreCase = true) || trimmed.startsWith("data:", ignoreCase = true)) {
        return !trimmed.startsWith("data:text/html", ignoreCase = true)
    }
    if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
        return false
    }
    val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
    val path = parsed?.path.orEmpty().lowercase(Locale.US)
    val ext = path.substringAfterLast('/', "").substringAfterLast('.', "")
    if (ext.isNotBlank() && ext in DOWNLOADABLE_EXTENSIONS) return true

    val lower = trimmed.lowercase(Locale.US)
    return lower.contains("response-content-disposition=attachment") ||
        lower.contains("content-disposition=attachment") ||
        lower.contains("&dl=1") ||
        lower.contains("?dl=1") ||
        lower.contains("&download=1") ||
        lower.contains("?download=1") ||
        lower.contains("download=true")
}

internal fun extractFileNameFromContentDisposition(contentDisposition: String?): String? {
    if (contentDisposition.isNullOrBlank()) return null
    val starMatch = Regex("filename\\*\\s*=\\s*(?:UTF-8''|utf-8'')?([^;\\r\\n]+)", RegexOption.IGNORE_CASE)
        .find(contentDisposition)
    if (starMatch != null) {
        val raw = starMatch.groupValues[1].trim().removeSurrounding("\"")
        val decoded = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
        if (decoded.isNotBlank()) return decoded
    }
    val basicMatch = Regex("filename\\s*=\\s*\"([^\"]+)\"|filename\\s*=\\s*([^;\\r\\n]+)", RegexOption.IGNORE_CASE)
        .find(contentDisposition)
    val value = basicMatch?.let { m ->
        m.groupValues[1].ifBlank { m.groupValues[2] }.trim().removeSurrounding("\"")
    }
    return value?.takeIf { it.isNotBlank() }
}

internal fun sanitizeDownloadFileName(
    rawName: String?,
    fallbackPrefix: String = "persuari_download",
    mimeType: String? = null
): String {
    val withoutQuery = if (rawName != null && (rawName.contains('=') || rawName.contains('&'))) {
        rawName.substringBefore('?').substringBefore('#')
    } else {
        rawName?.substringBefore('#')
    }?.trim()
    val cleaned = withoutQuery
        ?.replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_")
        ?.trim('.')
        .orEmpty()
    val isBogusName = cleaned.isBlank() ||
        cleaned.equals("downloadfile.bin", ignoreCase = true) ||
        cleaned.equals("download", ignoreCase = true) ||
        cleaned.equals("html_.html", ignoreCase = true) ||
        cleaned.equals("html_", ignoreCase = true)
    val base = if (isBogusName) {
        "${fallbackPrefix}_${System.currentTimeMillis()}"
    } else {
        cleaned.take(120)
    }

    val cleanMime = mimeType
        ?.substringBefore(';')
        ?.trim()
        ?.takeIf {
            it.isNotBlank() &&
                !it.equals("application/octet-stream", ignoreCase = true) &&
                !it.equals("binary/octet-stream", ignoreCase = true)
        }
    val extFromMime = cleanMime?.let {
        when (it.lowercase(Locale.US)) {
            "audio/mpeg", "audio/mp3" -> "mp3"
            "audio/mp4", "audio/m4a" -> "m4a"
            "video/mp4" -> "mp4"
            "audio/wav", "audio/x-wav" -> "wav"
            "audio/ogg" -> "ogg"
            "application/pdf" -> "pdf"
            else -> MimeTypeMap.getSingleton().getExtensionFromMimeType(it)
        }
    }

    val currentExt = base.substringAfterLast('.', "").lowercase(Locale.US)
    val hasValidKnownExt = base.contains('.') && currentExt in KNOWN_VALID_FILE_EXTENSIONS
    if (hasValidKnownExt) return base

    if (base.contains('.') && currentExt in GENERIC_OR_SCRAPED_EXTENSIONS && !extFromMime.isNullOrBlank()) {
        val stripped = base.substringBeforeLast('.').ifBlank { fallbackPrefix }
        return "$stripped.$extFromMime"
    }

    return if (!extFromMime.isNullOrBlank()) "$base.$extFromMime" else base
}

internal fun parseBase64DataUrl(dataUrl: String): ParsedDataUrlDownload? {
    if (!dataUrl.startsWith("data:", ignoreCase = true)) return null
    val commaIdx = dataUrl.indexOf(',')
    if (commaIdx <= 5) return null
    val header = dataUrl.substring(5, commaIdx)
    val payload = dataUrl.substring(commaIdx + 1)
    val headerParts = header.split(';').map { it.trim() }.filter { it.isNotEmpty() }
    val isBase64 = headerParts.any { it.equals("base64", ignoreCase = true) }
    val mimeType = headerParts.firstOrNull { !it.equals("base64", ignoreCase = true) && !it.startsWith("charset=", ignoreCase = true) }
        ?: "application/octet-stream"
    return runCatching {
        val bytes = if (isBase64) {
            val cleanBase64 = payload.replace("\\s+".toRegex(), "")
            Base64.decode(cleanBase64, Base64.DEFAULT)
        } else {
            URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.UTF_8)
        }
        ParsedDataUrlDownload(mimeType = mimeType, bytes = bytes)
    }.getOrNull()
}

private fun saveStreamToPublicDownloads(
    context: Context,
    fileName: String,
    mimeType: String,
    writer: (java.io.OutputStream) -> Unit
): String? {
    return runCatching {
        val effectiveMime = inferMimeTypeFromFileName(fileName, mimeType)
            .takeIf { it != "*/*" }
            ?: "application/octet-stream"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, effectiveMime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            val wroteOk = runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    writer(out)
                    out.flush()
                } ?: error("Output stream null")
            }
            if (wroteOk.isFailure) {
                runCatching { resolver.delete(uri, null, null) }
                return null
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)

            // Trigger media scanner on backing path when exposed so Files / Gallery index immediately
            runCatching {
                resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val path = c.getString(0)
                        if (!path.isNullOrBlank()) {
                            MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf(effectiveMime), null)
                        }
                    }
                }
            }
            uri.toString()
        } else {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!dir.exists()) dir.mkdirs()
            val dotIdx = fileName.lastIndexOf('.')
            val stem = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
            val suffix = if (dotIdx > 0) fileName.substring(dotIdx) else ""
            var outFile = File(dir, fileName)
            var counter = 1
            while (outFile.exists() && counter < 99) {
                outFile = File(dir, "${stem}_$counter$suffix")
                counter++
            }
            FileOutputStream(outFile).use { out ->
                writer(out)
                out.flush()
            }
            MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf(effectiveMime), null)
            Uri.fromFile(outFile).toString()
        }
    }.getOrNull()
}

private fun saveBytesToPublicDownloads(
    context: Context,
    bytes: ByteArray,
    fileName: String,
    mimeType: String
): String? = saveStreamToPublicDownloads(context, fileName, mimeType) { out ->
    out.write(bytes)
}

private fun fallbackEnqueueDownloadManager(
    context: Context,
    url: String,
    fileName: String,
    effectiveMime: String?,
    userAgent: String?,
    refererUrl: String?
): Long? {
    return runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: error("DownloadManager tidak tersedia")
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            val resolvedMime = effectiveMime?.takeIf {
                it.isNotBlank() && !it.equals("text/html", ignoreCase = true)
            }
            if (!resolvedMime.isNullOrBlank()) {
                setMimeType(resolvedMime)
            }
            val cookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
            if (!cookies.isNullOrBlank()) {
                addRequestHeader("Cookie", cookies)
            }
            if (!userAgent.isNullOrBlank()) {
                addRequestHeader("User-Agent", userAgent)
            }
            if (!refererUrl.isNullOrBlank()) {
                addRequestHeader("Referer", refererUrl)
            }
            setTitle(fileName)
            setDescription("Mengunduh ke Folder Download")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
        }
        dm.enqueue(request)
    }.getOrNull()
}

private fun downloadHttpDirectlyToPublicDownloads(
    context: Context,
    startUrl: String,
    suggestedName: String?,
    contentDisposition: String?,
    mimeType: String?,
    userAgent: String?,
    refererUrl: String?,
    onFallbackOpenUrl: ((String) -> Unit)? = null
) {
    val mainHandler = Handler(Looper.getMainLooper())
    val initialGuessed = extractFileNameFromContentDisposition(contentDisposition)
        ?: suggestedName?.takeIf { it.isNotBlank() }
        ?: runCatching { URLUtil.guessFileName(startUrl, contentDisposition, mimeType) }.getOrNull()
    val initialName = sanitizeDownloadFileName(initialGuessed, "persuari_unduhan", mimeType)
    val initialMime = mimeType?.substringBefore(';')?.trim().orEmpty()
    val trackerId = PersuariBrowserDownloads.createPending(initialName, initialMime)
    Toast.makeText(context, "Menyiapkan unduhan $initialName...", Toast.LENGTH_SHORT).show()

    thread(start = true) {
        var current = startUrl
        var connection: HttpURLConnection? = null
        try {
            var hops = 0
            while (hops < 8) {
                val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 45_000
                    val cookies = runCatching { CookieManager.getInstance().getCookie(current) }.getOrNull()
                    if (!cookies.isNullOrBlank()) setRequestProperty("Cookie", cookies)
                    if (!userAgent.isNullOrBlank()) setRequestProperty("User-Agent", userAgent)
                    if (!refererUrl.isNullOrBlank()) setRequestProperty("Referer", refererUrl)
                    setRequestProperty("Accept", "*/*")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location").orEmpty()
                    conn.disconnect()
                    if (location.isBlank()) break
                    current = URL(URL(current), location).toString()
                    hops++
                    continue
                }
                connection = conn
                break
            }

            val conn = connection ?: error("Koneksi terputus")
            val code = conn.responseCode
            val headerMime = conn.contentType?.substringBefore(';')?.trim().orEmpty()
                .ifBlank { initialMime }
            val respDisp = conn.getHeaderField("Content-Disposition")
            val hasAttachmentDisp = respDisp?.contains("attachment", ignoreCase = true) == true
            val isDeclaredHtml = headerMime.equals("text/html", ignoreCase = true) ||
                headerMime.equals("application/xhtml+xml", ignoreCase = true)

            if (code in 200..299 && (!isDeclaredHtml || hasAttachmentDisp)) {
                val buffered = BufferedInputStream(conn.inputStream, 32 * 1024)
                val probeBuffer = ByteArray(512)
                buffered.mark(probeBuffer.size + 16)
                val probeRead = buffered.read(probeBuffer).coerceAtLeast(0)
                buffered.reset()

                val sniffed = detectFileTypeFromMagicBytes(probeBuffer, probeRead)
                if (sniffed?.extension == "html") {
                    conn.disconnect()
                    PersuariBrowserDownloads.remove(trackerId)
                    mainHandler.post {
                        if (onFallbackOpenUrl != null) {
                            onFallbackOpenUrl(current)
                        } else {
                            Toast.makeText(
                                context,
                                "Tautan mengarah ke halaman web, bukan berkas media.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    return@thread
                }

                val effectiveMime = sniffed?.mimeType
                    ?.takeIf {
                        headerMime.isBlank() ||
                            headerMime.equals("application/octet-stream", ignoreCase = true) ||
                            headerMime.equals("binary/octet-stream", ignoreCase = true) ||
                            isDeclaredHtml
                    }
                    ?: headerMime.ifBlank { sniffed?.mimeType.orEmpty() }

                val headerFileName = extractFileNameFromContentDisposition(respDisp)
                    ?: suggestedName?.takeIf { it.isNotBlank() }
                    ?: runCatching { URLUtil.guessFileName(current, respDisp, effectiveMime) }.getOrNull()
                var finalName = sanitizeDownloadFileName(headerFileName, "persuari_media", effectiveMime)
                val finalExt = finalName.substringAfterLast('.', "").lowercase(Locale.US)
                if (sniffed != null && (finalExt.isBlank() || finalExt in GENERIC_OR_SCRAPED_EXTENSIONS || finalExt !in KNOWN_VALID_FILE_EXTENSIONS)) {
                    val baseOnly = if (finalName.contains('.')) finalName.substringBeforeLast('.') else finalName
                    finalName = "$baseOnly.${sniffed.extension}"
                }

                val resolvedMime = inferMimeTypeFromFileName(finalName, effectiveMime)
                val totalBytes = conn.contentLengthLong
                PersuariBrowserDownloads.update(
                    id = trackerId,
                    title = finalName,
                    bytesTotal = totalBytes,
                    mimeType = resolvedMime
                )

                val savedUri = saveStreamToPublicDownloads(context, finalName, resolvedMime) { out ->
                    val buffer = ByteArray(16 * 1024)
                    var totalRead = 0L
                    while (true) {
                        val read = buffered.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        totalRead += read
                    }
                    PersuariBrowserDownloads.update(
                        id = trackerId,
                        bytesDownloaded = totalRead
                    )
                }
                runCatching { buffered.close() }
                conn.disconnect()

                if (savedUri != null) {
                    PersuariBrowserDownloads.update(
                        id = trackerId,
                        title = finalName,
                        status = DownloadManager.STATUS_SUCCESSFUL,
                        mimeType = resolvedMime,
                        localUri = savedUri,
                        context = context
                    )
                    mainHandler.post {
                        Toast.makeText(context, "Tersimpan di Download: $finalName", Toast.LENGTH_LONG).show()
                    }
                    return@thread
                }
            } else {
                conn.disconnect()
            }

            if (isDeclaredHtml) {
                PersuariBrowserDownloads.remove(trackerId)
                mainHandler.post {
                    if (onFallbackOpenUrl != null) {
                        onFallbackOpenUrl(current)
                    } else {
                        Toast.makeText(
                            context,
                            "Tautan masih berupa halaman web, membuka di layar browser.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                return@thread
            }

            val dmId = fallbackEnqueueDownloadManager(
                context = context,
                url = current,
                fileName = initialName,
                effectiveMime = inferMimeTypeFromFileName(initialName, initialMime).takeIf { it != "*/*" },
                userAgent = userAgent,
                refererUrl = refererUrl
            )
            if (dmId != null) {
                PersuariBrowserDownloads.update(id = trackerId, status = DownloadManager.STATUS_RUNNING)
                mainHandler.post {
                    Toast.makeText(context, "Mengunduh ke Download: $initialName", Toast.LENGTH_LONG).show()
                }
            } else {
                PersuariBrowserDownloads.remove(trackerId)
                mainHandler.post {
                    Toast.makeText(context, "Membuka unduhan melalui Chrome...", Toast.LENGTH_SHORT).show()
                    openInChromeOrBrowser(context, current)
                }
            }
        } catch (_: Throwable) {
            runCatching { connection?.disconnect() }
            if (initialMime.equals("text/html", ignoreCase = true)) {
                PersuariBrowserDownloads.remove(trackerId)
                mainHandler.post {
                    onFallbackOpenUrl?.invoke(current)
                }
                return@thread
            }
            val dmId = fallbackEnqueueDownloadManager(
                context = context,
                url = current,
                fileName = initialName,
                effectiveMime = inferMimeTypeFromFileName(initialName, initialMime).takeIf { it != "*/*" },
                userAgent = userAgent,
                refererUrl = refererUrl
            )
            if (dmId != null) {
                PersuariBrowserDownloads.update(id = trackerId, status = DownloadManager.STATUS_RUNNING)
                mainHandler.post {
                    Toast.makeText(context, "Mengunduh ke Download: $initialName", Toast.LENGTH_LONG).show()
                }
            } else {
                PersuariBrowserDownloads.remove(trackerId)
                mainHandler.post {
                    Toast.makeText(context, "Mengalihkan unduhan ke Chrome...", Toast.LENGTH_SHORT).show()
                    openInChromeOrBrowser(context, current)
                }
            }
        }
    }
}

private fun enqueueWebViewDownload(
    context: Context,
    webView: WebView?,
    url: String,
    userAgent: String?,
    contentDisposition: String?,
    mimeType: String?,
    suggestedName: String? = null,
    refererOverride: String? = null
) {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return
    val mainHandler = Handler(Looper.getMainLooper())

    if (trimmed.startsWith("data:", ignoreCase = true)) {
        val parsed = parseBase64DataUrl(trimmed)
        if (parsed == null) {
            Toast.makeText(context, "Format berkas data tidak didukung untuk diunduh.", Toast.LENGTH_SHORT).show()
            return
        }
        val cleanMime = parsed.mimeType.substringBefore(';').trim().lowercase(Locale.US)
        if (cleanMime == "text/html" || cleanMime == "application/xhtml+xml") {
            return
        }
        val sniffed = detectFileTypeFromMagicBytes(parsed.bytes, minOf(parsed.bytes.size, 512))
        if (sniffed?.extension == "html") return

        val effectiveMime = sniffed?.mimeType ?: parsed.mimeType
        val guessed = suggestedName?.takeIf { it.isNotBlank() }
            ?: runCatching { URLUtil.guessFileName(trimmed, contentDisposition, effectiveMime) }.getOrNull()
        val finalName = sanitizeDownloadFileName(guessed, "persuari_file", effectiveMime)
        val trackerId = PersuariBrowserDownloads.createPending(finalName, effectiveMime)
        thread(start = true) {
            val savedUri = saveBytesToPublicDownloads(context, parsed.bytes, finalName, effectiveMime)
            if (savedUri != null) {
                PersuariBrowserDownloads.update(
                    id = trackerId,
                    status = DownloadManager.STATUS_SUCCESSFUL,
                    bytesDownloaded = parsed.bytes.size.toLong(),
                    bytesTotal = parsed.bytes.size.toLong(),
                    mimeType = inferMimeTypeFromFileName(finalName, effectiveMime),
                    localUri = savedUri,
                    context = context
                )
            } else {
                PersuariBrowserDownloads.update(id = trackerId, status = DownloadManager.STATUS_FAILED)
            }
            mainHandler.post {
                val msg = if (savedUri != null) "Tersimpan di Download: $finalName" else "Gagal menyimpan berkas unduhan."
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
        return
    }

    if (trimmed.startsWith("blob:", ignoreCase = true)) {
        val wv = webView
        if (wv == null) {
            Toast.makeText(context, "Tidak dapat membaca tautan blob untuk diunduh.", Toast.LENGTH_SHORT).show()
            return
        }
        val escapedUrl = org.json.JSONObject.quote(trimmed)
        val guessed = suggestedName?.takeIf { it.isNotBlank() }
            ?: runCatching { URLUtil.guessFileName(trimmed, contentDisposition, mimeType) }.getOrNull()
        val escapedName = org.json.JSONObject.quote(sanitizeDownloadFileName(guessed, "persuari_blob", mimeType))
        val escapedMime = org.json.JSONObject.quote(mimeType.orEmpty())
        val js = """
            (function(){
              try {
                fetch($escapedUrl).then(function(r){ return r.blob(); }).then(function(blob){
                  if (blob.type && blob.type.toLowerCase().indexOf('text/html') === 0) return;
                  var reader = new FileReader();
                  reader.onloadend = function() {
                    if (window.PersuariDownloadBridge && window.PersuariDownloadBridge.saveDataUrl) {
                      window.PersuariDownloadBridge.saveDataUrl(reader.result || '', $escapedName, blob.type || $escapedMime);
                    }
                  };
                  reader.readAsDataURL(blob);
                }).catch(function(){
                  if (window.PersuariDownloadBridge && window.PersuariDownloadBridge.onDownloadError) {
                    window.PersuariDownloadBridge.onDownloadError('Gagal mengambil data unduhan dari halaman.');
                  }
                });
              } catch(e) {
                if (window.PersuariDownloadBridge && window.PersuariDownloadBridge.onDownloadError) {
                  window.PersuariDownloadBridge.onDownloadError('Unduhan blob tidak didukung halaman ini.');
                }
              }
            })();
        """.trimIndent()
        wv.evaluateJavascript(js, null)
        Toast.makeText(context, "Menyiapkan unduhan...", Toast.LENGTH_SHORT).show()
        return
    }

    if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
        openInChromeOrBrowser(context, trimmed)
        return
    }

    val pageUrl = refererOverride?.takeIf { it.isNotBlank() } ?: runCatching { webView?.url }.getOrNull()
    downloadHttpDirectlyToPublicDownloads(
        context = context,
        startUrl = trimmed,
        suggestedName = suggestedName ?: extractFileNameFromContentDisposition(contentDisposition),
        contentDisposition = contentDisposition,
        mimeType = mimeType,
        userAgent = userAgent ?: runCatching { webView?.settings?.userAgentString }.getOrNull(),
        refererUrl = pageUrl,
        onFallbackOpenUrl = { resolvedUrl ->
            if (webView != null) {
                webView.post { webView.loadUrl(resolvedUrl) }
            }
        }
    )
}

private class PersuariDownloadBridge(
    private val context: Context,
    private val onRequestHttpDownload: (url: String, suggestedName: String, refererUrl: String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun saveDataUrl(dataUrl: String?, suggestedName: String?, mimeType: String?) {
        val raw = dataUrl.orEmpty()
        val parsed = parseBase64DataUrl(raw)
        if (parsed == null) {
            mainHandler.post {
                Toast.makeText(context, "Gagal membaca berkas unduhan dari halaman.", Toast.LENGTH_SHORT).show()
            }
            return
        }
        val effectiveMime = (mimeType?.takeIf { it.isNotBlank() } ?: parsed.mimeType).substringBefore(';').trim()
        if (effectiveMime.equals("text/html", ignoreCase = true) ||
            effectiveMime.equals("application/xhtml+xml", ignoreCase = true)
        ) {
            return
        }
        val sniffed = detectFileTypeFromMagicBytes(parsed.bytes, minOf(parsed.bytes.size, 512))
        if (sniffed?.extension == "html") return

        val resolvedMime = sniffed?.mimeType ?: effectiveMime
        val finalName = sanitizeDownloadFileName(suggestedName, "persuari_file", resolvedMime)
        val trackerId = PersuariBrowserDownloads.createPending(finalName, resolvedMime)
        thread(start = true) {
            val savedUri = saveBytesToPublicDownloads(context, parsed.bytes, finalName, resolvedMime)
            if (savedUri != null) {
                PersuariBrowserDownloads.update(
                    id = trackerId,
                    status = DownloadManager.STATUS_SUCCESSFUL,
                    bytesDownloaded = parsed.bytes.size.toLong(),
                    bytesTotal = parsed.bytes.size.toLong(),
                    mimeType = inferMimeTypeFromFileName(finalName, resolvedMime),
                    localUri = savedUri,
                    context = context
                )
            } else {
                PersuariBrowserDownloads.update(id = trackerId, status = DownloadManager.STATUS_FAILED)
            }
            mainHandler.post {
                val msg = if (savedUri != null) "Tersimpan di Download: $finalName" else "Gagal menyimpan berkas ke folder Download."
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    @JavascriptInterface
    fun downloadHttpUrl(url: String?, suggestedName: String?, refererUrl: String?) {
        val target = url?.trim().orEmpty()
        if (target.isBlank()) return
        mainHandler.post {
            onRequestHttpDownload(target, suggestedName.orEmpty(), refererUrl.orEmpty())
        }
    }

    @JavascriptInterface
    fun onDownloadError(message: String?) {
        mainHandler.post {
            Toast.makeText(context, message?.takeIf { it.isNotBlank() } ?: "Gagal mengunduh berkas.", Toast.LENGTH_SHORT).show()
        }
    }
}

private class PersuariSelectionBridge(
    private val onSelectionChanged: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onTextSelected(rawText: String?) {
        val cleaned = rawText?.trim().orEmpty()
        mainHandler.post {
            onSelectionChanged(cleaned)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
@Composable
fun KnowledgeBrowserScreen(
    initialUrl: String?,
    bookmarks: List<WebBookmarkEntity>,
    webClipNotes: List<WritingEntryEntity> = emptyList(),
    webClipFolders: List<NoteFolderEntity> = emptyList(),
    isPageSharedWithLunari: Boolean = false,
    isLiveCallActive: Boolean = false,
    onToggleShareWithLunari: (enabled: Boolean, title: String, url: String, excerpt: String) -> Unit = { _, _, _, _ -> },
    onAskLunariAboutPage: (title: String, url: String, excerpt: String) -> Unit = { _, _, _ -> },
    onSaveBookmark: (title: String, url: String, category: String, notes: String) -> Unit,
    onToggleBookmarkFavorite: (WebBookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onSavePageAsNote: (title: String, body: String, category: String) -> Unit = { _, _, _ -> },
    onSaveNewWebClip: (
        title: String,
        selectedText: String,
        sourceTitle: String,
        sourceUrl: String,
        folderId: Long?,
        coverUri: Uri?
    ) -> Unit = { title, text, srcTitle, srcUrl, _, _ ->
        onSavePageAsNote(title.ifBlank { srcTitle }, "$srcTitle\n$srcUrl\n$text", "Penjelajahan Web")
    },
    onAppendToWebClip: (
        noteId: Long,
        selectedText: String,
        sourceTitle: String,
        sourceUrl: String
    ) -> Unit = { _, _, _, _ -> },
    onCreateWebClipFolder: (name: String) -> Unit = {},
    onOpenWebClipsArchive: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val startUrl = remember(initialUrl) {
        if (!initialUrl.isNullOrBlank()) resolveBrowserInputToUrl(initialUrl) else "https://id.wikipedia.org"
    }

    var addressInput by remember { mutableStateOf(startUrl) }
    var currentUrl by remember { mutableStateOf(startUrl) }
    var lastNonAuthUrl by remember { mutableStateOf(startUrl) }
    var pageTitle by remember { mutableStateOf("Browser Pengetahuan") }
    var pageProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var showShortcutsSheet by remember { mutableStateOf(false) }
    var showDownloadsSheet by remember { mutableStateOf(false) }
    var showAdBlockerSheet by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customVideoView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var isManualLandscape by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        PersuariAdBlocker.loadIfNeeded(context)
    }
    val adBlockScope = rememberCoroutineScope()
    var adBlockEnabled by remember {
        PersuariAdBlocker.loadIfNeeded(context)
        mutableStateOf(PersuariAdBlocker.isEnabled)
    }
    var adBlockAllowlist by remember {
        mutableStateOf(PersuariAdBlocker.getAllowlistSnapshot(context))
    }
    var adBlockBlockedCount by remember { mutableIntStateOf(PersuariAdBlocker.getBlockedCount()) }
    var adBlockRuleCount by remember { mutableIntStateOf(PersuariAdBlocker.totalRuleCount()) }
    var adBlockLastUpdated by remember { mutableLongStateOf(PersuariAdBlocker.lastUpdatedMillis) }

    var customShortcuts by remember {
        mutableStateOf(BrowserShortcutsStore.loadCustomShortcuts(context))
    }
    var shortcutOrderIds by remember {
        mutableStateOf(BrowserShortcutsStore.loadShortcutOrder(context))
    }
    val allShortcuts = remember(customShortcuts, shortcutOrderIds) {
        BrowserShortcutsStore.mergeAllShortcuts(customShortcuts, shortcutOrderIds)
    }

    var blockedWebText by remember { mutableStateOf("") }
    var showWebClipSheet by remember { mutableStateOf(false) }
    var draftClipText by remember { mutableStateOf("") }

    val activity = remember(context) { context.findActivity() }
    val isPinterestMode = remember(currentUrl) { isPinterestUrl(currentUrl) }
    val isYouTubeMode = remember(currentUrl) {
        currentUrl.contains("youtube.com", ignoreCase = true) ||
            currentUrl.contains("youtu.be", ignoreCase = true)
    }
    val isBlockedGoogleAuth = remember(currentUrl) { isGoogleAuthUrl(currentUrl) }

    LaunchedEffect(customVideoView, isManualLandscape) {
        applyBrowserFullscreenOrientation(
            activity = activity,
            landscapeFullscreen = customVideoView != null || isManualLandscape
        )
    }

    DisposableEffect(activity) {
        onDispose {
            customViewCallback?.onCustomViewHidden()
            customVideoView = null
            customViewCallback = null
            applyBrowserFullscreenOrientation(activity = activity, landscapeFullscreen = false)
        }
    }

    LaunchedEffect(currentUrl) {
        if (!isGoogleAuthUrl(currentUrl)) {
            lastNonAuthUrl = currentUrl
        }
    }

    LaunchedEffect(isPinterestMode) {
        if (isPinterestMode) {
            blockedWebText = ""
            showWebClipSheet = false
            showBookmarksSheet = false
            showShortcutsSheet = false
            showDownloadsSheet = false
        }
    }

    val focusManager = LocalFocusManager.current
    val uColors = LocalUniverseColors.current

    val exitVideoFullscreen: () -> Unit = {
        customViewCallback?.onCustomViewHidden()
        customVideoView = null
        customViewCallback = null
    }

    BackHandler {
        val wv = webViewRef
        when {
            customVideoView != null -> exitVideoFullscreen()
            isManualLandscape -> isManualLandscape = false
            showDownloadsSheet -> showDownloadsSheet = false
            showAdBlockerSheet -> showAdBlockerSheet = false
            showWebClipSheet -> showWebClipSheet = false
            showShortcutsSheet -> showShortcutsSheet = false
            showBookmarksSheet -> showBookmarksSheet = false
            wv != null && wv.canGoBack() -> wv.goBack()
            else -> onBack()
        }
    }

    val navigateTo: (String) -> Unit = { input ->
        val resolved = resolveBrowserInputToUrl(input)
        addressInput = resolved
        currentUrl = resolved
        blockedWebText = ""
        showBookmarksSheet = false
        focusManager.clearFocus()
        webViewRef?.loadUrl(resolved)
    }

    val openWebClipModalWithCurrentSelection: () -> Unit = {
        if (!isPinterestMode) {
            val wv = webViewRef
            if (wv == null) {
                draftClipText = com.example.data.collections.WebClipTextFormatter.formatForReading(blockedWebText, pageTitle)
                showWebClipSheet = true
            } else {
                wv.evaluateJavascript(
                    "(function(){ try { var s = window.getSelection ? window.getSelection().toString() : ''; return s || ''; } catch(e) { return ''; } })();"
                ) { rawJson ->
                    val freshSelection = decodeJsStringResult(rawJson).ifBlank { blockedWebText }
                    draftClipText = com.example.data.collections.WebClipTextFormatter.formatForReading(freshSelection, pageTitle)
                    showWebClipSheet = true
                }
            }
        }
    }

    val isBookmarked = remember(bookmarks, currentUrl) {
        bookmarks.any { it.url.equals(currentUrl, ignoreCase = true) }
    }

    val extractPageTextAndNotify: (Boolean, Boolean) -> Unit = { enableShare, askImmediately ->
        val wv = webViewRef
        if (!enableShare) {
            onToggleShareWithLunari(false, pageTitle, currentUrl, "")
        } else {
            val fallbackText = "$pageTitle ($currentUrl)"
            onToggleShareWithLunari(true, pageTitle, currentUrl, fallbackText)
            if (wv == null) {
                if (askImmediately) {
                    onAskLunariAboutPage(pageTitle, currentUrl, fallbackText)
                }
            } else {
                wv.evaluateJavascript(
                    "(function(){ return (document.body && document.body.innerText) ? document.body.innerText.replace(/\\s+/g,' ').trim().slice(0, 2800) : ''; })();"
                ) { rawJson ->
                    val cleaned = decodeJsStringResult(rawJson).ifBlank { fallbackText }
                    onToggleShareWithLunari(true, pageTitle, currentUrl, cleaned)
                    if (askImmediately) {
                        onAskLunariAboutPage(pageTitle, currentUrl, cleaned)
                    }
                }
            }
        }
    }

    if (showBookmarkDialog) {
        var bmTitle by remember(pageTitle) { mutableStateOf(pageTitle.ifBlank { currentUrl }) }
        var bmCategory by remember { mutableStateOf("Pengetahuan") }
        var bmNotes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            containerColor = uColors.cardSurfaceSolid,
            titleContentColor = uColors.inkPrimary,
            title = { Text("Simpan Markah Pengetahuan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = bmTitle,
                        onValueChange = { bmTitle = it },
                        label = { Text("Judul Halaman") },
                        colors = universeTextFieldColors()
                    )
                    OutlinedTextField(
                        value = bmCategory,
                        onValueChange = { bmCategory = it },
                        label = { Text("Kategori (mis. Astronomi, Filsafat, Riset)") },
                        colors = universeTextFieldColors()
                    )
                    OutlinedTextField(
                        value = bmNotes,
                        onValueChange = { bmNotes = it },
                        label = { Text("Catatan singkat") },
                        minLines = 2,
                        colors = universeTextFieldColors()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveBookmark(bmTitle, currentUrl, bmCategory, bmNotes)
                        showBookmarkDialog = false
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = uColors.primary, contentColor = Color.White)
                ) { Text("Simpan Markah") }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) { Text("Batal", color = uColors.inkSecondary) }
            }
        )
    }

    if (showShortcutsSheet) {
        BrowserShortcutsManagerSheet(
            shortcuts = allShortcuts,
            hasCustomOrder = shortcutOrderIds.isNotEmpty(),
            onOpenShortcut = { url ->
                showShortcutsSheet = false
                navigateTo(url)
            },
            onAddShortcut = { label, url ->
                customShortcuts = BrowserShortcutsStore.addCustomShortcut(context, label, url)
                shortcutOrderIds = BrowserShortcutsStore.loadShortcutOrder(context)
            },
            onDeleteShortcut = { id ->
                customShortcuts = BrowserShortcutsStore.removeCustomShortcut(context, id)
                shortcutOrderIds = BrowserShortcutsStore.loadShortcutOrder(context)
            },
            onMoveShortcut = { id, delta ->
                shortcutOrderIds = BrowserShortcutsStore.moveShortcut(context, id, delta)
            },
            onResetOrder = {
                shortcutOrderIds = BrowserShortcutsStore.resetShortcutOrder(context)
            },
            onDismiss = { showShortcutsSheet = false }
        )
    }

    if (showWebClipSheet) {
        WebClipSaveSheet(
            initialSelectedText = draftClipText,
            pageTitle = pageTitle,
            pageUrl = currentUrl,
            webClipNotes = webClipNotes,
            webClipFolders = webClipFolders,
            onCreateFolder = onCreateWebClipFolder,
            onSaveNew = { title, text, folderId, coverUri ->
                onSaveNewWebClip(title, text, pageTitle, currentUrl, folderId, coverUri)
                blockedWebText = ""
                webViewRef?.evaluateJavascript(
                    "try { if (window.getSelection) window.getSelection().removeAllRanges(); } catch(e) {}",
                    null
                )
                showWebClipSheet = false
            },
            onAppendExisting = { noteId, text ->
                onAppendToWebClip(noteId, text, pageTitle, currentUrl)
                blockedWebText = ""
                webViewRef?.evaluateJavascript(
                    "try { if (window.getSelection) window.getSelection().removeAllRanges(); } catch(e) {}",
                    null
                )
                showWebClipSheet = false
            },
            onDismiss = { showWebClipSheet = false }
        )
    }

    if (showDownloadsSheet) {
        BrowserDownloadsSheet(
            currentUrl = currentUrl,
            onOpenInChrome = { targetUrl ->
                showDownloadsSheet = false
                openInChromeOrBrowser(context, targetUrl)
            },
            onOpenSystemDownloads = {
                openSystemDownloadsApp(context)
            },
            onDismiss = { showDownloadsSheet = false }
        )
    }

    if (showAdBlockerSheet) {
        val currentHost = remember(currentUrl) { PersuariAdBlocker.normalizeHost(currentUrl) }
        val isHostAllowlisted = currentHost != null && adBlockAllowlist.contains(currentHost)
        BrowserAdBlockerSheet(
            isEnabled = adBlockEnabled,
            currentHost = currentHost,
            isCurrentHostAllowlisted = isHostAllowlisted,
            allowlist = adBlockAllowlist,
            blockedCount = adBlockBlockedCount,
            totalRules = adBlockRuleCount,
            lastUpdatedMillis = adBlockLastUpdated,
            onToggleEnabled = { enabled ->
                PersuariAdBlocker.setEnabled(context, enabled)
                adBlockEnabled = enabled
                webViewRef?.reload()
            },
            onToggleCurrentHostAllowlist = {
                if (currentHost != null) {
                    PersuariAdBlocker.toggleSiteAllowlist(context, currentHost)
                    adBlockAllowlist = PersuariAdBlocker.getAllowlistSnapshot(context)
                    webViewRef?.reload()
                }
            },
            onRemoveAllowlistHost = { host ->
                PersuariAdBlocker.removeAllowlistedHost(context, host)
                adBlockAllowlist = PersuariAdBlocker.getAllowlistSnapshot(context)
            },
            onRefreshFilters = { onResult ->
                adBlockScope.launch {
                    val result = PersuariAdBlocker.refreshRemoteFilterList(context)
                    result.onSuccess { count ->
                        adBlockRuleCount = PersuariAdBlocker.totalRuleCount()
                        adBlockLastUpdated = PersuariAdBlocker.lastUpdatedMillis
                        onResult(true, "Berhasil memperbarui ($count domain tambahan)")
                    }.onFailure { err ->
                        onResult(false, "Gagal memperbarui: ${err.message ?: "periksa koneksi"}")
                    }
                }
            },
            onDismiss = { showAdBlockerSheet = false }
        )
    }

    // Crisp frosted-blue gradient framing with clean top & bottom boundaries
    val topBarGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF1E3250),
            Color(0xFF2B4368),
            Color(0xFF36537E)
        )
    )
    val bottomBarGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF33507A),
            Color(0xFF243B5E),
            Color(0xFF1B2E4A)
        )
    )
    val glassChipBg = Color(0x8E3B557D)
    val glassChipActiveBg = Color(0xC95276AB)
    val glassChipBorder = Color.White.copy(alpha = 0.34f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("knowledge_browser_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Bounded Top Bar with frosted gradient + hairline divider so webpage never hides beneath controls
            if (!isPinterestMode && customVideoView == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(topBarGradient)
                        .statusBarsPadding()
                        .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Keluar browser",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x99365076))
                                .border(0.8.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(50))
                                .padding(start = 12.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(13.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (addressInput.isEmpty()) {
                                    Text(
                                        text = "Cari atau ketik alamat web...",
                                        color = Color.White.copy(alpha = 0.58f),
                                        fontSize = 12.5.sp,
                                        maxLines = 1
                                    )
                                }
                                BasicTextField(
                                    value = addressInput,
                                    onValueChange = { addressInput = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = Color.White,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Normal
                                    ),
                                    cursorBrush = SolidColor(Color(0xFF90CDF4)),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("browser_address_input")
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { navigateTo(addressInput) },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Telusuri",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { openInChromeOrBrowser(context, currentUrl) },
                            modifier = Modifier.testTag("browser_open_chrome_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.OpenInBrowser,
                                contentDescription = "Buka di Chrome",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = { showBookmarksSheet = !showBookmarksSheet },
                            modifier = Modifier.testTag("browser_bookmarks_toggle")
                        ) {
                            Icon(
                                imageVector = if (showBookmarksSheet) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Daftar Markah",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp)
                            .testTag("browser_shortcuts_row"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrowserGlassPillChip(
                            label = if (isPageSharedWithLunari) "Konteks: Aktif" else "Bagikan ke Lunari",
                            icon = Icons.Rounded.AutoAwesome,
                            selected = isPageSharedWithLunari,
                            bg = glassChipBg,
                            selectedBg = glassChipActiveBg,
                            border = glassChipBorder,
                            onClick = { extractPageTextAndNotify(!isPageSharedWithLunari, false) }
                        )

                        val isCurrentSiteExcluded = remember(currentUrl, adBlockAllowlist) {
                            val h = PersuariAdBlocker.normalizeHost(currentUrl)
                            h != null && adBlockAllowlist.contains(h)
                        }
                        BrowserGlassPillChip(
                            label = when {
                                !adBlockEnabled -> "AdBlock: Nonaktif"
                                isCurrentSiteExcluded -> "AdBlock: Dikecualikan"
                                else -> "AdBlock: Aktif"
                            },
                            icon = Icons.Rounded.Shield,
                            selected = adBlockEnabled && !isCurrentSiteExcluded,
                            bg = glassChipBg,
                            selectedBg = glassChipActiveBg,
                            border = glassChipBorder,
                            onClick = {
                                adBlockBlockedCount = PersuariAdBlocker.getBlockedCount()
                                showAdBlockerSheet = true
                            },
                            modifier = Modifier.testTag("browser_adblocker_chip")
                        )

                        if (isYouTubeMode || isManualLandscape) {
                            BrowserGlassPillChip(
                                label = if (isManualLandscape) "Mode Potret" else "Layar Lanskap",
                                icon = Icons.Rounded.ScreenRotation,
                                selected = isManualLandscape,
                                bg = glassChipBg,
                                selectedBg = glassChipActiveBg,
                                border = glassChipBorder,
                                onClick = { isManualLandscape = !isManualLandscape },
                                modifier = Modifier.testTag("browser_landscape_toggle")
                            )
                        }

                        if (isLiveCallActive && isPageSharedWithLunari) {
                            BrowserGlassPillChip(
                                label = "Jelaskan Halaman",
                                icon = Icons.Outlined.Forum,
                                selected = true,
                                bg = glassChipBg,
                                selectedBg = glassChipActiveBg,
                                border = glassChipBorder,
                                onClick = { extractPageTextAndNotify(true, true) }
                            )
                        }

                        allShortcuts.forEach { shortcut ->
                            val chipIcon = when {
                                shortcut.url.contains("youtube", ignoreCase = true) -> Icons.Rounded.PlayCircleOutline
                                shortcut.url.contains("wikipedia", ignoreCase = true) -> Icons.Outlined.Language
                                else -> Icons.Rounded.Public
                            }
                            BrowserGlassPillChip(
                                label = shortcut.label,
                                icon = chipIcon,
                                selected = currentUrl.startsWith(shortcut.url, ignoreCase = true),
                                bg = glassChipBg,
                                selectedBg = glassChipActiveBg,
                                border = glassChipBorder,
                                onClick = {
                                    showBookmarksSheet = false
                                    navigateTo(shortcut.url)
                                },
                                modifier = Modifier.testTag("browser_shortcut_${shortcut.id}")
                            )
                        }

                        BrowserGlassPillChip(
                            label = "Pintasan",
                            icon = Icons.Rounded.Add,
                            selected = false,
                            bg = Color(0x9C355888),
                            selectedBg = glassChipActiveBg,
                            border = Color.White.copy(alpha = 0.44f),
                            onClick = { showShortcutsSheet = true },
                            modifier = Modifier.testTag("browser_manage_shortcuts_button")
                        )
                    }

                    if (isLoading && pageProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { pageProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(50)),
                            color = Color(0xFF9AD0FF),
                            trackColor = Color.White.copy(alpha = 0.16f)
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 1.dp,
                    color = Color(0xFF7CA7DB).copy(alpha = 0.45f)
                )
            }

            // 2. Full-height centered WebView viewport cleanly framed between top & bottom dividers
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.White)
            ) {
                if (showBookmarksSheet) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(uColors.bg)
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                    item {
                        Text(
                            text = "MARKAH SUMBER PENGETAHUAN (${bookmarks.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = uColors.primary
                        )
                    }
                    if (bookmarks.isEmpty()) {
                        item {
                            EmptyUniverseState(
                                icon = Icons.Outlined.BookmarkAdd,
                                title = "Belum ada halaman yang ditandai",
                                description = "Ketuk ikon markah di bilah bawah browser saat menemukan artikel atau referensi bermanfaat.",
                                actionText = "Kembali ke Halaman Web",
                                onAction = { showBookmarksSheet = false }
                            )
                        }
                    } else {
                        items(bookmarks, key = { it.id }) { bm ->
                            EditorialCard(
                                onClick = {
                                    showBookmarksSheet = false
                                    navigateTo(bm.url)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bm.category.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = uColors.primary
                                        )
                                        Text(
                                            text = bm.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = uColors.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = bm.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = uColors.inkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (bm.notes.isNotBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(bm.notes, style = MaterialTheme.typography.bodySmall, color = uColors.inkSecondary)
                                        }
                                    }
                                    IconButton(onClick = { onToggleBookmarkFavorite(bm) }) {
                                        Icon(
                                            imageVector = if (bm.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                            contentDescription = "Favorit",
                                            tint = if (bm.isFavorite) uColors.primary else uColors.inkMuted
                                        )
                                    }
                                    IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Hapus markah", tint = uColors.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        // Enable cookies & third-party cookies so modern sites work smoothly
                        runCatching {
                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)
                        }

                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(true)
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        // Clean up '; wv' marker so web apps render full mobile layouts properly
                        settings.userAgentString = settings.userAgentString
                            ?.replace("; wv", "")
                            ?.replace(Regex("Version/\\d+\\.\\d+\\s"), "")
                            ?: settings.userAgentString

                        addJavascriptInterface(
                            PersuariSelectionBridge { selected ->
                                blockedWebText = selected
                            },
                            "PersuariSelectionBridge"
                        )
                        addJavascriptInterface(
                            PersuariDownloadBridge(ctx) { downloadUrl, suggestedName, refererUrl ->
                                enqueueWebViewDownload(
                                    context = ctx,
                                    webView = this,
                                    url = downloadUrl,
                                    userAgent = settings.userAgentString,
                                    contentDisposition = null,
                                    mimeType = null,
                                    suggestedName = suggestedName,
                                    refererOverride = refererUrl
                                )
                            },
                            "PersuariDownloadBridge"
                        )

                        setDownloadListener { downloadUrl, userAgent, contentDisposition, mimetype, _ ->
                            enqueueWebViewDownload(
                                context = ctx,
                                webView = this,
                                url = downloadUrl,
                                userAgent = userAgent,
                                contentDisposition = contentDisposition,
                                mimeType = mimetype
                            )
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val reqUrl = request?.url?.toString()
                                val isMain = request?.isForMainFrame == true
                                if (PersuariAdBlocker.shouldBlockUrl(reqUrl, currentUrl, isMain)) {
                                    PersuariAdBlocker.recordBlocked()
                                    val count = PersuariAdBlocker.getBlockedCount()
                                    view?.post { adBlockBlockedCount = count }
                                    return PersuariAdBlocker.emptyBlockedResponse()
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val targetUri = request?.url ?: return false
                                val scheme = targetUri.scheme?.lowercase()
                                val targetUrl = targetUri.toString()
                                if (scheme == "blob" || scheme == "data") {
                                    enqueueWebViewDownload(
                                        context = ctx,
                                        webView = view,
                                        url = targetUrl,
                                        userAgent = view?.settings?.userAgentString,
                                        contentDisposition = null,
                                        mimeType = null
                                    )
                                    return true
                                }
                                if (scheme != "http" && scheme != "https") {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, targetUri).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        ctx.startActivity(intent)
                                    }
                                    return true
                                }
                                if (isGoogleAuthUrl(targetUrl)) {
                                    currentUrl = targetUrl
                                    addressInput = targetUrl
                                    isLoading = false
                                    return true
                                }
                                if ((request?.isForMainFrame != false) && isDirectDownloadableFileUrl(targetUrl)) {
                                    enqueueWebViewDownload(
                                        context = ctx,
                                        webView = view,
                                        url = targetUrl,
                                        userAgent = view?.settings?.userAgentString,
                                        contentDisposition = null,
                                        mimeType = null
                                    )
                                    return true
                                }
                                return false
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                blockedWebText = ""
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                    addressInput = url
                                }
                                canGoBack = view?.canGoBack() ?: false
                                canGoForward = view?.canGoForward() ?: false
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                if (!url.isNullOrBlank()) {
                                    currentUrl = url
                                    addressInput = url
                                }
                                pageTitle = view?.title?.takeIf { it.isNotBlank() } ?: pageTitle
                                canGoBack = view?.canGoBack() ?: false
                                canGoForward = view?.canGoForward() ?: false

                                view?.evaluateJavascript(
                                    """
                                    (function() {
                                      if (!window.__persuariSelectionHooked) {
                                        window.__persuariSelectionHooked = true;
                                        var notify = function() {
                                          try {
                                            var sel = window.getSelection ? window.getSelection().toString() : '';
                                            if (window.PersuariSelectionBridge && window.PersuariSelectionBridge.onTextSelected) {
                                              window.PersuariSelectionBridge.onTextSelected(sel || '');
                                            }
                                          } catch (e) {}
                                        };
                                        document.addEventListener('selectionchange', notify);
                                        document.addEventListener('touchend', function(){ setTimeout(notify, 120); });
                                        document.addEventListener('mouseup', function(){ setTimeout(notify, 80); });
                                      }
                                      if (!window.__persuariDownloadHooked) {
                                        window.__persuariDownloadHooked = true;
                                        var dlRegex = /\.(mp3|m4a|wav|flac|ogg|aac|opus|wma|mp4|mkv|webm|zip|rar|7z|pdf|epub|apk)(\?|#|$)/i;
                                        var handleAnchor = function(el, ev) {
                                          try {
                                            if (!el) return false;
                                            var rawHref = el.getAttribute('href') || '';
                                            var absHref = el.href || rawHref;
                                            var hasDlAttr = el.hasAttribute('download');
                                            var dlName = el.getAttribute('download') || '';
                                            if (!absHref) return false;
                                            if (absHref.indexOf('data:') === 0) {
                                              if (absHref.toLowerCase().indexOf('data:text/html') === 0) return false;
                                              if (ev && ev.preventDefault) ev.preventDefault();
                                              if (window.PersuariDownloadBridge && window.PersuariDownloadBridge.saveDataUrl) {
                                                window.PersuariDownloadBridge.saveDataUrl(absHref, dlName || 'persuari_file', '');
                                              }
                                              return true;
                                            }
                                            if (absHref.indexOf('blob:') === 0) {
                                              if (ev && ev.preventDefault) ev.preventDefault();
                                              fetch(absHref).then(function(r){ return r.blob(); }).then(function(blob){
                                                if (blob && blob.type && blob.type.toLowerCase().indexOf('text/html') === 0) return;
                                                var reader = new FileReader();
                                                reader.onloadend = function() {
                                                  if (window.PersuariDownloadBridge && window.PersuariDownloadBridge.saveDataUrl) {
                                                    window.PersuariDownloadBridge.saveDataUrl(reader.result || '', dlName || 'persuari_blob', (blob && blob.type) || '');
                                                  }
                                                };
                                                reader.readAsDataURL(blob);
                                              }).catch(function(){});
                                              return true;
                                            }
                                            if ((hasDlAttr || dlRegex.test(absHref)) && (absHref.indexOf('http://') === 0 || absHref.indexOf('https://') === 0)) {
                                              if (ev && ev.preventDefault) ev.preventDefault();
                                              if (window.PersuariDownloadBridge && window.PersuariDownloadBridge.downloadHttpUrl) {
                                                window.PersuariDownloadBridge.downloadHttpUrl(absHref, dlName, window.location.href || '');
                                              }
                                              return true;
                                            }
                                          } catch (e) {}
                                          return false;
                                        };
                                        document.addEventListener('click', function(ev) {
                                          var el = ev.target && ev.target.closest ? ev.target.closest('a') : null;
                                          if (el) handleAnchor(el, ev);
                                        }, true);
                                        if (window.HTMLAnchorElement && HTMLAnchorElement.prototype && HTMLAnchorElement.prototype.click) {
                                          var origClick = HTMLAnchorElement.prototype.click;
                                          HTMLAnchorElement.prototype.click = function() {
                                            if (handleAnchor(this, null)) return;
                                            return origClick.apply(this, arguments);
                                          };
                                        }
                                      }
                                    })();
                                    """.trimIndent(),
                                    null
                                )

                                if (adBlockEnabled && !PersuariAdBlocker.isSiteAllowlisted(url)) {
                                    view?.evaluateJavascript(
                                        PersuariAdBlocker.buildCosmeticFilterJs(url),
                                        null
                                    )
                                }

                                if (isPageSharedWithLunari && view != null) {
                                    view.evaluateJavascript(
                                        "(function(){ return (document.body && document.body.innerText) ? document.body.innerText.replace(/\\s+/g,' ').trim().slice(0, 2800) : ''; })();"
                                    ) { rawJson ->
                                        val cleaned = decodeJsStringResult(rawJson)
                                        onToggleShareWithLunari(true, pageTitle, currentUrl, cleaned)
                                    }
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (!title.isNullOrBlank()) pageTitle = title
                            }

                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                if (view == null) {
                                    callback?.onCustomViewHidden()
                                    return
                                }
                                customViewCallback?.onCustomViewHidden()
                                customVideoView = view
                                customViewCallback = callback
                            }

                            override fun onHideCustomView() {
                                customVideoView = null
                                customViewCallback?.onCustomViewHidden()
                                customViewCallback = null
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean {
                                val tempWebView = WebView(ctx)
                                tempWebView.setDownloadListener { dlUrl, ua, disp, mime, _ ->
                                    enqueueWebViewDownload(
                                        context = ctx,
                                        webView = view,
                                        url = dlUrl,
                                        userAgent = ua,
                                        contentDisposition = disp,
                                        mimeType = mime
                                    )
                                }
                                tempWebView.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        popupView: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val popupUrl = request?.url?.toString().orEmpty()
                                        if (popupUrl.isNotBlank()) {
                                            if (PersuariAdBlocker.shouldBlockPopupUrl(popupUrl, currentUrl)) {
                                                PersuariAdBlocker.recordBlocked()
                                                val count = PersuariAdBlocker.getBlockedCount()
                                                view?.post { adBlockBlockedCount = count }
                                                return true
                                            }
                                            when {
                                                isGoogleAuthUrl(popupUrl) -> {
                                                    currentUrl = popupUrl
                                                    addressInput = popupUrl
                                                    isLoading = false
                                                }
                                                isDirectDownloadableFileUrl(popupUrl) -> {
                                                    enqueueWebViewDownload(
                                                        context = ctx,
                                                        webView = view,
                                                        url = popupUrl,
                                                        userAgent = view?.settings?.userAgentString,
                                                        contentDisposition = null,
                                                        mimeType = null
                                                    )
                                                }
                                                else -> view?.loadUrl(popupUrl)
                                            }
                                        }
                                        return true
                                    }
                                }
                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                transport.webView = tempWebView
                                resultMsg.sendToTarget()
                                return true
                            }
                        }

                        loadUrl(startUrl)
                        webViewRef = this
                    }
                }
            )
        }

        // 2. Frosted-blue Google Sign-In helper overlay so users never get stuck on blank white accounts.google.com
        androidx.compose.animation.AnimatedVisibility(
            visible = isBlockedGoogleAuth && !showBookmarksSheet,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A2B45), Color(0xFF28436A), Color(0xFF18263D))
                        )
                    )
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xCC243957),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .testTag("google_auth_helper_card")
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color(0xFF9AD0FF),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "Login Google di Browser Utama",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Google membatasi halaman login di dalam browser aplikasi sehingga layar menjadi putih. Buka di Chrome/browser utama agar bisa login dengan aman.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.80f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = {
                                val target = if (isPinterestUrl(lastNonAuthUrl)) {
                                    "https://www.pinterest.com/login/"
                                } else {
                                    currentUrl
                                }
                                openInExternalBrowser(context, target)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF7CC4FF),
                                contentColor = Color(0xFF0A1D36)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("open_google_login_external_button")
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Buka di Chrome / Browser", fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val wv = webViewRef
                                    if (wv != null && wv.canGoBack()) {
                                        wv.goBack()
                                    } else {
                                        navigateTo(lastNonAuthUrl.ifBlank { "https://id.wikipedia.org" })
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Kembali", color = Color.White)
                            }
                            OutlinedButton(
                                onClick = { openInExternalBrowser(context, currentUrl) },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("URL Login", color = Color(0xFFBFE2FF))
                            }
                        }
                    }
                }
            }
        }

        // Ultra-minimal translucent corner controls if a Pinterest URL is visited directly
        if (isPinterestMode && !isBlockedGoogleAuth) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            val wv = webViewRef
                            if (wv != null && wv.canGoBack()) wv.goBack() else onBack()
                        }
                        .testTag("pinterest_fullscreen_back"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { openInExternalBrowser(context, currentUrl) }
                            .testTag("pinterest_open_external_browser"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.56f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInBrowser,
                                    contentDescription = "Buka Pinterest di Chrome",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { webViewRef?.reload() }
                            .testTag("pinterest_fullscreen_reload"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.56f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Muat ulang Pinterest",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating "Masukkan Catatan" prompt ONLY when user selects text inside the framed middle viewport
        androidx.compose.animation.AnimatedVisibility(
            visible = !isPinterestMode && !isBlockedGoogleAuth && blockedWebText.isNotBlank() && !showBookmarksSheet,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xEC102A43),
                border = BorderStroke(1.dp, Color(0xFF7CC4FF)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TEKS DIBLOK (${blockedWebText.length} karakter)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF90CDF4)
                        )
                        Text(
                            text = blockedWebText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = openWebClipModalWithCurrentSelection,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF7CC4FF),
                            contentColor = Color(0xFF0A192F)
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("browser_floating_insert_note_button")
                    ) {
                        Icon(Icons.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Masukkan Catatan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
            } // End middle WebView viewport Box

            // 3. Bounded Bottom Dock with hairline divider & frosted-blue gradient backdrop
            if (!isPinterestMode && customVideoView == null) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = Color(0xFF83B1E8).copy(alpha = 0.45f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bottomBarGradient)
                        .navigationBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .fillMaxWidth()
                            .shadow(
                                elevation = 12.dp,
                                shape = RoundedCornerShape(50),
                                ambientColor = Color(0xFF4F76AA),
                                spotColor = Color(0xFF1D3354)
                            )
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xEB607B9F),
                                        Color(0xEE3C567D),
                                        Color(0xF52A4064)
                                    )
                                )
                            )
                            .border(0.9.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(50))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 4.dp)
                                .testTag("browser_floating_bottom_dock"),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { webViewRef?.goBack() },
                                enabled = canGoBack && !showBookmarksSheet
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Halaman sebelumnya",
                                    tint = if (canGoBack && !showBookmarksSheet) Color.White else Color.White.copy(alpha = 0.42f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { webViewRef?.goForward() },
                                enabled = canGoForward && !showBookmarksSheet
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Halaman berikutnya",
                                    tint = if (canGoForward && !showBookmarksSheet) Color.White else Color.White.copy(alpha = 0.42f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { webViewRef?.reload() },
                                enabled = !showBookmarksSheet
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Muat ulang",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { showDownloadsSheet = true },
                                modifier = Modifier.testTag("browser_downloads_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Menu Unduhan & Chrome",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { showBookmarkDialog = true },
                                modifier = Modifier.testTag("browser_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "Tandai halaman",
                                    tint = if (isBookmarked) Color(0xFFAAD8FF) else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(Color.White.copy(alpha = 0.28f))
                            )

                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onOpenWebClipsArchive)
                                    .testTag("browser_open_web_clips_archive"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(21.dp)
                                        .border(1.4.dp, Color.White.copy(alpha = 0.92f), RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = webClipNotes.size.coerceAtMost(99).toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White
                                    )
                                }
                            }

                            IconButton(
                                onClick = openWebClipModalWithCurrentSelection,
                                modifier = Modifier.testTag("browser_save_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Masukkan Catatan",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        } // End framed Column

        // 4. Fullscreen Landscape Video Player Overlay (for YouTube & HTML5 video custom views)
        customVideoView?.let { videoView ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("browser_video_fullscreen_overlay")
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = {
                        (videoView.parent as? ViewGroup)?.removeView(videoView)
                        videoView
                    }
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .minimumInteractiveComponentSize()
                        .clickable { exitVideoFullscreen() },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.36f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Keluar layar penuh",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserGlassPillChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    bg: Color,
    selectedBg: Color,
    border: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .height(30.dp)
                .clip(RoundedCornerShape(50))
                .background(if (selected) selectedBg else bg)
                .border(0.8.dp, if (selected) Color.White.copy(alpha = 0.62f) else border, RoundedCornerShape(50))
                .padding(horizontal = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.5.sp
                    ),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserShortcutsManagerSheet(
    shortcuts: List<BrowserShortcut>,
    hasCustomOrder: Boolean,
    onOpenShortcut: (String) -> Unit,
    onAddShortcut: (label: String, url: String) -> Unit,
    onDeleteShortcut: (String) -> Unit,
    onMoveShortcut: (id: String, delta: Int) -> Unit,
    onResetOrder: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = rememberOceanPalette()
    var newLabel by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.bgBottom,
        contentColor = palette.textPrimary,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("browser_shortcuts_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PINTASAN BROWSER",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent
                    )
                    Text(
                        text = "Tambah & Atur Tata Letak",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = palette.textSecondary)
                }
            }

            // Form to create custom user shortcut
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(0.8.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Buat Pintasan Sendiri",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text("Nama pintasan (mis. Kompas, Medium)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shortcut_name_input"),
                        colors = universeTextFieldColors()
                    )
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        label = { Text("Alamat URL (mis. kompas.com)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shortcut_url_input"),
                        colors = universeTextFieldColors()
                    )
                    Button(
                        onClick = {
                            if (newLabel.isNotBlank() && newUrl.isNotBlank()) {
                                onAddShortcut(newLabel.trim(), newUrl.trim())
                                newLabel = ""
                                newUrl = ""
                            }
                        },
                        enabled = newLabel.isNotBlank() && newUrl.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.activePillBg,
                            contentColor = palette.activePillText
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("shortcut_save_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Pintasan", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Semua Pintasan (${shortcuts.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "Gunakan panah atas/bawah untuk mengubah urutan di bilah browser.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary.copy(alpha = 0.78f)
                    )
                }
                if (hasCustomOrder) {
                    TextButton(
                        onClick = onResetOrder,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("shortcut_reset_order_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset", color = palette.accent)
                    }
                }
            }

            shortcuts.forEachIndexed { index, item ->
                Surface(
                    onClick = { onOpenShortcut(item.url) },
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surface,
                    border = BorderStroke(0.6.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_manager_row_${item.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (item.url.contains("youtube", ignoreCase = true)) {
                                Icons.Rounded.PlayCircleOutline
                            } else {
                                Icons.Rounded.Public
                            },
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (!item.isCustom) {
                                    Text(
                                        text = "Bawaan",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary.copy(alpha = 0.72f)
                                    )
                                }
                            }
                            Text(
                                text = item.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onMoveShortcut(item.id, -1) },
                            enabled = index > 0,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("move_shortcut_up_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Geser ${item.label} ke kiri/atas",
                                tint = if (index > 0) palette.textPrimary else palette.textSecondary.copy(alpha = 0.28f)
                            )
                        }
                        IconButton(
                            onClick = { onMoveShortcut(item.id, 1) },
                            enabled = index < shortcuts.lastIndex,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("move_shortcut_down_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Geser ${item.label} ke kanan/bawah",
                                tint = if (index < shortcuts.lastIndex) palette.textPrimary else palette.textSecondary.copy(alpha = 0.28f)
                            )
                        }
                        if (item.isCustom) {
                            IconButton(
                                onClick = { onDeleteShortcut(item.id) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_shortcut_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Hapus pintasan",
                                    tint = Color(0xFFFF8A80)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebClipSaveSheet(
    initialSelectedText: String,
    pageTitle: String,
    pageUrl: String,
    webClipNotes: List<WritingEntryEntity>,
    webClipFolders: List<NoteFolderEntity>,
    onCreateFolder: (String) -> Unit,
    onSaveNew: (title: String, text: String, folderId: Long?, coverUri: Uri?) -> Unit,
    onAppendExisting: (noteId: Long, text: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = rememberOceanPalette()

    var modeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Buat Catatan Baru, 1 = Lanjutkan Catatan
    var clipText by remember(initialSelectedText) { mutableStateOf(initialSelectedText) }
    var newTitle by remember(pageTitle) { mutableStateOf(pageTitle.ifBlank { "Rangkuman Penjelajahan Web" }) }
    var selectedFolderId by remember { mutableStateOf<Long?>(webClipFolders.firstOrNull()?.id) }
    var filterAppendFolderId by remember { mutableStateOf<Long?>(null) } // null = semua catatan web
    var coverUri by remember { mutableStateOf<Uri?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val coverPicker = rememberSafeImagePicker(
        onImagePicked = { uri -> coverUri = uri },
        onError = { msg ->
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    )

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            title = { Text("Folder Penjelajahan Web Baru") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Nama Folder (mis. Riset Sejarah, Biologi)") },
                    singleLine = true,
                    colors = universeTextFieldColors()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            onCreateFolder(newFolderName.trim())
                            newFolderName = ""
                            showCreateFolderDialog = false
                        }
                    },
                    enabled = newFolderName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.activePillBg,
                        contentColor = palette.activePillText
                    )
                ) { Text("Buat Folder") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text("Batal", color = palette.textSecondary)
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.bgBottom,
        contentColor = palette.textPrimary,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ARSIP CATATAN PENJELAJAHAN WEB",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent
                    )
                    Text(
                        text = "Masukkan Teks ke Catatan Web",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = palette.textSecondary)
                }
            }

            // Mode switch tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val createSelected = modeTab == 0
                Surface(
                    onClick = { modeTab = 0 },
                    shape = RoundedCornerShape(14.dp),
                    color = if (createSelected) palette.activePillBg else palette.surface,
                    border = BorderStroke(1.dp, if (createSelected) palette.accent else palette.border),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("web_clip_mode_new")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Buat Catatan Baru",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (createSelected) palette.activePillText else palette.textPrimary
                        )
                    }
                }
                Surface(
                    onClick = { modeTab = 1 },
                    shape = RoundedCornerShape(14.dp),
                    color = if (!createSelected) palette.activePillBg else palette.surface,
                    border = BorderStroke(1.dp, if (!createSelected) palette.accent else palette.border),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("web_clip_mode_append")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Lanjutkan Catatan (${webClipNotes.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (!createSelected) palette.activePillText else palette.textPrimary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = clipText,
                onValueChange = { clipText = it },
                label = { Text("Teks yang diblok dari halaman web") },
                placeholder = { Text("Blok teks di halaman web atau tempel kutipan di sini...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("web_clip_text_input"),
                colors = universeTextFieldColors()
            )

            if (modeTab == 0) {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text("Judul / Catatan Tentang Apa") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("web_clip_title_input"),
                    colors = universeTextFieldColors()
                )

                // Folder Picker
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pilih Folder Penjelajahan Web",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                        TextButton(onClick = { showCreateFolderDialog = true }) {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+ Folder Baru", color = palette.accent)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UniverseTagChip(
                            label = "Tanpa Folder",
                            selected = selectedFolderId == null,
                            onClick = { selectedFolderId = null }
                        )
                        webClipFolders.forEach { folder ->
                            UniverseTagChip(
                                label = folder.name,
                                selected = selectedFolderId == folder.id,
                                onClick = { selectedFolderId = folder.id }
                            )
                        }
                    }
                }

                // Cover Photo Picker
                Surface(
                    onClick = { coverPicker.launchGallery() },
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                ) {
                    if (coverUri != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        ) {
                            BoundedAsyncImage(
                                model = coverUri,
                                contentDescription = "Sampul catatan web",
                                contentScale = ContentScale.Crop,
                                maxDecodePx = 640,
                                modifier = Modifier.fillMaxSize()
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "Ganti Sampul",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                tint = palette.accent
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tambah Sampul Foto (Opsional)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Pilih gambar dari galeri untuk sampul catatan penjelajahan ini",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { onSaveNew(newTitle, clipText, selectedFolderId, coverUri) },
                    enabled = clipText.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.activePillBg,
                        contentColor = palette.activePillText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("web_clip_confirm_save_new")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Simpan ke Arsip Catatan Web", fontWeight = FontWeight.Bold)
                }
            } else {
                // Mode 1: Lanjutkan Catatan (folder filter -> choose existing note)
                Text(
                    text = "Pilih Folder Lalu Ketuk Catatan untuk Dilanjutkan",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UniverseTagChip(
                        label = "Semua Folder",
                        selected = filterAppendFolderId == null,
                        onClick = { filterAppendFolderId = null }
                    )
                    UniverseTagChip(
                        label = "Tanpa Folder",
                        selected = filterAppendFolderId == -1L,
                        onClick = { filterAppendFolderId = -1L }
                    )
                    webClipFolders.forEach { folder ->
                        UniverseTagChip(
                            label = folder.name,
                            selected = filterAppendFolderId == folder.id,
                            onClick = { filterAppendFolderId = folder.id }
                        )
                    }
                }

                val candidateNotes = remember(webClipNotes, filterAppendFolderId) {
                    when (filterAppendFolderId) {
                        null -> webClipNotes
                        -1L -> webClipNotes.filter { it.folderId == null }
                        else -> webClipNotes.filter { it.folderId == filterAppendFolderId }
                    }
                }

                if (candidateNotes.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Belum ada catatan web di folder ini",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Buat catatan baru terlebih dahulu agar nanti bisa dilanjutkan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        candidateNotes.forEach { existingNote ->
                            val folderLabel = webClipFolders.firstOrNull { it.id == existingNote.folderId }?.name ?: "Tanpa Folder"
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (existingNote.coverImagePath.isNotBlank() && File(existingNote.coverImagePath).exists()) {
                                        LocalFileImage(
                                            path = existingNote.coverImagePath,
                                            contentDescription = existingNote.title,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (palette.isDark) OceanBlueColors.DeepSea.copy(alpha = 0.6f) else palette.accentSoft),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Outlined.TravelExplore, contentDescription = null, tint = palette.accent)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folderLabel.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accent
                                        )
                                        Text(
                                            text = existingNote.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = RichTextCodec.toPlainText(existingNote.body),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = { onAppendExisting(existingNote.id, clipText) },
                                        enabled = clipText.isNotBlank(),
                                        shape = RoundedCornerShape(50),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.activePillBg,
                                            contentColor = palette.activePillText
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("web_clip_append_note_${existingNote.id}")
                                    ) {
                                        Text("Lanjutkan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

internal fun decodeJsStringResult(rawJson: String?): String {
    if (rawJson.isNullOrBlank() || rawJson == "null") return ""
    return runCatching {
        org.json.JSONTokener("[$rawJson]").nextValue().let { arr ->
            (arr as? org.json.JSONArray)?.optString(0).orEmpty().trim()
        }
    }.getOrElse {
        rawJson.trim().removeSurrounding("\"")
    }
}

internal fun resolveBrowserInputToUrl(rawInput: String): String {
    val trimmed = rawInput.trim()
    if (trimmed.isBlank()) return "https://id.wikipedia.org"
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        return trimmed
    }
    if (!trimmed.contains(' ') && trimmed.contains('.')) {
        return "https://$trimmed"
    }
    return "https://www.google.com/search?q=${URLEncoder.encode(trimmed, "UTF-8")}"
}

internal fun isPinterestUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return false
    val host = runCatching { Uri.parse(trimmed).host.orEmpty().lowercase() }.getOrDefault("")
    return host == "pin.it" ||
        host.endsWith(".pin.it") ||
        host == "pinterest.com" ||
        host.endsWith(".pinterest.com") ||
        host.startsWith("pinterest.") ||
        host.contains(".pinterest.")
}

internal fun isGoogleAuthUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return false
    val host = runCatching { Uri.parse(trimmed).host.orEmpty().lowercase() }.getOrDefault("")
    return host.startsWith("accounts.google.") ||
        host == "accounts.youtube.com" ||
        trimmed.contains("accounts.google.com/o/oauth", ignoreCase = true)
}

internal fun openInExternalBrowser(context: Context, url: String) {
    openInChromeOrBrowser(context, url)
}

internal fun openInChromeOrBrowser(context: Context, url: String) {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return
    val chromeIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.android.chrome")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launchedChrome = runCatching { context.startActivity(chromeIntent) }
    if (launchedChrome.isSuccess) return

    val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val launched = runCatching { context.startActivity(fallback) }
    if (launched.isFailure) {
        Toast.makeText(context, "Tidak dapat membuka tautan di Chrome/browser.", Toast.LENGTH_SHORT).show()
    }
}

internal fun openSystemDownloadsApp(context: Context) {
    val candidates = listOfNotNull(
        Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(
                Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload"),
                "vnd.android.document/directory"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        context.packageManager.getLaunchIntentForPackage("com.google.android.documentsui")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        context.packageManager.getLaunchIntentForPackage("com.android.documentsui")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        context.packageManager.getLaunchIntentForPackage("com.sec.android.app.myfiles")?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    )
    for (intent in candidates) {
        if (runCatching { context.startActivity(intent) }.isSuccess) return
    }
    Toast.makeText(context, "Buka folder Download di pengelola berkas perangkatmu.", Toast.LENGTH_SHORT).show()
}

internal fun queryBrowserDownloads(context: Context): List<BrowserDownloadEntry> {
    PersuariBrowserDownloads.loadIfNeeded(context)
    val inApp = PersuariBrowserDownloads.entries
        .filter { !(it.title.equals("html_.html", ignoreCase = true) || it.mimeType.equals("text/html", ignoreCase = true)) }
        .toList()
    val systemItems = runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return@runCatching emptyList()
        val cursor: Cursor = dm.query(DownloadManager.Query()) ?: return@runCatching emptyList()
        cursor.use { c ->
            val idIdx = c.getColumnIndex(DownloadManager.COLUMN_ID)
            val titleIdx = c.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val statusIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val soFarIdx = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalIdx = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val mimeIdx = c.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
            val uriIdx = c.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
            buildList {
                while (c.moveToNext() && size < 30) {
                    val id = if (idIdx >= 0) c.getLong(idIdx) else continue
                    val title = if (titleIdx >= 0) c.getString(titleIdx).orEmpty().ifBlank { "Unduhan #$id" } else "Unduhan #$id"
                    val status = if (statusIdx >= 0) c.getInt(statusIdx) else DownloadManager.STATUS_PENDING
                    val soFar = if (soFarIdx >= 0) c.getLong(soFarIdx).coerceAtLeast(0L) else 0L
                    val total = if (totalIdx >= 0) c.getLong(totalIdx) else -1L
                    val mime = if (mimeIdx >= 0) c.getString(mimeIdx).orEmpty() else ""
                    val localUri = if (uriIdx >= 0) c.getString(uriIdx).orEmpty() else ""
                    if (title.equals("html_.html", ignoreCase = true) || mime.equals("text/html", ignoreCase = true)) continue
                    add(BrowserDownloadEntry(id, title, status, soFar, total, mime, localUri, isInAppEntry = false))
                }
            }.reversed()
        }
    }.getOrDefault(emptyList())
    return inApp + systemItems
}

internal fun openDownloadedEntry(context: Context, entry: BrowserDownloadEntry) {
    val opened = runCatching {
        val rawUri = if (!entry.isInAppEntry && entry.id > 0L) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            dm?.getUriForDownloadedFile(entry.id)
                ?: entry.localUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                ?: error("Berkas tidak ditemukan")
        } else {
            entry.localUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                ?: error("Berkas belum siap")
        }
        val contentUri = if (rawUri.scheme.equals("file", ignoreCase = true)) {
            val file = rawUri.path?.let { File(it) } ?: error("Jalur berkas tidak valid")
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } else {
            rawUri
        }
        val resolvedMime = inferMimeTypeFromFileName(entry.title, entry.mimeType)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, resolvedMime)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val directResult = runCatching { context.startActivity(viewIntent) }
        if (directResult.isFailure) {
            val chooser = Intent.createChooser(viewIntent, "Buka berkas dengan...").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        }
    }
    if (opened.isFailure) {
        Toast.makeText(context, "Membuka folder Download untuk melihat berkas...", Toast.LENGTH_SHORT).show()
        openSystemDownloadsApp(context)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun applyBrowserFullscreenOrientation(activity: Activity?, landscapeFullscreen: Boolean) {
    if (activity == null) return
    runCatching {
        activity.requestedOrientation = if (landscapeFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val window = activity.window ?: return@runCatching
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (landscapeFullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserDownloadsSheet(
    currentUrl: String,
    onOpenInChrome: (String) -> Unit,
    onOpenSystemDownloads: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = rememberOceanPalette()
    val revision = PersuariBrowserDownloads.revision
    var manualRefresh by remember { mutableIntStateOf(0) }
    val downloads = remember(revision, manualRefresh) { queryBrowserDownloads(context) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.bgBottom,
        contentColor = palette.textPrimary,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("browser_downloads_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UNDUHAN & INTEGRASI CHROME",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent
                    )
                    Text(
                        text = "Daftar Unduhan Browser",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary
                    )
                }
                IconButton(onClick = { manualRefresh++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Segarkan unduhan", tint = palette.accent)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = palette.textSecondary)
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(0.8.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Butuh unduhan berizin atau login Google di Chrome?",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onOpenInChrome(currentUrl) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.activePillBg,
                                contentColor = palette.activePillText
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("browser_downloads_open_chrome_button")
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Buka di Chrome", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onOpenSystemDownloads,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("browser_open_system_downloads_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = palette.accent, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Folder Download", fontSize = 12.sp, color = palette.textPrimary)
                        }
                    }
                }
            }

            if (downloads.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    border = BorderStroke(0.8.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada riwayat unduhan aktif. Ketuk tautan unduhan di halaman web atau gunakan 'Buka di Chrome' untuk unduhan kompleks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                downloads.forEach { entry ->
                    val extBadge = entry.title.substringAfterLast('.', "")
                        .uppercase(Locale.US)
                        .takeIf { it.length in 2..5 }
                    val sizeMb = entry.bytesDownloaded.takeIf { it > 0L }?.let { bytes ->
                        if (bytes >= 1024L * 1024L) String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
                        else "${(bytes / 1024L).coerceAtLeast(1L)} KB"
                    }
                    val metaPrefix = listOfNotNull(extBadge, sizeMb).joinToString(" • ")
                    val statusText = when (entry.status) {
                        DownloadManager.STATUS_SUCCESSFUL ->
                            if (metaPrefix.isNotBlank()) "$metaPrefix • Tersimpan di Download — Ketuk buka"
                            else "Tersimpan di Download — Ketuk untuk buka"
                        DownloadManager.STATUS_RUNNING -> "Sedang mengunduh..."
                        DownloadManager.STATUS_PAUSED -> "Dijeda"
                        DownloadManager.STATUS_FAILED -> "Gagal — Coba via Chrome"
                        else -> "Menunggu..."
                    }
                    Surface(
                        onClick = { openDownloadedEntry(context, entry) },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(0.7.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserAdBlockerSheet(
    isEnabled: Boolean,
    currentHost: String?,
    isCurrentHostAllowlisted: Boolean,
    allowlist: List<String>,
    blockedCount: Int,
    totalRules: Int,
    lastUpdatedMillis: Long,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleCurrentHostAllowlist: () -> Unit,
    onRemoveAllowlistHost: (String) -> Unit,
    onRefreshFilters: ((Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = rememberOceanPalette()
    val uColors = LocalUniverseColors.current
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurfaceSolid,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .testTag("browser_adblocker_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isEnabled) uColors.primary.copy(alpha = 0.16f) else palette.glassSurface,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (isEnabled) uColors.primary else palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Ad Blocker Persuari",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (isEnabled) "Status: Aktif • $blockedCount diblokir sesi ini" else "Status: Nonaktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEnabled) uColors.primary else palette.textSecondary
                        )
                    }
                }
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("browser_adblocker_toggle")
                )
            }

            if (currentHost != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.glassSurface,
                    border = BorderStroke(0.8.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentHost,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isCurrentHostAllowlisted) {
                                    "Dikecualikan — iklan tidak diblokir di situs ini"
                                } else {
                                    "Dilindungi oleh filter iklan & pelacak"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onToggleCurrentHostAllowlist,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.8.dp, uColors.primary.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("browser_adblocker_allowlist_current")
                        ) {
                            Text(
                                text = if (isCurrentHostAllowlisted) "Aktifkan" else "Kecualikan",
                                style = MaterialTheme.typography.labelMedium,
                                color = uColors.primary
                            )
                        }
                    }
                }
            }

            // Updatable Filter Controls
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.glassSurface,
                border = BorderStroke(0.8.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daftar Filter Ringan ($totalRules domain)",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            val updatedText = if (lastUpdatedMillis > 0L) {
                                val fmt = java.text.SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
                                "Terakhir diperbarui: ${fmt.format(java.util.Date(lastUpdatedMillis))}"
                            } else {
                                "Menggunakan filter bawaan ringan"
                            }
                            Text(
                                text = refreshMessage ?: updatedText,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (!isRefreshing) {
                                    isRefreshing = true
                                    refreshMessage = "Memperbarui filter..."
                                    onRefreshFilters { _, msg ->
                                        isRefreshing = false
                                        refreshMessage = msg
                                    }
                                }
                            },
                            enabled = !isRefreshing,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = uColors.primary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("browser_adblocker_refresh_button")
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Text("Perbarui", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Text(
                        text = "Catatan YouTube: banner iklan & tombol lewati iklan otomatis diaktifkan dengan aman. Beberapa iklan video sisi-server YouTube tetap dapat muncul karena batasan Android WebView agar pemutaran dan login tidak terganggu.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary.copy(alpha = 0.85f)
                    )
                }
            }

            if (allowlist.isNotEmpty()) {
                Text(
                    text = "Situs Dikecualikan (${allowlist.size})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                allowlist.forEach { host ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.glassSurface,
                        border = BorderStroke(0.6.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = host,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onRemoveAllowlistHost(host) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Hapus pengecualian $host",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

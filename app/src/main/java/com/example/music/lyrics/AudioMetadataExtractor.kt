package com.example.music.lyrics

import android.media.MediaMetadataRetriever
import com.example.data.local.MediaItemEntity
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Locale

data class ResolvedTrackMetadata(
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Int,
    val signature: String
)

object AudioMetadataExtractor {

    private const val MAX_TAG_SCAN_BYTES = 1024 * 1024 // 1 MB bound for safe header parsing
    private const val MAX_LRC_SIDECAR_BYTES = 512 * 1024 // 512 KB cap for .lrc sidecar files

    private val PLACEHOLDER_ARTISTS = setOf(
        "",
        "arsip musik pribadi",
        "arsip audio",
        "unknown artist",
        "<unknown>",
        "unknown"
    )

    private val EXTENSION_SUFFIX_REGEX = Regex("""\.(mp3|m4a|wav|flac|ogg|aac|opus|wma|mp4|webm)$""", RegexOption.IGNORE_CASE)
    private val TRACK_NUM_PREFIX_REGEX = Regex("""^\d{1,3}\s*[.\-_]\s+""")
    private val NOISE_BRACKET_REGEX = Regex(
        """(\[[^\]]*(?:official|audio|video|lyric|lyrics|visualizer|mv|hd|hq|320|kbps|mp3|flac)[^\]]*]|\([^)]*(?:official|audio|video|lyric|lyrics|visualizer|mv|hd|hq|320|kbps)[^)]*\))""",
        RegexOption.IGNORE_CASE
    )
    private val SYNCED_TIMESTAMP_CHECK_REGEX = Regex("""\[\d{1,3}:\d{2}(?:[.:]\d{1,3})?]""")

    fun extract(track: MediaItemEntity, durationHintMs: Long = 0L): ResolvedTrackMetadata {
        var embeddedTitle = ""
        var embeddedArtist = ""
        var embeddedAlbum = ""
        var durationMs = durationHintMs.coerceAtLeast(0L)

        val file = track.filePath.takeIf { it.isNotBlank() }?.let(::File)
        if (file != null && file.exists() && file.canRead() && file.length() > 0L) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                embeddedTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
                embeddedArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty().trim()
                if (embeddedArtist.isBlank()) {
                    embeddedArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST).orEmpty().trim()
                }
                embeddedAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty().trim()
                val parsedDur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                if (parsedDur > 0L) {
                    durationMs = parsedDur
                }
            } catch (_: Throwable) {
                // Ignore corrupt or unsupported file tag headers gracefully
            } finally {
                runCatching { retriever.release() }
            }
        }

        val entityTitle = cleanTitleOrFileStem(track.title)
        val fileStemTitle = file?.name?.let(::cleanTitleOrFileStem).orEmpty()
        val rawArtist = track.description.trim()

        var finalTitle = when {
            embeddedTitle.isNotBlank() && !isGenericTitle(embeddedTitle) -> cleanTitleOrFileStem(embeddedTitle)
            entityTitle.isNotBlank() -> entityTitle
            else -> fileStemTitle
        }

        var finalArtist = when {
            rawArtist.lowercase() !in PLACEHOLDER_ARTISTS -> rawArtist
            embeddedArtist.lowercase() !in PLACEHOLDER_ARTISTS -> embeddedArtist
            else -> ""
        }

        // Handle "Artist - Title" patterns commonly found in local MP3 filenames or titles
        if (finalArtist.isBlank() && finalTitle.contains(" - ")) {
            val parts = finalTitle.split(" - ", limit = 2)
            val candidateArtist = parts.getOrNull(0).orEmpty().trim()
            val candidateTitle = parts.getOrNull(1).orEmpty().trim()
            if (candidateArtist.isNotBlank() && candidateTitle.isNotBlank()) {
                finalArtist = candidateArtist
                finalTitle = candidateTitle
            }
        } else if (finalTitle.contains(" - ") && finalArtist.isNotBlank()) {
            val parts = finalTitle.split(" - ", limit = 2)
            val left = parts.getOrNull(0).orEmpty().trim()
            val right = parts.getOrNull(1).orEmpty().trim()
            if (left.equals(finalArtist, ignoreCase = true) && right.isNotBlank()) {
                finalTitle = right
            } else if (right.equals(finalArtist, ignoreCase = true) && left.isNotBlank()) {
                finalTitle = left
            }
        }

        finalTitle = cleanNoise(finalTitle)
        finalArtist = cleanNoise(finalArtist)
        val durationSeconds = if (durationMs > 0L) (durationMs / 1000L).toInt() else 0
        val signature = buildSignature(track.id, finalTitle, finalArtist, track.filePath)

        return ResolvedTrackMetadata(
            title = finalTitle.ifBlank { entityTitle.ifBlank { "Unknown" } },
            artist = finalArtist,
            album = embeddedAlbum,
            durationSeconds = durationSeconds,
            signature = signature
        )
    }

    /**
     * Approach 1A: Ultra-fast local extraction (<5ms) from:
     * 1) Sidecar `.lrc` / `.txt` lyric file next to audio file
     * 2) Embedded audio file metadata tags: ID3v2 USLT/SYLT (MP3), MP4 `©lyr` (M4A/MP4), FLAC/OGG Vorbis `LYRICS`
     */
    fun extractLocalLyrics(
        track: MediaItemEntity,
        metadata: ResolvedTrackMetadata
    ): LrcLibRecord? {
        val file = track.filePath.takeIf { it.isNotBlank() }?.let(::File) ?: return null
        if (!file.exists() || !file.canRead() || file.length() <= 0L) return null

        // 1) Sidecar .lrc next to audio file
        findSidecarLrcRecord(file, metadata)?.let { return it }

        // 2) Embedded lyrics tag inside audio container
        val ext = file.extension.lowercase(Locale.US)
        val rawEmbedded = when (ext) {
            "mp3" -> extractId3v2Lyrics(file)
            "m4a", "mp4", "aac" -> extractMp4Lyrics(file)
            "flac" -> extractFlacVorbisLyrics(file)
            "ogg", "opus" -> extractVorbisTextScanLyrics(file)
            else -> extractId3v2Lyrics(file) ?: extractMp4Lyrics(file)
        }?.trim().orEmpty()

        if (rawEmbedded.isBlank()) return null

        val isSynced = SYNCED_TIMESTAMP_CHECK_REGEX.containsMatchIn(rawEmbedded)
        val parsedCheck = if (isSynced) LrcParser.parse(rawEmbedded, "") else LrcParser.parse("", rawEmbedded)
        if (parsedCheck.isEmpty) return null

        return LrcLibRecord(
            trackName = metadata.title,
            artistName = metadata.artist,
            albumName = metadata.album,
            durationSeconds = metadata.durationSeconds,
            syncedLyrics = if (isSynced) rawEmbedded else "",
            plainLyrics = if (isSynced) parsedCheck.plainLines.joinToString("\n") else rawEmbedded
        )
    }

    private fun findSidecarLrcRecord(audioFile: File, metadata: ResolvedTrackMetadata): LrcLibRecord? {
        val parent = audioFile.parentFile ?: return null
        val stem = audioFile.nameWithoutExtension
        val candidates = listOf(
            File(parent, "$stem.lrc"),
            File(parent, "$stem.LRC")
        )
        for (lrcFile in candidates) {
            if (lrcFile.exists() && lrcFile.canRead() && lrcFile.length() in 1L..MAX_LRC_SIDECAR_BYTES) {
                val raw = runCatching { lrcFile.readText(StandardCharsets.UTF_8) }.getOrNull()?.trim().orEmpty()
                if (raw.isBlank()) continue
                val isSynced = SYNCED_TIMESTAMP_CHECK_REGEX.containsMatchIn(raw)
                val parsed = if (isSynced) LrcParser.parse(raw, "") else LrcParser.parse("", raw)
                if (!parsed.isEmpty) {
                    return LrcLibRecord(
                        trackName = metadata.title,
                        artistName = metadata.artist,
                        albumName = metadata.album,
                        durationSeconds = metadata.durationSeconds,
                        syncedLyrics = if (isSynced) raw else "",
                        plainLyrics = if (isSynced) parsed.plainLines.joinToString("\n") else raw
                    )
                }
            }
        }
        return null
    }

    internal fun extractId3v2Lyrics(file: File): String? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            if (raf.length() < 10) return null
            val header = ByteArray(10)
            raf.readFully(header)
            if (header[0].toInt() != 'I'.code || header[1].toInt() != 'D'.code || header[2].toInt() != '3'.code) {
                return null
            }
            val majorVersion = header[3].toInt() and 0xFF
            val flags = header[5].toInt() and 0xFF
            val tagSize = decodeSynchsafeInt(header, 6)
            if (tagSize <= 0 || tagSize > MAX_TAG_SCAN_BYTES * 2) return null

            val payloadLen = tagSize.coerceAtMost((raf.length() - 10L).toInt())
            val payload = ByteArray(payloadLen)
            raf.readFully(payload)

            var pos = 0
            // Skip extended header if flag bit 6 is set
            if ((flags and 0x40) != 0 && payloadLen >= 4) {
                val extSize = if (majorVersion >= 4) decodeSynchsafeInt(payload, 0) else decodeBigEndianInt(payload, 0)
                pos += if (majorVersion >= 4) extSize else (extSize + 4)
            }

            var firstUslt: String? = null
            var firstSylt: String? = null

            while (pos + 10 <= payloadLen) {
                if (payload[pos].toInt() == 0) break // Padding
                val frameId = String(payload, pos, 4, StandardCharsets.US_ASCII)
                val frameSize = if (majorVersion >= 4) {
                    decodeSynchsafeInt(payload, pos + 4)
                } else {
                    decodeBigEndianInt(payload, pos + 4)
                }
                pos += 10
                if (frameSize <= 0 || pos + frameSize > payloadLen) break

                if (frameId == "USLT" && firstUslt == null) {
                    firstUslt = parseUsltFrame(payload, pos, frameSize)
                } else if (frameId == "SYLT" && firstSylt == null) {
                    firstSylt = parseSyltFrame(payload, pos, frameSize)
                }
                pos += frameSize
            }
            firstSylt?.takeIf { it.isNotBlank() } ?: firstUslt?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    private fun parseUsltFrame(data: ByteArray, offset: Int, length: Int): String? {
        if (length <= 4) return null
        val encodingByte = data[offset].toInt() and 0xFF
        val charset = id3Charset(encodingByte)
        val isTwoByteNull = encodingByte == 1 || encodingByte == 2
        // Skip encoding(1) + language(3) -> descriptor starts at offset + 4
        var idx = offset + 4
        val end = offset + length
        if (isTwoByteNull) {
            while (idx + 1 < end && !(data[idx].toInt() == 0 && data[idx + 1].toInt() == 0)) {
                idx += 2
            }
            idx += 2
        } else {
            while (idx < end && data[idx].toInt() != 0) {
                idx++
            }
            idx += 1
        }
        if (idx >= end) return null
        return decodeId3Text(data, idx, end - idx, charset, encodingByte).trim().ifBlank { null }
    }

    private fun parseSyltFrame(data: ByteArray, offset: Int, length: Int): String? {
        if (length <= 6) return null
        val encodingByte = data[offset].toInt() and 0xFF
        val timestampFormat = data[offset + 4].toInt() and 0xFF
        if (timestampFormat != 2) return null // 2 = milliseconds
        val charset = id3Charset(encodingByte)
        val isTwoByteNull = encodingByte == 1 || encodingByte == 2

        var idx = offset + 6 // encoding(1) + lang(3) + timestampFormat(1) + contentType(1)
        val end = offset + length
        // Skip content descriptor
        if (isTwoByteNull) {
            while (idx + 1 < end && !(data[idx].toInt() == 0 && data[idx + 1].toInt() == 0)) idx += 2
            idx += 2
        } else {
            while (idx < end && data[idx].toInt() != 0) idx++
            idx += 1
        }

        val lines = StringBuilder()
        while (idx < end) {
            val textStart = idx
            if (isTwoByteNull) {
                while (idx + 1 < end && !(data[idx].toInt() == 0 && data[idx + 1].toInt() == 0)) idx += 2
                val textEnd = idx
                idx += 2
                if (idx + 4 > end) break
                val timeMs = decodeBigEndianInt(data, idx).toLong() and 0xFFFFFFFFL
                idx += 4
                val text = decodeId3Text(data, textStart, textEnd - textStart, charset, encodingByte).replace("\r", "").trim()
                if (text.isNotBlank()) {
                    lines.append(formatLrcTimestamp(timeMs)).append(text).append('\n')
                }
            } else {
                while (idx < end && data[idx].toInt() != 0) idx++
                val textEnd = idx
                idx += 1
                if (idx + 4 > end) break
                val timeMs = decodeBigEndianInt(data, idx).toLong() and 0xFFFFFFFFL
                idx += 4
                val text = decodeId3Text(data, textStart, textEnd - textStart, charset, encodingByte).replace("\r", "").trim()
                if (text.isNotBlank()) {
                    lines.append(formatLrcTimestamp(timeMs)).append(text).append('\n')
                }
            }
        }
        return lines.toString().trim().ifBlank { null }
    }

    private fun extractMp4Lyrics(file: File): String? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            findMp4BoxLyrics(raf, 0L, raf.length())
        }
    }.getOrNull()

    private fun findMp4BoxLyrics(raf: RandomAccessFile, start: Long, end: Long): String? {
        var pos = start
        val header = ByteArray(8)
        while (pos + 8 <= end) {
            raf.seek(pos)
            raf.readFully(header)
            var size = decodeBigEndianUInt32(header, 0)
            val boxTypeBytes = header.copyOfRange(4, 8)
            var headerSize = 8L
            if (size == 1L && pos + 16 <= end) {
                val ext = ByteArray(8)
                raf.readFully(ext)
                size = ByteBuffer.wrap(ext).long
                headerSize = 16L
            } else if (size == 0L) {
                size = end - pos
            }
            if (size < headerSize || pos + size > end) break

            val boxType = String(boxTypeBytes, StandardCharsets.ISO_8859_1)
            val contentStart = pos + headerSize
            val contentEnd = pos + size

            when {
                boxType == "moov" || boxType == "udta" || boxType == "ilst" -> {
                    findMp4BoxLyrics(raf, contentStart, contentEnd)?.let { return it }
                }
                boxType == "meta" -> {
                    // MP4 `meta` box has 4-byte version/flags before child boxes
                    if (contentStart + 4 <= contentEnd) {
                        findMp4BoxLyrics(raf, contentStart + 4, contentEnd)?.let { return it }
                    }
                }
                boxTypeBytes[0] == 0xA9.toByte() &&
                    boxTypeBytes[1] == 'l'.code.toByte() &&
                    boxTypeBytes[2] == 'y'.code.toByte() &&
                    boxTypeBytes[3] == 'r'.code.toByte() -> {
                    return readMp4DataAtomText(raf, contentStart, contentEnd)
                }
            }
            pos = contentEnd
        }
        return null
    }

    private fun readMp4DataAtomText(raf: RandomAccessFile, start: Long, end: Long): String? {
        var pos = start
        val header = ByteArray(8)
        while (pos + 8 <= end) {
            raf.seek(pos)
            raf.readFully(header)
            val size = decodeBigEndianUInt32(header, 0)
            val type = String(header, 4, 4, StandardCharsets.US_ASCII)
            if (size < 8 || pos + size > end) break
            if (type == "data" && size > 16) {
                // data atom: 4-byte type/indicator + 4-byte locale + UTF-8 payload
                val textLen = (size - 16L).coerceAtMost(MAX_TAG_SCAN_BYTES.toLong()).toInt()
                raf.seek(pos + 16L)
                val buf = ByteArray(textLen)
                raf.readFully(buf)
                return String(buf, StandardCharsets.UTF_8).trim().ifBlank { null }
            }
            pos += size
        }
        return null
    }

    private fun extractFlacVorbisLyrics(file: File): String? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            if (raf.length() < 8) return null
            val magic = ByteArray(4)
            raf.readFully(magic)
            if (String(magic, StandardCharsets.US_ASCII) != "fLaC") return null
            var isLast = false
            while (!isLast && raf.filePointer + 4 <= raf.length()) {
                val blockHeader = ByteArray(4)
                raf.readFully(blockHeader)
                val first = blockHeader[0].toInt() and 0xFF
                isLast = (first and 0x80) != 0
                val blockType = first and 0x7F
                val blockLen = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                    ((blockHeader[2].toInt() and 0xFF) shl 8) or
                    (blockHeader[3].toInt() and 0xFF)
                if (blockType == 4 && blockLen in 8..MAX_TAG_SCAN_BYTES) {
                    val buf = ByteArray(blockLen)
                    raf.readFully(buf)
                    return parseVorbisCommentBuffer(buf)
                } else {
                    raf.seek(raf.filePointer + blockLen)
                }
            }
            null
        }
    }.getOrNull()

    private fun extractVorbisTextScanLyrics(file: File): String? = runCatching {
        RandomAccessFile(file, "r").use { raf ->
            val readLen = raf.length().coerceAtMost(128 * 1024L).toInt()
            val buf = ByteArray(readLen)
            raf.readFully(buf)
            val latin = String(buf, StandardCharsets.ISO_8859_1)
            val idx = latin.indexOf("LYRICS=", ignoreCase = true)
                .takeIf { it >= 0 } ?: latin.indexOf("UNSYNCEDLYRICS=", ignoreCase = true)
            if (idx >= 4) {
                val lenOffset = idx - 4
                val commentLen = decodeLittleEndianInt(buf, lenOffset)
                if (commentLen in 8..MAX_TAG_SCAN_BYTES && idx + commentLen <= buf.size) {
                    val full = String(buf, idx, commentLen, StandardCharsets.UTF_8)
                    return full.substringAfter('=', "").trim().ifBlank { null }
                }
            }
            null
        }
    }.getOrNull()

    private fun parseVorbisCommentBuffer(buf: ByteArray): String? {
        if (buf.size < 8) return null
        var pos = 0
        val vendorLen = decodeLittleEndianInt(buf, pos)
        pos += 4 + vendorLen.coerceAtLeast(0)
        if (pos + 4 > buf.size) return null
        val commentCount = decodeLittleEndianInt(buf, pos).coerceAtMost(512)
        pos += 4
        for (i in 0 until commentCount) {
            if (pos + 4 > buf.size) break
            val len = decodeLittleEndianInt(buf, pos)
            pos += 4
            if (len < 0 || pos + len > buf.size) break
            val comment = String(buf, pos, len, StandardCharsets.UTF_8)
            pos += len
            val eq = comment.indexOf('=')
            if (eq > 0) {
                val key = comment.substring(0, eq).uppercase(Locale.US)
                if (key == "LYRICS" || key == "UNSYNCEDLYRICS" || key == "SYNCEDLYRICS") {
                    return comment.substring(eq + 1).trim().ifBlank { null }
                }
            }
        }
        return null
    }

    private fun formatLrcTimestamp(timeMs: Long): String {
        val safe = timeMs.coerceAtLeast(0L)
        val minutes = safe / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val centis = (safe % 1_000L) / 10L
        return String.format(Locale.US, "[%02d:%02d.%02d]", minutes, seconds, centis)
    }

    private fun id3Charset(encodingByte: Int): Charset = when (encodingByte) {
        1 -> StandardCharsets.UTF_16
        2 -> StandardCharsets.UTF_16BE
        3 -> StandardCharsets.UTF_8
        else -> StandardCharsets.ISO_8859_1
    }

    private fun decodeId3Text(
        data: ByteArray,
        offset: Int,
        length: Int,
        charset: Charset,
        encodingByte: Int
    ): String {
        if (length <= 0) return ""
        val decoded = if (encodingByte == 1 && length >= 2) {
            String(data, offset, length, StandardCharsets.UTF_16)
        } else {
            String(data, offset, length, charset)
        }
        return decoded.trimStart('\uFEFF').trimEnd('\u0000')
    }

    private fun decodeSynchsafeInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)
    }

    private fun decodeBigEndianInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }

    private fun decodeBigEndianUInt32(bytes: ByteArray, offset: Int): Long {
        return ((bytes[offset].toLong() and 0xFFL) shl 24) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 8) or
            (bytes[offset + 3].toLong() and 0xFFL)
    }

    private fun decodeLittleEndianInt(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    fun buildSignature(trackId: Long, title: String, artist: String, filePath: String): String {
        val normTitle = LrcParser.normalizeQueryToken(title)
        val normArtist = LrcParser.normalizeQueryToken(artist)
        val pathKey = filePath.substringAfterLast('/').lowercase()
        return "$trackId|$normTitle|$normArtist|$pathKey"
    }

    private fun isGenericTitle(value: String): Boolean {
        val lower = value.trim().lowercase()
        return lower.isBlank() || lower == "track" || lower == "audio" || lower == "untitled" || lower == "trek tanpa judul"
    }

    private fun cleanTitleOrFileStem(raw: String): String {
        val withoutExt = EXTENSION_SUFFIX_REGEX.replace(raw.trim(), "")
        val withoutPrefix = TRACK_NUM_PREFIX_REGEX.replace(withoutExt, "")
        return cleanNoise(withoutPrefix).replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
    }

    private fun cleanNoise(raw: String): String {
        return NOISE_BRACKET_REGEX.replace(raw, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}

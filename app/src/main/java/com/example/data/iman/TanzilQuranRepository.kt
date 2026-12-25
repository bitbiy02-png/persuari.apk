package com.example.data.iman

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Verbatim Tanzil Project Uthmani text loader & verifier.
 *
 * Strict integrity guarantees:
 * - NEVER generates, edits, paraphrases, or normalizes Arabic Quran text.
 * - Verifies all 114 surahs and 6,236 verses before accepting any file.
 * - Stores verified copy locally in app-private storage for offline reading.
 * - Preserves Tanzil attribution, CC BY 3.0 copyright header, and source URL.
 */
object TanzilQuranRepository {
    const val TANZIL_DOWNLOAD_PAGE_URL = "https://tanzil.net/download/"
    const val TANZIL_HOME_URL = "https://tanzil.net"
    const val TANZIL_UTHMANI_ENDPOINT =
        "https://tanzil.net/pub/download/index.php?quranType=uthmani&outType=txt-2&agree=true"
    const val TANZIL_ID_TRANSLATION_ENDPOINT =
        "https://tanzil.net/trans/id.indonesian"

    const val MUSHAF_EDITION_LABEL = "Teks Utsmani — Tanzil Project (114 surah, 6.236 ayat)"
    const val DEFAULT_COPYRIGHT_NOTICE =
        "Sumber: Tanzil Project (https://tanzil.net) — Lisensi Creative Commons Attribution 3.0 (CC BY 3.0). " +
            "Salinan teks Utsmani ditampilkan apa adanya tanpa perubahan huruf, harakat, tanda baca, atau urutan ayat."

    private const val DIR_NAME = "quran"
    private const val UTHMANI_FILENAME = "quran-uthmani.txt"
    private const val TRANSLATION_FILENAME = "id.indonesian.txt"
    private const val ASSET_UTHMANI_PATH = "quran/quran-uthmani.txt"
    private const val ASSET_TRANSLATION_PATH = "quran/id.indonesian.txt"

    private fun quranDir(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }
    private fun uthmaniFile(context: Context): File = File(quranDir(context), UTHMANI_FILENAME)
    private fun translationFile(context: Context): File = File(quranDir(context), TRANSLATION_FILENAME)

    suspend fun loadDataset(context: Context): QuranDatasetState = withContext(Dispatchers.IO) {
        val bundledRaw = runCatching {
            context.assets.open(ASSET_UTHMANI_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()

        val localFile = uthmaniFile(context)
        val rawText: String
        val sourceLabel: String
        when {
            !bundledRaw.isNullOrBlank() -> {
                rawText = bundledRaw
                sourceLabel = "Bundled Offline • Tanzil Utsmani"
            }
            localFile.exists() && localFile.length() > 0L -> {
                rawText = localFile.readText(Charsets.UTF_8)
                sourceLabel = "Lokal Terverifikasi • Tanzil Utsmani"
            }
            else -> {
                return@withContext QuranDatasetState.NotAvailable(
                    "Data teks Al-Qur'an Utsmani dari Tanzil Project belum tersimpan di perangkat. " +
                        "Persuari tidak menghasilkan atau mengganti teks Al-Qur'an dengan AI. " +
                        "Silakan unduh atau impor berkas resmi quran-uthmani.txt dari tanzil.net."
                )
            }
        }

        val translationRaw = runCatching {
            context.assets.open(ASSET_TRANSLATION_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull() ?: runCatching {
            translationFile(context).takeIf { it.exists() && it.length() > 0L }?.readText(Charsets.UTF_8)
        }.getOrNull()

        verifyAndParse(rawText = rawText, translationRaw = translationRaw, sourceLabel = sourceLabel)
    }

    /**
     * Strictly verifies pipe-delimited Tanzil plain text (surah|ayah|text) verbatim.
     * Leaves Arabic strings untouched (no trim/replace/normalization on verse content).
     */
    fun verifyAndParse(
        rawText: String,
        translationRaw: String? = null,
        sourceLabel: String = "Tanzil Utsmani"
    ): QuranDatasetState {
        if (rawText.isBlank()) {
            return QuranDatasetState.IntegrityError("Berkas teks Al-Qur'an kosong.")
        }

        val headerLines = mutableListOf<String>()
        val versesBySurah = LinkedHashMap<Int, MutableList<QuranAyah>>()
        var verseCount = 0

        val lines = rawText.split('\n')
        for (rawLine in lines) {
            val line = rawLine.trimEnd('\r')
            if (line.isEmpty()) continue
            if (line.startsWith("#")) {
                headerLines += line.removePrefix("#").trim()
                continue
            }
            val firstSep = line.indexOf('|')
            if (firstSep <= 0) {
                return QuranDatasetState.IntegrityError(
                    "Format baris tidak sesuai standar Tanzil (harus surah|ayat|teks)."
                )
            }
            val secondSep = line.indexOf('|', firstSep + 1)
            if (secondSep <= firstSep + 1) {
                return QuranDatasetState.IntegrityError(
                    "Format nomor ayat tidak sesuai standar Tanzil (surah|ayat|teks)."
                )
            }
            val surah = line.substring(0, firstSep).toIntOrNull()
            val ayah = line.substring(firstSep + 1, secondSep).toIntOrNull()
            // Preserve exact verbatim Arabic text after second pipe
            val text = line.substring(secondSep + 1)
            if (surah == null || ayah == null || surah !in 1..QuranSurahCatalog.TOTAL_SURAHS || ayah < 1 || text.isEmpty()) {
                return QuranDatasetState.IntegrityError(
                    "Ditemukan data surah/ayat tidak valid pada berkas teks."
                )
            }
            val bucket = versesBySurah.getOrPut(surah) { mutableListOf() }
            if (bucket.size + 1 != ayah) {
                return QuranDatasetState.IntegrityError(
                    "Urutan ayat pada surah $surah tidak utuh atau terpotong (ditemukan ayat $ayah, seharusnya ${bucket.size + 1})."
                )
            }
            bucket += QuranAyah(surah = surah, ayah = ayah, text = text)
            verseCount++
        }

        if (versesBySurah.size != QuranSurahCatalog.TOTAL_SURAHS || verseCount != QuranSurahCatalog.TOTAL_VERSES) {
            return QuranDatasetState.IntegrityError(
                "Integritas tidak lengkap: ditemukan ${versesBySurah.size} surah dan $verseCount ayat " +
                    "(standar lengkap Tanzil adalah 114 surah dan 6.236 ayat)."
            )
        }

        for (meta in QuranSurahCatalog.surahs) {
            val actualCount = versesBySurah[meta.number]?.size ?: 0
            if (actualCount != meta.ayahCount) {
                return QuranDatasetState.IntegrityError(
                    "Jumlah ayat pada Surah ${meta.latinName} ($actualCount) tidak cocok dengan standar mushaf (${meta.ayahCount})."
                )
            }
        }

        val translationsBySurah = parseTranslationVerbatim(translationRaw)
        val sha = sha256Hex(rawText.toByteArray(Charsets.UTF_8)).take(12)
        val copyrightNotice = headerLines
            .takeIf { it.isNotEmpty() }
            ?.joinToString("\n")
            ?.takeIf { it.contains("Tanzil", ignoreCase = true) }
            ?: DEFAULT_COPYRIGHT_NOTICE

        return QuranDatasetState.Ready(
            versesBySurah = versesBySurah,
            translationsBySurah = translationsBySurah,
            totalVerses = verseCount,
            sourceLabel = sourceLabel,
            sha256Short = sha,
            hasTranslation = translationsBySurah.size == QuranSurahCatalog.TOTAL_SURAHS,
            copyrightNotice = copyrightNotice
        )
    }

    private fun parseTranslationVerbatim(rawText: String?): Map<Int, Map<Int, String>> {
        if (rawText.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<Int, MutableMap<Int, String>>()
        for (rawLine in rawText.split('\n')) {
            val line = rawLine.trimEnd('\r')
            if (line.isEmpty() || line.startsWith("#")) continue
            val firstSep = line.indexOf('|')
            if (firstSep <= 0) continue
            val secondSep = line.indexOf('|', firstSep + 1)
            if (secondSep <= firstSep + 1) continue
            val surah = line.substring(0, firstSep).toIntOrNull() ?: continue
            val ayah = line.substring(firstSep + 1, secondSep).toIntOrNull() ?: continue
            val text = line.substring(secondSep + 1)
            result.getOrPut(surah) { LinkedHashMap() }[ayah] = text
        }
        return result
    }

    suspend fun importVerifiedUthmaniStream(
        context: Context,
        inputStream: InputStream
    ): QuranDatasetState = withContext(Dispatchers.IO) {
        val raw = runCatching {
            inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrElse { err ->
            return@withContext QuranDatasetState.IntegrityError(
                "Gagal membaca berkas: ${err.localizedMessage ?: "format tidak didukung"}."
            )
        }
        val verified = verifyAndParse(rawText = raw, sourceLabel = "Lokal Terverifikasi • Tanzil Utsmani")
        if (verified is QuranDatasetState.Ready) {
            uthmaniFile(context).writeText(raw, Charsets.UTF_8)
            return@withContext loadDataset(context)
        }
        verified
    }

    suspend fun importTranslationStream(
        context: Context,
        inputStream: InputStream
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = parseTranslationVerbatim(raw)
            val total = parsed.values.sumOf { it.size }
            require(parsed.size == QuranSurahCatalog.TOTAL_SURAHS && total == QuranSurahCatalog.TOTAL_VERSES) {
                "Berkas terjemahan tidak lengkap ($total ayat ditemukan, harus 6.236 ayat)."
            }
            translationFile(context).writeText(raw, Charsets.UTF_8)
            total
        }
    }

    /**
     * Attempts direct download of the official verbatim Tanzil Uthmani plain-text file.
     * Falls back cleanly with a clear error message if offline or blocked by Tanzil.
     */
    suspend fun downloadFromTanzilOfficial(context: Context): QuranDatasetState = withContext(Dispatchers.IO) {
        val fetched = fetchText(TANZIL_UTHMANI_ENDPOINT).getOrElse { err ->
            return@withContext QuranDatasetState.NotAvailable(
                "Tidak dapat mengunduh langsung dari Tanzil.net (${err.localizedMessage ?: "periksa koneksi internet"}). " +
                    "Kamu tetap dapat mengunduh quran-uthmani.txt lewat browser lalu mengimpornya untuk akses offline."
            )
        }
        val verified = verifyAndParse(fetched, sourceLabel = "Lokal Terverifikasi • Tanzil Utsmani")
        if (verified is QuranDatasetState.Ready) {
            uthmaniFile(context).writeText(fetched, Charsets.UTF_8)
            // Best-effort download Indonesian translation (Kemenag RI via Tanzil)
            fetchText(TANZIL_ID_TRANSLATION_ENDPOINT).onSuccess { trans ->
                val parsed = parseTranslationVerbatim(trans)
                if (parsed.size == QuranSurahCatalog.TOTAL_SURAHS &&
                    parsed.values.sumOf { it.size } == QuranSurahCatalog.TOTAL_VERSES
                ) {
                    translationFile(context).writeText(trans, Charsets.UTF_8)
                }
            }
            return@withContext loadDataset(context)
        }
        QuranDatasetState.IntegrityError(
            "Respons dari Tanzil.net bukan berkas teks Utsmani lengkap. Silakan unduh manual dari tanzil.net/download/ lalu impor."
        )
    }

    private fun fetchText(urlString: String): Result<String> = runCatching {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 25_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "PersuariApp/1.0")
        }
        try {
            val code = conn.responseCode
            require(code in 200..299) { "HTTP $code" }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}

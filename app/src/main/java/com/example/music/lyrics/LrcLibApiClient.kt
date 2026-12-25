package com.example.music.lyrics

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class LrcLibRecord(
    val id: Long = 0L,
    val trackName: String = "",
    val artistName: String = "",
    val albumName: String = "",
    val durationSeconds: Int = 0,
    val instrumental: Boolean = false,
    val plainLyrics: String = "",
    val syncedLyrics: String = ""
) {
    val hasAnyLyrics: Boolean
        get() = syncedLyrics.isNotBlank() || plainLyrics.isNotBlank()
}

sealed class LrcLibFetchResult {
    data class Found(val record: LrcLibRecord) : LrcLibFetchResult()
    data object NotFound : LrcLibFetchResult()
    data class Error(val reason: String) : LrcLibFetchResult()
}

fun interface LrcLibHttpTransport {
    fun get(url: String): Pair<Int, String>
}

class OkHttpLrcLibTransport(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()
) : LrcLibHttpTransport {
    override fun get(url: String): Pair<Int, String> {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Persuari/1.0 (Android; Offline Music Archive)")
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(req).execute().use { response ->
            val body = response.body?.string().orEmpty()
            return response.code to body
        }
    }
}

class LrcLibApiClient(
    private val transport: LrcLibHttpTransport = OkHttpLrcLibTransport(),
    private val minIntervalMs: Long = 350L
) {
    private val bulkRateLimitMutex = Mutex()
    private var lastBulkRequestAtMs = 0L

    suspend fun fetchLyrics(
        metadata: ResolvedTrackMetadata,
        priority: Boolean = false
    ): LrcLibFetchResult {
        val cleanTitle = LrcParser.normalizeQueryToken(metadata.title).ifBlank { metadata.title.trim() }
        val cleanArtist = LrcParser.normalizeQueryToken(metadata.artist).ifBlank { metadata.artist.trim() }
        if (cleanTitle.isBlank()) return LrcLibFetchResult.NotFound

        val strippedTitle = LrcParser.stripEditionDescriptors(cleanTitle).ifBlank { cleanTitle }
        val titleVariants = listOfNotNull(
            cleanTitle.takeIf { it.isNotBlank() },
            strippedTitle.takeIf { it.isNotBlank() && !it.equals(cleanTitle, ignoreCase = true) }
        )

        var lastNetworkError: String? = null

        for ((index, candidateTitle) in titleVariants.withIndex()) {
            val useAlbum = if (index == 0) metadata.album else ""

            // 1) Exact /api/get when both title & artist are available
            if (cleanArtist.isNotBlank()) {
                val getUrl = buildGetUrl(
                    trackName = candidateTitle,
                    artistName = cleanArtist,
                    albumName = useAlbum,
                    durationSeconds = metadata.durationSeconds
                )
                when (val getResult = executeJsonObject(getUrl, priority)) {
                    is RawCallResult.Ok -> {
                        val rec = parseRecord(JSONObject(getResult.body))
                        if (rec.hasAnyLyrics) {
                            return LrcLibFetchResult.Found(rec)
                        }
                    }
                    is RawCallResult.HttpNotFound -> Unit
                    is RawCallResult.Failure -> lastNetworkError = getResult.message
                }
            }

            // 2) Fallback /api/search with track_name + artist_name (or q when artist is absent)
            val searchUrl = buildSearchUrl(
                trackName = candidateTitle,
                artistName = cleanArtist
            )
            when (val searchResult = executeJsonObject(searchUrl, priority)) {
                is RawCallResult.Ok -> {
                    val best = selectBestFromArray(
                        body = searchResult.body,
                        targetTitle = candidateTitle,
                        targetArtist = cleanArtist,
                        targetDurationSec = metadata.durationSeconds
                    )
                    if (best != null && best.hasAnyLyrics) {
                        return LrcLibFetchResult.Found(best)
                    }
                }
                is RawCallResult.HttpNotFound -> Unit
                is RawCallResult.Failure -> lastNetworkError = searchResult.message
            }
        }

        // 3) Broad single-query search if combined artist+track search returned nothing
        val broadTitle = strippedTitle.ifBlank { cleanTitle }
        if (cleanArtist.isNotBlank()) {
            val broadUrl = "$BASE_URL/search".toHttpUrlOrNull()!!.newBuilder()
                .addQueryParameter("q", "$cleanArtist $broadTitle")
                .build()
                .toString()
            when (val broadResult = executeJsonObject(broadUrl, priority)) {
                is RawCallResult.Ok -> {
                    val best = selectBestFromArray(
                        body = broadResult.body,
                        targetTitle = broadTitle,
                        targetArtist = cleanArtist,
                        targetDurationSec = metadata.durationSeconds
                    )
                    if (best != null && best.hasAnyLyrics) {
                        return LrcLibFetchResult.Found(best)
                    }
                }
                is RawCallResult.HttpNotFound -> Unit
                is RawCallResult.Failure -> lastNetworkError = broadResult.message
            }
        }

        // 4) Handle swapped "Title - Artist" metadata cleanly
        if (cleanTitle.contains(" - ")) {
            val parts = cleanTitle.split(" - ", limit = 2)
            val swappedTitle = LrcParser.stripEditionDescriptors(parts.getOrNull(0).orEmpty())
            val swappedArtist = parts.getOrNull(1).orEmpty().trim()
            if (swappedTitle.isNotBlank() && swappedArtist.isNotBlank()) {
                val swapSearchUrl = buildSearchUrl(trackName = swappedTitle, artistName = swappedArtist)
                when (val swapRes = executeJsonObject(swapSearchUrl, priority)) {
                    is RawCallResult.Ok -> {
                        val best = selectBestFromArray(
                            body = swapRes.body,
                            targetTitle = swappedTitle,
                            targetArtist = swappedArtist,
                            targetDurationSec = metadata.durationSeconds
                        )
                        if (best != null && best.hasAnyLyrics) {
                            return LrcLibFetchResult.Found(best)
                        }
                    }
                    is RawCallResult.HttpNotFound -> Unit
                    is RawCallResult.Failure -> lastNetworkError = swapRes.message
                }
            }
        }

        return if (lastNetworkError != null) {
            LrcLibFetchResult.Error(lastNetworkError)
        } else {
            LrcLibFetchResult.NotFound
        }
    }

    private fun selectBestFromArray(
        body: String,
        targetTitle: String,
        targetArtist: String,
        targetDurationSec: Int
    ): LrcLibRecord? {
        val arr = runCatching { JSONArray(body) }.getOrNull() ?: return null
        val candidates = ArrayList<LrcLibRecord>(arr.length())
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { candidates.add(parseRecord(it)) }
        }
        return pickBestMatch(
            candidates = candidates,
            targetTitle = targetTitle,
            targetArtist = targetArtist,
            targetDurationSec = targetDurationSec
        )
    }

    internal fun buildGetUrl(
        trackName: String,
        artistName: String,
        albumName: String = "",
        durationSeconds: Int = 0
    ): String {
        val builder = "$BASE_URL/get".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("track_name", trackName)
            .addQueryParameter("artist_name", artistName)
        if (albumName.isNotBlank()) {
            builder.addQueryParameter("album_name", albumName)
        }
        if (durationSeconds > 0) {
            builder.addQueryParameter("duration", durationSeconds.toString())
        }
        return builder.build().toString()
    }

    internal fun buildSearchUrl(
        trackName: String,
        artistName: String
    ): String {
        val builder = "$BASE_URL/search".toHttpUrlOrNull()!!.newBuilder()
        if (artistName.isNotBlank()) {
            builder.addQueryParameter("track_name", trackName)
            builder.addQueryParameter("artist_name", artistName)
        } else {
            builder.addQueryParameter("q", trackName)
        }
        return builder.build().toString()
    }

    internal fun pickBestMatch(
        candidates: List<LrcLibRecord>,
        targetTitle: String,
        targetArtist: String,
        targetDurationSec: Int
    ): LrcLibRecord? {
        if (candidates.isEmpty()) return null
        val normTitle = LrcParser.normalizeQueryToken(targetTitle)
        val normArtist = LrcParser.normalizeQueryToken(targetArtist)

        return candidates
            .filter { !it.instrumental && it.hasAnyLyrics }
            .maxByOrNull { rec ->
                var score = 0
                val recTitle = LrcParser.normalizeQueryToken(rec.trackName)
                val recArtist = LrcParser.normalizeQueryToken(rec.artistName)

                if (rec.syncedLyrics.isNotBlank()) score += 50
                else if (rec.plainLyrics.isNotBlank()) score += 20

                if (recTitle == normTitle) score += 40
                else if (recTitle.contains(normTitle) || normTitle.contains(recTitle)) score += 18

                if (normArtist.isNotBlank()) {
                    if (recArtist == normArtist) score += 40
                    else if (recArtist.contains(normArtist) || normArtist.contains(recArtist)) score += 18
                }

                if (targetDurationSec > 0 && rec.durationSeconds > 0) {
                    val diff = abs(rec.durationSeconds - targetDurationSec)
                    score += when {
                        diff <= 3 -> 25
                        diff <= 10 -> 14
                        diff <= 20 -> 5
                        else -> -15
                    }
                }
                score
            }
    }

    private sealed class RawCallResult {
        data class Ok(val body: String) : RawCallResult()
        data object HttpNotFound : RawCallResult()
        data class Failure(val message: String) : RawCallResult()
    }

    private suspend fun executeJsonObject(url: String, priority: Boolean): RawCallResult {
        val result = if (priority) {
            runCatching { transport.get(url) }
        } else {
            bulkRateLimitMutex.withLock {
                val now = System.currentTimeMillis()
                val wait = (lastBulkRequestAtMs + minIntervalMs) - now
                if (wait > 0L) {
                    delay(wait)
                }
                val res = runCatching { transport.get(url) }
                lastBulkRequestAtMs = System.currentTimeMillis()
                res
            }
        }

        return result.fold(
            onSuccess = { (code, body) ->
                when {
                    code in 200..299 && body.isNotBlank() -> RawCallResult.Ok(body)
                    code == 404 -> RawCallResult.HttpNotFound
                    else -> RawCallResult.Failure("HTTP $code")
                }
            },
            onFailure = { err ->
                RawCallResult.Failure(err.localizedMessage ?: "Gagal terhubung ke LRCLIB")
            }
        )
    }

    internal fun parseRecord(obj: JSONObject): LrcLibRecord {
        return LrcLibRecord(
            id = obj.optLong("id", 0L),
            trackName = obj.optString("trackName", "").trim(),
            artistName = obj.optString("artistName", "").trim(),
            albumName = obj.optString("albumName", "").trim(),
            durationSeconds = obj.optDouble("duration", 0.0).toInt(),
            instrumental = obj.optBoolean("instrumental", false),
            plainLyrics = obj.optString("plainLyrics", "").takeIf { it != "null" }.orEmpty(),
            syncedLyrics = obj.optString("syncedLyrics", "").takeIf { it != "null" }.orEmpty()
        )
    }

    companion object {
        const val BASE_URL = "https://lrclib.net/api"
    }
}

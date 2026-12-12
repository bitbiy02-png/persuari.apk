package com.example.learning

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val SEARCH_TAG = "EducationalSearch"

data class EducationalWebResult(
    val title: String,
    val snippet: String,
    val url: String,
    val sourceLabel: String
)

data class EducationalWebSearchOutcome(
    val query: String,
    val results: List<EducationalWebResult>,
    val errorMessage: String? = null
)

class EducationalSearchService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {

    suspend fun search(
        query: String,
        preferIndonesian: Boolean = true
    ): EducationalWebSearchOutcome = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return@withContext EducationalWebSearchOutcome(
                query = cleanQuery,
                results = emptyList(),
                errorMessage = "Kata kunci pencarian kosong."
            )
        }

        val collected = mutableListOf<EducationalWebResult>()
        val errors = mutableListOf<String>()

        val wikiHostOrder = if (preferIndonesian) {
            listOf("id.wikipedia.org" to "Wikipedia ID", "en.wikipedia.org" to "Wikipedia EN")
        } else {
            listOf("en.wikipedia.org" to "Wikipedia EN", "id.wikipedia.org" to "Wikipedia ID")
        }

        for ((host, label) in wikiHostOrder) {
            if (collected.size >= 4) break
            runCatching {
                queryWikipedia(host, label, cleanQuery)
            }.onSuccess { hits ->
                collected.addAll(hits)
            }.onFailure { err ->
                Log.w(SEARCH_TAG, "Wikipedia query failed on $host", err)
                errors.add(err.localizedMessage ?: "Gagal terhubung ke $label")
            }
        }

        if (collected.size < 4) {
            runCatching {
                queryOpenAlex(cleanQuery)
            }.onSuccess { hits ->
                collected.addAll(hits)
            }.onFailure { err ->
                Log.w(SEARCH_TAG, "OpenAlex query failed", err)
                errors.add(err.localizedMessage ?: "Gagal terhubung ke OpenAlex")
            }
        }

        val unique = collected.distinctBy { it.url }.take(6)
        EducationalWebSearchOutcome(
            query = cleanQuery,
            results = unique,
            errorMessage = if (unique.isEmpty() && errors.isNotEmpty()) {
                "Tidak dapat menjangkau layanan pencarian internet saat ini (${errors.first()}). Pastikan perangkat terhubung ke internet."
            } else null
        )
    }

    private fun queryWikipedia(
        host: String,
        sourceLabel: String,
        query: String
    ): List<EducationalWebResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://$host/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=3&utf8=1&format=json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "LunariSchoolApp/1.0 (Android Educational Assistant)")
            .build()
        val bodyStr = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        return parseWikipediaResponse(host, sourceLabel, bodyStr)
    }

    private fun queryOpenAlex(query: String): List<EducationalWebResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.openalex.org/works?search=$encoded&per-page=3&select=id,title,publication_year,doi"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "LunariSchoolApp/1.0 (mailto:support@lunari.app)")
            .build()
        val bodyStr = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        return parseOpenAlexResponse(bodyStr)
    }

    companion object {
        fun parseWikipediaResponse(
            host: String,
            sourceLabel: String,
            jsonBody: String
        ): List<EducationalWebResult> {
            val root = JSONObject(jsonBody)
            val searchArray = root.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
            val out = mutableListOf<EducationalWebResult>()
            for (i in 0 until searchArray.length()) {
                val obj = searchArray.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                if (title.isBlank()) continue
                val rawSnippet = obj.optString("snippet")
                val cleanSnippet = rawSnippet
                    .replace(Regex("<[^>]+>"), " ")
                    .replace("&quot;", "\"")
                    .replace("&amp;", "&")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                val slug = URLEncoder.encode(title.replace(" ", "_"), "UTF-8")
                out.add(
                    EducationalWebResult(
                        title = title,
                        snippet = cleanSnippet,
                        url = "https://$host/wiki/$slug",
                        sourceLabel = sourceLabel
                    )
                )
            }
            return out
        }

        fun parseOpenAlexResponse(jsonBody: String): List<EducationalWebResult> {
            val root = JSONObject(jsonBody)
            val results = root.optJSONArray("results") ?: return emptyList()
            val out = mutableListOf<EducationalWebResult>()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                if (title.isBlank()) continue
                val year = obj.optInt("publication_year", 0)
                val doi = obj.optString("doi").trim()
                val fallbackId = obj.optString("id").trim()
                val finalUrl = doi.ifBlank { fallbackId }
                if (finalUrl.isBlank()) continue
                out.add(
                    EducationalWebResult(
                        title = title,
                        snippet = if (year > 0) "Publikasi akademik ($year)" else "Referensi literatur ilmiah",
                        url = finalUrl,
                        sourceLabel = "OpenAlex Akademik"
                    )
                )
            }
            return out
        }
    }
}

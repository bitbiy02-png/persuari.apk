package com.example.browser

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object PersuariAdBlocker {
    private const val PREFS_NAME = "persuari_ad_blocker_prefs"
    private const val KEY_ENABLED = "ad_block_enabled"
    private const val KEY_ALLOWLIST = "ad_block_allowlist"
    private const val KEY_CUSTOM_DOMAINS = "ad_block_custom_domains"
    private const val KEY_LAST_UPDATED = "ad_block_last_updated"
    private const val KEY_REMOTE_COUNT = "ad_block_remote_count"

    // Lightweight, plain-text ad server list (~30KB) - no API key required
    private const val DEFAULT_FILTER_LIST_URL =
        "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=plain&showintro=0&mimetype=plaintext"

    private const val MAX_REMOTE_DOMAINS = 5000
    private const val MAX_RESPONSE_BYTES = 512 * 1024 // 512KB safety cap

    @Volatile
    private var loaded = false

    @Volatile
    var isEnabled: Boolean = true
        private set

    @Volatile
    var lastUpdatedMillis: Long = 0L
        private set

    @Volatile
    var remoteRuleCount: Int = 0
        private set

    private val blockedSessionCounter = AtomicInteger(0)
    private val allowlistedHosts: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val customBlockedDomains: MutableSet<String> = ConcurrentHashMap.newKeySet()

    // Essential domains that must never be blocked so login, fonts, and video playback work reliably
    private val safeHostSuffixes: Set<String> = setOf(
        "accounts.google.com",
        "apis.google.com",
        "ssl.gstatic.com",
        "www.gstatic.com",
        "fonts.googleapis.com",
        "fonts.gstatic.com",
        "googlevideo.com",
        "ytimg.com",
        "ggpht.com",
        "googleusercontent.com",
        "recaptcha.net",
        "wikipedia.org",
        "wikimedia.org",
        "lrclib.net"
    )

    // Curated lightweight core filter list (banners, pop-ups, trackers)
    internal val builtInBlockedDomains: Set<String> = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "pagead2.googlesyndication.com",
        "adnxs.com",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "highperformanceformat.com",
        "effectivegatecpm.com",
        "profitableratecpm.com",
        "exoclick.com",
        "juicyads.com",
        "mgid.com",
        "revcontent.com",
        "scorecardresearch.com",
        "quantserve.com",
        "hotjar.com",
        "mixpanel.com",
        "amplitude.com",
        "branch.io",
        "appsflyer.com",
        "adjust.com",
        "moatads.com",
        "rubiconproject.com",
        "openx.net",
        "casalemedia.com",
        "advertising.com",
        "adroll.com",
        "amazon-adsystem.com",
        "media.net",
        "bidswitch.net",
        "smartadserver.com",
        "unityads.unity3d.com",
        "chartboost.com",
        "vungle.com",
        "inmobi.com",
        "applovin.com",
        "ads-twitter.com",
        "analytics.tiktok.com",
        "adform.net",
        "adsafeprotected.com",
        "yieldmo.com",
        "teads.tv",
        "33across.com",
        "sharethrough.com",
        "triplelift.com",
        "indexww.com",
        "lijit.com",
        "undertone.com",
        "zedo.com",
        "clickadu.com",
        "hilltopads.com",
        "admaven.com",
        "onclkds.com",
        "onclickalgo.com",
        "popunder.net",
        "richpush.co",
        "monetag.com",
        "yandexadexchange.net",
        "an.yandex.ru",
        "mc.yandex.ru",
        "bat.bing.com",
        "statcounter.com",
        "histats.com",
        "segment.io",
        "segment.com",
        "fullstory.com",
        "mouseflow.com",
        "crazyegg.com"
    )

    private val blockedPathKeywords: List<String> = listOf(
        "/pagead/",
        "/adserver/",
        "/api/stats/ads",
        "/ptracking",
        "/popunder",
        "/adservice/",
        "/doubleclick/"
    )

    fun loadIfNeeded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            isEnabled = prefs.getBoolean(KEY_ENABLED, true)
            lastUpdatedMillis = prefs.getLong(KEY_LAST_UPDATED, 0L)
            remoteRuleCount = prefs.getInt(KEY_REMOTE_COUNT, 0)
            allowlistedHosts.clear()
            prefs.getStringSet(KEY_ALLOWLIST, emptySet())?.forEach { raw ->
                normalizeHost(raw)?.let { allowlistedHosts.add(it) }
            }
            customBlockedDomains.clear()
            prefs.getStringSet(KEY_CUSTOM_DOMAINS, emptySet())?.forEach { raw ->
                normalizeHost(raw)?.let { customBlockedDomains.add(it) }
            }
            loaded = true
        }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        loadIfNeeded(context)
        isEnabled = enabled
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun getAllowlistSnapshot(context: Context): List<String> {
        loadIfNeeded(context)
        return allowlistedHosts.toList().sorted()
    }

    fun isSiteAllowlisted(urlOrHost: String?): Boolean {
        val host = normalizeHost(urlOrHost) ?: return false
        return matchesDomainSet(host, allowlistedHosts)
    }

    fun toggleSiteAllowlist(context: Context, urlOrHost: String?): Boolean {
        loadIfNeeded(context)
        val host = normalizeHost(urlOrHost) ?: return false
        val added = if (allowlistedHosts.contains(host)) {
            allowlistedHosts.remove(host)
            false
        } else {
            allowlistedHosts.add(host)
            true
        }
        persistAllowlist(context)
        return added
    }

    fun removeAllowlistedHost(context: Context, host: String) {
        loadIfNeeded(context)
        val normalized = normalizeHost(host) ?: return
        allowlistedHosts.remove(normalized)
        persistAllowlist(context)
    }

    private fun persistAllowlist(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ALLOWLIST, allowlistedHosts.toSet())
            .apply()
    }

    fun totalRuleCount(): Int = builtInBlockedDomains.size + customBlockedDomains.size

    fun getBlockedCount(): Int = blockedSessionCounter.get()

    fun resetBlockedCount() {
        blockedSessionCounter.set(0)
    }

    fun recordBlocked() {
        blockedSessionCounter.incrementAndGet()
    }

    fun normalizeHost(urlOrHost: String?): String? {
        if (urlOrHost.isNullOrBlank()) return null
        val trimmed = urlOrHost.trim().lowercase(Locale.ROOT)
        val host = if (trimmed.contains("://")) {
            runCatching { Uri.parse(trimmed).host }.getOrNull()
        } else {
            trimmed.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
        } ?: return null
        val cleaned = host.removePrefix("www.").removePrefix("m.").trim('.')
        return cleaned.takeIf { it.contains('.') && !it.contains(' ') }
    }

    fun shouldBlockUrl(
        requestUrl: String?,
        pageUrl: String?,
        isMainFrame: Boolean = false
    ): Boolean {
        if (!isEnabled || requestUrl.isNullOrBlank()) return false
        val lowerUrl = requestUrl.lowercase(Locale.ROOT)
        if (!lowerUrl.startsWith("http://") && !lowerUrl.startsWith("https://")) return false

        // Never block main-frame navigation directly (except pop-up checks handled explicitly)
        if (isMainFrame) return false

        // Respect per-site allowlist
        if (isSiteAllowlisted(pageUrl)) return false

        val reqHost = runCatching { Uri.parse(lowerUrl).host?.lowercase(Locale.ROOT) }.getOrNull()
            ?: return false

        // Never block essential login/video/font/app domains
        if (matchesDomainSet(reqHost, safeHostSuffixes)) return false

        // Check domain filter lists (built-in + updatable remote/custom)
        if (matchesDomainSet(reqHost, builtInBlockedDomains) ||
            matchesDomainSet(reqHost, customBlockedDomains)
        ) {
            return true
        }

        // Check known ad/tracking URL path signatures
        val path = runCatching { Uri.parse(lowerUrl).path?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        if (blockedPathKeywords.any { path.contains(it) }) {
            // Avoid accidentally breaking Google/YouTube core APIs other than known ad endpoints
            if (reqHost.endsWith("youtube.com")) {
                return path.contains("/api/stats/ads") || path.contains("/pagead/") || path.contains("/ptracking")
            }
            return true
        }
        return false
    }

    fun shouldBlockPopupUrl(popupUrl: String?, sourcePageUrl: String?): Boolean {
        if (!isEnabled || popupUrl.isNullOrBlank()) return false
        if (isSiteAllowlisted(sourcePageUrl)) return false
        val host = runCatching { Uri.parse(popupUrl.lowercase(Locale.ROOT)).host }.getOrNull() ?: return false
        if (matchesDomainSet(host, safeHostSuffixes)) return false
        return matchesDomainSet(host, builtInBlockedDomains) || matchesDomainSet(host, customBlockedDomains)
    }

    fun emptyBlockedResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))

    /**
     * Parses plain-text hosts file, domain-per-line, or simple AdBlock Plus `||domain^` rules.
     */
    internal fun parseFilterRules(rawText: String, maxCount: Int = MAX_REMOTE_DOMAINS): Set<String> {
        val result = LinkedHashSet<String>()
        rawText.lineSequence().forEach { line ->
            if (result.size >= maxCount) return@forEach
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("!") || trimmed.startsWith("[")) {
                return@forEach
            }
            val candidate = when {
                trimmed.startsWith("||") -> {
                    trimmed.removePrefix("||")
                        .substringBefore("^")
                        .substringBefore("/")
                        .substringBefore("$")
                        .substringBefore("*")
                }
                trimmed.startsWith("0.0.0.0 ") || trimmed.startsWith("127.0.0.1 ") -> {
                    trimmed.substringAfter(' ').trim().substringBefore('#').trim()
                }
                trimmed.contains('*') || trimmed.contains(' ') -> return@forEach
                else -> trimmed
            }
            val normalized = candidate.lowercase(Locale.ROOT).trim('.')
            if (normalized.contains('.') &&
                normalized.length in 4..120 &&
                !normalized.startsWith("localhost") &&
                !matchesDomainSet(normalized, safeHostSuffixes)
            ) {
                result.add(normalized)
            }
        }
        return result
    }

    fun applyFilterRulesText(context: Context, rawText: String): Int {
        loadIfNeeded(context)
        val parsed = parseFilterRules(rawText)
        if (parsed.isEmpty()) return 0
        customBlockedDomains.clear()
        customBlockedDomains.addAll(parsed)
        remoteRuleCount = parsed.size
        lastUpdatedMillis = System.currentTimeMillis()
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_CUSTOM_DOMAINS, customBlockedDomains.toSet())
            .putLong(KEY_LAST_UPDATED, lastUpdatedMillis)
            .putInt(KEY_REMOTE_COUNT, remoteRuleCount)
            .apply()
        return parsed.size
    }

    suspend fun refreshRemoteFilterList(
        context: Context,
        filterUrl: String = DEFAULT_FILTER_LIST_URL
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(filterUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 10000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "PersuariBrowser/1.0")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("HTTP $code")
                }
                val bytes = conn.inputStream.use { input ->
                    val buffer = ByteArray(4096)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_RESPONSE_BYTES) break
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                }
                val text = bytes.toString(Charsets.UTF_8)
                val count = applyFilterRulesText(context, text)
                if (count == 0) error("Filter kosong")
                count
            } finally {
                conn.disconnect()
            }
        }
    }

    /**
     * Lightweight, non-destructive cosmetic filter JS for banners and YouTube ads.
     * Does NOT tamper with video decoders, DRM, or Google login requests.
     */
    fun buildCosmeticFilterJs(pageUrl: String?): String {
        val isYouTube = pageUrl?.contains("youtube.com", ignoreCase = true) == true ||
            pageUrl?.contains("youtu.be", ignoreCase = true) == true
        val ytSnippet = if (isYouTube) {
            """
            var ytStyle = document.getElementById('__persuari_yt_adblock_css');
            if (!ytStyle) {
              ytStyle = document.createElement('style');
              ytStyle.id = '__persuari_yt_adblock_css';
              ytStyle.textContent = [
                'ytd-ad-slot-renderer',
                'ytm-promoted-sparkles-web-renderer',
                'ytm-promoted-video-renderer',
                'ytm-companion-ad-renderer',
                'ytd-banner-promo-renderer',
                'ytd-display-ad-renderer',
                'ytd-statement-banner-renderer',
                'ytd-in-feed-ad-layout-renderer',
                'ytm-ad-slot-renderer',
                '.ytp-ad-overlay-container',
                '.ytp-ad-image-overlay',
                '#masthead-ad',
                '#player-ads'
              ].join(',') + '{display:none!important;}';
              (document.head || document.documentElement).appendChild(ytStyle);
            }
            if (!window.__persuariYtSkipTimer) {
              window.__persuariYtSkipTimer = setInterval(function() {
                try {
                  var skipBtn = document.querySelector('.ytp-ad-skip-button, .ytp-skip-ad-button, .ytp-ad-skip-button-modern, button[class*="skip-button"]');
                  if (skipBtn && skipBtn.offsetParent !== null) {
                    skipBtn.click();
                  }
                  var closeOverlay = document.querySelector('.ytp-ad-overlay-close-button');
                  if (closeOverlay && closeOverlay.offsetParent !== null) {
                    closeOverlay.click();
                  }
                } catch(e) {}
              }, 1000);
            }
            """.trimIndent()
        } else {
            ""
        }

        return """
            (function() {
              try {
                if (!document.getElementById('__persuari_adblock_css')) {
                  var s = document.createElement('style');
                  s.id = '__persuari_adblock_css';
                  s.textContent = [
                    'ins.adsbygoogle',
                    '[id^="div-gpt-ad"]',
                    '[id^="google_ads_iframe"]',
                    '.adsbygoogle',
                    '.taboola-container',
                    '#taboola-below-article-thumbnails',
                    '.OUTBRAIN',
                    '.outbrain-widget',
                    '[data-ad-slot]',
                    'iframe[src*="doubleclick.net"]',
                    'iframe[src*="googlesyndication.com"]'
                  ].join(',') + '{display:none!important;height:0!important;min-height:0!important;visibility:hidden!important;}';
                  (document.head || document.documentElement).appendChild(s);
                }
                $ytSnippet
              } catch(e) {}
            })();
        """.trimIndent()
    }

    private fun matchesDomainSet(host: String, domains: Set<String>): Boolean {
        val cleanHost = host.lowercase(Locale.ROOT).trim('.')
        if (domains.isEmpty() || cleanHost.isEmpty()) return false
        var candidate = cleanHost
        while (true) {
            if (domains.contains(candidate)) return true
            val dotIdx = candidate.indexOf('.')
            if (dotIdx < 0 || dotIdx == candidate.lastIndex) return false
            candidate = candidate.substring(dotIdx + 1)
        }
    }
}

package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.WebBookmarkEntity
import com.example.ui.components.*
import com.example.ui.theme.*
import java.net.URLEncoder

data class KnowledgePortal(
    val label: String,
    val url: String
)

private val knowledgePortals = listOf(
    KnowledgePortal("Wikipedia ID", "https://id.wikipedia.org"),
    KnowledgePortal("Wikipedia EN", "https://en.wikipedia.org"),
    KnowledgePortal("NASA Science", "https://science.nasa.gov"),
    KnowledgePortal("Stanford Philosophy", "https://plato.stanford.edu"),
    KnowledgePortal("Google Scholar", "https://scholar.google.com"),
    KnowledgePortal("Internet Archive", "https://archive.org")
)

fun resolveBrowserInputToUrl(rawInput: String): String {
    val trimmed = rawInput.trim()
    if (trimmed.isBlank()) return "https://id.wikipedia.org"
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        return trimmed
    }
    val looksLikeHost = !trimmed.contains(" ") && trimmed.contains(".")
    return if (looksLikeHost) {
        "https://$trimmed"
    } else {
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        "https://www.google.com/search?q=$encoded"
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun KnowledgeBrowserScreen(
    initialUrl: String?,
    bookmarks: List<WebBookmarkEntity>,
    isPageSharedWithLunari: Boolean = false,
    isLiveCallActive: Boolean = false,
    onToggleShareWithLunari: (enabled: Boolean, title: String, url: String, excerpt: String) -> Unit = { _, _, _, _ -> },
    onAskLunariAboutPage: (title: String, url: String, excerpt: String) -> Unit = { _, _, _ -> },
    onSaveBookmark: (title: String, url: String, category: String, notes: String) -> Unit,
    onToggleBookmarkFavorite: (WebBookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onSavePageAsNote: (title: String, body: String, category: String) -> Unit,
    onBack: () -> Unit
) {
    val startUrl = remember(initialUrl) {
        if (!initialUrl.isNullOrBlank()) resolveBrowserInputToUrl(initialUrl) else "https://id.wikipedia.org"
    }

    var addressInput by remember { mutableStateOf(startUrl) }
    var currentUrl by remember { mutableStateOf(startUrl) }
    var pageTitle by remember { mutableStateOf("Browser Pengetahuan") }
    var pageProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val focusManager = LocalFocusManager.current

    BackHandler {
        val wv = webViewRef
        if (showBookmarksSheet) {
            showBookmarksSheet = false
        } else if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBack()
        }
    }

    val navigateTo: (String) -> Unit = { input ->
        val resolved = resolveBrowserInputToUrl(input)
        addressInput = resolved
        currentUrl = resolved
        focusManager.clearFocus()
        webViewRef?.loadUrl(resolved)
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
                var enriched = false
                wv.evaluateJavascript(
                    "(function(){ return (document.body && document.body.innerText) ? document.body.innerText.replace(/\\s+/g,' ').trim().slice(0, 2800) : ''; })();"
                ) { rawJson ->
                    enriched = true
                    val cleaned = decodeJsStringResult(rawJson).ifBlank { fallbackText }
                    onToggleShareWithLunari(true, pageTitle, currentUrl, cleaned)
                    if (askImmediately) {
                        onAskLunariAboutPage(pageTitle, currentUrl, cleaned)
                    }
                }
                if (askImmediately && !enriched) {
                    // Wait only for JS callback when real WebView responds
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
            containerColor = PaperCardSurface,
            titleContentColor = InkCharcoal,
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
                    colors = ButtonDefaults.buttonColors(containerColor = Terracotta, contentColor = Color.White)
                ) { Text("Simpan Markah") }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) { Text("Batal", color = InkSecondary) }
            }
        )
    }

    UniverseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("knowledge_browser_screen")
        ) {
            Surface(
                color = PaperCreamBg,
                border = BorderStroke(0.5.dp, HairlineBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Keluar browser",
                                tint = InkCharcoal
                            )
                        }
                        OutlinedTextField(
                            value = addressInput,
                            onValueChange = { addressInput = it },
                            placeholder = { Text("Cari ilmu atau ketik alamat web...") },
                            singleLine = true,
                            shape = RoundedCornerShape(50),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
                            trailingIcon = {
                                IconButton(onClick = { navigateTo(addressInput) }) {
                                    Icon(Icons.Outlined.Search, contentDescription = "Telusuri", tint = Terracotta)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("browser_address_input"),
                            colors = universeTextFieldColors()
                        )
                        IconButton(
                            onClick = { showBookmarksSheet = !showBookmarksSheet },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("browser_bookmarks_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Bookmarks,
                                contentDescription = "Daftar Markah",
                                tint = if (showBookmarksSheet) Terracotta else InkCharcoal
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UniverseTagChip(
                            label = if (isPageSharedWithLunari) "Konteks Lunari: Aktif" else "Bagikan ke Lunari",
                            selected = isPageSharedWithLunari,
                            onClick = {
                                extractPageTextAndNotify(!isPageSharedWithLunari, false)
                            }
                        )
                        if (isLiveCallActive && isPageSharedWithLunari) {
                            UniverseTagChip(
                                label = "Jelaskan Halaman",
                                selected = true,
                                onClick = {
                                    extractPageTextAndNotify(true, true)
                                }
                            )
                        }
                        knowledgePortals.forEach { portal ->
                            UniverseTagChip(
                                label = portal.label,
                                selected = currentUrl.startsWith(portal.url),
                                onClick = {
                                    showBookmarksSheet = false
                                    navigateTo(portal.url)
                                }
                            )
                        }
                    }
                }
            }

            if (isLoading && pageProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { pageProgress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = Terracotta,
                    trackColor = WarmStone
                )
            }

            if (showBookmarksSheet) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = "MARKAH SUMBER PENGETAHUAN (${bookmarks.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = Terracotta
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
                                            color = Terracotta
                                        )
                                        Text(
                                            text = bm.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = InkCharcoal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = bm.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (bm.notes.isNotBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(bm.notes, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                        }
                                    }
                                    IconButton(onClick = { onToggleBookmarkFavorite(bm) }) {
                                        Icon(
                                            imageVector = if (bm.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                            contentDescription = "Favorit",
                                            tint = if (bm.isFavorite) Terracotta else InkMuted
                                        )
                                    }
                                    IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Hapus markah", tint = InkError)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val scheme = request?.url?.scheme?.lowercase()
                                    return scheme != "http" && scheme != "https"
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isLoading = true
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
                                    // Refresh consented excerpt automatically only if user already enabled sharing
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
                            }

                            loadUrl(startUrl)
                            webViewRef = this
                        }
                    }
                )
            }

            Surface(
                color = PaperCreamBg,
                border = BorderStroke(0.5.dp, HairlineBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = canGoBack && !showBookmarksSheet
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Halaman sebelumnya",
                            tint = if (canGoBack && !showBookmarksSheet) InkCharcoal else InkMuted
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.goForward() },
                        enabled = canGoForward && !showBookmarksSheet
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Halaman berikutnya",
                            tint = if (canGoForward && !showBookmarksSheet) InkCharcoal else InkMuted
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.reload() },
                        enabled = !showBookmarksSheet
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Muat ulang",
                            tint = InkCharcoal
                        )
                    }
                    IconButton(
                        onClick = { showBookmarkDialog = true },
                        modifier = Modifier.testTag("browser_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Tandai halaman",
                            tint = if (isBookmarked) Terracotta else InkCharcoal
                        )
                    }
                    TextButton(
                        onClick = {
                            onSavePageAsNote(
                                pageTitle.ifBlank { "Referensi Web" },
                                "Sumber Pengetahuan:\n$currentUrl\n\nRingkasan / Catatan:",
                                "Riset Web"
                            )
                        },
                        modifier = Modifier.testTag("browser_save_note_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NoteAdd,
                            contentDescription = null,
                            tint = Terracotta,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Catat", color = Terracotta, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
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


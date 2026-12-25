package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PlayfairDisplayFamily

const val PINTEREST_PACKAGE_NAME = "com.pinterest"

/**
 * Builds a Pinterest URL (contextual search when a title is provided,
 * otherwise the Pinterest home feed).
 */
fun buildPinterestCoverSearchUrl(
    query: String,
    suffix: String = "cover aesthetic"
): String {
    val cleanQuery = query.trim()
    if (cleanQuery.isBlank()) return "https://www.pinterest.com/"
    val encoded = Uri.encode("$cleanQuery $suffix".trim())
    return "https://www.pinterest.com/search/pins/?q=$encoded"
}

/**
 * Opens the user's native Pinterest app directly (deep-linking to the search query when provided).
 * Falls back to the Pinterest launcher activity, then to the device's default browser if not installed.
 */
fun openPinterestApp(
    context: Context,
    query: String,
    suffix: String = "cover aesthetic"
) {
    val searchUrl = buildPinterestCoverSearchUrl(query = query, suffix = suffix)
    val uri = Uri.parse(searchUrl)

    // 1. Deep-link directly into the installed Pinterest Android app
    val directAppIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage(PINTEREST_PACKAGE_NAME)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(directAppIntent) }.isSuccess) return

    // 2. Fallback to launching the Pinterest app home screen
    val launcherIntent = context.packageManager.getLaunchIntentForPackage(PINTEREST_PACKAGE_NAME)?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (launcherIntent != null && runCatching { context.startActivity(launcherIntent) }.isSuccess) return

    // 3. Final fallback: open in the user's default system browser (never trapped in WebView OAuth)
    val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(browserIntent) }.onFailure {
        Toast.makeText(context, "Aplikasi Pinterest tidak ditemukan di perangkat.", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Small, crisp circular Pinterest badge button designed to sit cleanly beside the artwork /
 * title field in Film, Music, and Book editors without stretching or disrupting the initial layout.
 */
@Composable
fun PinterestIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescriptionLabel: String = "Buka aplikasi Pinterest",
    testTag: String = "pinterest_cover_shortcut"
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .semantics { contentDescription = contentDescriptionLabel },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = Color(0xFFE60023),
            border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.72f)),
            shadowElevation = 4.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "P",
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 18.sp,
                    color = Color.White,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

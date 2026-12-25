package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.example.ai.configureAppCheck
import com.example.ui.UniverseApp
import com.example.ui.theme.MyLittleUniverseTheme
import com.example.widgets.WidgetDeepLinks
import com.example.widgets.WidgetLaunchTarget

class MainActivity : ComponentActivity() {
    private val pendingWidgetTarget = mutableStateOf<WidgetLaunchTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        consumeWidgetIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            MyLittleUniverseTheme {
                UniverseApp(
                    initialWidgetTarget = pendingWidgetTarget.value,
                    onConsumeWidgetTarget = { pendingWidgetTarget.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
        consumeWidgetIntent(intent)
    }

    private fun consumeWidgetIntent(launchIntent: Intent?) {
        val target = WidgetDeepLinks.extractTarget(launchIntent)
        if (target != null) {
            pendingWidgetTarget.value = target
            WidgetDeepLinks.clearTarget(launchIntent)
        }
    }
}

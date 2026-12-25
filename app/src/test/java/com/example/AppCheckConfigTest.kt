package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AppCheckConfig
import com.example.ai.AppCheckDiagnosticStatus
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppCheckConfigTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AppCheckConfig.resetForTesting()
    }

    @After
    fun tearDown() {
        AppCheckConfig.resetForTesting()
    }

    @Test
    fun `isAppCheckAuthError detects 403 and App Check exceptions including nested causes`() {
        assertTrue(AppCheckConfig.isAppCheckAuthError(RuntimeException("HTTP 403 Forbidden")))
        assertTrue(AppCheckConfig.isAppCheckAuthError(IllegalStateException("Firebase App Check token invalid")))
        assertTrue(AppCheckConfig.isAppCheckAuthError(RuntimeException("App attestation failed")))
        assertTrue(
            AppCheckConfig.isAppCheckAuthError(
                RuntimeException("Outer failure", IllegalStateException("PERMISSION_DENIED: reCAPTCHA check failed"))
            )
        )
        assertFalse(AppCheckConfig.isAppCheckAuthError(RuntimeException("HTTP 429 Too Many Requests")))
        assertFalse(AppCheckConfig.isAppCheckAuthError(RuntimeException("Unable to resolve host")))
        assertFalse(AppCheckConfig.isAppCheckAuthError(null))
    }

    @Test
    fun `configure commits FIREBASE_APPCHECK_DEBUG_TOKEN synchronously when BuildConfig is debug`() {
        if (!BuildConfig.DEBUG) return

        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:1063334614907:android:testappid")
                    .setApiKey("AIzaSyTestKeyForUnitTestOnly1234567890")
                    .setProjectId("gen-lang-client-0791638347")
                    .build()
            )
        } else {
            FirebaseApp.getInstance()
        }

        val token = "debug-token-unit-test-1234"
        val intent = Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", token)
        AppCheckConfig.configure(context, intent)

        assertEquals(AppCheckDiagnosticStatus.READY_DEBUG_TOKEN_SUPPLIED, AppCheckConfig.lastStatus)
        val prefs = context.getSharedPreferences(
            "com.google.firebase.appcheck.debug.store.${app.persistenceKey}",
            Context.MODE_PRIVATE
        )
        assertEquals(token, prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null))
        assertTrue(AppCheckConfig.ensureConfigured(context))

        // Second configure call with an updated token should refresh persisted token
        val updatedToken = "debug-token-unit-test-5678"
        AppCheckConfig.configure(
            context,
            Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", updatedToken)
        )
        assertEquals(AppCheckDiagnosticStatus.READY_DEBUG_TOKEN_SUPPLIED, AppCheckConfig.lastStatus)
        assertEquals(
            updatedToken,
            prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null)
        )
    }
}

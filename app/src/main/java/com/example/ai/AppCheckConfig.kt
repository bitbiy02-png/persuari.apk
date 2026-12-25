package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val PENDING_PUBLISH_PLACEHOLDER = "recaptcha-site-key-pending-publish"
private const val TOKEN_AWAIT_TIMEOUT_MS = 6_000L

enum class AppCheckDiagnosticStatus {
    UNINITIALIZED,
    READY_DEBUG_TOKEN_SUPPLIED,
    READY_DEBUG_PERSISTED,
    READY_DEBUG_EPHEMERAL,
    READY_RELEASE_RECAPTCHA,
    ERROR_PENDING_RECAPTCHA_KEY,
    ERROR_MISSING_RECAPTCHA_KEY,
    ERROR_INIT_FAILED
}

object AppCheckConfig {
    private val configLock = Any()

    @Volatile
    private var providerInstalled: Boolean = false

    @Volatile
    private var lastAppliedDebugToken: String? = null

    @Volatile
    var lastStatus: AppCheckDiagnosticStatus = AppCheckDiagnosticStatus.UNINITIALIZED
        private set

    @Volatile
    var lastTokenError: String? = null
        private set

    fun configure(context: Context, intent: Intent?) {
        val appContext = context.applicationContext ?: context
        synchronized(configLock) {
            try {
                if (FirebaseApp.getApps(appContext).isEmpty()) {
                    FirebaseApp.initializeApp(appContext)
                }
                val firebaseApp = FirebaseApp.getApps(appContext).firstOrNull() ?: return
                val appCheck = FirebaseAppCheck.getInstance(firebaseApp)

                if (BuildConfig.DEBUG) {
                    val persistenceKey = firebaseApp.persistenceKey
                    val prefs = appContext.getSharedPreferences(
                        "$DEBUG_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE
                    )
                    val intentToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()?.takeIf { it.isNotEmpty() }
                    val storedToken = prefs.getString(DEBUG_SECRET_KEY, null)?.trim()?.takeIf { it.isNotEmpty() }

                    val tokenChanged = intentToken != null && intentToken != storedToken
                    if (intentToken != null) {
                        if (tokenChanged) {
                            // Synchronous commit ensures debug token is written before DebugAppCheckProviderFactory reads it.
                            prefs.edit()
                                .putString(DEBUG_SECRET_KEY, intentToken)
                                .commit()
                            Log.d(TAG, "App Check debug secret committed synchronously from Intent.")
                        }
                        lastStatus = AppCheckDiagnosticStatus.READY_DEBUG_TOKEN_SUPPLIED
                    } else if (storedToken != null) {
                        lastStatus = AppCheckDiagnosticStatus.READY_DEBUG_PERSISTED
                        Log.d(TAG, "Using persisted App Check debug secret for ${appContext.packageName}.")
                    } else {
                        lastStatus = AppCheckDiagnosticStatus.READY_DEBUG_EPHEMERAL
                        Log.w(
                            TAG,
                            "No FIREBASE_APPCHECK_DEBUG_TOKEN in Intent or SharedPreferences; " +
                                "DebugAppCheckProviderFactory will generate an unregistered local UUID."
                        )
                    }

                    val shouldInstallOrRefresh = !providerInstalled || tokenChanged ||
                        (intentToken != null && intentToken != lastAppliedDebugToken)
                    if (shouldInstallOrRefresh) {
                        appCheck.installAppCheckProviderFactory(
                            DebugAppCheckProviderFactory.getInstance()
                        )
                        appCheck.setTokenAutoRefreshEnabled(true)
                        providerInstalled = true
                        lastAppliedDebugToken = intentToken ?: storedToken
                        lastTokenError = null
                        // Pre-warm/refresh token immediately so first Firebase AI call attaches an active token.
                        appCheck.getAppCheckToken(tokenChanged)
                            .addOnFailureListener { err ->
                                lastTokenError = err.localizedMessage ?: err::class.simpleName
                                Log.w(TAG, "App Check debug token pre-warm failed", err)
                            }
                        Log.d(TAG, "DebugAppCheckProviderFactory installed (package=${appContext.packageName}, refreshed=$tokenChanged).")
                    }
                } else {
                    val resId = appContext.resources.getIdentifier(
                        RECAPTCHA_SITE_KEY_RES,
                        "string",
                        appContext.packageName
                    )
                    if (resId == 0) {
                        lastStatus = AppCheckDiagnosticStatus.ERROR_MISSING_RECAPTCHA_KEY
                        lastTokenError = "Resource string recaptcha_site_key tidak ditemukan."
                        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
                        return
                    }
                    val siteKey = appContext.getString(resId).trim()
                    when {
                        siteKey.isBlank() -> {
                            lastStatus = AppCheckDiagnosticStatus.ERROR_MISSING_RECAPTCHA_KEY
                            lastTokenError = "recaptcha_site_key kosong."
                            Log.e(TAG, "recaptcha_site_key resource string is blank.")
                        }
                        siteKey == PENDING_PUBLISH_PLACEHOLDER -> {
                            lastStatus = AppCheckDiagnosticStatus.ERROR_PENDING_RECAPTCHA_KEY
                            lastTokenError = "recaptcha_site_key masih placeholder pra-rilis."
                            Log.e(TAG, "recaptcha_site_key still holds pending-publish placeholder.")
                        }
                        else -> {
                            if (!providerInstalled) {
                                appCheck.installAppCheckProviderFactory(
                                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                                )
                                appCheck.setTokenAutoRefreshEnabled(true)
                                providerInstalled = true
                                lastTokenError = null
                                appCheck.getAppCheckToken(false)
                                    .addOnFailureListener { err ->
                                        lastTokenError = err.localizedMessage ?: err::class.simpleName
                                        Log.w(TAG, "App Check reCAPTCHA token pre-warm failed", err)
                                    }
                                Log.d(
                                    TAG,
                                    "RecaptchaAppCheckProviderFactory installed (package=${appContext.packageName})."
                                )
                            }
                            lastStatus = AppCheckDiagnosticStatus.READY_RELEASE_RECAPTCHA
                        }
                    }
                }
            } catch (e: Exception) {
                lastStatus = AppCheckDiagnosticStatus.ERROR_INIT_FAILED
                lastTokenError = e.localizedMessage ?: e::class.simpleName
                Log.e(TAG, "Failed to initialize Firebase App Check", e)
            }
        }
    }

    /**
     * Safe fallback for background entrypoints (Widgets, Media, Learning workers) when MainActivity
     * has not launched in the current process. Never call from Application.onCreate().
     */
    fun ensureConfigured(context: Context? = null): Boolean {
        val appCtx = context?.applicationContext
            ?: runCatching { FirebaseApp.getInstance().applicationContext }.getOrNull()
            ?: return false
        if (runCatching { FirebaseApp.getApps(appCtx).isEmpty() }.getOrDefault(true)) {
            return false
        }
        if (!providerInstalled) {
            configure(appCtx, null)
        }
        return providerInstalled
    }

    suspend fun awaitValidToken(
        context: Context? = null,
        forceRefresh: Boolean = false
    ): String? {
        val appCtx = context?.applicationContext
            ?: runCatching { FirebaseApp.getInstance().applicationContext }.getOrNull()
            ?: return null
        if (!ensureConfigured(appCtx)) return null

        val firebaseApp = runCatching { FirebaseApp.getInstance() }.getOrNull() ?: return null
        val appCheck = runCatching { FirebaseAppCheck.getInstance(firebaseApp) }.getOrNull() ?: return null

        return withTimeoutOrNull(TOKEN_AWAIT_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                appCheck.getAppCheckToken(forceRefresh)
                    .addOnSuccessListener { result ->
                        val token = result.token.trim()
                        if (token.isNotEmpty()) {
                            lastTokenError = null
                            if (cont.isActive) cont.resume(token)
                        } else {
                            lastTokenError = "Token App Check kosong."
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                    .addOnFailureListener { err ->
                        lastTokenError = err.localizedMessage ?: err::class.simpleName
                        Log.w(TAG, "Failed to obtain App Check token (forceRefresh=$forceRefresh)", err)
                        if (cont.isActive) cont.resume(null)
                    }
            }
        }
    }

    suspend fun <T> withTokenRetry(
        context: Context? = null,
        block: suspend () -> T
    ): T {
        awaitValidToken(context = context, forceRefresh = false)
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isAppCheckAuthError(e)) throw e
            Log.w(TAG, "Firebase AI call rejected with auth/App Check error; forcing single token refresh retry", e)
            val refreshed = awaitValidToken(context = context, forceRefresh = true)
            if (refreshed.isNullOrBlank()) {
                throw e
            }
            block()
        }
    }

    fun isAppCheckAuthError(t: Throwable?): Boolean {
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 5) {
            val msg = "${cur::class.simpleName.orEmpty()} ${cur.message.orEmpty()}".lowercase()
            if ("app check" in msg ||
                "appcheck" in msg ||
                "attestation" in msg ||
                "recaptcha" in msg ||
                "403" in msg ||
                "permission_denied" in msg
            ) {
                return true
            }
            cur = cur.cause
            depth++
        }
        return false
    }

    fun buildDiagnosticGuidance(): String {
        return when (lastStatus) {
            AppCheckDiagnosticStatus.ERROR_PENDING_RECAPTCHA_KEY ->
                "Verifikasi Firebase App Check gagal: recaptcha_site_key masih memakai placeholder pra-rilis."
            AppCheckDiagnosticStatus.ERROR_MISSING_RECAPTCHA_KEY ->
                "Verifikasi Firebase App Check gagal: recaptcha_site_key belum terpasang pada resource aplikasi."
            AppCheckDiagnosticStatus.READY_DEBUG_EPHEMERAL ->
                "Verifikasi Firebase App Check gagal (403). Build debug berjalan tanpa FIREBASE_APPCHECK_DEBUG_TOKEN yang terdaftar; gunakan emulator terprovision atau Release APK resmi yang ditandatangani key terdaftar."
            AppCheckDiagnosticStatus.ERROR_INIT_FAILED ->
                "Inisialisasi Firebase App Check gagal (${lastTokenError ?: "kesalahan konfigurasi"})."
            else -> {
                val tokenNote = lastTokenError?.takeIf { it.isNotBlank() }?.let { " Detail: $it." }.orEmpty()
                if (BuildConfig.DEBUG) {
                    "Verifikasi keamanan AI (Firebase App Check) gagal (403).$tokenNote " +
                        "Pastikan Debug Token atau SHA-256 keystore sudah tersinkron di proyek Firebase (gen-lang-client-0791638347)."
                } else {
                    "Verifikasi keamanan AI (Firebase App Check) gagal (403).$tokenNote " +
                        "Pastikan APK ditandatangani dengan keystore resmi yang SHA-256-nya terdaftar dan Play/reCAPTCHA tersedia di perangkat."
                }
            }
        }
    }

    internal fun resetForTesting() {
        synchronized(configLock) {
            providerInstalled = false
            lastAppliedDebugToken = null
            lastStatus = AppCheckDiagnosticStatus.UNINITIALIZED
            lastTokenError = null
        }
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    AppCheckConfig.configure(context, intent)
}

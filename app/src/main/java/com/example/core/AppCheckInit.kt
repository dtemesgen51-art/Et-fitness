package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val MODE_PREFS_NAME = "ethiofitness_app_check_mode"
private const val KEY_INJECTED_DEBUG_TOKEN = "has_injected_debug_token"

@Volatile
private var installedProviderTag: String? = null

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val appCtx = context.applicationContext ?: context
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            FirebaseApp.initializeApp(appCtx)
        }
        val app = FirebaseApp.getApps(appCtx).firstOrNull() ?: return
        val appCheck = FirebaseAppCheck.getInstance()

        if (modePrefsHasInjectedToken(appCtx) && !BuildConfig.DEBUG) {
            if (installedProviderTag != "debug:user_stored") {
                appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                installedProviderTag = "debug:user_stored"
                Log.d(TAG, "DebugAppCheckProviderFactory installed (user-saved token).")
            }
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = try {
                intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            } catch (_: Throwable) {
                null
            }
            val modePrefs = appCtx.getSharedPreferences(MODE_PREFS_NAME, Context.MODE_PRIVATE)

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = app.persistenceKey
                val debugPrefs = appCtx.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                modePrefs.edit()
                    .putBoolean(KEY_INJECTED_DEBUG_TOKEN, true)
                    .commit()

                if (installedProviderTag != "debug:$debugToken") {
                    appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                    installedProviderTag = "debug:$debugToken"
                }
                return
            }

            if (modePrefs.getBoolean(KEY_INJECTED_DEBUG_TOKEN, false)) {
                if (installedProviderTag != "debug:stored") {
                    appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                    installedProviderTag = "debug:stored"
                }
                return
            }

            if (installRecaptchaIfConfigured(appCtx, appCheck)) {
                val persistenceKey = app.persistenceKey
                appCtx.getSharedPreferences("$DEBUG_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
                    .edit()
                    .remove(DEBUG_SECRET_KEY)
                    .commit()
            } else if (installedProviderTag != "debug:fallback") {
                appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                installedProviderTag = "debug:fallback"
            }
        } else {
            installRecaptchaIfConfigured(appCtx, appCheck)
        }
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to initialize Firebase App Check", t)
    }
}

private fun modePrefsHasInjectedToken(context: Context): Boolean {
    return try {
        context.getSharedPreferences(MODE_PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_INJECTED_DEBUG_TOKEN, false)
    } catch (_: Throwable) {
        false
    }
}

fun applyUserAppCheckDebugToken(context: Context, rawToken: String) {
    val cleanToken = rawToken.trim()
    if (cleanToken.isEmpty()) return
    try {
        val appCtx = context.applicationContext ?: context
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            FirebaseApp.initializeApp(appCtx)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        appCtx.getSharedPreferences("$DEBUG_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
            .edit()
            .putString(DEBUG_SECRET_KEY, cleanToken)
            .commit()
        appCtx.getSharedPreferences(MODE_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INJECTED_DEBUG_TOKEN, true)
            .commit()
        val appCheck = FirebaseAppCheck.getInstance()
        appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        installedProviderTag = "debug:$cleanToken"
    } catch (t: Throwable) {
        Log.w(TAG, "Debug token saved; restart app to activate provider: ${t.message}")
    }
}

fun clearUserAppCheckDebugToken(context: Context) {
    try {
        val appCtx = context.applicationContext ?: context
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            FirebaseApp.initializeApp(appCtx)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        appCtx.getSharedPreferences("$DEBUG_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
            .edit()
            .remove(DEBUG_SECRET_KEY)
            .commit()
        appCtx.getSharedPreferences(MODE_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INJECTED_DEBUG_TOKEN, false)
            .commit()
        installedProviderTag = null
        configureAppCheck(appCtx, null)
    } catch (t: Throwable) {
        Log.w(TAG, "Could not clear App Check debug token: ${t.message}")
    }
}

private fun hasWebViewProvider(context: Context): Boolean {
    return try {
        val webViewPkg = android.webkit.WebView.getCurrentWebViewPackage()
        if (webViewPkg != null) return true
        val pm = context.packageManager
        val candidates = listOf(
            "com.google.android.webview",
            "com.android.webview",
            "com.android.chrome"
        )
        candidates.any { pkg ->
            try {
                pm.getPackageInfo(pkg, 0) != null
            } catch (_: Throwable) {
                false
            }
        }
    } catch (_: Throwable) {
        false
    }
}

private fun installRecaptchaIfConfigured(context: Context, appCheck: FirebaseAppCheck): Boolean {
    return try {
        val siteKey = context.getString(R.string.recaptcha_site_key)
        if (siteKey.isBlank()) {
            Log.e(TAG, "recaptcha_site_key resource string is blank.")
            return false
        }
        if (!hasWebViewProvider(context)) {
            Log.w(TAG, "No WebView provider detected; skipping reCAPTCHA App Check to prevent crash.")
            return false
        }
        if (installedProviderTag != "recaptcha:$siteKey") {
            appCheck.installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            installedProviderTag = "recaptcha:$siteKey"
        }
        true
    } catch (t: Throwable) {
        Log.w(TAG, "Recaptcha App Check unavailable on this device: ${t.message}")
        false
    }
}

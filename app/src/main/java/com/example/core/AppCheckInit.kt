package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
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
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var installedProviderTag: String? = null

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val appCheck = FirebaseAppCheck.getInstance()

        if (modePrefsHasInjectedToken(context) && !BuildConfig.DEBUG) {
            if (installedProviderTag != "debug:user_stored") {
                appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                installedProviderTag = "debug:user_stored"
                Log.d(TAG, "DebugAppCheckProviderFactory installed (user-saved token).")
            }
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
            val modePrefs = context.getSharedPreferences(MODE_PREFS_NAME, Context.MODE_PRIVATE)

            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val debugPrefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() ensures the secret is written before DebugAppCheckProviderFactory reads it.
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                modePrefs.edit()
                    .putBoolean(KEY_INJECTED_DEBUG_TOKEN, true)
                    .commit()
                Log.d(TAG, "App Check debug secret configured from Intent extra.")

                if (installedProviderTag != "debug:$debugToken") {
                    appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                    installedProviderTag = "debug:$debugToken"
                    Log.d(TAG, "DebugAppCheckProviderFactory installed (intent token).")
                }
                return
            }

            if (modePrefs.getBoolean(KEY_INJECTED_DEBUG_TOKEN, false)) {
                if (installedProviderTag != "debug:stored") {
                    appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                    installedProviderTag = "debug:stored"
                    Log.d(TAG, "DebugAppCheckProviderFactory installed (previously injected token).")
                }
                return
            }

            // Physical device running app-debug.apk directly (no emulator debug token injected):
            // prefer real reCAPTCHA Enterprise attestation so Firebase AI does not reject a random debug UUID.
            if (installRecaptchaIfConfigured(context, appCheck)) {
                // Remove any stale auto-generated random debug secret from earlier runs.
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                context.getSharedPreferences("$DEBUG_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
                    .edit()
                    .remove(DEBUG_SECRET_KEY)
                    .commit()
                Log.i(TAG, "No debug token injected; using RecaptchaAppCheckProviderFactory on device.")
            } else if (installedProviderTag != "debug:fallback") {
                appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                installedProviderTag = "debug:fallback"
                Log.w(TAG, "No debug token or reCAPTCHA site key found; falling back to DebugAppCheckProviderFactory.")
            }
        } else {
            installRecaptchaIfConfigured(context, appCheck)
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun modePrefsHasInjectedToken(context: Context): Boolean {
    return context.getSharedPreferences(MODE_PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_INJECTED_DEBUG_TOKEN, false)
}

fun applyUserAppCheckDebugToken(context: Context, rawToken: String) {
    val cleanToken = rawToken.trim()
    if (cleanToken.isEmpty()) return
    val appCtx = context.applicationContext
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
    try {
        val appCheck = FirebaseAppCheck.getInstance()
        appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        installedProviderTag = "debug:$cleanToken"
        Log.i(TAG, "User-supplied App Check debug token applied.")
    } catch (e: Exception) {
        Log.w(TAG, "Debug token saved; restart app to activate provider: ${e.message}")
    }
}

fun clearUserAppCheckDebugToken(context: Context) {
    val appCtx = context.applicationContext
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
}

private fun installRecaptchaIfConfigured(context: Context, appCheck: FirebaseAppCheck): Boolean {
    val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return false
    }
    val siteKey = context.getString(resId)
    if (siteKey.isBlank()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return false
    }
    if (installedProviderTag != "recaptcha:$siteKey") {
        appCheck.installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
        )
        installedProviderTag = "recaptcha:$siteKey"
        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
    }
    return true
}

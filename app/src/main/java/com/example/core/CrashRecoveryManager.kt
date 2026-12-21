package com.example.core

import android.app.Application
import android.content.Context
import android.os.Looper
import android.util.Log
import java.util.Locale

/**
 * Lightweight passive exception guard.
 * Logs errors and contains non-fatal background SDK/OEM worker exceptions without
 * ever relaunching the app into any Safe Mode or Recovery UI.
 */
object CrashRecoveryManager {
    private const val TAG = "EthioErrorLog"
    private const val LEGACY_PREFS_NAME = "ethiofitness_crash_guard"

    @Volatile
    private var installed = false

    private val NON_FATAL_BACKGROUND_KEYWORDS = listOf(
        "recaptcha",
        "appcheck",
        "app check",
        "playintegrity",
        "play.core",
        "profileinstaller",
        "chromium",
        "webview",
        "gms",
        "googleapiclient",
        "okhttp",
        "grpc",
        "firestore",
        "measurement",
        "phenotype",
        "emoji2",
        "font"
    )

    fun installGlobalHandler(application: Application) {
        if (installed) return
        installed = true
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val isMain = try {
                Looper.getMainLooper()?.thread === thread
            } catch (_: Throwable) {
                thread.name.equals("main", ignoreCase = true)
            }

            try {
                Log.e(TAG, "Uncaught exception on thread '${thread.name}' (main=$isMain)", throwable)
            } catch (_: Throwable) {
            }

            // Contain non-fatal background SDK/OEM thread errors so they cannot kill the UI.
            if (!isMain && (shouldSwallowBackgroundCrash(throwable) ||
                    (throwable !is OutOfMemoryError && throwable !is InternalError))
            ) {
                Log.w(TAG, "Contained background exception on '${thread.name}'.")
                return@setDefaultUncaughtExceptionHandler
            }

            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun shouldSwallowBackgroundCrash(throwable: Throwable): Boolean {
        val text = buildString {
            var current: Throwable? = throwable
            var depth = 0
            while (current != null && depth < 5) {
                append(current::class.java.name).append(' ')
                append(current.message.orEmpty()).append(' ')
                current.stackTrace.take(8).forEach { frame ->
                    append(frame.className).append(' ')
                }
                current = current.cause
                depth++
            }
        }.lowercase(Locale.US)
        return NON_FATAL_BACKGROUND_KEYWORDS.any { it in text }
    }

    fun clearLegacyCrashState(context: Context) {
        try {
            val appCtx = context.applicationContext ?: context
            appCtx.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        } catch (_: Throwable) {
        }
    }
}

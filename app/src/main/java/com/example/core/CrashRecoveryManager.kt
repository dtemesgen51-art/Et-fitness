package com.example.core

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Looper
import android.os.Process
import android.util.Log
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

data class CrashDiagnosticReport(
    val timestamp: String,
    val threadName: String,
    val isMainThread: Boolean,
    val exceptionClass: String,
    val message: String,
    val androidVersion: String,
    val deviceModel: String,
    val stackTrace: String
) {
    fun formatForCopy(): String = buildString {
        appendLine("EthioFitness Diagnostic Report")
        appendLine("Time: $timestamp")
        appendLine("Device: $deviceModel (Android $androidVersion)")
        appendLine("Thread: $threadName (main=$isMainThread)")
        appendLine("Error: $exceptionClass: $message")
        appendLine()
        append(stackTrace)
    }
}

object CrashRecoveryManager {
    private const val TAG = "EthioCrashGuard"
    private const val PREFS_NAME = "ethiofitness_crash_guard"
    private const val KEY_CRASH_TIMESTAMP = "last_crash_timestamp"
    private const val KEY_CRASH_THREAD = "last_crash_thread"
    private const val KEY_CRASH_IS_MAIN = "last_crash_is_main"
    private const val KEY_CRASH_CLASS = "last_crash_class"
    private const val KEY_CRASH_MESSAGE = "last_crash_message"
    private const val KEY_CRASH_TRACE = "last_crash_trace"
    private const val KEY_CONSECUTIVE_CRASHES = "consecutive_launch_crashes"
    private const val KEY_LAST_AUTO_RELAUNCH_MS = "last_auto_relaunch_ms"
    private const val KEY_LAST_CRASH_MS = "last_crash_ms"

    const val EXTRA_SAFE_MODE = "com.example.extra.SAFE_MODE"
    private const val RELAUNCH_COOLDOWN_MS = 60_000L
    private const val MAX_TRACE_LENGTH = 3_800

    @Volatile
    private var installed = false

    @Volatile
    private var handlingFatal = false

    @Volatile
    private var currentActivityInSafeMode = false

    fun setInSafeMode(active: Boolean) {
        currentActivityInSafeMode = active
    }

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
        val appCtx = application.applicationContext ?: application
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val isMain = try {
                Looper.getMainLooper()?.thread === thread
            } catch (_: Throwable) {
                thread.name.equals("main", ignoreCase = true)
            }

            try {
                Log.e(TAG, "Uncaught exception on thread '${thread.name}' (main=$isMain)", throwable)
                recordException(
                    context = appCtx,
                    threadName = thread.name,
                    isMainThread = isMain,
                    throwable = throwable
                )
            } catch (_: Throwable) {
                // Never throw from crash handler
            }

            // Swallow non-fatal background SDK/OEM worker exceptions so the app doesn't vanish silently.
            if (!isMain && shouldSwallowBackgroundCrash(throwable)) {
                Log.w(TAG, "Contained background SDK/OEM error on '${thread.name}' to keep app alive.")
                return@setDefaultUncaughtExceptionHandler
            }

            // For non-main errors that aren't fatal VM errors, keep the UI alive rather than silently closing.
            if (!isMain && throwable !is OutOfMemoryError && throwable !is InternalError) {
                Log.w(TAG, "Contained non-fatal background crash on '${thread.name}'.")
                return@setDefaultUncaughtExceptionHandler
            }

            // Never auto-relaunch if Safe Mode itself crashed or we're already handling a fatal crash.
            if (handlingFatal || currentActivityInSafeMode) {
                defaultHandler?.uncaughtException(thread, throwable)
                return@setDefaultUncaughtExceptionHandler
            }
            handlingFatal = true

            val launchedSafeMode = try {
                relaunchIntoSafeModeIfAllowed(appCtx)
            } catch (_: Throwable) {
                false
            }

            if (launchedSafeMode) {
                try {
                    Thread.sleep(200L)
                } catch (_: InterruptedException) {
                }
                Process.killProcess(Process.myPid())
                exitProcess(10)
            } else {
                defaultHandler?.uncaughtException(thread, throwable)
            }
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

    private fun relaunchIntoSafeModeIfAllowed(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastRelaunch = prefs.getLong(KEY_LAST_AUTO_RELAUNCH_MS, 0L)
        if (now - lastRelaunch < RELAUNCH_COOLDOWN_MS) {
            return false
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: return false
        prefs.edit()
            .putLong(KEY_LAST_AUTO_RELAUNCH_MS, now)
            .commit()
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                Intent.FLAG_ACTIVITY_NO_ANIMATION
        )
        launchIntent.putExtra(EXTRA_SAFE_MODE, true)
        context.startActivity(launchIntent)
        return true
    }

    fun recordException(
        context: Context,
        threadName: String,
        isMainThread: Boolean,
        throwable: Throwable
    ) {
        try {
            val appCtx = context.applicationContext ?: context
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val trace = sw.toString().take(MAX_TRACE_LENGTH)
            val now = System.currentTimeMillis()
            val formattedTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(now))
            val prevCount = prefs.getInt(KEY_CONSECUTIVE_CRASHES, 0)
            val nextCount = if (isMainThread) (prevCount + 1).coerceAtMost(10) else prevCount

            prefs.edit()
                .putString(KEY_CRASH_TIMESTAMP, formattedTime)
                .putString(KEY_CRASH_THREAD, threadName.take(64))
                .putBoolean(KEY_CRASH_IS_MAIN, isMainThread)
                .putString(KEY_CRASH_CLASS, throwable::class.java.simpleName.ifBlank { throwable::class.java.name })
                .putString(KEY_CRASH_MESSAGE, (throwable.message ?: "Unexpected error").take(600))
                .putString(KEY_CRASH_TRACE, trace)
                .putLong(KEY_LAST_CRASH_MS, now)
                .putInt(KEY_CONSECUTIVE_CRASHES, nextCount)
                .commit()
        } catch (_: Throwable) {
        }
    }

    fun shouldEnterSafeMode(context: Context, intent: Intent?): Boolean {
        return try {
            if (intent?.getBooleanExtra(EXTRA_SAFE_MODE, false) == true) return true
            val prefs = (context.applicationContext ?: context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val consecutive = prefs.getInt(KEY_CONSECUTIVE_CRASHES, 0)
            val lastCrashMs = prefs.getLong(KEY_LAST_CRASH_MS, 0L)
            consecutive >= 2 && (System.currentTimeMillis() - lastCrashMs) < 5 * 60_000L
        } catch (_: Throwable) {
            false
        }
    }

    fun markLaunchHealthy(context: Context) {
        try {
            val prefs = (context.applicationContext ?: context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putInt(KEY_CONSECUTIVE_CRASHES, 0)
                .apply()
        } catch (_: Throwable) {
        }
    }

    fun getLastCrashReport(context: Context): CrashDiagnosticReport? {
        return try {
            val prefs = (context.applicationContext ?: context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val cls = prefs.getString(KEY_CRASH_CLASS, null) ?: return null
            CrashDiagnosticReport(
                timestamp = prefs.getString(KEY_CRASH_TIMESTAMP, "Unknown").orEmpty(),
                threadName = prefs.getString(KEY_CRASH_THREAD, "unknown").orEmpty(),
                isMainThread = prefs.getBoolean(KEY_CRASH_IS_MAIN, true),
                exceptionClass = cls,
                message = prefs.getString(KEY_CRASH_MESSAGE, "No details").orEmpty(),
                androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                stackTrace = prefs.getString(KEY_CRASH_TRACE, "").orEmpty()
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun clearCrashState(context: Context) {
        try {
            val prefs = (context.applicationContext ?: context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putInt(KEY_CONSECUTIVE_CRASHES, 0)
                .remove(KEY_CRASH_CLASS)
                .remove(KEY_CRASH_MESSAGE)
                .remove(KEY_CRASH_TRACE)
                .remove(KEY_CRASH_TIMESTAMP)
                .remove(KEY_CRASH_THREAD)
                .remove(KEY_LAST_CRASH_MS)
                .commit()
        } catch (_: Throwable) {
        }
    }

    fun clearNonAuthLocalCaches(context: Context) {
        val appCtx = context.applicationContext ?: context
        val prefsToClear = listOf(
            "ethiofitness_offline_cache",
            "ethiofitness_renewal_prefs",
            "ethiofitness_app_check_mode",
            "ethiofitness_theme_prefs"
        )
        prefsToClear.forEach { name ->
            runCatching {
                appCtx.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
            }
        }
        runCatching {
            appCtx.cacheDir?.deleteRecursively()
        }
        clearCrashState(appCtx)
    }
}

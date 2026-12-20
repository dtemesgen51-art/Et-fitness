package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface FirebaseConnectionStatus {
    data object Idle : FirebaseConnectionStatus
    data object Connected : FirebaseConnectionStatus
    data class Unavailable(val reason: String) : FirebaseConnectionStatus
}

/**
 * Explicit, lazy, online-only Firebase connection manager.
 *
 * Bypasses automatic FirebaseInitProvider startup and disables Firestore disk/offline
 * LevelDB caching (uses MemoryCacheSettings) so corrupted device caches or missing
 * Play Services can never crash app startup.
 */
object FirebaseConnectionManager {
    private const val TAG = "EthioFirebaseConn"

    private val lock = Any()

    @Volatile
    private var initializedApp: FirebaseApp? = null

    @Volatile
    private var initializedAuth: FirebaseAuth? = null

    @Volatile
    private var initializedDb: FirebaseFirestore? = null

    private val _status = MutableStateFlow<FirebaseConnectionStatus>(FirebaseConnectionStatus.Idle)
    val status: StateFlow<FirebaseConnectionStatus> = _status.asStateFlow()

    private fun readStringSafe(context: Context, resId: Int): String {
        return try {
            context.getString(resId).trim()
        } catch (_: Throwable) {
            ""
        }
    }

    /**
     * Connects Firebase explicitly using FirebaseOptions built from generated resources.
     * Never throws; returns true when FirebaseApp + FirebaseAuth are ready.
     */
    fun ensureConnected(context: Context): Boolean {
        initializedApp?.let {
            if (_status.value !is FirebaseConnectionStatus.Connected) {
                _status.value = FirebaseConnectionStatus.Connected
            }
            return true
        }

        synchronized(lock) {
            initializedApp?.let { return true }
            val appCtx = context.applicationContext ?: context
            return try {
                val existing = try {
                    FirebaseApp.getApps(appCtx).firstOrNull()
                } catch (_: Throwable) {
                    null
                }

                val app = existing ?: run {
                    val projectId = readStringSafe(appCtx, R.string.project_id)
                    val appId = readStringSafe(appCtx, R.string.google_app_id)
                    val apiKey = readStringSafe(appCtx, R.string.google_api_key)
                    val senderId = readStringSafe(appCtx, R.string.gcm_defaultSenderId)
                    val bucket = readStringSafe(appCtx, R.string.google_storage_bucket)

                    if (projectId.isBlank() || appId.isBlank() || apiKey.isBlank()) {
                        val msg = "Firebase configuration missing (project/app/key)."
                        Log.w(TAG, msg)
                        _status.value = FirebaseConnectionStatus.Unavailable(msg)
                        return false
                    }

                    val optionsBuilder = FirebaseOptions.Builder()
                        .setProjectId(projectId)
                        .setApplicationId(appId)
                        .setApiKey(apiKey)

                    if (senderId.isNotBlank()) optionsBuilder.setGcmSenderId(senderId)
                    if (bucket.isNotBlank()) optionsBuilder.setStorageBucket(bucket)

                    FirebaseApp.initializeApp(appCtx, optionsBuilder.build())
                }

                if (app == null) {
                    _status.value = FirebaseConnectionStatus.Unavailable("Firebase could not start on this device.")
                    return false
                }

                initializedApp = app
                _status.value = FirebaseConnectionStatus.Connected
                Log.i(TAG, "Firebase connected explicitly (online-only mode): ${app.options.projectId}")
                true
            } catch (t: Throwable) {
                val msg = t.localizedMessage ?: t::class.java.simpleName
                Log.e(TAG, "Firebase connection failed safely; continuing without Firebase: $msg", t)
                _status.value = FirebaseConnectionStatus.Unavailable(msg)
                false
            }
        }
    }

    fun getAppOrNull(context: Context): FirebaseApp? {
        if (!ensureConnected(context)) return null
        return initializedApp
    }

    fun getAuthOrNull(context: Context): FirebaseAuth? {
        initializedAuth?.let { return it }
        val app = getAppOrNull(context) ?: return null
        return synchronized(lock) {
            initializedAuth?.let { return it }
            try {
                val auth = FirebaseAuth.getInstance(app)
                initializedAuth = auth
                auth
            } catch (t: Throwable) {
                val msg = t.localizedMessage ?: t::class.java.simpleName
                Log.e(TAG, "FirebaseAuth unavailable safely: $msg", t)
                _status.value = FirebaseConnectionStatus.Unavailable(msg)
                null
            }
        }
    }

    /**
     * Returns the named Firestore instance configured with MemoryCacheSettings (NO offline disk cache).
     * Never falls back to the unprovisioned (default) database.
     */
    fun getFirestoreOrNull(context: Context): FirebaseFirestore? {
        initializedDb?.let { return it }
        val app = getAppOrNull(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val databaseId = readStringSafe(appCtx, R.string.firestore_database_id)
        if (databaseId.isBlank()) {
            Log.e(TAG, "firestore_database_id string resource is missing or blank.")
            _status.value = FirebaseConnectionStatus.Unavailable("Firestore database ID missing.")
            return null
        }

        return synchronized(lock) {
            initializedDb?.let { return it }
            try {
                val db = FirebaseFirestore.getInstance(app, databaseId)
                try {
                    val onlineOnlySettings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                        .build()
                    db.firestoreSettings = onlineOnlySettings
                    Log.i(TAG, "Firestore configured with online-only MemoryCacheSettings for $databaseId")
                } catch (t: Throwable) {
                    Log.w(TAG, "Firestore settings already applied; continuing: ${t.message}")
                }
                initializedDb = db
                db
            } catch (t: Throwable) {
                val msg = t.localizedMessage ?: t::class.java.simpleName
                Log.e(TAG, "Firestore unavailable safely: $msg", t)
                _status.value = FirebaseConnectionStatus.Unavailable(msg)
                null
            }
        }
    }

    fun getDatabaseId(context: Context): String =
        readStringSafe(context.applicationContext ?: context, R.string.firestore_database_id)

    fun resetAndRetry(context: Context): Boolean {
        synchronized(lock) {
            initializedDb = null
            initializedAuth = null
            initializedApp = null
            _status.value = FirebaseConnectionStatus.Idle
        }
        return ensureConnected(context)
    }
}

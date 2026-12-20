package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

object EthioFirestoreProvider {
    private const val TAG = "EthioFirestore"
    private const val CACHE_SIZE_BYTES = 100L * 1024L * 1024L // 100 MB offline disk cache

    private val lock = Any()

    @Volatile
    private var configuredDb: FirebaseFirestore? = null

    fun getDatabaseOrNull(context: Context): FirebaseFirestore? {
        return try {
            getDatabase(context)
        } catch (t: Throwable) {
            Log.e(TAG, "Firestore completely unavailable on this device: ${t.message}", t)
            null
        }
    }

    fun getDatabase(context: Context): FirebaseFirestore {
        configuredDb?.let { return it }
        synchronized(lock) {
            configuredDb?.let { return it }
            val appCtx = context.applicationContext ?: context
            try {
                if (FirebaseApp.getApps(appCtx).isEmpty()) {
                    FirebaseApp.initializeApp(appCtx)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "FirebaseApp init skipped or failed: ${t.message}")
            }
            val databaseId = try {
                appCtx.getString(R.string.firestore_database_id)
            } catch (_: Throwable) {
                ""
            }
            val db = try {
                if (databaseId.isNotBlank()) {
                    FirebaseFirestore.getInstance(databaseId)
                } else {
                    FirebaseFirestore.getInstance()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Named Firestore init failed for $databaseId; falling back to default.", t)
                FirebaseFirestore.getInstance()
            }
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(CACHE_SIZE_BYTES)
                            .build()
                    )
                    .build()
                db.firestoreSettings = settings
                Log.i(TAG, "Firestore persistent offline cache enabled (100 MB) for $databaseId")
            } catch (t: Throwable) {
                Log.w(TAG, "Firestore settings already initialized or unavailable; keeping default cache.", t)
            }
            configuredDb = db
            return db
        }
    }

    fun isNetworkAvailable(context: Context?): Boolean {
        if (context == null) return true
        return try {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } catch (_: Exception) {
            true
        }
    }
}

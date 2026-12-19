package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

object EthioFirestoreProvider {
    private const val TAG = "EthioFirestore"
    private const val CACHE_SIZE_BYTES = 100L * 1024L * 1024L // 100 MB offline disk cache

    private val lock = Any()

    @Volatile
    private var configuredDb: FirebaseFirestore? = null

    fun getDatabase(context: Context): FirebaseFirestore {
        configuredDb?.let { return it }
        synchronized(lock) {
            configuredDb?.let { return it }
            val appCtx = context.applicationContext
            val databaseId = appCtx.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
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
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Firestore settings already initialized; keeping existing cache config.", e)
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

package com.example.data

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Thin facade over [FirebaseConnectionManager] configured strictly for online-only
 * MemoryCacheSettings (no persistent offline LevelDB cache) on the named Firestore database.
 */
object EthioFirestoreProvider {
    fun getDatabaseOrNull(context: Context): FirebaseFirestore? =
        FirebaseConnectionManager.getFirestoreOrNull(context)

    fun getDatabase(context: Context): FirebaseFirestore =
        FirebaseConnectionManager.getFirestoreOrNull(context)
            ?: throw IllegalStateException("Firebase Firestore is currently unavailable on this device.")
}

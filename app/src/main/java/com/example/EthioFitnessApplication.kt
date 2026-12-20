package com.example

import android.app.Application
import android.content.Context
import android.util.Log
import com.example.core.CrashRecoveryManager
import com.example.core.EthioNotificationHelper
import com.example.core.configureAppCheck
import com.example.data.EthioFirestoreProvider
import com.google.firebase.FirebaseApp

class EthioFitnessApplication : Application() {
    override fun attachBaseContext(base: Context?) {
        super.attachBaseContext(base)
        runCatching {
            CrashRecoveryManager.installGlobalHandler(this)
        }
    }

    override fun onCreate() {
        super.onCreate()
        runCatching {
            CrashRecoveryManager.installGlobalHandler(this)
        }
        runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        }.onFailure { err ->
            Log.w("EthioApp", "FirebaseApp init deferred: ${err.message}")
        }
        runCatching {
            configureAppCheck(this, null)
        }.onFailure { err ->
            Log.w("EthioApp", "App Check init deferred: ${err.message}")
        }
        runCatching {
            EthioFirestoreProvider.getDatabaseOrNull(this)
        }.onFailure { err ->
            Log.w("EthioApp", "Firestore init deferred: ${err.message}")
        }
        runCatching {
            EthioNotificationHelper.ensureChannels(this)
        }
    }
}

package com.example

import android.app.Application
import android.content.Context
import com.example.core.CrashRecoveryManager
import com.example.core.EthioNotificationHelper

/**
 * Lightweight Application entry point.
 * Intentionally avoids eager Firebase, App Check, reCAPTCHA, or Firestore disk cache
 * initialization so app launch is fast and immune to SDK startup crashes.
 */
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
            EthioNotificationHelper.ensureChannels(this)
        }
    }
}

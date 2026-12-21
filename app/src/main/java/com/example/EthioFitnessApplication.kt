package com.example

import android.app.Application
import android.content.Context
import com.example.core.CrashRecoveryManager

/**
 * Ultra-lightweight Application entry point.
 * Defers Firebase, App Check, notification channels, and Credential Manager until after
 * MainActivity renders its first frame so cold start cannot crash on any Android device.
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
    }
}

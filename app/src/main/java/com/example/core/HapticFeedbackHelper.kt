package com.example.core

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Lightweight, Compose-safe haptic feedback helpers backed by native Android
 * [HapticFeedbackConstants] with backward-compatible fallbacks below API 30.
 */
object EthioHaptics {

    fun tap(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            HapticFeedbackConstants.CLOCK_TICK
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }

    fun success(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }
}

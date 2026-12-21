package com.example.core

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

data class BiometricCapability(
    val isAvailable: Boolean,
    val statusLabel: String
)

/**
 * Biometric authentication helper compatible with Android 8–16, including Samsung Galaxy A20e.
 * Uses BIOMETRIC_STRONG or DEVICE_CREDENTIAL on API 30+, and BIOMETRIC_WEAK on API 26–29.
 */
object BiometricAuthHelper {
    private const val PREFS_NAME = "ethiofitness_security_prefs"
    private const val KEY_BIOMETRIC_LOCK_ENABLED = "biometric_app_lock_enabled"

    fun isLockEnabled(context: Context): Boolean {
        return try {
            (context.applicationContext ?: context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_BIOMETRIC_LOCK_ENABLED, false)
        } catch (_: Throwable) {
            false
        }
    }

    fun setLockEnabled(context: Context, enabled: Boolean) {
        try {
            (context.applicationContext ?: context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_BIOMETRIC_LOCK_ENABLED, enabled)
                .apply()
        } catch (_: Throwable) {
        }
    }

    fun checkCapability(context: Context): BiometricCapability {
        return try {
            val mgr = BiometricManager.from(context)
            val authenticators = allowedAuthenticators()
            when (mgr.canAuthenticate(authenticators)) {
                BiometricManager.BIOMETRIC_SUCCESS ->
                    BiometricCapability(true, "Fingerprint / Face / Device Lock Ready")
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    BiometricCapability(false, "Enroll a fingerprint or screen lock in Android Settings")
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                    BiometricCapability(false, "No biometric sensor detected on this device")
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                    BiometricCapability(false, "Biometric sensor temporarily unavailable")
                else ->
                    BiometricCapability(false, "Biometric authentication unavailable")
            }
        } catch (_: Throwable) {
            BiometricCapability(false, "Biometric check unavailable")
        }
    }

    fun prompt(
        activity: FragmentActivity,
        title: String = "Unlock EthioFitness Vault",
        subtitle: String = "Confirm your fingerprint, face, or screen lock to access encrypted data",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errString.toString().ifBlank { "Authentication cancelled." })
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onError("Not recognized. Try again or use MFA code.")
                }
            }

            val prompt = BiometricPrompt(activity, executor, callback)
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(allowedAuthenticators())

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                builder.setNegativeButtonText("Use MFA / Cancel")
            }

            prompt.authenticate(builder.build())
        } catch (t: Throwable) {
            onError(t.localizedMessage ?: "Biometric prompt failed.")
        }
    }

    private fun allowedAuthenticators(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
    }
}

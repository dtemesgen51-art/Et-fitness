package com.example.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object SecurityEncryptionHelper {
    private const val TAG = "EthioSecurityVault"
    private const val KEY_ALIAS = "ethiofitness_aes256_gcm_vault"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFS_NAME = "ethiofitness_encrypted_vault"
    private const val FALLBACK_KEY_PREF = "enc_fallback_aes256_b64"
    private const val KEY_MEDICAL_PREFIX = "enc_medical_"
    private const val KEY_PROFILE_CACHE_PREFIX = "enc_profile_meta_"
    private const val KEY_ALARMS = "enc_alarms_json"

    // Salted SHA-256 verification digest for the owner's Admin unlock passcode.
    private const val ADMIN_SALT = "EthioFitAdminSalt_v1:"
    private const val ADMIN_PASSCODE_SHA256_HEX =
        "c5529b7e8b604201c922798a883877d4cbf5d7123a8c15ecb5c723ce655ffcda"

    fun verifyAdminPasscode(input: String): Boolean {
        val candidateBytes = MessageDigest.getInstance("SHA-256")
            .digest((ADMIN_SALT + input.trim()).toByteArray(Charsets.UTF_8))
        val expectedBytes = ADMIN_PASSCODE_SHA256_HEX.chunked(2)
            .map { it.toInt(16).toByte() }
            .toByteArray()
        return MessageDigest.isEqual(candidateBytes, expectedBytes)
    }

    fun generateOneTimeOtpCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        val body = (1..6).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
        return "EF-$body"
    }

    fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Encrypts arbitrary JSON text into a portable passphrase-protected AES-256-GCM envelope
     * suitable for uploading to Google Drive, OneDrive, Samsung Cloud, or custom HTTPS sync servers.
     */
    fun encryptBackup(plainJson: String, passphrase: String): String {
        require(passphrase.length >= 8) { "Passphrase must be at least 8 characters." }
        val iterations = 100_000
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val key = derivePassphraseKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "efbk1:$iterations:$saltB64:$ivB64:$dataB64"
    }

    /**
     * Decrypts a portable `efbk1:` AES-256-GCM backup envelope using the user's passphrase.
     */
    fun decryptBackup(envelope: String, passphrase: String): String {
        val parts = envelope.trim().split(":")
        require(parts.size == 5 && parts[0] == "efbk1") { "Invalid encrypted backup format." }
        val iterations = parts[1].toIntOrNull()?.coerceIn(10_000, 500_000)
            ?: throw IllegalArgumentException("Invalid backup key derivation settings.")
        val salt = Base64.decode(parts[2], Base64.NO_WRAP)
        val iv = Base64.decode(parts[3], Base64.NO_WRAP)
        val cipherBytes = Base64.decode(parts[4], Base64.NO_WRAP)
        val key = derivePassphraseKey(passphrase, salt, iterations)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    private fun derivePassphraseKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(derived, "AES")
    }

    fun isKeystoreEncryptionActive(context: Context? = null): Boolean {
        return try {
            resolveSecretKey(context) != null
        } catch (_: Throwable) {
            false
        }
    }

    fun isVaultHealthy(context: Context): Boolean {
        return try {
            val probeKey = "_vault_probe_check"
            val probeValue = "ok_${System.currentTimeMillis()}"
            saveEncryptedString(context, probeKey, probeValue)
            val roundTrip = readEncryptedString(context, probeKey)
            removeEncryptedString(context, probeKey)
            roundTrip == probeValue
        } catch (_: Throwable) {
            false
        }
    }

    fun saveEncryptedString(context: Context, key: String, plainText: String) {
        try {
            val appCtx = context.applicationContext ?: context
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            var encrypted = encrypt(plainText, appCtx)
            if (encrypted != null) {
                prefs.edit().putString(key, encrypted).commit()
                if (decrypt(encrypted, appCtx) == plainText) {
                    return
                }
                Log.w(TAG, "Keystore round-trip mismatch; re-encrypting with app-private AES-256 fallback.")
            }
            encrypted = encryptWithFallbackKey(plainText, appCtx)
            if (encrypted != null) {
                prefs.edit().putString(key, encrypted).commit()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Encrypted save skipped: ${t.message}")
        }
    }

    fun readEncryptedString(context: Context, key: String): String? {
        return try {
            val appCtx = context.applicationContext ?: context
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val encoded = prefs.getString(key, null) ?: return null
            decrypt(encoded, appCtx)
        } catch (t: Throwable) {
            Log.w(TAG, "Encrypted read skipped: ${t.message}")
            null
        }
    }

    fun removeEncryptedString(context: Context, key: String) {
        try {
            val appCtx = context.applicationContext ?: context
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().remove(key).commit()
        } catch (t: Throwable) {
            Log.w(TAG, "Encrypted remove skipped: ${t.message}")
        }
    }

    fun saveEncryptedMedicalCache(
        context: Context,
        uid: String,
        condition: String,
        medications: String
    ) {
        val combined = "${condition.replace("|", " ")}|${medications.replace("|", " ")}"
        saveEncryptedString(context, "$KEY_MEDICAL_PREFIX$uid", combined)
    }

    fun saveEncryptedProfileSnapshot(
        context: Context,
        uid: String,
        username: String,
        phoneNumber: String,
        email: String
    ) {
        val combined = listOf(username, phoneNumber, email)
            .joinToString("|") { it.replace("|", " ") }
        saveEncryptedString(context, "$KEY_PROFILE_CACHE_PREFIX$uid", combined)
    }

    fun saveEncryptedAlarms(context: Context, serializedAlarms: String) {
        saveEncryptedString(context, KEY_ALARMS, serializedAlarms)
    }

    fun readEncryptedAlarms(context: Context): String? {
        return readEncryptedString(context, KEY_ALARMS)
    }

    fun encrypt(plainText: String, context: Context? = null): String? {
        return try {
            val key = resolveSecretKey(context) ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
            "v1:$ivB64:$dataB64"
        } catch (t: Throwable) {
            Log.w(TAG, "Primary key encrypt retry: ${t.message}")
            encryptWithFallbackKey(plainText, context)
        }
    }

    fun decrypt(payload: String, context: Context? = null): String? {
        val parts = payload.split(":")
        if (parts.size != 3 || parts[0] != "v1") return null
        val iv = try {
            Base64.decode(parts[1], Base64.NO_WRAP)
        } catch (_: Throwable) {
            return null
        }
        val cipherBytes = try {
            Base64.decode(parts[2], Base64.NO_WRAP)
        } catch (_: Throwable) {
            return null
        }

        try {
            val key = getOrCreateKeystoreSecretKey()
            if (key != null) {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Keystore decrypt fallback: ${t.message}")
        }

        return try {
            val fallback = getOrCreateFallbackKey(context) ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, fallback, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (t: Throwable) {
            Log.w(TAG, "Decryption skipped: ${t.message}")
            null
        }
    }

    private fun encryptWithFallbackKey(plainText: String, context: Context?): String? {
        return try {
            val key = getOrCreateFallbackKey(context) ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(cipher.doFinal(plainText.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
            "v1:$ivB64:$dataB64"
        } catch (t: Throwable) {
            Log.w(TAG, "Fallback encryption failed: ${t.message}")
            null
        }
    }

    private fun resolveSecretKey(context: Context?): SecretKey? {
        return getOrCreateKeystoreSecretKey() ?: getOrCreateFallbackKey(context)
    }

    private fun getOrCreateKeystoreSecretKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            if (existing != null) return existing

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            generator.generateKey()
        } catch (t: Throwable) {
            Log.w(TAG, "AndroidKeyStore unavailable, using AES-256 fallback: ${t.message}")
            try {
                val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                if (keyStore.containsAlias(KEY_ALIAS)) {
                    keyStore.deleteEntry(KEY_ALIAS)
                }
            } catch (_: Throwable) {
            }
            null
        }
    }

    private fun getOrCreateFallbackKey(context: Context?): SecretKey? {
        if (context == null) return null
        return try {
            val appCtx = context.applicationContext ?: context
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existingB64 = prefs.getString(FALLBACK_KEY_PREF, null)
            if (!existingB64.isNullOrBlank()) {
                val bytes = Base64.decode(existingB64, Base64.NO_WRAP)
                return SecretKeySpec(bytes, "AES")
            }
            val keyBytes = ByteArray(32).apply { SecureRandom().nextBytes(this) }
            prefs.edit().putString(FALLBACK_KEY_PREF, Base64.encodeToString(keyBytes, Base64.NO_WRAP)).commit()
            SecretKeySpec(keyBytes, "AES")
        } catch (_: Throwable) {
            null
        }
    }
}

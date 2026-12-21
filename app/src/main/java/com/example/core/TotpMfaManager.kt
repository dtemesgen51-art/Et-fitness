package com.example.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class MfaState(
    val enabled: Boolean = false,
    val secretBase32: String = "",
    val accountLabel: String = "",
    val recoveryCodesRemaining: Int = 0,
    val lastVerifiedAtMillis: Long = 0L
)

/**
 * RFC 6238 TOTP Multi-Factor Authentication manager backed by the encrypted local vault.
 * Generates Base32 secrets, otpauth:// URIs for authenticator apps, live 6-digit codes,
 * and SHA-256 hashed single-use recovery codes.
 */
object TotpMfaManager {
    private const val KEY_MFA_JSON = "enc_mfa_totp_state"
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val TIME_STEP_SECONDS = 30L
    private const val CODE_DIGITS = 6

    fun loadState(context: Context): MfaState {
        return try {
            val raw = SecurityEncryptionHelper.readEncryptedString(context, KEY_MFA_JSON) ?: return MfaState()
            val o = JSONObject(raw)
            val hashes = o.optJSONArray("recoveryHashes") ?: JSONArray()
            MfaState(
                enabled = o.optBoolean("enabled", false),
                secretBase32 = o.optString("secretBase32", ""),
                accountLabel = o.optString("accountLabel", ""),
                recoveryCodesRemaining = hashes.length(),
                lastVerifiedAtMillis = o.optLong("lastVerifiedMs", 0L)
            )
        } catch (_: Throwable) {
            MfaState()
        }
    }

    fun generateSecretBase32(bytesLength: Int = 20): String {
        val raw = ByteArray(bytesLength).apply { SecureRandom().nextBytes(this) }
        return encodeBase32(raw)
    }

    fun buildOtpAuthUri(accountLabel: String, secretBase32: String): String {
        val safeAccount = URLEncoder.encode(accountLabel.ifBlank { "EthioFitnessUser" }, "UTF-8")
        val issuer = URLEncoder.encode("EthioFitness", "UTF-8")
        return "otpauth://totp/$issuer:$safeAccount?secret=$secretBase32&issuer=$issuer&algorithm=SHA1&digits=$CODE_DIGITS&period=$TIME_STEP_SECONDS"
    }

    fun generateCurrentCode(secretBase32: String, nowMillis: Long = System.currentTimeMillis()): String {
        val step = (nowMillis / 1000L) / TIME_STEP_SECONDS
        return computeTotp(secretBase32, step)
    }

    fun secondsRemainingInWindow(nowMillis: Long = System.currentTimeMillis()): Int {
        val elapsed = ((nowMillis / 1000L) % TIME_STEP_SECONDS).toInt()
        return (TIME_STEP_SECONDS.toInt() - elapsed).coerceIn(1, TIME_STEP_SECONDS.toInt())
    }

    fun verifyCode(secretBase32: String, inputCode: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val clean = inputCode.filter { it.isDigit() }
        if (clean.length != CODE_DIGITS || secretBase32.isBlank()) return false
        val step = (nowMillis / 1000L) / TIME_STEP_SECONDS
        return (-1L..1L).any { offset ->
            computeTotp(secretBase32, step + offset) == clean
        }
    }

    /**
     * Enables MFA after the user confirms a valid TOTP code and returns 8 plaintext
     * single-use recovery codes to display once (only SHA-256 hashes are persisted).
     */
    fun enableMfa(context: Context, accountLabel: String, secretBase32: String): List<String> {
        val recoveryCodes = (1..8).map { generateRecoveryCode() }
        val hashArray = JSONArray()
        recoveryCodes.forEach { hashArray.put(hashRecoveryCode(it)) }
        val payload = JSONObject().apply {
            put("enabled", true)
            put("secretBase32", secretBase32)
            put("accountLabel", accountLabel)
            put("recoveryHashes", hashArray)
            put("lastVerifiedMs", System.currentTimeMillis())
        }
        SecurityEncryptionHelper.saveEncryptedString(context, KEY_MFA_JSON, payload.toString())
        return recoveryCodes
    }

    fun disableMfa(context: Context) {
        SecurityEncryptionHelper.removeEncryptedString(context, KEY_MFA_JSON)
    }

    /**
     * Verifies either a live TOTP 6-digit code or consumes a single-use recovery code.
     */
    fun verifyActiveMfaOrRecovery(context: Context, input: String): Boolean {
        return try {
            val raw = SecurityEncryptionHelper.readEncryptedString(context, KEY_MFA_JSON) ?: return false
            val o = JSONObject(raw)
            if (!o.optBoolean("enabled", false)) return true
            val secret = o.optString("secretBase32", "")
            val trimmed = input.trim().uppercase()
            if (verifyCode(secret, trimmed)) {
                o.put("lastVerifiedMs", System.currentTimeMillis())
                SecurityEncryptionHelper.saveEncryptedString(context, KEY_MFA_JSON, o.toString())
                return true
            }
            val candidateHash = hashRecoveryCode(trimmed)
            val hashes = o.optJSONArray("recoveryHashes") ?: return false
            val remaining = JSONArray()
            var matched = false
            for (i in 0 until hashes.length()) {
                val h = hashes.getString(i)
                if (!matched && h == candidateHash) {
                    matched = true
                } else {
                    remaining.put(h)
                }
            }
            if (matched) {
                o.put("recoveryHashes", remaining)
                o.put("lastVerifiedMs", System.currentTimeMillis())
                SecurityEncryptionHelper.saveEncryptedString(context, KEY_MFA_JSON, o.toString())
            }
            matched
        } catch (_: Throwable) {
            false
        }
    }

    private fun generateRecoveryCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = SecureRandom()
        val a = (1..4).map { alphabet[rng.nextInt(alphabet.length)] }.joinToString("")
        val b = (1..4).map { alphabet[rng.nextInt(alphabet.length)] }.joinToString("")
        return "$a-$b"
    }

    private fun hashRecoveryCode(code: String): String {
        val clean = code.trim().uppercase().replace(" ", "")
        return SecurityEncryptionHelper.sha256Hex("EthioFitRecovery_v1:$clean")
    }

    private fun computeTotp(secretBase32: String, counter: Long): String {
        val keyBytes = decodeBase32(secretBase32)
        if (keyBytes.isEmpty()) return "000000"
        val msg = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA1"))
        val hash = mac.doFinal(msg)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val otp = binary % 1_000_000
        return otp.toString().padStart(CODE_DIGITS, '0')
    }

    private fun encodeBase32(data: ByteArray): String {
        val out = StringBuilder((data.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        for (b in data) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                out.append(BASE32_ALPHABET[index])
                bitsLeft -= 5
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            out.append(BASE32_ALPHABET[index])
        }
        return out.toString()
    }

    private fun decodeBase32(secret: String): ByteArray {
        val clean = secret.uppercase().filter { it in BASE32_ALPHABET }
        var buffer = 0
        var bitsLeft = 0
        val out = ArrayList<Byte>(clean.length * 5 / 8)
        for (ch in clean) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }
}

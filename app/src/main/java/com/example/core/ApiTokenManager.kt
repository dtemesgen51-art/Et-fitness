package com.example.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AiTokenConfig(
    val hasGeminiKey: Boolean = false,
    val maskedKey: String = "",
    val preferCustomKey: Boolean = true,
    val preferredModel: String = ApiTokenManager.DEFAULT_REST_MODEL,
    val hasDebugToken: Boolean = false,
    val maskedDebugToken: String = ""
) {
    val activeEngineLabel: String
        get() = when {
            hasGeminiKey && preferCustomKey -> "Custom API Key"
            hasGeminiKey && !preferCustomKey -> "Firebase AI + Key Backup"
            hasDebugToken -> "App Check Debug Token"
            else -> "Firebase AI (Default)"
        }
}

object ApiTokenManager {
    private const val KEY_GEMINI_API_KEY = "enc_user_gemini_api_key"
    private const val KEY_GEMINI_API_MODEL = "enc_user_gemini_api_model"
    private const val KEY_PREFER_CUSTOM_KEY = "enc_prefer_custom_api_key"
    private const val KEY_APP_CHECK_DEBUG_TOKEN = "enc_user_app_check_debug_token"

    const val DEFAULT_REST_MODEL = "gemini-2.5-flash"

    private val PREFERRED_MODEL_ORDER = listOf(
        "gemini-2.5-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.5-flash",
        "gemini-2.0-flash",
        "gemini-1.5-flash"
    )

    private val EXCLUDED_MODEL_KEYWORDS = listOf(
        "embedding",
        "tts",
        "image",
        "audio",
        "imagen",
        "veo",
        "aqa",
        "learnlm",
        "robotics",
        "computer-use",
        "thinking-exp"
    )

    fun readConfig(context: Context): AiTokenConfig {
        val key = getGeminiApiKey(context)
        val model = getPreferredModel(context)
        val preferCustom = isPreferCustomKey(context)
        val debugToken = getAppCheckDebugToken(context)
        return AiTokenConfig(
            hasGeminiKey = !key.isNullOrBlank(),
            maskedKey = key?.let(::maskSecret).orEmpty(),
            preferCustomKey = preferCustom,
            preferredModel = model,
            hasDebugToken = !debugToken.isNullOrBlank(),
            maskedDebugToken = debugToken?.let(::maskSecret).orEmpty()
        )
    }

    fun getGeminiApiKey(context: Context): String? {
        return SecurityEncryptionHelper.readEncryptedString(context, KEY_GEMINI_API_KEY)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    fun getPreferredModel(context: Context): String {
        return SecurityEncryptionHelper.readEncryptedString(context, KEY_GEMINI_API_MODEL)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_REST_MODEL
    }

    fun isPreferCustomKey(context: Context): Boolean {
        val raw = SecurityEncryptionHelper.readEncryptedString(context, KEY_PREFER_CUSTOM_KEY)
        return if (raw == null) true else raw.equals("true", ignoreCase = true)
    }

    fun saveGeminiApiKey(
        context: Context,
        apiKey: String,
        resolvedModel: String,
        preferCustomKey: Boolean
    ) {
        val cleanKey = apiKey.trim()
        SecurityEncryptionHelper.saveEncryptedString(context, KEY_GEMINI_API_KEY, cleanKey)
        SecurityEncryptionHelper.saveEncryptedString(
            context,
            KEY_GEMINI_API_MODEL,
            resolvedModel.trim().ifEmpty { DEFAULT_REST_MODEL }
        )
        SecurityEncryptionHelper.saveEncryptedString(
            context,
            KEY_PREFER_CUSTOM_KEY,
            preferCustomKey.toString()
        )
    }

    fun setPreferCustomKey(context: Context, preferCustomKey: Boolean) {
        SecurityEncryptionHelper.saveEncryptedString(
            context,
            KEY_PREFER_CUSTOM_KEY,
            preferCustomKey.toString()
        )
    }

    fun clearGeminiApiKey(context: Context) {
        SecurityEncryptionHelper.removeEncryptedString(context, KEY_GEMINI_API_KEY)
        SecurityEncryptionHelper.removeEncryptedString(context, KEY_GEMINI_API_MODEL)
    }

    fun getAppCheckDebugToken(context: Context): String? {
        return SecurityEncryptionHelper.readEncryptedString(context, KEY_APP_CHECK_DEBUG_TOKEN)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    fun saveAppCheckDebugToken(context: Context, rawToken: String) {
        val cleanToken = rawToken.trim()
        SecurityEncryptionHelper.saveEncryptedString(context, KEY_APP_CHECK_DEBUG_TOKEN, cleanToken)
        applyUserAppCheckDebugToken(context, cleanToken)
    }

    fun clearAppCheckDebugToken(context: Context) {
        SecurityEncryptionHelper.removeEncryptedString(context, KEY_APP_CHECK_DEBUG_TOKEN)
        clearUserAppCheckDebugToken(context)
    }

    fun maskSecret(secret: String): String {
        val clean = secret.trim()
        if (clean.length <= 8) return "••••" + clean.takeLast(2)
        return "${clean.take(4)}••••••••${clean.takeLast(4)}"
    }

    /**
     * Validates a user-supplied Gemini API key against the official Gemini REST models endpoint
     * using the x-goog-api-key header, and resolves the best available Flash model supporting
     * generateContent.
     */
    suspend fun testAndResolveGeminiKey(apiKey: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.length < 20) {
            return@withContext Result.failure(
                IllegalArgumentException("Please enter a valid Gemini API key (usually starts with AIza...).")
            )
        }

        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("x-goog-api-key", cleanKey)
                setRequestProperty("Accept", "application/json")
            }

            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            if (code !in 200..299) {
                val apiError = parseApiErrorMessage(body)
                val friendly = when (code) {
                    400, 401 -> "API key rejected (HTTP $code): ${apiError.ifBlank { "Check that the key is copied completely." }}"
                    403 -> "Access denied (HTTP 403): ${apiError.ifBlank { "Enable Generative Language API for this key in Google AI Studio." }}"
                    429 -> "Rate limit reached (HTTP 429): Key may be valid, try again shortly."
                    else -> "Verification failed (HTTP $code): ${apiError.ifBlank { "Please check your internet connection." }}"
                }
                return@withContext Result.failure(IllegalStateException(friendly))
            }

            val bestModel = pickBestGenerateContentModel(body)
                ?: return@withContext Result.failure(
                    IllegalStateException("Key connected, but no compatible Gemini Flash model was listed for this key.")
                )

            Result.success(bestModel)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Could not reach Gemini API: ${e.localizedMessage ?: "Check your internet connection."}"
                )
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun pickBestGenerateContentModel(modelsJson: String): String? {
        val root = JSONObject(modelsJson)
        val arr = root.optJSONArray("models") ?: return null
        val compatible = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
            var supportsGenerate = false
            for (m in 0 until methods.length()) {
                if (methods.optString(m) == "generateContent") {
                    supportsGenerate = true
                    break
                }
            }
            if (!supportsGenerate) continue
            val cleanName = obj.optString("name").removePrefix("models/").trim()
            if (cleanName.isNotEmpty()) {
                compatible.add(cleanName)
            }
        }

        if (compatible.isEmpty()) return null

        for (preferred in PREFERRED_MODEL_ORDER) {
            if (compatible.contains(preferred)) return preferred
        }

        val flashCandidate = compatible.firstOrNull { name ->
            val lower = name.lowercase()
            lower.startsWith("gemini-") &&
                "flash" in lower &&
                EXCLUDED_MODEL_KEYWORDS.none { it in lower }
        }
        if (flashCandidate != null) return flashCandidate

        return compatible.firstOrNull { name ->
            val lower = name.lowercase()
            lower.startsWith("gemini-") && EXCLUDED_MODEL_KEYWORDS.none { it in lower }
        } ?: compatible.first()
    }

    private fun parseApiErrorMessage(body: String): String {
        if (body.isBlank()) return ""
        return try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}

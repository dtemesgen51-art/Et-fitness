package com.example.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class CustomAiProvider(
    val wireValue: String,
    val displayName: String,
    val keyHint: String,
    val consoleUrl: String,
    val defaultModel: String
) {
    GEMINI(
        wireValue = "gemini",
        displayName = "Gemini",
        keyHint = "AIza...",
        consoleUrl = "https://aistudio.google.com/apikey",
        defaultModel = "gemini-2.5-flash"
    ),
    OPENAI(
        wireValue = "openai",
        displayName = "ChatGPT",
        keyHint = "sk-...",
        consoleUrl = "https://platform.openai.com/api-keys",
        defaultModel = "gpt-4o-mini"
    ),
    CLAUDE(
        wireValue = "claude",
        displayName = "Claude",
        keyHint = "sk-ant-...",
        consoleUrl = "https://console.anthropic.com/settings/keys",
        defaultModel = "claude-3-5-sonnet-latest"
    );

    companion object {
        fun fromRaw(raw: String?): CustomAiProvider =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: GEMINI

        fun detectFromKey(rawKey: String): CustomAiProvider? {
            val clean = ApiTokenManager.sanitizeApiKey(rawKey)
            return when {
                clean.startsWith("AIza") -> GEMINI
                clean.startsWith("sk-ant-") -> CLAUDE
                clean.startsWith("sk-") -> OPENAI
                else -> null
            }
        }
    }
}

data class AiTokenConfig(
    val hasGeminiKey: Boolean = false,
    val maskedKey: String = "",
    val activeProvider: CustomAiProvider = CustomAiProvider.GEMINI,
    val preferCustomKey: Boolean = true,
    val preferredModel: String = CustomAiProvider.GEMINI.defaultModel,
    val hasDebugToken: Boolean = false,
    val maskedDebugToken: String = ""
) {
    val hasCustomKey: Boolean
        get() = hasGeminiKey

    val activeEngineLabel: String
        get() = when {
            hasCustomKey && preferCustomKey -> "${activeProvider.displayName} API Key"
            hasCustomKey && !preferCustomKey -> "Firebase AI + ${activeProvider.displayName} Backup"
            hasDebugToken -> "App Check Debug Token"
            else -> "Firebase AI (Default)"
        }
}

object ApiTokenManager {
    private const val KEY_GEMINI_API_KEY = "enc_user_gemini_api_key"
    private const val KEY_GEMINI_API_MODEL = "enc_user_gemini_api_model"
    private const val KEY_CUSTOM_AI_PROVIDER = "enc_user_custom_ai_provider"
    private const val KEY_PREFER_CUSTOM_KEY = "enc_prefer_custom_api_key"
    private const val KEY_APP_CHECK_DEBUG_TOKEN = "enc_user_app_check_debug_token"

    const val DEFAULT_REST_MODEL = "gemini-2.5-flash"

    val GEMINI_FALLBACK_MODELS = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
        "gemini-2.0-flash",
        "gemini-2.0-flash-lite",
        "gemini-1.5-flash",
        "gemini-flash-latest",
        "gemini-1.5-flash-8b"
    )

    val OPENAI_FALLBACK_MODELS = listOf(
        "gpt-4o-mini",
        "gpt-4.1-mini",
        "gpt-4o",
        "gpt-4.1"
    )

    val CLAUDE_FALLBACK_MODELS = listOf(
        "claude-sonnet-4-20250514",
        "claude-3-5-sonnet-latest",
        "claude-3-5-haiku-latest",
        "claude-3-haiku-20240307"
    )

    private val EXCLUDED_GEMINI_KEYWORDS = listOf(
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
        "thinking-exp",
        "live"
    )

    fun sanitizeApiKey(raw: String): String {
        return raw
            .replace("\n", "")
            .replace("\r", "")
            .replace("\t", "")
            .trim()
            .trim('"', '\'', '`')
            .trim()
    }

    fun readConfig(context: Context): AiTokenConfig {
        val key = getCustomApiKey(context)
        val provider = getActiveProvider(context)
        val model = getPreferredModel(context)
        val preferCustom = isPreferCustomKey(context)
        val debugToken = getAppCheckDebugToken(context)
        return AiTokenConfig(
            hasGeminiKey = !key.isNullOrBlank(),
            maskedKey = key?.let(::maskSecret).orEmpty(),
            activeProvider = provider,
            preferCustomKey = preferCustom,
            preferredModel = model,
            hasDebugToken = !debugToken.isNullOrBlank(),
            maskedDebugToken = debugToken?.let(::maskSecret).orEmpty()
        )
    }

    fun getCustomApiKey(context: Context): String? {
        return SecurityEncryptionHelper.readEncryptedString(context, KEY_GEMINI_API_KEY)
            ?.let(::sanitizeApiKey)
            ?.takeIf { it.isNotEmpty() }
    }

    // Backwards-compatible alias used by existing callers
    fun getGeminiApiKey(context: Context): String? = getCustomApiKey(context)

    fun getActiveProvider(context: Context): CustomAiProvider {
        val saved = SecurityEncryptionHelper.readEncryptedString(context, KEY_CUSTOM_AI_PROVIDER)
        if (!saved.isNullOrBlank()) return CustomAiProvider.fromRaw(saved)
        val key = getCustomApiKey(context)
        if (!key.isNullOrBlank()) {
            CustomAiProvider.detectFromKey(key)?.let { return it }
        }
        return CustomAiProvider.GEMINI
    }

    fun getPreferredModel(context: Context): String {
        return SecurityEncryptionHelper.readEncryptedString(context, KEY_GEMINI_API_MODEL)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: getActiveProvider(context).defaultModel
    }

    fun isPreferCustomKey(context: Context): Boolean {
        val raw = SecurityEncryptionHelper.readEncryptedString(context, KEY_PREFER_CUSTOM_KEY)
        return if (raw == null) true else raw.equals("true", ignoreCase = true)
    }

    fun saveCustomApiKey(
        context: Context,
        provider: CustomAiProvider,
        apiKey: String,
        resolvedModel: String,
        preferCustomKey: Boolean
    ): Boolean {
        val cleanKey = sanitizeApiKey(apiKey)
        SecurityEncryptionHelper.saveEncryptedString(context, KEY_CUSTOM_AI_PROVIDER, provider.wireValue)
        SecurityEncryptionHelper.saveEncryptedString(context, KEY_GEMINI_API_KEY, cleanKey)
        SecurityEncryptionHelper.saveEncryptedString(
            context,
            KEY_GEMINI_API_MODEL,
            resolvedModel.trim().ifEmpty { provider.defaultModel }
        )
        SecurityEncryptionHelper.saveEncryptedString(
            context,
            KEY_PREFER_CUSTOM_KEY,
            preferCustomKey.toString()
        )
        // Confirm persistence round-trip
        return getCustomApiKey(context) == cleanKey
    }

    fun setPreferCustomKey(context: Context, preferCustomKey: Boolean) {
        SecurityEncryptionHelper.saveEncryptedString(
            context,
            KEY_PREFER_CUSTOM_KEY,
            preferCustomKey.toString()
        )
    }

    fun clearCustomApiKey(context: Context) {
        SecurityEncryptionHelper.removeEncryptedString(context, KEY_GEMINI_API_KEY)
        SecurityEncryptionHelper.removeEncryptedString(context, KEY_GEMINI_API_MODEL)
        SecurityEncryptionHelper.removeEncryptedString(context, KEY_CUSTOM_AI_PROVIDER)
    }

    fun getAppCheckDebugToken(context: Context): String? {
        return SecurityEncryptionHelper.readEncryptedString(context, KEY_APP_CHECK_DEBUG_TOKEN)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    fun saveAppCheckDebugToken(context: Context, rawToken: String) {
        val cleanToken = sanitizeApiKey(rawToken)
        SecurityEncryptionHelper.saveEncryptedString(context, KEY_APP_CHECK_DEBUG_TOKEN, cleanToken)
        applyUserAppCheckDebugToken(context, cleanToken)
    }

    fun clearAppCheckDebugToken(context: Context) {
        SecurityEncryptionHelper.removeEncryptedString(context, KEY_APP_CHECK_DEBUG_TOKEN)
        clearUserAppCheckDebugToken(context)
    }

    fun maskSecret(secret: String): String {
        val clean = sanitizeApiKey(secret)
        if (clean.length <= 8) return "••••" + clean.takeLast(2)
        return "${clean.take(4)}••••••••${clean.takeLast(4)}"
    }

    /**
     * Validates a user-supplied Gemini, OpenAI (ChatGPT), or Anthropic (Claude) API key with a
     * real lightweight generation probe so saved keys are guaranteed to work on-device.
     */
    suspend fun testAndResolveKey(
        selectedProvider: CustomAiProvider,
        rawKey: String
    ): Result<Pair<CustomAiProvider, String>> = withContext(Dispatchers.IO) {
        val cleanKey = sanitizeApiKey(rawKey)
        if (cleanKey.length < 16) {
            return@withContext Result.failure(
                IllegalArgumentException("That key looks too short. Copy the full API key (${selectedProvider.keyHint}).")
            )
        }
        val detected = CustomAiProvider.detectFromKey(cleanKey)
        val effectiveProvider = detected ?: selectedProvider
        val modelRes = when (effectiveProvider) {
            CustomAiProvider.GEMINI -> testAndResolveGeminiKey(cleanKey)
            CustomAiProvider.OPENAI -> testAndResolveOpenAiKey(cleanKey)
            CustomAiProvider.CLAUDE -> testAndResolveClaudeKey(cleanKey)
        }
        modelRes.map { effectiveProvider to it }
    }

    /**
     * Saves a key directly without running a live network test (useful on restricted networks/VPNs).
     */
    fun saveKeyWithoutTest(
        context: Context,
        selectedProvider: CustomAiProvider,
        rawKey: String,
        preferCustomKey: Boolean
    ): Result<Pair<CustomAiProvider, String>> {
        val cleanKey = sanitizeApiKey(rawKey)
        if (cleanKey.length < 16) {
            return Result.failure(
                IllegalArgumentException("That key looks too short. Paste the full API key (${selectedProvider.keyHint}).")
            )
        }
        val effectiveProvider = CustomAiProvider.detectFromKey(cleanKey) ?: selectedProvider
        val model = effectiveProvider.defaultModel
        val savedOk = saveCustomApiKey(
            context = context,
            provider = effectiveProvider,
            apiKey = cleanKey,
            resolvedModel = model,
            preferCustomKey = preferCustomKey
        )
        return if (savedOk) {
            Result.success(effectiveProvider to model)
        } else {
            Result.failure(IllegalStateException("Device encrypted storage could not save this key."))
        }
    }

    /**
     * Checks local vault health and tests the currently saved API key (without exposing the secret).
     */
    suspend fun runDiagnostics(context: Context): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val vaultOk = SecurityEncryptionHelper.isVaultHealthy(context)
        val savedKey = getCustomApiKey(context)
        val provider = getActiveProvider(context)
        val model = getPreferredModel(context)
        val preferCustom = isPreferCustomKey(context)

        val sb = StringBuilder()
        sb.appendLine("Vault storage: ${if (vaultOk) "OK (encrypted read/write verified)" else "ERROR"}")
        sb.appendLine("Mode: ${if (preferCustom) "Use custom key first" else "Firebase AI + key backup"}")

        if (savedKey.isNullOrBlank()) {
            sb.append("Saved key: None. Paste your Gemini, ChatGPT, or Claude key above.")
            return@withContext false to sb.toString()
        }

        sb.appendLine("Saved provider: ${provider.displayName} (${maskSecret(savedKey)})")
        sb.appendLine("Saved model: $model")
        val testRes = testAndResolveKey(provider, savedKey)
        return@withContext testRes.fold(
            onSuccess = { (resolvedProvider, resolvedModel) ->
                saveCustomApiKey(context, resolvedProvider, savedKey, resolvedModel, preferCustom)
                sb.append("Live test: SUCCESS ($resolvedProvider / $resolvedModel)")
                true to sb.toString()
            },
            onFailure = { err ->
                sb.append("Live test: FAILED — ${err.localizedMessage ?: "Unknown error"}")
                false to sb.toString()
            }
        )
    }

    private fun testAndResolveGeminiKey(cleanKey: String): Result<String> {
        val listedCandidates = fetchGeminiCompatibleModels(cleanKey)
        val candidates = (listedCandidates + GEMINI_FALLBACK_MODELS).distinct().take(6)

        var lastError = "Could not verify Gemini API key."
        for (model in candidates) {
            val probe = probeGeminiModel(cleanKey, model)
            if (probe.isSuccess) {
                return Result.success(model)
            }
            val msg = probe.exceptionOrNull()?.message.orEmpty()
            lastError = msg
            // Hard key auth errors apply to every model — fail fast.
            if (msg.contains("API key not valid", ignoreCase = true) ||
                msg.contains("HTTP 401", ignoreCase = true) ||
                msg.contains("PERMISSION_DENIED", ignoreCase = true) ||
                msg.contains("HTTP 403", ignoreCase = true)
            ) {
                return Result.failure(IllegalStateException(msg))
            }
        }
        return Result.failure(IllegalStateException(lastError))
    }

    private fun fetchGeminiCompatibleModels(cleanKey: String): List<String> {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 12_000
                setRequestProperty("x-goog-api-key", cleanKey)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return emptyList()
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONObject(body).optJSONArray("models") ?: return emptyList()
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
                val lower = cleanName.lowercase()
                if (cleanName.isNotEmpty() &&
                    lower.startsWith("gemini-") &&
                    EXCLUDED_GEMINI_KEYWORDS.none { it in lower }
                ) {
                    compatible.add(cleanName)
                }
            }
            val ordered = mutableListOf<String>()
            GEMINI_FALLBACK_MODELS.forEach { pref ->
                if (compatible.contains(pref)) ordered.add(pref)
            }
            compatible.filter { "flash" in it.lowercase() }.forEach { if (it !in ordered) ordered.add(it) }
            compatible.forEach { if (it !in ordered) ordered.add(it) }
            ordered
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn?.disconnect()
        }
    }

    private fun probeGeminiModel(cleanKey: String, model: String): Result<Unit> {
        val useThinkingZero = model.startsWith("gemini-2.5", ignoreCase = true)
        val first = executeGeminiProbe(cleanKey, model, disableThinking = useThinkingZero)
        if (first.isSuccess) return first
        // Retry once without thinkingConfig if the endpoint rejects that parameter (HTTP 400).
        val firstMsg = first.exceptionOrNull()?.message.orEmpty()
        if (useThinkingZero && firstMsg.contains("HTTP 400")) {
            return executeGeminiProbe(cleanKey, model, disableThinking = false)
        }
        return first
    }

    private fun executeGeminiProbe(cleanKey: String, model: String, disableThinking: Boolean): Result<Unit> {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("x-goog-api-key", cleanKey)
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
            }
            val genConfig = JSONObject().put("maxOutputTokens", 128)
            if (disableThinking) {
                genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
            }
            val payload = JSONObject()
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", "Reply OK")))
                    )
                )
                .put("generationConfig", genConfig)
            conn.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            if (code in 200..299) {
                Result.success(Unit)
            } else {
                val apiError = parseApiErrorMessage(body)
                val friendly = when (code) {
                    400 -> "Gemini rejected key/request (HTTP 400): ${apiError.ifBlank { "Check that your key starts with AIza and has no extra spaces." }}"
                    401 -> "Gemini API key invalid (HTTP 401): ${apiError.ifBlank { "Create a fresh key at aistudio.google.com/apikey." }}"
                    403 -> "Gemini access denied (HTTP 403): ${apiError.ifBlank { "Enable Generative Language API for this key." }}"
                    429 -> "Gemini quota reached (HTTP 429) on $model: ${apiError.ifBlank { "Try again shortly or check billing." }}"
                    else -> "Gemini HTTP $code on $model: ${apiError.ifBlank { "Check internet connection." }}"
                }
                Result.failure(IllegalStateException(friendly))
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Network error contacting Gemini: ${e.localizedMessage ?: "Check internet connection."}"))
        } finally {
            conn?.disconnect()
        }
    }

    private fun testAndResolveOpenAiKey(cleanKey: String): Result<String> {
        val candidates = OPENAI_FALLBACK_MODELS
        var lastError = "Could not verify OpenAI API key."
        for (model in candidates) {
            var conn: HttpURLConnection? = null
            try {
                val url = URL("https://api.openai.com/v1/chat/completions")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $cleanKey")
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "application/json")
                }
                val payload = JSONObject()
                    .put("model", model)
                    .put(
                        "messages",
                        JSONArray().put(
                            JSONObject().put("role", "user").put("content", "Reply OK")
                        )
                    )
                    .put("max_tokens", 16)
                conn.outputStream.use { out ->
                    out.write(payload.toString().toByteArray(Charsets.UTF_8))
                    out.flush()
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                if (code in 200..299) {
                    return Result.success(model)
                }
                val apiError = parseApiErrorMessage(body)
                lastError = when (code) {
                    401 -> "OpenAI API key invalid (HTTP 401): ${apiError.ifBlank { "Check your key at platform.openai.com/api-keys." }}"
                    403 -> "OpenAI access denied (HTTP 403): ${apiError.ifBlank { "This key lacks access to $model." }}"
                    429 -> "OpenAI quota/billing limit (HTTP 429): ${apiError.ifBlank { "Add API credits in your OpenAI account." }}"
                    else -> "OpenAI HTTP $code on $model: ${apiError.ifBlank { "Try again shortly." }}"
                }
                if (code == 401 || code == 429) return Result.failure(IllegalStateException(lastError))
            } catch (e: Exception) {
                return Result.failure(IllegalStateException("Network error contacting OpenAI: ${e.localizedMessage ?: "Check internet connection."}"))
            } finally {
                conn?.disconnect()
            }
        }
        return Result.failure(IllegalStateException(lastError))
    }

    private fun testAndResolveClaudeKey(cleanKey: String): Result<String> {
        var lastError = "Could not verify Claude API key."
        for (model in CLAUDE_FALLBACK_MODELS) {
            var conn: HttpURLConnection? = null
            try {
                val url = URL("https://api.anthropic.com/v1/messages")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    doOutput = true
                    setRequestProperty("x-api-key", cleanKey)
                    setRequestProperty("anthropic-version", "2023-06-01")
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "application/json")
                }
                val payload = JSONObject()
                    .put("model", model)
                    .put("max_tokens", 16)
                    .put(
                        "messages",
                        JSONArray().put(
                            JSONObject().put("role", "user").put("content", "Reply OK")
                        )
                    )
                conn.outputStream.use { out ->
                    out.write(payload.toString().toByteArray(Charsets.UTF_8))
                    out.flush()
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                if (code in 200..299) {
                    return Result.success(model)
                }
                val apiError = parseApiErrorMessage(body)
                lastError = when (code) {
                    401 -> "Claude API key invalid (HTTP 401): ${apiError.ifBlank { "Check your key at console.anthropic.com/settings/keys." }}"
                    403 -> "Claude access denied (HTTP 403): ${apiError.ifBlank { "Ensure API access is enabled on your Anthropic account." }}"
                    429 -> "Claude quota/billing limit (HTTP 429): ${apiError.ifBlank { "Check credits in your Anthropic console." }}"
                    else -> "Claude HTTP $code on $model: ${apiError.ifBlank { "Try again shortly." }}"
                }
                if (code == 401 || code == 429) return Result.failure(IllegalStateException(lastError))
            } catch (e: Exception) {
                return Result.failure(IllegalStateException("Network error contacting Claude: ${e.localizedMessage ?: "Check internet connection."}"))
            } finally {
                conn?.disconnect()
            }
        }
        return Result.failure(IllegalStateException(lastError))
    }

    private fun parseApiErrorMessage(body: String): String {
        if (body.isBlank()) return ""
        return try {
            val root = JSONObject(body)
            val errObj = root.optJSONObject("error")
            errObj?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}

package com.example.data

import android.graphics.Bitmap
import android.util.Base64
import com.example.core.ApiTokenManager
import com.example.core.CustomAiProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class RestChatTurn(
    val isUser: Boolean,
    val text: String
)

/**
 * Direct REST client supporting user-supplied Gemini, OpenAI (ChatGPT), and Anthropic (Claude)
 * API keys stored encrypted locally on device.
 */
object GeminiRestFallbackClient {

    suspend fun generateJson(
        provider: CustomAiProvider,
        apiKey: String,
        model: String,
        prompt: String,
        bitmap: Bitmap? = null,
        maxOutputTokens: Int = 4096
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = ApiTokenManager.sanitizeApiKey(apiKey)
        val imageB64 = bitmap?.let(::encodeJpegBase64)
        when (provider) {
            CustomAiProvider.GEMINI -> callGeminiWithFallback(
                apiKey = cleanKey,
                preferredModel = model,
                prompt = prompt,
                imageB64 = imageB64,
                systemInstruction = null,
                historyTurns = emptyList(),
                expectJson = true,
                maxOutputTokens = maxOutputTokens
            )
            CustomAiProvider.OPENAI -> callOpenAiWithFallback(
                apiKey = cleanKey,
                preferredModel = model,
                prompt = prompt,
                imageB64 = imageB64,
                systemInstruction = "Return ONLY a valid JSON object matching the requested schema.",
                historyTurns = emptyList(),
                expectJson = true,
                maxOutputTokens = maxOutputTokens
            )
            CustomAiProvider.CLAUDE -> callClaudeWithFallback(
                apiKey = cleanKey,
                preferredModel = model,
                prompt = "$prompt\n\nIMPORTANT: Return ONLY raw valid JSON with no markdown code fences or extra text.",
                imageB64 = imageB64,
                systemInstruction = "You are a precise JSON nutrition and fitness API. Respond only with a valid JSON object.",
                historyTurns = emptyList(),
                maxOutputTokens = maxOutputTokens
            )
        }
    }

    suspend fun generateText(
        provider: CustomAiProvider,
        apiKey: String,
        model: String,
        prompt: String,
        systemInstruction: String? = null,
        historyTurns: List<RestChatTurn> = emptyList(),
        maxOutputTokens: Int = 2048
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = ApiTokenManager.sanitizeApiKey(apiKey)
        when (provider) {
            CustomAiProvider.GEMINI -> callGeminiWithFallback(
                apiKey = cleanKey,
                preferredModel = model,
                prompt = prompt,
                imageB64 = null,
                systemInstruction = systemInstruction,
                historyTurns = historyTurns,
                expectJson = false,
                maxOutputTokens = maxOutputTokens
            )
            CustomAiProvider.OPENAI -> callOpenAiWithFallback(
                apiKey = cleanKey,
                preferredModel = model,
                prompt = prompt,
                imageB64 = null,
                systemInstruction = systemInstruction,
                historyTurns = historyTurns,
                expectJson = false,
                maxOutputTokens = maxOutputTokens
            )
            CustomAiProvider.CLAUDE -> callClaudeWithFallback(
                apiKey = cleanKey,
                preferredModel = model,
                prompt = prompt,
                imageB64 = null,
                systemInstruction = systemInstruction,
                historyTurns = historyTurns,
                maxOutputTokens = maxOutputTokens
            )
        }
    }

    private fun callGeminiWithFallback(
        apiKey: String,
        preferredModel: String,
        prompt: String,
        imageB64: String?,
        systemInstruction: String?,
        historyTurns: List<RestChatTurn>,
        expectJson: Boolean,
        maxOutputTokens: Int
    ): String {
        val candidates = (listOf(preferredModel.trim().removePrefix("models/")) + ApiTokenManager.GEMINI_FALLBACK_MODELS)
            .filter { it.isNotBlank() }
            .distinct()
            .take(5)

        var lastError: Exception? = null
        for (model in candidates) {
            try {
                return executeGeminiRequest(
                    apiKey = apiKey,
                    model = model,
                    prompt = prompt,
                    imageB64 = imageB64,
                    systemInstruction = systemInstruction,
                    historyTurns = historyTurns,
                    expectJson = expectJson,
                    maxOutputTokens = maxOutputTokens
                )
            } catch (e: Exception) {
                lastError = e
                val msg = e.message.orEmpty()
                if (msg.contains("HTTP 401") || msg.contains("HTTP 403") || msg.contains("API key not valid", ignoreCase = true)) {
                    throw e
                }
            }
        }
        throw lastError ?: IllegalStateException("Gemini API request failed.")
    }

    private fun executeGeminiRequest(
        apiKey: String,
        model: String,
        prompt: String,
        imageB64: String?,
        systemInstruction: String?,
        historyTurns: List<RestChatTurn>,
        expectJson: Boolean,
        maxOutputTokens: Int
    ): String {
        val contents = JSONArray()
        historyTurns.forEach { turn ->
            contents.put(
                JSONObject()
                    .put("role", if (turn.isUser) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
            )
        }
        val userParts = JSONArray()
        if (!imageB64.isNullOrBlank()) {
            userParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", imageB64)
                )
            )
        }
        userParts.put(JSONObject().put("text", prompt))
        contents.put(JSONObject().put("role", "user").put("parts", userParts))

        val genConfig = JSONObject().put("maxOutputTokens", maxOutputTokens)
        if (expectJson) {
            genConfig.put("responseMimeType", "application/json")
        }
        val disableThinking = model.startsWith("gemini-2.5", ignoreCase = true)
        if (disableThinking) {
            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
        }

        val payload = JSONObject()
            .put("contents", contents)
            .put("generationConfig", genConfig)

        if (!systemInstruction.isNullOrBlank()) {
            payload.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            )
        }

        var (code, body) = postJson(
            urlStr = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent",
            headers = mapOf("x-goog-api-key" to apiKey),
            payload = payload
        )
        if (code == 400 && disableThinking) {
            genConfig.remove("thinkingConfig")
            val retryResult = postJson(
                urlStr = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent",
                headers = mapOf("x-goog-api-key" to apiKey),
                payload = payload
            )
            code = retryResult.first
            body = retryResult.second
        }
        if (code !in 200..299) {
            throw IllegalStateException(formatHttpError("Gemini", model, code, body))
        }

        val candidates = JSONObject(body).optJSONArray("candidates")
            ?: throw IllegalStateException("Gemini returned no candidates.")
        if (candidates.length() == 0) throw IllegalStateException("Gemini returned an empty response.")
        val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
            ?: throw IllegalStateException("Gemini returned no content parts.")
        val textBuilder = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val chunk = part.optString("text", "")
            if (chunk.isNotEmpty()) textBuilder.append(chunk)
        }
        val finalText = textBuilder.toString().trim()
        if (finalText.isEmpty()) throw IllegalStateException("Gemini returned blank text on $model.")
        return finalText
    }

    private fun callOpenAiWithFallback(
        apiKey: String,
        preferredModel: String,
        prompt: String,
        imageB64: String?,
        systemInstruction: String?,
        historyTurns: List<RestChatTurn>,
        expectJson: Boolean,
        maxOutputTokens: Int
    ): String {
        val candidates = (listOf(preferredModel.trim()) + ApiTokenManager.OPENAI_FALLBACK_MODELS)
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)

        var lastError: Exception? = null
        for (model in candidates) {
            try {
                return executeOpenAiRequest(
                    apiKey = apiKey,
                    model = model,
                    prompt = prompt,
                    imageB64 = imageB64,
                    systemInstruction = systemInstruction,
                    historyTurns = historyTurns,
                    expectJson = expectJson,
                    maxOutputTokens = maxOutputTokens
                )
            } catch (e: Exception) {
                lastError = e
                val msg = e.message.orEmpty()
                if (msg.contains("HTTP 401") || msg.contains("HTTP 429")) throw e
            }
        }
        throw lastError ?: IllegalStateException("OpenAI API request failed.")
    }

    private fun executeOpenAiRequest(
        apiKey: String,
        model: String,
        prompt: String,
        imageB64: String?,
        systemInstruction: String?,
        historyTurns: List<RestChatTurn>,
        expectJson: Boolean,
        maxOutputTokens: Int
    ): String {
        val messages = JSONArray()
        if (!systemInstruction.isNullOrBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemInstruction))
        }
        historyTurns.forEach { turn ->
            messages.put(
                JSONObject()
                    .put("role", if (turn.isUser) "user" else "assistant")
                    .put("content", turn.text)
            )
        }
        if (!imageB64.isNullOrBlank()) {
            val contentArr = JSONArray()
                .put(JSONObject().put("type", "text").put("text", prompt))
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put(
                            "image_url",
                            JSONObject().put("url", "data:image/jpeg;base64,$imageB64")
                        )
                )
            messages.put(JSONObject().put("role", "user").put("content", contentArr))
        } else {
            messages.put(JSONObject().put("role", "user").put("content", prompt))
        }

        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("max_tokens", maxOutputTokens)
        if (expectJson) {
            payload.put("response_format", JSONObject().put("type", "json_object"))
        }

        val (code, body) = postJson(
            urlStr = "https://api.openai.com/v1/chat/completions",
            headers = mapOf("Authorization" to "Bearer $apiKey"),
            payload = payload
        )
        if (code !in 200..299) {
            throw IllegalStateException(formatHttpError("OpenAI", model, code, body))
        }

        val choices = JSONObject(body).optJSONArray("choices")
            ?: throw IllegalStateException("OpenAI returned no choices.")
        if (choices.length() == 0) throw IllegalStateException("OpenAI returned an empty response.")
        val text = choices.getJSONObject(0)
            .optJSONObject("message")
            ?.optString("content", "")
            ?.trim()
            .orEmpty()
        if (text.isEmpty()) throw IllegalStateException("OpenAI returned blank text.")
        return text
    }

    private fun callClaudeWithFallback(
        apiKey: String,
        preferredModel: String,
        prompt: String,
        imageB64: String?,
        systemInstruction: String?,
        historyTurns: List<RestChatTurn>,
        maxOutputTokens: Int
    ): String {
        val candidates = (listOf(preferredModel.trim()) + ApiTokenManager.CLAUDE_FALLBACK_MODELS)
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)

        var lastError: Exception? = null
        for (model in candidates) {
            try {
                return executeClaudeRequest(
                    apiKey = apiKey,
                    model = model,
                    prompt = prompt,
                    imageB64 = imageB64,
                    systemInstruction = systemInstruction,
                    historyTurns = historyTurns,
                    maxOutputTokens = maxOutputTokens
                )
            } catch (e: Exception) {
                lastError = e
                val msg = e.message.orEmpty()
                if (msg.contains("HTTP 401") || msg.contains("HTTP 429")) throw e
            }
        }
        throw lastError ?: IllegalStateException("Claude API request failed.")
    }

    private fun executeClaudeRequest(
        apiKey: String,
        model: String,
        prompt: String,
        imageB64: String?,
        systemInstruction: String?,
        historyTurns: List<RestChatTurn>,
        maxOutputTokens: Int
    ): String {
        val messages = JSONArray()
        historyTurns.forEach { turn ->
            messages.put(
                JSONObject()
                    .put("role", if (turn.isUser) "user" else "assistant")
                    .put("content", turn.text)
            )
        }
        if (!imageB64.isNullOrBlank()) {
            val contentArr = JSONArray()
                .put(
                    JSONObject()
                        .put("type", "image")
                        .put(
                            "source",
                            JSONObject()
                                .put("type", "base64")
                                .put("media_type", "image/jpeg")
                                .put("data", imageB64)
                        )
                )
                .put(JSONObject().put("type", "text").put("text", prompt))
            messages.put(JSONObject().put("role", "user").put("content", contentArr))
        } else {
            messages.put(JSONObject().put("role", "user").put("content", prompt))
        }

        val payload = JSONObject()
            .put("model", model)
            .put("max_tokens", maxOutputTokens)
            .put("messages", messages)
        if (!systemInstruction.isNullOrBlank()) {
            payload.put("system", systemInstruction)
        }

        val (code, body) = postJson(
            urlStr = "https://api.anthropic.com/v1/messages",
            headers = mapOf(
                "x-api-key" to apiKey,
                "anthropic-version" to "2023-06-01"
            ),
            payload = payload
        )
        if (code !in 200..299) {
            throw IllegalStateException(formatHttpError("Claude", model, code, body))
        }

        val content = JSONObject(body).optJSONArray("content")
            ?: throw IllegalStateException("Claude returned no content.")
        val builder = StringBuilder()
        for (i in 0 until content.length()) {
            val block = content.optJSONObject(i) ?: continue
            if (block.optString("type") == "text") {
                builder.append(block.optString("text", ""))
            }
        }
        val finalText = builder.toString().trim()
        if (finalText.isEmpty()) throw IllegalStateException("Claude returned blank text.")
        return finalText
    }

    private fun postJson(
        urlStr: String,
        headers: Map<String, String>,
        payload: JSONObject
    ): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            conn.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            return code to body
        } finally {
            conn?.disconnect()
        }
    }

    private fun formatHttpError(providerLabel: String, model: String, code: Int, body: String): String {
        val apiError = try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        return when (code) {
            400, 401 -> "$providerLabel API key rejected (HTTP $code): ${apiError.ifBlank { "Check your key in API Token settings." }}"
            403 -> "$providerLabel API access denied (HTTP 403): ${apiError.ifBlank { "Check API permissions for this key." }}"
            404 -> "$providerLabel model '$model' unavailable (HTTP 404). Open API Token and tap 'Test & Save Key'."
            429 -> "$providerLabel quota/rate limit reached (HTTP 429). Wait a moment or check account credits."
            else -> "$providerLabel API error (HTTP $code): ${apiError.ifBlank { "Try again shortly." }}"
        }
    }

    private fun encodeJpegBase64(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }
}

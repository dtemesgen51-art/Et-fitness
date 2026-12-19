package com.example.data

import android.graphics.Bitmap
import android.util.Base64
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
 * Direct Gemini REST client used strictly when a user inserts their own (or the owner's)
 * Gemini API key in the encrypted on-device API Token modal.
 */
object GeminiRestFallbackClient {

    suspend fun generateJson(
        apiKey: String,
        model: String,
        prompt: String,
        bitmap: Bitmap? = null,
        maxOutputTokens: Int = 4096
    ): String = withContext(Dispatchers.IO) {
        val parts = JSONArray()
        if (bitmap != null) {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
            val b64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", b64)
                )
            )
        }
        parts.put(JSONObject().put("text", prompt))

        val payload = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", parts)
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("maxOutputTokens", maxOutputTokens)
            )

        executeGenerateContent(apiKey = apiKey, model = model, payload = payload)
    }

    suspend fun generateText(
        apiKey: String,
        model: String,
        prompt: String,
        systemInstruction: String? = null,
        historyTurns: List<RestChatTurn> = emptyList(),
        maxOutputTokens: Int = 2048
    ): String = withContext(Dispatchers.IO) {
        val contents = JSONArray()
        historyTurns.forEach { turn ->
            contents.put(
                JSONObject()
                    .put("role", if (turn.isUser) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
            )
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
        )

        val payload = JSONObject()
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject().put("maxOutputTokens", maxOutputTokens)
            )

        if (!systemInstruction.isNullOrBlank()) {
            payload.put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
        }

        executeGenerateContent(apiKey = apiKey, model = model, payload = payload)
    }

    private fun executeGenerateContent(
        apiKey: String,
        model: String,
        payload: JSONObject
    ): String {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().removePrefix("models/").ifEmpty { "gemini-2.5-flash" }
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("x-goog-api-key", cleanKey)
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
            }

            conn.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val code = conn.responseCode
            val responseBody = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()

            if (code !in 200..299) {
                val apiError = try {
                    JSONObject(responseBody).optJSONObject("error")?.optString("message").orEmpty()
                } catch (_: Exception) {
                    ""
                }
                val friendly = when (code) {
                    400, 401 -> "Custom API key rejected (HTTP $code): ${apiError.ifBlank { "Check your key in API Token settings." }}"
                    403 -> "Custom API key denied (HTTP 403): ${apiError.ifBlank { "Enable Generative Language API for this key." }}"
                    404 -> "Model '$cleanModel' unavailable (HTTP 404). Open API Token and tap 'Test & Save Key' to refresh."
                    429 -> "API key quota/rate limit reached (HTTP 429). Wait a moment or try another key."
                    else -> "Gemini API error (HTTP $code): ${apiError.ifBlank { "Try again shortly." }}"
                }
                throw IllegalStateException(friendly)
            }

            val root = JSONObject(responseBody)
            val candidates = root.optJSONArray("candidates")
                ?: throw IllegalStateException("Gemini API returned no candidates.")
            if (candidates.length() == 0) {
                throw IllegalStateException("Gemini API returned an empty response.")
            }

            val parts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts")
                ?: throw IllegalStateException("Gemini API returned no content parts.")

            val textBuilder = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val chunk = part.optString("text", "")
                if (chunk.isNotEmpty()) {
                    textBuilder.append(chunk)
                }
            }

            val finalText = textBuilder.toString().trim()
            if (finalText.isEmpty()) {
                throw IllegalStateException("Gemini API returned blank text.")
            }
            return finalText
        } finally {
            conn?.disconnect()
        }
    }
}

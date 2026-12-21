package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.Locale

enum class SyncStatus(val label: String) {
    LOCAL_ONLY("Local Vault"),
    IDLE("Ready"),
    SYNCING("Syncing"),
    OK("Synced"),
    ERROR("Sync Error")
}

data class SyncHistoryPoint(
    val timestampMillis: Long,
    val latencyMs: Long,
    val bytesTransferred: Int,
    val success: Boolean,
    val message: String
)

data class SyncConfig(
    val serverUrl: String = "",
    val bearerToken: String = "",
    val autoSyncEnabled: Boolean = false,
    val lastSyncMillis: Long = 0L,
    val lastLatencyMs: Long = 0L,
    val lastStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val lastError: String? = null,
    val queuedItems: Int = 0,
    val totalSyncSuccessCount: Int = 0,
    val totalSyncErrorCount: Int = 0,
    val lastBytesUploaded: Int = 0,
    val history: List<SyncHistoryPoint> = emptyList()
)

data class SystemHealthSnapshot(
    val isOnline: Boolean,
    val transportLabel: String,
    val ramUsedMb: Long,
    val ramMaxMb: Long,
    val vaultEncryptionActive: Boolean,
    val localStorageKb: Long,
    val recordCount: Int,
    val lastCheckedMillis: Long = System.currentTimeMillis()
)

/**
 * Manages optional HTTPS TLS encrypted synchronization, strict URL/SSRF validation,
 * real-time sync analytics metrics, and device system-health telemetry.
 * Never fakes cloud sync: when no server URL is configured, status clearly reports LOCAL_ONLY.
 */
object SyncAndBackupManager {
    private const val KEY_SYNC_CONFIG = "enc_sync_config_json"
    private const val KEY_SYNC_TOKEN = "enc_sync_bearer_token"
    private const val MAX_HISTORY = 20

    /**
     * Validates a user-configured sync endpoint strictly to HTTPS and blocks
     * loopback, link-local, metadata, and private RFC-1918 IP ranges.
     */
    fun validateSyncEndpoint(rawUrl: String): Result<URL> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter an HTTPS server URL."))
        }
        val url = runCatching { URL(trimmed) }.getOrElse {
            return Result.failure(IllegalArgumentException("Invalid URL format."))
        }
        if (!url.protocol.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Only encrypted https:// endpoints are allowed."))
        }
        val host = url.host.orEmpty().lowercase(Locale.US)
        if (host.isBlank() ||
            host == "localhost" ||
            host.endsWith(".local") ||
            host == "169.254.169.254" ||
            host == "::1" ||
            host == "0.0.0.0"
        ) {
            return Result.failure(IllegalArgumentException("Private or local network endpoints are blocked."))
        }
        runCatching {
            val addr = InetAddress.getByName(host)
            if (addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress || addr.isAnyLocalAddress) {
                return Result.failure(IllegalArgumentException("Private or local IP addresses are blocked."))
            }
        }
        return Result.success(url)
    }

    fun loadConfig(context: Context): SyncConfig {
        return try {
            val raw = SecurityEncryptionHelper.readEncryptedString(context, KEY_SYNC_CONFIG)
                ?: return SyncConfig()
            val token = SecurityEncryptionHelper.readEncryptedString(context, KEY_SYNC_TOKEN).orEmpty()
            val o = JSONObject(raw)
            val serverUrl = o.optString("serverUrl", "")
            val statusRaw = o.optString("lastStatus", if (serverUrl.isBlank()) "LOCAL_ONLY" else "IDLE")
            val status = runCatching { SyncStatus.valueOf(statusRaw) }
                .getOrDefault(if (serverUrl.isBlank()) SyncStatus.LOCAL_ONLY else SyncStatus.IDLE)
            val histArr = o.optJSONArray("history") ?: JSONArray()
            val history = (0 until histArr.length()).map { i ->
                val h = histArr.getJSONObject(i)
                SyncHistoryPoint(
                    timestampMillis = h.optLong("ts", 0L),
                    latencyMs = h.optLong("lat", 0L),
                    bytesTransferred = h.optInt("bytes", 0),
                    success = h.optBoolean("ok", false),
                    message = h.optString("msg", "")
                )
            }
            SyncConfig(
                serverUrl = serverUrl,
                bearerToken = token,
                autoSyncEnabled = o.optBoolean("autoSyncEnabled", false),
                lastSyncMillis = o.optLong("lastSyncMillis", 0L),
                lastLatencyMs = o.optLong("lastLatencyMs", 0L),
                lastStatus = if (serverUrl.isBlank()) SyncStatus.LOCAL_ONLY else status,
                lastError = o.optString("lastError").takeIf { it.isNotBlank() },
                queuedItems = o.optInt("queuedItems", 0),
                totalSyncSuccessCount = o.optInt("okCount", 0),
                totalSyncErrorCount = o.optInt("errCount", 0),
                lastBytesUploaded = o.optInt("lastBytes", 0),
                history = history
            )
        } catch (_: Throwable) {
            SyncConfig()
        }
    }

    fun saveConfig(context: Context, config: SyncConfig) {
        try {
            val histArr = JSONArray()
            config.history.takeLast(MAX_HISTORY).forEach { h ->
                histArr.put(
                    JSONObject().apply {
                        put("ts", h.timestampMillis)
                        put("lat", h.latencyMs)
                        put("bytes", h.bytesTransferred)
                        put("ok", h.success)
                        put("msg", h.message.take(120))
                    }
                )
            }
            val o = JSONObject().apply {
                put("serverUrl", config.serverUrl.trim())
                put("autoSyncEnabled", config.autoSyncEnabled)
                put("lastSyncMillis", config.lastSyncMillis)
                put("lastLatencyMs", config.lastLatencyMs)
                put("lastStatus", config.lastStatus.name)
                put("lastError", config.lastError.orEmpty())
                put("queuedItems", config.queuedItems)
                put("okCount", config.totalSyncSuccessCount)
                put("errCount", config.totalSyncErrorCount)
                put("lastBytes", config.lastBytesUploaded)
                put("history", histArr)
            }
            SecurityEncryptionHelper.saveEncryptedString(context, KEY_SYNC_CONFIG, o.toString())
            if (config.bearerToken.isNotBlank()) {
                SecurityEncryptionHelper.saveEncryptedString(context, KEY_SYNC_TOKEN, config.bearerToken.trim())
            } else {
                SecurityEncryptionHelper.removeEncryptedString(context, KEY_SYNC_TOKEN)
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Uploads an AES-256-GCM encrypted payload envelope to the user's configured HTTPS endpoint.
     * Fires a critical sync error push notification on failure.
     */
    fun performEncryptedHttpsSync(
        context: Context,
        plainPayloadJson: String,
        currentConfig: SyncConfig,
        passphraseForEnvelope: String? = null
    ): SyncConfig {
        if (currentConfig.serverUrl.isBlank()) {
            return currentConfig.copy(
                lastStatus = SyncStatus.LOCAL_ONLY,
                lastError = null
            )
        }
        val validatedUrl = validateSyncEndpoint(currentConfig.serverUrl).getOrElse { err ->
            val updated = recordFailure(currentConfig, err.message ?: "Invalid HTTPS endpoint")
            saveConfig(context, updated)
            EthioNotificationHelper.showSyncErrorNotification(
                context,
                "EthioFitness Sync Error",
                err.message ?: "Sync endpoint must use a valid public https:// URL."
            )
            return updated
        }

        val encryptedBody = try {
            val envelope = if (!passphraseForEnvelope.isNullOrBlank() && passphraseForEnvelope.length >= 8) {
                SecurityEncryptionHelper.encryptBackup(plainPayloadJson, passphraseForEnvelope)
            } else {
                SecurityEncryptionHelper.encrypt(plainPayloadJson, context)
                    ?: error("Local encryption key unavailable.")
            }
            JSONObject().apply {
                put("app", "EthioFitness")
                put("cipher", "AES-256-GCM")
                put("timestampMillis", System.currentTimeMillis())
                put("payload", envelope)
            }.toString()
        } catch (t: Throwable) {
            val updated = recordFailure(currentConfig, "Encryption error: ${t.message}")
            saveConfig(context, updated)
            return updated
        }

        val startMs = System.currentTimeMillis()
        val bodyBytes = encryptedBody.toByteArray(Charsets.UTF_8)
        return try {
            val conn = (validatedUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 12_000
                doOutput = true
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("X-EthioFitness-Cipher", "AES-256-GCM")
                if (currentConfig.bearerToken.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${currentConfig.bearerToken}")
                }
            }
            BufferedOutputStream(conn.outputStream).use { out ->
                out.write(bodyBytes)
                out.flush()
            }
            val code = conn.responseCode
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            conn.disconnect()

            if (code in 200..299) {
                val point = SyncHistoryPoint(
                    timestampMillis = System.currentTimeMillis(),
                    latencyMs = latency,
                    bytesTransferred = bodyBytes.size,
                    success = true,
                    message = "HTTP $code OK"
                )
                currentConfig.copy(
                    lastStatus = SyncStatus.OK,
                    lastSyncMillis = point.timestampMillis,
                    lastLatencyMs = latency,
                    lastError = null,
                    queuedItems = 0,
                    totalSyncSuccessCount = currentConfig.totalSyncSuccessCount + 1,
                    lastBytesUploaded = bodyBytes.size,
                    history = (currentConfig.history + point).takeLast(MAX_HISTORY)
                ).also { saveConfig(context, it) }
            } else {
                val msg = "Server returned HTTP $code"
                val updated = recordFailure(currentConfig, msg, latency, bodyBytes.size)
                saveConfig(context, updated)
                EthioNotificationHelper.showSyncErrorNotification(
                    context,
                    "EthioFitness Sync Failed (HTTP $code)",
                    "Encrypted data remains safe in your local vault. Check your HTTPS endpoint."
                )
                updated
            }
        } catch (t: Throwable) {
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val msg = t.localizedMessage ?: "Network unreachable"
            val updated = recordFailure(currentConfig, msg, latency, bodyBytes.size)
            saveConfig(context, updated)
            EthioNotificationHelper.showSyncErrorNotification(
                context,
                "Critical Sync Error",
                "Could not reach HTTPS sync server ($msg). Your encrypted offline queue is preserved."
            )
            updated
        }
    }

    private fun recordFailure(
        config: SyncConfig,
        errorMessage: String,
        latencyMs: Long = 0L,
        bytes: Int = 0
    ): SyncConfig {
        val point = SyncHistoryPoint(
            timestampMillis = System.currentTimeMillis(),
            latencyMs = latencyMs,
            bytesTransferred = bytes,
            success = false,
            message = errorMessage.take(80)
        )
        return config.copy(
            lastStatus = SyncStatus.ERROR,
            lastLatencyMs = latencyMs,
            lastError = errorMessage.take(160),
            totalSyncErrorCount = config.totalSyncErrorCount + 1,
            history = (config.history + point).takeLast(MAX_HISTORY)
        )
    }

    fun collectSystemHealth(context: Context, recordCount: Int): SystemHealthSnapshot {
        val (online, transport) = checkNetwork(context)
        val rt = Runtime.getRuntime()
        val usedMb = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).coerceAtLeast(1L)
        val maxMb = (rt.maxMemory() / (1024L * 1024L)).coerceAtLeast(64L)
        val vaultBytes = runCatching {
            val prefsDir = java.io.File(context.applicationInfo.dataDir, "shared_prefs")
            prefsDir.listFiles()?.sumOf { it.length() } ?: 0L
        }.getOrDefault(0L)
        return SystemHealthSnapshot(
            isOnline = online,
            transportLabel = transport,
            ramUsedMb = usedMb,
            ramMaxMb = maxMb,
            vaultEncryptionActive = runCatching { SecurityEncryptionHelper.isKeystoreEncryptionActive(context) }.getOrDefault(false),
            localStorageKb = (vaultBytes / 1024L).coerceAtLeast(1L),
            recordCount = recordCount
        )
    }

    private fun checkNetwork(context: Context): Pair<Boolean, String> {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false to "Offline"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val net = cm.activeNetwork ?: return false to "Offline"
                val caps = cm.getNetworkCapabilities(net) ?: return false to "Offline"
                val connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val label = when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                    connected -> "Connected"
                    else -> "Offline"
                }
                connected to label
            } else {
                true to "Online"
            }
        } catch (_: Throwable) {
            false to "Unknown"
        }
    }
}

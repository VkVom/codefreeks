package com.derne.scamchecker.pipeline

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.derne.scamchecker.privacy.ApprovedMessage
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Sends only the v1 redacted contract; screenshot pixels and raw OCR never enter this client. */
object ScanApiClient {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun isConfigured(context: Context): Boolean =
        ScanServerSettings.baseUrl(context).isNotBlank() && ScanServerSettings.apiKey(context).isNotBlank()

    fun submit(context: Context, approved: ApprovedMessage, callback: (Result<String>) -> Unit) {
        val baseUrl = ScanServerSettings.baseUrl(context).trim().trimEnd('/')
        val apiKey = ScanServerSettings.apiKey(context).trim()
        if (baseUrl.isBlank() || apiKey.isBlank()) {
            callback(Result.failure(IllegalStateException("Add your server URL and mobile API key in Scamly settings.")))
            return
        }

        executor.execute {
            val result = runCatching {
                val connection = (URL("$baseUrl/api/v1/scans").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12_000
                    readTimeout = 20_000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $apiKey")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    val payload = "{\"message\":${RedactedMessageJson.serialize(approved.message)},\"uiLanguage\":\"en\"}"
                    connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                    val status = connection.responseCode
                    val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                    val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    if (status !in 200..299) {
                        val detail = runCatching { JSONObject(response).optJSONObject("error")?.optString("message") }.getOrNull()
                        throw IllegalStateException(detail?.takeIf { it.isNotBlank() } ?: "Server returned HTTP $status.")
                    }
                    response
                } finally {
                    connection.disconnect()
                }
            }
            mainHandler.post { callback(result) }
        }
    }
}

object ScanServerSettings {
    private const val PREFS = "scamly_server"
    private const val KEY_BASE_URL = "base_url"
    private const val KEY_API_KEY = "mobile_api_key"

    fun baseUrl(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_BASE_URL, "").orEmpty()

    fun apiKey(context: Context): String = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_API_KEY, "").orEmpty()

    fun save(context: Context, baseUrl: String, apiKey: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_BASE_URL, baseUrl.trim().trimEnd('/'))
            .putString(KEY_API_KEY, apiKey.trim())
            .apply()
    }
}

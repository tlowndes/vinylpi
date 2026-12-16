package com.tlowndes.vinylpi.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

// Settings and housekeeping: the same endpoints the web Settings page uses.
object PiAdmin {
    private val jsonType = "application/json".toMediaType()

    // Saves settings. Only the keys you pass change. Returns the Pi's message, if any.
    suspend fun saveSettings(base: String, values: Map<String, String>): String = withContext(Dispatchers.IO) {
        val body = buildJsonObject { values.forEach { (k, v) -> put(k, v) } }
        message(post("$base/api/settings", body.toString()))
    }

    suspend fun restartStream(base: String): String = withContext(Dispatchers.IO) {
        message(post("$base/api/restart-stream", "{}"))
    }

    suspend fun checkForUpdate(base: String): String = withContext(Dispatchers.IO) {
        message(post("$base/api/update/check", "{}"))
    }

    suspend fun updateNow(base: String): String = withContext(Dispatchers.IO) {
        message(post("$base/api/update/apply", "{}"))
    }

    suspend fun diagnostics(base: String): String = withContext(Dispatchers.IO) {
        val obj = Net.json.parseToJsonElement(post("$base/api/diagnostics", "{}")).jsonObject
        obj["report"]?.jsonPrimitive?.contentOrNull ?: "No report"
    }

    private fun message(text: String): String {
        val obj: JsonObject = Net.json.parseToJsonElement(text).jsonObject
        return obj["message"]?.jsonPrimitive?.contentOrNull ?: if (obj["ok"]?.jsonPrimitive?.contentOrNull == "true") "Done" else "Something went wrong"
    }

    private fun post(url: String, json: String): String {
        val req = Request.Builder().url(url).post(json.toRequestBody(jsonType)).build()
        try {
            Net.http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (text.isBlank()) throw ApiError("The Pi said no (${resp.code})")
                return text
            }
        } catch (e: java.io.IOException) {
            throw ApiError("Can't reach the Pi. Check you're on the same Wi-Fi.")
        }
    }
}

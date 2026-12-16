package com.tlowndes.vinylpi.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.RequestBody.Companion.asRequestBody
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.URLEncoder

// Calls to the Pi's JSON API. Each function returns a result or throws ApiError with a message for the user.
class ApiError(message: String) : Exception(message)

@Serializable
data class SearchHit(
    val release_group: String? = null,
    val title: String = "",
    val artist: String = "",
    val year: String = "",
    val cover: String? = null,
)

object Api {
    private val json = Net.json
    private val jsonType = "application/json".toMediaType()

    suspend fun search(base: String, query: String): List<SearchHit> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query, "UTF-8")
        val body = get("$base/api/search?q=$q")
        json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(SearchHit.serializer()), body)
    }

    // Sets the record on the platter. `fields` is the same body the web app sends to /api/now.
    suspend fun setNow(base: String, fields: Map<String, String>): Unit = withContext(Dispatchers.IO) {
        val payload = buildJsonObject { fields.forEach { (k, v) -> put(k, v) } }
        post("$base/api/now", payload.toString().toRequestBody(jsonType))
    }

    // Adds a record you own to the shelf without playing it. Same fields as setNow.
    suspend fun addToShelf(base: String, fields: Map<String, String>) {
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject { fields.forEach { (k, v) -> put(k, v) } }
            post("$base/api/collection", payload.toString().toRequestBody(jsonType))
        }
    }

    // Barcode lookup. Returns the record's ids so setNow can load it fully.
    suspend fun barcode(base: String, code: String): Map<String, String> = withContext(Dispatchers.IO) {
        val body = get("$base/api/barcode/$code")
        val obj = json.parseToJsonElement(body).jsonObject
        listOf("release", "release_group", "discogs")
            .mapNotNull { key -> obj[key]?.jsonPrimitive?.contentOrNull?.let { key to it } }
            .toMap()
    }

    // Photo of the sleeve. Returns the search text the Pi worked out (may be empty).
    suspend fun coverScan(base: String, photo: File): String = withContext(Dispatchers.IO) {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("photo", photo.name, photo.asRequestBody("image/jpeg".toMediaType()))
            .build()
        val text = post("$base/api/cover", body)
        val obj = json.parseToJsonElement(text).jsonObject
        obj["query"]?.jsonPrimitive?.contentOrNull.orEmpty()
    }

    // "What's this?": listens to the stream for ~9 seconds and names the song.
    suspend fun identify(base: String): String = withContext(Dispatchers.IO) {
        val text = post("$base/api/identify", "".toRequestBody(null))
        val obj: JsonObject = json.parseToJsonElement(text).jsonObject
        if (obj["found"]?.jsonPrimitive?.contentOrNull == "true") {
            val song = obj["song"]?.jsonObject
            val title = song?.get("title")?.jsonPrimitive?.contentOrNull.orEmpty()
            val artist = song?.get("artist")?.jsonPrimitive?.contentOrNull.orEmpty()
            "Now playing: $title${if (artist.isNotEmpty()) " by $artist" else ""}"
        } else {
            obj["message"]?.jsonPrimitive?.contentOrNull ?: "Couldn't name that one."
        }
    }

    private fun get(url: String): String {
        val req = Request.Builder().url(url).build()
        return execute(req)
    }

    private fun post(url: String, body: RequestBody): String {
        val req = Request.Builder().url(url).post(body).build()
        return execute(req)
    }

    private fun execute(req: Request): String = try {
        Net.http.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching { json.parseToJsonElement(text).jsonObject["error"]?.jsonPrimitive?.contentOrNull }.getOrNull()
                throw ApiError(msg ?: "The Pi said no (${resp.code})")
            }
            text
        }
    } catch (e: java.io.IOException) {
        throw ApiError("Can't reach the Pi. Check you're on the same Wi-Fi.")
    }
}

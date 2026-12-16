package com.tlowndes.vinylpi.net

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

// Shared HTTP client and JSON settings for talking to the Pi's Flask API.
object Net {
    val json = Json { ignoreUnknownKeys = true }

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    // Server-sent events stay open for a long time, so no read timeout.
    val sse: OkHttpClient = http.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).build()
}

// Shapes match what app/server.py sends in /api/state and /api/events.
@Serializable
data class Track(val number: String = "", val title: String = "", val length: String = "")

@Serializable
data class SpunRecord(
    val title: String = "",
    val artist: String = "",
    val cover: String? = null,
    val side: String? = null,
    val sides: List<String> = emptyList(),
    val tracks: List<Track> = emptyList(),
)

@Serializable
data class PiState(
    val now: SpunRecord? = null,
    val history: List<SpunRecord> = emptyList(),
    val spins: Int = 0,
)

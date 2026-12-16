package com.tlowndes.vinylpi.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.Request

// Shapes from app/collection.py and app/stats.py. Only the fields the app shows.
@Serializable
data class ShelfItem(
    val id: String? = null,
    val title: String = "",
    val artist: String = "",
    val cover: String? = null,
)

@Serializable
data class TopRecord(val title: String = "", val artist: String = "", val cover: String? = null, val spins: Int = 0)

@Serializable
data class TopArtist(val artist: String = "", val spins: Int = 0, val minutes: Int = 0)

@Serializable
data class RecentPlay(val title: String = "", val artist: String = "", val cover: String? = null, val minutes: Double = 0.0)

@Serializable
data class StatsSummary(
    val spins: Int = 0,
    val minutes: Int = 0,
    val records: Int = 0,
    val artists: Int = 0,
    val top_records: List<TopRecord> = emptyList(),
    val top_artists: List<TopArtist> = emptyList(),
    val recent: List<RecentPlay> = emptyList(),
)

object ShelfApi {
    suspend fun shelf(base: String): List<ShelfItem> = withContext(Dispatchers.IO) {
        val text = getText("$base/api/collection")
        Net.json.decodeFromString(ListSerializer(ShelfItem.serializer()), text)
    }

    // days: 0 = all time, 7 or 30 = the last N days.
    suspend fun stats(base: String, days: Int): StatsSummary = withContext(Dispatchers.IO) {
        Net.json.decodeFromString(StatsSummary.serializer(), getText("$base/api/stats?days=$days"))
    }

    private fun getText(url: String): String {
        val req = Request.Builder().url(url).build()
        try {
            Net.http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw ApiError("The Pi said no (${resp.code})")
                return resp.body?.string().orEmpty()
            }
        } catch (e: java.io.IOException) {
            throw ApiError("Can't reach the Pi. Check you're on the same Wi-Fi.")
        }
    }
}

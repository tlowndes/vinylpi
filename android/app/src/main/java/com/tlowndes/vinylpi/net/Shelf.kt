package com.tlowndes.vinylpi.net

import android.graphics.BitmapFactory
import android.graphics.Color
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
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
    val year: String? = null,
    val section: String? = null,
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

    // Average hue of the cover, in degrees, the way the web shelf's colour order reads it.
    // -1 for greys and covers with little colour, so they sort to the end.
    suspend fun hue(url: String): Float = withContext(Dispatchers.IO) {
        val bytes = try {
            Net.http.newCall(Request.Builder().url(url).build()).execute().use { r -> if (r.isSuccessful) r.body?.bytes() else null }
        } catch (e: java.io.IOException) {
            null
        } ?: return@withContext -1f
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = 8 })
            ?: return@withContext -1f
        val hsv = FloatArray(3)
        var sx = 0.0
        var sy = 0.0
        var n = 0
        for (y in 0 until bmp.height step 2) {
            for (x in 0 until bmp.width step 2) {
                Color.colorToHSV(bmp.getPixel(x, y), hsv)
                val sat = hsv[1]
                if (hsv[2] < 0.15f || sat < 0.15f) continue
                val rad = Math.toRadians(hsv[0].toDouble())
                sx += cos(rad) * sat
                sy += sin(rad) * sat
                n++
            }
        }
        bmp.recycle()
        if (n < 20) -1f else ((Math.toDegrees(atan2(sy, sx)) + 360.0) % 360.0).toFloat()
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

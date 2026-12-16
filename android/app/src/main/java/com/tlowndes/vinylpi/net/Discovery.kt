package com.tlowndes.vinylpi.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

// Finds the Pi. Tries the last address that worked, then the fixed names from the README.
// TODO (later PR): add Android NSD (mDNS) lookup for the Pi's avahi service.
object Discovery {
    private val known = listOf("http://vinylpi.home.arpa:8880", "http://vinyl.local")

    suspend fun find(saved: String?): String? = withContext(Dispatchers.IO) {
        for (base in listOfNotNull(saved) + known) {
            if (ping(base)) return@withContext base
        }
        null
    }

    private fun ping(base: String): Boolean = try {
        Net.http.newCall(Request.Builder().url("$base/api/health").build()).execute().use { it.isSuccessful }
    } catch (e: Exception) {
        false
    }
}

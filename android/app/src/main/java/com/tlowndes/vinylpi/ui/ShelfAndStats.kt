package com.tlowndes.vinylpi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tlowndes.vinylpi.net.ApiError
import com.tlowndes.vinylpi.net.ShelfApi
import com.tlowndes.vinylpi.net.ShelfItem
import com.tlowndes.vinylpi.net.StatsSummary
import com.tlowndes.vinylpi.ui.theme.Base
import com.tlowndes.vinylpi.ui.theme.TextDim
import com.tlowndes.vinylpi.ui.theme.TextMute
import com.tlowndes.vinylpi.ui.theme.TextPrimary

// Your shelf: the records you own, filed by artist (surname first, "The" dropped).
@Composable
fun ShelfScreen(base: String, onBack: () -> Unit) {
    var items by remember { mutableStateOf<List<ShelfItem>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(base) {
        try {
            items = ShelfApi.shelf(base).sortedBy { filing(it.artist) }
        } catch (e: ApiError) {
            error = e.message ?: "Couldn't load the shelf"
        }
    }
    Column(modifier = Modifier.fillMaxSize().background(Base).padding(20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onBack) { Text("Back") }
            Text("Shelf", color = TextPrimary)
        }
        Spacer(Modifier.height(12.dp))
        if (error.isNotEmpty()) Text(error, color = TextMute)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(items) { item ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text(item.title, color = TextPrimary)
                    Text(item.artist, color = TextDim)
                }
            }
        }
    }
}

// Stats: spins and time with the needle down, top records and artists, recent plays.
@Composable
fun StatsScreen(base: String, onBack: () -> Unit) {
    var days by remember { mutableStateOf(7) }
    var stats by remember { mutableStateOf<StatsSummary?>(null) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(base, days) {
        try {
            stats = ShelfApi.stats(base, days)
            error = ""
        } catch (e: ApiError) {
            error = e.message ?: "Couldn't load stats"
        }
    }
    Column(modifier = Modifier.fillMaxSize().background(Base).padding(20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onBack) { Text("Back") }
            Button(onClick = { days = 7 }) { Text("7 days") }
            Button(onClick = { days = 30 }) { Text("30 days") }
            Button(onClick = { days = 0 }) { Text("All") }
        }
        Spacer(Modifier.height(12.dp))
        if (error.isNotEmpty()) Text(error, color = TextMute)
        val s = stats
        if (s != null) {
            Text("${s.spins} spins · ${s.minutes} min · ${s.records} records · ${s.artists} artists", color = TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(s.top_records) { r ->
                    Text("${r.spins}× ${r.title} — ${r.artist}", color = TextPrimary, modifier = Modifier.padding(vertical = 4.dp))
                }
                items(s.top_artists) { a ->
                    Text("${a.spins}× ${a.artist} (${a.minutes} min)", color = TextMute, modifier = Modifier.padding(vertical = 4.dp))
                }
                items(s.recent) { p ->
                    Text("${p.title} — ${p.artist} · ${Math.round(p.minutes)} min", color = TextDim, modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
    }
}

// "The Beatles" files as "Beatles, The": sort on the surname-first form, lowercase.
internal fun filing(artist: String): String {
    val a = artist.trim().lowercase()
    return if (a.startsWith("the ")) a.removePrefix("the ") else a
}

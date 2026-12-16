package com.tlowndes.vinylpi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import com.tlowndes.vinylpi.net.SpunRecord
import com.tlowndes.vinylpi.ui.theme.Accent
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tlowndes.vinylpi.net.Api
import com.tlowndes.vinylpi.net.ApiError
import com.tlowndes.vinylpi.net.ShelfApi
import com.tlowndes.vinylpi.net.ShelfItem
import com.tlowndes.vinylpi.net.StatsSummary
import com.tlowndes.vinylpi.ui.theme.Base
import com.tlowndes.vinylpi.ui.theme.TextDim
import com.tlowndes.vinylpi.ui.theme.TextMute
import com.tlowndes.vinylpi.ui.theme.TextPrimary

// Your shelf: the records you own, in the order you choose. Same four orders as the web shelf.
enum class ShelfOrder(val label: String) { Artist("Artist"), Genre("Genre"), Colour("Colour"), Year("Year") }

private sealed class ShelfRow {
    data class Header(val label: String) : ShelfRow()
    data class Entry(val item: ShelfItem) : ShelfRow()
}

@Composable
fun ShelfScreen(
    base: String,
    nowRecord: SpunRecord?,
    onBack: () -> Unit,
    onPlayed: () -> Unit,
    onFind: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<ShelfItem>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var order by remember { mutableStateOf(ShelfOrder.Artist) }
    var hues by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
    var query by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(base) {
        try {
            items = ShelfApi.shelf(base)
        } catch (e: ApiError) {
            error = e.message ?: "Couldn't load the shelf"
        }
    }

    // Colour order needs each cover's hue, measured once per cover.
    LaunchedEffect(order, items) {
        if (order != ShelfOrder.Colour) return@LaunchedEffect
        val found = hues.toMutableMap()
        for (item in items) {
            val url = shelfCoverUrl(base, item.cover) ?: continue
            if (!found.containsKey(url)) found[url] = ShelfApi.hue(url)
        }
        hues = found
    }

    val sorted = remember(items, order, hues) {
        when (order) {
            ShelfOrder.Artist -> items.sortedBy { filing(it.artist) }
            ShelfOrder.Genre -> items.sortedWith(compareBy<ShelfItem>({ it.section ?: "Other" }, { filing(it.artist) }))
            ShelfOrder.Year -> items.sortedWith(compareBy<ShelfItem>({ it.year ?: "" }, { filing(it.artist) }))
            ShelfOrder.Colour -> items.sortedWith(compareBy<ShelfItem>({ colourRank(hues[shelfCoverUrl(base, it.cover)]) }, { filing(it.artist) }))
        }
    }

    val matching = remember(sorted, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) sorted else sorted.filter { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
    }

    val rows = remember(matching, order) {
        buildList {
            var last: String? = null
            for (item in matching) {
                val group = groupOf(item, order)
                if (group != null && group != last) {
                    add(ShelfRow.Header(group))
                    last = group
                }
                add(ShelfRow.Entry(item))
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Base).padding(horizontal = 16.dp)) {
        SleeveBackBar("Shelf", onBack)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search your shelf") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        SleeveButton(onClick = onFind, modifier = Modifier.fillMaxWidth()) { Text("+ New record") }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ShelfOrder.values().forEach { option ->
                SleeveButton(
                    onClick = { order = option },
                    primary = option == order,
                    modifier = Modifier.weight(1f),
                ) { Text(option.label, fontSize = 13.sp) }
            }
        }
        if (message.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(message, color = TextMute, fontSize = 14.sp)
        }
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(error, color = TextMute)
        } else if (items.isNotEmpty() && matching.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("No records match \"$query\".", color = TextMute, fontSize = 14.sp)
        } else if (items.isEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text("Your shelf is empty", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text("Records you play land here. Add ones you own from New record.", color = TextDim, fontSize = 14.sp)
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(rows) { row ->
                when (row) {
                    is ShelfRow.Header -> Kicker(row.label, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                    is ShelfRow.Entry -> ShelfEntry(
                        base = base,
                        item = row.item,
                        playing = nowRecord != null && nowRecord.title == row.item.title && nowRecord.artist == row.item.artist,
                        onPlay = {
                            val id = row.item.id ?: return@ShelfEntry
                            scope.launch {
                                try {
                                    Api.setNow(base, mapOf("collection_id" to id))
                                    onPlayed()
                                } catch (e: Exception) {
                                    message = e.message ?: "Couldn't play that one"
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfEntry(base: String, item: ShelfItem, playing: Boolean, onPlay: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onPlay)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverBox(modifier = Modifier.size(48.dp)) {
            val url = shelfCoverUrl(base, item.cover)
            if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(item.title, color = if (playing) Accent else TextPrimary, fontSize = 16.sp, maxLines = 1, fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Normal)
            Text(if (playing) "Playing now · ${item.artist}" else item.artist, color = if (playing) Accent else TextDim, fontSize = 14.sp, maxLines = 1)
        }
    }
}

// Group label for each order; colour order has no headers (it's a rainbow).
private fun groupOf(item: ShelfItem, order: ShelfOrder): String? = when (order) {
    ShelfOrder.Artist -> filing(item.artist).firstOrNull()?.uppercase() ?: "#"
    ShelfOrder.Genre -> item.section ?: "Other"
    ShelfOrder.Year -> item.year?.takeIf { it.isNotBlank() } ?: "No year"
    ShelfOrder.Colour -> null
}

// Start the rainbow at red and send greys to the end, as the web shelf does.
private fun colourRank(hue: Float?): Float = when {
    hue == null -> 2000f
    hue < 0f -> 1000f
    else -> (hue + 15f) % 360f
}

private fun shelfCoverUrl(base: String, cover: String?): String? = when {
    cover.isNullOrBlank() -> null
    cover.startsWith("http") -> cover
    else -> base + cover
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
        SleeveBackBar("Stats", onBack)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SleeveButton(onClick = { days = 7 }, modifier = Modifier.weight(1f)) { Text("7 days") }
            SleeveButton(onClick = { days = 30 }, modifier = Modifier.weight(1f)) { Text("30 days") }
            SleeveButton(onClick = { days = 0 }, modifier = Modifier.weight(1f)) { Text("All") }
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

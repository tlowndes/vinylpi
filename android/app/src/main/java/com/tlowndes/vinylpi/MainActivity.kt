package com.tlowndes.vinylpi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import com.tlowndes.vinylpi.ui.SleeveButton
import com.tlowndes.vinylpi.ui.SleevePanel
import com.tlowndes.vinylpi.ui.Kicker
import com.tlowndes.vinylpi.ui.SleeveTopBar
import com.tlowndes.vinylpi.ui.CoverBox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tlowndes.vinylpi.net.Api
import com.tlowndes.vinylpi.net.PiState
import com.tlowndes.vinylpi.net.SpunRecord
import com.tlowndes.vinylpi.ui.SearchScreen
import com.tlowndes.vinylpi.ui.ShelfScreen
import com.tlowndes.vinylpi.ui.SettingsScreen
import com.tlowndes.vinylpi.ui.StatsScreen
import com.tlowndes.vinylpi.ui.theme.Accent
import com.tlowndes.vinylpi.ui.theme.Base
import com.tlowndes.vinylpi.ui.theme.Surface
import com.tlowndes.vinylpi.ui.theme.TextDim
import com.tlowndes.vinylpi.ui.theme.TextMute
import com.tlowndes.vinylpi.ui.theme.TextPrimary
import com.tlowndes.vinylpi.ui.theme.VinylPiTheme
import kotlinx.coroutines.launch

private enum class Screen { Now, Find, Shelf, Stats, Settings }

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VinylPiTheme {
                VinylPiApp(vm)
            }
        }
    }
}

@Composable
private fun VinylPiApp(vm: MainViewModel) {
    val connected by vm.connected.collectAsState()
    val message by vm.message.collectAsState()
    val base by vm.base.collectAsState()
    val state by vm.state.collectAsState()
    val playing by vm.playing.collectAsState()
    var screen by remember { mutableStateOf(Screen.Now) }

    when {
        !connected -> ConnectScreen(message = message, onRetry = { vm.connect() }, onAddress = { vm.setBase(it) })
        screen == Screen.Find -> SearchScreen(
            base = base.orEmpty(),
            onDone = { screen = Screen.Now },
            onBack = { screen = Screen.Now },
        )
        screen == Screen.Shelf -> ShelfScreen(base = base.orEmpty(), onBack = { screen = Screen.Now })
        screen == Screen.Stats -> StatsScreen(base = base.orEmpty(), onBack = { screen = Screen.Now })
        screen == Screen.Settings -> SettingsScreen(base = base.orEmpty(), onBack = { screen = Screen.Now })
        else -> NowPlayingScreen(
            base = base.orEmpty(),
            state = state,
            playing = playing,
            onToggle = { vm.togglePlay() },
            onFind = { screen = Screen.Find },
            onShelf = { screen = Screen.Shelf },
            onStats = { screen = Screen.Stats },
            onSettings = { screen = Screen.Settings },
        )
    }
}

@Composable
private fun ConnectScreen(message: String, onRetry: () -> Unit, onAddress: (String) -> Unit) {
    var address by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().background(Base).padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, color = TextPrimary)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Pi address, e.g. 192.168.1.20") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        Spacer(Modifier.height(12.dp))
        SleeveButton(onClick = { onAddress(address) }, enabled = address.isNotBlank(), primary = true, modifier = Modifier.fillMaxWidth()) {
            Text("Connect")
        }
        Spacer(Modifier.height(8.dp))
        SleeveButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Look again") }
    }
}

@Composable
private fun NowPlayingScreen(
    base: String,
    state: PiState,
    playing: Boolean,
    onToggle: () -> Unit,
    onFind: () -> Unit,
    onShelf: () -> Unit,
    onStats: () -> Unit,
    onSettings: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    val now: SpunRecord? = state.now

    Column(modifier = Modifier.fillMaxSize().background(Base).padding(20.dp)) {
        SleeveTopBar("Vinyl Pi", action = {
            Kicker(if (playing) "● live" else "○ stopped")
        })
        if (now == null) {
            Text("Nothing on the platter yet", color = TextMute)
            Spacer(Modifier.height(12.dp))
        } else {
            CoverBox(modifier = Modifier.size(220.dp).align(Alignment.CenterHorizontally)) {
                val url = coverUrl(base, now.cover)
                if (url != null) {
                    AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(now.title, color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            Text(now.artist, color = TextMute, fontSize = 15.sp)
            Kicker("Side ${now.side ?: "A"}", modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(12.dp))
            SleevePanel(modifier = Modifier.weight(1f)) {
                LazyColumn {
                    items(now.tracks) { track ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(track.number, color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text(track.title, color = TextPrimary, modifier = Modifier.weight(1f))
                            Text(track.length, color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (note.isNotEmpty()) {
            Text(note, color = TextMute)
            Spacer(Modifier.height(8.dp))
        }
        SleeveButton(onClick = onToggle, primary = true, modifier = Modifier.fillMaxWidth()) {
            Text(if (playing) "Pause" else "Play")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SleeveButton(
                onClick = {
                    listening = true
                    scope.launch {
                        note = try {
                            Api.identify(base)
                        } catch (e: Exception) {
                            e.message ?: "Couldn't listen"
                        }
                        listening = false
                    }
                },
                enabled = !listening,
                modifier = Modifier.weight(1f),
            ) { Text(if (listening) "Listening…" else "What's this?") }
            SleeveButton(onClick = onFind, modifier = Modifier.weight(1f)) { Text("New record") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SleeveButton(onClick = onShelf, modifier = Modifier.weight(1f)) { Text("Shelf") }
            SleeveButton(onClick = onStats, modifier = Modifier.weight(1f)) { Text("Stats") }
            SleeveButton(onClick = onSettings, modifier = Modifier.weight(1f)) { Text("Settings") }
        }
    }
}

private fun coverUrl(base: String, cover: String?): String? = when {
    cover.isNullOrBlank() -> null
    cover.startsWith("http") -> cover
    else -> base + cover
}

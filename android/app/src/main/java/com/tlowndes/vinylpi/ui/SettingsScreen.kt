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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tlowndes.vinylpi.net.PiAdmin
import com.tlowndes.vinylpi.ui.theme.Base
import com.tlowndes.vinylpi.ui.theme.TextDim
import com.tlowndes.vinylpi.ui.theme.TextMute
import com.tlowndes.vinylpi.ui.theme.TextPrimary
import kotlinx.coroutines.launch

// Settings: keys and tokens, restart, updates and the diagnostics report.
// Keys are sent to the Pi the same way the web Settings page sends them, and stay on the Pi.
@Composable
fun SettingsScreen(base: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var discogs by remember { mutableStateOf("") }
    var audd by remember { mutableStateOf("") }
    var anthropic by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var report by remember { mutableStateOf("") }

    fun run(block: suspend () -> Unit) {
        scope.launch {
            message = try {
                block()
                message
            } catch (e: Exception) {
                e.message ?: "Something went wrong"
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Base).padding(20.dp).verticalScroll(rememberScrollState()),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SleeveButton(onClick = onBack) { Text("Back") }
            Text("Settings", color = TextPrimary)
        }
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(value = discogs, onValueChange = { discogs = it }, label = { Text("Discogs token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = audd, onValueChange = { audd = it }, label = { Text("AudD token (What's this?)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = anthropic, onValueChange = { anthropic = it }, label = { Text("Anthropic key (cover scan)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        SleeveButton(
            onClick = {
                val values = buildMap {
                    if (discogs.isNotBlank()) put("discogs_token", discogs.trim())
                    if (audd.isNotBlank()) put("audd_token", audd.trim())
                    if (anthropic.isNotBlank()) put("anthropic_key", anthropic.trim())
                }
                run {
                    val m = PiAdmin.saveSettings(base, values)
                    discogs = ""; audd = ""; anthropic = ""
                    message = m.ifEmpty { "Saved" }
                }
            },
            enabled = discogs.isNotBlank() || audd.isNotBlank() || anthropic.isNotBlank(),
            primary = true,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save keys") }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SleeveButton(onClick = { run { message = PiAdmin.restartStream(base) } }) { Text("Restart stream") }
            SleeveButton(onClick = { run { message = PiAdmin.checkForUpdate(base) } }) { Text("Check updates") }
            SleeveButton(onClick = { run { message = PiAdmin.updateNow(base) } }) { Text("Update now") }
        }
        Spacer(Modifier.height(8.dp))
        SleeveButton(onClick = { run { report = PiAdmin.diagnostics(base) } }, modifier = Modifier.fillMaxWidth()) {
            Text("Get a report")
        }

        if (message.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(message, color = TextMute)
        }
        if (report.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(report, color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }
    }
}

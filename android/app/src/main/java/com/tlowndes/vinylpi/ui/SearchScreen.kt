package com.tlowndes.vinylpi.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.tlowndes.vinylpi.net.Api
import com.tlowndes.vinylpi.net.SearchHit
import com.tlowndes.vinylpi.ui.theme.Base
import com.tlowndes.vinylpi.ui.theme.TextDim
import com.tlowndes.vinylpi.ui.theme.TextMute
import com.tlowndes.vinylpi.ui.theme.TextPrimary
import java.io.File
import kotlinx.coroutines.launch

// Find a record: type it, scan its barcode, or photograph the sleeve. Picking one puts it on the platter.
@Composable
fun SearchScreen(base: String, onDone: () -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var message by remember { mutableStateOf("") }
    var pendingPhoto by remember { mutableStateOf<File?>(null) }

    fun run(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                message = e.message ?: "Something went wrong"
            }
        }
    }

    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val file = pendingPhoto
        if (saved && file != null) {
            run {
                val text = Api.coverScan(base, file)
                query = text
                hits = if (text.isBlank()) emptyList() else Api.search(base, text)
                message = if (text.isBlank()) "Couldn't read the sleeve. Type the name instead." else ""
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Base).padding(20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onBack) { Text("Back") }
            Text("New record", color = TextPrimary)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Artist or album") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { run { hits = Api.search(base, query); message = "" } }, enabled = query.isNotBlank()) {
                Text("Search")
            }
            Button(onClick = {
                GmsBarcodeScanning.getClient(context).startScan()
                    .addOnSuccessListener { code ->
                        val raw = code.rawValue
                        if (raw != null) run {
                            val ids = Api.barcode(base, raw)
                            if (ids.isEmpty()) message = "No record with that barcode." else {
                                Api.setNow(base, ids)
                                onDone()
                            }
                        }
                    }
                    .addOnFailureListener { message = "Barcode scan failed: ${it.message}" }
            }) { Text("Barcode") }
            Button(onClick = {
                val file = File(context.cacheDir, "sleeve.jpg")
                pendingPhoto = file
                takePhoto.launch(photoUri(context, file))
            }) { Text("Cover") }
        }
        if (message.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(message, color = TextMute)
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(hits) { hit ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).clickable {
                    run {
                        val fields = hit.release_group?.let { mapOf("release_group" to it) }
                            ?: mapOf("title" to hit.title, "artist" to hit.artist)
                        Api.setNow(base, fields)
                        onDone()
                    }
                }) {
                    Text(hit.title, color = TextPrimary)
                    Text("${hit.artist}${if (hit.year.isNotEmpty()) " · ${hit.year}" else ""}", color = TextDim)
                }
            }
        }
    }
}

private fun photoUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

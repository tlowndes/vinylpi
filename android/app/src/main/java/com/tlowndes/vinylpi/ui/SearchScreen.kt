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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.tlowndes.vinylpi.net.Api
import com.tlowndes.vinylpi.net.SearchHit
import com.tlowndes.vinylpi.ui.theme.Accent
import com.tlowndes.vinylpi.ui.theme.Base
import com.tlowndes.vinylpi.ui.theme.TextDim
import com.tlowndes.vinylpi.ui.theme.TextMute
import com.tlowndes.vinylpi.ui.theme.TextPrimary
import java.io.File
import kotlinx.coroutines.launch

// New record: type it, scan the barcode, or photograph the sleeve. Picking one puts it on the platter.
@Composable
fun SearchScreen(base: String, onDone: () -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pendingPhoto by remember { mutableStateOf<File?>(null) }

    fun run(block: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                message = e.message ?: "Something went wrong"
            } finally {
                busy = false
            }
        }
    }

    fun doSearch() {
        if (query.isBlank()) {
            message = "Type an artist or album first."
            return
        }
        run {
            hits = Api.search(base, query)
            message = if (hits.isEmpty()) "No matches. Try fewer words." else ""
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

    fun scanBarcode() {
        GmsBarcodeScanning.getClient(context).startScan()
            .addOnSuccessListener { code ->
                val raw = code.rawValue
                if (raw != null) run {
                    val ids = Api.barcode(base, raw)
                    if (ids.isEmpty()) {
                        message = "No record with that barcode."
                    } else {
                        Api.setNow(base, ids)
                        onDone()
                    }
                }
            }
            .addOnFailureListener { message = "Barcode scan failed: ${it.message}" }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Base).padding(horizontal = 16.dp).imePadding(),
    ) {
        SleeveBackBar("New record", onBack)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Artist or album") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { doSearch() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        SleeveButton(onClick = { doSearch() }, primary = true, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (busy) "Searching…" else "Search")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SleeveButton(onClick = { scanBarcode() }, modifier = Modifier.weight(1f)) { Text("Barcode") }
            SleeveButton(
                onClick = {
                    val file = File(context.cacheDir, "sleeve.jpg")
                    pendingPhoto = file
                    takePhoto.launch(photoUri(context, file))
                },
                modifier = Modifier.weight(1f),
            ) { Text("Sleeve photo") }
        }
        if (busy) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Accent)
                Text("Searching MusicBrainz…", color = TextMute, fontSize = 14.sp)
            }
        }
        if (message.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(message, color = TextMute, fontSize = 14.sp)
        }
        if (hits.isEmpty()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Find a record", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Type an artist or album, or scan the barcode on the back of the sleeve.",
                    color = TextDim,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(hits) { hit ->
                    val fields = hit.release_group?.let { mapOf("release_group" to it) }
                        ?: mapOf("title" to hit.title, "artist" to hit.artist)
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    run {
                                        Api.setNow(base, fields)
                                        onDone()
                                    }
                                }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(hit.title, color = TextPrimary, fontSize = 16.sp, maxLines = 1)
                            Text(
                                "${hit.artist}${if (hit.year.isNotEmpty()) " · ${hit.year}" else ""}",
                                color = TextDim,
                                fontSize = 14.sp,
                                maxLines = 1,
                            )
                        }
                        SleeveButton(
                            onClick = {
                                run {
                                    Api.addToShelf(base, fields)
                                    message = "Added ${hit.title} to your shelf."
                                }
                            },
                            modifier = Modifier.width(104.dp),
                        ) { Text("+ Shelf", fontSize = 13.sp) }
                    }
                }
            }
        }
    }
}

private fun photoUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

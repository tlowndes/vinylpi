package com.tlowndes.vinylpi

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.tlowndes.vinylpi.net.Discovery
import com.tlowndes.vinylpi.net.Net
import com.tlowndes.vinylpi.net.PiState
import com.tlowndes.vinylpi.net.SpunRecord
import com.tlowndes.vinylpi.player.PlaybackService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.Request
import okhttp3.Response
import okhttp3.sse.EventSources

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("vinylpi", 0)

    private val _base = MutableStateFlow(prefs.getString("base", null))
    val base: StateFlow<String?> = _base.asStateFlow()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _message = MutableStateFlow("Looking for your Pi…")
    val message: StateFlow<String> = _message.asStateFlow()

    private val _state = MutableStateFlow(PiState())
    val state: StateFlow<PiState> = _state.asStateFlow()

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    private var events: EventSource? = null
    private var controller: MediaController? = null

    init {
        connectPlayer()
        connect()
    }

    // Finds the Pi (saved address first) and then subscribes to live updates.
    fun connect() {
        viewModelScope.launch {
            _connected.value = false
            _message.value = "Looking for your Pi…"
            val found = Discovery.find(_base.value)
            if (found == null) {
                _message.value = "Can't find your Pi. Type its address below."
            } else {
                setBase(found)
            }
        }
    }

    fun setBase(url: String) {
        val clean = url.trim().trimEnd('/').let { if (it.startsWith("http")) it else "http://$it" }
        prefs.edit().putString("base", clean).apply()
        _base.value = clean
        subscribe(clean)
    }

    private fun subscribe(base: String) {
        events?.cancel()
        val request = Request.Builder().url("$base/api/events").build()
        events = EventSources.createFactory(Net.sse).newEventSource(request, object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {
                _connected.value = true
                _message.value = "Connected"
            }

            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                try {
                    _state.value = Net.json.decodeFromString(PiState.serializer(), data)
                } catch (e: SerializationException) {
                    // Ignore a malformed update; the next one will fix it.
                }
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                _connected.value = false
                _message.value = "Lost the Pi. Trying again…"
                viewModelScope.launch {
                    delay(RETRY_MS)
                    connect()
                }
            }
        })
    }

    // The stream is on the same host as the web UI, on Icecast's port 8000.
    private fun streamUrl(): String? {
        val host = _base.value?.let { Uri.parse(it).host } ?: return null
        return "http://$host:8000/vinyl"
    }

    private fun connectPlayer() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            val c = future.get()
            c.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _playing.value = isPlaying
                }
            })
            controller = c
        }, ContextCompat.getMainExecutor(app))
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.playWhenReady) {
            c.pause()
            return
        }
        val url = streamUrl() ?: return
        // Set the item (with title, artist and cover) whenever playback starts, so the lock screen shows what's on.
        // The metadata only updates when playback starts, so a new record mid-song shows after the next play.
        c.setMediaItem(liveItem(url))
        c.prepare()
        c.play()
    }

    private fun liveItem(url: String): MediaItem {
        val now = _state.value.now
        val meta = MediaMetadata.Builder()
            .setTitle(now?.title?.takeIf { it.isNotBlank() } ?: "Vinyl Pi")
            .setArtist(now?.artist)
            .setArtworkUri(coverUri(now))
            .build()
        return MediaItem.Builder().setUri(url).setMediaMetadata(meta).build()
    }

    private fun coverUri(now: SpunRecord?): Uri? {
        val cover = now?.cover?.takeIf { it.isNotBlank() } ?: return null
        if (cover.startsWith("http")) return Uri.parse(cover)
        val base = _base.value ?: return null
        return Uri.parse(base + cover)
    }

    override fun onCleared() {
        events?.cancel()
        controller?.release()
        super.onCleared()
    }

    private companion object {
        const val RETRY_MS = 3_000L
    }
}

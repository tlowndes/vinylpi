package com.tlowndes.vinylpi.player

import android.os.Handler
import android.os.Looper
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

// Plays the Icecast stream in the background, with lock-screen controls.
// If the stream drops, it tries again every few seconds while the user wants playback.
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this).setHandleAudioBecomingNoisy(true).build()
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) = retry(player)
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) retry(player)
            }
        })
        session = MediaSession.Builder(this, player).build()
    }

    private fun retry(player: ExoPlayer) {
        if (!player.playWhenReady) return
        handler.postDelayed({
            player.prepare()
            player.play()
        }, RETRY_MS)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    private companion object {
        const val RETRY_MS = 3_000L
    }
}

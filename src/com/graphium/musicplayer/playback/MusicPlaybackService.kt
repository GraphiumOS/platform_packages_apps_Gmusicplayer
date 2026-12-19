package com.graphium.musicplayer.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.graphium.musicplayer.MainActivity
import com.graphium.musicplayer.MusicApplication
import com.graphium.musicplayer.widget.MusicWidgetProvider

class MusicPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as MusicApplication

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                app.audioEffectManager.attachToSession(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updateWidget(player)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                updateWidget(player)
            }
        })

        if (player.audioSessionId > 0) {
            app.audioEffectManager.attachToSession(player.audioSessionId)
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        exoPlayer = player
        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .build()

        activePlayerRef = player
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            // Paused and the app closed: drop the session itself. stopSelf() alone does nothing
            // while the app's own MediaController is still bound, and the player of the island and
            // of Quick Settings would stay, with no way to close it.
            releaseSession()
            stopSelf()
        }
    }

    private fun releaseSession() {
        val session = mediaSession ?: return
        mediaSession = null
        runCatching { removeSession(session) }
        session.player.release()
        session.release()
        exoPlayer = null
        activePlayerRef = null
    }

    override fun onDestroy() {
        releaseSession()
        super.onDestroy()
    }

    private fun updateWidget(player: Player) {
        val meta = player.currentMediaItem?.mediaMetadata
        MusicWidgetProvider.pushState(
            context = this,
            title = meta?.title?.toString(),
            artist = meta?.artist?.toString(),
            artUri = meta?.artworkUri?.toString(),
            isPlaying = player.isPlaying,
        )
    }

    companion object {
        @Volatile
        var activePlayerRef: ExoPlayer? = null
            private set
    }
}

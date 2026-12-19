package com.graphium.musicplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.RemoteViews
import com.graphium.musicplayer.MainActivity
import com.graphium.musicplayer.MusicApplication
import com.graphium.musicplayer.R
import com.graphium.musicplayer.playback.MusicPlaybackService

class MusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val state = (context.applicationContext as? MusicApplication)?.playerController?.playbackState?.value
        val views = buildRemoteViews(
            context = context,
            title = state?.currentSong?.title,
            artist = state?.currentSong?.artist,
            artUri = state?.currentSong?.albumArtUri,
            isPlaying = state?.isPlaying == true,
        )
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val app = context.applicationContext as? MusicApplication
        val controller = app?.playerController
        val livePlayer = MusicPlaybackService.activePlayerRef

        when (intent.action) {
            ACTION_PLAY_PAUSE -> {
                if (livePlayer != null) {
                    if (livePlayer.isPlaying) livePlayer.pause() else livePlayer.play()
                } else {
                    controller?.togglePlayPause()
                }
            }
            ACTION_NEXT -> {
                if (livePlayer != null && livePlayer.hasNextMediaItem()) {
                    livePlayer.seekToNextMediaItem()
                    livePlayer.play()
                } else {
                    controller?.skipNext()
                }
            }
            ACTION_PREVIOUS -> {
                if (livePlayer != null && livePlayer.hasPreviousMediaItem()) {
                    livePlayer.seekToPreviousMediaItem()
                    livePlayer.play()
                } else {
                    controller?.skipPrevious()
                }
            }
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.graphium.musicplayer.widget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.graphium.musicplayer.widget.ACTION_NEXT"
        const val ACTION_PREVIOUS = "com.graphium.musicplayer.widget.ACTION_PREVIOUS"

        fun pushState(
            context: Context,
            title: String?,
            artist: String?,
            artUri: String?,
            isPlaying: Boolean,
        ) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, MusicWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val views = buildRemoteViews(context, title, artist, artUri, isPlaying)
            for (id in ids) {
                manager.updateAppWidget(id, views)
            }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String?,
            artist: String?,
            artUri: String?,
            isPlaying: Boolean,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_music_player)
            views.setTextViewText(R.id.widget_title, title?.ifBlank { null } ?: context.getString(R.string.widget_no_track))
            views.setTextViewText(R.id.widget_artist, artist?.ifBlank { null } ?: context.getString(R.string.widget_tap_to_play))
            views.setImageViewResource(R.id.widget_play_pause, if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)

            val bitmap = artUri?.takeIf { it.isNotBlank() }?.let { uriStr ->
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    context.contentResolver.openInputStream(Uri.parse(uriStr))?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                }.getOrNull()
            }
            if (bitmap != null) {
                views.setImageViewBitmap(R.id.widget_art, bitmap)
            } else {
                views.setImageViewResource(R.id.widget_art, R.drawable.ic_music_note)
            }

            val openIntent = PendingIntent.getActivity(
                context,
                100,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)
            views.setOnClickPendingIntent(R.id.widget_play_pause, actionPendingIntent(context, ACTION_PLAY_PAUSE, 101))
            views.setOnClickPendingIntent(R.id.widget_next, actionPendingIntent(context, ACTION_NEXT, 102))
            views.setOnClickPendingIntent(R.id.widget_prev, actionPendingIntent(context, ACTION_PREVIOUS, 103))
            return views
        }

        private fun actionPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, MusicWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

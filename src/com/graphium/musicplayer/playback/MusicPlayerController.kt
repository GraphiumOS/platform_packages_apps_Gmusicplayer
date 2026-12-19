package com.graphium.musicplayer.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.graphium.musicplayer.data.Album
import com.graphium.musicplayer.data.AppSettings
import com.graphium.musicplayer.data.Artist
import com.graphium.musicplayer.data.AudioBookmark
import com.graphium.musicplayer.data.AudioQualityInfo
import com.graphium.musicplayer.data.EqualizerState
import com.graphium.musicplayer.data.Genre
import com.graphium.musicplayer.data.Lyrics
import com.graphium.musicplayer.data.LyricsManager
import com.graphium.musicplayer.data.MediaLibraryRepository
import com.graphium.musicplayer.data.MusicFolder
import com.graphium.musicplayer.data.PersistedQueueState
import com.graphium.musicplayer.data.PlaybackHistoryEntry
import com.graphium.musicplayer.data.Playlist
import com.graphium.musicplayer.data.Song
import com.graphium.musicplayer.data.SongMetadataOverride
import com.graphium.musicplayer.data.UserDataStore
import com.graphium.musicplayer.widget.MusicWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val queueSourceName: String = "All Songs",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val audioQuality: AudioQualityInfo = AudioQualityInfo(),
    val sleepTimerRemainingMs: Long? = null,
    val sleepAfterCurrentTrack: Boolean = false,
)

class MusicPlayerController(
    private val context: Context,
    val dataStore: UserDataStore,
    val repository: MediaLibraryRepository,
    val audioEffectManager: AudioEffectManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaController: MediaController? = null
    private var sleepTimerJob: Job? = null
    private var progressJob: Job? = null
    private var crossfadeJob: Job? = null

    private var lastTrackedSongId: Long? = null
    private var trackedPlayStartMs: Long = 0L

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _allFoldersRaw = MutableStateFlow<List<MusicFolder>>(emptyList())
    val allFoldersRaw: StateFlow<List<MusicFolder>> = _allFoldersRaw.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _currentLyrics = MutableStateFlow(Lyrics())
    val currentLyrics: StateFlow<Lyrics> = _currentLyrics.asStateFlow()

    private val _externalSongs = mutableMapOf<Long, Song>()

    val albums: StateFlow<List<Album>> = _songs.combine(dataStore.settings) { songList, _ ->
        songList.groupBy { it.albumId to it.album }.values.map { group ->
            val first = group.first()
            Album(
                id = first.albumId,
                title = first.album,
                artist = first.artist,
                artistId = first.artistId,
                year = group.maxOfOrNull { it.year } ?: 0,
                albumArtUri = first.albumArtUri,
                songCount = group.size,
                totalDurationMs = group.sumOf { it.durationMs },
            )
        }.sortedBy { it.title.lowercase() }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val artists: StateFlow<List<Artist>> = _songs.combine(dataStore.settings) { songList, _ ->
        songList.groupBy { it.artist }.values.map { group ->
            val first = group.first()
            Artist(
                id = first.artistId,
                name = first.artist,
                albumCount = group.map { it.album }.distinct().size,
                songCount = group.size,
                sampleArtUri = first.albumArtUri,
            )
        }.sortedBy { it.name.lowercase() }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val genres: StateFlow<List<Genre>> = _songs.combine(dataStore.settings) { songList, _ ->
        songList.groupBy { it.genre }.entries.map { (genreName, group) ->
            Genre(
                name = genreName,
                songCount = group.size,
                sampleArtUri = group.first().albumArtUri,
            )
        }.sortedByDescending { it.songCount }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val folders: StateFlow<List<MusicFolder>> = _songs.combine(dataStore.settings) { songList, _ ->
        songList.groupBy { it.folderPath }.entries.map { (path, group) ->
            MusicFolder(
                path = path,
                name = group.first().folderName,
                songCount = group.size,
                sampleArtUri = group.first().albumArtUri,
            )
        }.sortedBy { it.name.lowercase() }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val settings: StateFlow<AppSettings> = dataStore.settings
    val favoriteIds: StateFlow<Set<Long>> = dataStore.favoriteIds
    val playlists: StateFlow<List<Playlist>> = dataStore.playlists
    val history: StateFlow<List<PlaybackHistoryEntry>> = dataStore.history
    val bookmarks: StateFlow<List<AudioBookmark>> = dataStore.bookmarks
    val excludedFolders: StateFlow<Set<String>> = dataStore.excludedFolders
    val equalizerState: StateFlow<EqualizerState> = audioEffectManager.state
    val searchHistory: StateFlow<List<String>> = dataStore.searchHistory

    val dailyMixSongs: StateFlow<List<Song>> = combine(
        _songs,
        dataStore.favoriteIds,
        dataStore.history,
    ) { allSongs, favs, hist ->
        if (allSongs.isEmpty()) return@combine emptyList()
        val playCounts = hist.groupingBy { it.songId }.eachCount()
        val daySeed = (System.currentTimeMillis() / 86_400_000L).toInt()
        val scored = allSongs.sortedByDescending { song ->
            val favBonus = if (song.id in favs) 5 else 0
            val countBonus = (playCounts[song.id] ?: 0).coerceAtMost(8)
            val jitter = ((song.id.toInt() xor (daySeed * 2654435761L).toInt()) and 0x7)
            favBonus + countBonus + jitter
        }
        scored.take(24)
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val recentlyPlayedSongs: StateFlow<List<Song>> = combine(_songs, dataStore.history) { allSongs, hist ->
        if (allSongs.isEmpty() || hist.isEmpty()) return@combine emptyList()
        val byId = allSongs.associateBy { it.id }
        val seen = linkedSetOf<Long>()
        val list = mutableListOf<Song>()
        for (entry in hist) {
            if (seen.add(entry.songId)) {
                byId[entry.songId]?.let { list += it }
            }
            if (list.size >= 30) break
        }
        list
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val recentlyAddedSongs: StateFlow<List<Song>> = _songs.combine(dataStore.settings) { allSongs, _ ->
        allSongs.sortedByDescending { it.dateAddedSec }.take(20)
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        connectMediaController()
        startProgressLoop()
    }

    private var connecting = false

    /** Connects again after the service dropped its session (paused, app closed). */
    fun ensureConnected() {
        if (mediaController?.isConnected != true && !connecting) connectMediaController()
    }

    private fun connectMediaController() {
        connecting = true
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    if (mediaController === controller) mediaController = null
                }
            })
            .buildAsync()
        future.addListener(
            {
                connecting = false
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncStateFromPlayer(controller)
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val ctrl = mediaController ?: return
            if (isPlaying) {
                trackedPlayStartMs = System.currentTimeMillis()
                lastTrackedSongId = _playbackState.value.currentSong?.id
            } else {
                flushListeningTime()
            }
            syncStateFromPlayer(ctrl)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            flushListeningTime()
            val ctrl = mediaController ?: return
            if (_playbackState.value.sleepAfterCurrentTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                ctrl.pause()
                _playbackState.value = _playbackState.value.copy(sleepAfterCurrentTrack = false)
            }
            syncStateFromPlayer(ctrl)
            if (ctrl.isPlaying) {
                trackedPlayStartMs = System.currentTimeMillis()
                lastTrackedSongId = _playbackState.value.currentSong?.id
            }
            triggerCrossfadeIfNeeded(ctrl)
            persistCurrentQueue()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            mediaController?.let { syncStateFromPlayer(it) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            mediaController?.let { syncStateFromPlayer(it) }
            persistCurrentQueue()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            mediaController?.let { syncStateFromPlayer(it) }
            persistCurrentQueue()
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _playbackState.value = _playbackState.value.copy(
                playbackSpeed = playbackParameters.speed,
                playbackPitch = playbackParameters.pitch,
            )
        }
    }

    private fun triggerCrossfadeIfNeeded(controller: MediaController) {
        val fadeSec = settings.value.crossfadeDurationSec
        if (fadeSec <= 0 || !controller.isPlaying) return
        crossfadeJob?.cancel()
        crossfadeJob = scope.launch {
            val steps = 20
            val stepDelay = (fadeSec * 500L / steps).coerceAtLeast(15L)
            controller.volume = 0.08f
            for (i in 1..steps) {
                delay(stepDelay)
                controller.volume = (0.08f + 0.92f * (i.toFloat() / steps)).coerceIn(0f, 1f)
            }
            controller.volume = 1f
        }
    }

    private fun flushListeningTime() {
        val songId = lastTrackedSongId ?: return
        val start = trackedPlayStartMs
        if (start <= 0L) return
        val elapsed = System.currentTimeMillis() - start
        trackedPlayStartMs = 0L
        if (elapsed >= 5_000L && songId > 0L) {
            dataStore.recordPlayback(songId, elapsed)
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var persistTick = 0
            while (isActive) {
                val ctrl = mediaController
                if (ctrl != null) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { it > 0L }
                        ?: _playbackState.value.currentSong?.durationMs
                        ?: 0L
                    if (pos != _playbackState.value.positionMs || dur != _playbackState.value.durationMs) {
                        _playbackState.value = _playbackState.value.copy(
                            positionMs = pos,
                            durationMs = dur,
                            isPlaying = ctrl.isPlaying,
                        )
                    }
                    persistTick++
                    if (ctrl.isPlaying && persistTick % 12 == 0) {
                        persistCurrentQueue()
                    }
                }
                delay(250L)
            }
        }
    }

    private fun syncStateFromPlayer(controller: Player) {
        val byId = _songs.value.associateBy { it.id } + _externalSongs
        val queueSongs = mutableListOf<Song>()
        for (i in 0 until controller.mediaItemCount) {
            val item = controller.getMediaItemAt(i)
            val id = item.mediaId.toLongOrNull()
            val resolved = id?.let { byId[it] } ?: mediaItemToFallbackSong(item)
            queueSongs += resolved
        }
        val idx = controller.currentMediaItemIndex.takeIf { it in queueSongs.indices } ?: -1
        val current = if (idx >= 0) queueSongs[idx] else null
        val previousSongId = _playbackState.value.currentSong?.id

        _playbackState.value = _playbackState.value.copy(
            currentSong = current,
            queue = queueSongs,
            currentIndex = idx,
            isPlaying = controller.isPlaying,
            positionMs = controller.currentPosition.coerceAtLeast(0L),
            durationMs = controller.duration.takeIf { it > 0L } ?: current?.durationMs ?: 0L,
            shuffleEnabled = controller.shuffleModeEnabled,
            repeatMode = controller.repeatMode,
        )

        MusicWidgetProvider.pushState(
            context = context,
            title = current?.title,
            artist = current?.artist,
            artUri = current?.albumArtUri,
            isPlaying = controller.isPlaying,
        )

        if (current != null && current.id != previousSongId) {
            loadQualityAndLyricsFor(current)
        } else if (current == null) {
            _currentLyrics.value = Lyrics()
        }
    }

    private fun loadQualityAndLyricsFor(song: Song) {
        scope.launch {
            val quality = repository.extractAudioQuality(song)
            if (_playbackState.value.currentSong?.id == song.id) {
                _playbackState.value = _playbackState.value.copy(audioQuality = quality)
            }
        }
        scope.launch {
            val customRaw = dataStore.customLyrics.value[song.id]
            val offset = dataStore.lyricsOffsets.value[song.id] ?: 0L
            val lyrics = LyricsManager.loadLyricsForSong(context, song, customRaw, offset)
            if (_playbackState.value.currentSong?.id == song.id) {
                _currentLyrics.value = lyrics
            }
        }
    }

    fun refreshLibrary() {
        scope.launch {
            _isScanning.value = true
            val currentSettings = dataStore.settings.value
            val scanned = repository.scanAllSongs(
                minDurationSec = currentSettings.minTrackDurationSec,
                excludedFolders = dataStore.excludedFolders.value,
                metadataOverrides = dataStore.metadataOverrides.value,
            )
            _songs.value = scanned
            _allFoldersRaw.value = repository.scanAllFoldersRaw()
            _isScanning.value = false

            // Restore saved queue if nothing is currently loaded
            if (currentSettings.rememberQueue && _playbackState.value.queue.isEmpty() && scanned.isNotEmpty()) {
                restoreSavedQueueIfPossible(scanned)
            } else {
                mediaController?.let { syncStateFromPlayer(it) }
            }
        }
    }

    private fun restoreSavedQueueIfPossible(allSongs: List<Song>) {
        val saved = dataStore.loadQueueState() ?: return
        if (saved.songIds.isEmpty()) return
        val byId = allSongs.associateBy { it.id }
        val restoredSongs = saved.songIds.mapNotNull { byId[it] }
        if (restoredSongs.isEmpty()) return
        val startIndex = saved.currentIndex.coerceIn(0, restoredSongs.lastIndex)

        val ctrl = mediaController ?: return
        if (ctrl.mediaItemCount > 0) return

        val items = restoredSongs.map { songToMediaItem(it) }
        ctrl.setMediaItems(items, startIndex, saved.positionMs.coerceAtLeast(0L))
        ctrl.shuffleModeEnabled = saved.shuffleEnabled
        ctrl.repeatMode = saved.repeatMode
        ctrl.prepare()
        _playbackState.value = _playbackState.value.copy(queueSourceName = saved.queueSourceName)
        syncStateFromPlayer(ctrl)
    }

    private fun persistCurrentQueue() {
        if (!dataStore.settings.value.rememberQueue) return
        val st = _playbackState.value
        val validIds = st.queue.map { it.id }.filter { it > 0L }
        if (validIds.isEmpty()) return
        dataStore.saveQueueState(
            PersistedQueueState(
                songIds = validIds,
                currentIndex = st.currentIndex.coerceAtLeast(0),
                positionMs = st.positionMs,
                queueSourceName = st.queueSourceName,
                shuffleEnabled = st.shuffleEnabled,
                repeatMode = st.repeatMode,
            )
        )
    }

    fun playSongs(
        songs: List<Song>,
        startIndex: Int = 0,
        sourceName: String = "Queue",
        shuffle: Boolean = false,
        startPositionMs: Long = 0L,
    ) {
        if (songs.isEmpty()) return
        val ctrl = mediaController ?: return
        val targetList = if (shuffle) songs.shuffled() else songs
        val idx = startIndex.coerceIn(0, targetList.lastIndex)
        val items = targetList.map { songToMediaItem(it) }

        _playbackState.value = _playbackState.value.copy(queueSourceName = sourceName)
        ctrl.shuffleModeEnabled = shuffle
        ctrl.setMediaItems(items, idx, startPositionMs.coerceAtLeast(0L))
        ctrl.prepare()
        ctrl.play()
        syncStateFromPlayer(ctrl)
        persistCurrentQueue()
    }

    fun playSongFromList(song: Song, list: List<Song>, sourceName: String) {
        val index = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playSongs(list, startIndex = index, sourceName = sourceName, shuffle = false)
    }

    fun playExternalUri(uri: Uri) {
        scope.launch {
            val resolved = repository.resolveExternalAudioUri(uri) ?: return@launch
            _externalSongs[resolved.id] = resolved
            playSongs(listOf(resolved), startIndex = 0, sourceName = "External File")
        }
    }

    fun togglePlayPause() {
        val ctrl = mediaController ?: return
        if (ctrl.mediaItemCount == 0 && _songs.value.isNotEmpty()) {
            playSongs(_songs.value, startIndex = 0, sourceName = "All Songs")
            return
        }
        if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
    }

    fun skipNext() {
        val ctrl = mediaController ?: return
        if (ctrl.hasNextMediaItem()) {
            ctrl.seekToNextMediaItem()
        } else if (ctrl.mediaItemCount > 0) {
            ctrl.seekTo(0, 0L)
        }
        ctrl.play()
    }

    fun skipPrevious() {
        val ctrl = mediaController ?: return
        if (ctrl.currentPosition > 3500L) {
            ctrl.seekTo(0L)
        } else if (ctrl.hasPreviousMediaItem()) {
            ctrl.seekToPreviousMediaItem()
        } else {
            ctrl.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val ctrl = mediaController ?: return
        val safePos = positionMs.coerceAtLeast(0L)
        ctrl.seekTo(safePos)
        _playbackState.value = _playbackState.value.copy(positionMs = safePos)
    }

    fun toggleShuffle() {
        val ctrl = mediaController ?: return
        ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val ctrl = mediaController ?: return
        ctrl.repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun playNext(song: Song) {
        val ctrl = mediaController ?: return
        if (ctrl.mediaItemCount == 0) {
            playSongs(listOf(song), 0, "Queue")
            return
        }
        val insertIndex = (ctrl.currentMediaItemIndex + 1).coerceIn(0, ctrl.mediaItemCount)
        ctrl.addMediaItem(insertIndex, songToMediaItem(song))
        syncStateFromPlayer(ctrl)
        persistCurrentQueue()
    }

    fun addToQueue(song: Song) {
        addSongsToQueue(listOf(song))
    }

    fun addSongsToQueue(songsToAdd: List<Song>) {
        if (songsToAdd.isEmpty()) return
        val ctrl = mediaController ?: return
        if (ctrl.mediaItemCount == 0) {
            playSongs(songsToAdd, 0, "Queue")
            return
        }
        ctrl.addMediaItems(songsToAdd.map { songToMediaItem(it) })
        syncStateFromPlayer(ctrl)
        persistCurrentQueue()
    }

    fun jumpToQueueIndex(index: Int) {
        val ctrl = mediaController ?: return
        if (index in 0 until ctrl.mediaItemCount) {
            ctrl.seekTo(index, 0L)
            ctrl.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val ctrl = mediaController ?: return
        if (index in 0 until ctrl.mediaItemCount) {
            ctrl.removeMediaItem(index)
            syncStateFromPlayer(ctrl)
            persistCurrentQueue()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val ctrl = mediaController ?: return
        if (fromIndex in 0 until ctrl.mediaItemCount && toIndex in 0 until ctrl.mediaItemCount && fromIndex != toIndex) {
            ctrl.moveMediaItem(fromIndex, toIndex)
            syncStateFromPlayer(ctrl)
            persistCurrentQueue()
        }
    }

    fun clearUpcomingQueue() {
        val ctrl = mediaController ?: return
        val currentIdx = ctrl.currentMediaItemIndex
        if (currentIdx >= 0 && currentIdx + 1 < ctrl.mediaItemCount) {
            ctrl.removeMediaItems(currentIdx + 1, ctrl.mediaItemCount)
            syncStateFromPlayer(ctrl)
            persistCurrentQueue()
        }
    }

    fun setPlaybackSpeedAndPitch(speed: Float, pitch: Float) {
        val ctrl = mediaController ?: return
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        val safePitch = pitch.coerceIn(0.5f, 2.0f)
        ctrl.playbackParameters = PlaybackParameters(safeSpeed, safePitch)
        _playbackState.value = _playbackState.value.copy(
            playbackSpeed = safeSpeed,
            playbackPitch = safePitch,
        )
    }

    fun startSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        val totalMs = minutes * 60_000L
        if (totalMs <= 0L) {
            cancelSleepTimer()
            return
        }
        _playbackState.value = _playbackState.value.copy(
            sleepTimerRemainingMs = totalMs,
            sleepAfterCurrentTrack = false,
        )
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (remaining > 0L) {
                delay(1_000L)
                remaining = (remaining - 1_000L).coerceAtLeast(0L)
                _playbackState.value = _playbackState.value.copy(sleepTimerRemainingMs = remaining)
                // Gentle fade out in final 5 seconds
                if (remaining in 1L..5_000L) {
                    mediaController?.volume = (remaining / 5_000f).coerceIn(0.05f, 1f)
                }
            }
            mediaController?.pause()
            mediaController?.volume = 1f
            _playbackState.value = _playbackState.value.copy(sleepTimerRemainingMs = null)
        }
    }

    fun setSleepAfterCurrentTrack() {
        sleepTimerJob?.cancel()
        _playbackState.value = _playbackState.value.copy(
            sleepTimerRemainingMs = null,
            sleepAfterCurrentTrack = true,
        )
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        mediaController?.volume = 1f
        _playbackState.value = _playbackState.value.copy(
            sleepTimerRemainingMs = null,
            sleepAfterCurrentTrack = false,
        )
    }

    fun toggleFavorite(songId: Long) = dataStore.toggleFavorite(songId)

    fun saveBookmarkForCurrent(note: String = "") {
        val st = _playbackState.value
        val song = st.currentSong ?: return
        dataStore.addBookmark(song, st.positionMs, note)
    }

    fun playBookmark(bookmark: AudioBookmark) {
        val target = _songs.value.firstOrNull { it.id == bookmark.songId } ?: return
        playSongs(
            songs = _songs.value,
            startIndex = _songs.value.indexOfFirst { it.id == target.id }.coerceAtLeast(0),
            sourceName = "Bookmark",
            startPositionMs = bookmark.positionMs,
        )
    }

    fun deleteBookmark(bookmarkId: String) = dataStore.deleteBookmark(bookmarkId)

    fun saveSongMetadataOverride(override: SongMetadataOverride) {
        dataStore.saveMetadataOverride(override)
        refreshLibrary()
    }

    fun saveCustomLyricsForCurrent(rawLyrics: String) {
        val current = _playbackState.value.currentSong ?: return
        dataStore.saveCustomLyrics(current.id, rawLyrics)
        loadQualityAndLyricsFor(current)
    }

    fun adjustLyricsOffsetForCurrent(deltaMs: Long) {
        val current = _playbackState.value.currentSong ?: return
        val nextOffset = (_currentLyrics.value.offsetMs + deltaMs).coerceIn(-15_000L, 15_000L)
        dataStore.saveLyricsOffset(current.id, nextOffset)
        _currentLyrics.value = _currentLyrics.value.copy(offsetMs = nextOffset)
    }

    fun resetLyricsOffsetForCurrent() {
        val current = _playbackState.value.currentSong ?: return
        dataStore.saveLyricsOffset(current.id, 0L)
        _currentLyrics.value = _currentLyrics.value.copy(offsetMs = 0L)
    }

    fun importLyricsFromUriForCurrent(uri: Uri, onResult: (Boolean) -> Unit) {
        val current = _playbackState.value.currentSong ?: return onResult(false)
        scope.launch {
            val raw = LyricsManager.importFromUri(context, uri)
            if (!raw.isNullOrBlank()) {
                dataStore.saveCustomLyrics(current.id, raw)
                loadQualityAndLyricsFor(current)
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun toggleExcludedFolder(folderPath: String) {
        dataStore.toggleExcludedFolder(folderPath)
        refreshLibrary()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val prevMinDur = dataStore.settings.value.minTrackDurationSec
        dataStore.updateSettings(transform)
        if (dataStore.settings.value.minTrackDurationSec != prevMinDur) {
            refreshLibrary()
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        dataStore.updateEqualizerState(audioEffectManager.setEnabled(enabled))
    }

    fun selectEqualizerPreset(preset: EqualizerPreset) {
        dataStore.updateEqualizerState(audioEffectManager.selectPreset(preset))
    }

    fun setEqualizerBandLevel(index: Int, levelMb: Int) {
        dataStore.updateEqualizerState(audioEffectManager.setBandLevel(index, levelMb))
    }

    fun setBassBoost(strength: Int) {
        dataStore.updateEqualizerState(audioEffectManager.setBassBoost(strength))
    }

    fun setVirtualizer(strength: Int) {
        dataStore.updateEqualizerState(audioEffectManager.setVirtualizer(strength))
    }

    fun setLoudnessGain(gainMb: Int) {
        dataStore.updateEqualizerState(audioEffectManager.setLoudnessGain(gainMb))
    }

    fun exportBackupToUri(uri: Uri, onComplete: (Boolean) -> Unit) {
        scope.launch {
            val ok = runCatching {
                val jsonText = dataStore.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                }
                true
            }.getOrDefault(false)
            onComplete(ok)
        }
    }

    fun importBackupFromUri(uri: Uri, onComplete: (Boolean) -> Unit) {
        scope.launch {
            val ok = runCatching {
                val text = context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: return@runCatching false
                val restored = dataStore.importBackupJson(text)
                if (restored) {
                    audioEffectManager.updateState(dataStore.equalizerState.value)
                    refreshLibrary()
                }
                restored
            }.getOrDefault(false)
            onComplete(ok)
        }
    }

    fun exportPlaylistToUri(playlist: Playlist, uri: Uri, onComplete: (Boolean) -> Unit) {
        scope.launch {
            val ok = runCatching {
                val m3u = repository.exportPlaylistToM3u(playlist, _songs.value.associateBy { it.id })
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(m3u.toByteArray(Charsets.UTF_8))
                }
                true
            }.getOrDefault(false)
            onComplete(ok)
        }
    }

    fun importPlaylistFromUri(uri: Uri, onComplete: (Int) -> Unit) {
        scope.launch {
            val count = runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: return@runCatching 0
                val (name, ids) = repository.parseM3uToSongIds(raw, _songs.value)
                if (ids.isNotEmpty()) {
                    dataStore.createPlaylist(name = name, initialSongIds = ids)
                }
                ids.size
            }.getOrDefault(0)
            onComplete(count)
        }
    }

    private fun songToMediaItem(song: Song): MediaItem {
        val extras = Bundle().apply {
            putString("filePath", song.filePath)
            putString("albumArtUri", song.albumArtUri)
            putLong("durationMs", song.durationMs)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setGenre(song.genre)
            .setArtworkUri(runCatching { Uri.parse(song.albumArtUri) }.getOrNull())
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.contentUri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun mediaItemToFallbackSong(item: MediaItem): Song {
        val meta = item.mediaMetadata
        val extras = meta.extras
        return Song(
            id = item.mediaId.toLongOrNull() ?: -1L,
            title = meta.title?.toString().orEmpty().ifBlank { "Unknown Track" },
            artist = meta.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
            artistId = -1L,
            album = meta.albumTitle?.toString().orEmpty().ifBlank { "Unknown Album" },
            albumId = -1L,
            durationMs = extras?.getLong("durationMs") ?: 0L,
            trackNumber = 0,
            year = 0,
            dateAddedSec = 0L,
            sizeBytes = 0L,
            mimeType = "audio/*",
            contentUri = item.localConfiguration?.uri?.toString().orEmpty(),
            albumArtUri = extras?.getString("albumArtUri") ?: meta.artworkUri?.toString().orEmpty(),
            filePath = extras?.getString("filePath").orEmpty(),
            folderPath = "/Music",
            folderName = "Music",
        )
    }
}

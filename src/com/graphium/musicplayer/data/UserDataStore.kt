package com.graphium.musicplayer.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class UserDataStore(context: Context) {

    private val appContext = context.applicationContext
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val stateFile = File(appContext.filesDir, "graphium_music_state.json")
    private val queueFile = File(appContext.filesDir, "graphium_music_queue.json")
    private val searchHistoryFile = File(appContext.filesDir, "graphium_music_searches.json")

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _favoriteIds = MutableStateFlow<Set<Long>>(emptySet())
    val favoriteIds: StateFlow<Set<Long>> = _favoriteIds.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _history = MutableStateFlow<List<PlaybackHistoryEntry>>(emptyList())
    val history: StateFlow<List<PlaybackHistoryEntry>> = _history.asStateFlow()

    private val _bookmarks = MutableStateFlow<List<AudioBookmark>>(emptyList())
    val bookmarks: StateFlow<List<AudioBookmark>> = _bookmarks.asStateFlow()

    private val _excludedFolders = MutableStateFlow<Set<String>>(emptySet())
    val excludedFolders: StateFlow<Set<String>> = _excludedFolders.asStateFlow()

    private val _metadataOverrides = MutableStateFlow<Map<Long, SongMetadataOverride>>(emptyMap())
    val metadataOverrides: StateFlow<Map<Long, SongMetadataOverride>> = _metadataOverrides.asStateFlow()

    private val _customLyrics = MutableStateFlow<Map<Long, String>>(emptyMap())
    val customLyrics: StateFlow<Map<Long, String>> = _customLyrics.asStateFlow()

    private val _lyricsOffsets = MutableStateFlow<Map<Long, Long>>(emptyMap())
    val lyricsOffsets: StateFlow<Map<Long, Long>> = _lyricsOffsets.asStateFlow()

    private val _equalizerState = MutableStateFlow(EqualizerState())
    val equalizerState: StateFlow<EqualizerState> = _equalizerState.asStateFlow()

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    init {
        loadFromDiskSync()
    }

    private fun loadFromDiskSync() {
        runCatching {
            if (stateFile.isFile) {
                val payload = json.decodeFromString<BackupPayload>(stateFile.readText())
                applyPayload(payload, persist = false)
            }
        }
        runCatching {
            if (searchHistoryFile.isFile) {
                _searchHistory.value = json.decodeFromString(searchHistoryFile.readText())
            }
        }
    }

    private fun applyPayload(payload: BackupPayload, persist: Boolean) {
        _settings.value = payload.settings
        _favoriteIds.value = payload.favoriteIds.toSet()
        _playlists.value = payload.playlists
        _history.value = payload.history
        _bookmarks.value = payload.bookmarks
        _excludedFolders.value = payload.excludedFolders.toSet()
        _metadataOverrides.value = payload.metadataOverrides.associateBy { it.songId }
        _customLyrics.value = payload.customLyrics
        _lyricsOffsets.value = payload.lyricsOffsets
        _equalizerState.value = payload.equalizer
        if (persist) saveStateToDisk()
    }

    private fun buildPayload(): BackupPayload = BackupPayload(
        settings = _settings.value,
        favoriteIds = _favoriteIds.value.toList(),
        playlists = _playlists.value,
        history = _history.value,
        bookmarks = _bookmarks.value,
        excludedFolders = _excludedFolders.value.toList(),
        metadataOverrides = _metadataOverrides.value.values.toList(),
        customLyrics = _customLyrics.value,
        lyricsOffsets = _lyricsOffsets.value,
        equalizer = _equalizerState.value,
    )

    private fun saveStateToDisk() {
        val text = json.encodeToString(buildPayload())
        val tmp = File(appContext.filesDir, "graphium_music_state.json.tmp")
        runCatching {
            tmp.writeText(text)
            tmp.renameTo(stateFile)
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        _settings.value = transform(_settings.value)
        saveStateToDisk()
    }

    fun toggleFavorite(songId: Long) {
        val current = _favoriteIds.value
        _favoriteIds.value = if (songId in current) current - songId else current + songId
        saveStateToDisk()
    }

    fun createPlaylist(name: String, description: String = "", initialSongIds: List<Long> = emptyList()): Playlist {
        val playlist = Playlist(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "Untitled Playlist" },
            description = description.trim(),
            songIds = initialSongIds.distinct(),
        )
        _playlists.value = listOf(playlist) + _playlists.value
        saveStateToDisk()
        return playlist
    }

    fun renamePlaylist(playlistId: String, newName: String, newDescription: String = "") {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        _playlists.value = _playlists.value.map {
            if (it.id == playlistId) {
                it.copy(name = trimmed, description = newDescription.trim(), updatedAtMs = System.currentTimeMillis())
            } else it
        }
        saveStateToDisk()
    }

    fun deletePlaylist(playlistId: String) {
        _playlists.value = _playlists.value.filterNot { it.id == playlistId }
        saveStateToDisk()
    }

    fun addSongsToPlaylist(playlistId: String, songIds: List<Long>) {
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id == playlistId) {
                pl.copy(
                    songIds = (pl.songIds + songIds).distinct(),
                    updatedAtMs = System.currentTimeMillis(),
                )
            } else pl
        }
        saveStateToDisk()
    }

    fun removeSongFromPlaylist(playlistId: String, songId: Long) {
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id == playlistId) {
                pl.copy(
                    songIds = pl.songIds.filterNot { it == songId },
                    updatedAtMs = System.currentTimeMillis(),
                )
            } else pl
        }
        saveStateToDisk()
    }

    fun moveSongInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        _playlists.value = _playlists.value.map { pl ->
            if (pl.id == playlistId && fromIndex in pl.songIds.indices && toIndex in pl.songIds.indices) {
                val mutable = pl.songIds.toMutableList()
                val item = mutable.removeAt(fromIndex)
                mutable.add(toIndex, item)
                pl.copy(songIds = mutable, updatedAtMs = System.currentTimeMillis())
            } else pl
        }
        saveStateToDisk()
    }

    fun recordPlayback(songId: Long, listenedMs: Long) {
        val entry = PlaybackHistoryEntry(
            songId = songId,
            playedAtMs = System.currentTimeMillis(),
            listenedMs = listenedMs.coerceAtLeast(1_000L),
        )
        _history.value = (listOf(entry) + _history.value).take(2000)
        saveStateToDisk()
    }

    fun clearHistory() {
        _history.value = emptyList()
        saveStateToDisk()
    }

    fun addBookmark(song: Song, positionMs: Long, note: String = "") {
        val bookmark = AudioBookmark(
            id = UUID.randomUUID().toString(),
            songId = song.id,
            songTitle = song.title,
            artist = song.artist,
            positionMs = positionMs.coerceAtLeast(0L),
            note = note.trim(),
        )
        _bookmarks.value = listOf(bookmark) + _bookmarks.value
        saveStateToDisk()
    }

    fun deleteBookmark(bookmarkId: String) {
        _bookmarks.value = _bookmarks.value.filterNot { it.id == bookmarkId }
        saveStateToDisk()
    }

    fun toggleExcludedFolder(folderPath: String) {
        val current = _excludedFolders.value
        _excludedFolders.value = if (folderPath in current) current - folderPath else current + folderPath
        saveStateToDisk()
    }

    fun saveMetadataOverride(override: SongMetadataOverride) {
        _metadataOverrides.value = _metadataOverrides.value + (override.songId to override)
        saveStateToDisk()
    }

    fun clearMetadataOverride(songId: Long) {
        _metadataOverrides.value = _metadataOverrides.value - songId
        saveStateToDisk()
    }

    fun saveCustomLyrics(songId: Long, rawLyrics: String) {
        val trimmed = rawLyrics.trim()
        _customLyrics.value = if (trimmed.isEmpty()) {
            _customLyrics.value - songId
        } else {
            _customLyrics.value + (songId to trimmed)
        }
        saveStateToDisk()
    }

    fun saveLyricsOffset(songId: Long, offsetMs: Long) {
        _lyricsOffsets.value = _lyricsOffsets.value + (songId to offsetMs)
        saveStateToDisk()
    }

    fun updateEqualizerState(state: EqualizerState) {
        _equalizerState.value = state
        saveStateToDisk()
    }

    fun addSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        val updated = (listOf(trimmed) + _searchHistory.value.filterNot { it.equals(trimmed, ignoreCase = true) }).take(15)
        _searchHistory.value = updated
        runCatching { searchHistoryFile.writeText(json.encodeToString(updated)) }
    }

    fun removeSearchQuery(query: String) {
        val updated = _searchHistory.value.filterNot { it == query }
        _searchHistory.value = updated
        runCatching { searchHistoryFile.writeText(json.encodeToString(updated)) }
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        runCatching { searchHistoryFile.writeText("[]") }
    }

    fun saveQueueState(state: PersistedQueueState) {
        runCatching {
            queueFile.writeText(json.encodeToString(state))
        }
    }

    fun loadQueueState(): PersistedQueueState? = runCatching {
        if (queueFile.isFile) json.decodeFromString<PersistedQueueState>(queueFile.readText()) else null
    }.getOrNull()

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        json.encodeToString(buildPayload())
    }

    suspend fun importBackupJson(rawJson: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.decodeFromString<BackupPayload>(rawJson)
            applyPayload(payload, persist = true)
            true
        }.getOrDefault(false)
    }
}

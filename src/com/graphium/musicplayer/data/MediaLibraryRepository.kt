package com.graphium.musicplayer.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaLibraryRepository(private val context: Context) {

    private val albumArtBaseUri: Uri = Uri.parse("content://media/external/audio/albumart")

    suspend fun scanAllSongs(
        minDurationSec: Int,
        excludedFolders: Set<String>,
        metadataOverrides: Map<Long, SongMetadataOverride>,
    ): List<Song> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Song>()
        val minDurationMs = minDurationSec.coerceAtLeast(0) * 1000L

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ARTIST_ID,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.GENRE,
            MediaStore.Audio.Media.BITRATE,
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(minDurationMs.coerceAtLeast(1000L).toString())
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val artistIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val genreCol = cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                val bitrateCol = cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val duration = cursor.getLong(durationCol)
                    if (duration < minDurationMs) continue

                    val filePath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val folderPath = if (filePath.isNotBlank()) {
                        File(filePath).parent ?: "/Storage"
                    } else {
                        "/Music"
                    }
                    if (folderPath in excludedFolders) continue

                    val folderName = File(folderPath).name.ifBlank { "Internal Storage" }
                    val rawTitle = cursor.getString(titleCol).orEmpty().ifBlank {
                        File(filePath).nameWithoutExtension.ifBlank { "Unknown Track" }
                    }
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                        .takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                    val rawAlbum = cursor.getString(albumCol).orEmpty()
                        .takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Album"
                    val rawGenre = if (genreCol >= 0) {
                        cursor.getString(genreCol).orEmpty().takeIf { it.isNotBlank() && it != "<unknown>" }
                            ?: "Other"
                    } else {
                        "Other"
                    }
                    val rawYear = cursor.getInt(yearCol)
                    val bitrateBps = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0
                    val bitrateKbps = if (bitrateBps > 0) bitrateBps / 1000 else 0

                    val albumId = cursor.getLong(albumIdCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    ).toString()
                    val albumArtUri = ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()

                    val override = metadataOverrides[id]
                    result += Song(
                        id = id,
                        title = override?.title?.takeIf { it.isNotBlank() } ?: rawTitle,
                        artist = override?.artist?.takeIf { it.isNotBlank() } ?: rawArtist,
                        artistId = cursor.getLong(artistIdCol),
                        album = override?.album?.takeIf { it.isNotBlank() } ?: rawAlbum,
                        albumId = albumId,
                        durationMs = duration,
                        trackNumber = cursor.getInt(trackCol),
                        year = override?.year ?: rawYear,
                        dateAddedSec = cursor.getLong(dateAddedCol),
                        sizeBytes = cursor.getLong(sizeCol),
                        mimeType = cursor.getString(mimeCol).orEmpty(),
                        contentUri = contentUri,
                        albumArtUri = albumArtUri,
                        filePath = filePath,
                        folderPath = folderPath,
                        folderName = folderName,
                        genre = override?.genre?.takeIf { it.isNotBlank() } ?: rawGenre,
                        bitrateKbps = bitrateKbps,
                    )
                }
            }
        }
        result
    }

    suspend fun scanAllFoldersRaw(): List<MusicFolder> = withContext(Dispatchers.IO) {
        val counts = linkedMapOf<String, Int>()
        val artByFolder = mutableMapOf<String, String>()
        val projection = arrayOf(
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Audio.Media.DURATION} >= 1000",
                null,
                null,
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                while (cursor.moveToNext()) {
                    val path = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                    val folder = if (path.isNotBlank()) File(path).parent ?: "/Storage" else "/Music"
                    counts[folder] = (counts[folder] ?: 0) + 1
                    if (folder !in artByFolder && albumIdCol >= 0) {
                        val albumId = cursor.getLong(albumIdCol)
                        artByFolder[folder] = ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                    }
                }
            }
        }
        counts.entries.map { (path, count) ->
            MusicFolder(
                path = path,
                name = File(path).name.ifBlank { path },
                songCount = count,
                sampleArtUri = artByFolder[path].orEmpty(),
            )
        }.sortedBy { it.name.lowercase() }
    }

    suspend fun extractAudioQuality(song: Song): AudioQualityInfo = withContext(Dispatchers.IO) {
        var sampleRate = song.sampleRateHz
        var bitrateKbps = song.bitrateKbps
        var channels = 2

        val uri = runCatching { Uri.parse(song.contentUri) }.getOrNull()
        if (uri != null) {
            val extractor = MediaExtractor()
            runCatching {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (bitrateKbps <= 0 && format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                            bitrateKbps = format.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
                        }
                        break
                    }
                }
            }
            runCatching { extractor.release() }
        }

        if (bitrateKbps <= 0 && song.durationMs > 0 && song.sizeBytes > 0) {
            bitrateKbps = ((song.sizeBytes * 8L) / song.durationMs).toInt()
        }

        AudioQualityInfo(
            sampleRateHz = sampleRate,
            bitrateKbps = bitrateKbps,
            format = song.formatLabel,
            channelCount = channels,
        )
    }

    suspend fun resolveExternalAudioUri(uri: Uri): Song? = withContext(Dispatchers.IO) {
        runCatching {
            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "External Audio"
            var sizeBytes = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

            var title = displayName.substringBeforeLast('.')
            var artist = "Unknown Artist"
            var album = "External File"
            var durationMs = 0L
            var bitrateKbps = 0
            var genre = "Other"

            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() }?.let { album = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.let { durationMs = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toIntOrNull()?.let { bitrateKbps = it / 1000 }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                    ?.takeIf { it.isNotBlank() }?.let { genre = it }
            }
            runCatching { retriever.release() }

            val syntheticId = -(uri.toString().hashCode().toLong() and 0x7FFFFFFFL).coerceAtLeast(1L)
            Song(
                id = syntheticId,
                title = title,
                artist = artist,
                artistId = -1L,
                album = album,
                albumId = -1L,
                durationMs = durationMs,
                trackNumber = 0,
                year = 0,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                sizeBytes = sizeBytes,
                mimeType = context.contentResolver.getType(uri) ?: "audio/*",
                contentUri = uri.toString(),
                albumArtUri = uri.toString(),
                filePath = displayName,
                folderPath = "/External",
                folderName = "External",
                genre = genre,
                bitrateKbps = bitrateKbps,
            )
        }.getOrNull()
    }

    fun exportPlaylistToM3u(playlist: Playlist, songsById: Map<Long, Song>): String {
        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        sb.appendLine("#PLAYLIST:${playlist.name}")
        for (id in playlist.songIds) {
            val song = songsById[id] ?: continue
            val sec = (song.durationMs / 1000L).coerceAtLeast(0L)
            sb.appendLine("#EXTINF:$sec,${song.artist} - ${song.title}")
            sb.appendLine(song.filePath.ifBlank { song.contentUri })
        }
        return sb.toString()
    }

    fun parseM3uToSongIds(rawM3u: String, allSongs: List<Song>): Pair<String, List<Long>> {
        val byPath = allSongs.associateBy { it.filePath.lowercase() }
        val byFileName = allSongs.associateBy { File(it.filePath).name.lowercase() }
        val byTitle = allSongs.associateBy { it.title.lowercase() }

        var playlistName = "Imported Playlist"
        val matchedIds = mutableListOf<Long>()
        var pendingExtInfTitle: String? = null

        for (rawLine in rawM3u.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
                    playlistName = line.substringAfter(':').trim().ifBlank { playlistName }
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    pendingExtInfTitle = line.substringAfter(',', "").substringAfter(" - ", "").trim()
                }
                line.startsWith("#") -> Unit
                else -> {
                    val lower = line.lowercase()
                    val fileName = line.substringAfterLast('/').substringAfterLast('\\').lowercase()
                    val match = byPath[lower]
                        ?: byFileName[fileName]
                        ?: pendingExtInfTitle?.lowercase()?.let { byTitle[it] }
                    if (match != null) {
                        matchedIds += match.id
                    }
                    pendingExtInfTitle = null
                }
            }
        }
        return playlistName to matchedIds.distinct()
    }
}

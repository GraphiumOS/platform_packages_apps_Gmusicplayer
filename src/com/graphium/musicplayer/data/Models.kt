package com.graphium.musicplayer.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val artistId: Long,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val trackNumber: Int,
    val year: Int,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val contentUri: String,
    val albumArtUri: String,
    val filePath: String,
    val folderPath: String,
    val folderName: String,
    val genre: String = "Unknown Genre",
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
) {
    val formatLabel: String
        get() {
            val ext = filePath.substringAfterLast('.', "").uppercase()
            return when {
                ext in setOf("FLAC", "MP3", "OGG", "OPUS", "WAV", "M4A", "AAC", "ALAC", "WMA", "APE", "DSF") -> ext
                mimeType.contains("flac", ignoreCase = true) -> "FLAC"
                mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
                mimeType.contains("opus", ignoreCase = true) -> "OPUS"
                mimeType.contains("ogg", ignoreCase = true) -> "OGG"
                mimeType.contains("wav", ignoreCase = true) -> "WAV"
                mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("aac", ignoreCase = true) -> "AAC"
                else -> "AUDIO"
            }
        }
}

@Immutable
data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val artistId: Long,
    val year: Int,
    val albumArtUri: String,
    val songCount: Int,
    val totalDurationMs: Long,
)

@Immutable
data class Artist(
    val id: Long,
    val name: String,
    val albumCount: Int,
    val songCount: Int,
    val sampleArtUri: String,
)

@Immutable
data class Genre(
    val name: String,
    val songCount: Int,
    val sampleArtUri: String,
)

@Immutable
data class MusicFolder(
    val path: String,
    val name: String,
    val songCount: Int,
    val sampleArtUri: String,
)

@Immutable
@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val description: String = "",
    val songIds: List<Long> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Immutable
@Serializable
data class PlaybackHistoryEntry(
    val songId: Long,
    val playedAtMs: Long,
    val listenedMs: Long,
)

@Immutable
@Serializable
data class AudioBookmark(
    val id: String,
    val songId: Long,
    val songTitle: String,
    val artist: String,
    val positionMs: Long,
    val note: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Immutable
@Serializable
data class SongMetadataOverride(
    val songId: Long,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val year: Int? = null,
)

@Immutable
data class SyncedLine(
    val timestampMs: Long,
    val text: String,
)

@Immutable
data class Lyrics(
    val syncedLines: List<SyncedLine> = emptyList(),
    val plainLines: List<String> = emptyList(),
    val source: String = "",
    val offsetMs: Long = 0L,
) {
    val hasSynced: Boolean get() = syncedLines.isNotEmpty()
    val hasPlain: Boolean get() = plainLines.isNotEmpty()
    val isEmpty: Boolean get() = syncedLines.isEmpty() && plainLines.isEmpty()
}

@Immutable
data class AudioQualityInfo(
    val sampleRateHz: Int = 0,
    val bitrateKbps: Int = 0,
    val format: String = "AUDIO",
    val channelCount: Int = 2,
) {
    fun formatBadge(): String {
        val parts = mutableListOf<String>()
        if (sampleRateHz > 0) {
            val khz = sampleRateHz / 1000.0
            val formattedKhz = if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
            parts += formattedKhz
        }
        if (bitrateKbps > 0) {
            parts += "$bitrateKbps kbps"
        }
        if (format.isNotBlank()) {
            parts += format
        }
        return parts.joinToString(" • ")
    }
}

enum class LibraryTab(val label: String) {
    SONGS("SONGS"),
    ALBUMS("ALBUMS"),
    ARTISTS("ARTISTS"),
    PLAYLISTS("PLAYLISTS"),
    GENRES("GENRES"),
    FOLDERS("FOLDERS"),
    FAVORITES("FAVORITES"),
}

enum class SortOption(val label: String) {
    TITLE_ASC("Title (A-Z)"),
    TITLE_DESC("Title (Z-A)"),
    ARTIST_ASC("Artist (A-Z)"),
    ALBUM_ASC("Album (A-Z)"),
    DATE_ADDED_DESC("Recently Added"),
    DURATION_DESC("Longest First"),
    DURATION_ASC("Shortest First"),
    MOST_PLAYED("Most Played"),
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

@Serializable
enum class PaletteStyle(val label: String) {
    TONAL_SPOT("Tonal Spot"),
    VIBRANT("Vibrant"),
    EXPRESSIVE("Expressive"),
    FRUIT_SALAD("Fruit Salad"),
    MONOCHROME("Monochrome"),
}

@Serializable
enum class CollagePattern(val label: String) {
    COSMIC_SWIRL("Cosmic Swirl"),
    HONEYCOMB_GROOVE("Honeycomb Groove"),
    VINYL_STACK("Vinyl Stack"),
    SOFT_ORBIT("Soft Orbit"),
    SUNNY_BLOOM("Sunny Bloom"),
    PIXEL_COOKIE("Pixel Cookie"),
}

@Serializable
enum class NavBarStyle(val label: String) {
    FLOATING("Floating Pill"),
    FULL_WIDTH("Full Width"),
}

@Immutable
@Serializable
data class EqualizerState(
    val enabled: Boolean = false,
    val presetName: String = "Flat",
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val loudnessGainMb: Int = 0,
)

@Immutable
@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val amoledPureBlack: Boolean = false,
    val useDynamicWallpaperColor: Boolean = true,
    val appWideAlbumArtTheme: Boolean = false,
    val paletteStyle: PaletteStyle = PaletteStyle.EXPRESSIVE,
    val collagePattern: CollagePattern = CollagePattern.COSMIC_SWIRL,
    val useSystemFont: Boolean = false,
    val navBarStyle: NavBarStyle = NavBarStyle.FLOATING,
    val compactNavBar: Boolean = false,
    val minTrackDurationSec: Int = 10,
    val gaplessPlayback: Boolean = true,
    val crossfadeDurationSec: Int = 0,
    val rememberQueue: Boolean = true,
    val pauseOnDisconnect: Boolean = true,
    val showAudioQualityBadge: Boolean = true,
    val lyricsFontSizeSp: Float = 24f,
    val keepScreenOnLyrics: Boolean = true,
)

@Immutable
@Serializable
data class PersistedQueueState(
    val songIds: List<Long> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val queueSourceName: String = "All Songs",
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = 0,
)

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val settings: AppSettings = AppSettings(),
    val favoriteIds: List<Long> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val history: List<PlaybackHistoryEntry> = emptyList(),
    val bookmarks: List<AudioBookmark> = emptyList(),
    val excludedFolders: List<String> = emptyList(),
    val metadataOverrides: List<SongMetadataOverride> = emptyList(),
    val customLyrics: Map<Long, String> = emptyMap(),
    val lyricsOffsets: Map<Long, Long> = emptyMap(),
    val equalizer: EqualizerState = EqualizerState(),
)

fun formatDuration(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

fun formatListeningDuration(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
        hours > 0L -> "${hours}h"
        else -> "${minutes}m"
    }
}

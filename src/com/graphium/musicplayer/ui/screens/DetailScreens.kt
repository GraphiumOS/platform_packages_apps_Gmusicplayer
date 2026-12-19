package com.graphium.musicplayer.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.graphium.musicplayer.data.Song
import com.graphium.musicplayer.data.formatDuration
import com.graphium.musicplayer.playback.MusicPlayerController
import com.graphium.musicplayer.ui.components.ArtworkImage
import com.graphium.musicplayer.ui.components.CreatePlaylistDialog
import com.graphium.musicplayer.ui.components.SongListRow
import java.io.File

@Composable
fun AlbumDetailScreen(
    albumId: Long,
    controller: MusicPlayerController,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onSongMoreClick: (Song) -> Unit,
) {
    val allSongs by controller.songs.collectAsState()
    val favoriteIds by controller.favoriteIds.collectAsState()
    val playback by controller.playbackState.collectAsState()

    val albumSongs = remember(allSongs, albumId) {
        allSongs.filter { it.albumId == albumId }.sortedBy { it.trackNumber }
    }
    val first = albumSongs.firstOrNull()
    val totalMs = remember(albumSongs) { albumSongs.sumOf { it.durationMs } }
    val subtitle = buildString {
        append(first?.artist ?: "Unknown Artist")
        if ((first?.year ?: 0) > 0) append(" • ${first?.year}")
        append(" • ${albumSongs.size} tracks • ${formatDuration(totalMs)}")
    }

    CollectionDetailScaffold(
        title = first?.album ?: "Album",
        subtitle = subtitle,
        artUri = first?.albumArtUri,
        contentUri = first?.contentUri,
        songs = albumSongs,
        currentSongId = playback.currentSong?.id,
        isPlaying = playback.isPlaying,
        favoriteIds = favoriteIds,
        bottomPadding = bottomPadding,
        onBack = onBack,
        onPlayAll = { controller.playSongs(albumSongs, 0, first?.album ?: "Album") },
        onShuffleAll = { controller.playSongs(albumSongs, 0, first?.album ?: "Album", shuffle = true) },
        onSongClick = { song -> controller.playSongFromList(song, albumSongs, first?.album ?: "Album") },
        onSongMoreClick = onSongMoreClick,
    )
}

@Composable
fun ArtistDetailScreen(
    artistName: String,
    controller: MusicPlayerController,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onSongMoreClick: (Song) -> Unit,
) {
    val allSongs by controller.songs.collectAsState()
    val albums by controller.albums.collectAsState()
    val favoriteIds by controller.favoriteIds.collectAsState()
    val playback by controller.playbackState.collectAsState()

    val artistSongs = remember(allSongs, artistName) {
        allSongs.filter { it.artist == artistName }
    }
    val artistAlbums = remember(albums, artistName) {
        albums.filter { it.artist == artistName }
    }
    val first = artistSongs.firstOrNull()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = statusBarTop + 8.dp, bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            DetailHeaderSection(
                title = artistName,
                subtitle = "${artistAlbums.size} albums • ${artistSongs.size} tracks",
                artUri = first?.albumArtUri,
                contentUri = first?.contentUri,
                isCircleArt = true,
                onBack = onBack,
                onPlayAll = { controller.playSongs(artistSongs, 0, artistName) },
                onShuffleAll = { controller.playSongs(artistSongs, 0, artistName, shuffle = true) },
            )
        }
        if (artistAlbums.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Albums",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(artistAlbums, key = { it.id }) { album ->
                            Column(
                                modifier = Modifier
                                    .width(134.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenAlbum(album.id) },
                            ) {
                                ArtworkImage(
                                    artUri = album.albumArtUri,
                                    shape = RoundedCornerShape(18.dp),
                                    maxDim = 260,
                                    modifier = Modifier.size(134.dp),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(album.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${album.songCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        item {
            Text(
                text = "Tracks",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        items(artistSongs, key = { it.id }) { song ->
            SongListRow(
                song = song,
                isCurrentSong = playback.currentSong?.id == song.id,
                isPlaying = playback.isPlaying,
                isFavorite = song.id in favoriteIds,
                onClick = { controller.playSongFromList(song, artistSongs, artistName) },
                onLongClick = { onSongMoreClick(song) },
                onMoreClick = { onSongMoreClick(song) },
                modifier = Modifier.padding(horizontal = 14.dp),
            )
        }
    }
}

@Composable
fun GenreDetailScreen(
    genreName: String,
    controller: MusicPlayerController,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onSongMoreClick: (Song) -> Unit,
) {
    val allSongs by controller.songs.collectAsState()
    val favoriteIds by controller.favoriteIds.collectAsState()
    val playback by controller.playbackState.collectAsState()
    val genreSongs = remember(allSongs, genreName) { allSongs.filter { it.genre == genreName } }
    val first = genreSongs.firstOrNull()

    CollectionDetailScaffold(
        title = genreName,
        subtitle = "${genreSongs.size} tracks • ${formatDuration(genreSongs.sumOf { it.durationMs })}",
        artUri = first?.albumArtUri,
        contentUri = first?.contentUri,
        songs = genreSongs,
        currentSongId = playback.currentSong?.id,
        isPlaying = playback.isPlaying,
        favoriteIds = favoriteIds,
        bottomPadding = bottomPadding,
        onBack = onBack,
        onPlayAll = { controller.playSongs(genreSongs, 0, genreName) },
        onShuffleAll = { controller.playSongs(genreSongs, 0, genreName, shuffle = true) },
        onSongClick = { song -> controller.playSongFromList(song, genreSongs, genreName) },
        onSongMoreClick = onSongMoreClick,
    )
}

@Composable
fun FolderDetailScreen(
    folderPath: String,
    controller: MusicPlayerController,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onSongMoreClick: (Song) -> Unit,
) {
    val allSongs by controller.songs.collectAsState()
    val favoriteIds by controller.favoriteIds.collectAsState()
    val playback by controller.playbackState.collectAsState()
    val folderSongs = remember(allSongs, folderPath) { allSongs.filter { it.folderPath == folderPath } }
    val first = folderSongs.firstOrNull()
    val name = File(folderPath).name.ifBlank { folderPath }

    CollectionDetailScaffold(
        title = name,
        subtitle = "$folderPath • ${folderSongs.size} tracks",
        artUri = first?.albumArtUri,
        contentUri = first?.contentUri,
        songs = folderSongs,
        currentSongId = playback.currentSong?.id,
        isPlaying = playback.isPlaying,
        favoriteIds = favoriteIds,
        bottomPadding = bottomPadding,
        onBack = onBack,
        onPlayAll = { controller.playSongs(folderSongs, 0, name) },
        onShuffleAll = { controller.playSongs(folderSongs, 0, name, shuffle = true) },
        onSongClick = { song -> controller.playSongFromList(song, folderSongs, name) },
        onSongMoreClick = onSongMoreClick,
    )
}

@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    controller: MusicPlayerController,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onSongMoreClick: (Song) -> Unit,
) {
    val context = LocalContext.current
    val playlists by controller.playlists.collectAsState()
    val allSongs by controller.songs.collectAsState()
    val favoriteIds by controller.favoriteIds.collectAsState()
    val playback by controller.playbackState.collectAsState()

    val playlist = remember(playlists, playlistId) { playlists.firstOrNull { it.id == playlistId } }
    val songsById = remember(allSongs) { allSongs.associateBy { it.id } }
    val playlistSongs = remember(playlist, songsById) {
        playlist?.songIds?.mapNotNull { songsById[it] } ?: emptyList()
    }

    var showRename by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val exportM3uLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
    ) { uri ->
        if (uri != null && playlist != null) {
            controller.exportPlaylistToUri(playlist, uri) { ok ->
                Toast.makeText(context, if (ok) "Playlist exported" else "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (playlist == null) {
        onBack()
        return
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = statusBarTop + 8.dp, bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            DetailHeaderSection(
                title = playlist.name,
                subtitle = buildString {
                    if (playlist.description.isNotBlank()) append("${playlist.description} • ")
                    append("${playlistSongs.size} tracks • ${formatDuration(playlistSongs.sumOf { it.durationMs })}")
                },
                artUri = playlistSongs.firstOrNull()?.albumArtUri,
                contentUri = playlistSongs.firstOrNull()?.contentUri,
                onBack = onBack,
                onPlayAll = { controller.playSongs(playlistSongs, 0, playlist.name) },
                onShuffleAll = { controller.playSongs(playlistSongs, 0, playlist.name, shuffle = true) },
                extraTopActions = {
                    IconButton(onClick = { exportM3uLauncher.launch("${playlist.name}.m3u8") }) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = "Export M3U")
                    }
                    IconButton(onClick = { showRename = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Rename")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                },
            )
        }

        itemsIndexed(playlistSongs, key = { idx, s -> "${s.id}_$idx" }) { index, song ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SongListRow(
                    song = song,
                    isCurrentSong = playback.currentSong?.id == song.id,
                    isPlaying = playback.isPlaying,
                    isFavorite = song.id in favoriteIds,
                    onClick = { controller.playSongs(playlistSongs, index, playlist.name) },
                    onLongClick = { onSongMoreClick(song) },
                    onMoreClick = { onSongMoreClick(song) },
                    modifier = Modifier.weight(1f),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (index > 0) {
                        IconButton(
                            onClick = { controller.dataStore.moveSongInPlaylist(playlist.id, index, index - 1) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                        }
                    }
                    if (index < playlistSongs.lastIndex) {
                        IconButton(
                            onClick = { controller.dataStore.moveSongInPlaylist(playlist.id, index, index + 1) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                        }
                    }
                    IconButton(
                        onClick = { controller.dataStore.removeSongFromPlaylist(playlist.id, song.id) },
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            Icons.Rounded.RemoveCircleOutline,
                            contentDescription = "Remove from playlist",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }

    if (showRename) {
        CreatePlaylistDialog(
            initialName = playlist.name,
            initialDescription = playlist.description,
            title = "Edit Playlist",
            confirmLabel = "Save",
            onDismiss = { showRename = false },
            onConfirm = { n, d -> controller.dataStore.renamePlaylist(playlist.id, n, d) },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete playlist?") },
            text = { Text("Delete \"${playlist.name}\"? Your audio files will not be deleted.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        controller.dataStore.deletePlaylist(playlist.id)
                        showDeleteConfirm = false
                        onBack()
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CollectionDetailScaffold(
    title: String,
    subtitle: String,
    artUri: String?,
    contentUri: String?,
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSongMoreClick: (Song) -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = statusBarTop + 8.dp, bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            DetailHeaderSection(
                title = title,
                subtitle = subtitle,
                artUri = artUri,
                contentUri = contentUri,
                onBack = onBack,
                onPlayAll = onPlayAll,
                onShuffleAll = onShuffleAll,
            )
        }
        items(songs, key = { it.id }) { song ->
            SongListRow(
                song = song,
                isCurrentSong = song.id == currentSongId,
                isPlaying = isPlaying,
                isFavorite = song.id in favoriteIds,
                onClick = { onSongClick(song) },
                onLongClick = { onSongMoreClick(song) },
                onMoreClick = { onSongMoreClick(song) },
                modifier = Modifier.padding(horizontal = 14.dp),
            )
        }
    }
}

@Composable
private fun DetailHeaderSection(
    title: String,
    subtitle: String,
    artUri: String?,
    contentUri: String?,
    isCircleArt: Boolean = false,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    extraTopActions: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(42.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
                Row { extraTopActions?.invoke() }
            }

            Spacer(Modifier.height(12.dp))

            ArtworkImage(
                artUri = artUri,
                contentUri = contentUri,
                shape = if (isCircleArt) CircleShape else RoundedCornerShape(28.dp),
                maxDim = 512,
                placeholderIconSize = 52.dp,
                modifier = Modifier.size(196.dp),
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onPlayAll,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Play", fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = onShuffleAll,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

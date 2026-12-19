package com.graphium.musicplayer.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.graphium.musicplayer.data.Album
import com.graphium.musicplayer.data.Artist
import com.graphium.musicplayer.data.Genre
import com.graphium.musicplayer.data.LibraryTab
import com.graphium.musicplayer.data.MusicFolder
import com.graphium.musicplayer.data.Playlist
import com.graphium.musicplayer.data.Song
import com.graphium.musicplayer.data.SortOption
import com.graphium.musicplayer.playback.MusicPlayerController
import com.graphium.musicplayer.ui.components.ArtworkImage
import com.graphium.musicplayer.ui.components.CreatePlaylistDialog
import com.graphium.musicplayer.ui.components.SongListRow
import com.graphium.musicplayer.ui.theme.expressiveSectionTitleStyle

private val GenreAccentPalette = listOf(
    Color(0xFF0284C7),
    Color(0xFF7C3AED),
    Color(0xFFDB2777),
    Color(0xFFEA580C),
    Color(0xFF059669),
    Color(0xFFD97706),
    Color(0xFF2563EB),
    Color(0xFF0D9488),
)

@Composable
fun LibraryScreen(
    controller: MusicPlayerController,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onBatchAddToPlaylist: (List<Long>) -> Unit,
) {
    val context = LocalContext.current
    val songs by controller.songs.collectAsState()
    val albums by controller.albums.collectAsState()
    val artists by controller.artists.collectAsState()
    val playlists by controller.playlists.collectAsState()
    val genres by controller.genres.collectAsState()
    val folders by controller.folders.collectAsState()
    val favoriteIds by controller.favoriteIds.collectAsState()
    val history by controller.history.collectAsState()
    val playback by controller.playbackState.collectAsState()

    var selectedTab by rememberSaveable { mutableStateOf(LibraryTab.SONGS) }
    var sortOption by rememberSaveable { mutableStateOf(SortOption.TITLE_ASC) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var selectedSongIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val importM3uLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            controller.importPlaylistFromUri(uri) { importedCount ->
                val msg = if (importedCount > 0) "Imported $importedCount tracks" else "No matching tracks found in playlist"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val playCounts = remember(history) { history.groupingBy { it.songId }.eachCount() }
    val songsById = remember(songs) { songs.associateBy { it.id } }

    val sortedSongs = remember(songs, sortOption, playCounts) {
        sortSongs(songs, sortOption, playCounts)
    }
    val favoriteSongs = remember(sortedSongs, favoriteIds) {
        sortedSongs.filter { it.id in favoriteIds }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
            .padding(top = statusBarTop + 10.dp),
    ) {
        // Header row ("Library" + Refresh + Settings — matches screenshot 3!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Library",
                style = expressiveSectionTitleStyle(),
                color = MaterialTheme.colorScheme.primary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(40.dp),
                ) {
                    IconButton(onClick = { controller.refreshLibrary() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh library",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Pill Tabs Row (SONGS, ALBUMS, ARTISTS, PLAYLISTS, GENRES, FOLDERS, FAVORITES)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Surface(
                    onClick = {
                        selectedTab = tab
                        selectedSongIds = emptySet()
                    },
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Multi-selection bar when user long-pressed songs
        AnimatedVisibility(visible = selectedSongIds.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(20.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedSongIds = emptySet() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                        Text(
                            text = "${selectedSongIds.size} selected",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = {
                            val batch = selectedSongIds.mapNotNull { songsById[it] }
                            controller.addSongsToQueue(batch)
                            Toast.makeText(context, "Added ${batch.size} songs to queue", Toast.LENGTH_SHORT).show()
                            selectedSongIds = emptySet()
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Add to queue")
                        }
                        IconButton(onClick = {
                            onBatchAddToPlaylist(selectedSongIds.toList())
                            selectedSongIds = emptySet()
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Add to playlist")
                        }
                    }
                }
            }
        }

        // Main rounded container surface matching screenshot 3
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Action Row: Shuffle Pill + Sort / Create Playlist
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (selectedTab) {
                        LibraryTab.PLAYLISTS -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = { showCreatePlaylist = true },
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text("New Playlist", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                Surface(
                                    onClick = { importM3uLauncher.launch(arrayOf("*/*")) },
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text("Import M3U", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                        else -> {
                            val shufflePool = if (selectedTab == LibraryTab.FAVORITES) favoriteSongs else sortedSongs
                            Surface(
                                onClick = {
                                    if (shufflePool.isNotEmpty()) {
                                        controller.playSongs(
                                            songs = shufflePool,
                                            sourceName = if (selectedTab == LibraryTab.FAVORITES) "Favorites" else "All Songs",
                                            shuffle = true,
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text("Shuffle", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    if (selectedTab == LibraryTab.SONGS || selectedTab == LibraryTab.FAVORITES) {
                        Box {
                            Surface(
                                onClick = { showSortMenu = true },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = "Sort",
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = sortOption.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                            ) {
                                SortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal,
                                                color = if (option == sortOption) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            )
                                        },
                                        onClick = {
                                            sortOption = option
                                            showSortMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Tab content
                when (selectedTab) {
                    LibraryTab.SONGS -> SongsTabList(
                        songs = sortedSongs,
                        currentSongId = playback.currentSong?.id,
                        isPlaying = playback.isPlaying,
                        favoriteIds = favoriteIds,
                        selectedIds = selectedSongIds,
                        bottomPadding = bottomPadding,
                        onSongClick = { song ->
                            if (selectedSongIds.isNotEmpty()) {
                                selectedSongIds = if (song.id in selectedSongIds) selectedSongIds - song.id else selectedSongIds + song.id
                            } else {
                                controller.playSongFromList(song, sortedSongs, "Library")
                            }
                        },
                        onSongLongClick = { song ->
                            selectedSongIds = if (song.id in selectedSongIds) selectedSongIds - song.id else selectedSongIds + song.id
                        },
                        onMoreClick = onSongMoreClick,
                    )
                    LibraryTab.ALBUMS -> AlbumsGrid(albums, bottomPadding, onOpenAlbum)
                    LibraryTab.ARTISTS -> ArtistsList(artists, bottomPadding, onOpenArtist)
                    LibraryTab.PLAYLISTS -> PlaylistsGrid(playlists, songsById, bottomPadding, onOpenPlaylist)
                    LibraryTab.GENRES -> GenresGrid(genres, bottomPadding, onOpenGenre)
                    LibraryTab.FOLDERS -> FoldersList(folders, bottomPadding, onOpenFolder)
                    LibraryTab.FAVORITES -> SongsTabList(
                        songs = favoriteSongs,
                        currentSongId = playback.currentSong?.id,
                        isPlaying = playback.isPlaying,
                        favoriteIds = favoriteIds,
                        selectedIds = selectedSongIds,
                        bottomPadding = bottomPadding,
                        emptyText = "Tap the heart icon on any track to save favorites",
                        onSongClick = { song ->
                            controller.playSongFromList(song, favoriteSongs, "Favorites")
                        },
                        onSongLongClick = { onSongMoreClick(it) },
                        onMoreClick = onSongMoreClick,
                    )
                }
            }
        }
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onConfirm = { name, desc ->
                controller.dataStore.createPlaylist(name, desc)
            },
        )
    }
}

private fun sortSongs(
    songs: List<Song>,
    option: SortOption,
    playCounts: Map<Long, Int>,
): List<Song> = when (option) {
    SortOption.TITLE_ASC -> songs.sortedBy { it.title.lowercase() }
    SortOption.TITLE_DESC -> songs.sortedByDescending { it.title.lowercase() }
    SortOption.ARTIST_ASC -> songs.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
    SortOption.ALBUM_ASC -> songs.sortedWith(compareBy({ it.album.lowercase() }, { it.trackNumber }))
    SortOption.DATE_ADDED_DESC -> songs.sortedByDescending { it.dateAddedSec }
    SortOption.DURATION_DESC -> songs.sortedByDescending { it.durationMs }
    SortOption.DURATION_ASC -> songs.sortedBy { it.durationMs }
    SortOption.MOST_PLAYED -> songs.sortedByDescending { playCounts[it.id] ?: 0 }
}

@Composable
private fun SongsTabList(
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    favoriteIds: Set<Long>,
    selectedIds: Set<Long>,
    bottomPadding: Dp,
    emptyText: String = "No songs found in your library",
    onSongClick: (Song) -> Unit,
    onSongLongClick: (Song) -> Unit,
    onMoreClick: (Song) -> Unit,
) {
    if (songs.isEmpty()) {
        EmptyLibraryMessage(emptyText)
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 4.dp,
            bottom = bottomPadding + 20.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(songs, key = { it.id }) { song ->
            SongListRow(
                song = song,
                isCurrentSong = song.id == currentSongId,
                isPlaying = isPlaying,
                isFavorite = song.id in favoriteIds,
                isSelected = song.id in selectedIds,
                showFormatBadge = true,
                onClick = { onSongClick(song) },
                onLongClick = { onSongLongClick(song) },
                onMoreClick = { onMoreClick(song) },
            )
        }
    }
}

@Composable
private fun AlbumsGrid(
    albums: List<Album>,
    bottomPadding: Dp,
    onOpenAlbum: (Long) -> Unit,
) {
    if (albums.isEmpty()) {
        EmptyLibraryMessage("No albums found")
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomPadding + 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(albums, key = { "${it.id}_${it.title}" }) { album ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onOpenAlbum(album.id) },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    ArtworkImage(
                        artUri = album.albumArtUri,
                        shape = RoundedCornerShape(16.dp),
                        maxDim = 320,
                        placeholderIconSize = 36.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = album.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${album.artist} • ${album.songCount} tracks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistsList(
    artists: List<Artist>,
    bottomPadding: Dp,
    onOpenArtist: (String) -> Unit,
) {
    if (artists.isEmpty()) {
        EmptyLibraryMessage("No artists found")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomPadding + 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(artists, key = { it.name }) { artist ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpenArtist(artist.name) },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(20.dp),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtworkImage(
                        artUri = artist.sampleArtUri,
                        shape = CircleShape,
                        maxDim = 180,
                        modifier = Modifier.size(54.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${artist.albumCount} albums • ${artist.songCount} tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistsGrid(
    playlists: List<Playlist>,
    songsById: Map<Long, Song>,
    bottomPadding: Dp,
    onOpenPlaylist: (String) -> Unit,
) {
    if (playlists.isEmpty()) {
        EmptyLibraryMessage("Create your first playlist or import an M3U file")
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomPadding + 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(playlists, key = { it.id }) { pl ->
            val previewSongs = pl.songIds.mapNotNull { songsById[it] }.take(4)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onOpenPlaylist(pl.id) },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        if (previewSongs.size >= 4) {
                            Column(Modifier.fillMaxSize()) {
                                Row(Modifier.weight(1f)) {
                                    ArtworkImage(previewSongs[0].albumArtUri, previewSongs[0].contentUri, shape = RoundedCornerShape(0.dp), maxDim = 180, modifier = Modifier.weight(1f).fillMaxSize())
                                    ArtworkImage(previewSongs[1].albumArtUri, previewSongs[1].contentUri, shape = RoundedCornerShape(0.dp), maxDim = 180, modifier = Modifier.weight(1f).fillMaxSize())
                                }
                                Row(Modifier.weight(1f)) {
                                    ArtworkImage(previewSongs[2].albumArtUri, previewSongs[2].contentUri, shape = RoundedCornerShape(0.dp), maxDim = 180, modifier = Modifier.weight(1f).fillMaxSize())
                                    ArtworkImage(previewSongs[3].albumArtUri, previewSongs[3].contentUri, shape = RoundedCornerShape(0.dp), maxDim = 180, modifier = Modifier.weight(1f).fillMaxSize())
                                }
                            }
                        } else {
                            ArtworkImage(
                                artUri = previewSongs.firstOrNull()?.albumArtUri,
                                contentUri = previewSongs.firstOrNull()?.contentUri,
                                shape = RoundedCornerShape(16.dp),
                                maxDim = 280,
                                placeholderIconSize = 36.dp,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = pl.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${pl.songIds.size} tracks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun GenresGrid(
    genres: List<Genre>,
    bottomPadding: Dp,
    onOpenGenre: (String) -> Unit,
) {
    if (genres.isEmpty()) {
        EmptyLibraryMessage("No genres detected")
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomPadding + 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(genres, key = { it.name }) { genre ->
            val accent = GenreAccentPalette[(genre.name.hashCode() and 0x7FFFFFFF) % GenreAccentPalette.size]
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable { onOpenGenre(genre.name) },
                color = accent.copy(alpha = 0.22f),
                shape = RoundedCornerShape(22.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.12f))
                            )
                        )
                        .padding(14.dp),
                ) {
                    Column(modifier = Modifier.align(Alignment.BottomStart)) {
                        Text(
                            text = genre.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${genre.songCount} tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.7f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FoldersList(
    folders: List<MusicFolder>,
    bottomPadding: Dp,
    onOpenFolder: (String) -> Unit,
) {
    if (folders.isEmpty()) {
        EmptyLibraryMessage("No audio folders found")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomPadding + 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(folders, key = { it.path }) { folder ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpenFolder(folder.path) },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(20.dp),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${folder.songCount} tracks • ${folder.path}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryMessage(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(56.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

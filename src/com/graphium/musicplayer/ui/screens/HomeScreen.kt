package com.graphium.musicplayer.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.graphium.musicplayer.data.Song
import com.graphium.musicplayer.data.formatListeningDuration
import com.graphium.musicplayer.playback.MusicPlayerController
import com.graphium.musicplayer.ui.components.AlbumArtCollage
import com.graphium.musicplayer.ui.components.ArtworkImage
import com.graphium.musicplayer.ui.components.SongListRow
import com.graphium.musicplayer.ui.theme.expressiveHeroTitleStyle

private data class SmartMixCard(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val songs: List<Song>,
)

@Composable
fun HomeScreen(
    controller: MusicPlayerController,
    bottomPadding: Dp,
    onOpenSettings: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onSongMoreClick: (Song) -> Unit,
) {
    val songs by controller.songs.collectAsState()
    val dailyMix by controller.dailyMixSongs.collectAsState()
    val recentlyPlayed by controller.recentlyPlayedSongs.collectAsState()
    val recentlyAdded by controller.recentlyAddedSongs.collectAsState()
    val favoriteIds by controller.favoriteIds.collectAsState()
    val history by controller.history.collectAsState()
    val settings by controller.settings.collectAsState()
    val playback by controller.playbackState.collectAsState()
    val isScanning by controller.isScanning.collectAsState()

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val mixSongs = remember(dailyMix, songs) {
        if (dailyMix.isNotEmpty()) dailyMix else songs.take(24)
    }

    val playCounts = remember(history) { history.groupingBy { it.songId }.eachCount() }
    val totalListenedMs = remember(history) { history.sumOf { it.listenedMs } }

    val smartMixes = remember(songs, favoriteIds, playCounts, recentlyAdded) {
        val list = mutableListOf<SmartMixCard>()
        val favSongs = songs.filter { it.id in favoriteIds }
        if (favSongs.isNotEmpty()) {
            list += SmartMixCard(
                title = "Favorites Mix",
                subtitle = "${favSongs.size} loved tracks",
                icon = Icons.Rounded.Favorite,
                accent = Color(0xFFF43F5E),
                songs = favSongs,
            )
        }
        val mostPlayed = songs.filter { (playCounts[it.id] ?: 0) > 0 }
            .sortedByDescending { playCounts[it.id] ?: 0 }
            .take(25)
        if (mostPlayed.isNotEmpty()) {
            list += SmartMixCard(
                title = "Heavy Rotation",
                subtitle = "Your top ${mostPlayed.size} tracks",
                icon = Icons.Rounded.TrendingUp,
                accent = Color(0xFF38BDF8),
                songs = mostPlayed,
            )
        }
        if (recentlyAdded.isNotEmpty()) {
            list += SmartMixCard(
                title = "Fresh Additions",
                subtitle = "Newest in your library",
                icon = Icons.Rounded.NewReleases,
                accent = Color(0xFF10B981),
                songs = recentlyAdded,
            )
        }
        val forgotten = songs.filter { (playCounts[it.id] ?: 0) == 0 }.shuffled().take(20)
        if (forgotten.isNotEmpty()) {
            list += SmartMixCard(
                title = "Rediscover",
                subtitle = "Unplayed gems",
                icon = Icons.Rounded.AutoAwesome,
                accent = Color(0xFFF59E0B),
                songs = forgotten,
            )
        }
        list
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    )
                )
            ),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = statusBarTop + 10.dp,
                bottom = bottomPadding + 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Top bar (Graphium Music pill + Equalizer, Bookmarks, Stats, Settings)
            item(key = "top_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Graphium",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TopBarCircleButton(Icons.Rounded.Equalizer, "Equalizer", onOpenEqualizer)
                        TopBarCircleButton(Icons.Rounded.Bookmark, "Bookmarks", onOpenBookmarks)
                        TopBarCircleButton(Icons.Rounded.BarChart, "Stats", onOpenStats)
                        TopBarCircleButton(Icons.Rounded.Settings, "Settings", onOpenSettings)
                    }
                }
            }

            // Expressive "Your Mix" hero header + circular Shuffle FAB (PixelPlayerOSS signature!)
            item(key = "hero_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your\nMix",
                            style = expressiveHeroTitleStyle(),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (songs.isEmpty()) "No local audio found yet" else "Today's Mix for you • ${songs.size} tracks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Surface(
                        onClick = {
                            val pool = if (mixSongs.isNotEmpty()) mixSongs else songs
                            if (pool.isNotEmpty()) {
                                controller.playSongs(pool, sourceName = "Your Mix", shuffle = true)
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(74.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle Your Mix",
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                }
            }

            // Expressive 5-tile Album Art Collage (or empty state)
            item(key = "collage") {
                if (songs.isEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(28.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(52.dp),
                            )
                            Text(
                                text = if (isScanning) "Scanning your music library..." else "Add music to your device",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Place MP3, FLAC, OGG, WAV, or M4A tracks in your Music or Downloads folder, then refresh.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(onClick = { controller.refreshLibrary() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Scan Library")
                            }
                        }
                    }
                } else {
                    AlbumArtCollage(
                        songs = mixSongs,
                        pattern = settings.collagePattern,
                        onSongClick = { song ->
                            controller.playSongFromList(song, mixSongs, "Your Mix")
                        },
                        onSongLongClick = onSongMoreClick,
                        modifier = Modifier.padding(horizontal = 12.dp),
                        height = 350.dp,
                    )
                }
            }

            // Smart Mixes Carousel
            if (smartMixes.isNotEmpty()) {
                item(key = "smart_mixes") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Curated Mixes",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(smartMixes, key = { it.title }) { mix ->
                                val previewArt = mix.songs.firstOrNull()
                                Surface(
                                    modifier = Modifier
                                        .width(172.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                        .clickable {
                                            controller.playSongs(mix.songs, sourceName = mix.title, shuffle = true)
                                        },
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(24.dp),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(126.dp),
                                        ) {
                                            ArtworkImage(
                                                artUri = previewArt?.albumArtUri,
                                                contentUri = previewArt?.contentUri,
                                                shape = RoundedCornerShape(18.dp),
                                                maxDim = 260,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            Surface(
                                                color = mix.accent.copy(alpha = 0.9f),
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(8.dp)
                                                    .size(34.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = mix.icon,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = mix.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = mix.subtitle,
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
            }

            // Recently Played horizontal row
            if (recentlyPlayed.isNotEmpty()) {
                item(key = "recently_played") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Recently Played",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(recentlyPlayed.take(12), key = { it.id }) { song ->
                                Column(
                                    modifier = Modifier
                                        .width(128.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable {
                                            controller.playSongFromList(song, recentlyPlayed, "Recently Played")
                                        },
                                ) {
                                    ArtworkImage(
                                        artUri = song.albumArtUri,
                                        contentUri = song.contentUri,
                                        shape = RoundedCornerShape(20.dp),
                                        maxDim = 240,
                                        modifier = Modifier.size(128.dp),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = song.artist,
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

            // Listening Stats Summary Card
            item(key = "stats_card") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .clickable(onClick = onOpenStats),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(26.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Listening Insights",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (history.isEmpty()) {
                                    "Start playing tracks to see your listening stats"
                                } else {
                                    "${history.size} plays • ${formatListeningDuration(totalListenedMs)} listened"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.BarChart,
                                    contentDescription = "View Stats",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }

            // Recently Added quick list
            if (recentlyAdded.isNotEmpty()) {
                item(key = "recent_added_header") {
                    Text(
                        text = "Recently Added",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
                items(recentlyAdded.take(6), key = { "recent_${it.id}" }) { song ->
                    SongListRow(
                        song = song,
                        isCurrentSong = playback.currentSong?.id == song.id,
                        isPlaying = playback.isPlaying,
                        isFavorite = song.id in favoriteIds,
                        onClick = { controller.playSongFromList(song, recentlyAdded, "Recently Added") },
                        onLongClick = { onSongMoreClick(song) },
                        onMoreClick = { onSongMoreClick(song) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBarCircleButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(40.dp),
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

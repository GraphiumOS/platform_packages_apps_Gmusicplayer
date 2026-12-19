package com.graphium.musicplayer.ui.screens

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.graphium.musicplayer.data.Song
import com.graphium.musicplayer.data.formatDuration
import com.graphium.musicplayer.playback.MusicPlayerController
import com.graphium.musicplayer.ui.components.ArtworkImage
import com.graphium.musicplayer.ui.components.CreatePlaylistDialog
import com.graphium.musicplayer.ui.components.PlayingEqIcon
import com.graphium.musicplayer.ui.components.WavyMusicSlider

@Composable
fun NowPlayingScreen(
    controller: MusicPlayerController,
    albumScheme: ColorScheme?,
    onCollapse: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onGoToArtist: (String) -> Unit,
    onSongMoreClick: (Song) -> Unit,
) {
    val context = LocalContext.current
    val playback by controller.playbackState.collectAsState()
    val favoriteIds by controller.favoriteIds.collectAsState()
    val settings by controller.settings.collectAsState()

    val song = playback.currentSong ?: run {
        onCollapse()
        return
    }

    val isFavorite = song.id in favoriteIds
    val scheme = albumScheme ?: MaterialTheme.colorScheme

    // Rich expressive album-art backdrop matching screenshot 2
    val bgTop by animateColorAsState(
        targetValue = lerp(scheme.primaryContainer, scheme.surface, 0.32f),
        animationSpec = tween(450),
        label = "PlayerBgTop",
    )
    val bgBottom by animateColorAsState(
        targetValue = lerp(scheme.primaryContainer, Color.Black, 0.42f),
        animationSpec = tween(450),
        label = "PlayerBgBottom",
    )
    val onBackdrop = scheme.onPrimaryContainer
    val accentPrimary by animateColorAsState(scheme.primary, tween(400), label = "AccentPrimary")
    val onAccentPrimary = scheme.onPrimary
    val centerPlayBg by animateColorAsState(scheme.tertiaryContainer, tween(400), label = "PlayBg")
    val onCenterPlay = scheme.onTertiaryContainer

    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }

    var scrubbingFraction by remember(song.id) { mutableStateOf<Float?>(null) }
    val durationMs = playback.durationMs.coerceAtLeast(1L)
    val displayedPositionMs = scrubbingFraction?.let { (it * durationMs).toLong() } ?: playback.positionMs
    val sliderFraction = scrubbingFraction ?: (playback.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    // Play/pause button morphs corner radius between playing (rounded square 26dp) and paused (circle 40dp)
    val playCornerRadius by animateDpAsState(
        targetValue = if (playback.isPlaying) 24.dp else 40.dp,
        animationSpec = tween(260),
        label = "PlayMorphRadius",
    )

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var verticalDragAccum by remember { mutableFloatStateOf(0f) }
    var horizontalDragAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { verticalDragAccum = 0f },
                    onVerticalDrag = { _, dragAmount -> verticalDragAccum += dragAmount },
                    onDragEnd = {
                        if (verticalDragAccum > 130f) onCollapse()
                        verticalDragAccum = 0f
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusTop + 10.dp, bottom = navBottom + 14.dp)
                .padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Bar: Collapse button | "Now Playing" | Queue button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = onCollapse,
                    shape = CircleShape,
                    color = onBackdrop.copy(alpha = 0.12f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Collapse",
                            tint = onBackdrop,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = "Now Playing",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = onBackdrop,
                        maxLines = 1,
                    )
                    if (playback.queueSourceName.isNotBlank()) {
                        Text(
                            text = playback.queueSourceName,
                            style = MaterialTheme.typography.labelSmall,
                            color = onBackdrop.copy(alpha = 0.68f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    onClick = { showQueueSheet = true },
                    shape = RoundedCornerShape(16.dp),
                    color = onBackdrop.copy(alpha = 0.12f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Playback queue",
                            tint = onBackdrop,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Large rounded-square Album Art with swipe-left/right track skipping
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                ArtworkImage(
                    artUri = song.albumArtUri,
                    contentUri = song.contentUri,
                    contentDescription = song.album,
                    shape = RoundedCornerShape(28.dp),
                    maxDim = 768,
                    placeholderIconSize = 72.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .shadow(18.dp, RoundedCornerShape(28.dp))
                        .pointerInput(song.id) {
                            detectHorizontalDragGestures(
                                onDragStart = { horizontalDragAccum = 0f },
                                onHorizontalDrag = { _, delta -> horizontalDragAccum += delta },
                                onDragEnd = {
                                    if (horizontalDragAccum < -85f) controller.skipNext()
                                    else if (horizontalDragAccum > 85f) controller.skipPrevious()
                                    horizontalDragAccum = 0f
                                },
                            )
                        },
                )
            }

            // Track title + artist + Lyrics quick button (matches screenshot 2!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = onBackdrop,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.titleMedium,
                        color = onBackdrop.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            onCollapse()
                            onGoToArtist(song.artist)
                        },
                    )
                }

                Spacer(Modifier.width(12.dp))

                Surface(
                    onClick = onOpenLyrics,
                    shape = CircleShape,
                    color = onBackdrop.copy(alpha = 0.14f),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lyrics,
                            contentDescription = "Lyrics",
                            tint = onBackdrop,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Wavy Music Slider + Time + Audio Quality Badge Pill
            Column(modifier = Modifier.fillMaxWidth()) {
                WavyMusicSlider(
                    value = sliderFraction,
                    onValueChange = { scrubbingFraction = it },
                    onValueChangeFinished = {
                        scrubbingFraction?.let { frac ->
                            controller.seekTo((frac * durationMs).toLong())
                        }
                        scrubbingFraction = null
                    },
                    isPlaying = playback.isPlaying,
                    activeTrackColor = accentPrimary,
                    inactiveTrackColor = onBackdrop.copy(alpha = 0.24f),
                    thumbColor = accentPrimary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatDuration(displayedPositionMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = onBackdrop.copy(alpha = 0.85f),
                    )

                    val badge = playback.audioQuality.formatBadge()
                    if (settings.showAudioQualityBadge && badge.isNotBlank()) {
                        Surface(
                            color = onBackdrop.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = onBackdrop.copy(alpha = 0.9f),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Text(
                        text = formatDuration(durationMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = onBackdrop.copy(alpha = 0.85f),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Expressive Pill Transport Controls (Prev pill | Morphing Play/Pause squircle | Next pill)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = { controller.skipPrevious() },
                    shape = RoundedCornerShape(50),
                    color = accentPrimary,
                    contentColor = onAccentPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .height(74.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                Surface(
                    onClick = { controller.togglePlayPause() },
                    shape = RoundedCornerShape(playCornerRadius),
                    color = centerPlayBg,
                    contentColor = onCenterPlay,
                    modifier = Modifier
                        .weight(1f)
                        .height(78.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playback.isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }

                Surface(
                    onClick = { controller.skipNext() },
                    shape = RoundedCornerShape(50),
                    color = accentPrimary,
                    contentColor = onAccentPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .height(74.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Bottom Segmented Pill Bar: Shuffle | Repeat | Favorite (matches screenshot 2!)
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.36f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SegmentedPlayerButton(
                        selected = playback.shuffleEnabled,
                        selectedBg = accentPrimary,
                        selectedTint = onAccentPrimary,
                        unselectedTint = onBackdrop,
                        onClick = { controller.toggleShuffle() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle", modifier = Modifier.size(22.dp))
                    }

                    SegmentedPlayerButton(
                        selected = playback.repeatMode != Player.REPEAT_MODE_OFF,
                        selectedBg = accentPrimary,
                        selectedTint = onAccentPrimary,
                        unselectedTint = onBackdrop,
                        onClick = { controller.cycleRepeatMode() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (playback.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Repeat",
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    SegmentedPlayerButton(
                        selected = isFavorite,
                        selectedBg = accentPrimary,
                        selectedTint = onAccentPrimary,
                        unselectedTint = onBackdrop,
                        onClick = { controller.toggleFavorite(song.id) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Compact Utility Row: Sleep Timer | Speed | Equalizer | Bookmark | More
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val sleepActive = playback.sleepTimerRemainingMs != null || playback.sleepAfterCurrentTrack
                val sleepLabel = when {
                    playback.sleepAfterCurrentTrack -> "End"
                    playback.sleepTimerRemainingMs != null -> formatDuration(playback.sleepTimerRemainingMs!!)
                    else -> "Sleep"
                }
                UtilityChip(
                    icon = Icons.Rounded.Bedtime,
                    label = sleepLabel,
                    active = sleepActive,
                    tint = onBackdrop,
                    accent = accentPrimary,
                    onClick = { showSleepDialog = true },
                )
                UtilityChip(
                    icon = Icons.Rounded.Speed,
                    label = "${String.format("%.2gx", playback.playbackSpeed)}",
                    active = playback.playbackSpeed != 1.0f || playback.playbackPitch != 1.0f,
                    tint = onBackdrop,
                    accent = accentPrimary,
                    onClick = { showSpeedDialog = true },
                )
                UtilityChip(
                    icon = Icons.Rounded.Equalizer,
                    label = "EQ",
                    active = false,
                    tint = onBackdrop,
                    accent = accentPrimary,
                    onClick = {
                        onCollapse()
                        onOpenEqualizer()
                    },
                )
                UtilityChip(
                    icon = Icons.Rounded.BookmarkAdd,
                    label = "Mark",
                    active = false,
                    tint = onBackdrop,
                    accent = accentPrimary,
                    onClick = { showBookmarkDialog = true },
                )
                UtilityChip(
                    icon = Icons.Rounded.MoreHoriz,
                    label = "More",
                    active = false,
                    tint = onBackdrop,
                    accent = accentPrimary,
                    onClick = { onSongMoreClick(song) },
                )
            }
        }
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            controller = controller,
            onDismiss = { showQueueSheet = false },
        )
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            remainingMs = playback.sleepTimerRemainingMs,
            sleepAfterTrack = playback.sleepAfterCurrentTrack,
            onDismiss = { showSleepDialog = false },
            onSelectMinutes = { mins ->
                controller.startSleepTimerMinutes(mins)
                showSleepDialog = false
            },
            onSelectEndOfTrack = {
                controller.setSleepAfterCurrentTrack()
                showSleepDialog = false
            },
            onCancelTimer = {
                controller.cancelSleepTimer()
                showSleepDialog = false
            },
        )
    }

    if (showSpeedDialog) {
        SpeedAndPitchDialog(
            speed = playback.playbackSpeed,
            pitch = playback.playbackPitch,
            onDismiss = { showSpeedDialog = false },
            onApply = { sp, pi -> controller.setPlaybackSpeedAndPitch(sp, pi) },
        )
    }

    if (showBookmarkDialog) {
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBookmarkDialog = false },
            title = { Text("Save Audio Bookmark") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${song.title} at ${formatDuration(playback.positionMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        controller.saveBookmarkForCurrent(note)
                        Toast.makeText(context, "Bookmark saved", Toast.LENGTH_SHORT).show()
                        showBookmarkDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarkDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SegmentedPlayerButton(
    selected: Boolean,
    selectedBg: Color,
    selectedTint: Color,
    unselectedTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) selectedBg else unselectedTint.copy(alpha = 0.08f),
        contentColor = if (selected) selectedTint else unselectedTint,
        modifier = modifier.height(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun UtilityChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    tint: Color,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) accent.copy(alpha = 0.25f) else Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else tint.copy(alpha = 0.78f),
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) accent else tint.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun QueueBottomSheet(
    controller: MusicPlayerController,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val playback by controller.playbackState.collectAsState()
    var showSavePlaylist by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(520.dp)
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Up Next", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = "${playback.queue.size} tracks • ${playback.queueSourceName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row {
                    IconButton(onClick = { showSavePlaylist = true }) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Save queue as playlist")
                    }
                    IconButton(onClick = { controller.clearUpcomingQueue() }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear upcoming")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(playback.queue, key = { idx, s -> "${s.id}_$idx" }) { idx, song ->
                    val isCurrent = idx == playback.currentIndex
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { controller.jumpToQueueIndex(idx) },
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtworkImage(song.albumArtUri, song.contentUri, shape = RoundedCornerShape(10.dp), maxDim = 140, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium),
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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
                            if (isCurrent) {
                                PlayingEqIcon(isPlaying = playback.isPlaying, modifier = Modifier.padding(end = 6.dp))
                            }
                            if (idx > 0) {
                                IconButton(onClick = { controller.moveQueueItem(idx, idx - 1) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                                }
                            }
                            if (idx < playback.queue.lastIndex) {
                                IconButton(onClick = { controller.moveQueueItem(idx, idx + 1) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                                }
                            }
                            if (!isCurrent) {
                                IconButton(onClick = { controller.removeFromQueue(idx) }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSavePlaylist) {
        CreatePlaylistDialog(
            initialName = "Queue Mix",
            title = "Save Queue as Playlist",
            confirmLabel = "Save",
            onDismiss = { showSavePlaylist = false },
            onConfirm = { name, desc ->
                val validIds = playback.queue.map { it.id }.filter { it > 0L }
                controller.dataStore.createPlaylist(name, desc, validIds)
                Toast.makeText(context, "Saved playlist \"$name\"", Toast.LENGTH_SHORT).show()
            },
        )
    }
}

@Composable
private fun SleepTimerDialog(
    remainingMs: Long?,
    sleepAfterTrack: Boolean,
    onDismiss: () -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancelTimer: () -> Unit,
) {
    val presets = listOf(10, 15, 30, 45, 60, 90)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep Timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (remainingMs != null) {
                    Text(
                        text = "Pausing in ${formatDuration(remainingMs)} (with gentle fade-out)",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall,
                    )
                } else if (sleepAfterTrack) {
                    Text(
                        text = "Pausing at the end of the current track",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                presets.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { mins ->
                            FilledTonalButton(
                                onClick = { onSelectMinutes(mins) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(vertical = 8.dp),
                            ) {
                                Text("${mins}m")
                            }
                        }
                    }
                }
                FilledTonalButton(
                    onClick = onSelectEndOfTrack,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("End of current track")
                }
            }
        },
        confirmButton = {
            if (remainingMs != null || sleepAfterTrack) {
                Button(onClick = onCancelTimer) { Text("Turn Off") }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
    )
}

@Composable
private fun SpeedAndPitchDialog(
    speed: Float,
    pitch: Float,
    onDismiss: () -> Unit,
    onApply: (Float, Float) -> Unit,
) {
    var localSpeed by remember { mutableFloatStateOf(speed) }
    var localPitch by remember { mutableFloatStateOf(pitch) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playback Speed & Pitch") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Speed: ${String.format("%.2fx", localSpeed)}", fontWeight = FontWeight.SemiBold)
                Slider(
                    value = localSpeed,
                    onValueChange = {
                        localSpeed = (Math.round(it * 20f) / 20f).coerceIn(0.5f, 2.0f)
                        onApply(localSpeed, localPitch)
                    },
                    valueRange = 0.5f..2.0f,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { preset ->
                        FilledTonalButton(
                            onClick = {
                                localSpeed = preset
                                onApply(localSpeed, localPitch)
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        ) {
                            Text("${preset}x", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text("Pitch: ${String.format("%.2fx", localPitch)}", fontWeight = FontWeight.SemiBold)
                Slider(
                    value = localPitch,
                    onValueChange = {
                        localPitch = (Math.round(it * 20f) / 20f).coerceIn(0.5f, 2.0f)
                        onApply(localSpeed, localPitch)
                    },
                    valueRange = 0.5f..2.0f,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            TextButton(onClick = {
                localSpeed = 1.0f
                localPitch = 1.0f
                onApply(1.0f, 1.0f)
            }) {
                Text("Reset")
            }
        },
    )
}

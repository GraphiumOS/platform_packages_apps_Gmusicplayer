package com.graphium.musicplayer.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.graphium.musicplayer.playback.MusicPlayerController
import com.graphium.musicplayer.ui.components.ArtworkImage
import com.graphium.musicplayer.ui.components.PlayingEqIcon
import com.graphium.musicplayer.ui.components.WavyMusicSlider

@Composable
fun LyricsScreen(
    controller: MusicPlayerController,
    albumScheme: ColorScheme?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val playback by controller.playbackState.collectAsState()
    val lyrics by controller.currentLyrics.collectAsState()
    val settings by controller.settings.collectAsState()
    val song = playback.currentSong ?: run {
        onBack()
        return
    }

    if (settings.keepScreenOnLyrics) {
        DisposableEffect(view) {
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = false }
        }
    }

    val scheme = albumScheme ?: MaterialTheme.colorScheme
    val backdropTop = lerp(scheme.primaryContainer, Color(0xFF062038), 0.45f)
    val backdropBottom = lerp(scheme.primaryContainer, Color(0xFF041322), 0.7f)
    val textBright = Color(0xFFEAF6FF)
    val textDim = textBright.copy(alpha = 0.42f)

    var showSyncedMode by remember(lyrics.hasSynced) { mutableStateOf(lyrics.hasSynced) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showOffsetDialog by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            controller.importLyricsFromUriForCurrent(uri) { ok ->
                Toast.makeText(
                    context,
                    if (ok) "Lyrics imported" else "Could not read lyrics file",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val effectivePosMs = playback.positionMs + lyrics.offsetMs
    val activeIndex = remember(lyrics.syncedLines, effectivePosMs) {
        if (lyrics.syncedLines.isEmpty()) -1
        else lyrics.syncedLines.indexOfLast { it.timestampMs <= effectivePosMs }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex, showSyncedMode) {
        if (showSyncedMode && activeIndex >= 0) {
            val target = (activeIndex - 2).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var scrubbingFraction by remember(song.id) { mutableStateOf<Float?>(null) }
    val durationMs = playback.durationMs.coerceAtLeast(1L)
    val sliderFraction = scrubbingFraction ?: (playback.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(backdropTop, backdropBottom))),
    ) {
        // Lyrics content
        if (lyrics.isEmpty) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = textDim,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "No lyrics found for this track",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = textBright,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Place a matching .lrc file beside the track, import an .lrc/.txt file, or paste lyrics manually.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textBright.copy(alpha = 0.72f),
                )
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { importLauncher.launch(arrayOf("text/*", "*/*")) }) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import .lrc")
                    }
                    FilledTonalButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Lyrics")
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 24.dp,
                    end = 24.dp,
                    top = statusTop + 92.dp,
                    bottom = navBottom + 168.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                if (showSyncedMode && lyrics.hasSynced) {
                    itemsIndexed(lyrics.syncedLines) { idx, line ->
                        val isActive = idx == activeIndex
                        val color by animateColorAsState(
                            targetValue = if (isActive) textBright else textDim,
                            animationSpec = tween(250),
                            label = "LyricColor",
                        )
                        val fontScale by animateFloatAsState(
                            targetValue = if (isActive) 1.08f else 0.96f,
                            animationSpec = tween(250),
                            label = "LyricScale",
                        )
                        Text(
                            text = line.text,
                            fontSize = (settings.lyricsFontSizeSp * fontScale).sp,
                            lineHeight = (settings.lyricsFontSizeSp * fontScale * 1.32f).sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            color = color,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    controller.seekTo((line.timestampMs - lyrics.offsetMs).coerceAtLeast(0L))
                                }
                                .padding(vertical = 2.dp),
                        )
                    }
                } else {
                    itemsIndexed(lyrics.plainLines) { _, line ->
                        Text(
                            text = line,
                            fontSize = settings.lyricsFontSizeSp.sp,
                            lineHeight = (settings.lyricsFontSizeSp * 1.36f).sp,
                            fontWeight = FontWeight.Medium,
                            color = textBright.copy(alpha = 0.88f),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // Top floating Now Playing pill (matches screenshot 4!)
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = statusTop + 10.dp, start = 16.dp, end = 16.dp),
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.62f),
        ) {
            Row(
                modifier = Modifier.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ArtworkImage(
                    artUri = song.albumArtUri,
                    contentUri = song.contentUri,
                    shape = CircleShape,
                    maxDim = 140,
                    modifier = Modifier.size(40.dp),
                )
                Column(modifier = Modifier.width(140.dp)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PlayingEqIcon(isPlaying = playback.isPlaying, tint = Color.White, maxHeight = 16.dp)
            }
        }

        // Bottom Controls matching screenshot 4 (Squircle Play/Pause + Wavy Seekbar pill, then Back | Synced | Static | More)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, backdropBottom.copy(alpha = 0.96f), backdropBottom)
                    )
                )
                .padding(horizontal = 18.dp)
                .padding(top = 18.dp, bottom = navBottom + 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    onClick = { controller.togglePlayPause() },
                    shape = RoundedCornerShape(18.dp),
                    color = scheme.tertiaryContainer,
                    contentColor = scheme.onTertiaryContainer,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause",
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        WavyMusicSlider(
                            value = sliderFraction,
                            onValueChange = { scrubbingFraction = it },
                            onValueChangeFinished = {
                                scrubbingFraction?.let { controller.seekTo((it * durationMs).toLong()) }
                                scrubbingFraction = null
                            },
                            isPlaying = playback.isPlaying,
                            activeTrackColor = scheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.24f),
                            thumbColor = scheme.primary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }

                Surface(
                    onClick = { if (lyrics.hasSynced) showSyncedMode = true },
                    shape = RoundedCornerShape(50),
                    color = if (showSyncedMode && lyrics.hasSynced) scheme.primary else Color.Black.copy(alpha = 0.56f),
                    contentColor = if (showSyncedMode && lyrics.hasSynced) scheme.onPrimary else Color.White.copy(alpha = 0.8f),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Synced", fontWeight = FontWeight.Bold)
                    }
                }

                Surface(
                    onClick = { showSyncedMode = false },
                    shape = RoundedCornerShape(50),
                    color = if (!showSyncedMode || !lyrics.hasSynced) scheme.primary else Color.Black.copy(alpha = 0.56f),
                    contentColor = if (!showSyncedMode || !lyrics.hasSynced) scheme.onPrimary else Color.White.copy(alpha = 0.8f),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Static", fontWeight = FontWeight.Bold)
                    }
                }

                Box {
                    Surface(
                        onClick = { showMoreMenu = true },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.56f),
                        modifier = Modifier.size(46.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Lyrics options", tint = Color.White)
                        }
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Import .lrc / .txt file") },
                            leadingIcon = { Icon(Icons.Rounded.FileUpload, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                importLauncher.launch(arrayOf("text/*", "*/*"))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Edit lyrics text") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                showEditDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Timing sync offset (${lyrics.offsetMs} ms)") },
                            onClick = {
                                showMoreMenu = false
                                showOffsetDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Copy lyrics") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                val text = lyrics.plainLines.joinToString("\n")
                                if (text.isNotBlank()) {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Lyrics", text))
                                    Toast.makeText(context, "Copied lyrics", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        val initialRaw = remember(song.id, lyrics) {
            controller.dataStore.customLyrics.value[song.id]
                ?: if (lyrics.hasSynced) {
                    lyrics.syncedLines.joinToString("\n") { line ->
                        val totalSec = line.timestampMs / 1000L
                        val m = totalSec / 60L
                        val s = totalSec % 60L
                        val cs = (line.timestampMs % 1000L) / 10L
                        String.format("[%02d:%02d.%02d] %s", m, s, cs, line.text)
                    }
                } else {
                    lyrics.plainLines.joinToString("\n")
                }
        }
        var editedText by remember(initialRaw) { mutableStateOf(initialRaw) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Lyrics (Plain or LRC)") },
            text = {
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    placeholder = { Text("[00:12.50] Paste synced LRC or plain lyrics...") },
                    minLines = 8,
                    maxLines = 14,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    controller.saveCustomLyricsForCurrent(editedText)
                    showEditDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showOffsetDialog) {
        AlertDialog(
            onDismissRequest = { showOffsetDialog = false },
            title = { Text("Lyrics Timing Sync") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "${if (lyrics.offsetMs >= 0) "+" else ""}${lyrics.offsetMs} ms",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { controller.adjustLyricsOffsetForCurrent(-500L) }) { Text("-0.5s") }
                        FilledTonalButton(onClick = { controller.adjustLyricsOffsetForCurrent(-100L) }) { Text("-0.1s") }
                        FilledTonalButton(onClick = { controller.adjustLyricsOffsetForCurrent(100L) }) { Text("+0.1s") }
                        FilledTonalButton(onClick = { controller.adjustLyricsOffsetForCurrent(500L) }) { Text("+0.5s") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOffsetDialog = false }) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = { controller.resetLyricsOffsetForCurrent() }) { Text("Reset") }
            },
        )
    }
}

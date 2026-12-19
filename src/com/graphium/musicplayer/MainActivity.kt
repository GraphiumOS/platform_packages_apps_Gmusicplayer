package com.graphium.musicplayer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.graphium.musicplayer.data.Song
import com.graphium.musicplayer.playback.MusicPlayerController
import com.graphium.musicplayer.ui.components.AddToPlaylistDialog
import com.graphium.musicplayer.ui.components.BottomNavTab
import com.graphium.musicplayer.ui.components.FloatingBottomNavBar
import com.graphium.musicplayer.ui.components.FloatingMiniPlayer
import com.graphium.musicplayer.ui.components.SongDetailsAndEditDialog
import com.graphium.musicplayer.ui.components.SongOptionsSheet
import com.graphium.musicplayer.ui.screens.AlbumDetailScreen
import com.graphium.musicplayer.ui.screens.ArtistDetailScreen
import com.graphium.musicplayer.ui.screens.BookmarksScreen
import com.graphium.musicplayer.ui.screens.EqualizerScreen
import com.graphium.musicplayer.ui.screens.FolderDetailScreen
import com.graphium.musicplayer.ui.screens.GenreDetailScreen
import com.graphium.musicplayer.ui.screens.HomeScreen
import com.graphium.musicplayer.ui.screens.LibraryScreen
import com.graphium.musicplayer.ui.screens.LyricsScreen
import com.graphium.musicplayer.ui.screens.NowPlayingScreen
import com.graphium.musicplayer.ui.screens.PlaylistDetailScreen
import com.graphium.musicplayer.ui.screens.SearchScreen
import com.graphium.musicplayer.ui.screens.SettingsScreen
import com.graphium.musicplayer.ui.screens.StatsScreen
import com.graphium.musicplayer.ui.theme.AlbumColorExtractor
import com.graphium.musicplayer.ui.theme.ColorSchemePair
import com.graphium.musicplayer.ui.theme.GraphiumMusicTheme
import com.graphium.musicplayer.ui.theme.LocalIsDarkTheme
import java.net.URLDecoder
import java.net.URLEncoder

class MainActivity : ComponentActivity() {

    private val pendingExternalUri = mutableStateOf<Uri?>(null)

    override fun onStart() {
        super.onStart()
        // The service drops its session when the app is closed while paused: connect again
        (application as MusicApplication).playerController.ensureConnected()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val controller = (application as MusicApplication).playerController
        setContent {
            GraphiumMusicRoot(
                controller = controller,
                externalUri = pendingExternalUri.value,
                onExternalUriConsumed = { pendingExternalUri.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            pendingExternalUri.value = intent.data
        }
    }
}

private fun encodeArg(raw: String): String = URLEncoder.encode(raw, "UTF-8")
private fun decodeArg(encoded: String): String = URLDecoder.decode(encoded, "UTF-8")

@Composable
private fun GraphiumMusicRoot(
    controller: MusicPlayerController,
    externalUri: Uri?,
    onExternalUriConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val settings by controller.settings.collectAsState()
    val playback by controller.playbackState.collectAsState()
    val playlists by controller.playlists.collectAsState()
    val favoriteIds by controller.favoriteIds.collectAsState()

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        hasAudioPermission = grants[audioPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) {
            controller.refreshLibrary()
        }
    }

    LaunchedEffect(Unit) {
        if (hasAudioPermission) {
            controller.refreshLibrary()
        } else {
            val perms = buildList {
                add(audioPermission)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            permissionLauncher.launch(perms.toTypedArray())
        }
    }

    // Extract dynamic album-art color scheme for the currently playing song
    var albumSchemePair by remember { mutableStateOf<ColorSchemePair?>(null) }
    LaunchedEffect(playback.currentSong?.albumArtUri, playback.currentSong?.contentUri, settings.paletteStyle) {
        val current = playback.currentSong
        albumSchemePair = if (current == null) {
            null
        } else {
            AlbumColorExtractor.extractForUri(
                context = context,
                artUri = current.albumArtUri,
                contentUri = current.contentUri,
                style = settings.paletteStyle,
            )
        }
    }

    var showNowPlaying by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }

    LaunchedEffect(externalUri) {
        if (externalUri != null) {
            controller.playExternalUri(externalUri)
            showNowPlaying = true
            onExternalUriConsumed()
        }
    }

    GraphiumMusicTheme(
        settings = settings,
        albumSchemePair = albumSchemePair,
    ) {
        val isDark = LocalIsDarkTheme.current
        val activeAlbumScheme = albumSchemePair?.let { if (isDark) it.dark else it.light }

        if (!hasAudioPermission && playback.currentSong == null) {
            PermissionGateScreen(
                onRequestPermission = {
                    val perms = buildList {
                        add(audioPermission)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    permissionLauncher.launch(perms.toTypedArray())
                },
            )
            return@GraphiumMusicTheme
        }

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: BottomNavTab.HOME.route

        val isTopLevelRoute = currentRoute in BottomNavTab.entries.map { it.route }
        val selectedBottomTab = BottomNavTab.entries.firstOrNull { it.route == currentRoute } ?: BottomNavTab.HOME

        var optionsSong by remember { mutableStateOf<Song?>(null) }
        var detailsSong by remember { mutableStateOf<Song?>(null) }
        var addToPlaylistSongIds by remember { mutableStateOf<List<Long>?>(null) }

        val hasMiniPlayer = playback.currentSong != null
        val contentBottomPadding = when {
            isTopLevelRoute && hasMiniPlayer -> 176.dp
            isTopLevelRoute -> 104.dp
            hasMiniPlayer -> 96.dp
            else -> 20.dp
        }

        BackHandler(enabled = showLyrics || showNowPlaying) {
            when {
                showLyrics -> showLyrics = false
                showNowPlaying -> showNowPlaying = false
            }
        }

        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            NavHost(
                navController = navController,
                startDestination = BottomNavTab.HOME.route,
                modifier = Modifier.fillMaxSize(),
            ) {
                composable(BottomNavTab.HOME.route) {
                    HomeScreen(
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onOpenSettings = { navController.navigate("settings") },
                        onOpenEqualizer = { navController.navigate("equalizer") },
                        onOpenStats = { navController.navigate("stats") },
                        onOpenBookmarks = { navController.navigate("bookmarks") },
                        onSongMoreClick = { optionsSong = it },
                    )
                }

                composable(BottomNavTab.SEARCH.route) {
                    SearchScreen(
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onOpenAlbum = { id -> navController.navigate("album/$id") },
                        onOpenArtist = { name -> navController.navigate("artist/${encodeArg(name)}") },
                        onOpenPlaylist = { id -> navController.navigate("playlist/$id") },
                        onOpenGenre = { name -> navController.navigate("genre/${encodeArg(name)}") },
                        onSongMoreClick = { optionsSong = it },
                    )
                }

                composable(BottomNavTab.LIBRARY.route) {
                    LibraryScreen(
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onOpenSettings = { navController.navigate("settings") },
                        onOpenAlbum = { id -> navController.navigate("album/$id") },
                        onOpenArtist = { name -> navController.navigate("artist/${encodeArg(name)}") },
                        onOpenPlaylist = { id -> navController.navigate("playlist/$id") },
                        onOpenGenre = { name -> navController.navigate("genre/${encodeArg(name)}") },
                        onOpenFolder = { path -> navController.navigate("folder/${encodeArg(path)}") },
                        onSongMoreClick = { optionsSong = it },
                        onBatchAddToPlaylist = { ids -> addToPlaylistSongIds = ids },
                    )
                }

                composable(
                    route = "album/{albumId}",
                    arguments = listOf(navArgument("albumId") { type = NavType.LongType }),
                ) { entry ->
                    val albumId = entry.arguments?.getLong("albumId") ?: -1L
                    AlbumDetailScreen(
                        albumId = albumId,
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onSongMoreClick = { optionsSong = it },
                    )
                }

                composable(
                    route = "artist/{artistName}",
                    arguments = listOf(navArgument("artistName") { type = NavType.StringType }),
                ) { entry ->
                    val name = decodeArg(entry.arguments?.getString("artistName").orEmpty())
                    ArtistDetailScreen(
                        artistName = name,
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onOpenAlbum = { id -> navController.navigate("album/$id") },
                        onSongMoreClick = { optionsSong = it },
                    )
                }

                composable(
                    route = "playlist/{playlistId}",
                    arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
                ) { entry ->
                    val playlistId = entry.arguments?.getString("playlistId").orEmpty()
                    PlaylistDetailScreen(
                        playlistId = playlistId,
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onSongMoreClick = { optionsSong = it },
                    )
                }

                composable(
                    route = "genre/{genreName}",
                    arguments = listOf(navArgument("genreName") { type = NavType.StringType }),
                ) { entry ->
                    val name = decodeArg(entry.arguments?.getString("genreName").orEmpty())
                    GenreDetailScreen(
                        genreName = name,
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onSongMoreClick = { optionsSong = it },
                    )
                }

                composable(
                    route = "folder/{folderPath}",
                    arguments = listOf(navArgument("folderPath") { type = NavType.StringType }),
                ) { entry ->
                    val path = decodeArg(entry.arguments?.getString("folderPath").orEmpty())
                    FolderDetailScreen(
                        folderPath = path,
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onSongMoreClick = { optionsSong = it },
                    )
                }

                composable("equalizer") {
                    EqualizerScreen(
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable("stats") {
                    StatsScreen(
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onOpenArtist = { name -> navController.navigate("artist/${encodeArg(name)}") },
                    )
                }

                composable("bookmarks") {
                    BookmarksScreen(
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        controller = controller,
                        bottomPadding = contentBottomPadding,
                        onBack = { navController.popBackStack() },
                        onOpenEqualizer = { navController.navigate("equalizer") },
                    )
                }
            }

            // Docked Floating MiniPlayer + Floating Bottom Navigation Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val currentSong = playback.currentSong
                if (currentSong != null) {
                    val frac = if (playback.durationMs > 0L) {
                        playback.positionMs.toFloat() / playback.durationMs.toFloat()
                    } else 0f
                    FloatingMiniPlayer(
                        song = currentSong,
                        isPlaying = playback.isPlaying,
                        progressFraction = frac,
                        accentScheme = activeAlbumScheme,
                        onExpand = { showNowPlaying = true },
                        onPlayPause = { controller.togglePlayPause() },
                        onNext = { controller.skipNext() },
                        onPrevious = { controller.skipPrevious() },
                        modifier = Modifier.padding(bottom = if (isTopLevelRoute) 0.dp else 18.dp),
                    )
                }

                if (isTopLevelRoute) {
                    FloatingBottomNavBar(
                        selectedTab = selectedBottomTab,
                        navBarStyle = settings.navBarStyle,
                        compactMode = settings.compactNavBar,
                        onSelectTab = { tab ->
                            if (tab.route != currentRoute) {
                                navController.navigate(tab.route) {
                                    popUpTo(BottomNavTab.HOME.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                    )
                }
            }

            // Full-Screen Now Playing Sheet Overlay
            AnimatedVisibility(
                visible = showNowPlaying && playback.currentSong != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                NowPlayingScreen(
                    controller = controller,
                    albumScheme = activeAlbumScheme,
                    onCollapse = { showNowPlaying = false },
                    onOpenLyrics = { showLyrics = true },
                    onOpenEqualizer = { navController.navigate("equalizer") },
                    onGoToArtist = { artist -> navController.navigate("artist/${encodeArg(artist)}") },
                    onSongMoreClick = { optionsSong = it },
                )
            }

            // Full-Screen Synced Lyrics Overlay
            AnimatedVisibility(
                visible = showLyrics && playback.currentSong != null,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
            ) {
                LyricsScreen(
                    controller = controller,
                    albumScheme = activeAlbumScheme,
                    onBack = { showLyrics = false },
                )
            }
        }

        // Shared Song Options Bottom Sheet
        optionsSong?.let { song ->
            SongOptionsSheet(
                song = song,
                isFavorite = song.id in favoriteIds,
                onDismiss = { optionsSong = null },
                onPlayNext = {
                    controller.playNext(song)
                    Toast.makeText(context, "Playing \"${song.title}\" next", Toast.LENGTH_SHORT).show()
                },
                onAddToQueue = {
                    controller.addToQueue(song)
                    Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                },
                onAddToPlaylist = { addToPlaylistSongIds = listOf(song.id) },
                onToggleFavorite = { controller.toggleFavorite(song.id) },
                onGoToAlbum = {
                    showNowPlaying = false
                    navController.navigate("album/${song.albumId}")
                },
                onGoToArtist = {
                    showNowPlaying = false
                    navController.navigate("artist/${encodeArg(song.artist)}")
                },
                onShowDetails = { detailsSong = song },
                onExcludeFolder = {
                    controller.toggleExcludedFolder(song.folderPath)
                    Toast.makeText(context, "Excluded folder ${song.folderName}", Toast.LENGTH_SHORT).show()
                },
            )
        }

        detailsSong?.let { song ->
            SongDetailsAndEditDialog(
                song = song,
                onDismiss = { detailsSong = null },
                onSaveOverride = { override ->
                    controller.saveSongMetadataOverride(override)
                    Toast.makeText(context, "Track details updated", Toast.LENGTH_SHORT).show()
                },
            )
        }

        addToPlaylistSongIds?.let { ids ->
            AddToPlaylistDialog(
                playlists = playlists,
                onDismiss = { addToPlaylistSongIds = null },
                onSelectPlaylist = { pl ->
                    controller.dataStore.addSongsToPlaylist(pl.id, ids)
                    Toast.makeText(context, "Added to ${pl.name}", Toast.LENGTH_SHORT).show()
                },
                onCreateNew = { name ->
                    controller.dataStore.createPlaylist(name = name, initialSongIds = ids)
                    Toast.makeText(context, "Created playlist \"$name\"", Toast.LENGTH_SHORT).show()
                },
            )
        }
    }
}

@Composable
private fun PermissionGateScreen(onRequestPermission: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }
                Text(
                    text = "Welcome to Graphium Music",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Grant audio library access so Graphium Music can discover your local tracks, albums, artwork, and synced lyrics — 100% offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text("Allow Audio Access", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

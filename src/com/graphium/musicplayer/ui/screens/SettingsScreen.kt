package com.graphium.musicplayer.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.graphium.musicplayer.data.AppSettings
import com.graphium.musicplayer.data.CollagePattern
import com.graphium.musicplayer.data.NavBarStyle
import com.graphium.musicplayer.data.PaletteStyle
import com.graphium.musicplayer.data.ThemeMode
import com.graphium.musicplayer.playback.MusicPlayerController
import com.graphium.musicplayer.ui.theme.expressiveSectionTitleStyle
import kotlin.math.roundToInt

private enum class SettingsPage(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tone: IconTone,
) {
    APPEARANCE(
        title = "Appearance",
        subtitle = "Theme, AMOLED, dynamic palette, collage & navigation bar",
        icon = Icons.Rounded.Palette,
        tone = IconTone.TERTIARY,
    ),
    PLAYBACK(
        title = "Playback",
        subtitle = "Crossfade, audio quality badge & queue memory",
        icon = Icons.Rounded.PlayCircle,
        tone = IconTone.SECONDARY,
    ),
    LYRICS(
        title = "Lyrics",
        subtitle = "Text size, screen wake & synced view preferences",
        icon = Icons.Rounded.Lyrics,
        tone = IconTone.PRIMARY,
    ),
    LIBRARY(
        title = "Library & Folders",
        subtitle = "Scan storage, short-clip filter & excluded directories",
        icon = Icons.Rounded.LibraryMusic,
        tone = IconTone.PRIMARY,
    ),
    BACKUP(
        title = "Backup & Restore",
        subtitle = "Export or restore playlists, favorites, stats & settings",
        icon = Icons.Rounded.Backup,
        tone = IconTone.TERTIARY,
    ),
    ABOUT(
        title = "About",
        subtitle = "Graphium Music version, package & open-source credits",
        icon = Icons.Rounded.Info,
        tone = IconTone.SECONDARY,
    ),
}

private enum class IconTone { PRIMARY, SECONDARY, TERTIARY }

private data class SettingsSearchEntry(
    val title: String,
    val subtitle: String,
    val keywords: String,
    val targetPage: SettingsPage?,
    val openEqualizer: Boolean = false,
)

private val AllSearchableSettings = listOf(
    SettingsSearchEntry("Theme Mode", "System, Light, or Dark appearance", "theme dark light system mode", SettingsPage.APPEARANCE),
    SettingsSearchEntry("Pure Black AMOLED", "True black surfaces for OLED displays", "amoled oled pure black dark", SettingsPage.APPEARANCE),
    SettingsSearchEntry("Dynamic Wallpaper Color", "Material You wallpaper accent colors", "wallpaper dynamic material you color", SettingsPage.APPEARANCE),
    SettingsSearchEntry("App-Wide Album Art Theme", "Tint the entire app from playing track art", "album art theme tint colors", SettingsPage.APPEARANCE),
    SettingsSearchEntry("Album Art Palette Style", "Tonal Spot, Vibrant, Expressive, Fruit Salad, Monochrome", "palette style vibrant expressive monochrome", SettingsPage.APPEARANCE),
    SettingsSearchEntry("Home Collage Pattern", "Choose the expressive shape layout on Your Mix", "collage home pattern swirl honeycomb vinyl cookie", SettingsPage.APPEARANCE),
    SettingsSearchEntry("Navigation Bar Style", "Floating pill or full-width navigation bar", "nav bar floating compact bottom", SettingsPage.APPEARANCE),
    SettingsSearchEntry("System Font", "Switch between expressive rounded and system font", "font typography rounded system", SettingsPage.APPEARANCE),
    SettingsSearchEntry("Equalizer & Audio Effects", "5-band EQ, Bass Boost, Virtualizer & Loudness", "equalizer eq bass boost surround loudness audio", null, openEqualizer = true),
    SettingsSearchEntry("Crossfade / Fade-In", "Smooth transition duration between tracks", "crossfade fade transition playback", SettingsPage.PLAYBACK),
    SettingsSearchEntry("Audio Quality Badge", "Show sample rate, bitrate, and codec on Now Playing", "quality flac bitrate khz badge codec", SettingsPage.PLAYBACK),
    SettingsSearchEntry("Remember Queue & Position", "Restore your playback queue on launch", "queue remember resume position", SettingsPage.PLAYBACK),
    SettingsSearchEntry("Keep Screen On in Lyrics", "Prevent display sleep while viewing lyrics", "lyrics screen awake keep on", SettingsPage.LYRICS),
    SettingsSearchEntry("Lyrics Text Size", "Adjust synced & static lyrics font size", "lyrics font text size", SettingsPage.LYRICS),
    SettingsSearchEntry("Hide Short Audio Clips", "Filter out ringtones and notification clips", "duration short filter ringtones library", SettingsPage.LIBRARY),
    SettingsSearchEntry("Excluded Folders", "Hide specific folders from library scans", "exclude folder hide directory", SettingsPage.LIBRARY),
    SettingsSearchEntry("Rescan Music Library", "Refresh local audio files from storage", "rescan scan refresh library", SettingsPage.LIBRARY),
    SettingsSearchEntry("Export & Restore Backup", "JSON backup for playlists, favorites, stats & settings", "backup export import restore json", SettingsPage.BACKUP),
    SettingsSearchEntry("About Graphium Music", "Package info and GPL-3.0 open-source license", "about version license gpl pixelplayer", SettingsPage.ABOUT),
)

private fun segmentedGroupShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(6.dp)
}

@Composable
private fun iconColorsFor(tone: IconTone): Pair<Color, Color> = when (tone) {
    IconTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    IconTone.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    IconTone.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
}

@Composable
fun SettingsScreen(
    controller: MusicPlayerController,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenEqualizer: () -> Unit,
) {
    val context = LocalContext.current
    val settings by controller.settings.collectAsState()
    val allFolders by controller.allFoldersRaw.collectAsState()
    val excludedFolders by controller.excludedFolders.collectAsState()
    val playlists by controller.playlists.collectAsState()
    val favorites by controller.favoriteIds.collectAsState()
    val bookmarks by controller.bookmarks.collectAsState()
    val history by controller.history.collectAsState()

    var activePage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showExcludedDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = activePage != null) {
        activePage = null
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            controller.exportBackupToUri(uri) { ok ->
                Toast.makeText(context, if (ok) "Backup exported" else "Backup export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            controller.importBackupFromUri(uri) { ok ->
                Toast.makeText(context, if (ok) "Backup restored" else "Invalid backup file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    )
                )
            ),
    ) {
        AnimatedContent(
            targetState = activePage,
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(tween(240)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(180)))
                }
            },
            label = "SettingsPageTransition",
        ) { page ->
            if (page == null) {
                SettingsHubContent(
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    statusTop = statusTop,
                    bottomPadding = bottomPadding,
                    onBack = onBack,
                    onOpenPage = { activePage = it },
                    onOpenEqualizer = onOpenEqualizer,
                )
            } else {
                SettingsCategoryDetailContent(
                    page = page,
                    settings = settings,
                    excludedCount = excludedFolders.size,
                    playlistCount = playlists.size,
                    favoriteCount = favorites.size,
                    bookmarkCount = bookmarks.size,
                    historyCount = history.size,
                    statusTop = statusTop,
                    bottomPadding = bottomPadding,
                    onBack = { activePage = null },
                    onUpdateSettings = { controller.updateSettings(it) },
                    onOpenEqualizer = onOpenEqualizer,
                    onOpenExcludedDialog = { showExcludedDialog = true },
                    onRescanLibrary = {
                        controller.refreshLibrary()
                        Toast.makeText(context, "Scanning music library...", Toast.LENGTH_SHORT).show()
                    },
                    onExportBackup = { exportBackupLauncher.launch("graphium-music-backup.json") },
                    onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                )
            }
        }
    }

    if (showExcludedDialog) {
        AlertDialog(
            onDismissRequest = { showExcludedDialog = false },
            title = { Text("Excluded Folders") },
            text = {
                if (allFolders.isEmpty()) {
                    Text("No audio folders discovered yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        allFolders.forEach { folder ->
                            val isExcluded = folder.path in excludedFolders
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { controller.toggleExcludedFolder(folder.path) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = isExcluded,
                                    onCheckedChange = { controller.toggleExcludedFolder(folder.path) },
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text(
                                        text = "${folder.songCount} files • ${folder.path}",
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
            },
            confirmButton = {
                TextButton(onClick = { showExcludedDialog = false }) { Text("Done") }
            },
        )
    }
}

@Composable
private fun SettingsHubContent(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    statusTop: Dp,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onOpenPage: (SettingsPage) -> Unit,
    onOpenEqualizer: () -> Unit,
) {
    val trimmed = searchQuery.trim()
    val filteredResults = remember(trimmed) {
        if (trimmed.isEmpty()) emptyList()
        else AllSearchableSettings.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.subtitle.contains(trimmed, ignoreCase = true) ||
                it.keywords.contains(trimmed, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = statusTop + 10.dp,
            bottom = bottomPadding + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Expressive Top Header
        item(key = "header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(44.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
                Column {
                    Text(
                        text = "Settings",
                        style = expressiveSectionTitleStyle(),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        // Docked Pill Search Bar
        item(key = "search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search settings...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (trimmed.isNotEmpty()) {
            if (filteredResults.isEmpty()) {
                item(key = "empty_search") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "No settings match \"$trimmed\"",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
            } else {
                itemsIndexed(filteredResults, key = { idx, item -> "${item.title}_$idx" }) { index, entry ->
                    val shape = segmentedGroupShape(index, filteredResults.size)
                    val icon = entry.targetPage?.icon ?: Icons.Rounded.Equalizer
                    val tone = entry.targetPage?.tone ?: IconTone.PRIMARY
                    ExpressiveHubRow(
                        title = entry.title,
                        subtitle = entry.subtitle,
                        icon = icon,
                        tone = tone,
                        shape = shape,
                        onClick = {
                            onSearchQueryChange("")
                            if (entry.openEqualizer) onOpenEqualizer()
                            else entry.targetPage?.let(onOpenPage)
                        },
                    )
                }
            }
        } else {
            // Group 1: Experience (Appearance, Playback, Equalizer, Lyrics)
            item(key = "group_experience") {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SectionLabel("EXPERIENCE")
                    ExpressiveHubRow(
                        title = SettingsPage.APPEARANCE.title,
                        subtitle = SettingsPage.APPEARANCE.subtitle,
                        icon = SettingsPage.APPEARANCE.icon,
                        tone = SettingsPage.APPEARANCE.tone,
                        shape = segmentedGroupShape(0, 4),
                        onClick = { onOpenPage(SettingsPage.APPEARANCE) },
                    )
                    ExpressiveHubRow(
                        title = SettingsPage.PLAYBACK.title,
                        subtitle = SettingsPage.PLAYBACK.subtitle,
                        icon = SettingsPage.PLAYBACK.icon,
                        tone = SettingsPage.PLAYBACK.tone,
                        shape = segmentedGroupShape(1, 4),
                        onClick = { onOpenPage(SettingsPage.PLAYBACK) },
                    )
                    ExpressiveHubRow(
                        title = "Equalizer & Effects",
                        subtitle = "5-band EQ, presets, Bass Boost, Virtualizer & Loudness",
                        icon = Icons.Rounded.Equalizer,
                        tone = IconTone.PRIMARY,
                        shape = segmentedGroupShape(2, 4),
                        onClick = onOpenEqualizer,
                    )
                    ExpressiveHubRow(
                        title = SettingsPage.LYRICS.title,
                        subtitle = SettingsPage.LYRICS.subtitle,
                        icon = SettingsPage.LYRICS.icon,
                        tone = SettingsPage.LYRICS.tone,
                        shape = segmentedGroupShape(3, 4),
                        onClick = { onOpenPage(SettingsPage.LYRICS) },
                    )
                }
            }

            // Group 2: Library & Data (Library & Folders, Backup & Restore)
            item(key = "group_library") {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SectionLabel("LIBRARY & DATA")
                    ExpressiveHubRow(
                        title = SettingsPage.LIBRARY.title,
                        subtitle = SettingsPage.LIBRARY.subtitle,
                        icon = SettingsPage.LIBRARY.icon,
                        tone = SettingsPage.LIBRARY.tone,
                        shape = segmentedGroupShape(0, 2),
                        onClick = { onOpenPage(SettingsPage.LIBRARY) },
                    )
                    ExpressiveHubRow(
                        title = SettingsPage.BACKUP.title,
                        subtitle = SettingsPage.BACKUP.subtitle,
                        icon = SettingsPage.BACKUP.icon,
                        tone = SettingsPage.BACKUP.tone,
                        shape = segmentedGroupShape(1, 2),
                        onClick = { onOpenPage(SettingsPage.BACKUP) },
                    )
                }
            }

            // Group 3: Info (About)
            item(key = "group_about") {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SectionLabel("INFO")
                    ExpressiveHubRow(
                        title = SettingsPage.ABOUT.title,
                        subtitle = SettingsPage.ABOUT.subtitle,
                        icon = SettingsPage.ABOUT.icon,
                        tone = SettingsPage.ABOUT.tone,
                        shape = segmentedGroupShape(0, 1),
                        onClick = { onOpenPage(SettingsPage.ABOUT) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryDetailContent(
    page: SettingsPage,
    settings: AppSettings,
    excludedCount: Int,
    playlistCount: Int,
    favoriteCount: Int,
    bookmarkCount: Int,
    historyCount: Int,
    statusTop: Dp,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenExcludedDialog: () -> Unit,
    onRescanLibrary: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = statusTop + 10.dp,
            bottom = bottomPadding + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "sub_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(44.dp),
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
                Column {
                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = page.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        when (page) {
            SettingsPage.APPEARANCE -> {
                // Live Palette Preview Card
                item(key = "theme_preview") {
                    ThemeLivePreviewCard(settings = settings)
                }

                // Theme Mode 3-card picker
                item(key = "theme_mode") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel("THEME MODE")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ThemeModeCard(
                                label = "System",
                                icon = Icons.Rounded.BrightnessAuto,
                                selected = settings.themeMode == ThemeMode.SYSTEM,
                                onClick = { onUpdateSettings { it.copy(themeMode = ThemeMode.SYSTEM) } },
                                modifier = Modifier.weight(1f),
                            )
                            ThemeModeCard(
                                label = "Light",
                                icon = Icons.Rounded.LightMode,
                                selected = settings.themeMode == ThemeMode.LIGHT,
                                onClick = { onUpdateSettings { it.copy(themeMode = ThemeMode.LIGHT) } },
                                modifier = Modifier.weight(1f),
                            )
                            ThemeModeCard(
                                label = "Dark",
                                icon = Icons.Rounded.DarkMode,
                                selected = settings.themeMode == ThemeMode.DARK,
                                onClick = { onUpdateSettings { it.copy(themeMode = ThemeMode.DARK) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Color toggles segmented group
                item(key = "color_toggles") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SectionLabel("COLORS & SURFACE")
                        ExpressiveSwitchRow(
                            title = "Pure Black AMOLED",
                            subtitle = "Use true #000000 surfaces for OLED panels",
                            checked = settings.amoledPureBlack,
                            shape = segmentedGroupShape(0, 3),
                            onCheckedChange = { v -> onUpdateSettings { it.copy(amoledPureBlack = v) } },
                        )
                        ExpressiveSwitchRow(
                            title = "Dynamic Wallpaper Color",
                            subtitle = "Follow Android Material You wallpaper accents",
                            checked = settings.useDynamicWallpaperColor,
                            shape = segmentedGroupShape(1, 3),
                            onCheckedChange = { v -> onUpdateSettings { it.copy(useDynamicWallpaperColor = v) } },
                        )
                        ExpressiveSwitchRow(
                            title = "App-Wide Album Art Theme",
                            subtitle = "Adapt the entire app palette to the playing track",
                            checked = settings.appWideAlbumArtTheme,
                            shape = segmentedGroupShape(2, 3),
                            onCheckedChange = { v -> onUpdateSettings { it.copy(appWideAlbumArtTheme = v) } },
                        )
                    }
                }

                // Album Art Palette Style selector
                item(key = "palette_style") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SectionLabel("ALBUM ART PALETTE STYLE")
                        PaletteStyle.entries.forEachIndexed { idx, style ->
                            ExpressiveRadioRow(
                                title = style.label,
                                subtitle = when (style) {
                                    PaletteStyle.TONAL_SPOT -> "Balanced, classic Material You harmony"
                                    PaletteStyle.VIBRANT -> "Bold, energetic accent saturation"
                                    PaletteStyle.EXPRESSIVE -> "Playful, wide-hue expressive contrast"
                                    PaletteStyle.FRUIT_SALAD -> "Playful complementary accent shifts"
                                    PaletteStyle.MONOCHROME -> "Minimal, refined grayscale tones"
                                },
                                selected = settings.paletteStyle == style,
                                shape = segmentedGroupShape(idx, PaletteStyle.entries.size),
                                onClick = { onUpdateSettings { it.copy(paletteStyle = style) } },
                            )
                        }
                    }
                }

                // Home Collage Pattern selector
                item(key = "collage_pattern") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SectionLabel("YOUR MIX COLLAGE PATTERN")
                        CollagePattern.entries.forEachIndexed { idx, pattern ->
                            ExpressiveRadioRow(
                                title = pattern.label,
                                subtitle = when (pattern) {
                                    CollagePattern.COSMIC_SWIRL -> "Tilted pill, floating circles & rounded star"
                                    CollagePattern.HONEYCOMB_GROOVE -> "Organic hexagonal rounded stars & pill"
                                    CollagePattern.VINYL_STACK -> "Cascading record discs & scalloped badge"
                                    CollagePattern.SOFT_ORBIT -> "Material expressive puffy, bun & ghost shapes"
                                    CollagePattern.SUNNY_BLOOM -> "Floral petals, clover & soft burst tiles"
                                    CollagePattern.PIXEL_COOKIE -> "Playful multi-sided cookie & pixel shapes"
                                },
                                selected = settings.collagePattern == pattern,
                                shape = segmentedGroupShape(idx, CollagePattern.entries.size),
                                onClick = { onUpdateSettings { it.copy(collagePattern = pattern) } },
                            )
                        }
                    }
                }

                // Navigation & Typography group
                item(key = "nav_typography") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SectionLabel("LAYOUT & TYPOGRAPHY")
                        ExpressiveRadioRow(
                            title = "Floating Pill Navigation Bar",
                            subtitle = "Detached rounded capsule docked above gesture bar",
                            selected = settings.navBarStyle == NavBarStyle.FLOATING,
                            shape = segmentedGroupShape(0, 4),
                            onClick = { onUpdateSettings { it.copy(navBarStyle = NavBarStyle.FLOATING) } },
                        )
                        ExpressiveRadioRow(
                            title = "Full-Width Navigation Bar",
                            subtitle = "Edge-to-edge docked bottom navigation surface",
                            selected = settings.navBarStyle == NavBarStyle.FULL_WIDTH,
                            shape = segmentedGroupShape(1, 4),
                            onClick = { onUpdateSettings { it.copy(navBarStyle = NavBarStyle.FULL_WIDTH) } },
                        )
                        ExpressiveSwitchRow(
                            title = "Compact Navigation Bar",
                            subtitle = "Hide text labels under bottom bar icons",
                            checked = settings.compactNavBar,
                            shape = segmentedGroupShape(2, 4),
                            onCheckedChange = { v -> onUpdateSettings { it.copy(compactNavBar = v) } },
                        )
                        ExpressiveSwitchRow(
                            title = "Use System Font",
                            subtitle = "Replace bundled rounded expressive font with device font",
                            checked = settings.useSystemFont,
                            shape = segmentedGroupShape(3, 4),
                            onCheckedChange = { v -> onUpdateSettings { it.copy(useSystemFont = v) } },
                        )
                    }
                }
            }

            SettingsPage.PLAYBACK -> {
                item(key = "playback_crossfade") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SectionLabel("TRANSITIONS & SOUND")
                        ExpressiveSliderCard(
                            title = "Crossfade / Fade-In",
                            valueBadge = if (settings.crossfadeDurationSec == 0) "Off" else "${settings.crossfadeDurationSec}s",
                            subtitle = "Smoothly fade volume when transitioning between tracks",
                            value = settings.crossfadeDurationSec.toFloat(),
                            range = 0f..10f,
                            steps = 9,
                            shape = segmentedGroupShape(0, 2),
                            onValueChange = { v -> onUpdateSettings { it.copy(crossfadeDurationSec = v.roundToInt()) } },
                        )
                        ExpressiveActionRow(
                            title = "Equalizer & Audio Effects",
                            subtitle = "Open 5-band EQ, Bass Boost, Virtualizer & Loudness",
                            icon = Icons.Rounded.Equalizer,
                            tone = IconTone.PRIMARY,
                            shape = segmentedGroupShape(1, 2),
                            onClick = onOpenEqualizer,
                        )
                    }
                }

                item(key = "playback_behavior") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SectionLabel("PLAYER DISPLAY & BEHAVIOR")
                        ExpressiveSwitchRow(
                            title = "Audio Quality Badge",
                            subtitle = "Show sample rate, bitrate & codec pill on Now Playing",
                            checked = settings.showAudioQualityBadge,
                            shape = segmentedGroupShape(0, 2),
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showAudioQualityBadge = v) } },
                        )
                        ExpressiveSwitchRow(
                            title = "Remember Queue & Position",
                            subtitle = "Restore your previous queue and playback position on restart",
                            checked = settings.rememberQueue,
                            shape = segmentedGroupShape(1, 2),
                            onCheckedChange = { v -> onUpdateSettings { it.copy(rememberQueue = v) } },
                        )
                    }
                }
            }

            SettingsPage.LYRICS -> {
                item(key = "lyrics_preview") {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "LIVE LYRICS PREVIEW",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Previous line fades gently behind",
                                fontSize = (settings.lyricsFontSizeSp * 0.85f).sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.45f),
                            )
                            Text(
                                text = "Active lyric line highlights clearly",
                                fontSize = settings.lyricsFontSizeSp.sp,
                                lineHeight = (settings.lyricsFontSizeSp * 1.25f).sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                item(key = "lyrics_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SectionLabel("LYRICS DISPLAY")
                        ExpressiveSliderCard(
                            title = "Lyrics Text Size",
                            valueBadge = "${settings.lyricsFontSizeSp.roundToInt()} sp",
                            subtitle = "Applies to both synced and static lyrics screens",
                            value = settings.lyricsFontSizeSp,
                            range = 16f..34f,
                            steps = 0,
                            shape = segmentedGroupShape(0, 2),
                            onValueChange = { v -> onUpdateSettings { it.copy(lyricsFontSizeSp = v.roundToInt().toFloat()) } },
                        )
                        ExpressiveSwitchRow(
                            title = "Keep Screen On",
                            subtitle = "Prevent screen sleep while reading lyrics",
                            checked = settings.keepScreenOnLyrics,
                            shape = segmentedGroupShape(1, 2),
                            onCheckedChange = { v -> onUpdateSettings { it.copy(keepScreenOnLyrics = v) } },
                        )
                    }
                }
            }

            SettingsPage.LIBRARY -> {
                item(key = "library_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SectionLabel("SCANNING & FILTERS")
                        ExpressiveSliderCard(
                            title = "Hide Short Audio Clips",
                            valueBadge = if (settings.minTrackDurationSec == 0) "Off" else "< ${settings.minTrackDurationSec}s",
                            subtitle = "Ignore short notification sounds and voice snippets",
                            value = settings.minTrackDurationSec.toFloat(),
                            range = 0f..60f,
                            steps = 11,
                            shape = segmentedGroupShape(0, 3),
                            onValueChange = { v -> onUpdateSettings { it.copy(minTrackDurationSec = v.roundToInt()) } },
                        )
                        ExpressiveActionRow(
                            title = "Excluded Folders",
                            subtitle = if (excludedCount == 0) "All audio folders included" else "$excludedCount folder(s) hidden from library",
                            icon = Icons.Rounded.FolderOff,
                            tone = IconTone.SECONDARY,
                            shape = segmentedGroupShape(1, 3),
                            onClick = onOpenExcludedDialog,
                        )
                        ExpressiveActionRow(
                            title = "Rescan Music Library",
                            subtitle = "Scan device storage for newly added audio files",
                            icon = Icons.Rounded.Refresh,
                            tone = IconTone.PRIMARY,
                            shape = segmentedGroupShape(2, 3),
                            onClick = onRescanLibrary,
                        )
                    }
                }
            }

            SettingsPage.BACKUP -> {
                item(key = "backup_summary") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Included in Backup",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BackupStatPill("$playlistCount playlists", Modifier.weight(1f))
                                BackupStatPill("$favoriteCount favorites", Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BackupStatPill("$bookmarkCount bookmarks", Modifier.weight(1f))
                                BackupStatPill("$historyCount plays", Modifier.weight(1f))
                            }
                        }
                    }
                }

                item(key = "backup_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        SectionLabel("TRANSFER")
                        ExpressiveActionRow(
                            title = "Export Backup (JSON)",
                            subtitle = "Save playlists, favorites, stats, bookmarks, lyrics, EQ & settings",
                            icon = Icons.Rounded.Backup,
                            tone = IconTone.TERTIARY,
                            shape = segmentedGroupShape(0, 2),
                            onClick = onExportBackup,
                        )
                        ExpressiveActionRow(
                            title = "Restore Backup (JSON)",
                            subtitle = "Import a previously exported Graphium Music backup file",
                            icon = Icons.Rounded.Restore,
                            tone = IconTone.PRIMARY,
                            shape = segmentedGroupShape(1, 2),
                            onClick = onImportBackup,
                        )
                    }
                }
            }

            SettingsPage.ABOUT -> {
                item(key = "about_hero") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(68.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(36.dp),
                                    )
                                }
                            }
                            Text(
                                text = "Graphium Music",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(
                                    text = "com.graphium.musicplayer",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                )
                            }
                            Text(
                                text = "100% offline expressive Material 3 music player built from source for GraphiumOS, inspired by PixelPlayerOSS and licensed under GNU GPL v3.0.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeLivePreviewCard(settings: AppSettings) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(26.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Active Palette Preview", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                Text(
                    text = settings.paletteStyle.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PaletteSwatchPill("Primary", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, Modifier.weight(1f))
                PaletteSwatchPill("Secondary", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f))
                PaletteSwatchPill("Tertiary", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PaletteSwatchPill(label: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.height(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = fg)
        }
    }
}

@Composable
private fun ThemeModeCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val border = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = bg,
        modifier = modifier
            .border(2.dp, border, RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = fg)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
        ),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 10.dp, bottom = 6.dp, top = 4.dp),
    )
}

@Composable
private fun ExpressiveHubRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tone: IconTone,
    shape: Shape,
    onClick: () -> Unit,
) {
    val (badgeBg, badgeFg) = iconColorsFor(tone)
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = badgeBg,
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = badgeFg, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExpressiveSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: Shape,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                thumbContent = {
                    Icon(
                        imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                },
            )
        }
    }
}

@Composable
private fun ExpressiveRadioRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    shape: Shape,
    onClick: () -> Unit,
) {
    val bg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    Surface(
        onClick = onClick,
        shape = shape,
        color = bg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(26.dp),
            ) {
                if (selected) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tone: IconTone,
    shape: Shape,
    onClick: () -> Unit,
) {
    val (bg, fg) = iconColorsFor(tone)
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = bg, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExpressiveSliderCard(
    title: String,
    valueBadge: String,
    subtitle: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    shape: Shape,
    onValueChange: (Float) -> Unit,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = valueBadge,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = range,
                steps = steps,
            )
        }
    }
}

@Composable
private fun BackupStatPill(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

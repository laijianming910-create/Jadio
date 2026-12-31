package com.jplayer.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.LruCache
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.widget.Toast
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val CRASH_FILE = "last_crash.txt"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashRecorder()
        requestHighRefreshRate()
        enableEdgeToEdge()
        setContent {
            JPlayerTheme {
                PlayerApp()
            }
        }
    }

    /**
     * Record the stack trace of any crash so the next launch can show it
     * (and J can copy it to M) instead of the crash vanishing silently.
     */
    private fun installCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                File(filesDir, CRASH_FILE).writeText(
                    "thread=" + thread.name + "\n" + sw.toString()
                )
            }
            if (previous != null) previous.uncaughtException(thread, error)
            else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        requestHighRefreshRate()
    }

    /**
     * Ask the system for the fastest display mode at the current resolution,
     * preferring 120 Hz or above. Some phones otherwise keep third-party
     * apps at 60 Hz even when the panel supports 120 Hz. If the device has
     * no 120 Hz mode, this simply picks its fastest mode.
     */
    private fun requestHighRefreshRate() {
        runCatching {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val current = display.mode
            val modes = display.supportedModes.toList()
            val sameResolution = modes.filter {
                it.physicalWidth == current.physicalWidth &&
                    it.physicalHeight == current.physicalHeight
            }
            val best = (sameResolution.ifEmpty { modes })
                .maxByOrNull { it.refreshRate } ?: return
            val attrs = window.attributes
            attrs.preferredDisplayModeId = best.modeId
            attrs.preferredRefreshRate = maxOf(120f, best.refreshRate)
            window.attributes = attrs
        }
    }
}

/** Follows the system light/dark setting, with Material You dynamic color on Android 12+. */
@Composable
fun JPlayerTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()
    val context = LocalContext.current
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}

enum class PlayMode(val label: String, val icon: ImageVector) {
    SHUFFLE("随机播放", Icons.Filled.Shuffle),
    LIST_LOOP("列表循环", Icons.Filled.Repeat),
    SINGLE("单曲循环", Icons.Filled.RepeatOne);

    // Tap order: shuffle -> list loop -> single loop -> shuffle ...
    fun next(): PlayMode = when (this) {
        SHUFFLE -> LIST_LOOP
        LIST_LOOP -> SINGLE
        SINGLE -> SHUFFLE
    }
}

private fun applyMode(controller: MediaController, mode: PlayMode) {
    controller.repeatMode = when (mode) {
        PlayMode.LIST_LOOP, PlayMode.SHUFFLE -> Player.REPEAT_MODE_ALL
        PlayMode.SINGLE -> Player.REPEAT_MODE_ONE
    }
    controller.shuffleModeEnabled = mode == PlayMode.SHUFFLE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PlayerApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lastCrash by remember {
        mutableStateOf(
            runCatching {
                File(context.filesDir, CRASH_FILE)
                    .takeIf { it.exists() }?.readText()?.take(4000)
            }.getOrNull()
        )
    }
    val clipboard = LocalClipboardManager.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    // ---- Playlists ----
    val playlists = remember {
        mutableStateListOf<Playlist>().apply { addAll(PlaylistStore.load(context)) }
    }
    var selectedId by rememberSaveable {
        mutableStateOf(
            prefs.getString("selectedPlaylistId", null)
                ?.takeIf { id -> playlists.any { it.id == id } }
                ?: playlists.firstOrNull()?.id ?: ""
        )
    }
    LaunchedEffect(selectedId) {
        if (selectedId.isNotEmpty()) {
            prefs.edit().putString("selectedPlaylistId", selectedId).apply()
        }
    }
    var version by remember { mutableIntStateOf(0) } // bump to recompose after in-place edits
    val selected = playlists.firstOrNull { it.id == selectedId } ?: playlists.firstOrNull()
    @Suppress("UNUSED_EXPRESSION") version // read so mutations below refresh the UI

    var persistJob by remember { mutableStateOf<Job?>(null) }
    fun persist() {
        version++
        // Snapshot now, write off the main thread after a short debounce so
        // rapid add/remove while organizing never stalls or crashes the UI.
        val snapshot = playlists.map { pl ->
            Playlist(
                id = pl.id,
                name = pl.name,
                songs = mutableStateListOf<Song>().apply { addAll(pl.songs) },
                folderUris = pl.folderUris.toMutableList(),
                usageCount = pl.usageCount
            )
        }
        persistJob?.cancel()
        persistJob = scope.launch {
            delay(250)
            withContext(Dispatchers.IO) {
                runCatching { PlaylistStore.save(context, snapshot) }
            }
        }
    }

    // ---- Playback state (polled from the controller) ----
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentMediaId by remember { mutableStateOf<String?>(null) }
    var currentTitle by remember { mutableStateOf<String?>(null) }
    var currentArtist by remember { mutableStateOf<String?>(null) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var mode by rememberSaveable {
        mutableStateOf(
            runCatching { PlayMode.valueOf(prefs.getString("mode", null) ?: "") }
                .getOrDefault(PlayMode.SHUFFLE)
        )
    }
    val sleepRemainingMs by PlaybackService.sleepRemainingMs.collectAsState()
    val stopAfterCurrent by PlaybackService.stopAfterCurrent.collectAsState()
    var tab by rememberSaveable { mutableStateOf("playlists") }
    var playingPlaylistId by rememberSaveable { mutableStateOf("") }
    var locateTick by remember { mutableIntStateOf(0) }
    var handledLocateTick by remember { mutableIntStateOf(0) }
    var addToPlaylistsSong by remember { mutableStateOf<Song?>(null) }
    var songMenuSong by remember { mutableStateOf<Song?>(null) }
    var showImportMenu by remember { mutableStateOf(false) }
    val songListState = rememberLazyListState()

    DisposableEffect(Unit) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            { runCatching { controller = future.get() } },
            ContextCompat.getMainExecutor(context)
        )
        onDispose { MediaController.releaseFuture(future) }
    }

    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        if (c.mediaItemCount > 0) {
            // Reconnecting to playback already in progress: adopt its mode.
            mode = when {
                c.shuffleModeEnabled -> PlayMode.SHUFFLE
                c.repeatMode == Player.REPEAT_MODE_ONE -> PlayMode.SINGLE
                else -> PlayMode.LIST_LOOP
            }
        } else {
            applyMode(c, mode)
        }
        val errorListener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(
                    context,
                    "这首歌播放失败，可能是文件已被移动或删除；刷新歌单或重新导入试试",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        c.addListener(errorListener)
        try {
        while (true) {
            isPlaying = c.isPlaying
            currentMediaId = c.currentMediaItem?.mediaId
            currentTitle = c.currentMediaItem?.mediaMetadata?.title?.toString()
            currentArtist = c.currentMediaItem?.mediaMetadata?.artist?.toString()
            positionMs = c.currentPosition.coerceAtLeast(0L)
            durationMs = if (c.duration > 0) c.duration else 0L
            delay(500)
        }
        } finally {
            c.removeListener(errorListener)
        }
    }

    // Notification permission (Android 13+) so the playback notification can show.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // ---- Import local music via the system file picker (no storage permission needed) ----
    var isImporting by remember { mutableStateOf(false) }
    var importTargetId by remember { mutableStateOf("") }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val targetId = importTargetId
        isImporting = true
        scope.launch {
            val songs = withContext(Dispatchers.IO) { uris.map { extractSong(context, it) } }
            val target = playlists.firstOrNull { it.id == targetId } ?: selected
            if (target != null) {
                val existing = target.songs.map { it.uri }.toSet()
                val added = songs.filter { it.uri !in existing }
                target.songs.addAll(added)
                persist()
                Toast.makeText(
                    context,
                    if (added.isEmpty()) "这些歌已经在歌单里了"
                    else "已导入 ${added.size} 首到「${target.name}」",
                    Toast.LENGTH_SHORT
                ).show()
            }
            isImporting = false
        }
    }

    // ---- Import a whole folder; the folder stays bound to the playlist so
    //      "刷新" can re-scan it later and sync added/removed files. ----
    var folderTargetId by remember { mutableStateOf("") }
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri == null) return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            // Without persistable permission the folder can still be scanned now,
            // but refresh may fail after a reboot.
        }
        val targetId = folderTargetId
        isImporting = true
        scope.launch {
            val scanned = withContext(Dispatchers.IO) { scanFolder(context, treeUri) }
            val target = playlists.firstOrNull { it.id == targetId } ?: selected
            if (target == null || scanned == null) {
                Toast.makeText(context, "这个文件夹读不了，换一个试试", Toast.LENGTH_SHORT).show()
            } else {
                if (treeUri.toString() !in target.folderUris) {
                    target.folderUris.add(treeUri.toString())
                }
                val existing = target.songs.map { it.uri }.toSet()
                val added = scanned.filter { it.uri !in existing }
                // Tag already-present copies as coming from this folder so
                // refresh can remove them if the file disappears.
                for (i in target.songs.indices) {
                    val song = target.songs[i]
                    val match = scanned.firstOrNull { it.uri == song.uri }
                    if (match != null) {
                        target.songs[i] = song.copy(
                            sourceFolderUri = song.sourceFolderUri ?: treeUri.toString()
                        )
                    }
                }
                target.songs.addAll(added)
                persist()
                Toast.makeText(
                    context,
                    if (added.isEmpty()) "文件夹里没有新的歌（共 ${scanned.size} 首）"
                    else "已从文件夹导入 ${added.size} 首到「${target.name}」",
                    Toast.LENGTH_SHORT
                ).show()
            }
            isImporting = false
        }
    }

    fun refreshPlaylist(playlist: Playlist) {
        if (playlist.folderUris.isEmpty()) {
            Toast.makeText(
                context,
                "这个歌单还没绑定文件夹，先选一个文件夹，以后就能一键刷新",
                Toast.LENGTH_LONG
            ).show()
            folderTargetId = playlist.id
            folderLauncher.launch(null)
            return
        }
        isImporting = true
        scope.launch {
            // folderUri -> scanned songs, or null if that folder could not be read
            // (in that case its songs are kept untouched).
            val results = withContext(Dispatchers.IO) {
                playlist.folderUris.associateWith { folder ->
                    scanFolder(context, Uri.parse(folder))
                }
            }
            var addedCount = 0
            var removedCount = 0
            var failedCount = 0
            for ((folder, scanned) in results) {
                if (scanned == null) {
                    failedCount++
                    continue
                }
                val scannedUris = scanned.map { it.uri }.toSet()
                val before = playlist.songs.size
                playlist.songs.removeAll {
                    it.sourceFolderUri == folder && it.uri !in scannedUris
                }
                removedCount += before - playlist.songs.size
                val existing = playlist.songs.map { it.uri }.toSet()
                val added = scanned.filter { it.uri !in existing }
                playlist.songs.addAll(added)
                addedCount += added.size
            }
            persist()
            isImporting = false
            Toast.makeText(
                context,
                buildString {
                    append("刷新完成：新增 $addedCount 首，移除 $removedCount 首")
                    if (failedCount > 0) append("；$failedCount 个文件夹读不了，已保留原歌曲")
                },
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun playSongs(songs: List<Song>, index: Int) {
        val c = controller
        if (c == null) {
            Toast.makeText(context, "播放器还在初始化，稍等一下", Toast.LENGTH_SHORT).show()
            return
        }
        val song = songs.getOrNull(index) ?: return
        if (currentMediaId == song.uri && c.mediaItemCount > 0 &&
            (c.playbackState == Player.STATE_READY ||
                c.playbackState == Player.STATE_BUFFERING)
        ) {
            if (c.isPlaying) c.pause() else c.play()
            return
        }
        val items = songs.map { s ->
            MediaItem.Builder()
                .setMediaId(s.uri)
                .setUri(s.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(s.title)
                        .setArtist(s.artist)
                        .build()
                )
                .build()
        }
        c.setMediaItems(items, index, 0L)
        applyMode(c, mode)
        c.prepare()
        c.play()
    }

    fun playFrom(playlist: Playlist, index: Int) {
        playingPlaylistId = playlist.id
        playlist.usageCount++
        persist()
        playSongs(playlist.songs, index)
    }

    fun currentSong(): Song? =
        playlists.asSequence().flatMap { it.songs.asSequence() }
            .firstOrNull { it.uri == currentMediaId }

    fun locateCurrent() {
        val uri = currentMediaId
        if (uri == null) {
            Toast.makeText(context, "还没有正在播放的歌", Toast.LENGTH_SHORT).show()
            return
        }
        tab = "playlists"
        if (selected?.songs?.none { it.uri == uri } != false) {
            playlists.firstOrNull { pl -> pl.songs.any { it.uri == uri } }
                ?.let { selectedId = it.id }
        }
        locateTick++
    }

    fun deleteCurrentFromPlaylist() {
        val uri = currentMediaId ?: return
        val target = playlists.firstOrNull { it.id == playingPlaylistId }
            ?.takeIf { pl -> pl.songs.any { it.uri == uri } }
            ?: selected?.takeIf { pl -> pl.songs.any { it.uri == uri } }
        if (target == null) {
            Toast.makeText(context, "当前歌单里没有这首歌", Toast.LENGTH_SHORT).show()
            return
        }
        target.songs.removeAll { it.uri == uri }
        persist()
        Toast.makeText(context, "已从「${target.name}」删除这首歌", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(locateTick, selectedId) {
        if (locateTick == 0 || locateTick == handledLocateTick) return@LaunchedEffect
        val index = selected?.songs?.indexOfFirst { it.uri == currentMediaId } ?: -1
        if (index >= 0) {
            handledLocateTick = locateTick
            runCatching {
                songListState.animateScrollToItem(index, scrollOffset = -240)
            }
        }
    }

    // ---- Dialogs ----
    var showNewPlaylist by remember { mutableStateOf(false) }
    var showDeletePlaylist by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var pickerTargetId by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Jadio",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )
        },
        bottomBar = {
            PlayerBar(
                title = currentTitle,
                artist = currentArtist,
                artworkUri = currentMediaId,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                mode = mode,
                sleepRemainingMs = sleepRemainingMs,
                stopAfterCurrent = stopAfterCurrent,
                onSeek = { controller?.seekTo(it) },
                onPlayPause = {
                    val c = controller ?: return@PlayerBar
                    if (c.mediaItemCount == 0) {
                        val pl = selected
                        if (pl != null && pl.songs.isNotEmpty()) playFrom(pl, 0)
                    } else if (c.isPlaying) c.pause() else c.play()
                },
                onPrevious = { controller?.seekToPreviousMediaItem() },
                onNext = { controller?.seekToNextMediaItem() },
                onModeClick = {
                    mode = mode.next()
                    prefs.edit().putString("mode", mode.name).apply()
                    controller?.let { applyMode(it, mode) }
                    Toast.makeText(context, mode.label, Toast.LENGTH_SHORT).show()
                },
                onTimerClick = { showTimer = true },
                onLocateClick = { locateCurrent() },
                onDeleteCurrentClick = { deleteCurrentFromPlaylist() },
                onAddCurrentClick = {
                    val song = currentSong()
                    if (song == null) {
                        Toast.makeText(context, "还没有正在播放的歌", Toast.LENGTH_SHORT).show()
                    } else {
                        addToPlaylistsSong = song
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = tab == "playlists",
                    onClick = { tab = "playlists" },
                    label = { Text("歌单") }
                )
                FilterChip(
                    selected = tab == "artists",
                    onClick = { tab = "artists" },
                    label = { Text("歌手") },
                    leadingIcon = {
                        Icon(Icons.Filled.Person, contentDescription = null, Modifier.size(18.dp))
                    }
                )
            }

            if (tab == "artists") {
                ArtistBrowser(
                    playlists = playlists,
                    currentMediaId = currentMediaId,
                    onPlaySongs = { songs, index -> playSongs(songs, index) }
                )
            } else {
            // Playlist selector, most-used first. Delete-playlist and the
            // import menu sit fixed at the right end of the same row.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        playlists.sortedWith(
                            compareByDescending<Playlist> { it.usageCount }
                                .thenBy { it.name.lowercase() }
                        ),
                        key = { it.id }
                    ) { playlist ->
                        FilterChip(
                            selected = playlist.id == selected?.id,
                            onClick = {
                                selectedId = playlist.id
                                playlist.usageCount++
                                persist()
                            },
                            label = { Text("${playlist.name} · ${playlist.songs.size}") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showNewPlaylist = true },
                            label = { Text("新建歌单") },
                            leadingIcon = {
                                Icon(Icons.Filled.Add, contentDescription = null, Modifier.size(18.dp))
                            }
                        )
                    }
                }
                IconButton(onClick = { showDeletePlaylist = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "删除歌单")
                }
                Box {
                    IconButton(onClick = { showImportMenu = true }) {
                        Icon(Icons.Filled.FileUpload, contentDescription = "导入和刷新")
                    }
                    DropdownMenu(
                        expanded = showImportMenu,
                        onDismissRequest = { showImportMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("导入文件") },
                            leadingIcon = { Icon(Icons.Filled.LibraryMusic, contentDescription = null) },
                            enabled = !isImporting && selected != null,
                            onClick = {
                                showImportMenu = false
                                selected?.let {
                                    importTargetId = it.id
                                    importLauncher.launch(arrayOf("audio/*"))
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("导入文件夹") },
                            leadingIcon = { Icon(Icons.Filled.FolderOpen, contentDescription = null) },
                            enabled = !isImporting && selected != null,
                            onClick = {
                                showImportMenu = false
                                selected?.let {
                                    folderTargetId = it.id
                                    folderLauncher.launch(null)
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("刷新") },
                            leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                            enabled = !isImporting && selected != null,
                            onClick = {
                                showImportMenu = false
                                selected?.let { refreshPlaylist(it) }
                            }
                        )
                    }
                }
            }

            if (selected != null) {
                if (isImporting) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "正在扫描，请稍等…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (selected.songs.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "这个歌单还是空的",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "点右上角导入图标整夹导入，或点右下角图标从已有歌曲里选",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = songListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 88.dp)
                        ) {
                            itemsIndexed(selected.songs, key = { _, song -> song.uri }) { index, song ->
                                val isCurrent = song.uri == currentMediaId
                                Box {
                                    ListItem(
                                        headlineContent = {
                                            Text(
                                                song.title,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        supportingContent = {
                                            Text(
                                                "${song.artist} · ${formatDuration(song.durationMs)}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        leadingContent = {
                                            Box(contentAlignment = Alignment.Center) {
                                                ArtworkThumb(song.uri, size = 48.dp)
                                                if (isCurrent && isPlaying) {
                                                    Icon(
                                                        Icons.Filled.GraphicEq,
                                                        contentDescription = "正在播放",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier
                                                            .size(22.dp)
                                                            .background(
                                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                                                                RoundedCornerShape(6.dp)
                                                            )
                                                            .padding(2.dp)
                                                    )
                                                }
                                            }
                                        },
                                        colors = ListItemDefaults.colors(
                                            containerColor = if (isCurrent)
                                                MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surface
                                        ),
                                        modifier = Modifier.combinedClickable(
                                            onClick = { playFrom(selected, index) },
                                            onLongClick = { songMenuSong = song }
                                        )
                                    )
                                }
                            }
                        }
                        Box(Modifier.align(Alignment.Center)) {
                            DropdownMenu(
                                expanded = songMenuSong != null,
                                onDismissRequest = { songMenuSong = null }
                            ) {
                                val menuSong = songMenuSong
                                DropdownMenuItem(
                                    text = { Text("播放") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    },
                                    onClick = {
                                        songMenuSong = null
                                        if (menuSong != null) {
                                            val at = selected.songs.indexOfFirst {
                                                it.uri == menuSong.uri
                                            }
                                            if (at >= 0) playFrom(selected, at)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("加入其他歌单") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.AutoMirrored.Filled.PlaylistAdd,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        songMenuSong = null
                                        addToPlaylistsSong = menuSong
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("从歌单移除") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Delete, contentDescription = null)
                                    },
                                    onClick = {
                                        songMenuSong = null
                                        if (menuSong != null) {
                                            val playlist = selected
                                            // Let the menu finish closing before
                                            // the row leaves the list.
                                            scope.launch {
                                                delay(250)
                                                playlist.songs.removeAll {
                                                    it.uri == menuSong.uri
                                                }
                                                persist()
                                            }
                                        }
                                    }
                                )
                            }
                        }
                        // Pick from existing songs: floating icon at the
                        // right side, where the blue circle was marked.
                        FilledIconButton(
                            onClick = {
                                pickerTargetId = selected.id
                                showPicker = true
                            },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp, bottom = 20.dp)
                                .size(52.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.PlaylistAdd,
                                contentDescription = "从已有歌曲选",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (showNewPlaylist) {
        NameDialog(
            title = "新建歌单",
            initial = "",
            confirmLabel = "创建",
            onDismiss = { showNewPlaylist = false },
            onConfirm = { name ->
                val playlist = Playlist(name = name)
                playlists.add(playlist)
                selectedId = playlist.id
                persist()
                showNewPlaylist = false
                // Straight into picking from songs already in other playlists,
                // so a new playlist doesn't need re-importing files.
                pickerTargetId = playlist.id
                showPicker = true
            }
        )
    }

    if (showDeletePlaylist && selected != null) {
        AlertDialog(
            onDismissRequest = { showDeletePlaylist = false },
            title = { Text("删除歌单「${selected.name}」？") },
            text = { Text("只会删除这个歌单列表，手机里的音乐文件不会被删。") },
            confirmButton = {
                TextButton(onClick = {
                    playlists.remove(selected)
                    if (playlists.isEmpty()) playlists.add(Playlist(name = "我的音乐"))
                    selectedId = playlists.first().id
                    persist()
                    showDeletePlaylist = false
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePlaylist = false }) { Text("取消") }
            }
        )
    }

    if (showTimer) {
        SleepTimerDialog(
            remainingMs = sleepRemainingMs,
            stopAfterCurrent = stopAfterCurrent,
            onStopAfterCurrent = {
                context.startService(
                    Intent(context, PlaybackService::class.java)
                        .setAction(PlaybackService.ACTION_STOP_AFTER_CURRENT)
                )
                Toast.makeText(
                    context,
                    if (stopAfterCurrent) "已取消「播完本首停止」" else "播完当前这首就停",
                    Toast.LENGTH_SHORT
                ).show()
                showTimer = false
            },
            onDismiss = { showTimer = false },
            onPick = { minutes ->
                context.startService(
                    Intent(context, PlaybackService::class.java)
                        .setAction(PlaybackService.ACTION_SET_SLEEP_TIMER)
                        .putExtra(PlaybackService.EXTRA_MINUTES, minutes)
                )
                Toast.makeText(context, "$minutes 分钟后停止播放", Toast.LENGTH_SHORT).show()
                showTimer = false
            },
            onCancelTimer = {
                context.startService(
                    Intent(context, PlaybackService::class.java)
                        .setAction(PlaybackService.ACTION_CANCEL_SLEEP_TIMER)
                )
                Toast.makeText(context, "已取消定时", Toast.LENGTH_SHORT).show()
                showTimer = false
            }
        )
    }

    lastCrash?.let { crash ->
        AlertDialog(
            onDismissRequest = {
                runCatching { File(context.filesDir, CRASH_FILE).delete() }
                lastCrash = null
            },
            title = { Text("上次闪退记录") },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "点「复制」发给 M，就能定位闪退原因。",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(crash, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(crash))
                    runCatching { File(context.filesDir, CRASH_FILE).delete() }
                    lastCrash = null
                    Toast.makeText(context, "已复制，粘贴发给 M 就行", Toast.LENGTH_SHORT).show()
                }) { Text("复制") }
            },
            dismissButton = {
                TextButton(onClick = {
                    runCatching { File(context.filesDir, CRASH_FILE).delete() }
                    lastCrash = null
                }) { Text("关闭") }
            }
        )
    }

    addToPlaylistsSong?.let { song ->
        AddToPlaylistsDialog(
            song = song,
            playlists = playlists,
            onDismiss = { addToPlaylistsSong = null },
            onConfirm = { targets ->
                var added = 0
                targets.forEach { target ->
                    if (target.songs.none { it.uri == song.uri }) {
                        target.songs.add(song.copy(sourceFolderUri = null))
                        added++
                    }
                }
                if (added > 0) persist()
                addToPlaylistsSong = null
                Toast.makeText(
                    context,
                    if (added > 0) "已加入 $added 个歌单" else "已经在这些歌单里了",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    if (showPicker) {
        val target = playlists.firstOrNull { it.id == pickerTargetId } ?: selected
        if (target != null) {
            // Every song already imported anywhere, deduplicated, with the
            // playlists it currently belongs to.
            val library = playlists
                .flatMap { pl -> pl.songs.map { song -> song to pl.name } }
                .groupBy { it.first.uri }
                .map { (_, entries) ->
                    entries.first().first to entries.map { it.second }.distinct().joinToString("、")
                }
                .sortedBy { it.first.title.lowercase() }
            SongPickerDialog(
                library = library,
                existingUris = target.songs.map { it.uri }.toSet(),
                targetName = target.name,
                onDismiss = { showPicker = false },
                onConfirm = { picked ->
                    val existing = target.songs.map { it.uri }.toSet()
                    val added = picked
                        .filter { it.uri !in existing }
                        .map { it.copy(sourceFolderUri = null) }
                    target.songs.addAll(added)
                    persist()
                    showPicker = false
                    Toast.makeText(
                        context,
                        "已添加 ${added.size} 首到「${target.name}」",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }

}

@Composable
private fun AddToPlaylistsDialog(
    song: Song,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onConfirm: (List<Playlist>) -> Unit
) {
    val picked = remember(song.uri) { mutableStateListOf<String>() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("加入其他歌单") },
        text = {
            Column {
                Text(
                    "「${song.title}」加入到：",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.height(320.dp)) {
                    items(playlists, key = { it.id }) { playlist ->
                        val alreadyIn = playlist.songs.any { it.uri == song.uri }
                        val checked = alreadyIn || playlist.id in picked
                        ListItem(
                            headlineContent = {
                                Text(
                                    playlist.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            supportingContent = {
                                Text(
                                    if (alreadyIn) "已在歌单 · ${playlist.songs.size} 首"
                                    else "${playlist.songs.size} 首"
                                )
                            },
                            leadingContent = {
                                Checkbox(
                                    checked = checked,
                                    enabled = !alreadyIn,
                                    onCheckedChange = { on ->
                                        if (on) picked.add(playlist.id)
                                        else picked.remove(playlist.id)
                                    }
                                )
                            },
                            modifier = Modifier.clickable(enabled = !alreadyIn) {
                                if (playlist.id in picked) picked.remove(playlist.id)
                                else picked.add(playlist.id)
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(playlists.filter { it.id in picked }) },
                enabled = picked.isNotEmpty()
            ) { Text("加入") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun PlayerBar(
    title: String?,
    artist: String?,
    artworkUri: String?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    mode: PlayMode,
    sleepRemainingMs: Long?,
    stopAfterCurrent: Boolean,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onModeClick: () -> Unit,
    onTimerClick: () -> Unit,
    onLocateClick: () -> Unit,
    onDeleteCurrentClick: () -> Unit,
    onAddCurrentClick: () -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var sliderPos by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(positionMs) {
        if (!dragging) sliderPos = positionMs.toFloat()
    }

    Surface(tonalElevation = 3.dp, shadowElevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArtworkThumb(artworkUri, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title ?: "选一首歌开始播放",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        artist ?: "导入本地音乐后，点歌曲即可播放",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onLocateClick) {
                    Icon(
                        Icons.Filled.MyLocation,
                        contentDescription = "定位正在播放的歌曲",
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = onDeleteCurrentClick) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "从歌单删除这首歌",
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = onAddCurrentClick) {
                    Icon(
                        Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = "加入其他歌单",
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatDuration(positionMs), style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = sliderPos.coerceIn(0f, durationMs.coerceAtLeast(1L).toFloat()),
                    onValueChange = {
                        dragging = true
                        sliderPos = it
                    },
                    onValueChangeFinished = {
                        onSeek(sliderPos.toLong())
                        dragging = false
                    },
                    valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                    enabled = durationMs > 0,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
                Text(formatDuration(durationMs), style = MaterialTheme.typography.labelSmall)
            }
            // Symmetric: mode icon on the left, transport exactly in the
            // middle, sleep-timer icon on the right.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    IconButton(onClick = onModeClick) {
                        Icon(
                            mode.icon,
                            contentDescription = mode.label,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevious) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "上一首", Modifier.size(32.dp))
                    }
                    FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(56.dp)) {
                        Icon(
                            if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "暂停" else "播放",
                            Modifier.size(32.dp)
                        )
                    }
                    IconButton(onClick = onNext) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "下一首", Modifier.size(32.dp))
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val remaining = sleepRemainingMs
                        if (remaining != null) {
                            Text(
                                formatDuration(remaining),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else if (stopAfterCurrent) {
                            Text(
                                "本首后停",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onTimerClick) {
                            Icon(
                                Icons.Filled.Bedtime,
                                contentDescription = "定时停止",
                                modifier = Modifier.size(26.dp),
                                tint = if (sleepRemainingMs != null || stopAfterCurrent)
                                    MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Bounded in-memory cover cache. Fast scrolling through a big playlist used
 * to decode covers with unlimited parallelism and cache every bitmap forever,
 * which could exhaust memory and crash the app while organizing playlists.
 */
private object ArtworkCache {
    // ~24 MB of thumbnails.
    val bitmaps = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    val noArtwork = mutableSetOf<String>()
    val decodePermits = Semaphore(3)
}

private suspend fun loadArtwork(context: Context, uri: String): Bitmap? {
    ArtworkCache.bitmaps.get(uri)?.let { return it }
    if (synchronized(ArtworkCache.noArtwork) { uri in ArtworkCache.noArtwork }) return null
    return ArtworkCache.decodePermits.withPermit {
        // Another row may have loaded it while we waited for a permit.
        ArtworkCache.bitmaps.get(uri)?.let { return@withPermit it }
        loadArtworkBlocking(context, uri)
    }
}

private fun loadArtworkBlocking(context: Context, uri: String): Bitmap? {
    var bitmap: Bitmap? = null
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, Uri.parse(uri))
        val bytes = retriever.embeddedPicture
        if (bytes != null && bytes.size <= 8 * 1024 * 1024) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            // Sample by the larger side so a very wide/tall cover can
            // never decode at full size and exhaust memory.
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 192) {
                sample *= 2
            }
            bitmap = BitmapFactory.decodeByteArray(
                bytes, 0, bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }
    } catch (e: Throwable) {
        bitmap = null
    } finally {
        runCatching { retriever.release() }
    }
    if (bitmap != null) {
        ArtworkCache.bitmaps.put(uri, bitmap)
    } else {
        synchronized(ArtworkCache.noArtwork) {
            if (ArtworkCache.noArtwork.size > 512) ArtworkCache.noArtwork.clear()
            ArtworkCache.noArtwork.add(uri)
        }
    }
    return bitmap
}

@Composable
private fun ArtworkThumb(uri: String?, size: Dp) {
    val context = LocalContext.current
    var bitmap by remember(uri) {
        mutableStateOf(uri?.let { ArtworkCache.bitmaps.get(it) })
    }
    LaunchedEffect(uri) {
        if (uri != null && bitmap == null) {
            bitmap = withContext(Dispatchers.IO) { loadArtwork(context, uri) }
        }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "封面",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(size * 0.45f)
            )
        }
    }
}

@Composable
private fun ArtistBrowser(
    playlists: List<Playlist>,
    currentMediaId: String?,
    onPlaySongs: (List<Song>, Int) -> Unit
) {
    var selectedArtist by rememberSaveable { mutableStateOf<String?>(null) }
    val library = playlists.flatMap { it.songs }.distinctBy { it.uri }
    val byArtist = library.groupBy { it.artist.ifBlank { "未知艺术家" } }
    val artists = byArtist.keys.sortedWith(
        compareBy({ it == "未知艺术家" }, { it.lowercase() })
    )

    if (library.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Filled.Person,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text("还没有歌曲", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "先到「歌单」里导入文件夹，这里会按歌手自动分类",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val artist = selectedArtist
    if (artist == null) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(artists, key = { it }) { name ->
                val songs = byArtist[name].orEmpty()
                ListItem(
                    headlineContent = {
                        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    supportingContent = {
                        Text("${songs.size} 首 · ${formatDuration(songs.sumOf { it.durationMs })}")
                    },
                    leadingContent = { ArtworkThumb(songs.firstOrNull()?.uri, size = 48.dp) },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onPlaySongs(songs, 0) }) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "播放 $name")
                            }
                            Icon(
                                Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    modifier = Modifier.clickable { selectedArtist = name }
                )
            }
        }
    } else {
        val songs = byArtist[artist].orEmpty()
            .sortedBy { it.title.lowercase() }
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selectedArtist = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回歌手列表")
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        artist,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${songs.size} 首",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = { onPlaySongs(songs, 0) }, enabled = songs.isNotEmpty()) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("播放全部")
                }
            }
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(songs, key = { _, song -> song.uri }) { index, song ->
                    val isCurrent = song.uri == currentMediaId
                    ListItem(
                        headlineContent = {
                            Text(
                                song.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        supportingContent = { Text(formatDuration(song.durationMs)) },
                        leadingContent = { ArtworkThumb(song.uri, size = 48.dp) },
                        colors = ListItemDefaults.colors(
                            containerColor = if (isCurrent)
                                MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.clickable { onPlaySongs(songs, index) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SongPickerDialog(
    library: List<Pair<Song, String>>,
    existingUris: Set<String>,
    targetName: String,
    onDismiss: () -> Unit,
    onConfirm: (List<Song>) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val picked = remember { mutableStateListOf<String>() }
    val filtered = library.filter { (song, from) ->
        query.isBlank() ||
            song.title.contains(query, ignoreCase = true) ||
            song.artist.contains(query, ignoreCase = true) ||
            from.contains(query, ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("从已有歌曲选") },
        text = {
            Column {
                Text(
                    "勾选要加到「$targetName」的歌，不用重新导入文件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("搜索歌名 / 歌手 / 歌单") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        filtered.forEach { (song, _) ->
                            if (song.uri !in existingUris && song.uri !in picked) {
                                picked.add(song.uri)
                            }
                        }
                    }) { Text("全选") }
                    TextButton(onClick = { picked.clear() }) { Text("清空") }
                    Text(
                        "已选 ${picked.size} 首",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (library.isEmpty()) {
                    Text(
                        "还没有已导入的歌曲。先用「导入文件」或「导入文件夹」加一些歌进来，之后新建歌单就能直接从这里选了。",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(Modifier.height(360.dp)) {
                        items(filtered, key = { it.first.uri }) { (song, from) ->
                            val alreadyIn = song.uri in existingUris
                            val checked = alreadyIn || song.uri in picked
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !alreadyIn) {
                                        if (song.uri in picked) picked.remove(song.uri)
                                        else picked.add(song.uri)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = if (alreadyIn) null else { isChecked ->
                                        if (isChecked) picked.add(song.uri)
                                        else picked.remove(song.uri)
                                    }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        song.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        if (alreadyIn) "${song.artist} · 已在歌单里"
                                        else "${song.artist} · 来自「$from」",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(library.map { it.first }.filter { it.uri in picked })
                },
                enabled = picked.isNotEmpty()
            ) { Text("添加 ${picked.size} 首") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("歌单名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text.trim()) },
                enabled = text.isNotBlank()
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun SleepTimerDialog(
    remainingMs: Long?,
    stopAfterCurrent: Boolean,
    onStopAfterCurrent: () -> Unit,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
    onCancelTimer: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("定时停止") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (remainingMs != null) {
                    Text("还剩 ${formatDuration(remainingMs)} 停止播放")
                }
                if (stopAfterCurrent) {
                    Text("已设定：播完当前这首就停")
                }
                OutlinedButton(
                    onClick = onStopAfterCurrent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (stopAfterCurrent) "取消「播完本首停止」" else "播完当前这首再停")
                }
                Text(
                    "到时间会自动暂停，最后 10 秒声音会慢慢变小。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(10, 15, 30, 45, 60, 90).forEach { minutes ->
                    OutlinedButton(
                        onClick = { onPick(minutes) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (minutes == 30) "30 分钟（睡前常用）" else "$minutes 分钟")
                    }
                }
                if (remainingMs != null) {
                    TextButton(onClick = onCancelTimer, modifier = Modifier.fillMaxWidth()) {
                        Text("取消定时")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

/** Reads title/artist/duration from a picked file and keeps long-term read access to it. */
private fun extractSong(
    context: Context,
    uri: Uri,
    sourceFolderUri: String? = null
): Song {
    if (sourceFolderUri == null) try {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    } catch (e: SecurityException) {
        // Some providers don't offer persistable permission; playback may
        // stop working after a reboot for those files.
    }

    var title: String? = null
    var artist: String? = null
    var durationMs = 0L
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
        artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
        durationMs = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
    } catch (e: Exception) {
        // Fall back to the file name below.
    } finally {
        runCatching { retriever.release() }
    }

    if (title.isNullOrBlank()) {
        title = queryDisplayName(context, uri)?.substringBeforeLast('.') ?: "未知歌曲"
    }
    return Song(
        uri = uri.toString(),
        title = title,
        artist = artist?.takeIf { it.isNotBlank() } ?: "未知艺术家",
        durationMs = durationMs,
        sourceFolderUri = sourceFolderUri
    )
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }
}

private val AUDIO_EXTENSIONS = setOf(
    "mp3", "flac", "m4a", "aac", "ogg", "opus", "wav", "wma",
    "amr", "mid", "midi", "aiff", "aif", "ape", "alac", "mka"
)

/**
 * Recursively scans a folder picked with OpenDocumentTree for audio files.
 * Returns null if the folder cannot be read at all (e.g. permission lost),
 * so callers can keep existing songs instead of wiping them on refresh.
 */
private fun scanFolder(context: Context, treeUri: Uri): List<Song>? {
    val rootId = try {
        DocumentsContract.getTreeDocumentId(treeUri)
    } catch (e: Exception) {
        return null
    }
    val audioFiles = mutableListOf<Uri>()
    val visited = mutableSetOf<String>()
    val stack = ArrayDeque<String>()
    stack.addLast(rootId)
    var readAny = false
    while (stack.isNotEmpty() && audioFiles.size < 5000) {
        val parentId = stack.removeLast()
        if (!visited.add(parentId)) continue
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val cursor = try {
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null, null, null
            )
        } catch (e: Exception) {
            null
        } ?: continue
        readAny = true
        cursor.use {
            val idIdx = it.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = it.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = it.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (it.moveToNext()) {
                val docId = it.getString(idIdx) ?: continue
                val name = it.getString(nameIdx) ?: ""
                val mime = it.getString(mimeIdx) ?: ""
                val extension = name.substringAfterLast('.', "").lowercase()
                when {
                    mime == DocumentsContract.Document.MIME_TYPE_DIR -> stack.addLast(docId)
                    mime.startsWith("audio/") || extension in AUDIO_EXTENSIONS ->
                        audioFiles.add(
                            DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        )
                }
            }
        }
    }
    if (!readAny) return null
    return audioFiles
        .distinctBy { it.toString() }
        .map { uri ->
            extractSong(
                context,
                uri,
                sourceFolderUri = treeUri.toString()
            )
        }
        .sortedBy { it.title.lowercase() }
}

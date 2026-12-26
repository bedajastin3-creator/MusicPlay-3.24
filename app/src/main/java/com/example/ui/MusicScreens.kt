package com.example.ui

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.DjCurveType
import com.example.audio.DjEffectType
import com.example.audio.RepeatMode
import com.example.data.MusicTrack
import com.example.data.PlaybackQueue
import com.example.data.Playlist
import com.example.data.TrackSortOrder
import com.example.update.InAppUpdateState
import androidx.compose.ui.window.DialogProperties
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppLanguage
import com.example.ui.localization.LocalAppStrings
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LanguageSelectionDialog(
    currentLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SpaceCardBg),
            border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(TealPrimary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = null,
                            tint = TealPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.selectLanguage,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextLight
                        )
                        Text(
                            text = strings.selectLanguageSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val isSelected = lang == currentLanguage
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onLanguageSelected(lang)
                                    onDismiss()
                                },
                            color = if (isSelected) TealPrimary.copy(alpha = 0.18f) else SpacePlayerBg,
                            border = if (isSelected) BorderStroke(1.5.dp, TealPrimary) else null,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = lang.flag,
                                        fontSize = 22.sp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = lang.nativeName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) TealPrimary else TextLight
                                        )
                                        Text(
                                            text = lang.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(TealPrimary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Selected",
                                            tint = OnTeal,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = strings.close, color = TealPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun TrackAlbumArt(
    track: MusicTrack?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val artUri = track?.albumArtUri ?: ""
    val contentUri = track?.contentUri ?: ""

    var embeddedBitmap by remember(track?.id, artUri, contentUri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(track?.id, artUri, contentUri) {
        if (artUri.isBlank() && contentUri.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val parsed = Uri.parse(contentUri)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        try {
                            embeddedBitmap = context.contentResolver.loadThumbnail(
                                parsed,
                                android.util.Size(240, 240),
                                null
                            )
                        } catch (_: Exception) {}
                    }
                    if (embeddedBitmap == null) {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(context, parsed)
                            val artBytes = retriever.embeddedPicture
                            if (artBytes != null) {
                                embeddedBitmap = BitmapFactory.decodeByteArray(artBytes, 0, artBytes.size)
                            }
                        } catch (_: Exception) {} finally {
                            try { retriever.release() } catch (_: Exception) {}
                        }
                    }
                } catch (_: Exception) {}
            }
        }
    }

    if (embeddedBitmap != null) {
        Image(
            bitmap = embeddedBitmap!!.asImageBitmap(),
            contentDescription = "Album Art",
            contentScale = contentScale,
            modifier = modifier
        )
    } else if (artUri.isNotBlank()) {
        AsyncImage(
            model = artUri,
            contentDescription = "Album Art",
            contentScale = contentScale,
            error = painterResource(id = R.drawable.img_default_album_art),
            placeholder = painterResource(id = R.drawable.img_default_album_art),
            modifier = modifier
        )
    } else if (contentUri.isNotBlank()) {
        AsyncImage(
            model = contentUri,
            contentDescription = "Album Art",
            contentScale = contentScale,
            error = painterResource(id = R.drawable.img_default_album_art),
            placeholder = painterResource(id = R.drawable.img_default_album_art),
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.img_default_album_art),
            contentDescription = "Default Album Art",
            contentScale = contentScale,
            modifier = modifier
        )
    }
}


@Composable
fun EmptyMusicStateCard(
    onScanClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SpaceCardBg),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.LibraryMusic,
                        contentDescription = "No music",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = strings.emptyStorageTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextLight,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = strings.emptyStorageSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onScanClick,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.scanPhoneStorage,
                        style = TextStyle(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
fun MusicMainScreen(
    viewModel: MusicViewModel,
    modifier: Modifier = Modifier,
    inAppUpdateState: InAppUpdateState = InAppUpdateState.Idle,
    onStartAppUpdate: () -> Unit = {},
    onDismissAppUpdate: (Int) -> Unit = {},
    onCompleteAppUpdate: () -> Unit = {},
    onRecordListeningSession: () -> Unit = {},
    onEvaluateAutoReview: (isPlaying: Boolean, hasActiveOverlay: Boolean, hasActiveUpdateFlow: Boolean) -> Unit = { _, _, _ -> },
    onRateAppClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val currentTab by viewModel.currentTab.collectAsState()
    val tracks by viewModel.allTracks.collectAsState()
    val playlists by viewModel.allPlaylists.collectAsState()
    val queues by viewModel.allQueues.collectAsState()
    val selectedQueueId by viewModel.selectedQueueId.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()

    val permissionToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.ensureLibrarySynced(context)
        }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, permissionToRequest) == PackageManager.PERMISSION_GRANTED) {
            viewModel.ensureLibrarySynced(context)
        } else {
            permissionLauncher.launch(permissionToRequest)
        }
    }

    // Player States in sync with playback manager
    val currentPlayingTrack by viewModel.playbackManager.currentTrack.collectAsState()
    val isPlaying by viewModel.playbackManager.isPlaying.collectAsState()
    val playbackProgress by viewModel.playbackManager.playbackProgress.collectAsState()
    val currentSecs by viewModel.playbackManager.currentPositionSec.collectAsState()
    val isCrossfading by viewModel.playbackManager.isCrossfading.collectAsState()
    val crossfadeProgress by viewModel.playbackManager.crossfadeProgress.collectAsState()
    val incomingTrack by viewModel.playbackManager.incomingTrack.collectAsState()

    var showFullPlayer by remember { mutableStateOf(false) }
    var showTopDjDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    val crossfadeEnabled by viewModel.playbackManager.crossfadeEnabled.collectAsState()
    val crossfadeSec by viewModel.playbackManager.crossfadeSec.collectAsState()
    var trackForOptions by remember { mutableStateOf<MusicTrack?>(null) }
    var trackForTagEdit by remember { mutableStateOf<MusicTrack?>(null) }
    var trackForDeleteConfirm by remember { mutableStateOf<MusicTrack?>(null) }
    var pendingSystemDeleteTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var playlistForTracks by remember { mutableStateOf<Playlist?>(null) }
    
    var showAddPlaylistDialog by remember { mutableStateOf(false) }
    var showAddToPlaylistSelector by remember { mutableStateOf<MusicTrack?>(null) }

    val deletePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val target = pendingSystemDeleteTrack
        pendingSystemDeleteTrack = null
        if (result.resultCode == Activity.RESULT_OK && target != null) {
            viewModel.deleteTrack(target)
        }
    }

    fun performDeleteTrack(track: MusicTrack) {
        val uriString = track.contentUri
        if (uriString.startsWith("content://media/") && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val pendingIntent = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(Uri.parse(uriString))
                )
                pendingSystemDeleteTrack = track
                deletePermissionLauncher.launch(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                )
                return
            } catch (_: Exception) {
                pendingSystemDeleteTrack = null
            }
        } else if (uriString.startsWith("content://")) {
            try {
                context.contentResolver.delete(Uri.parse(uriString), null, null)
            } catch (sec: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                    try {
                        pendingSystemDeleteTrack = track
                        deletePermissionLauncher.launch(
                            IntentSenderRequest.Builder(sec.userAction.actionIntent.intentSender).build()
                        )
                        return
                    } catch (_: Exception) {
                        pendingSystemDeleteTrack = null
                    }
                }
            } catch (_: Exception) {}
        }
        viewModel.deleteTrack(track)
    }

    val isMainContentOccluded = showLanguageDialog ||
        showTopDjDialog ||
        (showFullPlayer && currentPlayingTrack != null) ||
        trackForOptions != null ||
        showAddToPlaylistSelector != null ||
        showAddPlaylistDialog ||
        trackForTagEdit != null ||
        trackForDeleteConfirm != null ||
        playlistForTracks != null ||
        (inAppUpdateState is InAppUpdateState.UpdateAvailable)

    val hasOtherOverlayOpen = showLanguageDialog ||
        showTopDjDialog ||
        (showFullPlayer && currentPlayingTrack != null) ||
        trackForOptions != null ||
        showAddToPlaylistSelector != null ||
        showAddPlaylistDialog ||
        trackForTagEdit != null ||
        trackForDeleteConfirm != null ||
        playlistForTracks != null
    val hasActiveUpdateDialog = inAppUpdateState !is InAppUpdateState.Idle

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            kotlinx.coroutines.delay(5_000L)
            onRecordListeningSession()
        }
    }

    LaunchedEffect(isPlaying, hasOtherOverlayOpen, hasActiveUpdateDialog) {
        if (!isPlaying && !hasOtherOverlayOpen && !hasActiveUpdateDialog) {
            kotlinx.coroutines.delay(4_000L)
            onEvaluateAutoReview(false, false, false)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Column(
                modifier = Modifier
                    .background(SpaceDarkBg)
                    .statusBarsPadding()
            ) {
                // Header Title with Musicolet style multiple queues banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = "Logo",
                                tint = OnTeal
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = strings.appName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 2.sp
                            )
                            Text(
                                text = strings.appTagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Language switching flag & label button
                        Surface(
                            onClick = { showLanguageDialog = true },
                            modifier = Modifier
                                .testTag("language_switch_button")
                                .height(34.dp),
                            shape = RoundedCornerShape(17.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = currentLanguage.flag,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = currentLanguage.nativeName,
                                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Refresh / Media Scan icon
                        IconButton(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, permissionToRequest) == PackageManager.PERMISSION_GRANTED) {
                                    viewModel.scanLocalMusic(context, forceFullScan = true)
                                } else {
                                    permissionLauncher.launch(permissionToRequest)
                                }
                            }
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = strings.scanMedia,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // DJ Crossfade Settings quick button
                        IconButton(
                            onClick = { showTopDjDialog = true },
                            modifier = Modifier.testTag("dj_crossfade_top_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = strings.djSettings,
                                tint = if (crossfadeEnabled && crossfadeSec > 0) MaterialTheme.colorScheme.primary else TextMuted
                            )
                        }

                        // Multi-Queue Selector pill
                        var showQueueSelectorDropdown by remember { mutableStateOf(false) }
                        Box {
                            Button(
                                onClick = { showQueueSelectorDropdown = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QueueMusic,
                                    contentDescription = "Active Queue",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                val activeQName = queues.find { it.queueId == selectedQueueId }?.name ?: "Queue"
                                Text(
                                    text = activeQName,
                                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                        DropdownMenu(
                            expanded = showQueueSelectorDropdown,
                            onDismissRequest = { showQueueSelectorDropdown = false },
                            modifier = Modifier.background(SpaceCardBg)
                        ) {
                            Text(
                                text = strings.switchQueue,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                color = TextMuted
                            )
                            queues.forEach { q ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = q.name,
                                                color = if (q.queueId == selectedQueueId) TealPrimary else TextLight
                                            )
                                            val size = if (q.trackIdsString.isEmpty()) 0 else q.trackIdsString.split(",").size
                                            Text(
                                                text = "$size ${strings.songsCount}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextMuted
                                            )
                                        }
                                    },
                                    onClick = {
                                        viewModel.loadQueue(q.queueId)
                                        showQueueSelectorDropdown = false
                                    }
                                )
                            }
                            HorizontalDivider(color = SpaceDarkBg)
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Add, "add", tint = TealPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(strings.createNewQueue, color = TealPrimary)
                                    }
                                },
                                onClick = {
                                    showQueueSelectorDropdown = false
                                    coroutineScope.launch {
                                        viewModel.addQueue("Queue ${queues.size + 1}")
                                    }
                                }
                            )
                        }
                    }
                }
            }

                // Beautiful Musicolet top horizontal tabs
                ScrollableTabRow(
                    selectedTabIndex = getTabIndex(currentTab),
                    containerColor = SpaceDarkBg,
                    contentColor = MaterialTheme.colorScheme.primary,
                    edgePadding = 16.dp,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[getTabIndex(currentTab)]),
                            color = MaterialTheme.colorScheme.primary,
                            height = 3.dp
                        )
                    }
                ) {
                    val tabs = listOf("Queue", "Folders", "Songs", "Albums", "Artists", "Playlists")
                    tabs.forEach { tab ->
                        val tabTitle = when (tab) {
                            "Queue" -> strings.tabQueue
                            "Folders" -> strings.tabFolders
                            "Songs" -> strings.tabSongs
                            "Albums" -> strings.tabAlbums
                            "Artists" -> strings.tabArtists
                            "Playlists" -> strings.tabPlaylists
                            else -> tab
                        }
                        Tab(
                            selected = currentTab == tab,
                            onClick = { viewModel.setTab(tab) },
                            text = {
                                Text(
                                    text = tabTitle,
                                    fontWeight = if (currentTab == tab) FontWeight.Bold else FontWeight.Medium,
                                    color = if (currentTab == tab) MaterialTheme.colorScheme.primary else TextMuted
                                )
                            }
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                when (inAppUpdateState) {
                    is InAppUpdateState.Downloading -> {
                        InAppUpdateDownloadingBanner(
                            bytesDownloaded = inAppUpdateState.bytesDownloaded,
                            totalBytesToDownload = inAppUpdateState.totalBytesToDownload
                        )
                    }
                    is InAppUpdateState.Downloaded -> {
                        InAppUpdateDownloadedBanner(
                            onCompleteUpdate = onCompleteAppUpdate
                        )
                    }
                    else -> Unit
                }

                // Interactive Bottom mini player (Musicolet style!)
                if (currentPlayingTrack != null) {
                    Surface(
                        onClick = { showFullPlayer = true },
                        tonalElevation = 8.dp,
                        color = SpacePlayerBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                        // Progress bar running along the top of mini-player
                        LinearProgressIndicator(
                            progress = { playbackProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                            color = TealPrimary,
                            trackColor = SpaceDarkBg
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackAlbumArt(
                                    track = currentPlayingTrack,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )

                                Spacer(modifier = Modifier.width(12.dp))

                                Column {
                                    Text(
                                        text = currentPlayingTrack?.title ?: "",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = TextLight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = currentPlayingTrack?.artist ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { viewModel.playbackManager.playPrev() }) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipPrevious,
                                        contentDescription = "Prev",
                                        tint = TextLight,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.playbackManager.togglePlayPause() },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = OnTeal,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                IconButton(onClick = { viewModel.playbackManager.playNext() }) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipNext,
                                        contentDescription = "Next",
                                        tint = TextLight,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    ) { paddingValues ->
        CompositionLocalProvider(LocalIsAdOccludedByOverlay provides isMainContentOccluded) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SpaceDarkBg)
                    .padding(paddingValues)
            ) {
                DjCrossfadingBannerCard(
                    isCrossfading = isCrossfading,
                    crossfadeProgress = crossfadeProgress,
                    incomingTrack = incomingTrack,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    // Screen router
                    if (tracks.isEmpty() && currentTab != "Playlists" && !isScanning) {
                        EmptyMusicStateCard(
                            onScanClick = {
                                if (ContextCompat.checkSelfPermission(context, permissionToRequest) == PackageManager.PERMISSION_GRANTED) {
                                    viewModel.scanLocalMusic(context, forceFullScan = true)
                                } else {
                                    permissionLauncher.launch(permissionToRequest)
                                }
                            }
                        )
                    } else {
                        when (currentTab) {
                            "Queue" -> ActiveQueueScreen(
                                viewModel = viewModel,
                                idQueues = queues,
                                selectedQueueId = selectedQueueId,
                                onMoreClicked = { trackForOptions = it }
                            )
                            "Folders" -> FolderBrowsingScreen(
                                tracks = tracks,
                                onPlayTrack = { track, list ->
                                    viewModel.playbackManager.playTrack(track, list, list.indexOf(track))
                                },
                                onMoreClicked = { trackForOptions = it }
                            )
                            "Songs" -> SongsListScreen(
                                tracks = tracks,
                                viewModel = viewModel,
                                onTrackClicked = { track, list ->
                                    viewModel.playbackManager.playTrack(track, list, list.indexOf(track))
                                },
                                onMoreClicked = { trackForOptions = it }
                            )
                            "Albums" -> AlbumGridScreen(
                                tracks = tracks,
                                onPlayTrack = { track, list ->
                                    viewModel.playbackManager.playTrack(track, list, list.indexOf(track))
                                },
                                onMoreClicked = { trackForOptions = it }
                            )
                            "Artists" -> ArtistGridScreen(
                                tracks = tracks,
                                onPlayTrack = { track, list ->
                                    viewModel.playbackManager.playTrack(track, list, list.indexOf(track))
                                },
                                onMoreClicked = { trackForOptions = it }
                            )
                            "Playlists" -> PlaylistsScreen(
                                playlists = playlists,
                                allTracks = tracks,
                                onCreateClick = { showAddPlaylistDialog = true },
                                onPlaylistSelect = { playlistForTracks = it },
                                onDeleteClick = { viewModel.deletePlaylist(it) },
                                onPlayTrack = { track, list ->
                                    viewModel.playbackManager.playTrack(track, list, list.indexOf(track))
                                },
                                onRateAppClick = onRateAppClick
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal Language Selection Dialog
    if (showLanguageDialog) {
        val currentLang by viewModel.currentLanguage.collectAsState()
        LanguageSelectionDialog(
            currentLanguage = currentLang,
            onLanguageSelected = { newLang ->
                viewModel.setLanguage(newLang)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    // Modal DJ Crossfade Settings Dialog
    if (showTopDjDialog) {
        DjCrossfadeDialog(
            viewModel = viewModel,
            onDismiss = { showTopDjDialog = false }
        )
    }

    // Modal sheet full player overlay
    if (showFullPlayer && currentPlayingTrack != null) {
        FullPlayerSheet(
            track = currentPlayingTrack!!,
            viewModel = viewModel,
            onDismiss = { showFullPlayer = false },
            onMoreClicked = { trackForOptions = it }
        )
    }

    // Song options contextual popup menu
    if (trackForOptions != null) {
        TrackOptionsDialog(
            track = trackForOptions!!,
            onDismiss = { trackForOptions = null },
            onEditTags = {
                trackForTagEdit = trackForOptions
                trackForOptions = null
            },
            onDeleteSong = {
                trackForDeleteConfirm = trackForOptions
                trackForOptions = null
            },
            onAddToPlaylist = {
                showAddToPlaylistSelector = trackForOptions
                trackForOptions = null
            },
            onToggleFavorite = {
                viewModel.toggleFavorite(trackForOptions!!)
                trackForOptions = null
            }
        )
    }

    if (trackForDeleteConfirm != null) {
        val target = trackForDeleteConfirm!!
        AlertDialog(
            onDismissRequest = { trackForDeleteConfirm = null },
            containerColor = SpaceCardBg,
            title = {
                Text(
                    text = strings.deleteTrack,
                    color = TextLight,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "${target.title} • ${target.artist}",
                    color = TextMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        trackForDeleteConfirm = null
                        performDeleteTrack(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_song_button")
                ) {
                    Text(strings.delete, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { trackForDeleteConfirm = null }) {
                    Text(strings.cancel, color = TextMuted)
                }
            }
        )
    }

    // Playlist Selector Drawer
    if (showAddToPlaylistSelector != null) {
        AddToPlaylistDialog(
            playlists = playlists,
            track = showAddToPlaylistSelector!!,
            onDismiss = { showAddToPlaylistSelector = null },
            onSelect = { pId ->
                viewModel.addTrackToPlaylist(pId, showAddToPlaylistSelector!!.id)
                showAddToPlaylistSelector = null
            }
        )
    }

    // Easy playlist creator
    if (showAddPlaylistDialog) {
        var pName by remember { mutableStateOf("") }
        var pDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddPlaylistDialog = false },
            containerColor = SpaceCardBg,
            title = { Text("Create Playlist", color = TextLight) },
            text = {
                Column {
                    OutlinedTextField(
                        value = pName,
                        onValueChange = { pName = it },
                        label = { Text("Playlist Name") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TealPrimary,
                            unfocusedBorderColor = TextMuted,
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pDesc,
                        onValueChange = { pDesc = it },
                        label = { Text("Description (Optional)") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TealPrimary,
                            unfocusedBorderColor = TextMuted,
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pName.isNotBlank()) {
                            viewModel.createPlaylist(pName, pDesc)
                        }
                        showAddPlaylistDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                ) {
                    Text("Create", color = OnTeal)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPlaylistDialog = false }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }

    // Musicolet Tag Editor (100% functional, real file metadata persists in SQLite!)
    if (trackForTagEdit != null) {
        TagEditorDialog(
            track = trackForTagEdit!!,
            onDismiss = { trackForTagEdit = null },
            onSave = { updatedTrackMap ->
                viewModel.updateTrackTags(
                    trackId = trackForTagEdit!!.id,
                    title = updatedTrackMap["title"] ?: "",
                    artist = updatedTrackMap["artist"] ?: "",
                    album = updatedTrackMap["album"] ?: "",
                    genre = updatedTrackMap["genre"] ?: "",
                    year = updatedTrackMap["year"] ?: "",
                    trackNumber = updatedTrackMap["trackNumber"] ?: "",
                    lyrics = updatedTrackMap["lyrics"] ?: ""
                )
                trackForTagEdit = null
            }
        )
    }

    // Playlist tracks listing dialog
    if (playlistForTracks != null) {
        val isPlaylistDialogOccluded = showLanguageDialog ||
            showTopDjDialog ||
            (showFullPlayer && currentPlayingTrack != null) ||
            trackForOptions != null ||
            showAddToPlaylistSelector != null ||
            showAddPlaylistDialog ||
            trackForTagEdit != null ||
            trackForDeleteConfirm != null ||
            (inAppUpdateState is InAppUpdateState.UpdateAvailable)
        PlaylistDetailDialog(
            playlist = playlistForTracks!!,
            allTracks = tracks,
            isOccludedByHigherModal = isPlaylistDialogOccluded,
            isCrossfading = isCrossfading,
            crossfadeProgress = crossfadeProgress,
            incomingTrack = incomingTrack,
            onDismiss = { playlistForTracks = null },
            onRemoveTrack = { tId ->
                viewModel.removeTrackFromPlaylist(playlistForTracks!!.playlistId, tId)
                // update local dialog state
                coroutineScope.launch {
                    val freshPlaylist = viewModel.getPlaylistById(playlistForTracks!!.playlistId)
                    playlistForTracks = freshPlaylist
                }
            },
            onPlayTrack = { track, list ->
                viewModel.playbackManager.playTrack(track, list, list.indexOf(track))
            }
        )
    }

    // Google Play In-App Updates Prompt (ChatGPT-like update experience)
    if (inAppUpdateState is InAppUpdateState.UpdateAvailable) {
        InAppUpdatePromptDialog(
            updateState = inAppUpdateState,
            onUpdateClicked = onStartAppUpdate,
            onDismissClicked = onDismissAppUpdate
        )
    }
}

// Map tabs to indices
private fun getTabIndex(tab: String): Int {
    return when (tab) {
        "Queue" -> 0
        "Folders" -> 1
        "Songs" -> 2
        "Albums" -> 3
        "Artists" -> 4
        "Playlists" -> 5
        else -> 0
    }
}

// Generate matching visually pleasing linear gradients based on Track IDs (Conforming to Lavender/Deep Violet theme)
fun getTrackGradient(id: Int): Brush {
    return when (id % 5) {
        0 -> Brush.linearGradient(listOf(Color(0xFF4F378B), Color(0xFF21005D)))
        1 -> Brush.linearGradient(listOf(Color(0xFF6750A4), Color(0xFF311180)))
        2 -> Brush.linearGradient(listOf(Color(0xFF9A82D6), Color(0xFF4A25A3)))
        3 -> Brush.linearGradient(listOf(Color(0xFFB09FFF), Color(0xFF451EA1)))
        else -> Brush.linearGradient(listOf(Color(0xFF8C52FF), Color(0xFF3F00B5)))
    }
}

// Formats seconds into standard audio clock view MM:SS
fun formatTime(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return String.format("%02d:%02d", m, s)
}

// ACTIVE QUEUE SCREEN (Supports multi-queues additions/removes/clear)
@Composable
fun ActiveQueueScreen(
    viewModel: MusicViewModel,
    idQueues: List<PlaybackQueue>,
    selectedQueueId: Int,
    onMoreClicked: (MusicTrack) -> Unit
) {
    val currentQueueTracks by viewModel.queueTracks.collectAsState()
    val activeTrack by viewModel.playbackManager.currentTrack.collectAsState()
    val strings = LocalAppStrings.current

    Column(modifier = Modifier.fillMaxSize()) {

        if (currentQueueTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.QueueMusic,
                        contentDescription = "Empty",
                        tint = TextMuted.copy(alpha = 0.5f),
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = strings.emptyQueueTitle,
                        color = TextMuted,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.emptyQueueSubtitle,
                        color = TextMuted.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        } else {
            val queueScreenKey = "queue_$selectedQueueId"
            rememberNativeAdScreenDemand(
                screenKey = queueScreenKey,
                itemCount = currentQueueTracks.size,
                adUnitId = NATIVE_AD_UNIT_4,
                cadence = 10,
                deferInitialLoad = false
            )
            val queueItemsWithAds = remember(currentQueueTracks) {
                buildSongItemsWithAds(realItems = currentQueueTracks)
            }

            ProvideScrollAdViewport { viewportModifier ->
                LazyColumn(modifier = Modifier.fillMaxSize().then(viewportModifier)) {
                    items(
                        items = queueItemsWithAds,
                        key = { wrapper ->
                            when (wrapper) {
                                is SongListItemWrapper.SongItem -> "${queueScreenKey}_song_${wrapper.track.id}_${wrapper.occurrence}"
                                is SongListItemWrapper.NativeAdItem -> "${queueScreenKey}_ad_${wrapper.adIndex}"
                            }
                        }
                    ) { wrapper ->
                        when (wrapper) {
                            is SongListItemWrapper.SongItem -> {
                                val track = wrapper.track
                                val index = currentQueueTracks.indexOf(track).coerceAtLeast(0)
                                val isPlayingNow = activeTrack?.id == track.id
                                val cardBg = if (isPlayingNow) SpacePlayerBg else Color.Transparent

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(cardBg)
                                        .clickable {
                                            viewModel.playbackManager.playTrack(track, currentQueueTracks, index)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(6.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            TrackAlbumArt(track = track, modifier = Modifier.fillMaxSize())
                                            if (isPlayingNow) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.Black.copy(alpha = 0.4f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.VolumeUp,
                                                        contentDescription = "Playing",
                                                        tint = TealPrimary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = track.title,
                                                color = if (isPlayingNow) TealPrimary else TextLight,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${track.artist} • ${track.album}",
                                                color = TextMuted,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = formatTime(track.durationSec),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                        IconButton(onClick = { viewModel.removeTrackFromActiveQueue(index) }) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove",
                                                tint = TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(onClick = { onMoreClicked(track) }) {
                                            Icon(
                                                imageVector = Icons.Filled.MoreVert,
                                                contentDescription = "Options",
                                                tint = TextLight
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = SpaceCardBg.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                            }
                            is SongListItemWrapper.NativeAdItem -> {
                                // Show ad after every 10 songs in queue using unique slot assignment
                                val slot = rememberManagedNativeAdSlot(
                                    screenKey = queueScreenKey,
                                    adUnitId = NATIVE_AD_UNIT_4,
                                    adIndex = wrapper.adIndex
                                )
                                SongNativeAdRow(
                                    adEntry = slot.entry,
                                    modifier = slot.visibilityModifier
                                )
                                if (slot.entry != null) {
                                    HorizontalDivider(color = SpaceCardBg.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Helper to format audio file size
fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(java.util.Locale.US, "%.1f GB", gb)
        mb >= 1.0 -> String.format(java.util.Locale.US, "%.1f MB", mb)
        else -> String.format(java.util.Locale.US, "%.0f KB", kb)
    }
}

fun getSortLabel(order: TrackSortOrder, strings: com.example.ui.localization.AppStrings): String {
    return when (order) {
        TrackSortOrder.TITLE_ASC -> strings.sortTitleAsc
        TrackSortOrder.TITLE_DESC -> strings.sortTitleDesc
        TrackSortOrder.SIZE_DESC -> strings.sortSizeDesc
        TrackSortOrder.SIZE_ASC -> strings.sortSizeAsc
        TrackSortOrder.DURATION_DESC -> strings.sortDurationDesc
        TrackSortOrder.DURATION_ASC -> strings.sortDurationAsc
        TrackSortOrder.ARTIST_ASC -> strings.sortArtist
        TrackSortOrder.DATE_ADDED_DESC -> strings.sortDateAdded
    }
}

@Composable
fun SortOptionsDialog(
    currentSortOrder: TrackSortOrder,
    onSortSelected: (TrackSortOrder) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SpacePlayerBg,
            border = BorderStroke(1.5.dp, TealPrimary.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = null,
                            tint = TealPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.sortBy,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextLight
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = strings.close,
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    val sortOptions = listOf(
                        TrackSortOrder.TITLE_ASC to Pair(strings.sortTitleAsc, Icons.Filled.TextFields),
                        TrackSortOrder.TITLE_DESC to Pair(strings.sortTitleDesc, Icons.Filled.TextFields),
                        TrackSortOrder.SIZE_DESC to Pair(strings.sortSizeDesc, Icons.Filled.Storage),
                        TrackSortOrder.SIZE_ASC to Pair(strings.sortSizeAsc, Icons.Filled.Storage),
                        TrackSortOrder.DURATION_DESC to Pair(strings.sortDurationDesc, Icons.Filled.Schedule),
                        TrackSortOrder.DURATION_ASC to Pair(strings.sortDurationAsc, Icons.Filled.Schedule),
                        TrackSortOrder.ARTIST_ASC to Pair(strings.sortArtist, Icons.Filled.Person),
                        TrackSortOrder.DATE_ADDED_DESC to Pair(strings.sortDateAdded, Icons.Filled.CalendarMonth)
                    )

                    sortOptions.forEach { (order, pair) ->
                        val (label, icon) = pair
                        val isSelected = order == currentSortOrder
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSortSelected(order)
                                    onDismiss()
                                },
                            color = if (isSelected) TealPrimary.copy(alpha = 0.16f) else SpaceCardBg,
                            border = if (isSelected) BorderStroke(1.dp, TealPrimary) else null,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (isSelected) TealPrimary else TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) TealPrimary else TextLight
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = TealPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// SONGS LIST SCREEN (With search and dynamic sorting by name, size, duration, etc.)
@Composable
fun SongsListScreen(
    tracks: List<MusicTrack>,
    viewModel: MusicViewModel,
    onTrackClicked: (MusicTrack, List<MusicTrack>) -> Unit,
    onMoreClicked: (MusicTrack) -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    val currentSortOrder by viewModel.trackSortOrder.collectAsState()
    var showSortDialog by remember { mutableStateOf(false) }

    val filteredTracks = remember(tracks, searchQuery) {
        if (searchQuery.isBlank()) tracks
        else tracks.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
            it.artist.contains(searchQuery, ignoreCase = true) ||
            it.album.contains(searchQuery, ignoreCase = true) ||
            it.genre.contains(searchQuery, ignoreCase = true)
        }
    }

    val sortedTracks = remember(filteredTracks, currentSortOrder) {
        viewModel.sortTracks(filteredTracks, currentSortOrder)
    }

    // Native Ad Demand for Songs list: Show ad after every 10 songs, if songs < 10 don't show ad
    // Uses Approved Native Unit ID 1: ca-app-pub-8155064094205693/7166498907
    rememberNativeAdScreenDemand(
        screenKey = "songs_list",
        itemCount = sortedTracks.size,
        adUnitId = NATIVE_AD_UNIT_1,
        cadence = 10,
        deferInitialLoad = false
    )
    val songListItems = remember(sortedTracks) {
        buildSongItemsWithAds(realItems = sortedTracks)
    }

    if (showSortDialog) {
        SortOptionsDialog(
            currentSortOrder = currentSortOrder,
            onSortSelected = { order -> viewModel.setTrackSortOrder(order) },
            onDismiss = { showSortDialog = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(strings.searchPlaceholder, color = TextMuted) },
            leadingIcon = { Icon(Icons.Filled.Search, "search", tint = TextMuted) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, "clear", tint = TextMuted)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TealPrimary,
                unfocusedBorderColor = SpaceCardBg,
                focusedContainerColor = SpaceCardBg,
                unfocusedContainerColor = SpaceCardBg,
                focusedTextColor = TextLight,
                unfocusedTextColor = TextLight
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(24.dp)
        )

        // Sorting & Count Control Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${sortedTracks.size} ${strings.songsCount}",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                fontWeight = FontWeight.Medium
            )

            Surface(
                onClick = { showSortDialog = true },
                shape = RoundedCornerShape(20.dp),
                color = SpaceCardBg,
                border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.5f)),
                modifier = Modifier.height(34.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = strings.sortBy,
                        tint = TealPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = getSortLabel(currentSortOrder, strings),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextLight,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        ProvideScrollAdViewport(isExtraOccluded = showSortDialog) { viewportModifier ->
            LazyColumn(modifier = Modifier.fillMaxSize().then(viewportModifier)) {
                items(
                    items = songListItems,
                    key = { wrapper ->
                        when (wrapper) {
                            is SongListItemWrapper.SongItem -> "song_${wrapper.track.id}_${wrapper.track.contentUri}_${wrapper.occurrence}"
                            is SongListItemWrapper.NativeAdItem -> "songs_ad_${wrapper.adIndex}"
                        }
                    }
                ) { wrapper ->
                    when (wrapper) {
                        is SongListItemWrapper.SongItem -> {
                            val track = wrapper.track
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onTrackClicked(track, sortedTracks) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackAlbumArt(
                                    track = track,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        color = TextLight,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val sizeStr = formatFileSize(track.sizeBytes)
                                        val subText = buildString {
                                            append(track.artist)
                                            if (track.album.isNotBlank() && track.album != "Unknown Album") {
                                                append(" • ")
                                                append(track.album)
                                            }
                                            if (sizeStr.isNotBlank()) {
                                                append(" • ")
                                                append(sizeStr)
                                            }
                                        }
                                        Text(
                                            text = subText,
                                            color = TextMuted,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (track.isFavorite) {
                                            Icon(
                                                imageVector = Icons.Filled.Favorite,
                                                contentDescription = "Favorited",
                                                tint = TealPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = formatTime(track.durationSec),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                }
                                IconButton(onClick = { onMoreClicked(track) }) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = "Options",
                                        tint = TextLight
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = SpaceCardBg.copy(alpha = 0.5f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        is SongListItemWrapper.NativeAdItem -> {
                            val slot = rememberManagedNativeAdSlot(
                                screenKey = "songs_list",
                                adUnitId = NATIVE_AD_UNIT_1,
                                adIndex = wrapper.adIndex
                            )
                            SongNativeAdRow(
                                adEntry = slot.entry,
                                modifier = slot.visibilityModifier
                            )
                            if (slot.entry != null) {
                                HorizontalDivider(
                                    color = SpaceCardBg.copy(alpha = 0.5f),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// In-App Update UI components (ChatGPT-style update experience)
@Composable
fun InAppUpdatePromptDialog(
    updateState: InAppUpdateState.UpdateAvailable,
    onUpdateClicked: () -> Unit,
    onDismissClicked: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    Dialog(
        onDismissRequest = {
            if (!updateState.isImmediate) {
                onDismissClicked(updateState.availableVersionCode)
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !updateState.isImmediate,
            dismissOnClickOutside = !updateState.isImmediate
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SpacePlayerBg,
            border = BorderStroke(1.5.dp, TealPrimary.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(TealPrimary.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = "Update",
                        tint = TealPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = strings.updateAvailableTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextLight,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    color = SpaceCardBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.update_build_label, updateState.availableVersionCode),
                        style = MaterialTheme.typography.labelSmall,
                        color = TealPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = strings.updateAvailableSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onUpdateClicked,
                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        tint = OnTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.updateNow,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = OnTeal
                    )
                }

                if (!updateState.isImmediate) {
                    Spacer(modifier = Modifier.height(10.dp))
                    TextButton(
                        onClick = { onDismissClicked(updateState.availableVersionCode) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.updateLater,
                            color = TextMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InAppUpdateDownloadedBanner(
    onCompleteUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(12.dp),
        shape = RoundedCornerShape(16.dp),
        color = SpaceCardBg,
        border = BorderStroke(1.dp, TealPrimary),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = TealPrimary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = strings.updateDownloaded,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextLight
                )
            }
            Button(
                onClick = onCompleteUpdate,
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = strings.restartToInstall,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = OnTeal
                )
            }
        }
    }
}

@Composable
fun InAppUpdateDownloadingBanner(
    bytesDownloaded: Long,
    totalBytesToDownload: Long,
    modifier: Modifier = Modifier
) {
    val progress = if (totalBytesToDownload > 0L) {
        (bytesDownloaded.toFloat() / totalBytesToDownload.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }
    val progressPercent = progress?.let { (it * 100).toInt() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("in_app_update_downloading_banner"),
        shape = RoundedCornerShape(16.dp),
        color = SpaceCardBg,
        border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.6f)),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = null,
                    tint = TealPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (progressPercent != null) {
                        stringResource(R.string.update_downloading_progress, progressPercent)
                    } else {
                        stringResource(R.string.update_downloading)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextLight
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = TealPrimary,
                    trackColor = SpaceDarkBg
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = TealPrimary,
                    trackColor = SpaceDarkBg
                )
            }
        }
    }
}

// REUSABLE CATEGORY SONGS DETAIL VIEW (Folder, Album, Artist drill-down)
@Composable
fun CategorySongsDetailView(
    title: String,
    subtitle: String,
    categoryType: String,
    headerArt: @Composable () -> Unit,
    tracks: List<MusicTrack>,
    onBack: () -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onMoreClicked: (MusicTrack) -> Unit
) {
    BackHandler(onBack = onBack)

    val totalDurationSec = tracks.sumOf { it.durationSec }
    val formattedTotalDuration = if (totalDurationSec >= 3600) {
        val hrs = totalDurationSec / 3600
        val mins = (totalDurationSec % 3600) / 60
        "${hrs}h ${mins}m"
    } else {
        "${totalDurationSec / 60}m"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpaceDarkBg)
    ) {
        // Top back bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextLight
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "$categoryType / $title",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TealPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Category Header Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            colors = CardDefaults.cardColors(containerColor = SpaceCardBg),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    headerArt()
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextLight,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Text(
                            text = "${tracks.size} songs • $formattedTotalDuration",
                            style = MaterialTheme.typography.labelSmall,
                            color = TealSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (tracks.isNotEmpty()) {
                                onPlayTrack(tracks.first(), tracks)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play All",
                            tint = OnTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play All", color = OnTeal, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            if (tracks.isNotEmpty()) {
                                val shuffled = tracks.shuffled()
                                onPlayTrack(shuffled.first(), shuffled)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = "Shuffle",
                            tint = TealPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle", color = TealPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // List of songs
        if (tracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No songs in this $categoryType.",
                    color = TextMuted
                )
            }
        } else {
            val detailScreenKey = remember(categoryType, title, tracks) {
                buildCategoryDetailScreenKey(
                    categoryType = categoryType,
                    title = title,
                    tracks = tracks
                )
            }
            rememberNativeAdScreenDemand(
                screenKey = detailScreenKey,
                itemCount = tracks.size,
                adUnitId = NATIVE_AD_UNIT_4,
                cadence = 10,
                deferInitialLoad = true
            )
            val songItemsWithAds = remember(tracks) {
                buildSongItemsWithAds(realItems = tracks)
            }

            ProvideScrollAdViewport { viewportModifier ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize().then(viewportModifier),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = songItemsWithAds,
                        key = { wrapper ->
                            when (wrapper) {
                                is SongListItemWrapper.SongItem -> "${detailScreenKey}_song_${wrapper.track.id}_${wrapper.occurrence}"
                                is SongListItemWrapper.NativeAdItem -> "${detailScreenKey}_ad_${wrapper.adIndex}"
                            }
                        }
                    ) { wrapper ->
                        when (wrapper) {
                            is SongListItemWrapper.SongItem -> {
                                val track = wrapper.track
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onPlayTrack(track, tracks)
                                        },
                                    colors = CardDefaults.cardColors(containerColor = SpaceCardBg.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            TrackAlbumArt(
                                                track = track,
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = track.title,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextLight,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${track.artist} • ${formatTime(track.durationSec)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        IconButton(onClick = { onMoreClicked(track) }) {
                                            Icon(
                                                imageVector = Icons.Filled.MoreVert,
                                                contentDescription = "Options",
                                                tint = TextLight
                                            )
                                        }
                                    }
                                }
                            }
                            is SongListItemWrapper.NativeAdItem -> {
                                // Show ad after every 10 songs in folder/category using unique slot assignment
                                val slot = rememberManagedNativeAdSlot(
                                    screenKey = detailScreenKey,
                                    adUnitId = NATIVE_AD_UNIT_4,
                                    adIndex = wrapper.adIndex
                                )
                                if (slot.entry != null) {
                                    Card(
                                        modifier = slot.visibilityModifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = SpaceCardBg.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        SongNativeAdRow(adEntry = slot.entry)
                                    }
                                } else {
                                    SongNativeAdRow(
                                        adEntry = null,
                                        modifier = slot.visibilityModifier
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// STORAGE FOLDERS SCREEN (Browse folders & show song list on click)
@Composable
fun FolderBrowsingScreen(
    tracks: List<MusicTrack>,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onMoreClicked: (MusicTrack) -> Unit
) {
    val folders = remember(tracks) { tracks.groupBy { it.folder } }
    var selectedFolder by remember { mutableStateOf<String?>(null) }

    if (selectedFolder != null) {
        val folderTracks = folders[selectedFolder] ?: emptyList()
        CategorySongsDetailView(
            title = selectedFolder!!,
            subtitle = "Storage folder",
            categoryType = "Folder",
            headerArt = {
                val firstArtTrack = folderTracks.firstOrNull { it.albumArtUri.isNotBlank() || it.contentUri.isNotBlank() }
                if (firstArtTrack != null) {
                    TrackAlbumArt(
                        track = firstArtTrack,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(AmberAccent.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = "Folder",
                            tint = AmberAccent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            },
            tracks = folderTracks,
            onBack = { selectedFolder = null },
            onPlayTrack = onPlayTrack,
            onMoreClicked = onMoreClicked
        )
    } else {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Text(
                text = "Storage Folder Hierarchy",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TealPrimary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                text = "Musicolet lists music organized in original directory root trees. Tap a folder to browse its songs.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(folders.keys.toList()) { folder ->
                    val fTracks = folders[folder] ?: emptyList()
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedFolder = folder
                            },
                        colors = CardDefaults.cardColors(containerColor = SpaceCardBg),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                val firstWithArt = fTracks.firstOrNull { it.albumArtUri.isNotBlank() || it.contentUri.isNotBlank() }
                                if (firstWithArt != null) {
                                    TrackAlbumArt(
                                        track = firstWithArt,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Folder,
                                        contentDescription = "Folder",
                                        tint = AmberAccent,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = folder,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = TextLight
                                    )
                                    Text(
                                        text = "${fTracks.size} songs • Tap to view list",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (fTracks.isNotEmpty()) {
                                        onPlayTrack(fTracks.first(), fTracks)
                                    }
                                },
                                colors = IconButtonDefaults.iconButtonColors(contentColor = TealPrimary)
                            ) {
                                Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = "Play Folder")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ALBUMS GRID (Browse albums & show song list on click)
@Composable
fun AlbumGridScreen(
    tracks: List<MusicTrack>,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onMoreClicked: (MusicTrack) -> Unit
) {
    val albums = remember(tracks) { tracks.groupBy { it.album } }
    val albumList = remember(albums) { albums.keys.toList() }
    var selectedAlbum by remember { mutableStateOf<String?>(null) }

    if (selectedAlbum != null) {
        val albumTracks = albums[selectedAlbum] ?: emptyList()
        val representativeTrack = albumTracks.firstOrNull()
        CategorySongsDetailView(
            title = selectedAlbum!!,
            subtitle = representativeTrack?.artist ?: "Unknown Artist",
            categoryType = "Album",
            headerArt = {
                TrackAlbumArt(
                    track = representativeTrack,
                    modifier = Modifier
                        .size(70.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            },
            tracks = albumTracks,
            onBack = { selectedAlbum = null },
            onPlayTrack = onPlayTrack,
            onMoreClicked = onMoreClicked
        )
    } else {
        // Requirement: Demand-driven Native Ads for Albums screen using NATIVE_AD_UNIT_2
        rememberNativeAdScreenDemand(
            screenKey = "albums_grid",
            itemCount = albumList.size,
            adUnitId = NATIVE_AD_UNIT_2,
            cadence = 3,
            maxSlots = 20,
            deferInitialLoad = false
        )

        val gridItems = remember(albumList) {
            buildGridItemsWithAds(realItems = albumList)
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "Albums Catalog",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TealPrimary,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 12.dp)
            )

            ProvideScrollAdViewport { viewportModifier ->
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp).then(viewportModifier),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = gridItems,
                        key = { wrapper ->
                            when (wrapper) {
                                is GridItemWrapper.RealItem -> "album_${wrapper.item}"
                                is GridItemWrapper.NativeAdItem -> "albums_ad_${wrapper.adIndex}"
                            }
                        }
                    ) { wrapper ->
                        when (wrapper) {
                            is GridItemWrapper.RealItem -> {
                                val album = wrapper.item
                                val albumTracks = albums[album] ?: emptyList()
                                val representativeTrack = albumTracks.firstOrNull()

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedAlbum = album
                                        },
                                    colors = CardDefaults.cardColors(containerColor = SpaceCardBg),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column {
                                        TrackAlbumArt(
                                            track = representativeTrack,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(130.dp)
                                                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                                        )

                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = album,
                                                fontWeight = FontWeight.Bold,
                                                color = TextLight,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = representativeTrack?.artist ?: "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${albumTracks.size} songs",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TealPrimary,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            is GridItemWrapper.NativeAdItem -> {
                                val slot = rememberManagedNativeAdSlot(
                                    screenKey = "albums_grid",
                                    adUnitId = NATIVE_AD_UNIT_2,
                                    adIndex = wrapper.adIndex
                                )
                                AlbumNativeAdCard(
                                    adEntry = slot.entry,
                                    modifier = slot.visibilityModifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ARTISTS GRID (Browse artists & show song list on click)
@Composable
fun ArtistGridScreen(
    tracks: List<MusicTrack>,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onMoreClicked: (MusicTrack) -> Unit
) {
    val artists = remember(tracks) { tracks.groupBy { it.artist } }
    val artistList = remember(artists) { artists.keys.toList() }
    var selectedArtist by remember { mutableStateOf<String?>(null) }

    if (selectedArtist != null) {
        val artistTracks = artists[selectedArtist] ?: emptyList()
        val representativeTrack = artistTracks.firstOrNull()
        val albumCount = artistTracks.map { it.album }.distinct().size
        CategorySongsDetailView(
            title = selectedArtist!!,
            subtitle = "$albumCount albums",
            categoryType = "Artist",
            headerArt = {
                TrackAlbumArt(
                    track = representativeTrack,
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape)
                )
            },
            tracks = artistTracks,
            onBack = { selectedArtist = null },
            onPlayTrack = onPlayTrack,
            onMoreClicked = onMoreClicked
        )
    } else {
        // Requirement: Demand-driven Native Ads for Artists screen using NATIVE_AD_UNIT_3
        rememberNativeAdScreenDemand(
            screenKey = "artists_grid",
            itemCount = artistList.size,
            adUnitId = NATIVE_AD_UNIT_3,
            cadence = 3,
            maxSlots = 20,
            deferInitialLoad = false
        )

        val gridItems = remember(artistList) {
            buildGridItemsWithAds(realItems = artistList)
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "Artists Catalog",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TealPrimary,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 12.dp)
            )

            ProvideScrollAdViewport { viewportModifier ->
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp).then(viewportModifier),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = gridItems,
                        key = { wrapper ->
                            when (wrapper) {
                                is GridItemWrapper.RealItem -> "artist_${wrapper.item}"
                                is GridItemWrapper.NativeAdItem -> "artists_ad_${wrapper.adIndex}"
                            }
                        }
                    ) { wrapper ->
                        when (wrapper) {
                            is GridItemWrapper.RealItem -> {
                                val artist = wrapper.item
                                val artistTracks = artists[artist] ?: emptyList()
                                val representativeTrack = artistTracks.firstOrNull()

                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedArtist = artist
                                        },
                                    colors = CardDefaults.cardColors(containerColor = SpaceCardBg),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        TrackAlbumArt(
                                            track = representativeTrack,
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(CircleShape)
                                        )

                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = artist,
                                            fontWeight = FontWeight.Bold,
                                            color = TextLight,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${artistTracks.size} songs connected",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                            }
                            is GridItemWrapper.NativeAdItem -> {
                                val slot = rememberManagedNativeAdSlot(
                                    screenKey = "artists_grid",
                                    adUnitId = NATIVE_AD_UNIT_3,
                                    adIndex = wrapper.adIndex
                                )
                                ArtistNativeAdCard(
                                    adEntry = slot.entry,
                                    modifier = slot.visibilityModifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// USER PLAYLISTS LISTING
@Composable
fun PlaylistsScreen(
    playlists: List<Playlist>,
    allTracks: List<MusicTrack>,
    onCreateClick: () -> Unit,
    onPlaylistSelect: (Playlist) -> Unit,
    onDeleteClick: (Playlist) -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
    onRateAppClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    rememberNativeAdScreenDemand(
        screenKey = "playlists_bottom",
        itemCount = 1,
        adUnitId = NATIVE_AD_UNIT_5,
        cadence = 1,
        maxSlots = 1,
        deferInitialLoad = true
    )

    ProvideScrollAdViewport { viewportModifier ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(viewportModifier)
                .testTag("playlists_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.tabPlaylists,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TealPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { shareMusicPlayApp(context, strings.linkCopiedToast) },
                        modifier = Modifier.testTag("playlists_header_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = strings.shareAppTitle,
                            tint = TealPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = onCreateClick,
                        colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                        modifier = Modifier.testTag("create_playlist_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = strings.createPlaylist, tint = OnTeal)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.newPlaylist, color = OnTeal)
                    }
                }
            }
        }

        if (playlists.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = SpaceCardBg.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QueueMusic,
                            contentDescription = null,
                            tint = TealSecondary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = strings.noPlaylistsFound,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextLight
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.emptyStorageSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(playlists, key = { it.playlistId }) { playlist ->
                val ids = playlist.trackIdsString.split(",").filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
                
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SpaceCardBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlaylistSelect(playlist) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Filled.PlaylistPlay,
                                contentDescription = "Playlist",
                                tint = TealPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = TextLight
                                )
                                if (playlist.description.isNotEmpty()) {
                                    Text(
                                        text = playlist.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${ids.size} songs connected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TealSecondary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }

                        Row {
                            if (ids.isNotEmpty()) {
                                val playlistTracks = allTracks.filter { ids.contains(it.id) }
                                IconButton(onClick = {
                                    if (playlistTracks.isNotEmpty()) {
                                        onPlayTrack(playlistTracks.first(), playlistTracks)
                                    }
                                }) {
                                    Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = "Play", tint = TealPrimary)
                                }
                            }
                            IconButton(onClick = { onDeleteClick(playlist) }) {
                                Icon(imageVector = Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // AFTER PLAYLISTS: Rate MusicPlay (Official Google Play In-App Review), Share App card, Recommended JobsReport app, Join WhatsApp Channel & Native Ad
        item(key = "playlists_rate_card") {
            Spacer(modifier = Modifier.height(8.dp))
            RateMusicPlayCard(onRateClick = onRateAppClick)
        }

        item(key = "playlists_share_card") {
            ShareAppCard()
        }

        item(key = "playlists_jobs_card") {
            RecommendedJobsReportCard()
        }

        item(key = "playlists_whatsapp_card") {
            JoinWhatsAppChannelCard()
        }

        item(key = "playlists_bottom_native_ad") {
            PlaylistNativeAdCard(
                adUnitId = NATIVE_AD_UNIT_5,
                registerDemand = false
            )
        }
    }
    }
}

@Composable
fun DjCrossfadingBannerCard(
    isCrossfading: Boolean,
    crossfadeProgress: Float,
    incomingTrack: MusicTrack?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = isCrossfading) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("dj_crossfading_banner"),
            colors = CardDefaults.cardColors(containerColor = TealPrimary.copy(alpha = 0.18f)),
            border = BorderStroke(1.dp, TealPrimary)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "DJ Mixing",
                            tint = TealPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "DJ CROSSFADING",
                            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                            color = TealPrimary
                        )
                    }
                    Text(
                        text = "${(crossfadeProgress * 100).toInt()}%",
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = TextLight
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Blending into: ${incomingTrack?.title ?: "Next Song"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { crossfadeProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = TealPrimary,
                    trackColor = SpaceDarkBg
                )
            }
        }
    }
}

// FULL SCREEN EXPANDED PLAYER (Beautiful dark player with EQ, Audio Effects, Pitch, Speed, Lyrics, and Tag Editor!)
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun FullPlayerSheet(
    track: MusicTrack,
    viewModel: MusicViewModel,
    onDismiss: () -> Unit,
    onMoreClicked: (MusicTrack) -> Unit
) {
    val strings = LocalAppStrings.current
    val isPlaying by viewModel.playbackManager.isPlaying.collectAsState()
    val progress by viewModel.playbackManager.playbackProgress.collectAsState()
    val currentSecs by viewModel.playbackManager.currentPositionSec.collectAsState()
    val speedFactor by viewModel.playbackManager.speed.collectAsState()
    val pitchFactor by viewModel.playbackManager.pitch.collectAsState()
    val repeatMode by viewModel.playbackManager.repeatMode.collectAsState()
    val isShuffle by viewModel.playbackManager.isShuffle.collectAsState()
    val crossfadeSec by viewModel.playbackManager.crossfadeSec.collectAsState()
    val isGapless by viewModel.playbackManager.gaplessEnabled.collectAsState()
    val crossfadeEnabled by viewModel.playbackManager.crossfadeEnabled.collectAsState()
    val djEffectsEnabled by viewModel.playbackManager.djEffectsEnabled.collectAsState()
    val isDjEffectExecuting by viewModel.playbackManager.isDjEffectExecuting.collectAsState()
    val activeDjEffectName by viewModel.playbackManager.activeDjEffectName.collectAsState()
    val djModeEnabled by viewModel.playbackManager.djModeEnabled.collectAsState()
    val djCurveType by viewModel.playbackManager.djCurveType.collectAsState()
    val isCrossfading by viewModel.playbackManager.isCrossfading.collectAsState()
    val crossfadeProgress by viewModel.playbackManager.crossfadeProgress.collectAsState()
    val incomingTrack by viewModel.playbackManager.incomingTrack.collectAsState()
    
    val eqGains by viewModel.playbackManager.eqGains.collectAsState()
    val bassBoost by viewModel.playbackManager.bassBoostStrength.collectAsState()
    val virtualizer by viewModel.playbackManager.virtualizerStrength.collectAsState()
    val reverbPreset by viewModel.playbackManager.reverbPreset.collectAsState()
    val balance by viewModel.playbackManager.balance.collectAsState()
    val sleepTimerRemaining by viewModel.playbackManager.sleepTimerMinutes.collectAsState()

    var showEqPanel by remember { mutableStateOf(false) }
    var showDjPanel by remember { mutableStateOf(false) }
    var showLyricsPanel by remember { mutableStateOf(false) }
    var showTimerPanel by remember { mutableStateOf(false) }
    var showDetailsPanel by remember { mutableStateOf(false) }

    // Rotating album art animation when playing
    val infiniteTransition = rememberInfiniteTransition(label = "disc_spin")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Register demand for the rotating player cover ad (ca-app-pub-8155064094205693/9975551499)
    rememberNativeAdScreenDemand(
        screenKey = "full_player_cover",
        itemCount = 1,
        adUnitId = NATIVE_AD_UNIT_COVER,
        cadence = 1,
        maxSlots = 1
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.apply {
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setBackgroundDrawableResource(android.R.color.transparent)
                setDimAmount(0f)
                WindowCompat.setDecorFitsSystemWindows(this, false)
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("full_player_surface"),
            color = SpaceDarkBg
        ) {
            ProvideScrollAdViewport { viewportModifier ->
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(viewportModifier)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .displayCutoutPadding(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val horizontalPadding = if (maxWidth < 360.dp) 16.dp else 24.dp
                    val coverSize = minOf(
                        maxWidth - (horizontalPadding * 2) - 24.dp,
                        maxHeight * 0.36f
                    ).coerceIn(180.dp, 300.dp)
                    val verticalGap = if (maxHeight < 640.dp) 12.dp else 20.dp

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = horizontalPadding, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top
                    ) {
                // Top controls bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Hide",
                            tint = TextLight,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextMuted
                    )

                    IconButton(onClick = { onDismiss(); onMoreClicked(track) }) {
                        Icon(imageVector = Icons.Filled.MoreVert, contentDescription = "More", tint = TextLight)
                    }
                }

                Spacer(modifier = Modifier.height(verticalGap))

                // Beautiful Real Album Cover art centered with optional spinning/elevation frame
                Box(
                    modifier = Modifier
                        .size(coverSize)
                        .clip(RoundedCornerShape(32.dp))
                        .background(SpaceCardBg),
                    contentAlignment = Alignment.Center
                ) {
                    TrackAlbumArt(
                        track = track,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (isPlaying) Modifier.rotate(rotationAngle * 0.1f) else Modifier)
                    )
                    
                    if (track.genre.isNotBlank()) {
                        Text(
                            text = track.genre.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    val coverAdSlot = rememberManagedNativeAdSlot(
                        screenKey = "full_player_cover",
                        adUnitId = NATIVE_AD_UNIT_COVER,
                        adIndex = 0
                    )
                    PlayerCoverNativeAd(
                        adEntry = coverAdSlot.entry,
                        isPlaying = isPlaying,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(coverAdSlot.visibilityModifier)
                    )
                }

                Spacer(modifier = Modifier.height(verticalGap))

                // Track title & metadata
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextLight,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${track.artist} • ${track.album}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )

                // Live DJ Effect Performance Badge
                AnimatedVisibility(visible = djEffectsEnabled && isDjEffectExecuting && activeDjEffectName != null) {
                    Surface(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .align(Alignment.CenterHorizontally),
                        shape = RoundedCornerShape(16.dp),
                        color = TealPrimary.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, TealPrimary)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = TealPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "DJ Effect: $activeDjEffectName",
                                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = TealPrimary
                            )
                        }
                    }
                }

                // Live DJ Crossfading Banner
                DjCrossfadingBannerCard(
                    isCrossfading = isCrossfading,
                    crossfadeProgress = crossfadeProgress,
                    incomingTrack = incomingTrack,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Interactive icons panel: Equalizer, Lyrics, Sleep Timer, Favorites, Track Info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Favorite icon
                    IconButton(onClick = { viewModel.toggleFavorite(track) }) {
                        Icon(
                            imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (track.isFavorite) TealPrimary else TextMuted
                        )
                    }

                    // Equalizer & Audio Effects Trigger
                    IconButton(onClick = { showEqPanel = !showEqPanel }) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Equalizer & DSP",
                            tint = if (showEqPanel) TealPrimary else TextLight
                        )
                    }

                    // DJ Effects & Crossfade Trigger
                    IconButton(
                        onClick = { showDjPanel = !showDjPanel },
                        modifier = Modifier.testTag("now_playing_dj_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = strings.djEffects,
                            tint = if (showDjPanel || isCrossfading || (djEffectsEnabled && isDjEffectExecuting)) TealPrimary else if (djEffectsEnabled) TextLight else TextMuted
                        )
                    }

                    // Lyrics Trigger
                    IconButton(onClick = { showLyricsPanel = !showLyricsPanel }) {
                        Icon(
                            imageVector = Icons.Filled.LibraryBooks,
                            contentDescription = "Lyrics",
                            tint = if (showLyricsPanel) TealPrimary else TextLight
                        )
                    }

                    // Sleep Timer Trigger
                    IconButton(onClick = { showTimerPanel = !showTimerPanel }) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Snooze,
                                contentDescription = "Sleep timer",
                                tint = if (sleepTimerRemaining > 0) TealPrimary else TextLight
                            )
                            if (sleepTimerRemaining > 0) {
                                Text(
                                    text = sleepTimerRemaining.toString(),
                                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = AmberAccent,
                                    modifier = Modifier.offset(x = 10.dp, y = (-10).dp)
                                )
                            }
                        }
                    }

                    // Track Metadata Specs Trigger
                    IconButton(onClick = { showDetailsPanel = !showDetailsPanel }) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "Audio Info",
                            tint = if (showDetailsPanel) TealPrimary else TextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Audio Info/Specs Panel
                AnimatedVisibility(visible = showDetailsPanel) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = SpaceCardBg)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Audio Format & File Info",
                                fontWeight = FontWeight.Bold,
                                color = TealPrimary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Bitrate:", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                                Text("${track.bitrate} kbps", color = TextLight, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Sample Rate:", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                                Text("${track.sampleRate} Hz", color = TextLight, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Year / Track:", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                                Text("${track.year} (Track #${track.trackNumber})", color = TextLight, style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Folder Path:", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                            Text(track.folder, color = TextLight, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Live Equalizer, BassBoost, Virtualizer & Crossfade panel
                AnimatedVisibility(visible = showEqPanel) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = SpaceCardBg)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "5-Band Equalizer & Audio FX",
                                    fontWeight = FontWeight.Bold,
                                    color = TealPrimary
                                )
                                var showPresetDropdown by remember { mutableStateOf(false) }
                                Box {
                                    TextButton(onClick = { showPresetDropdown = true }) {
                                        Text("Presets", color = TealPrimary)
                                    }
                                    DropdownMenu(
                                        expanded = showPresetDropdown,
                                        onDismissRequest = { showPresetDropdown = false },
                                        modifier = Modifier.background(SpaceCardBg)
                                    ) {
                                        val presets = listOf("Flat", "Bass Booster", "Vocal Booster", "Pop", "Rock", "Classical")
                                        presets.forEach { preset ->
                                            DropdownMenuItem(
                                                text = { Text(preset, color = TextLight) },
                                                onClick = {
                                                    viewModel.playbackManager.setEqualizerPreset(preset)
                                                    showPresetDropdown = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // 5 EQ Frequency band sliders
                            val bandLabels = listOf("60Hz", "230Hz", "910Hz", "4kHz", "14kHz")
                            for (b in 0 until 5) {
                                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(text = bandLabels[b], style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                        val dbVal = eqGains.getOrElse(b) { 0f }
                                        Text(
                                            text = "${if (dbVal >= 0) "+" else ""}${dbVal.toInt()} dB",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TealPrimary
                                        )
                                    }
                                    Slider(
                                        value = eqGains.getOrElse(b) { 0f },
                                        onValueChange = { newVal ->
                                            val currentGains = eqGains.copyOf()
                                            if (b in currentGains.indices) {
                                                currentGains[b] = newVal
                                                viewModel.playbackManager.updateEqualizerGains(currentGains)
                                            }
                                        },
                                        valueRange = -12f..12f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = TealPrimary,
                                            activeTrackColor = TealPrimary,
                                            inactiveTrackColor = SpaceDarkBg
                                        )
                                    )
                                }
                            }

                            HorizontalDivider(color = SpaceDarkBg, modifier = Modifier.padding(vertical = 12.dp))

                            // Bass Boost & 3D Virtualizer
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Bass Boost", style = MaterialTheme.typography.bodySmall, color = TextLight, fontWeight = FontWeight.Bold)
                                Text("${(bassBoost / 10).toInt()}%", style = MaterialTheme.typography.bodySmall, color = TealPrimary)
                            }
                            Slider(
                                value = bassBoost.toFloat(),
                                onValueChange = { viewModel.playbackManager.setBassBoost(it.toInt()) },
                                valueRange = 0f..1000f,
                                colors = SliderDefaults.colors(thumbColor = TealPrimary, activeTrackColor = TealPrimary, inactiveTrackColor = SpaceDarkBg)
                            )

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("3D Virtualizer", style = MaterialTheme.typography.bodySmall, color = TextLight, fontWeight = FontWeight.Bold)
                                Text("${(virtualizer / 10).toInt()}%", style = MaterialTheme.typography.bodySmall, color = TealPrimary)
                            }
                            Slider(
                                value = virtualizer.toFloat(),
                                onValueChange = { viewModel.playbackManager.setVirtualizer(it.toInt()) },
                                valueRange = 0f..1000f,
                                colors = SliderDefaults.colors(thumbColor = TealPrimary, activeTrackColor = TealPrimary, inactiveTrackColor = SpaceDarkBg)
                            )

                            HorizontalDivider(color = SpaceDarkBg, modifier = Modifier.padding(vertical = 12.dp))

                            // Professional DJ Crossfade Controls inside EQ Panel
                            DjCrossfadeSettingsSection(viewModel = viewModel)
                        }
                    }
                }

                // Dedicated DJ Crossfade Panel
                AnimatedVisibility(visible = showDjPanel) {
                    DjCrossfadeSettingsCard(viewModel = viewModel)
                }

                // Interactive Sleep Timer setup panel
                AnimatedVisibility(visible = showTimerPanel) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = SpaceCardBg)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Setup Sleep Timer",
                                fontWeight = FontWeight.Bold,
                                color = TealPrimary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                val times = listOf(0, 5, 15, 30, 45, 60)
                                times.forEach { t ->
                                    Button(
                                        onClick = {
                                            if (t == 0) {
                                                viewModel.playbackManager.stopSleepTimer()
                                            } else {
                                                viewModel.playbackManager.startSleepTimer(t)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (sleepTimerRemaining == t) TealPrimary else SpaceDarkBg
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Text(
                                            text = if (t == 0) "OFF" else "${t}m",
                                            color = if (sleepTimerRemaining == t) OnTeal else TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Interactive Lyric Panel dialog overlay
                AnimatedVisibility(visible = showLyricsPanel) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = SpaceCardBg)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Song Lyrics",
                                fontWeight = FontWeight.Bold,
                                color = TealPrimary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            val cleanLyrics = track.lyrics.ifBlank { "No lyrics saved. Tap the 3-dot menu on top right to edit tags & lyrics." }
                            Text(
                                text = cleanLyrics,
                                style = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, color = TextLight),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .verticalScroll(rememberScrollState())
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live DJ Effect Performance Pads (Instant Audition)
                if (djEffectsEnabled) {
                    DjEffectPads(
                        viewModel = viewModel,
                        isCompact = true,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                // Seek bar & Timers
                Column {
                    Slider(
                        value = progress,
                        onValueChange = { newVal -> viewModel.playbackManager.seekToProgress(newVal) },
                        colors = SliderDefaults.colors(
                            thumbColor = TealPrimary,
                            activeTrackColor = TealPrimary,
                            inactiveTrackColor = SpaceCardBg
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = formatTime(currentSecs), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        Text(text = formatTime(track.durationSec), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Complete Physical controls: Shuffle, Previous, Play/Pause, Next, Repeat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Shuffle toggle button
                    IconButton(onClick = { viewModel.playbackManager.toggleShuffle() }) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (isShuffle) TealPrimary else TextMuted,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    // Previous button
                    IconButton(onClick = { viewModel.playbackManager.playPrev() }) {
                        Icon(imageVector = Icons.Filled.SkipPrevious, contentDescription = "Prev", tint = TextLight, modifier = Modifier.size(44.dp))
                    }

                    // Main Play/Pause button
                    IconButton(
                        onClick = { viewModel.playbackManager.togglePlayPause() },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Play",
                            tint = OnTeal,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    // Next button
                    IconButton(onClick = { viewModel.playbackManager.playNext() }) {
                        Icon(imageVector = Icons.Filled.SkipNext, contentDescription = "Next", tint = TextLight, modifier = Modifier.size(44.dp))
                    }

                    // Repeat toggle button (OFF, ALL, ONE)
                    IconButton(onClick = { viewModel.playbackManager.toggleRepeatMode() }) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (repeatMode) {
                                    RepeatMode.ONE -> Icons.Filled.RepeatOne
                                    else -> Icons.Filled.Repeat
                                },
                                contentDescription = "Repeat",
                                tint = if (repeatMode != RepeatMode.NONE) TealPrimary else TextMuted,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Single consolidated button that defines Tempo speed & Acoustic pitch, showing them when clicked
                var showTempoPitchPanel by remember { mutableStateOf(false) }

                OutlinedButton(
                    onClick = { showTempoPitchPanel = !showTempoPitchPanel },
                    modifier = Modifier.testTag("tempo_pitch_toggle_button"),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (showTempoPitchPanel || speedFactor != 1.0f || pitchFactor != 1.0f) TealPrimary.copy(alpha = 0.15f) else SpaceCardBg,
                        contentColor = if (showTempoPitchPanel || speedFactor != 1.0f || pitchFactor != 1.0f) TealPrimary else TextLight
                    ),
                    border = BorderStroke(1.dp, if (showTempoPitchPanel || speedFactor != 1.0f || pitchFactor != 1.0f) TealPrimary else TextMuted.copy(alpha = 0.4f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Tempo and Pitch",
                        modifier = Modifier.size(18.dp),
                        tint = if (showTempoPitchPanel || speedFactor != 1.0f || pitchFactor != 1.0f) TealPrimary else TextLight
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (speedFactor != 1.0f || pitchFactor != 1.0f)
                            "${strings.speedAndPitch} (${String.format("%.2fx", speedFactor)} / ${String.format("%.2fx", pitchFactor)})"
                        else
                            strings.speedAndPitch,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (showTempoPitchPanel) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (showTempoPitchPanel || speedFactor != 1.0f || pitchFactor != 1.0f) TealPrimary else TextMuted
                    )
                }

                AnimatedVisibility(visible = showTempoPitchPanel) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        colors = CardDefaults.cardColors(containerColor = SpaceCardBg),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Speed, "speed", tint = TealPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${strings.playbackSpeed} (Tempo)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextLight,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = String.format("%.2fx", speedFactor),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TealPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = speedFactor,
                                onValueChange = { viewModel.playbackManager.setSpeed(it) },
                                valueRange = 0.25f..3.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = TealPrimary,
                                    activeTrackColor = TealPrimary,
                                    inactiveTrackColor = SpaceDarkBg
                                )
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.GraphicEq, "pitch", tint = TealPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${strings.pitch} (Acoustic Pitch)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextLight,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = String.format("%.2fx", pitchFactor),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TealPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = pitchFactor,
                                onValueChange = { viewModel.playbackManager.setPitch(it) },
                                valueRange = 0.5f..2.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = TealPrimary,
                                    activeTrackColor = TealPrimary,
                                    inactiveTrackColor = SpaceDarkBg
                                )
                            )

                            if (speedFactor != 1.0f || pitchFactor != 1.0f) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            viewModel.playbackManager.setSpeed(1.0f)
                                            viewModel.playbackManager.setPitch(1.0f)
                                        }
                                    ) {
                                        Text("Reset (1.0x)", color = TealPrimary, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
                }
            }
        }
    }
}

// CONTEXT MENU FOR TRACK OPTIONS
@Composable
fun TrackOptionsDialog(
    track: MusicTrack,
    onDismiss: () -> Unit,
    onEditTags: () -> Unit,
    onDeleteSong: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpaceCardBg,
        title = {
            Column {
                Text(text = track.title, color = TextLight, fontWeight = FontWeight.Bold)
                Text(text = "${track.artist} • ${track.album}", color = TextMuted, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {},
        dismissButton = {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                TextButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Filled.Favorite, contentDescription = "Fav", tint = TealPrimary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(if (track.isFavorite) "${strings.delete}: ${strings.favorites}" else strings.favorites, color = TextLight)
                    }
                }
                TextButton(
                    onClick = onAddToPlaylist,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Filled.PlaylistAdd, contentDescription = "Add Playlist", tint = TealPrimary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(strings.addToPlaylist, color = TextLight)
                    }
                }
                TextButton(
                    onClick = onEditTags,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Filled.Edit, contentDescription = "Edit Tags", tint = TealPrimary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(strings.editTags, color = TextLight)
                    }
                }
                TextButton(
                    onClick = onDeleteSong,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("track_option_delete_song")
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = strings.deleteTrack,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(strings.deleteTrack, color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(36.dp))
                        Text(strings.close, color = TextMuted)
                    }
                }
            }
        }
    )
}

// CONTEXT PLAYLIST SELECTOR
@Composable
fun AddToPlaylistDialog(
    playlists: List<Playlist>,
    track: MusicTrack,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SpaceCardBg,
        title = { Text(strings.addToPlaylist, color = TextLight) },
        text = {
            if (playlists.isEmpty()) {
                Text(strings.noPlaylistsFound, color = TextMuted)
            } else {
                LazyColumn {
                    items(playlists) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(playlist.playlistId) }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.PlaylistPlay, "p", tint = TealPrimary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(playlist.name, color = TextLight, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel, color = TextMuted) }
        }
    )
}

// REAL METADATA TAG EDITOR (SQLite saveable!)
@Composable
fun TagEditorDialog(
    track: MusicTrack,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf(track.title) }
    var artist by remember { mutableStateOf(track.artist) }
    var album by remember { mutableStateOf(track.album) }
    var genre by remember { mutableStateOf(track.genre) }
    var year by remember { mutableStateOf(track.year) }
    var trackNumber by remember { mutableStateOf(track.trackNumber) }
    var lyrics by remember { mutableStateOf(track.lyrics) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp),
            shape = RoundedCornerShape(12.dp),
            color = SpaceCardBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                Text(
                    text = strings.editTags,
                    fontWeight = FontWeight.Bold,
                    color = TealPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.titleLabel) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TealPrimary, unfocusedBorderColor = TextMuted, focusedTextColor = TextLight, unfocusedTextColor = TextLight
                    ),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )

                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text(strings.artistLabel) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TealPrimary, unfocusedBorderColor = TextMuted, focusedTextColor = TextLight, unfocusedTextColor = TextLight
                    ),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )

                OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text(strings.albumLabel) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TealPrimary, unfocusedBorderColor = TextMuted, focusedTextColor = TextLight, unfocusedTextColor = TextLight
                    ),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )

                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = genre,
                        onValueChange = { genre = it },
                        label = { Text(strings.genreLabel) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TealPrimary, unfocusedBorderColor = TextMuted, focusedTextColor = TextLight, unfocusedTextColor = TextLight
                        ),
                        modifier = Modifier.weight(1f).padding(end = 4.dp, top = 4.dp, bottom = 4.dp)
                    )
                    OutlinedTextField(
                        value = year,
                        onValueChange = { year = it },
                        label = { Text(strings.yearLabel) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TealPrimary, unfocusedBorderColor = TextMuted, focusedTextColor = TextLight, unfocusedTextColor = TextLight
                        ),
                        modifier = Modifier.weight(1f).padding(start = 4.dp, top = 4.dp, bottom = 4.dp)
                    )
                }

                OutlinedTextField(
                    value = trackNumber,
                    onValueChange = { trackNumber = it },
                    label = { Text("No.") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TealPrimary, unfocusedBorderColor = TextMuted, focusedTextColor = TextLight, unfocusedTextColor = TextLight
                    ),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )

                OutlinedTextField(
                    value = lyrics,
                    onValueChange = { lyrics = it },
                    label = { Text(strings.lyricsLabel) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TealPrimary, unfocusedBorderColor = TextMuted, focusedTextColor = TextLight, unfocusedTextColor = TextLight
                    ),
                    modifier = Modifier.fillMaxWidth().height(150.dp).padding(vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(strings.cancel, color = TextMuted) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val map = mapOf(
                                "title" to title,
                                "artist" to artist,
                                "album" to album,
                                "genre" to genre,
                                "year" to year,
                                "trackNumber" to trackNumber,
                                "lyrics" to lyrics
                            )
                            onSave(map)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                    ) {
                        Text(strings.saveChanges, color = OnTeal)
                    }
                }
            }
        }
    }
}

// PLAYLIST DETAIL DISPLAYER
@Composable
fun PlaylistDetailDialog(
    playlist: Playlist,
    allTracks: List<MusicTrack>,
    isOccludedByHigherModal: Boolean = false,
    isCrossfading: Boolean = false,
    crossfadeProgress: Float = 0f,
    incomingTrack: MusicTrack? = null,
    onDismiss: () -> Unit,
    onRemoveTrack: (Int) -> Unit,
    onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit
) {
    val ids = playlist.trackIdsString.split(",").filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
    val trackMap = allTracks.associateBy { it.id }
    val playlistTracks = ids.mapNotNull { trackMap[it] }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp),
            shape = RoundedCornerShape(12.dp),
            color = SpaceCardBg
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(playlist.name, fontWeight = FontWeight.Bold, color = TealPrimary, style = MaterialTheme.typography.titleMedium)
                        Text("${playlistTracks.size} songs connected", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, "close", tint = TextLight)
                    }
                }

                DjCrossfadingBannerCard(
                    isCrossfading = isCrossfading,
                    crossfadeProgress = crossfadeProgress,
                    incomingTrack = incomingTrack,
                    modifier = Modifier.padding(top = 8.dp)
                )

                HorizontalDivider(color = SpaceDarkBg, modifier = Modifier.padding(vertical = 12.dp))

                if (playlistTracks.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("No tracks added. Go to Songs list and pick 'Add to Custom Playlist' from options!", color = TextMuted, textAlign = TextAlign.Center)
                    }
                } else {
                    val playlistScreenKey = "playlist_detail_${playlist.playlistId}"
                    rememberNativeAdScreenDemand(
                        screenKey = playlistScreenKey,
                        itemCount = playlistTracks.size,
                        adUnitId = NATIVE_AD_UNIT_5,
                        cadence = 10,
                        deferInitialLoad = true
                    )
                    val playlistItemsWithAds = remember(playlistTracks) {
                        buildSongItemsWithAds(realItems = playlistTracks)
                    }

                    ProvideScrollAdViewport(isExtraOccluded = isOccludedByHigherModal) { viewportModifier ->
                        LazyColumn(modifier = Modifier.weight(1f).then(viewportModifier)) {
                            items(
                                items = playlistItemsWithAds,
                                key = { wrapper ->
                                    when (wrapper) {
                                        is SongListItemWrapper.SongItem -> "${playlistScreenKey}_song_${wrapper.track.id}_${wrapper.occurrence}"
                                        is SongListItemWrapper.NativeAdItem -> "${playlistScreenKey}_ad_${wrapper.adIndex}"
                                    }
                                }
                            ) { wrapper ->
                                when (wrapper) {
                                    is SongListItemWrapper.SongItem -> {
                                        val track = wrapper.track
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onPlayTrack(track, playlistTracks) }
                                                .padding(vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                TrackAlbumArt(
                                                    track = track,
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column {
                                                    Text(track.title, color = TextLight, fontWeight = FontWeight.Bold)
                                                    Text(track.artist, color = TextMuted, style = MaterialTheme.typography.bodySmall)
                                                }
                                            }

                                            IconButton(onClick = { onRemoveTrack(track.id) }) {
                                                Icon(Icons.Filled.Delete, "remove", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        HorizontalDivider(color = SpaceDarkBg.copy(alpha = 0.5f))
                                    }
                                    is SongListItemWrapper.NativeAdItem -> {
                                        // Show ad after every 10 songs in playlist using unique slot assignment
                                        val slot = rememberManagedNativeAdSlot(
                                            screenKey = playlistScreenKey,
                                            adUnitId = NATIVE_AD_UNIT_5,
                                            adIndex = wrapper.adIndex
                                        )
                                        SongNativeAdRow(
                                            adEntry = slot.entry,
                                            modifier = slot.visibilityModifier
                                        )
                                        if (slot.entry != null) {
                                            HorizontalDivider(color = SpaceDarkBg.copy(alpha = 0.5f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Interactive DJ Effect Performance Pads (Live Audition & Testing)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun DjEffectPads(
    viewModel: MusicViewModel,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false
) {
    val isPlaying by viewModel.playbackManager.isPlaying.collectAsState()
    val isDjEffectExecuting by viewModel.playbackManager.isDjEffectExecuting.collectAsState()
    val activeDjEffectName by viewModel.playbackManager.activeDjEffectName.collectAsState()
    val awarenessType by viewModel.smartAudioContentType.collectAsState()

    val effects = listOf(
        Triple(DjEffectType.FLANGER, "Flanger", Icons.Filled.AutoAwesome),
        Triple(DjEffectType.FILTER_SWEEP, "Filter Sweep", Icons.Filled.Tune),
        Triple(DjEffectType.BEAT_FILTER, "Beat Filter", Icons.Filled.PlayArrow)
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Live DJ FX Pads",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextLight,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                // Real-Time Smart Music Awareness Badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when (awarenessType) {
                        com.example.audio.SmartAudioClassifier.AudioContentType.BEAT_ONLY -> TealPrimary.copy(alpha = 0.20f)
                        com.example.audio.SmartAudioClassifier.AudioContentType.BEAT_AND_VOCALS -> AmberAccent.copy(alpha = 0.20f)
                        com.example.audio.SmartAudioClassifier.AudioContentType.SPOKEN_VOICE -> Color(0xFF9C27B0).copy(alpha = 0.20f)
                        com.example.audio.SmartAudioClassifier.AudioContentType.ACAPELLA_SINGING -> Color(0xFF2196F3).copy(alpha = 0.20f)
                        com.example.audio.SmartAudioClassifier.AudioContentType.INSTRUMENTAL_MELODIC -> Color(0xFF4CAF50).copy(alpha = 0.20f)
                        com.example.audio.SmartAudioClassifier.AudioContentType.UNCERTAIN -> SpaceCardBg
                    },
                    border = BorderStroke(
                        1.dp,
                        when (awarenessType) {
                            com.example.audio.SmartAudioClassifier.AudioContentType.BEAT_ONLY -> TealPrimary
                            com.example.audio.SmartAudioClassifier.AudioContentType.BEAT_AND_VOCALS -> AmberAccent
                            com.example.audio.SmartAudioClassifier.AudioContentType.SPOKEN_VOICE -> Color(0xFFBA68C8)
                            com.example.audio.SmartAudioClassifier.AudioContentType.ACAPELLA_SINGING -> Color(0xFF64B5F6)
                            com.example.audio.SmartAudioClassifier.AudioContentType.INSTRUMENTAL_MELODIC -> Color(0xFF81C784)
                            com.example.audio.SmartAudioClassifier.AudioContentType.UNCERTAIN -> TextMuted.copy(alpha = 0.3f)
                        }
                    )
                ) {
                    Text(
                        text = "● ${awarenessType.displayName}",
                        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = when (awarenessType) {
                            com.example.audio.SmartAudioClassifier.AudioContentType.BEAT_ONLY -> TealPrimary
                            com.example.audio.SmartAudioClassifier.AudioContentType.BEAT_AND_VOCALS -> AmberAccent
                            com.example.audio.SmartAudioClassifier.AudioContentType.SPOKEN_VOICE -> Color(0xFFCE93D8)
                            com.example.audio.SmartAudioClassifier.AudioContentType.ACAPELLA_SINGING -> Color(0xFF90CAF9)
                            com.example.audio.SmartAudioClassifier.AudioContentType.INSTRUMENTAL_MELODIC -> Color(0xFFA5D6A7)
                            com.example.audio.SmartAudioClassifier.AudioContentType.UNCERTAIN -> TextMuted
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            if (isDjEffectExecuting && activeDjEffectName != null) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = AmberAccent,
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    Text(
                        text = "LIVE: $activeDjEffectName",
                        style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = SpaceDarkBg,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = "Tap pad to audition",
                    style = TextStyle(fontSize = 10.sp, color = TextMuted)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (isCompact) {
            // Horizontal scrollable strip for Now Playing screen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                effects.forEach { (effect, label, icon) ->
                    val isActive = isDjEffectExecuting && activeDjEffectName == effect.displayName
                    Surface(
                        onClick = {
                            if (!isPlaying) {
                                viewModel.playbackManager.togglePlayPause()
                            }
                            viewModel.playbackManager.triggerManualDjEffect(effect)
                        },
                        modifier = Modifier.testTag("dj_pad_${effect.name.lowercase()}"),
                        shape = RoundedCornerShape(8.dp),
                        color = if (isActive) TealPrimary else SpaceCardBg,
                        border = BorderStroke(1.dp, if (isActive) AmberAccent else TealPrimary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isActive) OnTeal else TealPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = if (isActive) OnTeal else TextLight
                            )
                        }
                    }
                }
            }
        } else {
            // 2 rows of 3 buttons for Settings Dialog / Cards
            val chunked = effects.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                chunked.forEach { rowEffects ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowEffects.forEach { (effect, label, icon) ->
                            val isActive = isDjEffectExecuting && activeDjEffectName == effect.displayName
                            Surface(
                                onClick = {
                                    if (!isPlaying) {
                                        viewModel.playbackManager.togglePlayPause()
                                    }
                                    viewModel.playbackManager.triggerManualDjEffect(effect)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dj_pad_${effect.name.lowercase()}"),
                                shape = RoundedCornerShape(8.dp),
                                color = if (isActive) TealPrimary else SpaceCardBg,
                                border = BorderStroke(1.dp, if (isActive) AmberAccent else TealPrimary.copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = if (isActive) OnTeal else TealPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = label,
                                        style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                        color = if (isActive) OnTeal else TextLight,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Professional DJ Crossfade Components
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun DjCrossfadeSettingsSection(
    viewModel: MusicViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val djEffectsEnabled by viewModel.playbackManager.djEffectsEnabled.collectAsState()
    val isDjEffectExecuting by viewModel.playbackManager.isDjEffectExecuting.collectAsState()
    val activeDjEffectName by viewModel.playbackManager.activeDjEffectName.collectAsState()
    val crossfadeEnabled by viewModel.playbackManager.crossfadeEnabled.collectAsState()
    val crossfadeSec by viewModel.playbackManager.crossfadeSec.collectAsState()
    val djModeEnabled by viewModel.playbackManager.djModeEnabled.collectAsState()
    val djCurveType by viewModel.playbackManager.djCurveType.collectAsState()
    val isGapless by viewModel.playbackManager.gaplessEnabled.collectAsState()

    var localSliderSec by remember(crossfadeSec) { mutableFloatStateOf(crossfadeSec.toFloat()) }

    LaunchedEffect(Unit) {
        CrossfadeRewardedAdManager.preload(context)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // ─────────────────────────────────────────────────────────────────────
        // 1. DJ Effects Switch (Master Toggle for Smart Random DJ Performance Engine)
        // ─────────────────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (djEffectsEnabled) TealPrimary.copy(alpha = 0.08f) else Color.Transparent)
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = strings.djEffects,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextLight
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (djEffectsEnabled) TealPrimary else SpaceDarkBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (djEffectsEnabled) "ON" else "OFF",
                            style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = if (djEffectsEnabled) OnTeal else TextMuted
                        )
                    }

                    if (djEffectsEnabled && isDjEffectExecuting && activeDjEffectName != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(AmberAccent)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "LIVE: $activeDjEffectName",
                                style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = SpaceDarkBg
                            )
                        }
                    }
                }
                Text(
                    text = strings.djEffectsSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            Switch(
                checked = djEffectsEnabled,
                onCheckedChange = { isChecked ->
                    viewModel.playbackManager.setDjEffectsEnabled(isChecked)
                },
                modifier = Modifier.testTag("dj_effects_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = OnTeal,
                    checkedTrackColor = TealPrimary
                )
            )
        }

        if (djEffectsEnabled) {
            Spacer(modifier = Modifier.height(12.dp))
            DjEffectPads(viewModel = viewModel, isCompact = false)
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = SpaceDarkBg.copy(alpha = 0.6f))
        Spacer(modifier = Modifier.height(12.dp))

        // Crossfade ON / OFF Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Crossfade",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextLight
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (crossfadeEnabled && crossfadeSec > 0) TealPrimary else SpaceDarkBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (crossfadeEnabled && crossfadeSec > 0) "ON" else "OFF",
                            style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = if (crossfadeEnabled && crossfadeSec > 0) OnTeal else TextMuted
                        )
                    }
                }
                Text(
                    text = "Seamless continuous mixing between songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            Switch(
                checked = crossfadeEnabled && crossfadeSec > 0,
                onCheckedChange = { isChecked ->
                    viewModel.playbackManager.setCrossfadeEnabled(isChecked)
                    if (isChecked && crossfadeSec == 0) {
                        viewModel.playbackManager.setCrossfadeSec(20)
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = OnTeal,
                    checkedTrackColor = TealPrimary
                )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Transition Duration Display & Preset buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Transition Duration",
                style = MaterialTheme.typography.bodySmall,
                color = TextLight,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (!crossfadeEnabled || crossfadeSec == 0) "Off (0 seconds)" else "${crossfadeSec} seconds",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = TealPrimary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Preset Duration Chips: Off (0s), 3s, 5s, 8s, 10s, 12s, 15s, 20s (Default)
        val durationOptions = listOf(0, 3, 5, 8, 10, 12, 15, 20)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            durationOptions.forEach { sec ->
                val isSelected = crossfadeEnabled && (crossfadeSec == sec)
                val label = if (sec == 0) "Off" else "${sec}s"
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        // Only trigger rewarded ad when user actually changes to another second
                        if (sec != crossfadeSec) {
                            CrossfadeRewardedAdManager.showAd(context) {
                                viewModel.playbackManager.setCrossfadeSec(sec)
                                if (sec == 0) {
                                    viewModel.playbackManager.setCrossfadeEnabled(false)
                                } else {
                                    viewModel.playbackManager.setCrossfadeEnabled(true)
                                }
                            }
                        }
                    },
                    label = {
                        Text(
                            text = if (sec == 20) "$label (Default)" else label,
                            style = TextStyle(fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TealPrimary,
                        selectedLabelColor = OnTeal,
                        containerColor = SpaceDarkBg,
                        labelColor = TextLight
                    ),
                    border = BorderStroke(1.dp, if (isSelected) TealPrimary else SpaceDarkBg)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Duration Slider (0 to 20 seconds) - rewarded ad only when user changes to another second
        Slider(
            value = (if (crossfadeEnabled) localSliderSec else 0f).coerceIn(0f, 20f),
            onValueChange = { newVal ->
                localSliderSec = newVal
            },
            onValueChangeFinished = {
                val s = localSliderSec.toInt()
                // Only trigger rewarded ad when user actually changes to another second
                if (s != crossfadeSec) {
                    CrossfadeRewardedAdManager.showAd(context) {
                        viewModel.playbackManager.setCrossfadeSec(s)
                        if (s > 0) {
                            viewModel.playbackManager.setCrossfadeEnabled(true)
                        } else {
                            viewModel.playbackManager.setCrossfadeEnabled(false)
                        }
                    }
                }
            },
            valueRange = 0f..20f,
            steps = 19,
            colors = SliderDefaults.colors(
                thumbColor = TealPrimary,
                activeTrackColor = TealPrimary,
                inactiveTrackColor = SpaceDarkBg
            )
        )

        // Guide text per specification
        Text(
            text = "Short transitions: 3–5 seconds. Balanced transitions: 8–10 seconds. Long transitions: 12–20 seconds.",
            style = TextStyle(fontSize = 11.sp, color = TextMuted),
            modifier = Modifier.padding(bottom = 12.dp)
        )

        HorizontalDivider(color = SpaceDarkBg, modifier = Modifier.padding(vertical = 8.dp))

        // Advanced DJ Equal-Power Curves
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Equal-Power Volume Curve",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextLight,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Maintains constant perceived acoustic volume during mixing",
                    style = TextStyle(fontSize = 10.sp, color = TextMuted)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val curves = listOf(
                DjCurveType.EQUAL_POWER to "Equal-Power (DJ)",
                DjCurveType.EXPONENTIAL to "Exponential",
                DjCurveType.LINEAR to "Linear"
            )
            curves.forEach { (type, title) ->
                val isSelected = djCurveType.equals(type.name, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.playbackManager.setDjCurveType(type.name) },
                    label = {
                        Text(
                            text = title,
                            style = TextStyle(fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TealPrimary,
                        selectedLabelColor = OnTeal,
                        containerColor = SpaceDarkBg,
                        labelColor = TextLight
                    ),
                    border = BorderStroke(1.dp, if (isSelected) TealPrimary else SpaceDarkBg)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Gapless Transition Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Gapless Playback Fallback",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextLight,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Zero silence track changeover when crossfade is Off",
                    style = TextStyle(fontSize = 10.sp, color = TextMuted)
                )
            }
            Switch(
                checked = isGapless,
                onCheckedChange = { viewModel.playbackManager.setGapless(it) },
                colors = SwitchDefaults.colors(checkedThumbColor = OnTeal, checkedTrackColor = TealPrimary)
            )
        }
    }
}

@Composable
fun DjCrossfadeSettingsCard(
    viewModel: MusicViewModel,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = SpaceCardBg),
        border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "DJ",
                    tint = TealPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "DJ Effects & Crossfade Transitions",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TealPrimary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            DjCrossfadeSettingsSection(viewModel = viewModel)
        }
    }
}

@Composable
fun DjCrossfadeDialog(
    viewModel: MusicViewModel,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = SpaceCardBg),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, TealPrimary.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(TealPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "DJ",
                                tint = OnTeal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = strings.djCrossfadeTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextLight
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Filled.Close, contentDescription = strings.close, tint = TextLight)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                DjCrossfadeSettingsSection(viewModel = viewModel)

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                ) {
                    Text(strings.close, color = OnTeal, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}


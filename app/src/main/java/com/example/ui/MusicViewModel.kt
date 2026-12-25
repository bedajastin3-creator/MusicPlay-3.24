package com.example.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.MusicPlaybackManager
import com.example.data.MusicDatabase
import com.example.data.MusicRepository
import com.example.data.MusicTrack
import com.example.data.PlaybackQueue
import com.example.data.Playlist
import com.example.ui.localization.AppLanguage
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("musicplay_prefs", Context.MODE_PRIVATE)

    private val db = MusicDatabase.getDatabase(application)
    private val repository = MusicRepository(db.musicDao())

    val playbackManager = MusicPlaybackManager.getInstance()

    // Language state with persistence
    private val _currentLanguage = MutableStateFlow(
        AppLanguage.fromCode(prefs.getString("app_language", AppLanguage.ENGLISH.code))
    )
    val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        _currentLanguage.value = language
        prefs.edit().putString("app_language", language.code).apply()
    }

    // Song Sort Order
    private val _trackSortOrder = MutableStateFlow(
        com.example.data.TrackSortOrder.fromName(prefs.getString("track_sort_order", com.example.data.TrackSortOrder.TITLE_ASC.name))
    )
    val trackSortOrder: StateFlow<com.example.data.TrackSortOrder> = _trackSortOrder.asStateFlow()

    fun setTrackSortOrder(order: com.example.data.TrackSortOrder) {
        _trackSortOrder.value = order
        prefs.edit().putString("track_sort_order", order.name).apply()
    }

    fun sortTracks(tracks: List<MusicTrack>, order: com.example.data.TrackSortOrder): List<MusicTrack> {
        return when (order) {
            com.example.data.TrackSortOrder.TITLE_ASC -> tracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            com.example.data.TrackSortOrder.TITLE_DESC -> tracks.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
            com.example.data.TrackSortOrder.SIZE_DESC -> tracks.sortedByDescending { it.sizeBytes }
            com.example.data.TrackSortOrder.SIZE_ASC -> tracks.sortedBy { it.sizeBytes }
            com.example.data.TrackSortOrder.DURATION_DESC -> tracks.sortedByDescending { it.durationSec }
            com.example.data.TrackSortOrder.DURATION_ASC -> tracks.sortedBy { it.durationSec }
            com.example.data.TrackSortOrder.ARTIST_ASC -> tracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist })
            com.example.data.TrackSortOrder.DATE_ADDED_DESC -> tracks.sortedByDescending { it.dateAdded }
        }
    }

    // Observable states from DB
    val allTracks: StateFlow<List<MusicTrack>> = repository.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlaylists: StateFlow<List<Playlist>> = repository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allQueues: StateFlow<List<PlaybackQueue>> = repository.allQueues
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // UI State selectors
    private val _selectedQueueId = MutableStateFlow(1) // Default to primary queue
    val selectedQueueId = _selectedQueueId.asStateFlow()

    private val _currentTab = MutableStateFlow("Queue") // Queue, Folders, Songs, Albums, Artists, Playlists
    val currentTab = _currentTab.asStateFlow()

    // Active track list and details reflecting the Room db state for the active queue
    private val _queueTracks = MutableStateFlow<List<MusicTrack>>(emptyList())
    val queueTracks = _queueTracks.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning = _isScanning.asStateFlow()

    val smartAudioContentType = playbackManager.smartAudioContentType

    private var startupSyncTriggered = false

    init {
        playbackManager.setContext(application)
        viewModelScope.launch {
            try {
                // Show cached Room library immediately on startup with zero blocking scan
                loadQueue(selectedQueueId.value, resetPosition = false)
                if (hasAudioReadPermission(application)) {
                    ensureLibrarySynced(application)
                }
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Error initializing local music: ${e.message}")
            }
        }
        
        // Keep queueTracks in sync when DB tracks change
        viewModelScope.launch {
            combine(allTracks, selectedQueueId, allQueues) { tracks, qId, queues ->
                val activeQueue = queues.find { it.queueId == qId }
                if (activeQueue != null && tracks.isNotEmpty()) {
                    val idList = activeQueue.trackIdsString.split(",")
                        .filter { it.isNotEmpty() }
                        .mapNotNull { it.toIntOrNull() }
                    
                    val map = tracks.associateBy { it.id }
                    val orderedTracks = idList.mapNotNull { map[it] }
                    _queueTracks.value = orderedTracks
                    
                    // If the playback manager queue has not been loaded, initialize it!
                    if (playbackManager.activeQueueList.value.isEmpty() && orderedTracks.isNotEmpty()) {
                        playbackManager.setQueue(orderedTracks, activeQueue.currentIndex)
                    }
                } else {
                    _queueTracks.value = emptyList()
                }
            }.collect()
        }
    }

    // MULTI-QUEUE ACTIONS (Iconic Musicolet!)
    fun loadQueue(queueId: Int, resetPosition: Boolean = true) {
        viewModelScope.launch {
            _selectedQueueId.value = queueId
            val queue = repository.getQueueById(queueId)
            val tracks = repository.getAllTracksList()
            if (queue != null && tracks.isNotEmpty()) {
                val idList = queue.trackIdsString.split(",")
                    .filter { it.isNotEmpty() }
                    .mapNotNull { it.toIntOrNull() }
                
                val map = tracks.associateBy { it.id }
                val orderedTracks = idList.mapNotNull { map[it] }
                
                _queueTracks.value = orderedTracks
                if (resetPosition || playbackManager.activeQueueList.value.isEmpty()) {
                    playbackManager.setQueue(orderedTracks, queue.currentIndex)
                    if (resetPosition && orderedTracks.isNotEmpty()) {
                        playbackManager.seekToProgress(0f)
                    }
                }
            }
        }
    }

    fun addQueue(name: String) {
        viewModelScope.launch {
            val nextQueueId = (allQueues.value.maxOfOrNull { it.queueId } ?: 0) + 1
            if (nextQueueId <= 20) { // Musicolet limit approx
                val newQueue = PlaybackQueue(
                    queueId = nextQueueId,
                    name = name,
                    trackIdsString = "",
                    currentIndex = 0,
                    currentPositionMs = 0L
                )
                repository.insertQueue(newQueue)
                loadQueue(nextQueueId)
            }
        }
    }

    fun removeQueue(queueId: Int) {
        viewModelScope.launch {
            if (allQueues.value.size > 1) {
                repository.deleteQueue(queueId)
                // Select another queue
                val remaining = allQueues.value.filter { it.queueId != queueId }
                if (remaining.isNotEmpty()) {
                    loadQueue(remaining.first().queueId)
                }
            }
        }
    }

    fun addTrackToActiveQueue(trackId: Int) {
        viewModelScope.launch {
            val qId = selectedQueueId.value
            val queue = repository.getQueueById(qId) ?: return@launch
            val ids = queue.trackIdsString.split(",").filter { it.isNotEmpty() }.toMutableList()
            ids.add(trackId.toString())
            val updatedString = ids.joinToString(",")
            val updatedQueue = queue.copy(trackIdsString = updatedString)
            repository.updateQueue(updatedQueue)
            loadQueue(qId)
        }
    }

    fun removeTrackFromActiveQueue(index: Int) {
        viewModelScope.launch {
            val qId = selectedQueueId.value
            val queue = repository.getQueueById(qId) ?: return@launch
            val ids = queue.trackIdsString.split(",").filter { it.isNotEmpty() }.toMutableList()
            if (index in ids.indices) {
                ids.removeAt(index)
                val updatedString = ids.joinToString(",")
                // Adjust index if needed
                var activeIdx = playbackManager.currentIndex
                if (activeIdx >= ids.size) {
                    activeIdx = (ids.size - 1).coerceAtLeast(0)
                }
                val updatedQueue = queue.copy(trackIdsString = updatedString, currentIndex = activeIdx)
                repository.updateQueue(updatedQueue)
                loadQueue(qId)
            }
        }
    }

    fun clearActiveQueue() {
        viewModelScope.launch {
            val qId = selectedQueueId.value
            val queue = repository.getQueueById(qId) ?: return@launch
            val updatedQueue = queue.copy(trackIdsString = "", currentIndex = 0)
            repository.updateQueue(updatedQueue)
            _queueTracks.value = emptyList()
            playbackManager.clearQueue()
            playbackManager.seekToProgress(0f)
        }
    }

    // SONG TAG EDIT ACTIONS (Famous Musicolet!)
    fun updateTrackTags(
        trackId: Int,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: String,
        trackNumber: String,
        lyrics: String
    ) {
        viewModelScope.launch {
            val originalTrack = repository.getTrackById(trackId)
            if (originalTrack != null) {
                val updatedTrack = originalTrack.copy(
                    title = title,
                    artist = artist,
                    album = album,
                    genre = genre,
                    year = year,
                    trackNumber = trackNumber,
                    lyrics = lyrics
                )
                repository.updateTrack(updatedTrack)
                
                // Refresh track metadata seamlessly without interrupting or crossfading active playback
                playbackManager.updateTrackMetadata(updatedTrack)
            }
        }
    }

    suspend fun getPlaylistById(playlistId: Int): Playlist? {
        return repository.getPlaylistById(playlistId)
    }

    // PLAYLISTS ACTIONS (Musicolet!)
    fun createPlaylist(name: String, description: String) {
        viewModelScope.launch {
            val newPlaylist = Playlist(
                name = name,
                description = description,
                trackIdsString = ""
            )
            repository.insertPlaylist(newPlaylist)
        }
    }

    fun addTrackToPlaylist(playlistId: Int, trackId: Int) {
        viewModelScope.launch {
            val playlist = repository.getPlaylistById(playlistId) ?: return@launch
            val stringIds = playlist.trackIdsString.split(",").filter { it.isNotEmpty() }.toMutableList()
            if (!stringIds.contains(trackId.toString())) {
                stringIds.add(trackId.toString())
                val updatedPlaylist = playlist.copy(trackIdsString = stringIds.joinToString(","))
                repository.updatePlaylist(updatedPlaylist)
            }
        }
    }

    fun removeTrackFromPlaylist(playlistId: Int, trackId: Int) {
        viewModelScope.launch {
            val playlist = repository.getPlaylistById(playlistId) ?: return@launch
            val stringIds = playlist.trackIdsString.split(",").filter { it.isNotEmpty() }.toMutableList()
            stringIds.remove(trackId.toString())
            val updatedPlaylist = playlist.copy(trackIdsString = stringIds.joinToString(","))
            repository.updatePlaylist(updatedPlaylist)
        }
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist)
        }
    }

    // FAVORITES (Toggle status)
    fun toggleFavorite(track: MusicTrack) {
        viewModelScope.launch {
            val updated = track.copy(isFavorite = !track.isFavorite)
            repository.updateTrack(updated)
            // Refresh track metadata seamlessly without interrupting or crossfading active playback
            playbackManager.updateTrackMetadata(updated)
        }
    }

    fun deleteTrack(track: MusicTrack) {
        playbackManager.removeTrackFromPlayback(track.id)
        viewModelScope.launch {
            try {
                val trackIdStr = track.id.toString()

                // Remove track ID from all playback queues
                allQueues.value.forEach { queue ->
                    val ids = queue.trackIdsString.split(",").filter { it.isNotEmpty() }
                    if (ids.contains(trackIdStr)) {
                        val filtered = ids.filter { it != trackIdStr }
                        val adjustedIndex = if (filtered.isEmpty()) 0 else queue.currentIndex.coerceIn(0, filtered.size - 1)
                        repository.updateQueue(
                            queue.copy(
                                trackIdsString = filtered.joinToString(","),
                                currentIndex = adjustedIndex
                            )
                        )
                    }
                }

                // Remove track ID from all playlists
                allPlaylists.value.forEach { playlist ->
                    val ids = playlist.trackIdsString.split(",").filter { it.isNotEmpty() }
                    if (ids.contains(trackIdStr)) {
                        val filtered = ids.filter { it != trackIdStr }
                        repository.updatePlaylist(
                            playlist.copy(trackIdsString = filtered.joinToString(","))
                        )
                    }
                }

                repository.deleteTrack(track)
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Error deleting track ${track.id}: ${e.message}")
            }
        }
    }

    fun setTab(tab: String) {
        _currentTab.value = tab
    }

    private fun hasAudioReadPermission(context: Context): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.READ_MEDIA_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.READ_EXTERNAL_STORAGE
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Runs at most once per ViewModel lifecycle to avoid double-scanning from both init
     * and Compose LaunchedEffect. On first launch performs a full background scan; on
     * subsequent launches uses the cached Room library immediately and only checks for
     * newly added or removed songs.
     */
    fun ensureLibrarySynced(context: Context) {
        if (startupSyncTriggered) return
        startupSyncTriggered = true
        val initialScanDone = prefs.getBoolean(KEY_INITIAL_SCAN_DONE, false)
        scanLocalMusic(context = context, forceFullScan = !initialScanDone, showIndicatorIfCached = !initialScanDone)
    }

    fun scanLocalMusic(
        context: Context,
        forceFullScan: Boolean = true,
        showIndicatorIfCached: Boolean = true
    ) {
        if (_isScanning.value) return
        viewModelScope.launch {
            val hasCachedTracks = if (showIndicatorIfCached) {
                false
            } else {
                repository.getAllTracksList().isNotEmpty()
            }
            val shouldShowSpinner = showIndicatorIfCached || !hasCachedTracks
            if (shouldShowSpinner) {
                _isScanning.value = true
            }
            try {
                val result = repository.syncDeviceAudioFiles(
                    context = context.applicationContext,
                    forceFullScan = forceFullScan
                )
                if (result.succeeded) {
                    prefs.edit().putBoolean(KEY_INITIAL_SCAN_DONE, true).apply()
                }
                if (result.hasChanges || playbackManager.activeQueueList.value.isEmpty()) {
                    loadQueue(selectedQueueId.value, resetPosition = false)
                }
            } catch (e: Exception) {
                Log.e("MusicViewModel", "Error scanning device music: ${e.message}")
            } finally {
                if (shouldShowSpinner) {
                    _isScanning.value = false
                }
            }
        }
    }

    companion object {
        private const val KEY_INITIAL_SCAN_DONE = "initial_library_scan_completed"
    }

    override fun onCleared() {
        super.onCleared()
        playbackManager.stopAll()
    }
}

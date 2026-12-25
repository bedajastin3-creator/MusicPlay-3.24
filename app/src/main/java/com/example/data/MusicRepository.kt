package com.example.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

data class LibrarySyncResult(
    val totalTracks: Int,
    val addedCount: Int,
    val removedCount: Int,
    val updatedCount: Int,
    val performedFullScan: Boolean,
    val succeeded: Boolean = true
) {
    val hasChanges: Boolean
        get() = addedCount > 0 || removedCount > 0 || updatedCount > 0
}

class MusicRepository(private val musicDao: MusicDao) {

    private val scanMutex = Mutex()

    val allTracks: Flow<List<MusicTrack>> = musicDao.getAllTracks()
    val allQueues: Flow<List<PlaybackQueue>> = musicDao.getAllQueues()
    val allPlaylists: Flow<List<Playlist>> = musicDao.getAllPlaylists()

    suspend fun getTrackById(id: Int): MusicTrack? = musicDao.getTrackById(id)

    suspend fun getAllTracksList(): List<MusicTrack> = withContext(Dispatchers.IO) {
        musicDao.getAllTracksList()
    }

    suspend fun insertTrack(track: MusicTrack): Long = musicDao.insertTrack(track)

    suspend fun updateTrack(track: MusicTrack) = musicDao.updateTrack(track)

    suspend fun deleteTrack(track: MusicTrack) = musicDao.deleteTrack(track)

    suspend fun getQueueById(queueId: Int): PlaybackQueue? = musicDao.getQueueById(queueId)

    suspend fun insertQueue(queue: PlaybackQueue) = musicDao.insertQueue(queue)

    suspend fun updateQueue(queue: PlaybackQueue) = musicDao.updateQueue(queue)

    suspend fun deleteQueue(queueId: Int) = musicDao.deleteQueue(queueId)

    suspend fun getPlaylistById(playlistId: Int): Playlist? = musicDao.getPlaylistById(playlistId)

    suspend fun insertPlaylist(playlist: Playlist): Long = musicDao.insertPlaylist(playlist)

    suspend fun updatePlaylist(playlist: Playlist) = musicDao.updatePlaylist(playlist)

    suspend fun deletePlaylist(playlist: Playlist) = musicDao.deletePlaylist(playlist)

    suspend fun cleanFakeAndDuplicateTracks(): Int = withContext(Dispatchers.IO) {
        try {
            musicDao.deleteFakeTracks()
            val allDbTracks = musicDao.getAllTracksList()
            val seenUris = HashSet<String>(allDbTracks.size)
            val seenSignatures = HashSet<String>(allDbTracks.size)
            val duplicates = mutableListOf<MusicTrack>()

            for (track in allDbTracks) {
                val uri = track.contentUri.trim()
                val signature = buildTrackSignature(track.title, track.artist, track.durationSec, track.album)
                val isDuplicate = (uri.isNotBlank() && !seenUris.add(uri)) || !seenSignatures.add(signature)
                if (isDuplicate) {
                    duplicates.add(track)
                }
            }
            if (duplicates.isNotEmpty()) {
                musicDao.deleteTracks(duplicates)
            }
            duplicates.size
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error cleaning fake and duplicate tracks: ${e.message}")
            0
        }
    }

    /**
     * Fast, off-main-thread library synchronization.
     * - When [forceFullScan] is false and Room already contains cached tracks, existing cached
     *   rows are kept untouched with zero filesystem syscalls or re-writes: only brand-new
     *   MediaStore songs are validated & inserted, and deleted MediaStore songs are batch-removed.
     * - On first launch (empty cache) or manual refresh ([forceFullScan] = true), runs a full
     *   scan on [Dispatchers.IO] using batched SQLite writes and avoids expensive per-file
     *   canonicalPath resolutions unless a duplicate path is suspected.
     */
    suspend fun syncDeviceAudioFiles(
        context: Context,
        forceFullScan: Boolean = false
    ): LibrarySyncResult = withContext(Dispatchers.IO) {
        scanMutex.withLock {
            val existingTracksBefore = musicDao.getAllTracksList()
            val shouldDoFullScan = forceFullScan || existingTracksBefore.isEmpty()

            if (!shouldDoFullScan) {
                syncIncrementalLocked(context, existingTracksBefore)
            } else {
                performFullScanLocked(context)
            }
        }
    }

    suspend fun scanDeviceAudioFiles(context: Context): Int {
        return syncDeviceAudioFiles(context = context, forceFullScan = true).totalTracks
    }

    private suspend fun syncIncrementalLocked(
        context: Context,
        cachedTracks: List<MusicTrack>
    ): LibrarySyncResult {
        val dbByUri = HashMap<String, MusicTrack>(cachedTracks.size)
        val seenSignatures = HashSet<String>(cachedTracks.size)
        for (track in cachedTracks) {
            if (track.contentUri.isNotBlank()) {
                dbByUri[track.contentUri] = track
            }
            seenSignatures.add(buildTrackSignature(track.title, track.artist, track.durationSec, track.album))
        }

        val presentUris = HashSet<String>(cachedTracks.size)
        val seenNewUris = HashSet<String>()
        val seenNewPaths = HashSet<String>()
        val newTracks = mutableListOf<MusicTrack>()
        var querySucceeded = false

        val contentResolver = context.contentResolver
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val albumArtUriBase = Uri.parse("content://media/external/audio/albumart")

        try {
            val cursor = contentResolver.query(uri, projection, selection, null, null)
            if (cursor != null) {
                querySucceeded = true
                cursor.use { c ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                    val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val dataCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                    val yearCol = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
                    val trackCol = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
                    val sizeCol = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
                    val dateAddedCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)

                    while (c.moveToNext()) {
                        val mediaId = c.getLong(idCol)
                        val mediaUri = ContentUris.withAppendedId(uri, mediaId).toString()
                        presentUris.add(mediaUri)

                        // Already cached in Room: skip ALL filesystem checks & DB writes!
                        if (dbByUri.containsKey(mediaUri)) {
                            continue
                        }

                        val durationMs = c.getLong(durationCol)
                        val durationSec = (durationMs / 1000L).toInt()
                        if (durationSec < 3) continue

                        if (!seenNewUris.add(mediaUri)) continue

                        val rawTitle = c.getString(titleCol) ?: "Unknown Track"
                        val rawArtist = c.getString(artistCol) ?: "Unknown Artist"
                        val rawAlbum = c.getString(albumCol) ?: "Unknown Album"
                        val signature = buildTrackSignature(rawTitle, rawArtist, durationSec, rawAlbum)
                        if (!seenSignatures.add(signature)) continue

                        val filePath = c.getString(dataCol) ?: ""
                        var fileSize = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                        var dateAdded = if (dateAddedCol >= 0) c.getLong(dateAddedCol) else 0L

                        if (filePath.isNotBlank()) {
                            if (!seenNewPaths.add(filePath)) continue
                            val file = File(filePath)
                            if (!file.exists()) continue
                            if (fileSize <= 0L) {
                                fileSize = try { file.length() } catch (_: Exception) { 0L }
                            }
                            if (dateAdded <= 0L) {
                                dateAdded = try { file.lastModified() / 1000L } catch (_: Exception) { 0L }
                            }
                        }

                        newTracks.add(
                            buildTrackFromCursor(
                                mediaId = mediaId,
                                rawTitle = rawTitle,
                                rawArtist = rawArtist,
                                rawAlbum = rawAlbum,
                                durationSec = durationSec,
                                filePath = filePath,
                                albumId = if (albumIdCol >= 0) c.getLong(albumIdCol) else -1L,
                                albumArtUriBase = albumArtUriBase,
                                year = if (yearCol >= 0) (c.getString(yearCol) ?: "") else "",
                                trackNum = if (trackCol >= 0) (c.getString(trackCol) ?: "") else "",
                                mediaUri = mediaUri,
                                fileSize = fileSize,
                                dateAdded = dateAdded
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error during incremental media scan: ${e.message}")
            return LibrarySyncResult(
                totalTracks = cachedTracks.size,
                addedCount = 0,
                removedCount = 0,
                updatedCount = 0,
                performedFullScan = false,
                succeeded = false
            )
        }

        if (!querySucceeded) {
            return LibrarySyncResult(
                totalTracks = cachedTracks.size,
                addedCount = 0,
                removedCount = 0,
                updatedCount = 0,
                performedFullScan = false,
                succeeded = false
            )
        }

        val obsoleteTracks = cachedTracks.filter {
            it.contentUri.isNotBlank() && it.contentUri !in presentUris
        }

        // Fast path: nothing added or deleted — zero DB writes and zero UI recomposition!
        if (newTracks.isEmpty() && obsoleteTracks.isEmpty()) {
            return LibrarySyncResult(
                totalTracks = cachedTracks.size,
                addedCount = 0,
                removedCount = 0,
                updatedCount = 0,
                performedFullScan = false,
                succeeded = true
            )
        }

        if (obsoleteTracks.isNotEmpty()) {
            musicDao.deleteTracks(obsoleteTracks)
        }
        if (newTracks.isNotEmpty()) {
            musicDao.insertTracks(newTracks)
        }

        val savedTracks = musicDao.getAllTracksList()
        val addedTrackIds = if (newTracks.isNotEmpty()) {
            val newUris = newTracks.mapTo(HashSet(newTracks.size)) { it.contentUri }
            savedTracks.filter { it.contentUri in newUris }.map { it.id }
        } else {
            emptyList()
        }
        syncQueuesWithTracks(savedTracks, addedTrackIds = addedTrackIds)

        return LibrarySyncResult(
            totalTracks = savedTracks.size,
            addedCount = newTracks.size,
            removedCount = obsoleteTracks.size,
            updatedCount = 0,
            performedFullScan = false,
            succeeded = true
        )
    }

    private suspend fun performFullScanLocked(context: Context): LibrarySyncResult {
        cleanFakeAndDuplicateTracks()

        val audioList = mutableListOf<MusicTrack>()
        val seenUris = HashSet<String>()
        val seenPaths = HashSet<String>()
        val seenSignatures = HashSet<String>()
        var querySucceeded = false

        val contentResolver = context.contentResolver
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"
        val albumArtUriBase = Uri.parse("content://media/external/audio/albumart")

        try {
            val cursor = contentResolver.query(uri, projection, selection, null, sortOrder)
            if (cursor != null) {
                querySucceeded = true
                cursor.use { c ->
                    val idColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdColumn = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                    val durationColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val dataColumn = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                    val yearColumn = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
                    val trackColumn = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
                    val sizeColumn = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
                    val dateAddedColumn = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)

                    while (c.moveToNext()) {
                        val mediaId = c.getLong(idColumn)
                        val durationMs = c.getLong(durationColumn)
                        val durationSec = (durationMs / 1000L).toInt()
                        if (durationSec < 3) continue

                        val mediaUri = ContentUris.withAppendedId(uri, mediaId).toString()
                        if (!seenUris.add(mediaUri)) continue

                        val rawTitle = c.getString(titleColumn) ?: "Unknown Track"
                        val rawArtist = c.getString(artistColumn) ?: "Unknown Artist"
                        val rawAlbum = c.getString(albumColumn) ?: "Unknown Album"
                        val signature = buildTrackSignature(rawTitle, rawArtist, durationSec, rawAlbum)
                        if (!seenSignatures.add(signature)) continue

                        val filePath = c.getString(dataColumn) ?: ""
                        var fileSize = if (sizeColumn >= 0) c.getLong(sizeColumn) else 0L
                        var dateAdded = if (dateAddedColumn >= 0) c.getLong(dateAddedColumn) else 0L

                        if (filePath.isNotBlank()) {
                            if (!seenPaths.add(filePath)) continue
                            val file = File(filePath)
                            if (!file.exists()) continue
                            if (fileSize <= 0L) {
                                fileSize = try { file.length() } catch (_: Exception) { 0L }
                            }
                            if (dateAdded <= 0L) {
                                dateAdded = try { file.lastModified() / 1000L } catch (_: Exception) { 0L }
                            }
                        }

                        audioList.add(
                            buildTrackFromCursor(
                                mediaId = mediaId,
                                rawTitle = rawTitle,
                                rawArtist = rawArtist,
                                rawAlbum = rawAlbum,
                                durationSec = durationSec,
                                filePath = filePath,
                                albumId = if (albumIdColumn >= 0) c.getLong(albumIdColumn) else -1L,
                                albumArtUriBase = albumArtUriBase,
                                year = if (yearColumn >= 0) (c.getString(yearColumn) ?: "") else "",
                                trackNum = if (trackColumn >= 0) (c.getString(trackColumn) ?: "") else "",
                                mediaUri = mediaUri,
                                fileSize = fileSize,
                                dateAdded = dateAdded
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error scanning media store: ${e.message}")
            val fallbackCount = musicDao.getAllTracksList().size
            return LibrarySyncResult(
                totalTracks = fallbackCount,
                addedCount = 0,
                removedCount = 0,
                updatedCount = 0,
                performedFullScan = true,
                succeeded = false
            )
        }

        if (!querySucceeded) {
            val fallbackCount = musicDao.getAllTracksList().size
            return LibrarySyncResult(
                totalTracks = fallbackCount,
                addedCount = 0,
                removedCount = 0,
                updatedCount = 0,
                performedFullScan = true,
                succeeded = false
            )
        }

        // Match with current database tracks to preserve stable IDs, favorites, and lyrics
        val currentDbTracks = musicDao.getAllTracksList()
        val dbByUri = currentDbTracks.filter { it.contentUri.isNotBlank() }.associateBy { it.contentUri }
        val dbBySignature = currentDbTracks.associateBy {
            buildTrackSignature(it.title, it.artist, it.durationSec, it.album)
        }

        val tracksToInsertOrUpdate = mutableListOf<MusicTrack>()
        var addedCount = 0
        var updatedCount = 0

        for (scannedTrack in audioList) {
            val existing = dbByUri[scannedTrack.contentUri]
                ?: dbBySignature[buildTrackSignature(scannedTrack.title, scannedTrack.artist, scannedTrack.durationSec, scannedTrack.album)]
            if (existing != null) {
                val merged = scannedTrack.copy(
                    id = existing.id,
                    isFavorite = existing.isFavorite,
                    lyrics = if (scannedTrack.lyrics.isNotBlank()) scannedTrack.lyrics else existing.lyrics
                )
                if (merged != existing) {
                    tracksToInsertOrUpdate.add(merged)
                    updatedCount++
                }
            } else {
                tracksToInsertOrUpdate.add(scannedTrack)
                addedCount++
            }
        }

        val scannedUris = audioList.mapTo(HashSet(audioList.size)) { it.contentUri }
        val obsoleteTracks = currentDbTracks.filter { it.contentUri.isNotBlank() && it.contentUri !in scannedUris }
        if (obsoleteTracks.isNotEmpty()) {
            musicDao.deleteTracks(obsoleteTracks)
        }

        if (audioList.isEmpty()) {
            if (currentDbTracks.isNotEmpty()) {
                musicDao.clearAllTracks()
            }
        } else if (tracksToInsertOrUpdate.isNotEmpty()) {
            musicDao.insertTracks(tracksToInsertOrUpdate)
        }

        val savedTracks = musicDao.getAllTracksList()
        syncQueuesWithTracks(savedTracks, addedTrackIds = emptyList())

        return LibrarySyncResult(
            totalTracks = savedTracks.size,
            addedCount = addedCount,
            removedCount = obsoleteTracks.size,
            updatedCount = updatedCount,
            performedFullScan = true,
            succeeded = true
        )
    }

    private suspend fun syncQueuesWithTracks(
        savedTracks: List<MusicTrack>,
        addedTrackIds: List<Int>
    ) {
        val savedTrackIds = savedTracks.map { it.id }
        val validIdSet = savedTrackIds.toHashSet()

        val currentQueues = allQueues.first()
        if (currentQueues.isEmpty()) {
            val q1Ids = savedTrackIds.joinToString(",")
            musicDao.insertQueue(PlaybackQueue(queueId = 1, name = "Primary Queue", trackIdsString = q1Ids, currentIndex = 0, currentPositionMs = 0L))
            musicDao.insertQueue(PlaybackQueue(queueId = 2, name = "Favorites & Quick Queue", trackIdsString = "", currentIndex = 0, currentPositionMs = 0L))
        } else {
            val q1 = currentQueues.firstOrNull { it.queueId == 1 } ?: PlaybackQueue(queueId = 1, name = "Primary Queue", trackIdsString = "")
            val currentQueueIds = q1.trackIdsString.split(",").filter { it.isNotEmpty() }.mapNotNull { it.toIntOrNull() }
            val filteredQueueIds = currentQueueIds.filter { it in validIdSet }.toMutableList()
            val existingInQueue = filteredQueueIds.toHashSet()
            for (newId in addedTrackIds) {
                if (existingInQueue.add(newId)) {
                    filteredQueueIds.add(newId)
                }
            }
            val finalQueueIds = if (filteredQueueIds.isNotEmpty()) filteredQueueIds else savedTrackIds
            val updatedIdsString = finalQueueIds.joinToString(",")
            if (updatedIdsString != q1.trackIdsString) {
                musicDao.insertQueue(q1.copy(trackIdsString = updatedIdsString))
            }
        }
    }

    private fun buildTrackSignature(title: String, artist: String, durationSec: Int, album: String): String {
        return "${title.trim().lowercase()}|${artist.trim().lowercase()}|$durationSec|${album.trim().lowercase()}"
    }

    private fun buildTrackFromCursor(
        mediaId: Long,
        rawTitle: String,
        rawArtist: String,
        rawAlbum: String,
        durationSec: Int,
        filePath: String,
        albumId: Long,
        albumArtUriBase: Uri,
        year: String,
        trackNum: String,
        mediaUri: String,
        fileSize: Long,
        dateAdded: Long
    ): MusicTrack {
        val albumArtUri = if (albumId > 0) ContentUris.withAppendedId(albumArtUriBase, albumId).toString() else ""
        val folderName = if (filePath.isNotEmpty()) {
            File(filePath).parentFile?.name ?: "Music"
        } else {
            "Music"
        }
        return MusicTrack(
            title = if (rawTitle.isBlank() || rawTitle == "<unknown>") "Track $mediaId" else rawTitle,
            artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist,
            album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") "Unknown Album" else rawAlbum,
            genre = "Local Audio",
            year = year,
            trackNumber = trackNum,
            durationSec = durationSec.coerceAtLeast(1),
            lyrics = "",
            folder = folderName,
            contentUri = mediaUri,
            albumArtUri = albumArtUri,
            bitrate = "320 kbps",
            sampleRate = "44.1 kHz",
            sizeBytes = fileSize,
            dateAdded = dateAdded
        )
    }
}

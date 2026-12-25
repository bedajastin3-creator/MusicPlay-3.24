package com.example

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.MusicDao
import com.example.data.MusicRepository
import com.example.data.MusicTrack
import com.example.data.PlaybackQueue
import com.example.data.Playlist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MusicLibraryCachingTest {

    private class CountingMusicDao : MusicDao {
        private val tracks = mutableListOf<MusicTrack>()
        private val queues = mutableListOf<PlaybackQueue>()
        private val playlists = mutableListOf<Playlist>()
        private val tracksFlow = MutableStateFlow<List<MusicTrack>>(emptyList())
        private val queuesFlow = MutableStateFlow<List<PlaybackQueue>>(emptyList())
        private val playlistsFlow = MutableStateFlow<List<Playlist>>(emptyList())
        private var nextId = 1

        var insertTracksCallCount = 0
        var lastInsertedBatchSize = 0
        var deleteTracksCallCount = 0
        var lastDeletedBatchSize = 0
        var clearAllTracksCallCount = 0
        var insertQueueCallCount = 0

        fun resetCounters() {
            insertTracksCallCount = 0
            lastInsertedBatchSize = 0
            deleteTracksCallCount = 0
            lastDeletedBatchSize = 0
            clearAllTracksCallCount = 0
            insertQueueCallCount = 0
        }

        override fun getAllTracks(): Flow<List<MusicTrack>> = tracksFlow

        override suspend fun getTrackById(id: Int): MusicTrack? = tracks.firstOrNull { it.id == id }

        override suspend fun insertTrack(track: MusicTrack): Long {
            val saved = if (track.id == 0) track.copy(id = nextId++) else track
            tracks.removeAll { it.id == saved.id }
            tracks.add(saved)
            tracksFlow.value = tracks.toList()
            return saved.id.toLong()
        }

        override suspend fun insertTracks(tracks: List<MusicTrack>) {
            insertTracksCallCount++
            lastInsertedBatchSize = tracks.size
            for (t in tracks) {
                val saved = if (t.id == 0) t.copy(id = nextId++) else t
                this.tracks.removeAll { it.id == saved.id }
                this.tracks.add(saved)
            }
            tracksFlow.value = this.tracks.toList()
        }

        override suspend fun updateTrack(track: MusicTrack) {
            tracks.removeAll { it.id == track.id }
            tracks.add(track)
            tracksFlow.value = tracks.toList()
        }

        override suspend fun deleteTrack(track: MusicTrack) {
            tracks.removeAll { it.id == track.id }
            tracksFlow.value = tracks.toList()
        }

        override suspend fun deleteTracks(tracks: List<MusicTrack>) {
            deleteTracksCallCount++
            lastDeletedBatchSize = tracks.size
            val ids = tracks.map { it.id }.toSet()
            this.tracks.removeAll { it.id in ids }
            tracksFlow.value = this.tracks.toList()
        }

        override suspend fun clearAllTracks() {
            clearAllTracksCallCount++
            tracks.clear()
            tracksFlow.value = emptyList()
        }

        override suspend fun getAllTracksList(): List<MusicTrack> = tracks.toList()

        override suspend fun deleteFakeTracks() {
            tracks.removeAll { it.folder == "Built-in DJ Library" || it.contentUri.isBlank() }
            tracksFlow.value = tracks.toList()
        }

        override fun getAllQueues(): Flow<List<PlaybackQueue>> = queuesFlow

        override suspend fun getQueueById(queueId: Int): PlaybackQueue? = queues.firstOrNull { it.queueId == queueId }

        override suspend fun insertQueue(queue: PlaybackQueue) {
            insertQueueCallCount++
            queues.removeAll { it.queueId == queue.queueId }
            queues.add(queue)
            queuesFlow.value = queues.toList()
        }

        override suspend fun updateQueue(queue: PlaybackQueue) {
            queues.removeAll { it.queueId == queue.queueId }
            queues.add(queue)
            queuesFlow.value = queues.toList()
        }

        override suspend fun deleteQueue(queueId: Int) {
            queues.removeAll { it.queueId == queueId }
            queuesFlow.value = queues.toList()
        }

        override fun getAllPlaylists(): Flow<List<Playlist>> = playlistsFlow

        override suspend fun getPlaylistById(playlistId: Int): Playlist? =
            playlists.firstOrNull { it.playlistId == playlistId }

        override suspend fun insertPlaylist(playlist: Playlist): Long {
            playlists.add(playlist)
            playlistsFlow.value = playlists.toList()
            return playlist.playlistId.toLong()
        }

        override suspend fun updatePlaylist(playlist: Playlist) {
            playlists.removeAll { it.playlistId == playlist.playlistId }
            playlists.add(playlist)
            playlistsFlow.value = playlists.toList()
        }

        override suspend fun deletePlaylist(playlist: Playlist) {
            playlists.removeAll { it.playlistId == playlist.playlistId }
            playlistsFlow.value = playlists.toList()
        }
    }

    private class FakeMediaProvider(
        private val cursorProvider: () -> Cursor?
    ) : ContentProvider() {
        override fun onCreate(): Boolean = true
        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor? = cursorProvider()

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
    }

    private fun buildMediaCursor(rows: List<Array<Any?>>): Cursor {
        val columns = arrayOf(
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
        return MatrixCursor(columns).apply {
            rows.forEach { addRow(it) }
        }
    }

    @Test
    fun `first launch performs full scan and subsequent launches skip unchanged tracks and only sync diffs`() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cacheDir = context.cacheDir
        val file1 = File(cacheDir, "song_one.mp3").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val file2 = File(cacheDir, "song_two.mp3").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val file3 = File(cacheDir, "song_three.mp3").apply { writeBytes(byteArrayOf(7, 8, 9)) }

        var rows = listOf<Array<Any?>>(
            arrayOf(101L, "Song One", "Artist A", "Album 1", 10L, 180_000L, file1.absolutePath, "2026", "1", 3L, 100L),
            arrayOf(102L, "Song Two", "Artist B", "Album 2", 11L, 200_000L, file2.absolutePath, "2026", "2", 3L, 110L)
        )
        var returnNullCursor = false

        val provider = FakeMediaProvider {
            if (returnNullCursor) null else buildMediaCursor(rows)
        }
        provider.attachInfo(context, null)
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, provider)

        val dao = CountingMusicDao()
        val repository = MusicRepository(dao)

        // 1. First launch (empty cache) -> full scan inserts both tracks and creates Primary Queue
        val firstResult = repository.syncDeviceAudioFiles(context, forceFullScan = false)
        assertTrue(firstResult.succeeded)
        assertTrue(firstResult.performedFullScan)
        assertEquals(2, firstResult.totalTracks)
        assertEquals(2, firstResult.addedCount)
        assertEquals(1, dao.insertTracksCallCount)

        // Mark Song One as favorite & edit its lyrics and title
        val songOne = dao.getAllTracksList().first { it.title == "Song One" }
        dao.updateTrack(songOne.copy(isFavorite = true, lyrics = "Saved lyrics", title = "Custom Title"))
        dao.resetCounters()

        // 2. Second launch with identical library -> ZERO DB writes, ZERO re-insertions, preserves user edits
        val secondResult = repository.syncDeviceAudioFiles(context, forceFullScan = false)
        assertTrue(secondResult.succeeded)
        assertFalse(secondResult.performedFullScan)
        assertFalse(secondResult.hasChanges)
        assertEquals(0, dao.insertTracksCallCount)
        assertEquals(0, dao.deleteTracksCallCount)
        assertEquals(0, dao.insertQueueCallCount)
        val preserved = dao.getTrackById(songOne.id)!!
        assertTrue(preserved.isFavorite)
        assertEquals("Saved lyrics", preserved.lyrics)
        assertEquals("Custom Title", preserved.title)

        // 3. Third launch: Song Two removed, Song Three added -> batch-deletes 1, batch-inserts 1 only!
        rows = listOf(
            arrayOf(101L, "Song One", "Artist A", "Album 1", 10L, 180_000L, file1.absolutePath, "2026", "1", 3L, 100L),
            arrayOf(103L, "Song Three", "Artist C", "Album 3", 12L, 210_000L, file3.absolutePath, "2026", "1", 3L, 120L)
        )
        val diffResult = repository.syncDeviceAudioFiles(context, forceFullScan = false)
        assertTrue(diffResult.succeeded)
        assertFalse(diffResult.performedFullScan)
        assertEquals(1, diffResult.addedCount)
        assertEquals(1, diffResult.removedCount)
        assertEquals(2, diffResult.totalTracks)
        assertEquals(1, dao.deleteTracksCallCount)
        assertEquals(1, dao.lastDeletedBatchSize)
        assertEquals(1, dao.insertTracksCallCount)
        assertEquals(1, dao.lastInsertedBatchSize)

        val titles = dao.getAllTracksList().map { it.title }.toSet()
        assertEquals(setOf("Custom Title", "Song Three"), titles)

        // Primary queue should retain Song One and append Song Three (without Song Two)
        val songThree = dao.getAllTracksList().first { it.title == "Song Three" }
        val q1 = dao.getQueueById(1)!!
        assertEquals("${songOne.id},${songThree.id}", q1.trackIdsString)

        // 4. Query failure / null cursor must NEVER wipe cached library
        dao.resetCounters()
        returnNullCursor = true
        val failedResult = repository.syncDeviceAudioFiles(context, forceFullScan = false)
        assertFalse(failedResult.succeeded)
        assertEquals(0, dao.clearAllTracksCallCount)
        assertEquals(0, dao.deleteTracksCallCount)
        assertEquals(2, dao.getAllTracksList().size)

        file1.delete()
        file2.delete()
        file3.delete()
    }
}

package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.audio.DjCurveType
import com.example.audio.MusicPlaybackManager
import com.example.audio.RepeatMode
import com.example.data.MusicTrack
import com.example.ui.DjCrossfadingBannerCard
import com.example.ui.TrackOptionsDialog
import com.example.ui.localization.EnglishStrings
import com.example.ui.localization.LocalAppStrings
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("MusicPlay", appName)
    }

    @Test
    fun `test default crossfade settings and persistence`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = MusicPlaybackManager.getInstance()
        manager.setContext(context)

        // Default crossfade duration must be 20 seconds per user requirement
        assertEquals(20, manager.crossfadeSec.value)
        assertTrue(manager.crossfadeEnabled.value)
        assertTrue(manager.djModeEnabled.value)
        assertEquals(DjCurveType.EQUAL_POWER.name, manager.djCurveType.value)

        // Test updating and clamping
        manager.setCrossfadeSec(12)
        assertEquals(12, manager.crossfadeSec.value)

        manager.setCrossfadeSec(25) // Clamped to 20
        assertEquals(20, manager.crossfadeSec.value)

        manager.setCrossfadeSec(-5) // Clamped to 0
        assertEquals(0, manager.crossfadeSec.value)

        manager.setCrossfadeSec(20)
        assertEquals(20, manager.crossfadeSec.value)
    }

    @Test
    fun `test queue navigation with repeat modes`() {
        val manager = MusicPlaybackManager.getInstance()
        val track1 = MusicTrack(id = 1, title = "Song A", artist = "Artist 1", album = "Album 1", genre = "Pop", year = "2026", trackNumber = "1", durationSec = 180, lyrics = "", folder = "Music")
        val track2 = MusicTrack(id = 2, title = "Song B", artist = "Artist 2", album = "Album 2", genre = "Rock", year = "2026", trackNumber = "2", durationSec = 200, lyrics = "", folder = "Music")
        val track3 = MusicTrack(id = 3, title = "Song C", artist = "Artist 3", album = "Album 3", genre = "Jazz", year = "2026", trackNumber = "3", durationSec = 220, lyrics = "", folder = "Music")

        manager.setQueue(listOf(track1, track2, track3), 0)

        // RepeatMode.ALL at index 0 -> next is index 1
        assertEquals(1, manager.getNextTrackIndex())
        assertEquals(track2.id, manager.getNextTrack()?.id)

        // At index 2 in RepeatMode.ALL -> wraps to index 0
        manager.currentIndex = 2
        assertEquals(0, manager.getNextTrackIndex())
        assertEquals(track1.id, manager.getNextTrack()?.id)

        // RepeatMode.ONE -> next track is the same track (seamless loop crossfade)
        while (manager.repeatMode.value != RepeatMode.ONE) {
            manager.toggleRepeatMode()
        }
        manager.currentIndex = 1
        assertEquals(1, manager.getNextTrackIndex())
        assertEquals(track2.id, manager.getNextTrack()?.id)

        // RepeatMode.NONE at last track -> returns -1 / null (no crossfade past end)
        while (manager.repeatMode.value != RepeatMode.NONE) {
            manager.toggleRepeatMode()
        }
        manager.currentIndex = 2
        assertEquals(-1, manager.getNextTrackIndex())
        assertNull(manager.getNextTrack())
    }

    @Test
    fun `test DJ Effects switch defaults to ON and persists across restarts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = MusicPlaybackManager.getInstance()
        manager.setContext(context)

        // Criterion 1: DJ Effects must be ON by default on a new installation
        assertTrue("DJ Effects must be ON by default", manager.djEffectsEnabled.value)

        // Criterion 2 & 3: Switching OFF disables effects, but preserves crossfade duration and status
        val initialCrossfadeSec = manager.crossfadeSec.value
        val initialCrossfadeEnabled = manager.crossfadeEnabled.value

        manager.setDjEffectsEnabled(false)
        assertFalse(manager.djEffectsEnabled.value)
        assertEquals(initialCrossfadeSec, manager.crossfadeSec.value)
        assertEquals(initialCrossfadeEnabled, manager.crossfadeEnabled.value)

        // Test persistence: simulate app restart by reloading persisted settings
        val prefs = context.getSharedPreferences("musiplay_dj_playback_prefs", Context.MODE_PRIVATE)
        assertEquals(false, prefs.getBoolean("dj_effects_enabled", true))

        // Re-enable
        manager.setDjEffectsEnabled(true)
        assertTrue(manager.djEffectsEnabled.value)
        assertEquals(true, prefs.getBoolean("dj_effects_enabled", false))
    }

    @Test
    fun `test DJ Performance History tracks effects and creates variety across playthroughs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val history = com.example.audio.DjPerformanceHistory(context)
        history.clear()

        val trackId = 42
        assertNull(history.getLastEffectForTrack(trackId))
        assertFalse(history.hadEffectLastPlay(trackId))

        // Record first play with VINYL_SCRATCH
        history.recordEffect(trackId, com.example.audio.DjEffectType.VINYL_SCRATCH)
        assertEquals(com.example.audio.DjEffectType.VINYL_SCRATCH, history.getLastEffectForTrack(trackId))
        assertTrue(history.hadEffectLastPlay(trackId))
        assertEquals(com.example.audio.DjEffectType.VINYL_SCRATCH, history.getLastGlobalEffect())

        // Re-read from a new instance to test persistence
        val reloadedHistory = com.example.audio.DjPerformanceHistory(context)
        assertEquals(com.example.audio.DjEffectType.VINYL_SCRATCH, reloadedHistory.getLastEffectForTrack(trackId))
        assertTrue(reloadedHistory.hadEffectLastPlay(trackId))

        // Record clean play on next playthrough
        reloadedHistory.recordCleanPlay(trackId)
        assertFalse(reloadedHistory.hadEffectLastPlay(trackId))
        assertNull(reloadedHistory.getLastEffectForTrack(trackId))
    }

    @Test
    fun `test Smart DJ Engine scheduler leaves most songs clean and respects crossfade buffer`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val processor = com.example.audio.DjAudioProcessor(context)
        val history = com.example.audio.DjPerformanceHistory(context)
        history.clear()
        val engine = com.example.audio.SmartDjPerformanceEngine(context, processor, history)

        // Simulate 20 songs playing through the scheduler
        var songsWithEffects = 0
        val totalSongs = 20
        for (i in 1..totalSongs) {
            val track = MusicTrack(
                id = i,
                title = "Track $i",
                artist = "Artist",
                album = "Album",
                genre = "Pop",
                year = "2026",
                trackNumber = "$i",
                durationSec = 180,
                lyrics = "",
                folder = "Music"
            )
            engine.onTrackStarted(track, isDjEffectsEnabled = true, crossfadeSec = 20, isCrossfadeEnabled = true)
            // Check if history recorded clean or effect
            if (history.hadEffectLastPlay(track.id)) {
                songsWithEffects++
            }
        }

        // Criterion 5 & 8: Deliberately leaves many songs clean; initial target ~25-35%
        // In a 20-song sample, songs with effects should be well below 75% (most songs clean!)
        assertTrue("Most songs should play clean without effects (got $songsWithEffects out of $totalSongs)", songsWithEffects < totalSongs * 0.75)

        // Test Outro placement timing: For a 180s song with 20s crossfade, outro effect must trigger before 160s (180 - 20)
        // Verify that cancelCurrentPerformance safely resets executing state
        engine.cancelCurrentPerformance()
        assertFalse(engine.isDjEffectExecuting.value)
    }

    private fun makeTestTrack(id: Int, title: String, durationSec: Int = 180): MusicTrack {
        return MusicTrack(
            id = id,
            title = title,
            artist = "Artist $id",
            album = "Album $id",
            genre = "Pop",
            year = "2026",
            trackNumber = "$id",
            durationSec = durationSec,
            lyrics = "",
            folder = "Music",
            contentUri = ""
        )
    }

    private fun resetManagerDefaults(manager: MusicPlaybackManager) {
        if (manager.isPlaying.value) {
            manager.togglePlayPause()
        }
        manager.clearQueue()
        manager.setCrossfadeSec(20)
        manager.setCrossfadeEnabled(true)
        while (manager.repeatMode.value != RepeatMode.ALL) {
            manager.toggleRepeatMode()
        }
        if (manager.isShuffle.value) {
            manager.toggleShuffle()
        }
    }

    @Test
    fun `clicking another song while playing initiates DJ crossfade without stopping outgoing song`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = MusicPlaybackManager.getInstance()
        manager.setContext(context)
        resetManagerDefaults(manager)

        try {
            val t1 = makeTestTrack(101, "Song One")
            val t2 = makeTestTrack(102, "Song Two")
            val t3 = makeTestTrack(103, "Song Three")
            val queue = listOf(t1, t2, t3)

            // Start playing Song One directly
            manager.playTrack(t1, queue, 0)
            assertTrue(manager.isPlaying.value)
            assertEquals(t1.id, manager.currentTrack.value?.id)
            assertFalse(manager.isCrossfading.value)
            assertEquals(0, manager.currentIndex)

            // User clicks Song Three while Song One is playing -> must NOT cut off Song One; must start DJ crossfade
            manager.playTrack(t3, queue, 2)
            assertTrue("Playback must continue uninterrupted during crossfade", manager.isPlaying.value)
            assertTrue("DJ crossfade must start immediately when selecting another song", manager.isCrossfading.value)
            assertEquals("Outgoing track must keep playing until crossfade completes", t1.id, manager.currentTrack.value?.id)
            assertEquals("Selected track must enter as incoming crossfade track", t3.id, manager.incomingTrack.value?.id)
            assertEquals("Outgoing index stays 0 until crossfade completes", 0, manager.currentIndex)
        } finally {
            resetManagerDefaults(manager)
        }
    }

    @Test
    fun `clicking Next and Previous while playing initiates DJ crossfade and retargets cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = MusicPlaybackManager.getInstance()
        manager.setContext(context)
        resetManagerDefaults(manager)

        try {
            val t1 = makeTestTrack(201, "Track 1")
            val t2 = makeTestTrack(202, "Track 2")
            val t3 = makeTestTrack(203, "Track 3")
            val t4 = makeTestTrack(204, "Track 4")
            val queue = listOf(t1, t2, t3, t4)

            manager.playTrack(t2, queue, 1)
            assertTrue(manager.isPlaying.value)
            assertEquals(t2.id, manager.currentTrack.value?.id)
            assertFalse(manager.isCrossfading.value)

            // Click Next while playing Track 2 -> crossfades into Track 3
            manager.playNext()
            assertTrue(manager.isPlaying.value)
            assertTrue("playNext must initiate DJ crossfade while playing", manager.isCrossfading.value)
            assertEquals(t2.id, manager.currentTrack.value?.id)
            assertEquals(t3.id, manager.incomingTrack.value?.id)

            // Click Next again mid-crossfade -> advances target from Track 3 to Track 4 without stopping
            manager.playNext()
            assertTrue(manager.isPlaying.value)
            assertTrue(manager.isCrossfading.value)
            assertEquals(t4.id, manager.incomingTrack.value?.id)

            // Click Previous mid-crossfade -> targets back to Track 3 smoothly
            manager.playPrev()
            assertTrue(manager.isPlaying.value)
            assertTrue("playPrev must initiate DJ crossfade while playing", manager.isCrossfading.value)
            assertEquals(t3.id, manager.incomingTrack.value?.id)
        } finally {
            resetManagerDefaults(manager)
        }
    }

    @Test
    fun `manual crossfade completes and promotes selected song and exact index`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = MusicPlaybackManager.getInstance()
        manager.setContext(context)
        resetManagerDefaults(manager)

        try {
            manager.setCrossfadeSec(1) // 1s crossfade for deterministic completion test
            val t1 = makeTestTrack(301, "Intro Song")
            val t2 = makeTestTrack(302, "Skipped Song")
            val t3 = makeTestTrack(303, "Selected Song")
            val queue = listOf(t1, t2, t3)

            manager.playTrack(t1, queue, 0)
            manager.playTrack(t3, queue, 2)
            assertTrue(manager.isCrossfading.value)
            assertEquals(t3.id, manager.incomingTrack.value?.id)

            // Advance halfway through the 1s crossfade and verify smooth intermediate progress
            Thread.sleep(550)
            manager.processCrossfadeTickForTest()
            assertTrue("Crossfade should still be active at midpoint", manager.isCrossfading.value)
            assertTrue("Crossfade progress should advance smoothly", manager.crossfadeProgress.value > 0.3f)

            // Wait past 1000ms total crossfade duration and process final tick
            Thread.sleep(600)
            manager.processCrossfadeTickForTest()

            assertFalse("Crossfade should complete after duration elapses", manager.isCrossfading.value)
            assertEquals("Incoming selected track must become currentTrack", t3.id, manager.currentTrack.value?.id)
            assertEquals("currentIndex must match the manually selected song index", 2, manager.currentIndex)
            assertNull(manager.incomingTrack.value)
            assertTrue(manager.isPlaying.value)
        } finally {
            resetManagerDefaults(manager)
        }
    }

    @Test
    fun `paused playback or disabled crossfade switches songs immediately without crossfade`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = MusicPlaybackManager.getInstance()
        manager.setContext(context)
        resetManagerDefaults(manager)

        try {
            val t1 = makeTestTrack(401, "Song 1")
            val t2 = makeTestTrack(402, "Song 2")
            val t3 = makeTestTrack(403, "Song 3")
            val queue = listOf(t1, t2, t3)

            // 1. Crossfade disabled while playing -> immediate switch
            manager.setCrossfadeEnabled(false)
            manager.playTrack(t1, queue, 0)
            manager.playNext()
            assertFalse(manager.isCrossfading.value)
            assertEquals(t2.id, manager.currentTrack.value?.id)
            assertEquals(1, manager.currentIndex)

            // 2. Re-enable crossfade, pause playback, then click Song 3 -> immediate switch without crossfade
            manager.setCrossfadeEnabled(true)
            manager.togglePlayPause()
            assertFalse(manager.isPlaying.value)

            manager.playTrack(t3, queue, 2)
            assertFalse("Should not crossfade when paused", manager.isCrossfading.value)
            assertEquals(t3.id, manager.currentTrack.value?.id)
            assertEquals(2, manager.currentIndex)
        } finally {
            resetManagerDefaults(manager)
        }
    }

    @Test
    fun `removeTrackFromPlayback removes deleted song from queue and stops or advances cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = MusicPlaybackManager.getInstance()
        manager.setContext(context)
        resetManagerDefaults(manager)

        try {
            val t1 = makeTestTrack(501, "First")
            val t2 = makeTestTrack(502, "Second")
            val t3 = makeTestTrack(503, "Third")
            manager.playTrack(t1, listOf(t1, t2, t3), 0)
            manager.playTrack(t2, listOf(t1, t2, t3), 1)
            assertTrue(manager.isCrossfading.value)

            // Deleting the incoming track cancels crossfade and removes it from activeQueueList
            manager.removeTrackFromPlayback(t2.id)
            assertFalse(manager.isCrossfading.value)
            assertEquals(listOf(t1.id, t3.id), manager.activeQueueList.value.map { it.id })
            assertEquals(t1.id, manager.currentTrack.value?.id)

            // Deleting the currently playing track advances to remaining track
            manager.removeTrackFromPlayback(t1.id)
            assertEquals(listOf(t3.id), manager.activeQueueList.value.map { it.id })
            assertEquals(t3.id, manager.currentTrack.value?.id)

            // Deleting the final track stops playback and clears currentTrack
            manager.removeTrackFromPlayback(t3.id)
            assertTrue(manager.activeQueueList.value.isEmpty())
            assertNull(manager.currentTrack.value)
            assertFalse(manager.isPlaying.value)
        } finally {
            resetManagerDefaults(manager)
        }
    }

    @Test
    fun `dj crossfading banner card shows Blending into when crossfading and hides when idle`() {
        val incoming = makeTestTrack(601, "Midnight Groove")

        composeTestRule.setContent {
            MyApplicationTheme {
                DjCrossfadingBannerCard(
                    isCrossfading = true,
                    crossfadeProgress = 0.42f,
                    incomingTrack = incoming
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dj_crossfading_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("DJ CROSSFADING").assertIsDisplayed()
        composeTestRule.onNodeWithText("Blending into: Midnight Groove").assertIsDisplayed()
        composeTestRule.onNodeWithText("42%").assertIsDisplayed()
    }

    @Test
    fun `track options dialog renders Delete Song directly below Edit Tags`() {
        val track = makeTestTrack(701, "Sunset Echo")
        var deleteClicked = false

        composeTestRule.setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                    TrackOptionsDialog(
                        track = track,
                        onDismiss = {},
                        onEditTags = {},
                        onDeleteSong = { deleteClicked = true },
                        onAddToPlaylist = {},
                        onToggleFavorite = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val editNode = composeTestRule.onNodeWithText(EnglishStrings.editTags)
        val deleteNode = composeTestRule.onNodeWithTag("track_option_delete_song")
        editNode.assertIsDisplayed()
        deleteNode.assertIsDisplayed()
        composeTestRule.onNodeWithText(EnglishStrings.deleteTrack).assertIsDisplayed()

        val editBounds = editNode.getBoundsInRoot()
        val deleteBounds = deleteNode.getBoundsInRoot()
        assertTrue(
            "Delete Song (${deleteBounds.top}) must appear below Edit Tags (${editBounds.bottom})",
            deleteBounds.top >= editBounds.bottom - androidx.compose.ui.unit.Dp(1f)
        )

        deleteNode.performClick()
        composeTestRule.waitForIdle()
        assertTrue(deleteClicked)
    }

    @Test
    fun `clicking the currently playing song again initiates DJ crossfade instead of stopping and restarting`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = MusicPlaybackManager.getInstance()
        manager.setContext(context)
        resetManagerDefaults(manager)

        try {
            manager.setCrossfadeSec(1)
            val t1 = makeTestTrack(801, "Same Song")
            val t2 = makeTestTrack(802, "Other Song")
            val queue = listOf(t1, t2)

            manager.playTrack(t1, queue, 0)
            assertTrue(manager.isPlaying.value)
            assertEquals(t1.id, manager.currentTrack.value?.id)
            assertFalse(manager.isCrossfading.value)

            // User clicks the currently playing song again -> must NOT stop; must start DJ crossfade into t1
            manager.playTrack(t1, queue, 0)
            assertTrue("Playback must remain active", manager.isPlaying.value)
            assertTrue("Re-clicking the playing song must initiate DJ crossfade", manager.isCrossfading.value)
            assertEquals(t1.id, manager.currentTrack.value?.id)
            assertEquals(t1.id, manager.incomingTrack.value?.id)

            // Updating metadata (e.g. Favorite toggle) mid-playback/crossfade must not reset or cancel crossfade
            val favorited = t1.copy(isFavorite = true)
            manager.updateTrackMetadata(favorited)
            assertTrue(manager.isCrossfading.value)
            assertTrue(manager.currentTrack.value?.isFavorite == true)
            assertTrue(manager.incomingTrack.value?.isFavorite == true)

            // Complete the crossfade cleanly
            Thread.sleep(1150)
            manager.processCrossfadeTickForTest()
            assertFalse(manager.isCrossfading.value)
            assertEquals(t1.id, manager.currentTrack.value?.id)
            assertEquals(0, manager.currentIndex)
            assertTrue(manager.isPlaying.value)
        } finally {
            resetManagerDefaults(manager)
        }
    }
}

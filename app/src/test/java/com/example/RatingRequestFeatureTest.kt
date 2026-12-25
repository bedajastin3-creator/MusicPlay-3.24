package com.example

import android.app.Activity
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.rating.AppRatingManager
import com.example.rating.OfficialPlayReviewClient
import com.example.rating.ReviewPromptConfig
import com.example.rating.ReviewTriggerResult
import com.example.ui.RateMusicPlayCard
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class RatingRequestFeatureTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class RecordingReviewClient(
        private val flowSucceeds: Boolean = true,
        private val storeOpens: Boolean = true,
        private val errorCode: Int? = null
    ) : OfficialPlayReviewClient {
        var reviewFlowCalls = 0
        var playStoreFallbackCalls = 0

        override fun launchOfficialReviewFlow(
            activity: Activity,
            onComplete: (succeeded: Boolean, errorCode: Int?, errorMessage: String?) -> Unit
        ) {
            reviewFlowCalls++
            onComplete(flowSucceeds, errorCode, if (flowSucceeds) null else "Unavailable")
        }

        override fun openPlayStoreListing(context: Context): Boolean {
            playStoreFallbackCalls++
            return storeOpens
        }
    }

    @Test
    fun `rate card renders cleanly and triggers official review callback directly`() {
        var clicks = 0
        composeTestRule.setContent {
            MyApplicationTheme {
                RateMusicPlayCard(onRateClick = { clicks++ })
            }
        }

        composeTestRule.onNodeWithTag("rate_app_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Rate MusicPlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rate_app_button").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `automatic review requires 7 days, 10 debounced listening sessions, idle state, and 90-day cooldown`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_official_auto_review", Context.MODE_PRIVATE).apply {
            edit().clear().commit()
        }
        val minuteMs = 60L * 1000L
        val dayMs = 24L * 60L * minuteMs
        var now = 1_000_000L

        val client = RecordingReviewClient(flowSucceeds = true)
        val manager = AppRatingManager(
            context = context,
            config = ReviewPromptConfig(),
            reviewClient = client,
            timeProvider = { now },
            prefs = prefs
        )
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()

        manager.recordAppLaunch()

        // First listening session recorded; rapid repeat within 30 minutes ignored
        assertTrue(manager.recordListeningSession())
        now += 5 * minuteMs
        assertFalse(manager.recordListeningSession())

        // Record remaining 9 sessions spaced properly
        repeat(9) {
            now += 31 * minuteMs
            assertTrue(manager.recordListeningSession())
        }
        assertEquals(10, prefs.getInt(AppRatingManager.KEY_LISTENING_SESSIONS, 0))

        // Less than 7 days old -> must NOT request
        assertFalse(manager.isEligibleForAutoRequest())
        manager.maybeRequestAutoReview(activity, isPlaying = false, hasActiveOverlay = false, hasActiveUpdateFlow = false)
        assertEquals(0, client.reviewFlowCalls)

        // Advance past day 7, verify blocked during playback, overlay, or update flow
        now += 7 * dayMs
        assertTrue(manager.isEligibleForAutoRequest())
        manager.maybeRequestAutoReview(activity, isPlaying = true, hasActiveOverlay = false, hasActiveUpdateFlow = false)
        manager.maybeRequestAutoReview(activity, isPlaying = false, hasActiveOverlay = true, hasActiveUpdateFlow = false)
        manager.maybeRequestAutoReview(activity, isPlaying = false, hasActiveOverlay = false, hasActiveUpdateFlow = true)
        assertEquals(0, client.reviewFlowCalls)

        // Idle & unobstructed -> launches official Google Play In-App Review directly
        var autoResult: ReviewTriggerResult? = null
        manager.maybeRequestAutoReview(activity, isPlaying = false, hasActiveOverlay = false, hasActiveUpdateFlow = false) {
            autoResult = it
        }
        assertEquals(ReviewTriggerResult.FLOW_COMPLETED, autoResult)
        assertEquals(1, client.reviewFlowCalls)
        assertEquals(0, client.playStoreFallbackCalls)

        // Cooldown prevents repeating for 90 days
        manager.recordAppLaunch()
        now += 89 * dayMs
        assertFalse(manager.isEligibleForAutoRequest())
        now += 1 * dayMs
        assertTrue(manager.isEligibleForAutoRequest())
    }

    @Test
    fun `manual review falls back to Play Store only on failure while automatic review stays silent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dayMs = 24L * 60L * 60L * 1000L
        var now = 5_000_000L
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()

        // Manual failure -> opens official Play Store fallback
        val failingManualClient = RecordingReviewClient(flowSucceeds = false, storeOpens = true, errorCode = -1)
        val manualManager = AppRatingManager(
            context = context,
            reviewClient = failingManualClient,
            timeProvider = { now },
            prefs = context.getSharedPreferences("test_manual_fail_prefs", Context.MODE_PRIVATE).apply {
                edit().clear().commit()
            }
        )
        var manualResult: ReviewTriggerResult? = null
        manualManager.requestManualReview(activity) { manualResult = it }
        assertEquals(1, failingManualClient.reviewFlowCalls)
        assertEquals(1, failingManualClient.playStoreFallbackCalls)
        assertEquals(ReviewTriggerResult.OPENED_PLAY_STORE_FALLBACK, manualResult)

        // Automatic failure -> silent, NO Play Store redirect
        val failingAutoClient = RecordingReviewClient(flowSucceeds = false, storeOpens = true, errorCode = -1)
        val autoPrefs = context.getSharedPreferences("test_auto_fail_prefs", Context.MODE_PRIVATE).apply {
            edit().clear().commit()
        }
        val autoManager = AppRatingManager(
            context = context,
            config = ReviewPromptConfig(minListeningSessions = 1, minDaysSinceFirstLaunch = 0L),
            reviewClient = failingAutoClient,
            timeProvider = { now },
            prefs = autoPrefs
        )
        autoManager.recordAppLaunch()
        autoManager.recordListeningSession()
        now += dayMs

        var autoResult: ReviewTriggerResult? = null
        autoManager.maybeRequestAutoReview(activity, isPlaying = false, hasActiveOverlay = false, hasActiveUpdateFlow = false) {
            autoResult = it
        }
        assertEquals(1, failingAutoClient.reviewFlowCalls)
        assertEquals(0, failingAutoClient.playStoreFallbackCalls)
        assertEquals(ReviewTriggerResult.FAILED_SILENT, autoResult)
    }

    @Test
    fun `finishing activity skips launching review flow safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val client = RecordingReviewClient(flowSucceeds = true)
        val manager = AppRatingManager(
            context = context,
            reviewClient = client,
            prefs = context.getSharedPreferences("test_lifecycle_prefs", Context.MODE_PRIVATE).apply {
                edit().clear().commit()
            }
        )
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        activity.finish()

        var result: ReviewTriggerResult? = null
        manager.requestManualReview(activity) { result = it }
        assertEquals(ReviewTriggerResult.SKIPPED_LIFECYCLE_INVALID, result)
        assertEquals(0, client.reviewFlowCalls)
    }
}

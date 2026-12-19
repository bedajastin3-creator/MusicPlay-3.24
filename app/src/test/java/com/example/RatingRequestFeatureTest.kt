package com.example

import android.app.Activity
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.rating.AppRatingManager
import com.example.rating.PlayReviewLauncher
import com.example.rating.RatingPromptConfig
import com.example.rating.RatingSubmissionOutcome
import com.example.ui.MAX_REVIEW_COMMENT_LENGTH
import com.example.ui.RatingRequestDialog
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    private class FakePlayReviewLauncher(
        private val shouldFailInAppReview: Boolean = false
    ) : PlayReviewLauncher {
        var inAppReviewCalls = 0
        var storeListingCalls = 0
        var lastCopiedComment: String? = null

        override fun launchInAppReview(activity: Activity, onFallbackToStore: () -> Unit) {
            inAppReviewCalls++
            if (shouldFailInAppReview) {
                onFallbackToStore()
            }
        }

        override fun openPlayStoreListing(context: Context, commentToCopy: String?): Boolean {
            storeListingCalls++
            lastCopiedComment = commentToCopy
            return true
        }
    }

    @Test
    fun `stars start empty, update progressively on tap, and allow changing rating freely`() {
        composeTestRule.setContent {
            MyApplicationTheme {
                RatingRequestDialog(
                    onSubmitReview = { _, _ -> },
                    onDismiss = {}
                )
            }
        }

        // Heading and core controls render clearly
        composeTestRule.onNodeWithText("We Know How Much You Enjoy MusicPlay! 🎵").assertIsDisplayed()
        composeTestRule.onNodeWithText("Share Your Experience").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("SUBMIT REVIEW").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Maybe Later").performScrollTo().assertIsDisplayed()

        // All 5 stars must initially be empty (unselected)
        for (star in 1..5) {
            composeTestRule.onNodeWithTag("rating_star_$star").assertIsNotSelected()
        }

        // Tap star 3 -> stars 1..3 selected, 4..5 unselected
        composeTestRule.onNodeWithTag("rating_star_3").performClick()
        for (star in 1..3) {
            composeTestRule.onNodeWithTag("rating_star_$star").assertIsSelected()
        }
        for (star in 4..5) {
            composeTestRule.onNodeWithTag("rating_star_$star").assertIsNotSelected()
        }

        // Change to star 5 -> all 5 selected
        composeTestRule.onNodeWithTag("rating_star_5").performClick()
        for (star in 1..5) {
            composeTestRule.onNodeWithTag("rating_star_$star").assertIsSelected()
        }

        // Change down to star 2 -> only 1..2 selected
        composeTestRule.onNodeWithTag("rating_star_2").performClick()
        for (star in 1..2) {
            composeTestRule.onNodeWithTag("rating_star_$star").assertIsSelected()
        }
        for (star in 3..5) {
            composeTestRule.onNodeWithTag("rating_star_$star").assertIsNotSelected()
        }
    }

    @Test
    fun `submit validates rating, supports editing comment with counter cap, and maybe later dismisses`() {
        var submittedRating: Int? = null
        var submittedComment: String? = null
        var dismissed = false

        composeTestRule.setContent {
            MyApplicationTheme {
                RatingRequestDialog(
                    onSubmitReview = { rating, comment ->
                        submittedRating = rating
                        submittedComment = comment
                    },
                    onDismiss = { dismissed = true }
                )
            }
        }

        // Submit without selecting a star -> shows validation error, does not submit
        composeTestRule.onNodeWithTag("submit_review_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("rating_validation_error").performScrollTo().assertIsDisplayed()
        assertNull(submittedRating)

        // Enter & edit comment, confirm counter updates and respects max length
        composeTestRule.onNodeWithTag("rating_comment_input").performTextInput("Great sound!")
        composeTestRule.onNodeWithText("12 / $MAX_REVIEW_COMMENT_LENGTH").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rating_comment_input").performTextClearance()
        val overLimit = "a".repeat(MAX_REVIEW_COMMENT_LENGTH + 20)
        composeTestRule.onNodeWithTag("rating_comment_input").performTextInput(overLimit)
        composeTestRule.onNodeWithText("$MAX_REVIEW_COMMENT_LENGTH / $MAX_REVIEW_COMMENT_LENGTH").assertIsDisplayed()

        // Edit to a realistic review and select 4 stars, then submit
        composeTestRule.onNodeWithTag("rating_comment_input").performTextClearance()
        composeTestRule.onNodeWithTag("rating_comment_input").performTextInput("  Smooth DJ crossfade!  ")
        composeTestRule.onNodeWithTag("rating_star_4").performClick()
        composeTestRule.onNodeWithTag("submit_review_button").performClick()

        assertEquals(4, submittedRating)
        assertEquals("Smooth DJ crossfade!", submittedComment)

        // Maybe Later dismisses cleanly
        composeTestRule.onNodeWithTag("maybe_later_button").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun `rating dialog renders cleanly under light color scheme as well`() {
        composeTestRule.setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                RatingRequestDialog(
                    onSubmitReview = { _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("rating_request_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rating_star_1").performClick()
        composeTestRule.onNodeWithTag("rating_star_1").assertIsSelected()
    }

    @Test
    fun `manager respects playback state, sessions, dismissal cooldowns, and Google Play flows`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_rating_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val dayMs = 24L * 60L * 60L * 1000L
        var now = 1_000_000L
        val launcher = FakePlayReviewLauncher()
        val manager = AppRatingManager(
            context = context,
            config = RatingPromptConfig(),
            reviewLauncher = launcher,
            timeProvider = { now },
            prefs = prefs
        )

        // First 2 sessions -> not eligible yet
        manager.recordAppLaunch()
        manager.recordAppLaunch()
        assertFalse(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = false, hasActiveUpdateDialog = false))

        // 3rd session, but < 3 days old -> still not eligible
        manager.recordAppLaunch()
        assertFalse(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = false, hasActiveUpdateDialog = false))

        // Advance 3 days, but music is playing or overlay is open -> must NOT interrupt
        now += 3 * dayMs
        assertFalse(manager.evaluateAutoPrompt(isPlaying = true, hasActiveOverlay = false, hasActiveUpdateDialog = false))
        assertFalse(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = true, hasActiveUpdateDialog = false))
        assertFalse(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = false, hasActiveUpdateDialog = true))

        // Idle & eligible -> displays once per session
        assertTrue(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = false, hasActiveUpdateDialog = false))
        assertTrue(manager.shouldShowRatingDialog.value)

        // Dismiss ("Maybe Later") -> 14-day cooldown
        manager.dismissPrompt()
        assertFalse(manager.shouldShowRatingDialog.value)
        manager.recordAppLaunch()
        now += 13 * dayMs
        assertFalse(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = false, hasActiveUpdateDialog = false))

        now += 1 * dayMs // day 14 since 1st dismissal
        assertTrue(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = false, hasActiveUpdateDialog = false))
        manager.dismissPrompt()

        // 2nd dismissal -> 30-day cooldown
        manager.recordAppLaunch()
        now += 29 * dayMs
        assertFalse(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = false, hasActiveUpdateDialog = false))
        now += 1 * dayMs
        assertTrue(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = false, hasActiveUpdateDialog = false))

        val activity = Robolectric.buildActivity(Activity::class.java).create().get()

        // Invalid rating rejected
        assertEquals(
            RatingSubmissionOutcome.INVALID_RATING,
            manager.submitReview(activity, rating = 0, comment = "No stars")
        )

        // Star-only review routes to official Google Play In-App Review API
        assertEquals(
            RatingSubmissionOutcome.LAUNCHED_IN_APP_REVIEW,
            manager.submitReview(activity, rating = 4, comment = "")
        )
        assertEquals(1, launcher.inAppReviewCalls)
        assertEquals(0, launcher.storeListingCalls)

        // Post-review cooldown (90 days) prevents repeated prompts
        manager.recordAppLaunch()
        now += 89 * dayMs
        assertFalse(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = false, hasActiveUpdateDialog = false))
        now += 1 * dayMs
        assertTrue(manager.evaluateAutoPrompt(isPlaying = false, hasActiveOverlay = false, hasActiveUpdateDialog = false))

        // Written comment copies text and opens official Play Store listing
        assertEquals(
            RatingSubmissionOutcome.OPENED_PLAY_STORE_WITH_COMMENT,
            manager.submitReview(activity, rating = 5, comment = "Love offline playback!")
        )
        assertEquals(1, launcher.storeListingCalls)
        assertEquals("Love offline playback!", launcher.lastCopiedComment)

        // In-App Review failure falls back cleanly to Play Store listing
        val failingLauncher = FakePlayReviewLauncher(shouldFailInAppReview = true)
        val fallbackManager = AppRatingManager(
            context = context,
            config = RatingPromptConfig(),
            reviewLauncher = failingLauncher,
            timeProvider = { now },
            prefs = context.getSharedPreferences("test_rating_fallback_prefs", Context.MODE_PRIVATE).also {
                it.edit().clear().commit()
            }
        )
        assertEquals(
            RatingSubmissionOutcome.OPENED_PLAY_STORE_FALLBACK,
            fallbackManager.submitReview(activity, rating = 3, comment = "")
        )
        assertEquals(1, failingLauncher.inAppReviewCalls)
        assertEquals(1, failingLauncher.storeListingCalls)
    }
}

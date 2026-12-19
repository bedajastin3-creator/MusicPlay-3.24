package com.example.rating

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import android.widget.Toast
import com.example.R
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Policy thresholds controlling when the rating request popup may appear automatically.
 * Designed to avoid interrupting listening sessions and to respect Google Play In-App Review quotas.
 */
data class RatingPromptConfig(
    val minSessionsBeforePrompt: Int = 3,
    val minDaysSinceFirstLaunch: Long = 3L,
    val firstDismissCooldownDays: Long = 14L,
    val secondDismissCooldownDays: Long = 30L,
    val repeatDismissCooldownDays: Long = 60L,
    val postReviewCooldownDays: Long = 90L
)

/**
 * Outcome of submitting a user's rating and optional comment to the official Google Play flow.
 */
enum class RatingSubmissionOutcome {
    INVALID_RATING,
    LAUNCHED_IN_APP_REVIEW,
    OPENED_PLAY_STORE_WITH_COMMENT,
    OPENED_PLAY_STORE_FALLBACK
}

/**
 * Abstraction over the Google Play In-App Review API and Play Store listing intent
 * so prompt logic can be tested cleanly on the JVM with Robolectric.
 */
interface PlayReviewLauncher {
    fun launchInAppReview(activity: Activity, onFallbackToStore: () -> Unit)
    fun openPlayStoreListing(context: Context, commentToCopy: String?): Boolean
}

class DefaultPlayReviewLauncher(
    private val packageId: String = MUSIC_PLAY_PACKAGE_ID
) : PlayReviewLauncher {

    override fun launchInAppReview(activity: Activity, onFallbackToStore: () -> Unit) {
        try {
            val reviewManager = ReviewManagerFactory.create(activity.applicationContext)
            reviewManager.requestReviewFlow().addOnCompleteListener { requestTask ->
                if (requestTask.isSuccessful) {
                    val reviewInfo = requestTask.result
                    if (!activity.isFinishing && !activity.isDestroyed) {
                        reviewManager.launchReviewFlow(activity, reviewInfo)
                            .addOnCompleteListener {
                                // Per Google Play In-App Review guidelines, the API does not report
                                // whether a user submitted or saw the dialog. Never claim publication.
                                Log.d(TAG, "Google Play In-App Review flow completed.")
                            }
                    } else {
                        Log.d(TAG, "Skipping In-App Review launch because host activity is finishing.")
                    }
                } else {
                    Log.w(
                        TAG,
                        "Google Play In-App Review request failed: ${requestTask.exception?.message}"
                    )
                    onFallbackToStore()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start Google Play In-App Review flow: ${e.message}")
            onFallbackToStore()
        }
    }

    override fun openPlayStoreListing(context: Context, commentToCopy: String?): Boolean {
        if (!commentToCopy.isNullOrBlank()) {
            try {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clip = ClipData.newPlainText("MusicPlay Review", commentToCopy)
                clipboard?.setPrimaryClip(clip)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to copy review comment to clipboard: ${e.message}")
            }
        }

        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageId")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage("com.android.vending")
        }
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$packageId")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(marketIntent)
            true
        } catch (_: Exception) {
            try {
                context.startActivity(webIntent)
                true
            } catch (e: Exception) {
                Log.w(TAG, "Unable to open Google Play Store listing: ${e.message}")
                false
            }
        }
    }

    companion object {
        private const val TAG = "AppRatingManager"
        const val MUSIC_PLAY_PACKAGE_ID = "co.musicplay.ap"
    }
}

/**
 * Coordinates when to display the MusicPlay rating request popup, persists dismissal and
 * review cooldowns, and routes submissions through Google Play's official review flows.
 */
class AppRatingManager(
    context: Context,
    private val config: RatingPromptConfig = RatingPromptConfig(),
    private val reviewLauncher: PlayReviewLauncher = DefaultPlayReviewLauncher(),
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {
    private val appContext = context.applicationContext

    private val _shouldShowRatingDialog = MutableStateFlow(false)
    val shouldShowRatingDialog: StateFlow<Boolean> = _shouldShowRatingDialog.asStateFlow()

    private var promptShownThisSession = false

    /**
     * Records a cold app launch so the rating popup only appears after users have had
     * a reasonable opportunity to enjoy MusicPlay.
     */
    fun recordAppLaunch() {
        val now = timeProvider()
        val firstLaunch = prefs.getLong(KEY_FIRST_LAUNCH_AT_MS, 0L)
        val sessions = prefs.getInt(KEY_SESSION_COUNT, 0) + 1
        prefs.edit().apply {
            if (firstLaunch <= 0L) {
                putLong(KEY_FIRST_LAUNCH_AT_MS, now)
            }
            putInt(KEY_SESSION_COUNT, sessions)
            apply()
        }
        promptShownThisSession = false
    }

    /**
     * Evaluates whether the rating request popup should be shown automatically.
     * Never interrupts active playback or overlaps another modal/update prompt.
     */
    fun evaluateAutoPrompt(
        isPlaying: Boolean,
        hasActiveOverlay: Boolean,
        hasActiveUpdateDialog: Boolean
    ): Boolean {
        if (_shouldShowRatingDialog.value) return true
        if (promptShownThisSession || isPlaying || hasActiveOverlay || hasActiveUpdateDialog) {
            return false
        }
        if (!isEligibleNow()) {
            return false
        }
        promptShownThisSession = true
        prefs.edit().putLong(KEY_LAST_PROMPT_SHOWN_AT_MS, timeProvider()).apply()
        _shouldShowRatingDialog.value = true
        return true
    }

    /**
     * Checks persisted session count, app age, dismissal cooldown, and post-review cooldown.
     */
    fun isEligibleNow(): Boolean {
        val now = timeProvider()
        val firstLaunchAt = prefs.getLong(KEY_FIRST_LAUNCH_AT_MS, 0L)
        val sessionCount = prefs.getInt(KEY_SESSION_COUNT, 0)

        if (firstLaunchAt <= 0L || sessionCount < config.minSessionsBeforePrompt) {
            return false
        }
        if (now - firstLaunchAt < config.minDaysSinceFirstLaunch * MILLIS_PER_DAY) {
            return false
        }

        val lastSubmittedAt = prefs.getLong(KEY_LAST_SUBMITTED_AT_MS, 0L)
        if (lastSubmittedAt > 0L &&
            now - lastSubmittedAt < config.postReviewCooldownDays * MILLIS_PER_DAY
        ) {
            return false
        }

        val lastDismissedAt = prefs.getLong(KEY_LAST_DISMISSED_AT_MS, 0L)
        if (lastDismissedAt > 0L) {
            val dismissCount = prefs.getInt(KEY_DISMISS_COUNT, 1).coerceAtLeast(1)
            val cooldownDays = when (dismissCount) {
                1 -> config.firstDismissCooldownDays
                2 -> config.secondDismissCooldownDays
                else -> config.repeatDismissCooldownDays
            }
            if (now - lastDismissedAt < cooldownDays * MILLIS_PER_DAY) {
                return false
            }
        }

        return true
    }

    /**
     * Dismisses the rating popup ("Maybe Later" or back/outside tap) and persists cooldown state.
     */
    fun dismissPrompt() {
        val now = timeProvider()
        val updatedCount = prefs.getInt(KEY_DISMISS_COUNT, 0) + 1
        prefs.edit()
            .putInt(KEY_DISMISS_COUNT, updatedCount)
            .putLong(KEY_LAST_DISMISSED_AT_MS, now)
            .apply()
        _shouldShowRatingDialog.value = false
    }

    /**
     * Validates the submitted rating (1..5) and optional comment, then routes the user
     * to Google Play's official In-App Review flow (when no comment needs transferring)
     * or copies the written comment and opens MusicPlay's Play Store listing so the user
     * can complete and publish their review themselves.
     */
    fun submitReview(
        activity: Activity,
        rating: Int,
        comment: String
    ): RatingSubmissionOutcome {
        if (rating !in 1..5) {
            return RatingSubmissionOutcome.INVALID_RATING
        }

        val trimmedComment = comment.trim()
        val now = timeProvider()
        prefs.edit()
            .putLong(KEY_LAST_SUBMITTED_AT_MS, now)
            .apply()
        _shouldShowRatingDialog.value = false

        return if (trimmedComment.isNotEmpty()) {
            val opened = reviewLauncher.openPlayStoreListing(activity, trimmedComment)
            val msgRes = if (opened) {
                R.string.rating_comment_copied_play_store
            } else {
                R.string.rating_play_store_error
            }
            Toast.makeText(appContext, msgRes, Toast.LENGTH_LONG).show()
            RatingSubmissionOutcome.OPENED_PLAY_STORE_WITH_COMMENT
        } else {
            var fallbackTriggered = false
            reviewLauncher.launchInAppReview(activity) {
                fallbackTriggered = true
                val opened = reviewLauncher.openPlayStoreListing(activity, commentToCopy = null)
                val msgRes = if (opened) {
                    R.string.rating_opening_play_store
                } else {
                    R.string.rating_play_store_error
                }
                Toast.makeText(appContext, msgRes, Toast.LENGTH_LONG).show()
            }
            if (fallbackTriggered) {
                RatingSubmissionOutcome.OPENED_PLAY_STORE_FALLBACK
            } else {
                RatingSubmissionOutcome.LAUNCHED_IN_APP_REVIEW
            }
        }
    }

    companion object {
        const val PREFS_NAME = "musicplay_rating_prompt"
        const val KEY_FIRST_LAUNCH_AT_MS = "first_launch_at_ms"
        const val KEY_SESSION_COUNT = "session_count"
        const val KEY_DISMISS_COUNT = "dismiss_count"
        const val KEY_LAST_DISMISSED_AT_MS = "last_dismissed_at_ms"
        const val KEY_LAST_SUBMITTED_AT_MS = "last_submitted_at_ms"
        const val KEY_LAST_PROMPT_SHOWN_AT_MS = "last_prompt_shown_at_ms"
        private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

        @Volatile
        private var instance: AppRatingManager? = null

        fun getInstance(context: Context): AppRatingManager {
            return instance ?: synchronized(this) {
                instance ?: AppRatingManager(context).also { instance = it }
            }
        }
    }
}

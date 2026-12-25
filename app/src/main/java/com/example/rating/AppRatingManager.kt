package com.example.rating

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import com.google.android.play.core.review.ReviewException
import com.google.android.play.core.review.ReviewManagerFactory
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Eligibility thresholds for automatic Google Play In-App Review requests.
 * Per Google Play policy, requests happen only after sufficient app usage and
 * avoid interrupting active playback or repeatedly prompting the same user.
 */
data class ReviewPromptConfig(
    val minListeningSessions: Int = 10,
    val minDaysSinceFirstLaunch: Long = 7L,
    val minSessionGapMinutes: Long = 30L,
    val autoRequestCooldownDays: Long = 90L
)

/**
 * Result of initiating a review flow. Completion of Google's API flow never implies
 * that a user saw the dialog or submitted/published a review.
 */
enum class ReviewTriggerResult {
    SKIPPED_NOT_ELIGIBLE,
    SKIPPED_IN_FLIGHT,
    SKIPPED_LIFECYCLE_INVALID,
    FLOW_COMPLETED,
    FAILED_SILENT,
    OPENED_PLAY_STORE_FALLBACK,
    FAILED_FALLBACK_UNAVAILABLE
}

/**
 * Thin wrapper around Google's official Play In-App Review API and the Play Store listing
 * fallback (manual trigger only), allowing deterministic unit testing of eligibility and
 * error-handling logic without using FakeReviewManager as proof of Play submissions.
 */
interface OfficialPlayReviewClient {
    fun launchOfficialReviewFlow(
        activity: Activity,
        onComplete: (succeeded: Boolean, errorCode: Int?, errorMessage: String?) -> Unit
    )

    fun openPlayStoreListing(context: Context): Boolean
}

class DefaultOfficialPlayReviewClient(
    private val packageId: String = MUSIC_PLAY_PACKAGE_ID
) : OfficialPlayReviewClient {

    override fun launchOfficialReviewFlow(
        activity: Activity,
        onComplete: (succeeded: Boolean, errorCode: Int?, errorMessage: String?) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onComplete(false, null, "Host activity is finishing or destroyed.")
            return
        }

        try {
            val reviewManager = ReviewManagerFactory.create(activity.applicationContext)
            val request = reviewManager.requestReviewFlow()
            request.addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val reviewInfo = task.result
                    if (activity.isFinishing || activity.isDestroyed) {
                        onComplete(false, null, "Host activity ended before launchReviewFlow.")
                        return@addOnCompleteListener
                    }
                    try {
                        val flow = reviewManager.launchReviewFlow(activity, reviewInfo)
                        flow.addOnCompleteListener {
                            // Per Google Play In-App Review documentation: the API does not
                            // indicate whether the user reviewed or even whether the dialog
                            // was shown. Simply return control to normal app flow.
                            Log.d(TAG, "Google Play In-App Review flow finished.")
                            onComplete(true, null, null)
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "launchReviewFlow failed: ${e.message}")
                        onComplete(false, null, e.message)
                    }
                } else {
                    val exception = task.exception
                    val errorCode = (exception as? ReviewException)?.errorCode
                    Log.w(
                        TAG,
                        "requestReviewFlow failed (errorCode=$errorCode): ${exception?.message}"
                    )
                    onComplete(false, errorCode, exception?.message)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to initialize Play In-App ReviewManager: ${e.message}")
            onComplete(false, null, e.message)
        }
    }

    override fun openPlayStoreListing(context: Context): Boolean {
        val appContext = context.applicationContext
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
            appContext.startActivity(marketIntent)
            true
        } catch (_: Exception) {
            try {
                appContext.startActivity(webIntent)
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
 * Manages official Google Play In-App Review eligibility, cooldown persistence, lifecycle safety,
 * and manual Play Store fallback without any custom pre-dialog or clipboard copying.
 */
class AppRatingManager(
    context: Context,
    private val config: ReviewPromptConfig = ReviewPromptConfig(),
    private val reviewClient: OfficialPlayReviewClient = DefaultOfficialPlayReviewClient(),
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {
    private val appContext = context.applicationContext
    private val isRequestInFlight = AtomicBoolean(false)
    private var autoAttemptedThisLaunch = false

    /**
     * Records the first app launch timestamp (if unset) and resets per-launch auto-request guard.
     */
    fun recordAppLaunch() {
        val now = timeProvider()
        if (prefs.getLong(KEY_FIRST_LAUNCH_AT_MS, 0L) <= 0L) {
            prefs.edit().putLong(KEY_FIRST_LAUNCH_AT_MS, now).apply()
        }
        autoAttemptedThisLaunch = false
    }

    /**
     * Records a meaningful listening session when the user actually plays music.
     * Debounced by [ReviewPromptConfig.minSessionGapMinutes] so rapid pause/play taps
     * do not inflate the session count.
     */
    fun recordListeningSession(): Boolean {
        val now = timeProvider()
        val firstLaunch = prefs.getLong(KEY_FIRST_LAUNCH_AT_MS, 0L)
        val lastSessionAt = prefs.getLong(KEY_LAST_SESSION_RECORDED_AT_MS, 0L)
        val minGapMs = config.minSessionGapMinutes * MILLIS_PER_MINUTE

        if (lastSessionAt > 0L && (now - lastSessionAt) < minGapMs) {
            if (firstLaunch <= 0L) {
                prefs.edit().putLong(KEY_FIRST_LAUNCH_AT_MS, now).apply()
            }
            return false
        }

        val updatedSessions = prefs.getInt(KEY_LISTENING_SESSIONS, 0) + 1
        prefs.edit().apply {
            if (firstLaunch <= 0L) {
                putLong(KEY_FIRST_LAUNCH_AT_MS, now)
            }
            putInt(KEY_LISTENING_SESSIONS, updatedSessions)
            putLong(KEY_LAST_SESSION_RECORDED_AT_MS, now)
            apply()
        }
        return true
    }

    /**
     * Evaluates whether MusicPlay may automatically request Google's official review dialog.
     * Requires at least [ReviewPromptConfig.minDaysSinceFirstLaunch] days,
     * [ReviewPromptConfig.minListeningSessions] listening sessions, and respects cooldown.
     */
    fun isEligibleForAutoRequest(): Boolean {
        val now = timeProvider()
        val firstLaunchAt = prefs.getLong(KEY_FIRST_LAUNCH_AT_MS, 0L)
        val listeningSessions = prefs.getInt(KEY_LISTENING_SESSIONS, 0)

        if (firstLaunchAt <= 0L || listeningSessions < config.minListeningSessions) {
            return false
        }
        if ((now - firstLaunchAt) < config.minDaysSinceFirstLaunch * MILLIS_PER_DAY) {
            return false
        }

        val lastRequestedAt = prefs.getLong(KEY_LAST_REQUESTED_AT_MS, 0L)
        if (lastRequestedAt > 0L &&
            (now - lastRequestedAt) < config.autoRequestCooldownDays * MILLIS_PER_DAY
        ) {
            return false
        }

        return true
    }

    /**
     * Launches Google's official In-App Review flow directly from the manual "Rate MusicPlay"
     * entry. Falls back to opening the official Google Play Store listing ONLY if the review
     * API cannot be requested or launched. Never copies review text to the clipboard.
     */
    fun requestManualReview(
        activity: Activity,
        onResult: (ReviewTriggerResult) -> Unit = {}
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onResult(ReviewTriggerResult.SKIPPED_LIFECYCLE_INVALID)
            return
        }
        if (!isRequestInFlight.compareAndSet(false, true)) {
            onResult(ReviewTriggerResult.SKIPPED_IN_FLIGHT)
            return
        }

        reviewClient.launchOfficialReviewFlow(activity) { succeeded, errorCode, _ ->
            isRequestInFlight.set(false)
            if (succeeded) {
                recordRequestTimestamp()
                onResult(ReviewTriggerResult.FLOW_COMPLETED)
            } else {
                Log.w(TAG, "Manual In-App Review failed (errorCode=$errorCode); opening Play Store listing.")
                val opened = reviewClient.openPlayStoreListing(appContext)
                if (opened) {
                    recordRequestTimestamp()
                    onResult(ReviewTriggerResult.OPENED_PLAY_STORE_FALLBACK)
                } else {
                    onResult(ReviewTriggerResult.FAILED_FALLBACK_UNAVAILABLE)
                }
            }
        }
    }

    /**
     * Attempts an automatic official Google Play In-App Review request only at a convenient
     * moment (no active playback interruption, no open modal/overlay, no active update flow).
     * Errors fail silently without interrupting the user or opening the Play Store.
     */
    fun maybeRequestAutoReview(
        activity: Activity,
        isPlaying: Boolean,
        hasActiveOverlay: Boolean,
        hasActiveUpdateFlow: Boolean,
        onResult: (ReviewTriggerResult) -> Unit = {}
    ) {
        if (autoAttemptedThisLaunch || isPlaying || hasActiveOverlay || hasActiveUpdateFlow) {
            onResult(ReviewTriggerResult.SKIPPED_NOT_ELIGIBLE)
            return
        }
        if (!isEligibleForAutoRequest()) {
            onResult(ReviewTriggerResult.SKIPPED_NOT_ELIGIBLE)
            return
        }
        if (activity.isFinishing || activity.isDestroyed) {
            onResult(ReviewTriggerResult.SKIPPED_LIFECYCLE_INVALID)
            return
        }
        if (!isRequestInFlight.compareAndSet(false, true)) {
            onResult(ReviewTriggerResult.SKIPPED_IN_FLIGHT)
            return
        }

        autoAttemptedThisLaunch = true
        reviewClient.launchOfficialReviewFlow(activity) { succeeded, errorCode, _ ->
            isRequestInFlight.set(false)
            if (succeeded) {
                recordRequestTimestamp()
                onResult(ReviewTriggerResult.FLOW_COMPLETED)
            } else {
                // Per Google guidelines: do not notify the user or redirect on automatic failure.
                Log.d(TAG, "Automatic In-App Review did not run (errorCode=$errorCode).")
                onResult(ReviewTriggerResult.FAILED_SILENT)
            }
        }
    }

    private fun recordRequestTimestamp() {
        val now = timeProvider()
        val updatedCount = prefs.getInt(KEY_REQUEST_COUNT, 0) + 1
        prefs.edit()
            .putLong(KEY_LAST_REQUESTED_AT_MS, now)
            .putInt(KEY_REQUEST_COUNT, updatedCount)
            .apply()
    }

    companion object {
        private const val TAG = "AppRatingManager"
        const val PREFS_NAME = "musicplay_rating_prompt"
        const val KEY_FIRST_LAUNCH_AT_MS = "first_launch_at_ms"
        const val KEY_LISTENING_SESSIONS = "listening_sessions"
        const val KEY_LAST_SESSION_RECORDED_AT_MS = "last_session_recorded_at_ms"
        const val KEY_LAST_REQUESTED_AT_MS = "last_requested_at_ms"
        const val KEY_REQUEST_COUNT = "request_count"
        private const val MILLIS_PER_MINUTE = 60L * 1000L
        private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

        @Volatile
        private var instance: AppRatingManager? = null

        fun getInstance(context: Context): AppRatingManager {
            return instance ?: synchronized(this) {
                instance ?: AppRatingManager(context.applicationContext).also { instance = it }
            }
        }
    }
}

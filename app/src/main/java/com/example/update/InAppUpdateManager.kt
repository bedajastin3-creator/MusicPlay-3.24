package com.example.update

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.ActivityResult as PlayUpdateActivityResult
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class InAppUpdateState {
    object Idle : InAppUpdateState()
    data class UpdateAvailable(
        val appUpdateInfo: AppUpdateInfo,
        val isImmediate: Boolean,
        val availableVersionCode: Int
    ) : InAppUpdateState()
    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytesToDownload: Long
    ) : InAppUpdateState()
    object Downloaded : InAppUpdateState()
}

class InAppUpdateManager internal constructor(
    context: Context,
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context.applicationContext),
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {

    private val _updateState = MutableStateFlow<InAppUpdateState>(InAppUpdateState.Idle)
    val updateState: StateFlow<InAppUpdateState> = _updateState.asStateFlow()

    private var currentAppUpdateInfo: AppUpdateInfo? = null
    private var lastStartedUpdateType: Int? = null
    private var lastStartedVersionCode: Int = -1
    private var lastCheckTimeMs: Long = 0L

    @Volatile
    private var isListenerRegistered = false

    private val installStateUpdatedListener = InstallStateUpdatedListener { state: InstallState ->
        when (state.installStatus()) {
            InstallStatus.PENDING -> {
                _updateState.value = InAppUpdateState.Downloading(0L, 0L)
                Log.d(TAG, "Update download pending.")
            }
            InstallStatus.DOWNLOADING -> {
                val bytes = state.bytesDownloaded()
                val total = state.totalBytesToDownload()
                _updateState.value = InAppUpdateState.Downloading(bytes, total)
                Log.d(TAG, "Update downloading: $bytes / $total")
            }
            InstallStatus.DOWNLOADED -> {
                _updateState.value = InAppUpdateState.Downloaded
                Log.d(TAG, "Update downloaded and ready to install.")
            }
            InstallStatus.INSTALLED -> {
                _updateState.value = InAppUpdateState.Idle
                Log.d(TAG, "Update installed successfully.")
            }
            InstallStatus.FAILED, InstallStatus.CANCELED -> {
                Log.w(TAG, "Update failed or canceled with status: ${state.installStatus()}")
                _updateState.value = InAppUpdateState.Idle
            }
            else -> {
                // Other statuses (INSTALLING, UNKNOWN)
            }
        }
    }

    init {
        registerListener()
    }

    /**
     * Safely registers the Play Core install listener. Idempotent so Activity recreation
     * or screen rotation never leaves the singleton with a dead listener.
     */
    @Synchronized
    fun registerListener() {
        if (isListenerRegistered) return
        try {
            appUpdateManager.registerListener(installStateUpdatedListener)
            isListenerRegistered = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register install listener: ${e.message}")
        }
    }

    @Synchronized
    fun unregisterListener() {
        if (!isListenerRegistered) return
        try {
            appUpdateManager.unregisterListener(installStateUpdatedListener)
        } catch (e: Exception) {
            Log.e(TAG, "Error unregistering listener: ${e.message}")
        } finally {
            isListenerRegistered = false
        }
    }

    fun checkForAppUpdate(isManualCheck: Boolean = false) {
        try {
            lastCheckTimeMs = timeProvider()
            appUpdateManager.appUpdateInfo.addOnSuccessListener { appUpdateInfo ->
                handleAppUpdateInfo(appUpdateInfo, isManualCheck = isManualCheck)
            }.addOnFailureListener { exception ->
                Log.w(TAG, "Play In-App Update check failed: ${exception.message}")
                // Graceful failure - do not disrupt normal app experience
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error checking for in-app updates: ${e.message}")
        }
    }

    private fun handleAppUpdateInfo(appUpdateInfo: AppUpdateInfo, isManualCheck: Boolean) {
        currentAppUpdateInfo = appUpdateInfo
        val availability = appUpdateInfo.updateAvailability()
        val installStatus = appUpdateInfo.installStatus()
        val availableVersion = appUpdateInfo.availableVersionCode()

        Log.d(
            TAG,
            "Play update availability: $availability, installStatus: $installStatus, availableVersion: $availableVersion"
        )

        if (installStatus == InstallStatus.DOWNLOADED) {
            _updateState.value = InAppUpdateState.Downloaded
            return
        }
        if (installStatus == InstallStatus.PENDING || installStatus == InstallStatus.DOWNLOADING) {
            _updateState.value = InAppUpdateState.Downloading(0L, 0L)
            return
        }

        if (availability == UpdateAvailability.UPDATE_AVAILABLE) {
            val updatePriority = appUpdateInfo.updatePriority()
            val stalenessDays = appUpdateInfo.clientVersionStalenessDays() ?: 0

            // High priority (>= 4) or staleness >= 14 days qualifies as immediate update.
            // Normal releases use Flexible so users update right inside MusicPlay while listening.
            val isImmediate = (updatePriority >= IMMEDIATE_PRIORITY_THRESHOLD ||
                    stalenessDays >= IMMEDIATE_STALENESS_DAYS) &&
                    appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)

            val isFlexible = appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)

            if (isImmediate || isFlexible) {
                if (!isManualCheck && !isImmediate && wasRecentlyDismissed(availableVersion)) {
                    Log.d(TAG, "Update prompt for version $availableVersion was recently dismissed. Skipping prompt.")
                    return
                }

                _updateState.value = InAppUpdateState.UpdateAvailable(
                    appUpdateInfo = appUpdateInfo,
                    isImmediate = isImmediate,
                    availableVersionCode = availableVersion
                )
            } else {
                Log.d(TAG, "Neither Immediate nor Flexible update allowed for this client.")
            }
        } else if (availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
            val isImmediate = appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
            _updateState.value = InAppUpdateState.UpdateAvailable(
                appUpdateInfo = appUpdateInfo,
                isImmediate = isImmediate,
                availableVersionCode = availableVersion
            )
        } else {
            _updateState.value = InAppUpdateState.Idle
        }
    }

    fun startUpdate(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        forcedUpdateType: Int? = null
    ): Boolean {
        val updateInfo = currentAppUpdateInfo ?: return false
        val currentState = _updateState.value
        val desiredType = forcedUpdateType ?: if (
            currentState is InAppUpdateState.UpdateAvailable && currentState.isImmediate
        ) {
            AppUpdateType.IMMEDIATE
        } else {
            AppUpdateType.FLEXIBLE
        }

        val resolvedType = when {
            updateInfo.isUpdateTypeAllowed(desiredType) -> desiredType
            desiredType == AppUpdateType.FLEXIBLE && updateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            desiredType == AppUpdateType.IMMEDIATE && updateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            else -> {
                Log.w(TAG, "No allowed in-app update type for version ${updateInfo.availableVersionCode()}.")
                return false
            }
        }

        return try {
            registerListener()
            lastStartedUpdateType = resolvedType
            lastStartedVersionCode = updateInfo.availableVersionCode()
            val options = AppUpdateOptions.newBuilder(resolvedType).build()
            val started = appUpdateManager.startUpdateFlowForResult(
                updateInfo,
                launcher,
                options
            )
            if (!started) {
                Log.w(TAG, "Play Core declined to start in-app update flow (returned false).")
                lastStartedUpdateType = null
                lastStartedVersionCode = -1
            }
            started
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start update flow: ${e.message}")
            lastStartedUpdateType = null
            lastStartedVersionCode = -1
            false
        }
    }

    /**
     * Handles the ActivityResult returned by Google Play's in-app update sheet so Flexible
     * updates transition immediately into progress UI on confirmation and avoid stale prompts.
     */
    fun onUpdateFlowResult(resultCode: Int) {
        val startedType = lastStartedUpdateType
        val startedVersion = lastStartedVersionCode
        lastStartedUpdateType = null
        lastStartedVersionCode = -1

        when (resultCode) {
            Activity.RESULT_OK -> {
                if (startedType == AppUpdateType.FLEXIBLE) {
                    if (_updateState.value is InAppUpdateState.UpdateAvailable) {
                        _updateState.value = InAppUpdateState.Downloading(0L, 0L)
                    }
                }
            }
            Activity.RESULT_CANCELED -> {
                if (startedType == AppUpdateType.FLEXIBLE && startedVersion > 0) {
                    dismissPrompt(startedVersion)
                } else {
                    _updateState.value = InAppUpdateState.Idle
                }
            }
            PlayUpdateActivityResult.RESULT_IN_APP_UPDATE_FAILED -> {
                Log.w(TAG, "In-app update flow reported RESULT_IN_APP_UPDATE_FAILED.")
                _updateState.value = InAppUpdateState.Idle
            }
            else -> {
                Log.w(TAG, "In-app update flow returned unexpected code: $resultCode")
            }
        }
    }

    fun completeUpdate() {
        try {
            appUpdateManager.completeUpdate()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to complete update: ${e.message}")
        }
    }

    fun dismissPrompt(versionCode: Int) {
        prefs.edit()
            .putLong("dismissed_at_$versionCode", timeProvider())
            .apply()
        _updateState.value = InAppUpdateState.Idle
    }

    private fun wasRecentlyDismissed(versionCode: Int): Boolean {
        val lastDismissed = prefs.getLong("dismissed_at_$versionCode", 0L)
        if (lastDismissed <= 0L) return false
        return (timeProvider() - lastDismissed) < DISMISS_COOLDOWN_MS
    }

    fun onResume(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>
    ) {
        registerListener()
        try {
            val shouldRecheckAvailability =
                lastCheckTimeMs == 0L || (timeProvider() - lastCheckTimeMs) >= RESUME_CHECK_INTERVAL_MS

            appUpdateManager.appUpdateInfo.addOnSuccessListener { appUpdateInfo ->
                currentAppUpdateInfo = appUpdateInfo
                val installStatus = appUpdateInfo.installStatus()
                val availability = appUpdateInfo.updateAvailability()

                when {
                    installStatus == InstallStatus.DOWNLOADED -> {
                        _updateState.value = InAppUpdateState.Downloaded
                    }
                    availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                        // Explicitly resume as IMMEDIATE so process restart/Idle state cannot downgrade to FLEXIBLE.
                        if (appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                            startUpdate(activity, launcher, forcedUpdateType = AppUpdateType.IMMEDIATE)
                        }
                    }
                    installStatus == InstallStatus.PENDING || installStatus == InstallStatus.DOWNLOADING -> {
                        if (_updateState.value !is InAppUpdateState.Downloading) {
                            _updateState.value = InAppUpdateState.Downloading(0L, 0L)
                        }
                    }
                    shouldRecheckAvailability -> {
                        lastCheckTimeMs = timeProvider()
                        handleAppUpdateInfo(appUpdateInfo, isManualCheck = false)
                    }
                }
            }.addOnFailureListener { exception ->
                Log.w(TAG, "Error checking update onResume: ${exception.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error checking update onResume: ${e.message}")
        }
    }

    fun cleanup() {
        unregisterListener()
    }

    companion object {
        private const val TAG = "InAppUpdateManager"
        private const val PREFS_NAME = "musicplay_in_app_update"
        private const val DISMISS_COOLDOWN_MS = 24L * 60L * 60L * 1000L
        private const val RESUME_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
        private const val IMMEDIATE_PRIORITY_THRESHOLD = 4
        private const val IMMEDIATE_STALENESS_DAYS = 14

        @Volatile
        private var instance: InAppUpdateManager? = null

        fun getInstance(context: Context): InAppUpdateManager {
            return instance ?: synchronized(this) {
                instance ?: InAppUpdateManager(context.applicationContext).also { instance = it }
            }
        }
    }
}

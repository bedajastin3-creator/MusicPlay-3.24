package com.example

import android.app.Activity
import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.example.update.InAppUpdateManager
import com.example.update.InAppUpdateState
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import com.google.android.play.core.install.model.ActivityResult as PlayUpdateActivityResult
import com.google.android.play.core.install.model.AppUpdateType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InAppUpdateManagerTest {

    private class NoOpLauncher : ActivityResultLauncher<IntentSenderRequest>() {
        override fun launch(input: IntentSenderRequest, options: ActivityOptionsCompat?) = Unit
        override fun unregister() = Unit
        override val contract = androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult()
    }

    @Test
    fun `flexible update transitions through available, downloading, downloaded, and respects listener re-registration`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_update_prefs_flex", Context.MODE_PRIVATE).apply {
            edit().clear().commit()
        }
        val fakePlayManager = FakeAppUpdateManager(context)
        fakePlayManager.setUpdateAvailable(353, AppUpdateType.FLEXIBLE)

        var now = 1_000_000L
        val manager = InAppUpdateManager(
            context = context,
            appUpdateManager = fakePlayManager,
            timeProvider = { now },
            prefs = prefs
        )

        // 1. Check finds available update
        manager.checkForAppUpdate(isManualCheck = false)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val available = manager.updateState.value as InAppUpdateState.UpdateAvailable
        assertFalse(available.isImmediate)
        assertEquals(353, available.availableVersionCode)

        // 2. Simulate rotation: unregister & re-register listener so callbacks remain alive
        manager.unregisterListener()
        manager.registerListener()

        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        val launcher = NoOpLauncher()

        // 3. Start flexible update & simulate user confirming in Play sheet
        assertTrue(manager.startUpdate(activity, launcher))
        manager.onUpdateFlowResult(Activity.RESULT_OK)
        assertTrue(manager.updateState.value is InAppUpdateState.Downloading)

        // 4. Progress and download completion events fire on the re-registered listener
        fakePlayManager.userAcceptsUpdate()
        fakePlayManager.downloadStarts()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(manager.updateState.value is InAppUpdateState.Downloading)

        fakePlayManager.downloadCompletes()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(manager.updateState.value is InAppUpdateState.Downloaded)

        // 5. Completing update invokes Play Core install restart
        manager.completeUpdate()
        assertTrue(fakePlayManager.isInstallSplashScreenVisible)
    }

    @Test
    fun `high priority update uses immediate mode and resumes explicitly as immediate after idle`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_update_prefs_imm", Context.MODE_PRIVATE).apply {
            edit().clear().commit()
        }
        val fakePlayManager = FakeAppUpdateManager(context)
        fakePlayManager.setUpdateAvailable(360, AppUpdateType.IMMEDIATE)
        fakePlayManager.setUpdatePriority(5)

        val manager = InAppUpdateManager(
            context = context,
            appUpdateManager = fakePlayManager,
            prefs = prefs
        )

        manager.checkForAppUpdate(isManualCheck = false)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val available = manager.updateState.value as InAppUpdateState.UpdateAvailable
        assertTrue(available.isImmediate)
        assertEquals(360, available.availableVersionCode)

        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        val launcher = NoOpLauncher()

        // Simulate failed update result resets cleanly to Idle
        assertTrue(manager.startUpdate(activity, launcher))
        manager.onUpdateFlowResult(PlayUpdateActivityResult.RESULT_IN_APP_UPDATE_FAILED)
        assertTrue(manager.updateState.value is InAppUpdateState.Idle)

        // Simulate resume while immediate update is already in progress
        manager.onResume(activity, launcher)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(fakePlayManager.isImmediateFlowVisible)
    }

    @Test
    fun `dismissing flexible update suppresses re-prompt for 24 hours`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_update_prefs_dismiss", Context.MODE_PRIVATE).apply {
            edit().clear().commit()
        }
        val fakePlayManager = FakeAppUpdateManager(context)
        fakePlayManager.setUpdateAvailable(355, AppUpdateType.FLEXIBLE)

        var now = 10_000_000L
        val manager = InAppUpdateManager(
            context = context,
            appUpdateManager = fakePlayManager,
            timeProvider = { now },
            prefs = prefs
        )

        manager.checkForAppUpdate(isManualCheck = false)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(manager.updateState.value is InAppUpdateState.UpdateAvailable)

        manager.dismissPrompt(355)
        assertTrue(manager.updateState.value is InAppUpdateState.Idle)

        // Within 24h -> skipped on auto check
        now += 12L * 60L * 60L * 1000L
        manager.checkForAppUpdate(isManualCheck = false)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(manager.updateState.value is InAppUpdateState.Idle)

        // After 24h -> prompted again
        now += 13L * 60L * 60L * 1000L
        manager.checkForAppUpdate(isManualCheck = false)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(manager.updateState.value is InAppUpdateState.UpdateAvailable)
    }
}

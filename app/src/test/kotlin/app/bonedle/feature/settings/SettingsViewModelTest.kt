package app.bonedle.feature.settings

import android.app.Activity
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.bonedle.ads.ConsentManager
import app.bonedle.billing.BillingRepository
import app.bonedle.billing.PlayBilling
import app.bonedle.billing.PlayPurchase
import app.bonedle.billing.PlusOffer
import app.bonedle.billing.PurchaseEvent
import app.bonedle.billing.RestoreResult
import app.bonedle.data.settings.EntitlementRepository
import app.bonedle.data.settings.SettingsRepository
import app.bonedle.notifications.ReminderController
import app.bonedle.notifications.ReminderScheduler
import app.bonedle.testing.RecordingAnalytics
import app.bonedle.testing.TestClock
import app.bonedle.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class SettingsViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class OfflinePlayBilling : PlayBilling {
        override val events = MutableSharedFlow<PurchaseEvent>()

        override suspend fun connect() = false

        override suspend fun plusOffer(): PlusOffer? = null

        override suspend fun purchases(): List<PlayPurchase>? = null

        override suspend fun acknowledge(token: String) = false

        override fun launch(activity: Activity, offer: PlusOffer) = false
    }

    @Test
    fun togglesSettingsUpdatesReminderAndHandlesRestore() = runTest(dispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(dispatcher + SupervisorJob())) {
            tmp.newFile("settings_vm.preferences_pb")
        }
        val repo = SettingsRepository(store)
        val reminders = ReminderController(repo, ReminderScheduler(context, TestClock()))
        val billing = BillingRepository(OfflinePlayBilling(), EntitlementRepository(store), RecordingAnalytics(), backgroundScope)
        val vm = SettingsViewModel(repo, reminders, billing, ConsentManager(context))
        val sJob = backgroundScope.launch { vm.settings.collect {} }
        val eJob = backgroundScope.launch { vm.extras.collect {} }

        vm.setTheme(ThemeMode.DARK)
        vm.setSound(false)
        vm.setHaptics(false)
        vm.setHideTimer(true)
        vm.setStrict(true)
        vm.enableReminder()
        vm.setReminderTime(20 * 60 + 15)
        advanceUntilIdle()

        val updated = vm.settings.first { it.theme == ThemeMode.DARK && it.reminderEnabled }
        assertFalse(updated.sound)
        assertFalse(updated.haptics)
        assertTrue(updated.hideTimer)
        assertTrue(updated.strictMode)
        assertEquals(20 * 60 + 15, updated.reminderMinutes)

        vm.disableReminder()
        vm.restorePurchases()
        advanceUntilIdle()

        assertFalse(vm.settings.first { !it.reminderEnabled }.reminderEnabled)
        val extras = vm.extras.first { it.restoreResult != null }
        assertEquals(RestoreResult.UNAVAILABLE, extras.restoreResult)
        sJob.cancel()
        eJob.cancel()
    }
}

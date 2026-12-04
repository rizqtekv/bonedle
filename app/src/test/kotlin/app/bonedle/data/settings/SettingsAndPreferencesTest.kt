package app.bonedle.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class SettingsAndPreferencesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private val ioScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @After
    fun tearDown() = ioScope.cancel()

    @Test
    fun settingsRepositoryPersistsUpdatesAndClampsReminderMinutes() = runTest(dispatcher) {
        val store = PreferenceDataStoreFactory.create(scope = ioScope) {
            File(tmp.newFolder(), "settings_repo.preferences_pb")
        }
        val repo = SettingsRepository(store)
        val initial = repo.settings.first()
        assertFalse(initial.onboarded)
        assertEquals(Settings.DEFAULT_REMINDER_MINUTES, initial.reminderMinutes)

        repo.setOnboarded()
        repo.setReminder(enabled = true, minutes = 9_999)
        val updated = repo.settings.first()
        assertTrue(updated.onboarded)
        assertTrue(updated.reminderEnabled)
        assertEquals(24 * 60 - 1, updated.reminderMinutes)
    }

    @Test
    fun growthPreferencesTracksPendingLinksAndReferredBoardOnce() = runTest(dispatcher) {
        val store = PreferenceDataStoreFactory.create(scope = ioScope) {
            File(tmp.newFolder(), "growth_repo.preferences_pb")
        }
        val growth = GrowthPreferences(store)
        assertNull(growth.pendingLink.first())
        growth.setPendingLink("d/1/easy")
        growth.clearPendingLink("d/2/easy")
        assertEquals("d/1/easy", growth.pendingLink.first())
        growth.clearPendingLink("d/1/easy")
        assertNull(growth.pendingLink.first())

        growth.setReferredBoard("d/7/medium")
        assertFalse(growth.consumeReferredBoard("d/8/medium"))
        assertTrue(growth.consumeReferredBoard("d/7/medium"))
        assertFalse(growth.consumeReferredBoard("d/7/medium"))
    }
}

package app.bonedle.feature.plus

import android.app.Activity
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.bonedle.billing.BillingRepository
import app.bonedle.billing.PlayBilling
import app.bonedle.billing.PlayPurchase
import app.bonedle.billing.PlusOffer
import app.bonedle.billing.PurchaseEvent
import app.bonedle.billing.RestoreResult
import app.bonedle.data.settings.EntitlementRepository
import app.bonedle.testing.RecordingAnalytics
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PlusViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private class StubBilling : PlayBilling {
        override val events = MutableSharedFlow<PurchaseEvent>(extraBufferCapacity = 4)
        var launched = 0
        var purchasesResult: List<PlayPurchase>? = emptyList()

        override suspend fun connect() = true

        override suspend fun plusOffer() = PlusOffer("$3.99", 3_990_000L, "USD", null)

        override suspend fun purchases() = purchasesResult

        override suspend fun acknowledge(token: String) = true

        override fun launch(activity: Activity, offer: PlusOffer): Boolean {
            launched++
            return true
        }
    }

    @Test
    fun loadsOfferLaunchesPurchaseAndUpdatesRestoreResult() = runTest(dispatcher) {
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(dispatcher + SupervisorJob())) {
            tmp.newFile("plus_vm.preferences_pb")
        }
        val play = StubBilling()
        val billing = BillingRepository(play, EntitlementRepository(store), RecordingAnalytics(), backgroundScope)
        val vm = PlusViewModel(billing)
        val job = backgroundScope.launch { vm.state.collect {} }

        val loaded = vm.state.first { it.plus.offer != null }
        assertEquals("$3.99", loaded.plus.offer?.formattedPrice)

        vm.buy(Robolectric.buildActivity(Activity::class.java).get())
        assertEquals(1, play.launched)

        vm.restore()
        advanceUntilIdle()
        val restored = vm.state.first { it.restoreResult != null }
        assertFalse(restored.restoring)
        assertEquals(RestoreResult.NOTHING_TO_RESTORE, restored.restoreResult)
        job.cancel()
    }
}

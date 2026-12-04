package app.bonedle.feature.archive

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.bonedle.data.db.BonedleDatabase
import app.bonedle.data.db.GameResultEntity
import app.bonedle.data.game.BoardStatus
import app.bonedle.data.game.GameId
import app.bonedle.data.game.ProgressRepository
import app.bonedle.data.settings.EntitlementRepository
import app.bonedle.engine.daily.DailySchedule
import app.bonedle.engine.model.Difficulty
import app.bonedle.testing.TestClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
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
class ArchiveViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: BonedleDatabase
    private lateinit var entitlements: EntitlementRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BonedleDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCoroutineContext(dispatcher)
            .build()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(dispatcher + SupervisorJob())) {
            tmp.newFile("archive.preferences_pb")
        }
        entitlements = EntitlementRepository(store)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun ordersPastDailiesNewestFirstAndEnforcesPlusLockBeyondFreeDays() = runTest(dispatcher) {
        val todayNum = 40
        val clock = TestClock(today = DailySchedule.dateOf(todayNum))
        db.games().insertResult(
            GameResultEntity(
                gameKey = GameId.Daily(39, Difficulty.EASY).key,
                mode = "daily",
                difficulty = "easy",
                dailyNumber = 39,
                seed = 0L,
                timeMs = 42_000L,
                hintsUsed = 0,
                undoCount = 0,
                source = "archive",
                completedAt = 1L,
                localDate = DailySchedule.dateOf(39).toIsoString(),
            ),
        )
        val vm = ArchiveViewModel(ProgressRepository(db.games(), clock), entitlements, clock)
        val job = backgroundScope.launch { vm.state.collect {} }

        val freeState = vm.state.first { !it.loading }
        assertEquals(39, freeState.entries.size)
        assertEquals(39, freeState.entries.first().number)
        assertEquals(1, freeState.entries.last().number)
        assertEquals(BoardStatus.Solved(42_000L, 0), freeState.entries.first().boards.first().second)
        // #10 is 30 days back -> unlocked; #9 is 31 days back -> locked without Plus.
        assertFalse(freeState.entries.first { it.number == 10 }.locked)
        assertTrue(freeState.entries.first { it.number == 9 }.locked)

        entitlements.setPlus(true)
        advanceUntilIdle()
        val plusState = vm.state.first { s -> s.entries.all { !it.locked } }
        assertFalse(plusState.entries.first { it.number == 1 }.locked)
        job.cancel()
    }
}

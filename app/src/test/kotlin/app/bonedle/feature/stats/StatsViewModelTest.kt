package app.bonedle.feature.stats

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.bonedle.data.db.BonedleDatabase
import app.bonedle.data.db.GameResultEntity
import app.bonedle.data.game.GameId
import app.bonedle.data.game.ProgressRepository
import app.bonedle.engine.daily.DailySchedule
import app.bonedle.engine.model.Difficulty
import app.bonedle.testing.TestClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class StatsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: BonedleDatabase

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BonedleDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCoroutineContext(dispatcher)
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun emitsUpdatedStatsWhenResultsAreRecorded() = runTest(dispatcher) {
        val clock = TestClock(today = DailySchedule.dateOf(3))
        db.games().insertResult(
            GameResultEntity(
                gameKey = GameId.Daily(3, Difficulty.MEDIUM).key,
                mode = "daily",
                difficulty = "medium",
                dailyNumber = 3,
                seed = 0L,
                timeMs = 95_000L,
                hintsUsed = 0,
                undoCount = 0,
                source = "home",
                completedAt = 1L,
                localDate = DailySchedule.dateOf(3).toIsoString(),
            ),
        )
        val vm = StatsViewModel(ProgressRepository(db.games(), clock), clock)
        val job = backgroundScope.launch { vm.stats.collect {} }
        val stats = vm.stats.first { it != null }!!
        assertEquals(1, stats.gamesPlayed)
        assertEquals(100, stats.solveRatePercent)
        assertEquals(1, stats.currentStreak)
        assertEquals(95_000L, stats.averageMs[Difficulty.MEDIUM])
        job.cancel()
    }
}

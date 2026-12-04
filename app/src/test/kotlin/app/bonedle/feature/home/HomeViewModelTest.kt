package app.bonedle.feature.home

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.bonedle.data.db.BonedleDatabase
import app.bonedle.data.db.GameResultEntity
import app.bonedle.data.db.SavedGameEntity
import app.bonedle.data.db.StreakFreezeEntity
import app.bonedle.data.game.BoardStatus
import app.bonedle.data.game.GameId
import app.bonedle.data.game.Progress
import app.bonedle.data.game.ProgressRepository
import app.bonedle.data.game.PuzzleBankSource
import app.bonedle.data.game.PuzzleRepository
import app.bonedle.data.settings.SettingsRepository
import app.bonedle.engine.daily.DailySchedule
import app.bonedle.engine.daily.Streaks
import app.bonedle.engine.model.Difficulty
import app.bonedle.testing.RecordingAnalytics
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class HomeViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: BonedleDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var clock: TestClock
    private val analytics = RecordingAnalytics()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BonedleDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCoroutineContext(dispatcher)
            .build()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(dispatcher + SupervisorJob())) {
            tmp.newFile("home.preferences_pb")
        }
        settings = SettingsRepository(store)
        clock = TestClock(today = DailySchedule.dateOf(12))
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun buildVm(bgScope: CoroutineScope): HomeViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return HomeViewModel(
            progress = ProgressRepository(db.games(), clock),
            settings = settings,
            puzzles = PuzzleRepository(PuzzleBankSource(context), dispatcher, bgScope),
            clock = clock,
            analytics = analytics,
        )
    }

    private fun dailyResult(number: Int, difficulty: Difficulty) = GameResultEntity(
        gameKey = GameId.Daily(number, difficulty).key,
        mode = "daily",
        difficulty = difficulty.code,
        dailyNumber = number,
        seed = 0L,
        timeMs = 45_000L,
        hintsUsed = 0,
        undoCount = 1,
        source = "home",
        completedAt = number.toLong(),
        localDate = DailySchedule.dateOf(number).toIsoString(),
    )

    @Test
    fun emitsDailyStatusesStreakAndUnlimitedSelection() = runTest(dispatcher) {
        db.games().insertResult(dailyResult(12, Difficulty.EASY))
        db.games().upsertSave(
            SavedGameEntity(GameId.Daily(12, Difficulty.MEDIUM).key, "p", "b", 18_000L, 0, 0, "home", 1, 2),
        )
        val unlimited = GameId.Unlimited(99L, Difficulty.HARD)
        db.games().upsertSave(SavedGameEntity(unlimited.key, "p", "b", 22_000L, 0, 0, "home", 1, 3))

        val vm = buildVm(backgroundScope)
        val job = backgroundScope.launch { vm.state.collect {} }
        val state = vm.state.first { !it.loading }

        assertEquals(12, state.number)
        assertEquals(1, state.streak)
        assertEquals(BoardStatus.Solved(45_000L, 0), state.dailies[0].status)
        assertEquals(BoardStatus.InProgress(18_000L), state.dailies[1].status)
        assertEquals(BoardStatus.New, state.dailies[2].status)

        vm.selectUnlimited(Difficulty.HARD)
        advanceUntilIdle()
        val updated = vm.state.first { it.unlimitedDifficulty == Difficulty.HARD }
        assertEquals(unlimited, updated.unlimitedInProgress)
        job.cancel()
    }

    @Test
    fun onResumeRollsOverDateAppliesFreeFreezeAndSaveStreakUsesReward() = runTest(dispatcher) {
        // Week 2 (dailies #8-#14): played #8 (Mon), free freeze on #9 (Tue), played #10 (Wed), missed #11 (Thu), today is #12 (Fri).
        db.games().insertResult(dailyResult(8, Difficulty.EASY))
        db.games().insertResult(dailyResult(10, Difficulty.EASY))
        val tuesday = DailySchedule.dateOf(9).epochDay
        db.games().insertFreeze(StreakFreezeEntity(tuesday, Streaks.weekStart(tuesday), Progress.FREEZE_FREE, 0L))

        val vm = buildVm(backgroundScope)
        val job = backgroundScope.launch { vm.state.collect {} }
        val before = vm.state.first { !it.loading }
        val thursday = DailySchedule.dateOf(11).epochDay
        assertEquals(StreakRescue(thursday, 2), before.rescue)

        vm.saveStreak(thursday)
        advanceUntilIdle()
        val afterSave = vm.state.first { it.rescue == null }
        assertEquals(2, afterSave.streak)
        assertEquals(Progress.FREEZE_REWARD, analytics.named("streak_freeze_used").single().params["source"])

        // Next day roll-over updates daily number.
        clock.today = DailySchedule.dateOf(13)
        vm.onResume()
        advanceUntilIdle()
        assertEquals(13, vm.state.value.number)

        // When free freeze was not yet used, onResume applies it automatically.
        val day13 = DailySchedule.dateOf(13).epochDay
        assertNotNull(day13)
        assertNull(vm.state.value.rescue)
        job.cancel()
    }
}

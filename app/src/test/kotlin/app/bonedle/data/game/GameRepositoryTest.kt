package app.bonedle.data.game

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.bonedle.data.db.BonedleDatabase
import app.bonedle.data.db.SavedGameEntity
import app.bonedle.engine.daily.DailySchedule
import app.bonedle.engine.game.Game
import app.bonedle.engine.game.MoveResult
import app.bonedle.engine.model.Difficulty
import app.bonedle.testing.RecordingErrorReporter
import app.bonedle.testing.TestClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class GameRepositoryTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: BonedleDatabase
    private lateinit var clock: TestClock
    private lateinit var errorReporter: RecordingErrorReporter
    private lateinit var games: GameRepository
    private lateinit var progressRepo: ProgressRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BonedleDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCoroutineContext(dispatcher)
            .build()
        clock = TestClock(today = DailySchedule.dateOf(5))
        errorReporter = RecordingErrorReporter()
        games = GameRepository(db.games(), clock, dispatcher, errorReporter)
        progressRepo = ProgressRepository(db.games(), clock)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun saveLoadAndCompleteRoundTripsAndClearsInProgressSave() = runTest(dispatcher) {
        val id = GameId.Daily(5, Difficulty.EASY)
        val puzzle = DailySchedule.puzzle(5, Difficulty.EASY)
        val step = puzzle.solution.first()
        val started = Game.start(puzzle)
        val t = started.unplaced.first { started.tray[it] == step.domino }
        val moved = (started.place(t, step) as MoveResult.Accepted).game
        val save = SavedGame(id, moved, elapsedMs = 12_345L, hintsUsed = 1, undoCount = 2, source = GameSource.HOME, startedAt = 1_000L, extraHints = 1)
        games.save(save)

        val loaded = games.load(id)
        assertNotNull(loaded)
        assertEquals(moved.placements, loaded!!.game.placements)
        assertEquals(12_345L, loaded.elapsedMs)
        assertEquals(1, loaded.extraHints)

        val result = games.complete(save)
        assertEquals(id, result.id)
        assertNull(games.load(id))
        assertEquals(result, games.result(id))
    }

    @Test
    fun corruptAndOversizedSavesAreDroppedAndReported() = runTest(dispatcher) {
        val id = GameId.Daily(2, Difficulty.MEDIUM)
        db.games().upsertSave(
            SavedGameEntity(id.key, "not-valid-puzzle-codec", "not-valid-board", 1000, 0, 0, "home", 1, 2),
        )
        assertNull(games.load(id))
        assertNull(db.games().save(id.key))
        assertEquals(1, errorReporter.errors.size)

        db.games().upsertSave(
            SavedGameEntity(id.key, "", "board", 1000, 0, 0, "home", 1, 2),
        )
        assertNull(games.load(id))
        assertNull(db.games().save(id.key))
        assertTrue(errorReporter.breadcrumbs.any { it.message.contains("drop_invalid_save") })
    }

    @Test
    fun progressReconcileAppliesFreeFreezeAndRewardRescueChecksCurrentDay() = runTest(dispatcher) {
        val day1 = DailySchedule.dateOf(1)
        val day2 = DailySchedule.dateOf(2)
        val day3 = DailySchedule.dateOf(3)
        // Played day 1, missed day 2, now on day 3 -> free weekly freeze covers day 2.
        clock.today = day1
        val p1 = DailySchedule.puzzle(1, Difficulty.EASY)
        games.complete(SavedGame(GameId.Daily(1, Difficulty.EASY), Game.start(p1), 20_000L, 0, 0, GameSource.HOME, 0))

        clock.today = day3
        assertEquals(day2.epochDay, progressRepo.reconcileStreak())
        assertNull(progressRepo.reconcileStreak())
        assertEquals(1, progressRepo.progress.first().streak(day3.epochDay).current)
        // Free freeze already used this week -> saving day 2 again via reward fails.
        assertFalse(progressRepo.saveStreakWithReward(day2.epochDay))
    }
}

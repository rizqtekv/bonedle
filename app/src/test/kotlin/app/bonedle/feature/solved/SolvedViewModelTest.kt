package app.bonedle.feature.solved

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.bonedle.ads.AdHistory
import app.bonedle.data.db.BonedleDatabase
import app.bonedle.data.db.GameResultEntity
import app.bonedle.data.game.GameId
import app.bonedle.data.game.GameRepository
import app.bonedle.data.game.ProgressRepository
import app.bonedle.data.game.PuzzleBankSource
import app.bonedle.data.game.PuzzleRepository
import app.bonedle.data.links.LinkRepository
import app.bonedle.data.settings.GrowthPreferences
import app.bonedle.data.settings.SettingsRepository
import app.bonedle.domain.BoardLink
import app.bonedle.domain.Challenge
import app.bonedle.engine.daily.DailySchedule
import app.bonedle.engine.model.Difficulty
import app.bonedle.notifications.ReminderController
import app.bonedle.notifications.ReminderScheduler
import app.bonedle.testing.RecordingAnalytics
import app.bonedle.testing.TestClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class SolvedViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: BonedleDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var growth: GrowthPreferences
    private lateinit var links: LinkRepository
    private lateinit var clock: TestClock
    private val analytics = RecordingAnalytics()
    private val adHistory = AdHistory()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BonedleDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCoroutineContext(dispatcher)
            .build()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(dispatcher + SupervisorJob())) {
            tmp.newFile("solved.preferences_pb")
        }
        settings = SettingsRepository(store)
        growth = GrowthPreferences(store)
        clock = TestClock(today = DailySchedule.dateOf(5))
        links = LinkRepository(growth, db.games(), clock, analytics)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun buildVm(gameKey: String, fresh: Boolean, bgScope: CoroutineScope): SolvedViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return SolvedViewModel(
            savedState = SavedStateHandle(mapOf("gameKey" to gameKey, "fresh" to fresh)),
            games = GameRepository(db.games(), clock, dispatcher),
            progress = ProgressRepository(db.games(), clock),
            puzzles = PuzzleRepository(PuzzleBankSource(context), dispatcher, bgScope),
            links = links,
            settings = settings,
            growth = growth,
            reminders = ReminderController(settings, ReminderScheduler(context, clock)),
            analytics = analytics,
            adHistory = adHistory,
            clock = clock,
        )
    }

    private fun daily(n: Int, hints: Int = 0) = GameResultEntity(
        gameKey = GameId.Daily(n, Difficulty.EASY).key,
        mode = "daily",
        difficulty = Difficulty.EASY.code,
        dailyNumber = n,
        seed = 0L,
        timeMs = 55_000L,
        hintsUsed = hints,
        undoCount = 0,
        source = "home",
        completedAt = n.toLong(),
        localDate = DailySchedule.dateOf(n).toIsoString(),
    )

    @Test
    fun freshSolveOnThirdDailyOffersReminderAndAcceptanceEnablesIt() = runTest(dispatcher) {
        db.games().insertResult(daily(1))
        db.games().insertResult(daily(2))
        db.games().insertResult(daily(3))
        val id = GameId.Daily(3, Difficulty.EASY)
        links.accept(BoardLink(id, Challenge(70_000L, 0)), installed = true)

        val vm = buildVm(id.key, fresh = true, backgroundScope)
        advanceUntilIdle()

        val s = vm.state.value
        assertNotNull(s.result)
        assertNotNull(s.puzzle)
        assertNotNull(s.headToHead)
        assertTrue(s.offerReminder)
        assertFalse(s.askReview)

        vm.acceptReminder(granted = true)
        advanceUntilIdle()
        assertFalse(vm.state.value.offerReminder)
        assertTrue(settings.settings.first().reminderEnabled)
    }

    @Test
    fun freshSolveAfterReminderOfferedAsksForReviewAndLogsCooldown() = runTest(dispatcher) {
        growth.setReminderOffered()
        db.games().insertResult(daily(1))
        db.games().insertResult(daily(2))
        db.games().insertResult(daily(3))
        val id = GameId.Daily(3, Difficulty.EASY)

        val vm = buildVm(id.key, fresh = true, backgroundScope)
        advanceUntilIdle()

        assertFalse(vm.state.value.offerReminder)
        assertTrue(vm.state.value.askReview)

        vm.reviewRequested()
        advanceUntilIdle()
        assertFalse(vm.state.value.askReview)
        assertEquals(clock.nowMillis(), growth.reviewAskedAt())
        assertEquals(1, analytics.named("review_prompt_shown").size)
    }

    @Test
    fun revisitingOldOrInvalidResultNeverPrompts() = runTest(dispatcher) {
        db.games().insertResult(daily(1))
        db.games().insertResult(daily(2))
        db.games().insertResult(daily(3))
        val old = buildVm(GameId.Daily(3, Difficulty.EASY).key, fresh = false, backgroundScope)
        advanceUntilIdle()
        assertFalse(old.state.value.offerReminder)
        assertFalse(old.state.value.askReview)

        val invalid = buildVm("bad_key", fresh = true, backgroundScope)
        advanceUntilIdle()
        assertNull(invalid.state.value.id)
        assertNull(invalid.state.value.result)
    }
}

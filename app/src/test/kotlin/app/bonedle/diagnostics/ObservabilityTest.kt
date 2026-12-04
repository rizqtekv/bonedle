package app.bonedle.diagnostics

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.bonedle.data.db.BonedleDatabase
import app.bonedle.data.game.PuzzleBankSource
import app.bonedle.testing.RecordingErrorReporter
import app.bonedle.testing.TestClock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import timber.log.Timber

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ObservabilityTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var db: BonedleDatabase

    @Before
    fun setUp() {
        Timber.uprootAll()
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, BonedleDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCoroutineContext(dispatcher)
            .build()
    }

    @After
    fun tearDown() {
        Timber.uprootAll()
        db.close()
    }

    @Test
    fun appErrorReporterSanitizesAndBoundsRingBuffer() {
        val reporter = AppErrorReporter(context)
        reporter.setCustomKey("bad key!@#", "line1\nline2\r")
        repeat(40) { i ->
            reporter.logBreadcrumb("step-$i", mapOf("idx" to i.toString()))
        }
        reporter.recordException(IllegalStateException("boom"), "test\nctx", mapOf("k" to "v"))
        val events = reporter.recentEvents()
        assertEquals(32, events.size)
        val last = events.last()
        assertEquals("ERROR", last.level)
        assertEquals("test ctx", last.message)
        assertEquals("IllegalStateException", last.errorType)
    }

    @Test
    fun releaseTreeFiltersDebugLogsAndForwardsWarningsAndErrors() {
        val recording = RecordingErrorReporter()
        Timber.plant(CrashReportingTree(recording))
        Timber.d("ignored debug message")
        Timber.w("low memory warning")
        val boom = IllegalArgumentException("bad payload")
        Timber.e(boom, "decode failed")
        assertEquals(1, recording.errors.size)
        assertEquals(boom, recording.errors.single().throwable)
        assertTrue(recording.breadcrumbs.any { it.message.contains("WARN") && it.message.contains("low memory warning") })
        assertTrue(recording.breadcrumbs.none { it.message.contains("ignored debug message") })
    }

    @Test
    fun healthMonitorVerifiesDatabaseAndAssetBankAndTracksFailures() = runTest(dispatcher) {
        val recording = RecordingErrorReporter()
        val monitor = HealthMonitor(db.games(), PuzzleBankSource(context), TestClock(), recording)
        val snap = monitor.checkStartup()
        assertTrue(snap.allHealthy)
        assertEquals(0, snap.recordedErrors)
        assertEquals("true", recording.keys["db_healthy"])
        assertEquals("true", recording.keys["bank_healthy"])

        monitor.recordFailure("billing", IllegalStateException("unavailable"))
        assertEquals(1, monitor.snapshot.value?.recordedErrors)
        assertEquals(1, recording.errors.size)
    }
}

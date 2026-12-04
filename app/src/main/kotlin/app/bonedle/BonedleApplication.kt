package app.bonedle

import android.app.Application
import androidx.lifecycle.ProcessLifecycleOwner
import app.bonedle.ads.SessionTracker
import app.bonedle.analytics.FirebaseSetup
import app.bonedle.di.ApplicationScope
import app.bonedle.diagnostics.BonedleLogging
import app.bonedle.diagnostics.ErrorReporter
import app.bonedle.diagnostics.HealthMonitor
import app.bonedle.notifications.ReminderNotifier
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Hilt's dependency-graph root. */
@HiltAndroidApp
class BonedleApplication : Application() {
    @Inject lateinit var sessions: SessionTracker

    @Inject lateinit var errorReporter: ErrorReporter

    @Inject lateinit var healthMonitor: HealthMonitor

    @Inject
    @ApplicationScope
    lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        BonedleLogging.init(isDebug = BuildConfig.DEBUG, reporter = errorReporter)
        FirebaseSetup.ensureInitialized(this)
        ReminderNotifier.createChannel(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(sessions)
        appScope.launch { healthMonitor.checkStartup() }
    }
}

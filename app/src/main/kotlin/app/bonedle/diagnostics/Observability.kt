package app.bonedle.diagnostics

import android.content.Context
import android.util.Log
import app.bonedle.analytics.FirebaseSetup
import app.bonedle.data.Clock
import app.bonedle.data.db.GameDao
import app.bonedle.data.game.PuzzleBankSource
import app.bonedle.engine.model.Difficulty
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

/** A sanitized, in-memory diagnostic breadcrumb or non-fatal error event. */
data class DiagnosticEvent(val level: String, val message: String, val errorType: String? = null)

/** Structured non-fatal error and breadcrumb reporting abstraction. */
interface ErrorReporter {
    fun recordException(throwable: Throwable, context: String, tags: Map<String, String> = emptyMap())

    fun logBreadcrumb(message: String, attributes: Map<String, String> = emptyMap())

    fun setCustomKey(key: String, value: String)

    fun recentEvents(): List<DiagnosticEvent> = emptyList()
}

/** No-op reporter for previews and isolated unit tests. */
object NoOpErrorReporter : ErrorReporter {
    override fun recordException(throwable: Throwable, context: String, tags: Map<String, String>) = Unit

    override fun logBreadcrumb(message: String, attributes: Map<String, String>) = Unit

    override fun setCustomKey(key: String, value: String) = Unit
}

/**
 * Reports breadcrumbs and non-fatal exceptions to Firebase Crashlytics when Firebase keys are
 * configured, while maintaining a bounded in-memory ring buffer of sanitized diagnostics.
 */
@Singleton
class AppErrorReporter @Inject constructor(@ApplicationContext private val context: Context) : ErrorReporter {
    private val crashlytics: FirebaseCrashlytics? by lazy {
        if (!FirebaseSetup.ensureInitialized(context)) {
            null
        } else {
            runCatching {
                FirebaseCrashlytics.getInstance().apply { isCrashlyticsCollectionEnabled = true }
            }.getOrNull()
        }
    }

    private val lock = Any()
    private val ring = ArrayDeque<DiagnosticEvent>(MAX_EVENTS)

    override fun recordException(throwable: Throwable, context: String, tags: Map<String, String>) {
        val safeContext = sanitize(context)
        val type = throwable::class.java.simpleName.ifEmpty { "Throwable" }
        append(DiagnosticEvent(level = "ERROR", message = safeContext, errorType = type))
        crashlytics?.let { target ->
            runCatching {
                tags.forEach { (k, v) -> target.setCustomKey(sanitizeKey(k), sanitize(v)) }
                target.log("[$safeContext] $type")
                target.recordException(throwable)
            }
        }
    }

    override fun logBreadcrumb(message: String, attributes: Map<String, String>) {
        val formatted = if (attributes.isEmpty()) {
            sanitize(message)
        } else {
            val attrs = attributes.entries.joinToString(", ") { (k, v) -> "${sanitizeKey(k)}=${sanitize(v)}" }
            "${sanitize(message)} ($attrs)"
        }
        append(DiagnosticEvent(level = "INFO", message = formatted))
        crashlytics?.let { target -> runCatching { target.log(formatted) } }
    }

    override fun setCustomKey(key: String, value: String) {
        val safeKey = sanitizeKey(key)
        val safeValue = sanitize(value)
        crashlytics?.let { target -> runCatching { target.setCustomKey(safeKey, safeValue) } }
    }

    override fun recentEvents(): List<DiagnosticEvent> = synchronized(lock) { ring.toList() }

    private fun append(event: DiagnosticEvent) {
        synchronized(lock) {
            if (ring.size >= MAX_EVENTS) ring.removeFirst()
            ring.addLast(event)
        }
    }

    companion object {
        private const val MAX_EVENTS = 32
        private const val MAX_KEY_LEN = 64
        private const val MAX_VALUE_LEN = 256

        internal fun sanitizeKey(raw: String): String =
            raw.replace(Regex("[^A-Za-z0-9_.-]"), "_").take(MAX_KEY_LEN).ifEmpty { "key" }

        internal fun sanitize(raw: String): String =
            raw.replace('\n', ' ').replace('\r', ' ').take(MAX_VALUE_LEN)
    }
}

/** Configures Timber logging trees once per process. */
object BonedleLogging {
    /** Installs debug or release Timber trees idempotently. */
    fun init(isDebug: Boolean, reporter: ErrorReporter) {
        if (Timber.forest().any { it is CrashReportingTree || it is DebugDiagnosticTree }) return
        Timber.plant(if (isDebug) DebugDiagnosticTree(reporter) else CrashReportingTree(reporter))
    }
}

/** Debug Timber tree that prints to Logcat and forwards errors to [ErrorReporter]. */
internal class DebugDiagnosticTree(private val reporter: ErrorReporter) : Timber.DebugTree() {
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        super.log(priority, tag, message, t)
        if (priority >= Log.ERROR) {
            val err = t ?: LoggedErrorException(tag, message)
            reporter.recordException(err, tag ?: "Timber", mapOf("priority" to priority.toString()))
        }
    }
}

/** Release Timber tree: suppresses verbose/debug noise, forwards warnings and errors. */
internal class CrashReportingTree(private val reporter: ErrorReporter) : Timber.Tree() {
    override fun isLoggable(tag: String?, priority: Int): Boolean = priority >= Log.INFO

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (priority < Log.INFO) return
        val label = tag ?: "Bonedle"
        when {
            priority >= Log.ERROR -> reporter.recordException(t ?: LoggedErrorException(label, message), "$label: $message")
            priority == Log.WARN -> reporter.logBreadcrumb("WARN [$label]: $message")
            else -> reporter.logBreadcrumb("INFO [$label]: $message")
        }
    }
}

private class LoggedErrorException(tag: String?, message: String) : RuntimeException("${tag ?: "Bonedle"}: $message")

/** Snapshot of local subsystem health checked at startup or on demand. */
data class HealthSnapshot(
    val dbHealthy: Boolean,
    val bankHealthy: Boolean,
    val checkedAtMillis: Long,
    val recordedErrors: Int,
) {
    val allHealthy: Boolean get() = dbHealthy && bankHealthy
}

/** Runs lightweight startup and runtime health checks for storage and bundled puzzle assets. */
@Singleton
class HealthMonitor @Inject constructor(
    private val dao: GameDao,
    private val bank: PuzzleBankSource,
    private val clock: Clock,
    private val reporter: ErrorReporter,
) {
    private val errorCount = AtomicInteger(0)
    private val _snapshot = MutableStateFlow<HealthSnapshot?>(null)
    val snapshot: StateFlow<HealthSnapshot?> = _snapshot.asStateFlow()

    /** Verifies database accessibility and fallback puzzle bank integrity. */
    suspend fun checkStartup(): HealthSnapshot {
        val dbOk = runCatching { dao.allFreezes() }
            .onFailure { recordFailure("health.db", it) }
            .isSuccess
        val bankOk = runCatching { bank.puzzles(Difficulty.EASY).isNotEmpty() }
            .onFailure { recordFailure("health.bank", it) }
            .getOrDefault(false)
        val snap = HealthSnapshot(
            dbHealthy = dbOk,
            bankHealthy = bankOk,
            checkedAtMillis = clock.nowMillis(),
            recordedErrors = errorCount.get(),
        )
        _snapshot.value = snap
        reporter.setCustomKey("db_healthy", dbOk.toString())
        reporter.setCustomKey("bank_healthy", bankOk.toString())
        reporter.logBreadcrumb(
            "startup_health",
            mapOf("db" to dbOk.toString(), "bank" to bankOk.toString()),
        )
        Timber.i("Startup health check: db=%s bank=%s", dbOk, bankOk)
        return snap
    }

    /** Records a non-fatal subsystem failure and updates the health error counter. */
    fun recordFailure(area: String, throwable: Throwable, tags: Map<String, String> = emptyMap()) {
        val count = errorCount.incrementAndGet()
        _snapshot.value = _snapshot.value?.copy(recordedErrors = count)
        Timber.w(throwable, "Failure in %s", area)
        reporter.recordException(throwable, area, tags)
    }
}

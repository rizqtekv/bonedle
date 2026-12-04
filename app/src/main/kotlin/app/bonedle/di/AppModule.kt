package app.bonedle.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import app.bonedle.ads.Ads
import app.bonedle.ads.AdsController
import app.bonedle.analytics.Analytics
import app.bonedle.analytics.FirebaseAnalyticsTracker
import app.bonedle.billing.GooglePlayBilling
import app.bonedle.billing.PlayBilling
import app.bonedle.data.Clock
import app.bonedle.data.SystemClock
import app.bonedle.data.db.BonedleDatabase
import app.bonedle.data.db.GameDao
import app.bonedle.diagnostics.AppErrorReporter
import app.bonedle.diagnostics.ErrorReporter
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** CPU-bound work (puzzle generation, solving). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

/** Disk work. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** Scope that outlives screens (background generation, final saves). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): BonedleDatabase =
        Room.databaseBuilder(context, BonedleDatabase::class.java, BonedleDatabase.NAME).build()

    @Provides
    fun gameDao(db: BonedleDatabase): GameDao = db.games()

    @Provides
    @Singleton
    fun settingsStore(@ApplicationContext context: Context): DataStore<Preferences> = context.settingsStore

    @Provides
    @DefaultDispatcher
    fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(@DefaultDispatcher dispatcher: CoroutineDispatcher): CoroutineScope =
        CoroutineScope(SupervisorJob() + dispatcher)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds
    abstract fun clock(impl: SystemClock): Clock

    @Binds
    abstract fun analytics(impl: FirebaseAnalyticsTracker): Analytics

    @Binds
    abstract fun ads(impl: AdsController): Ads

    @Binds
    abstract fun playBilling(impl: GooglePlayBilling): PlayBilling

    @Binds
    abstract fun errorReporter(impl: AppErrorReporter): ErrorReporter
}

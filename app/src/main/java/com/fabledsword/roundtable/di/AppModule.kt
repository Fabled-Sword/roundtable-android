package com.fabledsword.roundtable.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.fabledsword.roundtable.resilience.CrashReporter
import com.fabledsword.roundtable.store.RoundtableDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

// Internal, not private: safe mode reads the server address and the plain-text
// cookie fallback from it without the dependency graph. One
// delegate, so one DataStore per file whichever side opens it first.
internal val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "roundtable")

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideJson(): Json =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            coerceInputValues = true
        }

    @Provides
    @Singleton
    @ApplicationScope
    fun provideAppScope(
        @ApplicationContext context: Context,
    ): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + backgroundFailures(context))

    /**
     * What happens to a coroutine on the application scope that throws: it is
     * logged and reported to the server's admin Logs, and the app carries on.
     * Without it, one failed background read kills the whole
     * process.
     */
    private fun backgroundFailures(context: Context) = CoroutineExceptionHandler { _, error ->
        Timber.e(error, "a background task failed; the app carries on")
        reports.launch { CrashReporter.reportBackground(context, error) }
    }

    // The reports' own scope, so reporting a failure cannot recurse into the
    // handler that is reporting it.
    private val reports = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Provides
    @Singleton
    fun provideDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = context.dataStore

    /**
     * The on-device message store.
     *
     * `fallbackToDestructiveMigration` because the cache half is disposable —
     * every sent message can be refetched. It is not free, though: it would also
     * drop anything still sitting in the outbox, so the schema is exported and
     * committed, and the day a version bump has unsent messages to preserve it
     * gets a real migration instead of this.
     */
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): RoundtableDatabase = Room
        .databaseBuilder(context, RoundtableDatabase::class.java, RoundtableDatabase.NAME)
        .addMigrations(
            RoundtableDatabase.MIGRATION_1_2,
            RoundtableDatabase.MIGRATION_2_3,
            RoundtableDatabase.MIGRATION_3_4,
        )
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()
}

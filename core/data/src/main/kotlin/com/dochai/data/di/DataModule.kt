package com.dochai.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import com.dochai.data.db.DochaiDatabase
import com.dochai.data.db.RoomConversationRepository
import com.dochai.data.device.PackageManagerAppLauncher
import com.dochai.data.device.PackageManagerAppsIndex
import com.dochai.data.device.SystemBatteryInfoProvider
import com.dochai.data.log.LocalErrorLog
import com.dochai.data.settings.DataStoreSettingsRepository
import com.dochai.domain.apps.AppLauncher
import com.dochai.domain.apps.InstalledAppsIndex
import com.dochai.domain.device.BatteryInfoProvider
import com.dochai.domain.history.ConversationRepository
import com.dochai.domain.settings.SettingsRepository
import com.dochai.domain.time.ClockProvider
import com.dochai.domain.time.SystemClockProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @IoDispatcher fun io(): CoroutineDispatcher = Dispatchers.IO
    @Provides @DefaultDispatcher fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides @Singleton fun clock(): ClockProvider = SystemClockProvider

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): DochaiDatabase =
        Room.databaseBuilder(context, DochaiDatabase::class.java, DochaiDatabase.NAME).build()

    @Provides @Singleton
    fun conversations(db: DochaiDatabase): ConversationRepository = RoomConversationRepository(db)

    @Provides @Singleton
    fun dataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { File(context.filesDir, "datastore/settings.preferences_pb") }

    @Provides @Singleton
    fun settings(store: DataStore<Preferences>): SettingsRepository = DataStoreSettingsRepository(store)

    @Provides @Singleton
    fun apps(@ApplicationContext context: Context, @IoDispatcher io: CoroutineDispatcher): InstalledAppsIndex =
        PackageManagerAppsIndex(context, io)

    @Provides @Singleton
    fun launcher(@ApplicationContext context: Context): AppLauncher = PackageManagerAppLauncher(context)

    @Provides @Singleton
    fun battery(@ApplicationContext context: Context): BatteryInfoProvider = SystemBatteryInfoProvider(context)

    @Provides @Singleton
    fun formats(@ApplicationContext context: Context): com.dochai.domain.device.DeviceFormats = com.dochai.data.device.AndroidDeviceFormats(context)

    @Provides @Singleton
    fun errorLog(@ApplicationContext context: Context, clock: ClockProvider, @IoDispatcher io: CoroutineDispatcher) =
        LocalErrorLog(context, clock, io)

    @Provides
    fun errorReporter(log: LocalErrorLog): com.dochai.domain.log.ErrorReporter = log

    @Provides
    fun diagnosticsLog(log: LocalErrorLog): com.dochai.domain.log.DiagnosticsLog = log

    @Provides @Singleton
    fun appInfo(@ApplicationContext context: Context): com.dochai.domain.device.AppInfoProvider =
        com.dochai.data.device.PackageAppInfoProvider(context)
}

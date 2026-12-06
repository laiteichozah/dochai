package com.dochai.ai.di

import com.dochai.domain.apps.AppLauncher
import com.dochai.domain.apps.InstalledAppsIndex
import com.dochai.domain.device.BatteryInfoProvider
import com.dochai.domain.engine.CommandEngine
import com.dochai.domain.engine.DefaultCommandEngine
import com.dochai.domain.registry.IntentRegistry
import com.dochai.domain.time.ClockProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Wires the deterministic engine to the Android adapters. English is the only locale data file in Phase 1. */
@Module
@InstallIn(SingletonComponent::class)
object EngineModule {
    @Provides @Singleton
    fun registry(): IntentRegistry = IntentRegistry.load("en")

    @Provides @Singleton
    fun engine(
        registry: IntentRegistry,
        clock: ClockProvider,
        apps: InstalledAppsIndex,
        launcher: AppLauncher,
        battery: BatteryInfoProvider,
    ): CommandEngine = DefaultCommandEngine(registry, clock, apps, launcher, battery)
}

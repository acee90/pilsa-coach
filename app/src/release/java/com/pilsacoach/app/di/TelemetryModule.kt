package com.pilsacoach.app.di

import com.pilsacoach.app.core.telemetry.DebugTelemetryReporter
import com.pilsacoach.app.core.telemetry.NoOpDebugTelemetryReporter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TelemetryModule {

    @Binds
    @Singleton
    abstract fun bindDebugTelemetryReporter(
        impl: NoOpDebugTelemetryReporter,
    ): DebugTelemetryReporter
}

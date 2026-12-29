package com.pilsacoach.app.core.telemetry

import com.pilsacoach.app.core.database.GradedSlotRecord
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoOpDebugTelemetryReporter @Inject constructor() : DebugTelemetryReporter {
    override fun reportCardAttempts(
        sessionId: Long,
        sessionType: String,
        fontId: String,
        cardIndex: Int,
        records: List<GradedSlotRecord>,
    ) = Unit
}

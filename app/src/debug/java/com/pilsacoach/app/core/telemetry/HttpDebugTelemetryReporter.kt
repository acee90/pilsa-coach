package com.pilsacoach.app.core.telemetry

import android.os.Build
import android.util.Log
import com.pilsacoach.app.BuildConfig
import com.pilsacoach.app.core.database.GradedSlotRecord
import com.pilsacoach.app.core.ink.StrokePointExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HttpDebugTelemetryReporter @Inject constructor() : DebugTelemetryReporter {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun reportCardAttempts(
        sessionId: Long,
        sessionType: String,
        fontId: String,
        cardIndex: Int,
        records: List<GradedSlotRecord>,
    ) {
        val endpoint = BuildConfig.DEBUG_TELEMETRY_URL
        if (endpoint.isBlank() || records.isEmpty()) return
        if (records.size > MAX_ATTEMPTS_PER_BATCH) {
            records.chunked(MAX_ATTEMPTS_PER_BATCH).forEach { chunk ->
                reportCardAttempts(sessionId, sessionType, fontId, cardIndex, chunk)
            }
            return
        }

        val attempts = runCatching {
            records.map { rec ->
                val polylines = StrokePointExtractor.extractNormalizedPolylines(rec.strokes, rec.slot.rect)
                TelemetryPayloadMapper.buildAttemptPayload(
                    sessionId = sessionId,
                    sessionType = sessionType,
                    fontId = fontId,
                    cardIndex = cardIndex,
                    record = rec,
                    normalizedPolylines = polylines,
                )
            }
        }.getOrElse { err ->
            Log.w(TAG, "Failed to map telemetry payload: ${err.message}")
            return
        }

        val batch = TelemetryPayloadMapper.buildBatchPayload(
            appVersion = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(128),
            androidSdk = Build.VERSION.SDK_INT,
            clientSentAt = System.currentTimeMillis(),
            attempts = attempts,
        )

        val bodyBytes = runCatching {
            TelemetryPayloadMapper.json.encodeToString(batch).toByteArray(Charsets.UTF_8)
        }.getOrElse { err ->
            Log.w(TAG, "Failed to encode telemetry JSON: ${err.message}")
            return
        }

        scope.launch {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setFixedLengthStreamingMode(bodyBytes.size)
                }
                conn.outputStream.use { it.write(bodyBytes) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    Log.w(TAG, "Debug telemetry upload returned HTTP $code")
                }
            } catch (err: Exception) {
                Log.w(TAG, "Debug telemetry upload failed: ${err.javaClass.simpleName}: ${err.message}")
            } finally {
                conn?.disconnect()
            }
        }
    }

    companion object {
        private const val TAG = "DebugTelemetry"
        private const val MAX_ATTEMPTS_PER_BATCH = 30
        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val READ_TIMEOUT_MS = 8_000
    }
}

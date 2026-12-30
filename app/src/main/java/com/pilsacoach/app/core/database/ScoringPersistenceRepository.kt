package com.pilsacoach.app.core.database

import androidx.ink.strokes.Stroke
import androidx.room.withTransaction
import com.pilsacoach.app.core.database.dao.CharacterAttemptDao
import com.pilsacoach.app.core.database.dao.DailyStreakDao
import com.pilsacoach.app.core.database.dao.HangulStatDao
import com.pilsacoach.app.core.database.dao.PracticeSessionDao
import com.pilsacoach.app.core.database.dao.RecentAttemptWithFontRow
import com.pilsacoach.app.core.database.dao.StructureAvgRow
import com.pilsacoach.app.core.database.entities.CharacterAttemptEntity
import com.pilsacoach.app.core.database.entities.DailyStreakEntity
import com.pilsacoach.app.core.database.entities.HangulStatEntity
import com.pilsacoach.app.core.database.entities.PracticeSessionEntity
import com.pilsacoach.app.core.ink.CellSlot
import com.pilsacoach.app.core.ink.StrokeCodec
import com.pilsacoach.app.core.scoring.CharacterScoreResult
import com.pilsacoach.app.core.scoring.EmaCalculator
import com.pilsacoach.app.core.scoring.InvalidInputFlag
import com.pilsacoach.app.core.telemetry.DebugTelemetryReporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class GradedSlotRecord(
    val slot: CellSlot,
    val strokes: List<Stroke>,
    val brushSizePx: Float,
    val result: CharacterScoreResult,
)

/**
 * 채점 결과(`CharacterAttemptEntity` + `strokesBlob`) 저장,
 * ③번 빈 칸/자력 쓰기 주 기준 `HangulStat` EMA 갱신, 약점 대시보드 조회 저장소.
 */
@Singleton
class ScoringPersistenceRepository @Inject constructor(
    private val database: PilsaDatabase,
    private val sessionDao: PracticeSessionDao,
    private val attemptDao: CharacterAttemptDao,
    private val statDao: HangulStatDao,
    private val streakDao: DailyStreakDao,
    private val telemetryReporter: DebugTelemetryReporter,
) {
    private var activeFreeSessionId: Long? = null
    private var activeFreeSessionFontId: String? = null

    fun observeAllStats(): Flow<List<HangulStatEntity>> = statDao.observeAll()

    fun observeStructureAverages(fontId: String?): Flow<List<StructureAvgRow>> =
        attemptDao.observeStructureAverages(fontId)

    fun observeRecentAttempts(fontId: String?, limit: Int = 30): Flow<List<RecentAttemptWithFontRow>> =
        attemptDao.observeRecentWithFont(fontId, limit)

    suspend fun recordGradedCard(
        fontId: String,
        cardIndex: Int,
        sessionType: String,
        records: List<GradedSlotRecord>,
    ): Long = withContext(Dispatchers.IO) {
        val validRecords = records.filter { it.result.invalidFlag != InvalidInputFlag.EMPTY_CELL }
        if (validRecords.isEmpty()) return@withContext -1L

        val now = System.currentTimeMillis()
        val savedSessionId = database.withTransaction {
            val sessionId = getOrCreateSessionLocked(fontId, sessionType, now)
            val entities = validRecords.map { rec ->
                val syllable = rec.result.syllable
                val blob = StrokeCodec.encodeStrokes(rec.strokes, rec.slot.rect)
                val sizeRatio = (rec.brushSizePx / rec.slot.rect.width.coerceAtLeast(1f))
                    .coerceIn(0.001f, 1f)
                CharacterAttemptEntity(
                    sessionId = sessionId,
                    cardIndex = cardIndex,
                    slotIndex = rec.slot.index,
                    targetChar = rec.slot.targetChar.toString(),
                    cellStage = rec.slot.cellStage.name,
                    isBaseline = false,
                    choIndex = syllable?.choIndex ?: -1,
                    jungIndex = syllable?.jungIndex ?: -1,
                    jongIndex = syllable?.jongIndex ?: 0,
                    structureType = syllable?.structureType?.name ?: "NON_HANGUL",
                    strokesBlob = blob,
                    brushSizeRatio = sizeRatio,
                    scoreTotal = rec.result.scoreTotal,
                    scoreAlignment = rec.result.scoreAlignment,
                    scoreSize = rec.result.scoreSize,
                    scoreSimilarity = rec.result.scoreSimilarity,
                    scoreZoneBalance = rec.result.scoreZoneBalance,
                    scoreTilt = rec.result.scoreTilt,
                    inkLengthRatio = rec.result.inkLengthRatio,
                    weakMetric = rec.result.weakMetric?.name,
                    tipCode = rec.result.tipCode.name,
                    createdAt = now,
                )
            }
            attemptDao.insertAll(entities)

            // ③번 빈 칸(BLANK), 단어/문장(WORD_CELL/SENTENCE_CELL)만 EMA 주 기준으로 반영
            var independentCount = 0
            for (rec in validRecords) {
                if (!EmaCalculator.shouldUpdateEma(rec.slot.cellStage)) continue
                independentCount++
                val syllable = rec.result.syllable ?: continue
                for (key in syllable.statKeys()) {
                    val existing = statDao.getByKey(key)
                    val prevCount = existing?.attemptCount ?: 0
                    val prevEma = existing?.emaScore ?: 0f
                    val nextEma = EmaCalculator.updateEma(prevEma, prevCount, rec.result.scoreTotal)
                    statDao.upsert(
                        HangulStatEntity(
                            key = key,
                            attemptCount = prevCount + 1,
                            emaScore = nextEma,
                            lastUpdatedAt = now,
                        ),
                    )
                }
            }

            if (independentCount > 0) {
                val epochDay = LocalDate.now().toEpochDay()
                val existingStreak = streakDao.getByDay(epochDay)
                streakDao.upsert(
                    DailyStreakEntity(
                        dateEpochDay = epochDay,
                        completedMinutes = existingStreak?.completedMinutes ?: 0,
                        actualElapsedMillis = existingStreak?.actualElapsedMillis ?: 0L,
                        completedChars = (existingStreak?.completedChars ?: 0) + independentCount,
                        goalMet = existingStreak?.goalMet ?: false,
                    ),
                )
            }

            val avg = attemptDao.getSessionAverageScore(sessionId)
            sessionDao.getById(sessionId)?.let { session ->
                sessionDao.update(session.copy(averageScore = avg))
            }

            sessionId
        }
        telemetryReporter.reportCardAttempts(
            sessionId = savedSessionId,
            sessionType = sessionType,
            fontId = fontId,
            cardIndex = cardIndex,
            records = validRecords,
        )
        savedSessionId
    }

    private suspend fun getOrCreateSessionLocked(
        fontId: String,
        sessionType: String,
        now: Long,
    ): Long {
        val currentId = activeFreeSessionId
        if (currentId != null && activeFreeSessionFontId == fontId) {
            if (sessionDao.getById(currentId) != null) {
                return currentId
            }
        }
        val newId = sessionDao.insert(
            PracticeSessionEntity(
                sessionType = sessionType,
                status = "IN_PROGRESS",
                targetMinutes = 10,
                currentCardIndex = 0,
                totalCards = 0,
                planJson = "[]",
                fontId = fontId,
                startedAt = now,
            ),
        )
        activeFreeSessionId = newId
        activeFreeSessionFontId = fontId
        return newId
    }
}

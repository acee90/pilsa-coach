package com.pilsacoach.app.core.database

import androidx.ink.strokes.Stroke
import androidx.room.withTransaction
import com.pilsacoach.app.core.curriculum.CharLayoutPlanner
import com.pilsacoach.app.core.curriculum.CorpusRepository
import com.pilsacoach.app.core.curriculum.ImprovementHighlight
import com.pilsacoach.app.core.curriculum.ReportPraiseBuilder
import com.pilsacoach.app.core.curriculum.SessionCard
import com.pilsacoach.app.core.curriculum.SessionPlanner
import com.pilsacoach.app.core.curriculum.SkillTier
import com.pilsacoach.app.core.curriculum.SkillTierEvaluator
import com.pilsacoach.app.core.curriculum.StreakCalculator
import com.pilsacoach.app.core.database.dao.CharacterAttemptDao
import com.pilsacoach.app.core.database.dao.CustomTextDao
import com.pilsacoach.app.core.database.dao.DailyStreakDao
import com.pilsacoach.app.core.database.dao.DayAttemptWithFontRow
import com.pilsacoach.app.core.database.dao.HangulStatDao
import com.pilsacoach.app.core.database.dao.PracticeSessionDao
import com.pilsacoach.app.core.database.entities.CharacterAttemptEntity
import com.pilsacoach.app.core.database.entities.DailyStreakEntity
import com.pilsacoach.app.core.database.entities.HangulStatEntity
import com.pilsacoach.app.core.database.entities.PracticeSessionEntity
import com.pilsacoach.app.core.hangul.HangulDecomposer
import com.pilsacoach.app.core.hangul.HangulStructureType
import com.pilsacoach.app.core.ink.CellRect
import com.pilsacoach.app.core.ink.CellSlot
import com.pilsacoach.app.core.ink.CellStage
import com.pilsacoach.app.core.ink.StrokeCodec
import com.pilsacoach.app.core.scoring.CharacterScoreResult
import com.pilsacoach.app.core.scoring.EmaCalculator
import com.pilsacoach.app.core.scoring.InvalidInputFlag
import com.pilsacoach.app.core.scoring.ScoringMetric
import com.pilsacoach.app.core.telemetry.DebugTelemetryReporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class LoadedSession(
    val entity: PracticeSessionEntity,
    val cards: List<SessionCard>,
)

data class StructureDeltaItem(
    val structure: HangulStructureType,
    val todayScore: Float,
    val deltaFromPrev: Float?,
)

data class BeforeAfterPair(
    val targetChar: String,
    val structureType: HangulStructureType?,
    val baselineScore: Float,
    val todayScore: Float,
    val baselineBlob: ByteArray,
    val todayBlob: ByteArray,
)

data class MetricAverageItem(
    val metric: ScoringMetric,
    val averageScore: Float,
)

data class ScoreDistribution(
    val perfectCount: Int = 0, // >= 90f
    val steadyCount: Int = 0,  // 80f..<90f
    val goodCount: Int = 0,    // 70f..<80f
    val polishCount: Int = 0,  // < 70f
) {
    val total: Int get() = perfectCount + steadyCount + goodCount + polishCount

    companion object {
        fun fromScores(scores: Iterable<Float>): ScoreDistribution {
            var perfect = 0
            var steady = 0
            var good = 0
            var polish = 0
            for (score in scores) {
                when {
                    score >= 90f -> perfect++
                    score >= 80f -> steady++
                    score >= 70f -> good++
                    else -> polish++
                }
            }
            return ScoreDistribution(
                perfectCount = perfect,
                steadyCount = steady,
                goodCount = good,
                polishCount = polish,
            )
        }
    }
}

data class SessionReportData(
    val sessionId: Long,
    val sessionType: String,
    val targetMinutes: Int,
    val averageScore: Float,
    val elapsedMillis: Long,
    val completedChars: Int,
    val streakDays: Int,
    val praiseMessages: List<String>,
    val structureDeltas: List<StructureDeltaItem>,
    val beforeAfterPairs: List<BeforeAfterPair>,
    val previousAverageScore: Float? = null,
    val metricAverages: List<MetricAverageItem> = emptyList(),
    val scoreDistribution: ScoreDistribution = ScoreDistribution(),
)

data class DailyPracticeSummary(
    val epochDay: Long,
    val date: LocalDate,
    val completedChars: Int,
    val completedMinutes: Int,
    val actualElapsedMillis: Long,
    val goalMet: Boolean,
    val averageScore: Float?,
    val sessionCount: Int,
    val attemptCount: Int,
) {
    val hasActivity: Boolean
        get() = completedChars > 0 || goalMet || actualElapsedMillis > 0L

    val hasDetail: Boolean
        get() = hasActivity || sessionCount > 0 || attemptCount > 0
}

data class RewriteTargetRecord(
    val original: DayAttemptWithFontRow,
    val bestRewrite: DayAttemptWithFontRow?,
    val rewriteCount: Int,
) {
    val bestScore: Float
        get() = maxOf(original.scoreTotal, bestRewrite?.scoreTotal ?: original.scoreTotal)
}

data class RewriteSaveOutcome(
    val sessionId: Long,
    val savedAttemptId: Long,
    val previousBestScore: Float,
    val newScore: Float,
    val isNewBest: Boolean,
)

@Singleton
class SessionRepository @Inject constructor(
    private val database: PilsaDatabase,
    private val sessionDao: PracticeSessionDao,
    private val attemptDao: CharacterAttemptDao,
    private val statDao: HangulStatDao,
    private val streakDao: DailyStreakDao,
    private val customTextDao: CustomTextDao,
    private val corpusRepository: CorpusRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val telemetryReporter: DebugTelemetryReporter,
) {
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val json = Json {
        ignoreUnknownKeys = true
        classDiscriminator = "type"
    }

    fun persistProgressAsync(sessionId: Long, cardIndex: Int, elapsedMillis: Long) {
        backgroundScope.launch {
            advanceCardIndex(sessionId, cardIndex, elapsedMillis)
        }
    }

    /** 화면이 사라져도 끝까지 실행해야 하는 채점·저장 작업을 돌린다. */
    fun launchPersist(block: suspend () -> Unit) {
        backgroundScope.launch { block() }
    }

    fun observeResumableDailySession(): Flow<PracticeSessionEntity?> =
        sessionDao.observeLatestResumable(todayStartMillis())

    fun observeCompletedDailyCount(): Flow<Int> = sessionDao.observeCompletedDailyCount()

    fun observeGoalMetDays(): Flow<List<Long>> = streakDao.observeAllGoalMetDays()

    fun observeDailyStreaksInRange(
        startEpochDay: Long,
        endEpochDay: Long,
    ): Flow<List<DailyStreakEntity>> = streakDao.observeRange(startEpochDay, endEpochDay)

    fun observeAllDailyStreaks(): Flow<List<DailyStreakEntity>> = streakDao.observeAll()

    fun observeDailySummary(epochDay: Long): Flow<DailyPracticeSummary> {
        val (startMillis, endMillis) = dayMillisBounds(epochDay)
        return combine(
            streakDao.observeByDay(epochDay),
            attemptDao.observeDayStats(startMillis, endMillis),
            sessionDao.observeSessionsInDayRange(startMillis, endMillis),
        ) { streak, stats, sessions ->
            DailyPracticeSummary(
                epochDay = epochDay,
                date = LocalDate.ofEpochDay(epochDay),
                completedChars = maxOf(streak?.completedChars ?: 0, stats.independentCount),
                completedMinutes = streak?.completedMinutes ?: 0,
                actualElapsedMillis = streak?.actualElapsedMillis ?: 0L,
                goalMet = streak?.goalMet ?: false,
                averageScore = stats.independentAvgScore ?: stats.totalAvgScore,
                sessionCount = sessions.size,
                attemptCount = stats.totalCount,
            )
        }
    }

    fun observeDaySessions(epochDay: Long): Flow<List<PracticeSessionEntity>> {
        val (startMillis, endMillis) = dayMillisBounds(epochDay)
        return sessionDao.observeSessionsInDayRange(startMillis, endMillis)
    }

    fun observeDayAttempts(epochDay: Long): Flow<List<DayAttemptWithFontRow>> {
        val (startMillis, endMillis) = dayMillisBounds(epochDay)
        return attemptDao.observeAttemptsInRange(startMillis, endMillis)
    }

    fun observeDayOriginalRewrites(epochDay: Long): Flow<List<DayAttemptWithFontRow>> {
        val (startMillis, endMillis) = dayMillisBounds(epochDay)
        return attemptDao.observeRewritesForDayOriginals(startMillis, endMillis)
    }

    suspend fun getRewriteTargets(attemptIds: List<Long>): List<RewriteTargetRecord> = withContext(Dispatchers.IO) {
        val distinctIds = attemptIds.distinct()
        if (distinctIds.isEmpty()) return@withContext emptyList()
        val originalsById = attemptDao.getAttemptsWithFontByIds(distinctIds).associateBy { it.id }
        val rewritesBySource = attemptDao.getRewritesBySourceIds(distinctIds)
            .filter { it.sourceAttemptId != null }
            .groupBy { it.sourceAttemptId!! }
        distinctIds.mapNotNull { id ->
            val original = originalsById[id] ?: return@mapNotNull null
            val rewrites = rewritesBySource[id].orEmpty()
            val bestRewrite = rewrites.maxWithOrNull(
                compareBy<DayAttemptWithFontRow> { it.scoreTotal }.thenBy { it.createdAt },
            )
            RewriteTargetRecord(
                original = original,
                bestRewrite = bestRewrite,
                rewriteCount = rewrites.size,
            )
        }
    }

    suspend fun saveRewriteAttempt(
        existingSessionId: Long?,
        sourceAttemptId: Long,
        fontId: String,
        targetChar: String,
        strokes: List<Stroke>,
        cellRect: CellRect,
        brushSizePx: Float,
        result: CharacterScoreResult,
        elapsedMillis: Long,
    ): RewriteSaveOutcome = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val safeElapsed = elapsedMillis.coerceAtLeast(0L)
        val brushRatio = (brushSizePx / cellRect.width.coerceAtLeast(1f)).coerceIn(0.001f, 1f)
        val encodedBlob = StrokeCodec.encodeStrokes(strokes, cellRect)

        val (sessionId, savedAttemptId, previousBestScore, isNewBest) = database.withTransaction {
            val original = attemptDao.getAttemptsWithFontByIds(listOf(sourceAttemptId)).firstOrNull()
            val existingRewrites = attemptDao.getRewritesBySourceIds(listOf(sourceAttemptId))
            val prevBest = if (original != null) {
                maxOf(original.scoreTotal, existingRewrites.maxOfOrNull { it.scoreTotal } ?: original.scoreTotal)
            } else {
                result.scoreTotal
            }

            val existingSession = existingSessionId?.let { sessionDao.getById(it) }
            val sid: Long
            val cardIdx: Int
            val deltaElapsed: Long
            if (existingSession == null) {
                cardIdx = 0
                deltaElapsed = safeElapsed
                sid = sessionDao.insert(
                    PracticeSessionEntity(
                        sessionType = "REWRITE",
                        status = "COMPLETED",
                        targetMinutes = 0,
                        currentCardIndex = 1,
                        totalCards = 1,
                        planJson = "[]",
                        fontId = fontId,
                        startedAt = now - safeElapsed,
                        completedAt = now,
                        elapsedMillis = safeElapsed,
                        averageScore = result.scoreTotal,
                    ),
                )
            } else {
                sid = existingSession.id
                cardIdx = existingSession.totalCards
                val finalElapsed = safeElapsed.coerceAtLeast(existingSession.elapsedMillis)
                deltaElapsed = (finalElapsed - existingSession.elapsedMillis).coerceAtLeast(0L)
                sessionDao.update(
                    existingSession.copy(
                        currentCardIndex = existingSession.currentCardIndex + 1,
                        totalCards = existingSession.totalCards + 1,
                        completedAt = now,
                        elapsedMillis = finalElapsed,
                    ),
                )
            }

            val syllable = result.syllable
            val newAttemptId = attemptDao.insert(
                CharacterAttemptEntity(
                    sessionId = sid,
                    cardIndex = cardIdx,
                    slotIndex = 0,
                    targetChar = targetChar,
                    cellStage = "BLANK",
                    isBaseline = false,
                    choIndex = syllable?.choIndex ?: -1,
                    jungIndex = syllable?.jungIndex ?: -1,
                    jongIndex = syllable?.jongIndex ?: 0,
                    structureType = syllable?.structureType?.name ?: "NON_HANGUL",
                    strokesBlob = encodedBlob,
                    brushSizeRatio = brushRatio,
                    scoreTotal = result.scoreTotal,
                    scoreAlignment = result.scoreAlignment,
                    scoreSize = result.scoreSize,
                    scoreSimilarity = result.scoreSimilarity,
                    scoreZoneBalance = result.scoreZoneBalance,
                    scoreTilt = result.scoreTilt,
                    inkLengthRatio = result.inkLengthRatio,
                    weakMetric = result.weakMetric?.name,
                    tipCode = result.tipCode.name,
                    createdAt = now,
                    sourceAttemptId = sourceAttemptId,
                ),
            )

            if (existingSession != null) {
                val updatedAvg = attemptDao.getSessionAverageScore(sid) ?: result.scoreTotal
                sessionDao.getById(sid)?.let { session ->
                    sessionDao.update(session.copy(averageScore = updatedAvg))
                }
            }

            if (syllable != null) {
                for (key in syllable.statKeys()) {
                    val existing = statDao.getByKey(key)
                    val prevCount = existing?.attemptCount ?: 0
                    val prevEma = existing?.emaScore ?: 0f
                    statDao.upsert(
                        HangulStatEntity(
                            key = key,
                            attemptCount = prevCount + 1,
                            emaScore = EmaCalculator.updateEma(prevEma, prevCount, result.scoreTotal),
                            lastUpdatedAt = now,
                        ),
                    )
                }
            }

            val epochDay = LocalDate.now().toEpochDay()
            val existingStreak = streakDao.getByDay(epochDay)
            streakDao.upsert(
                DailyStreakEntity(
                    dateEpochDay = epochDay,
                    completedMinutes = existingStreak?.completedMinutes ?: 0,
                    actualElapsedMillis = (existingStreak?.actualElapsedMillis ?: 0L) + deltaElapsed,
                    completedChars = (existingStreak?.completedChars ?: 0) + 1,
                    goalMet = existingStreak?.goalMet ?: false,
                ),
            )

            Quad(sid, newAttemptId, prevBest, original != null && result.scoreTotal > prevBest + 0.05f)
        }

        targetChar.firstOrNull()?.let { ch ->
            val slot = CellSlot(
                index = 0,
                row = 0,
                col = 0,
                targetChar = ch,
                cellStage = CellStage.BLANK,
                rect = cellRect,
                cardIndex = 0,
                guideAlpha = 0f,
            )
            telemetryReporter.reportCardAttempts(
                sessionId = sessionId,
                sessionType = "REWRITE",
                fontId = fontId,
                cardIndex = 0,
                records = listOf(
                    GradedSlotRecord(
                        slot = slot,
                        strokes = strokes,
                        brushSizePx = brushSizePx,
                        result = result,
                    ),
                ),
            )
        }

        RewriteSaveOutcome(
            sessionId = sessionId,
            savedAttemptId = savedAttemptId,
            previousBestScore = previousBestScore,
            newScore = result.scoreTotal,
            isNewBest = isNewBest,
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    fun dayMillisBounds(epochDay: Long): Pair<Long, Long> {
        val zone = ZoneId.systemDefault()
        val date = LocalDate.ofEpochDay(epochDay)
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return start to end
    }

    fun observeRecentIndependentScores(limit: Int = 50): Flow<List<Float>> =
        attemptDao.observeRecentIndependentScores(limit)

    fun decodePlan(planJson: String): List<SessionCard> =
        runCatching { json.decodeFromString<List<SessionCard>>(planJson) }.getOrDefault(emptyList())

    suspend fun getSession(sessionId: Long): LoadedSession? = withContext(Dispatchers.IO) {
        val entity = sessionDao.getById(sessionId) ?: return@withContext null
        LoadedSession(entity = entity, cards = decodePlan(entity.planJson))
    }

    suspend fun currentSkillTier(): SkillTier = withContext(Dispatchers.IO) {
        val completed = sessionDao.countCompletedDailySessions()
        val recent50 = attemptDao.getRecentIndependentScores(50)
        val recent30 = recent50.take(30)
        SkillTierEvaluator.evaluate(
            completedSessions = completed,
            recent30Avg = recent30.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            recent50Avg = recent50.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
        )
    }

    suspend fun saveOnboardingDiagnostic(
        fontId: String,
        targetMinutes: Int,
        records: List<GradedSlotRecord>,
        elapsedMillis: Long,
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val planCards: List<SessionCard> = records.map {
            SessionCard.SingleCharCard(
                targetChar = it.slot.targetChar.toString(),
                structureType = it.result.syllable?.structureType?.name ?: "NON_HANGUL",
            )
        }
        val sessionId = database.withTransaction {
            val sid = sessionDao.insert(
                PracticeSessionEntity(
                    sessionType = "DIAGNOSTIC",
                    status = "COMPLETED",
                    targetMinutes = targetMinutes,
                    currentCardIndex = records.size,
                    totalCards = records.size,
                    planJson = json.encodeToString(planCards),
                    fontId = fontId,
                    startedAt = now - elapsedMillis.coerceAtLeast(0L),
                    completedAt = now,
                    elapsedMillis = elapsedMillis.coerceAtLeast(0L),
                    averageScore = records.map { it.result.scoreTotal }.average().toFloat(),
                ),
            )

            val attempts = records.mapIndexed { idx, rec ->
                val syllable = rec.result.syllable
                CharacterAttemptEntity(
                    sessionId = sid,
                    cardIndex = idx,
                    slotIndex = rec.slot.index,
                    targetChar = rec.slot.targetChar.toString(),
                    cellStage = "DIAGNOSTIC",
                    isBaseline = true,
                    choIndex = syllable?.choIndex ?: -1,
                    jungIndex = syllable?.jungIndex ?: -1,
                    jongIndex = syllable?.jongIndex ?: 0,
                    structureType = syllable?.structureType?.name ?: "NON_HANGUL",
                    strokesBlob = StrokeCodec.encodeStrokes(rec.strokes, rec.slot.rect),
                    brushSizeRatio = (rec.brushSizePx / rec.slot.rect.width.coerceAtLeast(1f)).coerceIn(0.001f, 1f),
                    scoreTotal = rec.result.scoreTotal,
                    scoreAlignment = rec.result.scoreAlignment,
                    scoreSize = rec.result.scoreSize,
                    scoreSimilarity = rec.result.scoreSimilarity,
                    scoreZoneBalance = rec.result.scoreZoneBalance,
                    scoreTilt = rec.result.scoreTilt,
                    inkLengthRatio = rec.result.inkLengthRatio,
                    weakMetric = rec.result.weakMetric?.name,
                    tipCode = rec.result.tipCode.name,
                    createdAt = now + idx,
                )
            }
            attemptDao.insertAll(attempts)

            for (rec in records) {
                val syllable = rec.result.syllable ?: continue
                for (key in syllable.statKeys()) {
                    val existing = statDao.getByKey(key)
                    val prevCount = existing?.attemptCount ?: 0
                    val prevEma = existing?.emaScore ?: 0f
                    statDao.upsert(
                        HangulStatEntity(
                            key = key,
                            attemptCount = prevCount + 1,
                            emaScore = EmaCalculator.updateEma(prevEma, prevCount, rec.result.scoreTotal),
                            lastUpdatedAt = now,
                        ),
                    )
                }
            }

            if (records.isNotEmpty()) {
                val epochDay = LocalDate.now().toEpochDay()
                val existingStreak = streakDao.getByDay(epochDay)
                streakDao.upsert(
                    DailyStreakEntity(
                        dateEpochDay = epochDay,
                        completedMinutes = existingStreak?.completedMinutes ?: 0,
                        actualElapsedMillis = (existingStreak?.actualElapsedMillis ?: 0L) + elapsedMillis.coerceAtLeast(0L),
                        completedChars = (existingStreak?.completedChars ?: 0) + records.size,
                        goalMet = existingStreak?.goalMet ?: false,
                    ),
                )
            }
            sid
        }

        preferencesRepository.setDailyTargetMinutes(targetMinutes)
        preferencesRepository.setOnboardingCompleted(true)
        telemetryReporter.reportCardAttempts(
            sessionId = sessionId,
            sessionType = "DIAGNOSTIC",
            fontId = fontId,
            cardIndex = 0,
            records = records,
        )
        sessionId
    }

    suspend fun createDailyMixSession(fontId: String, targetMinutes: Int): Long = withContext(Dispatchers.IO) {
        val dayStart = todayStartMillis()
        sessionDao.abandonStaleInProgress(dayStart)
        sessionDao.abandonAllInProgressDaily()

        val corpus = corpusRepository.getCorpus()
        val stats = statDao.observeAll().first()
        val recentSessionIds = sessionDao.getRecentCompletedSessionIds(2)
        val recentChars = if (recentSessionIds.isNotEmpty()) {
            attemptDao.getDistinctCharsForSessions(recentSessionIds).toSet()
        } else {
            emptySet()
        }
        val tier = currentSkillTier()
        val cards = SessionPlanner.buildDailyMixPlan(
            targetMinutes = targetMinutes,
            tier = tier,
            corpus = corpus,
            stats = stats,
            recentChars = recentChars,
        ).withCharLayouts()
        sessionDao.insert(
            PracticeSessionEntity(
                sessionType = "DAILY_MIX",
                status = "IN_PROGRESS",
                targetMinutes = targetMinutes,
                currentCardIndex = 0,
                totalCards = cards.size,
                planJson = json.encodeToString(cards),
                fontId = fontId,
                startedAt = System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun List<SessionCard>.withCharLayouts(): List<SessionCard> {
        val chars = filterIsInstance<SessionCard.SingleCharCard>()
        if (chars.isEmpty()) return this
        val ownScores = attemptDao.getSessionScoresForChars(chars.map { it.targetChar })
            .distinctBy { it.targetChar }
            .associate { it.targetChar to it.avgScore }
        val structureScores = statDao.observeAll().first()
            .filter { it.attemptCount > 0 }
            .associate { it.key to it.emaScore }
        return CharLayoutPlanner.assign(this, CharLayoutPlanner.scoresFor(chars, ownScores, structureScores))
    }

    suspend fun createWeakFocusSession(fontId: String, structure: HangulStructureType): Long =
        withContext(Dispatchers.IO) {
            val corpus = corpusRepository.getCorpus()
            val recentSessionIds = sessionDao.getRecentCompletedSessionIds(2)
            val recentChars = if (recentSessionIds.isNotEmpty()) {
                attemptDao.getDistinctCharsForSessions(recentSessionIds).toSet()
            } else {
                emptySet()
            }
            val cards = SessionPlanner.buildWeakFocusPlan(
                structure = structure,
                corpus = corpus,
                recentChars = recentChars,
            ).withCharLayouts()
            sessionDao.insert(
                PracticeSessionEntity(
                    sessionType = "WEAK_FOCUS",
                    status = "IN_PROGRESS",
                    targetMinutes = 5,
                    currentCardIndex = 0,
                    totalCards = cards.size,
                    planJson = json.encodeToString(cards),
                    fontId = fontId,
                    startedAt = System.currentTimeMillis(),
                ),
            )
        }

    suspend fun createCustomTextSession(
        fontId: String,
        customTextId: Long?,
        title: String,
        content: String,
    ): Long = withContext(Dispatchers.IO) {
        val cards = SessionPlanner.buildCustomTextPlan(title, content)
        val now = System.currentTimeMillis()
        if (customTextId != null) {
            customTextDao.updateLastPracticed(customTextId, now)
        }
        sessionDao.insert(
            PracticeSessionEntity(
                sessionType = "FREE_PRACTICE",
                status = "IN_PROGRESS",
                targetMinutes = 5,
                currentCardIndex = 0,
                totalCards = cards.size,
                planJson = json.encodeToString(cards),
                fontId = fontId,
                customTextId = customTextId,
                startedAt = now,
            ),
        )
    }

    suspend fun saveCardAttemptsAndEma(
        sessionId: Long,
        cardIndex: Int,
        records: List<GradedSlotRecord>,
    ) = withContext(Dispatchers.IO) {
        val valid = records.filter { it.result.invalidFlag != InvalidInputFlag.EMPTY_CELL }
        if (valid.isEmpty()) return@withContext
        val now = System.currentTimeMillis()

        database.withTransaction {
            val entities = valid.map { rec ->
                val syllable = rec.result.syllable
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
                    strokesBlob = StrokeCodec.encodeStrokes(rec.strokes, rec.slot.rect),
                    brushSizeRatio = (rec.brushSizePx / rec.slot.rect.width.coerceAtLeast(1f)).coerceIn(0.001f, 1f),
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

            // 같은 글자를 한 카드에서 여러 번 써도 통계에는 평균 1회로 반영해 반복량이 약점 진단을 왜곡하지 않게 한다.
            val independentByChar = valid
                .filter { EmaCalculator.shouldUpdateEma(it.slot.cellStage) }
                .groupBy { it.slot.targetChar }
            for (repeats in independentByChar.values) {
                val syllable = repeats.first().result.syllable ?: continue
                val meanScore = repeats.map { it.result.scoreTotal }.average().toFloat()
                for (key in syllable.statKeys()) {
                    val existing = statDao.getByKey(key)
                    val prevCount = existing?.attemptCount ?: 0
                    val prevEma = existing?.emaScore ?: 0f
                    statDao.upsert(
                        HangulStatEntity(
                            key = key,
                            attemptCount = prevCount + 1,
                            emaScore = EmaCalculator.updateEma(prevEma, prevCount, meanScore),
                            lastUpdatedAt = now,
                        ),
                    )
                }
            }
        }
        val session = sessionDao.getById(sessionId)
        telemetryReporter.reportCardAttempts(
            sessionId = sessionId,
            sessionType = session?.sessionType ?: "UNKNOWN",
            fontId = session?.fontId ?: "unknown",
            cardIndex = cardIndex,
            records = valid,
        )
    }

    suspend fun advanceCardIndex(
        sessionId: Long,
        nextIndex: Int,
        elapsedMillis: Long,
    ) = withContext(Dispatchers.IO) {
        val session = sessionDao.getById(sessionId) ?: return@withContext
        sessionDao.update(
            session.copy(
                currentCardIndex = nextIndex.coerceIn(0, session.totalCards),
                elapsedMillis = elapsedMillis.coerceAtLeast(session.elapsedMillis),
            ),
        )
    }

    suspend fun completeSession(
        sessionId: Long,
        elapsedMillis: Long,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val session = sessionDao.getById(sessionId) ?: return@withTransaction
            val avgScore = attemptDao.getSessionAverageScore(sessionId)
            val finalElapsed = elapsedMillis.coerceAtLeast(session.elapsedMillis)
            sessionDao.update(
                session.copy(
                    status = "COMPLETED",
                    currentCardIndex = session.totalCards,
                    completedAt = now,
                    elapsedMillis = finalElapsed,
                    averageScore = avgScore,
                ),
            )

            val epochDay = LocalDate.now().toEpochDay()
            val charsCompleted = attemptDao.getBySession(sessionId)
                .count { EmaCalculator.shouldUpdateEma(it.cellStage) }
            val isDailyMix = session.sessionType == "DAILY_MIX"
            if (isDailyMix || charsCompleted > 0) {
                val existing = streakDao.getByDay(epochDay)
                streakDao.upsert(
                    DailyStreakEntity(
                        dateEpochDay = epochDay,
                        completedMinutes = (existing?.completedMinutes ?: 0) + if (isDailyMix) session.targetMinutes else 0,
                        actualElapsedMillis = (existing?.actualElapsedMillis ?: 0L) + finalElapsed,
                        completedChars = (existing?.completedChars ?: 0) + charsCompleted,
                        goalMet = (existing?.goalMet ?: false) || isDailyMix,
                    ),
                )
            }
        }
    }

    suspend fun loadSessionReport(sessionId: Long): SessionReportData? = withContext(Dispatchers.IO) {
        val session = sessionDao.getById(sessionId) ?: return@withContext null
        val allAttempts = attemptDao.getBySession(sessionId)
        val independentAttempts = allAttempts.filter { EmaCalculator.shouldUpdateEma(it.cellStage) }

        val averageScore = independentAttempts.takeIf { it.isNotEmpty() }
            ?.map { it.scoreTotal }?.average()?.toFloat()
            ?: session.averageScore
            ?: 0f

        val uniqueChars = independentAttempts.map { it.targetChar }.distinct()
        val prevAttempts = if (uniqueChars.isNotEmpty()) {
            attemptDao.getPreviousAttemptsForChars(sessionId, uniqueChars)
        } else {
            emptyList()
        }
        val latestPrevByChar = prevAttempts.groupBy { it.targetChar }.mapValues { (_, rows) ->
            meanMetrics(rows.filter { it.sessionId == rows.first().sessionId && it.cardIndex == rows.first().cardIndex })
        }

        // 1. 가장 크게 개선된 글자/지표 찾기
        var bestImprovement: ImprovementHighlight? = null
        val meanByChar = independentAttempts.groupBy { it.targetChar }.values.map(::meanMetrics)
        for (today in meanByChar) {
            val prev = latestPrevByChar[today.targetChar] ?: continue
            val metricDeltas = listOf(
                ScoringMetric.ALIGNMENT to (today.scoreAlignment - prev.scoreAlignment),
                ScoringMetric.SIZE to (today.scoreSize - prev.scoreSize),
                ScoringMetric.SHAPE to (today.scoreSimilarity - prev.scoreSimilarity),
                ScoringMetric.ZONE_BALANCE to (today.scoreZoneBalance - prev.scoreZoneBalance),
                ScoringMetric.TILT to (today.scoreTilt - prev.scoreTilt),
            )
            val bestMetric = metricDeltas.maxByOrNull { it.second } ?: continue
            if (bestImprovement == null || bestMetric.second > bestImprovement.delta) {
                bestImprovement = ImprovementHighlight(
                    targetChar = today.targetChar,
                    metric = bestMetric.first,
                    delta = bestMetric.second,
                )
            }
        }

        // 2. 6대 구조 변화 및 최초 80점 돌파 검출
        val groupedByStruct = independentAttempts.groupBy { it.structureType }
        val structureDeltas = ArrayList<StructureDeltaItem>()
        val newlyPassed80 = ArrayList<HangulStructureType>()
        for (struct in HangulStructureType.entries) {
            val todayRows = groupedByStruct[struct.name].orEmpty()
            if (todayRows.isEmpty()) continue
            val todayAvg = todayRows.map { it.scoreTotal }.average().toFloat()
            val prevMax = attemptDao.getMaxStructureScoreBeforeSession(struct.name, sessionId)
            if (todayAvg >= 80f && (prevMax == null || prevMax < 80f)) {
                newlyPassed80.add(struct)
            }
            val prevAvg = prevAttempts
                .filter { it.structureType == struct.name }
                .takeIf { it.isNotEmpty() }
                ?.map { it.scoreTotal }?.average()?.toFloat()
            structureDeltas.add(
                StructureDeltaItem(
                    structure = struct,
                    todayScore = todayAvg,
                    deltaFromPrev = prevAvg?.let { todayAvg - it },
                ),
            )
        }

        // 3. 문장 안정성 체크
        val sentenceAttempts = independentAttempts.filter { it.cellStage == "SENTENCE_CELL" }
        val sentenceConsistent = sentenceAttempts.isNotEmpty() &&
            sentenceAttempts.map { it.scoreAlignment }.average() >= 80.0 &&
            sentenceAttempts.map { it.scoreSize }.average() >= 80.0

        val praiseMessages = ReportPraiseBuilder.buildMessages(
            bestImprovement = bestImprovement,
            newlyPassed80Structures = newlyPassed80,
            sentenceLineConsistent = sentenceConsistent,
            targetMinutes = session.targetMinutes,
        )

        // 4. Day 1 baseline vs 오늘 비포/애프터 페어
        val baselinesByChar = attemptDao.getAllBaselines().associateBy { it.targetChar }
        val beforeAfterPairs = ArrayList<BeforeAfterPair>()
        val pairedChars = HashSet<String>()
        for (today in independentAttempts.sortedByDescending { it.scoreTotal }) {
            val base = baselinesByChar[today.targetChar] ?: continue
            if (base.sessionId == sessionId) continue
            if (!pairedChars.add(today.targetChar)) continue
            beforeAfterPairs.add(
                BeforeAfterPair(
                    targetChar = today.targetChar,
                    structureType = HangulDecomposer.decompose(today.targetChar.first())?.structureType,
                    baselineScore = base.scoreTotal,
                    todayScore = today.scoreTotal,
                    baselineBlob = base.strokesBlob,
                    todayBlob = today.strokesBlob,
                ),
            )
        }

        val goalMetDays = streakDao.getAllGoalMetDays()
        val streakDays = StreakCalculator.computeCurrentStreak(goalMetDays, LocalDate.now().toEpochDay())
        val previousAverageScore = sessionDao.getPreviousCompletedAverageScore(sessionId)
        val metricAverages = if (independentAttempts.isNotEmpty()) {
            listOf(
                MetricAverageItem(
                    metric = ScoringMetric.ALIGNMENT,
                    averageScore = independentAttempts.map { it.scoreAlignment }.average().toFloat(),
                ),
                MetricAverageItem(
                    metric = ScoringMetric.SIZE,
                    averageScore = independentAttempts.map { it.scoreSize }.average().toFloat(),
                ),
                MetricAverageItem(
                    metric = ScoringMetric.SHAPE,
                    averageScore = independentAttempts.map { it.scoreSimilarity }.average().toFloat(),
                ),
                MetricAverageItem(
                    metric = ScoringMetric.ZONE_BALANCE,
                    averageScore = independentAttempts.map { it.scoreZoneBalance }.average().toFloat(),
                ),
                MetricAverageItem(
                    metric = ScoringMetric.TILT,
                    averageScore = independentAttempts.map { it.scoreTilt }.average().toFloat(),
                ),
            )
        } else {
            emptyList()
        }
        val scoreDistribution = ScoreDistribution.fromScores(independentAttempts.map { it.scoreTotal })

        SessionReportData(
            sessionId = sessionId,
            sessionType = session.sessionType,
            targetMinutes = session.targetMinutes,
            averageScore = averageScore,
            elapsedMillis = session.elapsedMillis,
            completedChars = independentAttempts.size,
            streakDays = streakDays,
            praiseMessages = praiseMessages,
            structureDeltas = structureDeltas,
            beforeAfterPairs = beforeAfterPairs,
            previousAverageScore = previousAverageScore,
            metricAverages = metricAverages,
            scoreDistribution = scoreDistribution,
        )
    }

    /** 같은 글자를 여러 번 쓴 기록의 지표 평균. 반복 중 우연히 잘 나온 한 번이 향상으로 보이지 않게 한다. */
    private fun meanMetrics(rows: List<CharacterAttemptEntity>): CharacterAttemptEntity = rows.first().copy(
        scoreAlignment = rows.map { it.scoreAlignment }.average().toFloat(),
        scoreSize = rows.map { it.scoreSize }.average().toFloat(),
        scoreSimilarity = rows.map { it.scoreSimilarity }.average().toFloat(),
        scoreZoneBalance = rows.map { it.scoreZoneBalance }.average().toFloat(),
        scoreTilt = rows.map { it.scoreTilt }.average().toFloat(),
    )

    private fun todayStartMillis(): Long {
        return LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }
}

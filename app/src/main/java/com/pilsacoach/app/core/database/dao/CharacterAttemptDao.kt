package com.pilsacoach.app.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pilsacoach.app.core.database.entities.CharacterAttemptEntity
import kotlinx.coroutines.flow.Flow

data class StructureAvgRow(
    @ColumnInfo(name = "structure_type")
    val structureType: String,
    @ColumnInfo(name = "avg_score")
    val avgScore: Float,
    @ColumnInfo(name = "attempt_count")
    val attemptCount: Int,
)

data class RecentAttemptWithFontRow(
    @ColumnInfo(name = "id")
    val id: Long,
    @ColumnInfo(name = "target_char")
    val targetChar: String,
    @ColumnInfo(name = "structure_type")
    val structureType: String,
    @ColumnInfo(name = "cell_stage")
    val cellStage: String,
    @ColumnInfo(name = "score_total")
    val scoreTotal: Float,
    @ColumnInfo(name = "tip_code")
    val tipCode: String?,
    @ColumnInfo(name = "font_id")
    val fontId: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

data class CharSessionScoreRow(
    @ColumnInfo(name = "target_char")
    val targetChar: String,
    @ColumnInfo(name = "avg_score")
    val avgScore: Float,
)

data class DayAttemptStatsRow(
    @ColumnInfo(name = "independent_count")
    val independentCount: Int,
    @ColumnInfo(name = "independent_avg_score")
    val independentAvgScore: Float?,
    @ColumnInfo(name = "total_count")
    val totalCount: Int,
    @ColumnInfo(name = "total_avg_score")
    val totalAvgScore: Float?,
)

data class DayAttemptWithFontRow(
    @ColumnInfo(name = "id")
    val id: Long,
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "target_char")
    val targetChar: String,
    @ColumnInfo(name = "structure_type")
    val structureType: String,
    @ColumnInfo(name = "cell_stage")
    val cellStage: String,
    @ColumnInfo(name = "score_total")
    val scoreTotal: Float,
    @ColumnInfo(name = "weak_metric")
    val weakMetric: String?,
    @ColumnInfo(name = "tip_code")
    val tipCode: String?,
    @ColumnInfo(name = "font_id")
    val fontId: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

@Dao
interface CharacterAttemptDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(attempt: CharacterAttemptEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(attempts: List<CharacterAttemptEntity>)

    @Query(
        """
        SELECT ca.structure_type AS structure_type,
               AVG(ca.score_total) AS avg_score,
               COUNT(*) AS attempt_count
        FROM character_attempts ca
        INNER JOIN practice_sessions ps ON ca.session_id = ps.id
        WHERE ca.cell_stage IN ('BLANK', 'WORD_CELL', 'SENTENCE_CELL', 'DIAGNOSTIC')
          AND (:fontId IS NULL OR ps.font_id = :fontId)
        GROUP BY ca.structure_type
        """,
    )
    fun observeStructureAverages(fontId: String?): Flow<List<StructureAvgRow>>

    @Query(
        """
        SELECT ca.id AS id,
               ca.target_char AS target_char,
               ca.structure_type AS structure_type,
               ca.cell_stage AS cell_stage,
               ca.score_total AS score_total,
               ca.tip_code AS tip_code,
               ps.font_id AS font_id,
               ca.created_at AS created_at
        FROM character_attempts ca
        INNER JOIN practice_sessions ps ON ca.session_id = ps.id
        WHERE (:fontId IS NULL OR ps.font_id = :fontId)
        ORDER BY ca.created_at DESC
        LIMIT :limit
        """,
    )
    fun observeRecentWithFont(fontId: String?, limit: Int = 30): Flow<List<RecentAttemptWithFontRow>>

    @Query(
        """
        SELECT * FROM character_attempts
        WHERE session_id = :sessionId
        ORDER BY card_index ASC, slot_index ASC, created_at ASC
        """,
    )
    suspend fun getBySession(sessionId: Long): List<CharacterAttemptEntity>

    @Query(
        """
        SELECT AVG(score_total) FROM character_attempts
        WHERE cell_stage IN ('BLANK', 'WORD_CELL', 'SENTENCE_CELL', 'DIAGNOSTIC')
        GROUP BY session_id, card_index, target_char
        ORDER BY MAX(created_at) DESC
        LIMIT :limit
        """,
    )
    suspend fun getRecentIndependentScores(limit: Int): List<Float>

    @Query(
        """
        SELECT AVG(score_total) FROM character_attempts
        WHERE cell_stage IN ('BLANK', 'WORD_CELL', 'SENTENCE_CELL', 'DIAGNOSTIC')
        GROUP BY session_id, card_index, target_char
        ORDER BY MAX(created_at) DESC
        LIMIT :limit
        """,
    )
    fun observeRecentIndependentScores(limit: Int = 50): Flow<List<Float>>

    @Query(
        """
        SELECT DISTINCT target_char FROM character_attempts
        WHERE session_id IN (:sessionIds)
        """,
    )
    suspend fun getDistinctCharsForSessions(sessionIds: List<Long>): List<String>

    @Query(
        """
        SELECT * FROM character_attempts
        WHERE is_baseline = 1
        ORDER BY created_at ASC
        """,
    )
    suspend fun getAllBaselines(): List<CharacterAttemptEntity>

    @Query(
        """
        SELECT * FROM character_attempts
        WHERE session_id != :excludeSessionId
          AND target_char IN (:chars)
          AND cell_stage IN ('BLANK', 'WORD_CELL', 'SENTENCE_CELL', 'DIAGNOSTIC')
        ORDER BY created_at DESC
        """,
    )
    suspend fun getPreviousAttemptsForChars(
        excludeSessionId: Long,
        chars: List<String>,
    ): List<CharacterAttemptEntity>

    /** 글자별로 혼자 쓴 칸의 세션 평균. 최근 세션이 먼저 온다. */
    @Query(
        """
        SELECT target_char, AVG(score_total) AS avg_score
        FROM character_attempts
        WHERE target_char IN (:chars)
          AND cell_stage IN ('BLANK', 'WORD_CELL', 'SENTENCE_CELL', 'DIAGNOSTIC')
        GROUP BY target_char, session_id
        ORDER BY MAX(created_at) DESC
        """,
    )
    suspend fun getSessionScoresForChars(chars: List<String>): List<CharSessionScoreRow>

    @Query(
        """
        SELECT MAX(score_total) FROM character_attempts
        WHERE structure_type = :structureType
          AND session_id != :excludeSessionId
          AND cell_stage IN ('BLANK', 'WORD_CELL', 'SENTENCE_CELL', 'DIAGNOSTIC')
        """,
    )
    suspend fun getMaxStructureScoreBeforeSession(
        structureType: String,
        excludeSessionId: Long,
    ): Float?

    @Query(
        """
        SELECT * FROM character_attempts
        WHERE target_char = :targetChar AND is_baseline = 1
        ORDER BY created_at ASC
        LIMIT 1
        """,
    )
    suspend fun getBaselineAttempt(targetChar: String): CharacterAttemptEntity?

    @Query("SELECT AVG(score_total) FROM character_attempts WHERE session_id = :sessionId AND cell_stage IN ('BLANK', 'WORD_CELL', 'SENTENCE_CELL', 'DIAGNOSTIC')")
    suspend fun getSessionAverageScore(sessionId: Long): Float?

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN cell_stage IN ('BLANK', 'WORD_CELL', 'SENTENCE_CELL', 'DIAGNOSTIC') THEN 1 ELSE 0 END), 0) AS independent_count,
               AVG(CASE WHEN cell_stage IN ('BLANK', 'WORD_CELL', 'SENTENCE_CELL', 'DIAGNOSTIC') THEN score_total ELSE NULL END) AS independent_avg_score,
               COUNT(*) AS total_count,
               AVG(score_total) AS total_avg_score
        FROM character_attempts
        WHERE created_at >= :startMillis AND created_at < :endMillis
        """,
    )
    fun observeDayStats(startMillis: Long, endMillis: Long): Flow<DayAttemptStatsRow>

    @Query(
        """
        SELECT ca.id AS id,
               ca.session_id AS session_id,
               ca.target_char AS target_char,
               ca.structure_type AS structure_type,
               ca.cell_stage AS cell_stage,
               ca.score_total AS score_total,
               ca.weak_metric AS weak_metric,
               ca.tip_code AS tip_code,
               ps.font_id AS font_id,
               ca.created_at AS created_at
        FROM character_attempts ca
        INNER JOIN practice_sessions ps ON ca.session_id = ps.id
        WHERE ca.created_at >= :startMillis AND ca.created_at < :endMillis
        ORDER BY ca.created_at ASC
        """,
    )
    fun observeAttemptsInRange(startMillis: Long, endMillis: Long): Flow<List<DayAttemptWithFontRow>>
}

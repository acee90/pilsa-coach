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
        WHERE target_char = :targetChar AND is_baseline = 1
        ORDER BY created_at ASC
        LIMIT 1
        """,
    )
    suspend fun getBaselineAttempt(targetChar: String): CharacterAttemptEntity?

    @Query("SELECT AVG(score_total) FROM character_attempts WHERE session_id = :sessionId AND cell_stage IN ('BLANK', 'WORD_CELL', 'SENTENCE_CELL', 'DIAGNOSTIC')")
    suspend fun getSessionAverageScore(sessionId: Long): Float?
}

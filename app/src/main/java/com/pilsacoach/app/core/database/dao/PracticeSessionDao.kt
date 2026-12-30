package com.pilsacoach.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.pilsacoach.app.core.database.entities.PracticeSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PracticeSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: PracticeSessionEntity): Long

    @Update
    suspend fun update(session: PracticeSessionEntity)

    @Query("SELECT * FROM practice_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PracticeSessionEntity?

    @Query("SELECT * FROM practice_sessions WHERE status = 'IN_PROGRESS' ORDER BY started_at DESC LIMIT 1")
    suspend fun getLatestInProgress(): PracticeSessionEntity?

    @Query(
        """
        SELECT * FROM practice_sessions
        WHERE session_type = 'DAILY_MIX'
          AND status = 'IN_PROGRESS'
          AND started_at >= :dayStartMillis
        ORDER BY started_at DESC
        LIMIT 1
        """,
    )
    fun observeLatestResumable(dayStartMillis: Long): Flow<PracticeSessionEntity?>

    @Query(
        """
        UPDATE practice_sessions
        SET status = 'ABANDONED'
        WHERE session_type = 'DAILY_MIX'
          AND status = 'IN_PROGRESS'
          AND started_at < :dayStartMillis
        """,
    )
    suspend fun abandonStaleInProgress(dayStartMillis: Long)

    @Query(
        """
        UPDATE practice_sessions
        SET status = 'ABANDONED'
        WHERE session_type = 'DAILY_MIX'
          AND status = 'IN_PROGRESS'
        """,
    )
    suspend fun abandonAllInProgressDaily()

    @Query("SELECT COUNT(*) FROM practice_sessions WHERE session_type = 'DAILY_MIX' AND status = 'COMPLETED'")
    suspend fun countCompletedDailySessions(): Int

    @Query("SELECT COUNT(*) FROM practice_sessions WHERE session_type = 'DAILY_MIX' AND status = 'COMPLETED'")
    fun observeCompletedDailyCount(): Flow<Int>

    @Query(
        """
        SELECT id FROM practice_sessions
        WHERE status = 'COMPLETED' AND session_type IN ('DAILY_MIX', 'WEAK_FOCUS')
        ORDER BY completed_at DESC
        LIMIT :limit
        """,
    )
    suspend fun getRecentCompletedSessionIds(limit: Int = 2): List<Long>

    @Query(
        """
        SELECT average_score FROM practice_sessions
        WHERE status = 'COMPLETED'
          AND id != :excludeSessionId
          AND average_score IS NOT NULL
        ORDER BY completed_at DESC
        LIMIT 1
        """,
    )
    suspend fun getPreviousCompletedAverageScore(excludeSessionId: Long): Float?

    @Query("SELECT * FROM practice_sessions ORDER BY started_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<PracticeSessionEntity>>

    @Query(
        """
        SELECT DISTINCT ps.*
        FROM practice_sessions ps
        LEFT JOIN character_attempts ca ON ca.session_id = ps.id
        WHERE (ps.completed_at >= :startMillis AND ps.completed_at < :endMillis)
           OR (ca.created_at >= :startMillis AND ca.created_at < :endMillis)
        ORDER BY COALESCE(ps.completed_at, ps.started_at) DESC
        """,
    )
    fun observeSessionsInDayRange(startMillis: Long, endMillis: Long): Flow<List<PracticeSessionEntity>>
}

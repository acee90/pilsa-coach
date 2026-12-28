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

    @Query("SELECT * FROM practice_sessions ORDER BY started_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<PracticeSessionEntity>>
}

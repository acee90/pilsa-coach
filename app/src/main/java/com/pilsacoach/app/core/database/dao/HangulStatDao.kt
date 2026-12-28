package com.pilsacoach.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pilsacoach.app.core.database.entities.HangulStatEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HangulStatDao {
    @Query("SELECT * FROM hangul_stats")
    fun observeAll(): Flow<List<HangulStatEntity>>

    @Query("SELECT * FROM hangul_stats WHERE key = :key LIMIT 1")
    suspend fun getByKey(key: String): HangulStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: HangulStatEntity)

    @Query("SELECT * FROM hangul_stats WHERE key LIKE 'STRUCT:%' AND attempt_count >= :minAttempts ORDER BY ema_score ASC LIMIT :limit")
    suspend fun getWeakestStructures(minAttempts: Int = 1, limit: Int = 2): List<HangulStatEntity>
}

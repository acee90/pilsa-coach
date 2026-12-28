package com.pilsacoach.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pilsacoach.app.core.database.entities.DailyStreakEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyStreakDao {
    @Query("SELECT * FROM daily_streaks WHERE date_epoch_day = :epochDay LIMIT 1")
    suspend fun getByDay(epochDay: Long): DailyStreakEntity?

    @Query("SELECT * FROM daily_streaks ORDER BY date_epoch_day DESC LIMIT :limit")
    fun observeRecent(limit: Int = 30): Flow<List<DailyStreakEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(streak: DailyStreakEntity)
}

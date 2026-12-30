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

    @Query("SELECT * FROM daily_streaks WHERE date_epoch_day = :epochDay LIMIT 1")
    fun observeByDay(epochDay: Long): Flow<DailyStreakEntity?>

    @Query(
        """
        SELECT * FROM daily_streaks
        WHERE date_epoch_day BETWEEN :startEpochDay AND :endEpochDay
        ORDER BY date_epoch_day ASC
        """,
    )
    fun observeRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DailyStreakEntity>>

    @Query("SELECT * FROM daily_streaks ORDER BY date_epoch_day ASC")
    fun observeAll(): Flow<List<DailyStreakEntity>>

    @Query("SELECT * FROM daily_streaks ORDER BY date_epoch_day DESC LIMIT :limit")
    fun observeRecent(limit: Int = 30): Flow<List<DailyStreakEntity>>

    @Query("SELECT date_epoch_day FROM daily_streaks WHERE goal_met = 1 ORDER BY date_epoch_day DESC")
    fun observeAllGoalMetDays(): Flow<List<Long>>

    @Query("SELECT date_epoch_day FROM daily_streaks WHERE goal_met = 1 ORDER BY date_epoch_day DESC")
    suspend fun getAllGoalMetDays(): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(streak: DailyStreakEntity)
}

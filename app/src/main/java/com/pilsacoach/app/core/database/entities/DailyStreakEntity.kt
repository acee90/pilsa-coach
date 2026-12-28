package com.pilsacoach.app.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_streaks")
data class DailyStreakEntity(
    @PrimaryKey
    @ColumnInfo(name = "date_epoch_day")
    val dateEpochDay: Long,
    @ColumnInfo(name = "completed_minutes")
    val completedMinutes: Int,
    @ColumnInfo(name = "actual_elapsed_millis")
    val actualElapsedMillis: Long,
    @ColumnInfo(name = "completed_chars")
    val completedChars: Int,
    @ColumnInfo(name = "goal_met")
    val goalMet: Boolean,
)

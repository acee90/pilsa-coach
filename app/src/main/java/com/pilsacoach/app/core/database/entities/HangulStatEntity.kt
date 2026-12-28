package com.pilsacoach.app.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "hangul_stats",
    indices = [Index(value = ["attempt_count", "ema_score"])],
)
data class HangulStatEntity(
    @PrimaryKey
    val key: String, // e.g. "STRUCT:S5_H_YES", "CHO:ㄴ", "JUNG:ㅡ", "JONG:ㅇ"
    @ColumnInfo(name = "attempt_count")
    val attemptCount: Int,
    @ColumnInfo(name = "ema_score")
    val emaScore: Float,
    @ColumnInfo(name = "last_updated_at")
    val lastUpdatedAt: Long,
)

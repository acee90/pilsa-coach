package com.pilsacoach.app.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "practice_sessions",
    indices = [Index(value = ["status", "started_at"])],
)
data class PracticeSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "session_type")
    val sessionType: String, // DIAGNOSTIC, DAILY_MIX, WEAK_FOCUS, FREE_PRACTICE
    @ColumnInfo(name = "status")
    val status: String, // IN_PROGRESS, COMPLETED, ABANDONED
    @ColumnInfo(name = "target_minutes")
    val targetMinutes: Int,
    @ColumnInfo(name = "current_card_index")
    val currentCardIndex: Int,
    @ColumnInfo(name = "total_cards")
    val totalCards: Int,
    @ColumnInfo(name = "plan_json")
    val planJson: String,
    @ColumnInfo(name = "font_id")
    val fontId: String,
    @ColumnInfo(name = "custom_text_id")
    val customTextId: Long? = null,
    @ColumnInfo(name = "started_at")
    val startedAt: Long,
    @ColumnInfo(name = "completed_at")
    val completedAt: Long? = null,
    @ColumnInfo(name = "elapsed_millis")
    val elapsedMillis: Long = 0L,
    @ColumnInfo(name = "average_score")
    val averageScore: Float? = null,
)

package com.pilsacoach.app.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "custom_texts",
    indices = [Index(value = ["last_practiced_at"])],
)
data class CustomTextEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "content")
    val content: String,
    @ColumnInfo(name = "last_practiced_at")
    val lastPracticedAt: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

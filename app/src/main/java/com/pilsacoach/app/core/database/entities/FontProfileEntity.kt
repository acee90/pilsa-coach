package com.pilsacoach.app.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 내장(SIL OFL 4종) 및 사용자 SAF 불러오기 폰트 프로필.
 */
@Entity(
    tableName = "font_profiles",
    indices = [Index(value = ["is_selected"])],
)
data class FontProfileEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "storage_path")
    val storagePath: String,
    @ColumnInfo(name = "license_note")
    val licenseNote: String,
    @ColumnInfo(name = "is_user_imported")
    val isUserImported: Boolean,
    @ColumnInfo(name = "is_selected")
    val isSelected: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

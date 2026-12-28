package com.pilsacoach.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.pilsacoach.app.core.database.entities.FontProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FontProfileDao {
    @Query("SELECT * FROM font_profiles ORDER BY is_user_imported ASC, created_at ASC")
    fun observeAll(): Flow<List<FontProfileEntity>>

    @Query("SELECT * FROM font_profiles WHERE is_selected = 1 LIMIT 1")
    suspend fun getSelected(): FontProfileEntity?

    @Query("SELECT * FROM font_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FontProfileEntity?

    @Query("SELECT COUNT(*) FROM font_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreAll(fonts: List<FontProfileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(font: FontProfileEntity)

    @Query("UPDATE font_profiles SET is_selected = 0")
    suspend fun clearSelection()

    @Query("UPDATE font_profiles SET is_selected = 1 WHERE id = :fontId")
    suspend fun markSelected(fontId: String)

    @Transaction
    suspend fun selectFont(fontId: String) {
        clearSelection()
        markSelected(fontId)
    }

    @Query("DELETE FROM font_profiles WHERE id = :fontId AND is_user_imported = 1")
    suspend fun deleteUserFont(fontId: String): Int
}

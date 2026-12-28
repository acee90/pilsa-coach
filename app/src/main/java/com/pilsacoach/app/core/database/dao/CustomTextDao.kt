package com.pilsacoach.app.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pilsacoach.app.core.database.entities.CustomTextEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomTextDao {
    @Query("SELECT * FROM custom_texts ORDER BY COALESCE(last_practiced_at, created_at) DESC")
    fun observeAll(): Flow<List<CustomTextEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CustomTextEntity): Long

    @Query("DELETE FROM custom_texts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

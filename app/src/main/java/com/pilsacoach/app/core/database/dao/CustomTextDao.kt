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

    @Query("SELECT * FROM custom_texts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CustomTextEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CustomTextEntity): Long

    @Query("UPDATE custom_texts SET last_practiced_at = :timestamp WHERE id = :id")
    suspend fun updateLastPracticed(id: Long, timestamp: Long)

    @Query("DELETE FROM custom_texts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

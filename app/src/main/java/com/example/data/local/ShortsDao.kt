package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ShortsDao {
    @Query("SELECT * FROM shorts_projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ShortsEntity>>

    @Query("SELECT * FROM shorts_projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ShortsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ShortsEntity)

    @Query("DELETE FROM shorts_projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT COUNT(*) FROM shorts_projects")
    suspend fun count(): Int
}

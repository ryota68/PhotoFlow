package com.photoflow.organizer.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.photoflow.organizer.data.entity.ActionHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ActionHistoryDao {

    @Insert
    suspend fun insert(action: ActionHistoryEntity): Long

    @Query("SELECT * FROM action_history ORDER BY createdAt DESC, id DESC LIMIT 1")
    suspend fun getLatestAction(): ActionHistoryEntity?

    @Query("SELECT * FROM action_history ORDER BY createdAt DESC, id DESC LIMIT 1")
    fun observeLatestAction(): Flow<ActionHistoryEntity?>

    @Query("DELETE FROM action_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM action_history")
    suspend fun clearAll()
}

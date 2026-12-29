package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface KnowledgeNoteDao {
    @Query("SELECT * FROM knowledge_notes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<KnowledgeNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: KnowledgeNoteEntity): Long

    @Query("UPDATE knowledge_notes SET checklistRaw = :checklistRaw WHERE id = :id")
    suspend fun updateChecklist(id: Long, checklistRaw: String)

    @Query("DELETE FROM knowledge_notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

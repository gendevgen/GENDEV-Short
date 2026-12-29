package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "knowledge_notes")
data class KnowledgeNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoId: String,
    val url: String,
    val title: String,
    val category: String,
    val takeaway1: String,
    val takeaway2: String = "",
    val takeaway3: String = "",
    /** Newline-separated action items; prefix "[x] " marks completed, "[ ] " marks pending. */
    val checklistRaw: String = "",
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

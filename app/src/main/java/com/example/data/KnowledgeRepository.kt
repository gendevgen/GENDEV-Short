package com.example.data

import kotlinx.coroutines.flow.Flow

class KnowledgeRepository(private val dao: KnowledgeNoteDao) {
    val notes: Flow<List<KnowledgeNoteEntity>> = dao.observeAll()

    suspend fun saveNote(
        videoId: String,
        url: String,
        title: String,
        category: ShortCategory,
        takeaway1: String,
        takeaway2: String,
        takeaway3: String,
        checklistLines: List<String>,
        note: String,
    ) {
        val serializedChecklist = checklistLines
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n") { line ->
                if (line.startsWith("[x] ") || line.startsWith("[ ] ")) line else "[ ] $line"
            }

        dao.insert(
            KnowledgeNoteEntity(
                videoId = videoId,
                url = url,
                title = title.ifBlank { "YouTube Short #$videoId" },
                category = category.name,
                takeaway1 = takeaway1.trim(),
                takeaway2 = takeaway2.trim(),
                takeaway3 = takeaway3.trim(),
                checklistRaw = serializedChecklist,
                note = note.trim(),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun toggleChecklistLine(noteId: Long, currentRaw: String, lineIndex: Int) {
        val lines = currentRaw.lines().filter { it.isNotBlank() }.toMutableList()
        if (lineIndex !in lines.indices) return
        val line = lines[lineIndex]
        lines[lineIndex] = when {
            line.startsWith("[x] ") -> "[ ] ${line.removePrefix("[x] ")}"
            line.startsWith("[ ] ") -> "[x] ${line.removePrefix("[ ] ")}"
            else -> "[x] $line"
        }
        dao.updateChecklist(noteId, lines.joinToString("\n"))
    }

    suspend fun deleteNote(noteId: Long) {
        dao.deleteById(noteId)
    }
}

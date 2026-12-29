package com.example.data

import kotlinx.coroutines.flow.Flow

class ShortRepository(private val dao: ShortDao) {
    val bookmarks: Flow<List<SavedShortEntity>> = dao.observeBookmarks()
    val history: Flow<List<SavedShortEntity>> = dao.observeHistory()

    suspend fun recordWatch(videoId: String, url: String, title: String) {
        val now = System.currentTimeMillis()
        val existing = dao.getById(videoId)
        val resolvedTitle = title.ifBlank { existing?.title ?: "YouTube Short #$videoId" }
        dao.upsert(
            SavedShortEntity(
                videoId = videoId,
                url = url,
                title = resolvedTitle,
                isBookmarked = existing?.isBookmarked ?: false,
                lastWatchedAt = now,
                bookmarkedAt = existing?.bookmarkedAt,
            ),
        )
    }

    suspend fun toggleBookmark(videoId: String, url: String, title: String): Boolean {
        val now = System.currentTimeMillis()
        val existing = dao.getById(videoId)
        val newBookmarked = !(existing?.isBookmarked ?: false)
        val resolvedTitle = title.ifBlank { existing?.title ?: "YouTube Short #$videoId" }
        dao.upsert(
            SavedShortEntity(
                videoId = videoId,
                url = url,
                title = resolvedTitle,
                isBookmarked = newBookmarked,
                lastWatchedAt = existing?.lastWatchedAt ?: now,
                bookmarkedAt = if (newBookmarked) now else null,
            ),
        )
        return newBookmarked
    }

    suspend fun removeBookmark(videoId: String) {
        dao.updateBookmark(videoId = videoId, bookmarked = false, bookmarkedAt = null)
    }

    suspend fun deleteHistoryItem(videoId: String) {
        val existing = dao.getById(videoId)
        if (existing?.isBookmarked == true) {
            dao.upsert(existing.copy(lastWatchedAt = 0L))
        } else {
            dao.deleteHistoryItem(videoId)
        }
    }

    suspend fun clearAllHistory() {
        dao.clearUnbookmarkedHistory()
        dao.resetBookmarkedHistoryTimestamps()
    }
}

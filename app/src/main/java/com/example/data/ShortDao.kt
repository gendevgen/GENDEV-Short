package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ShortDao {
    @Query("SELECT * FROM saved_shorts WHERE isBookmarked = 1 ORDER BY bookmarkedAt DESC, lastWatchedAt DESC")
    fun observeBookmarks(): Flow<List<SavedShortEntity>>

    @Query("SELECT * FROM saved_shorts ORDER BY lastWatchedAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<SavedShortEntity>>

    @Query("SELECT * FROM saved_shorts WHERE videoId = :videoId LIMIT 1")
    suspend fun getById(videoId: String): SavedShortEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedShortEntity)

    @Query("UPDATE saved_shorts SET isBookmarked = :bookmarked, bookmarkedAt = :bookmarkedAt WHERE videoId = :videoId")
    suspend fun updateBookmark(videoId: String, bookmarked: Boolean, bookmarkedAt: Long?)

    @Query("DELETE FROM saved_shorts WHERE videoId = :videoId AND isBookmarked = 0")
    suspend fun deleteHistoryItem(videoId: String)

    @Query("DELETE FROM saved_shorts WHERE isBookmarked = 0")
    suspend fun clearUnbookmarkedHistory()

    @Query("UPDATE saved_shorts SET lastWatchedAt = 0 WHERE isBookmarked = 1")
    suspend fun resetBookmarkedHistoryTimestamps()

    @Query("DELETE FROM saved_shorts WHERE videoId = :videoId")
    suspend fun deleteCompletely(videoId: String)
}

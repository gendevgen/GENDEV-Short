package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_shorts")
data class SavedShortEntity(
    @PrimaryKey val videoId: String,
    val url: String,
    val title: String,
    val isBookmarked: Boolean = false,
    val lastWatchedAt: Long = System.currentTimeMillis(),
    val bookmarkedAt: Long? = null,
)

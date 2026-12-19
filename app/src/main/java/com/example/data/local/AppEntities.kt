package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val url: String,
    val title: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val url: String,
    val title: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "episode_updates")
data class EpisodeUpdateEntity(
    @PrimaryKey val url: String,
    val title: String,
    val subtitle: String,
    val pubDate: String,
    val detectedAt: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

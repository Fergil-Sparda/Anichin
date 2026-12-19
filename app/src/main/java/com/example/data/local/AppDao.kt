package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)")
    fun observeIsBookmarked(url: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY visitedAt DESC LIMIT 60")
    fun observeRecent(): Flow<List<WatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}

@Dao
interface EpisodeUpdateDao {
    @Query("SELECT * FROM episode_updates ORDER BY detectedAt DESC LIMIT 40")
    fun observeAll(): Flow<List<EpisodeUpdateEntity>>

    @Query("SELECT COUNT(*) FROM episode_updates WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Query("SELECT url FROM episode_updates")
    suspend fun getAllUrls(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(items: List<EpisodeUpdateEntity>)

    @Query("UPDATE episode_updates SET isRead = 1 WHERE url = :url")
    suspend fun markRead(url: String)

    @Query("UPDATE episode_updates SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM episode_updates")
    suspend fun clearAll()
}

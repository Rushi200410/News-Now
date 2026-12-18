package com.marketpulse.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FeedSourceDao {
    @Query("SELECT * FROM feed_sources ORDER BY id")
    fun observeAll(): Flow<List<FeedSource>>

    @Query("SELECT * FROM feed_sources ORDER BY id")
    suspend fun getAll(): List<FeedSource>

    @Query("SELECT * FROM feed_sources WHERE isEnabled = 1")
    suspend fun getEnabled(): List<FeedSource>

    @Query("SELECT COUNT(*) FROM feed_sources WHERE isEnabled = 1")
    suspend fun enabledCount(): Int

    @Query("SELECT COUNT(*) FROM feed_sources")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(feed: FeedSource): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(feeds: List<FeedSource>)

    @Update
    suspend fun update(feed: FeedSource)

    @Delete
    suspend fun delete(feed: FeedSource)

    @Query("DELETE FROM feed_sources")
    suspend fun clear()
}

@Dao
interface KeywordRuleDao {
    @Query("SELECT * FROM keyword_rules ORDER BY id")
    fun observeAll(): Flow<List<KeywordRule>>

    @Query("SELECT * FROM keyword_rules ORDER BY id")
    suspend fun getAll(): List<KeywordRule>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(rule: KeywordRule): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(rules: List<KeywordRule>)

    @Delete
    suspend fun delete(rule: KeywordRule)

    @Query("DELETE FROM keyword_rules")
    suspend fun clear()
}

@Dao
interface ProcessedArticleDao {
    @Query("SELECT EXISTS(SELECT 1 FROM processed_articles WHERE hashId = :hash)")
    suspend fun exists(hash: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(article: ProcessedArticle)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(articles: List<ProcessedArticle>)

    @Query("SELECT normalizedTitle FROM processed_articles WHERE timestamp >= :since")
    suspend fun titlesSince(since: Long): List<String>

    @Query("SELECT COUNT(*) FROM processed_articles WHERE wasAlertSent = 1 AND timestamp >= :since")
    fun observeAlertsSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM processed_articles WHERE wasAlertSent = 1 AND timestamp >= :since")
    suspend fun alertsSince(since: Long): Int

    @Query("SELECT * FROM processed_articles ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ProcessedArticle>>

    @Query("SELECT * FROM processed_articles")
    suspend fun getAll(): List<ProcessedArticle>

    @Query("DELETE FROM processed_articles WHERE timestamp < :before")
    suspend fun deleteOlderThan(before: Long)

    @Query("DELETE FROM processed_articles")
    suspend fun clear()
}

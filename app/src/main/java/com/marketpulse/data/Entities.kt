package com.marketpulse.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class FeedCategory { INDIAN_MARKET, GLOBAL_TRIGGER, CUSTOM }

enum class KeywordMode { BOOST, BLOCK }

@Entity(tableName = "feed_sources", indices = [Index(value = ["url"], unique = true)])
data class FeedSource(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    val category: String = FeedCategory.CUSTOM.name,
    val isEnabled: Boolean = true
)

@Entity(tableName = "keyword_rules", indices = [Index(value = ["keyword", "mode"], unique = true)])
data class KeywordRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyword: String,
    val mode: String = KeywordMode.BOOST.name
)

@Entity(tableName = "processed_articles", indices = [Index(value = ["timestamp"])])
data class ProcessedArticle(
    @PrimaryKey val hashId: String,
    val normalizedTitle: String,
    val sourceName: String,
    val url: String,
    val timestamp: Long,
    val wasAlertSent: Boolean,
    val aiSummary: String? = null
)

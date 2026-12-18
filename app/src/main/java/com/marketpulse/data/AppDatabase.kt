package com.marketpulse.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [FeedSource::class, KeywordRule::class, ProcessedArticle::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun feedDao(): FeedSourceDao
    abstract fun keywordDao(): KeywordRuleDao
    abstract fun articleDao(): ProcessedArticleDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "marketpulse.db"
                ).build().also { instance = it }
            }
    }
}

/** Default feeds, seeded on first launch (see MarketPulseApp). */
object DefaultFeeds {
    val all: List<FeedSource> = listOf(
        FeedSource(
            name = "LiveMint - Markets",
            url = "https://www.livemint.com/rss/markets",
            category = FeedCategory.INDIAN_MARKET.name
        ),
        FeedSource(
            name = "LiveMint - Companies",
            url = "https://www.livemint.com/rss/companies",
            category = FeedCategory.INDIAN_MARKET.name
        ),
        FeedSource(
            name = "Economic Times - Markets",
            url = "https://economictimes.indiatimes.com/markets/rssfeeds/1977021501.cms",
            category = FeedCategory.INDIAN_MARKET.name
        ),
        FeedSource(
            name = "Business Standard - Markets",
            url = "https://www.business-standard.com/rss/markets-106.rss",
            category = FeedCategory.INDIAN_MARKET.name
        ),
        FeedSource(
            name = "Moneycontrol - Latest",
            url = "https://www.moneycontrol.com/rss/latestnews.xml",
            category = FeedCategory.INDIAN_MARKET.name
        ),
        FeedSource(
            name = "Global Leaders & Tariffs (Google News)",
            url = "https://news.google.com/rss/search?q=(%22Elon+Musk%22+OR+%22Donald+Trump%22+OR+%22US+Fed%22+OR+tariff)+when:1h&hl=en-IN&gl=IN&ceid=IN:en",
            category = FeedCategory.GLOBAL_TRIGGER.name
        ),
        FeedSource(
            name = "Indian Conglomerates (Google News)",
            url = "https://news.google.com/rss/search?q=(Reliance+OR+Adani+OR+Tata+OR+Infosys+OR+HDFC)+stock+when:1h&hl=en-IN&gl=IN&ceid=IN:en",
            category = FeedCategory.GLOBAL_TRIGGER.name
        ),
        // JSON, not RSS: handled by BseParser (needs a Referer header). Listed last so the news
        // feeds are processed first when the per-cycle AI call cap is reached.
        FeedSource(
            name = "BSE - Corporate Announcements",
            url = "https://api.bseindia.com/BseIndiaAPI/api/AnnSubCategoryGetData/w?pageno=1&strCat=-1&strPrevDate=&strScrip=&strSearch=P&strToDate=&strType=C",
            category = FeedCategory.INDIAN_MARKET.name
        )
    )
}

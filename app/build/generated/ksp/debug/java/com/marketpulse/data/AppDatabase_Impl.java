package com.marketpulse.data;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class AppDatabase_Impl extends AppDatabase {
  private volatile FeedSourceDao _feedSourceDao;

  private volatile KeywordRuleDao _keywordRuleDao;

  private volatile ProcessedArticleDao _processedArticleDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(1) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `feed_sources` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `url` TEXT NOT NULL, `category` TEXT NOT NULL, `isEnabled` INTEGER NOT NULL)");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_feed_sources_url` ON `feed_sources` (`url`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `keyword_rules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `keyword` TEXT NOT NULL, `mode` TEXT NOT NULL)");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_keyword_rules_keyword_mode` ON `keyword_rules` (`keyword`, `mode`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `processed_articles` (`hashId` TEXT NOT NULL, `normalizedTitle` TEXT NOT NULL, `sourceName` TEXT NOT NULL, `url` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `wasAlertSent` INTEGER NOT NULL, `aiSummary` TEXT, PRIMARY KEY(`hashId`))");
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_processed_articles_timestamp` ON `processed_articles` (`timestamp`)");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '2f1ac10cd5514509d96313831161f815')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `feed_sources`");
        db.execSQL("DROP TABLE IF EXISTS `keyword_rules`");
        db.execSQL("DROP TABLE IF EXISTS `processed_articles`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsFeedSources = new HashMap<String, TableInfo.Column>(5);
        _columnsFeedSources.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsFeedSources.put("name", new TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsFeedSources.put("url", new TableInfo.Column("url", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsFeedSources.put("category", new TableInfo.Column("category", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsFeedSources.put("isEnabled", new TableInfo.Column("isEnabled", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysFeedSources = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesFeedSources = new HashSet<TableInfo.Index>(1);
        _indicesFeedSources.add(new TableInfo.Index("index_feed_sources_url", true, Arrays.asList("url"), Arrays.asList("ASC")));
        final TableInfo _infoFeedSources = new TableInfo("feed_sources", _columnsFeedSources, _foreignKeysFeedSources, _indicesFeedSources);
        final TableInfo _existingFeedSources = TableInfo.read(db, "feed_sources");
        if (!_infoFeedSources.equals(_existingFeedSources)) {
          return new RoomOpenHelper.ValidationResult(false, "feed_sources(com.marketpulse.data.FeedSource).\n"
                  + " Expected:\n" + _infoFeedSources + "\n"
                  + " Found:\n" + _existingFeedSources);
        }
        final HashMap<String, TableInfo.Column> _columnsKeywordRules = new HashMap<String, TableInfo.Column>(3);
        _columnsKeywordRules.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsKeywordRules.put("keyword", new TableInfo.Column("keyword", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsKeywordRules.put("mode", new TableInfo.Column("mode", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysKeywordRules = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesKeywordRules = new HashSet<TableInfo.Index>(1);
        _indicesKeywordRules.add(new TableInfo.Index("index_keyword_rules_keyword_mode", true, Arrays.asList("keyword", "mode"), Arrays.asList("ASC", "ASC")));
        final TableInfo _infoKeywordRules = new TableInfo("keyword_rules", _columnsKeywordRules, _foreignKeysKeywordRules, _indicesKeywordRules);
        final TableInfo _existingKeywordRules = TableInfo.read(db, "keyword_rules");
        if (!_infoKeywordRules.equals(_existingKeywordRules)) {
          return new RoomOpenHelper.ValidationResult(false, "keyword_rules(com.marketpulse.data.KeywordRule).\n"
                  + " Expected:\n" + _infoKeywordRules + "\n"
                  + " Found:\n" + _existingKeywordRules);
        }
        final HashMap<String, TableInfo.Column> _columnsProcessedArticles = new HashMap<String, TableInfo.Column>(7);
        _columnsProcessedArticles.put("hashId", new TableInfo.Column("hashId", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsProcessedArticles.put("normalizedTitle", new TableInfo.Column("normalizedTitle", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsProcessedArticles.put("sourceName", new TableInfo.Column("sourceName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsProcessedArticles.put("url", new TableInfo.Column("url", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsProcessedArticles.put("timestamp", new TableInfo.Column("timestamp", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsProcessedArticles.put("wasAlertSent", new TableInfo.Column("wasAlertSent", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsProcessedArticles.put("aiSummary", new TableInfo.Column("aiSummary", "TEXT", false, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysProcessedArticles = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesProcessedArticles = new HashSet<TableInfo.Index>(1);
        _indicesProcessedArticles.add(new TableInfo.Index("index_processed_articles_timestamp", false, Arrays.asList("timestamp"), Arrays.asList("ASC")));
        final TableInfo _infoProcessedArticles = new TableInfo("processed_articles", _columnsProcessedArticles, _foreignKeysProcessedArticles, _indicesProcessedArticles);
        final TableInfo _existingProcessedArticles = TableInfo.read(db, "processed_articles");
        if (!_infoProcessedArticles.equals(_existingProcessedArticles)) {
          return new RoomOpenHelper.ValidationResult(false, "processed_articles(com.marketpulse.data.ProcessedArticle).\n"
                  + " Expected:\n" + _infoProcessedArticles + "\n"
                  + " Found:\n" + _existingProcessedArticles);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "2f1ac10cd5514509d96313831161f815", "cc2f4b1f7a30fa34f80ec78addd787c4");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "feed_sources","keyword_rules","processed_articles");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    try {
      super.beginTransaction();
      _db.execSQL("DELETE FROM `feed_sources`");
      _db.execSQL("DELETE FROM `keyword_rules`");
      _db.execSQL("DELETE FROM `processed_articles`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(FeedSourceDao.class, FeedSourceDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(KeywordRuleDao.class, KeywordRuleDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(ProcessedArticleDao.class, ProcessedArticleDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public FeedSourceDao feedDao() {
    if (_feedSourceDao != null) {
      return _feedSourceDao;
    } else {
      synchronized(this) {
        if(_feedSourceDao == null) {
          _feedSourceDao = new FeedSourceDao_Impl(this);
        }
        return _feedSourceDao;
      }
    }
  }

  @Override
  public KeywordRuleDao keywordDao() {
    if (_keywordRuleDao != null) {
      return _keywordRuleDao;
    } else {
      synchronized(this) {
        if(_keywordRuleDao == null) {
          _keywordRuleDao = new KeywordRuleDao_Impl(this);
        }
        return _keywordRuleDao;
      }
    }
  }

  @Override
  public ProcessedArticleDao articleDao() {
    if (_processedArticleDao != null) {
      return _processedArticleDao;
    } else {
      synchronized(this) {
        if(_processedArticleDao == null) {
          _processedArticleDao = new ProcessedArticleDao_Impl(this);
        }
        return _processedArticleDao;
      }
    }
  }
}

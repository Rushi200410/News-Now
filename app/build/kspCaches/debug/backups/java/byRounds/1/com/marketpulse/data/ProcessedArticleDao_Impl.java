package com.marketpulse.data;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Boolean;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Integer;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class ProcessedArticleDao_Impl implements ProcessedArticleDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<ProcessedArticle> __insertionAdapterOfProcessedArticle;

  private final EntityInsertionAdapter<ProcessedArticle> __insertionAdapterOfProcessedArticle_1;

  private final SharedSQLiteStatement __preparedStmtOfDeleteOlderThan;

  private final SharedSQLiteStatement __preparedStmtOfClear;

  public ProcessedArticleDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfProcessedArticle = new EntityInsertionAdapter<ProcessedArticle>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR IGNORE INTO `processed_articles` (`hashId`,`normalizedTitle`,`sourceName`,`url`,`timestamp`,`wasAlertSent`,`aiSummary`) VALUES (?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ProcessedArticle entity) {
        statement.bindString(1, entity.getHashId());
        statement.bindString(2, entity.getNormalizedTitle());
        statement.bindString(3, entity.getSourceName());
        statement.bindString(4, entity.getUrl());
        statement.bindLong(5, entity.getTimestamp());
        final int _tmp = entity.getWasAlertSent() ? 1 : 0;
        statement.bindLong(6, _tmp);
        if (entity.getAiSummary() == null) {
          statement.bindNull(7);
        } else {
          statement.bindString(7, entity.getAiSummary());
        }
      }
    };
    this.__insertionAdapterOfProcessedArticle_1 = new EntityInsertionAdapter<ProcessedArticle>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `processed_articles` (`hashId`,`normalizedTitle`,`sourceName`,`url`,`timestamp`,`wasAlertSent`,`aiSummary`) VALUES (?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final ProcessedArticle entity) {
        statement.bindString(1, entity.getHashId());
        statement.bindString(2, entity.getNormalizedTitle());
        statement.bindString(3, entity.getSourceName());
        statement.bindString(4, entity.getUrl());
        statement.bindLong(5, entity.getTimestamp());
        final int _tmp = entity.getWasAlertSent() ? 1 : 0;
        statement.bindLong(6, _tmp);
        if (entity.getAiSummary() == null) {
          statement.bindNull(7);
        } else {
          statement.bindString(7, entity.getAiSummary());
        }
      }
    };
    this.__preparedStmtOfDeleteOlderThan = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM processed_articles WHERE timestamp < ?";
        return _query;
      }
    };
    this.__preparedStmtOfClear = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM processed_articles";
        return _query;
      }
    };
  }

  @Override
  public Object insert(final ProcessedArticle article,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfProcessedArticle.insert(article);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertAll(final List<ProcessedArticle> articles,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfProcessedArticle_1.insert(articles);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteOlderThan(final long before, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteOlderThan.acquire();
        int _argIndex = 1;
        _stmt.bindLong(_argIndex, before);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteOlderThan.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object clear(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClear.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfClear.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object exists(final String hash, final Continuation<? super Boolean> $completion) {
    final String _sql = "SELECT EXISTS(SELECT 1 FROM processed_articles WHERE hashId = ?)";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, hash);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<Boolean>() {
      @Override
      @NonNull
      public Boolean call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Boolean _result;
          if (_cursor.moveToFirst()) {
            final int _tmp;
            _tmp = _cursor.getInt(0);
            _result = _tmp != 0;
          } else {
            _result = false;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object titlesSince(final long since,
      final Continuation<? super List<String>> $completion) {
    final String _sql = "SELECT normalizedTitle FROM processed_articles WHERE timestamp >= ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, since);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<String>>() {
      @Override
      @NonNull
      public List<String> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final List<String> _result = new ArrayList<String>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final String _item;
            _item = _cursor.getString(0);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<Integer> observeAlertsSince(final long since) {
    final String _sql = "SELECT COUNT(*) FROM processed_articles WHERE wasAlertSent = 1 AND timestamp >= ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, since);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"processed_articles"}, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Integer _result;
          if (_cursor.moveToFirst()) {
            final int _tmp;
            _tmp = _cursor.getInt(0);
            _result = _tmp;
          } else {
            _result = 0;
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object alertsSince(final long since, final Continuation<? super Integer> $completion) {
    final String _sql = "SELECT COUNT(*) FROM processed_articles WHERE wasAlertSent = 1 AND timestamp >= ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, since);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<Integer>() {
      @Override
      @NonNull
      public Integer call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final Integer _result;
          if (_cursor.moveToFirst()) {
            final int _tmp;
            _tmp = _cursor.getInt(0);
            _result = _tmp;
          } else {
            _result = 0;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<ProcessedArticle>> observeRecent(final int limit) {
    final String _sql = "SELECT * FROM processed_articles ORDER BY timestamp DESC LIMIT ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindLong(_argIndex, limit);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"processed_articles"}, new Callable<List<ProcessedArticle>>() {
      @Override
      @NonNull
      public List<ProcessedArticle> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfHashId = CursorUtil.getColumnIndexOrThrow(_cursor, "hashId");
          final int _cursorIndexOfNormalizedTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "normalizedTitle");
          final int _cursorIndexOfSourceName = CursorUtil.getColumnIndexOrThrow(_cursor, "sourceName");
          final int _cursorIndexOfUrl = CursorUtil.getColumnIndexOrThrow(_cursor, "url");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfWasAlertSent = CursorUtil.getColumnIndexOrThrow(_cursor, "wasAlertSent");
          final int _cursorIndexOfAiSummary = CursorUtil.getColumnIndexOrThrow(_cursor, "aiSummary");
          final List<ProcessedArticle> _result = new ArrayList<ProcessedArticle>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ProcessedArticle _item;
            final String _tmpHashId;
            _tmpHashId = _cursor.getString(_cursorIndexOfHashId);
            final String _tmpNormalizedTitle;
            _tmpNormalizedTitle = _cursor.getString(_cursorIndexOfNormalizedTitle);
            final String _tmpSourceName;
            _tmpSourceName = _cursor.getString(_cursorIndexOfSourceName);
            final String _tmpUrl;
            _tmpUrl = _cursor.getString(_cursorIndexOfUrl);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final boolean _tmpWasAlertSent;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfWasAlertSent);
            _tmpWasAlertSent = _tmp != 0;
            final String _tmpAiSummary;
            if (_cursor.isNull(_cursorIndexOfAiSummary)) {
              _tmpAiSummary = null;
            } else {
              _tmpAiSummary = _cursor.getString(_cursorIndexOfAiSummary);
            }
            _item = new ProcessedArticle(_tmpHashId,_tmpNormalizedTitle,_tmpSourceName,_tmpUrl,_tmpTimestamp,_tmpWasAlertSent,_tmpAiSummary);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getAll(final Continuation<? super List<ProcessedArticle>> $completion) {
    final String _sql = "SELECT * FROM processed_articles";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<ProcessedArticle>>() {
      @Override
      @NonNull
      public List<ProcessedArticle> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfHashId = CursorUtil.getColumnIndexOrThrow(_cursor, "hashId");
          final int _cursorIndexOfNormalizedTitle = CursorUtil.getColumnIndexOrThrow(_cursor, "normalizedTitle");
          final int _cursorIndexOfSourceName = CursorUtil.getColumnIndexOrThrow(_cursor, "sourceName");
          final int _cursorIndexOfUrl = CursorUtil.getColumnIndexOrThrow(_cursor, "url");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfWasAlertSent = CursorUtil.getColumnIndexOrThrow(_cursor, "wasAlertSent");
          final int _cursorIndexOfAiSummary = CursorUtil.getColumnIndexOrThrow(_cursor, "aiSummary");
          final List<ProcessedArticle> _result = new ArrayList<ProcessedArticle>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final ProcessedArticle _item;
            final String _tmpHashId;
            _tmpHashId = _cursor.getString(_cursorIndexOfHashId);
            final String _tmpNormalizedTitle;
            _tmpNormalizedTitle = _cursor.getString(_cursorIndexOfNormalizedTitle);
            final String _tmpSourceName;
            _tmpSourceName = _cursor.getString(_cursorIndexOfSourceName);
            final String _tmpUrl;
            _tmpUrl = _cursor.getString(_cursorIndexOfUrl);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final boolean _tmpWasAlertSent;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfWasAlertSent);
            _tmpWasAlertSent = _tmp != 0;
            final String _tmpAiSummary;
            if (_cursor.isNull(_cursorIndexOfAiSummary)) {
              _tmpAiSummary = null;
            } else {
              _tmpAiSummary = _cursor.getString(_cursorIndexOfAiSummary);
            }
            _item = new ProcessedArticle(_tmpHashId,_tmpNormalizedTitle,_tmpSourceName,_tmpUrl,_tmpTimestamp,_tmpWasAlertSent,_tmpAiSummary);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}

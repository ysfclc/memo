package app.memo.fixture;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

final class RecordDb extends SQLiteOpenHelper {
    RecordDb(Context context) { super(context, "fixture-records.db", null, 1); }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE records (id INTEGER PRIMARY KEY AUTOINCREMENT, invocation TEXT NOT NULL UNIQUE, value TEXT NOT NULL, source TEXT NOT NULL)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Unsupported fixture database version");
    }
}

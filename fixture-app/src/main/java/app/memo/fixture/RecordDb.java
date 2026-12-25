package app.memo.fixture;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

final class RecordDb extends SQLiteOpenHelper {
    RecordDb(Context context) { super(context, "fixture-records.db", null, 2); }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE records (id INTEGER PRIMARY KEY AUTOINCREMENT, invocation TEXT NOT NULL UNIQUE, value TEXT NOT NULL, source TEXT NOT NULL, source_evidence_id TEXT NOT NULL, source_digest TEXT NOT NULL)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion == 1 && newVersion == 2) {
            db.execSQL("ALTER TABLE records ADD COLUMN source_evidence_id TEXT NOT NULL DEFAULT ''");
            db.execSQL("ALTER TABLE records ADD COLUMN source_digest TEXT NOT NULL DEFAULT ''");
            return;
        }
        throw new IllegalStateException("Unsupported fixture database version");
    }
}

package app.memo.fixture;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class RecordProvider extends ContentProvider {
    static final String READ = "app.memo.fixture.permission.READ_RECORD";
    static final String WRITE = "app.memo.fixture.permission.WRITE_RECORD";
    static final int VERSION = 1;
    private RecordDb helper;

    @Override public boolean onCreate() {
        helper = new RecordDb(getContext());
        return true;
    }

    private void requirePermission(String permission) {
        if (getContext().checkCallingOrSelfPermission(permission) != PackageManager.PERMISSION_GRANTED)
            throw new SecurityException("Missing fixture permission");
    }

    private static void keys(Bundle b, String... allowed) {
        if (b == null) throw new IllegalArgumentException("Missing arguments");
        Set<String> expected = new HashSet<>(Arrays.asList(allowed));
        if (!expected.equals(b.keySet())) throw new IllegalArgumentException("Unexpected arguments");
        if (!(b.get("version") instanceof Integer) || b.getInt("version") != VERSION)
            throw new IllegalArgumentException("Unsupported version");
    }

    private static String string(Bundle b, String key, int max) {
        Object raw = b.get(key);
        if (!(raw instanceof String)) throw new IllegalArgumentException("Invalid " + key);
        String s = (String) raw;
        if (s.trim().isEmpty() || s.length() > max || s.indexOf('\0') >= 0)
            throw new IllegalArgumentException("Invalid " + key);
        return s;
    }

    private static Bundle record(SQLiteDatabase db, String column, String argument) {
        try (Cursor c = db.query("records", new String[]{"id","invocation","value","source","source_evidence_id","source_digest"},
                column + "=?", new String[]{argument}, null, null, null)) {
            if (!c.moveToFirst()) return null;
            Bundle out = new Bundle();
            out.putInt("version", VERSION);
            out.putLong("id", c.getLong(0));
            out.putString("invocation", c.getString(1));
            out.putString("value", c.getString(2));
            out.putString("source", c.getString(3));
            out.putString("sourceEvidenceId", c.getString(4));
            out.putString("sourceDigest", c.getString(5));
            return out;
        }
    }

    @Override public Bundle call(String method, String arg, Bundle extras) {
        if (arg != null) throw new IllegalArgumentException("Unexpected argument");
        if ("create_record".equals(method)) {
            requirePermission(WRITE);
            keys(extras, "version", "invocation", "value", "source", "sourceEvidenceId", "sourceDigest");
            String invocation = string(extras, "invocation", 200);
            String value = string(extras, "value", 4096);
            String source = string(extras, "source", 2048);
            String sourceEvidenceId = string(extras, "sourceEvidenceId", 200);
            String sourceDigest = string(extras, "sourceDigest", 64);
            try {
                URI sourceUri = new URI(source);
                if (!"https".equalsIgnoreCase(sourceUri.getScheme()) || sourceUri.getHost() == null || sourceUri.getUserInfo() != null)
                    throw new IllegalArgumentException("Invalid source URL");
            } catch (java.net.URISyntaxException invalid) {
                throw new IllegalArgumentException("Invalid source URL", invalid);
            }
            if (!sourceDigest.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid source digest");
            SQLiteDatabase db = helper.getWritableDatabase();
            db.beginTransaction();
            try {
                Bundle result = record(db, "invocation", invocation);
                if (result == null) {
                    ContentValues values = new ContentValues();
                    values.put("invocation", invocation);
                    values.put("value", value);
                    values.put("source", source);
                    values.put("source_evidence_id", sourceEvidenceId);
                    values.put("source_digest", sourceDigest);
                    db.insertOrThrow("records", null, values);
                    result = record(db, "invocation", invocation);
                } else if (!value.equals(result.getString("value")) || !source.equals(result.getString("source")) || !sourceEvidenceId.equals(result.getString("sourceEvidenceId")) || !sourceDigest.equals(result.getString("sourceDigest"))) {
                    throw new IllegalArgumentException("Invocation payload conflict");
                }
                if (result == null) throw new IllegalStateException("Record not persisted");
                db.setTransactionSuccessful();
                return result;
            } finally { db.endTransaction(); }
        }
        if ("read_record".equals(method)) {
            requirePermission(READ);
            keys(extras, "version", "invocation");
            return record(helper.getReadableDatabase(), "invocation", string(extras, "invocation", 200));
        }
        throw new IllegalArgumentException("Unsupported operation");
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { throw new UnsupportedOperationException(); }
    @Override public String getType(Uri u) { throw new UnsupportedOperationException(); }
    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
}

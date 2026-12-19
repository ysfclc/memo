package app.memo.android;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class FixtureContractTest {
    private static final Uri URI = Uri.parse("content://app.memo.fixture.records");
    private ContentResolver resolver() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        return context.getContentResolver();
    }
    private Bundle args(String invocation, String value, String source) {
        Bundle b = new Bundle();
        b.putInt("version", 1);
        b.putString("invocation", invocation);
        if (value != null) b.putString("value", value);
        if (source != null) b.putString("source", source);
        return b;
    }
    @Test public void persistedRecordIsIdempotentAndIndependentlyReadable() {
        String key = "ci-" + java.util.UUID.randomUUID();
        ContentResolver r = resolver();
        Bundle first = r.call(URI, "create_record", null, args(key, "synthetic value", "https://example.com/"));
        assertNotNull(first);
        long id = first.getLong("id");
        assertTrue(id > 0);
        Bundle repeated = r.call(URI, "create_record", null, args(key, "synthetic value", "https://example.com/"));
        assertNotNull(repeated);
        assertEquals(id, repeated.getLong("id"));
        Bundle read = r.call(URI, "read_record", null, args(key, null, null));
        assertNotNull(read);
        assertEquals(id, read.getLong("id"));
        assertEquals(key, read.getString("invocation"));
        assertEquals("synthetic value", read.getString("value"));
        assertEquals("https://example.com/", read.getString("source"));
        try {
            r.call(URI, "create_record", null, args(key, "changed", "https://example.com/"));
            fail("Conflicting invocation must be rejected");
        } catch (IllegalArgumentException expected) { }
        Bundle unchanged = r.call(URI, "read_record", null, args(key, null, null));
        assertNotNull(unchanged);
        assertEquals("synthetic value", unchanged.getString("value"));
    }
    @Test public void rejectsUnknownFieldsAndOperations() {
        Bundle b = args("ci-invalid", "value", "https://example.com/");
        b.putString("unexpected", "x");
        try {
            resolver().call(URI, "create_record", null, b);
            fail("Unknown fields must be rejected");
        } catch (IllegalArgumentException expected) { }
        try {
            resolver().call(URI, "delete_record", null, args("ci-invalid", null, null));
            fail("Unknown operation must be rejected");
        } catch (IllegalArgumentException expected) { }
    }
}

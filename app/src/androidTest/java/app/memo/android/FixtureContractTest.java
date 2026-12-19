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
    private static final String EVIDENCE_ID = "evidence-ci-123";
    private static final String SOURCE_DIGEST = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

    private ContentResolver resolver() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        return context.getContentResolver();
    }

    private Bundle args(String invocation, String value, String source, String evidenceId, String digest) {
        Bundle b = new Bundle();
        b.putInt("version", 1);
        b.putString("invocation", invocation);
        if (value != null) b.putString("value", value);
        if (source != null) b.putString("source", source);
        if (evidenceId != null) b.putString("sourceEvidenceId", evidenceId);
        if (digest != null) b.putString("sourceDigest", digest);
        return b;
    }

    @Test public void persistedRecordIsIdempotentAndIndependentlyReadable() {
        String key = "ci-" + java.util.UUID.randomUUID();
        ContentResolver r = resolver();
        Bundle first = r.call(URI, "create_record", null,
            args(key, "synthetic value", "https://example.com/", EVIDENCE_ID, SOURCE_DIGEST));
        assertNotNull(first);
        long id = first.getLong("id");
        assertTrue(id > 0);

        Bundle repeated = r.call(URI, "create_record", null,
            args(key, "synthetic value", "https://example.com/", EVIDENCE_ID, SOURCE_DIGEST));
        assertNotNull(repeated);
        assertEquals(id, repeated.getLong("id"));

        Bundle read = r.call(URI, "read_record", null, args(key, null, null, null, null));
        assertNotNull(read);
        assertEquals(id, read.getLong("id"));
        assertEquals(key, read.getString("invocation"));
        assertEquals("synthetic value", read.getString("value"));
        assertEquals("https://example.com/", read.getString("source"));
        assertEquals(EVIDENCE_ID, read.getString("sourceEvidenceId"));
        assertEquals(SOURCE_DIGEST, read.getString("sourceDigest"));

        try {
            r.call(URI, "create_record", null,
                args(key, "changed", "https://example.com/", EVIDENCE_ID, SOURCE_DIGEST));
            fail("Conflicting invocation must be rejected");
        } catch (IllegalArgumentException expected) { }

        Bundle unchanged = r.call(URI, "read_record", null, args(key, null, null, null, null));
        assertNotNull(unchanged);
        assertEquals("synthetic value", unchanged.getString("value"));
        assertEquals(EVIDENCE_ID, unchanged.getString("sourceEvidenceId"));
        assertEquals(SOURCE_DIGEST, unchanged.getString("sourceDigest"));
    }

    @Test public void rejectsNonHttpsSourceAndInvalidEvidenceDigest() {
        Bundle insecureSource = args("ci-insecure", "value", "http://example.com/", EVIDENCE_ID, SOURCE_DIGEST);
        try {
            resolver().call(URI, "create_record", null, insecureSource);
            fail("Non-HTTPS source must be rejected");
        } catch (IllegalArgumentException expected) { }

        Bundle badDigest = args("ci-bad-digest", "value", "https://example.com/", EVIDENCE_ID, "not-a-digest");
        try {
            resolver().call(URI, "create_record", null, badDigest);
            fail("Invalid source evidence digest must be rejected");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void rejectsUnknownFieldsAndOperations() {
        Bundle b = args("ci-invalid", "value", "https://example.com/", EVIDENCE_ID, SOURCE_DIGEST);
        b.putString("unexpected", "x");
        try {
            resolver().call(URI, "create_record", null, b);
            fail("Unknown fields must be rejected");
        } catch (IllegalArgumentException expected) { }
        try {
            resolver().call(URI, "delete_record", null, args("ci-invalid", null, null, null, null));
            fail("Unknown operation must be rejected");
        } catch (IllegalArgumentException expected) { }
    }
}

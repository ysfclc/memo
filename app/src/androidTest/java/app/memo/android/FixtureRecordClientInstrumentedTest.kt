package app.memo.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.memo.android.ai.FixtureRecordClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FixtureRecordClientInstrumentedTest {
    @Test
    fun clientRequiresMatchingSignerAndCanCreateThenReadExactRecord() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val client = FixtureRecordClient(context)
        assertTrue("Fixture READ signature permission must be granted", client.canRead())
        assertTrue("Fixture WRITE signature permission must be granted", client.canWrite())

        val key = "client-ci-" + java.util.UUID.randomUUID()
        val value = "synthetic fixture client value"
        val source = "https://example.com/fixture-client"
        val sourceEvidenceId = "evidence-client-ci"
        val sourceDigest = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
        val created = client.create(key, value, source, sourceEvidenceId, sourceDigest)
        val readBack = client.read(key)

        assertEquals(created, readBack)
        assertEquals(value, readBack?.value)
        assertEquals(source, readBack?.source)
        assertEquals(key, readBack?.invocation)
        assertEquals(sourceEvidenceId, readBack?.sourceEvidenceId)
        assertEquals(sourceDigest, readBack?.sourceDigest)
    }
}

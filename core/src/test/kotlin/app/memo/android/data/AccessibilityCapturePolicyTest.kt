package app.memo.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject

class AccessibilityCapturePolicyTest {
    @Test
    fun createsImmutableUnclassifiedEvidenceWithSourceProvenance() {
        val content = "Source app: Browser ( com.example.browser )\\nCaptured: 2026-12-04\\n\\nAccessible labels:\\n• Search"
        val evidence = AccessibilityCapturePolicy.create(
            sourceLabel = "Browser",
            sourcePackage = "com.example.browser",
            content = content,
            capturedAt = 1_796_376_000_000L
        )
        val metadata = JSONObject(evidence.metadata)

        assertEquals(AccessibilityCapturePolicy.KIND, evidence.kind)
        assertEquals(content, evidence.content)
        assertEquals("Browser", metadata.getString("sourceLabel"))
        assertEquals("com.example.browser", metadata.getString("sourcePackage"))
        assertEquals("ACCESSIBILITY_LABELS", metadata.getString("captureMethod"))
        assertEquals("UNCLASSIFIED", metadata.getString("classification"))
        assertEquals(64, metadata.getString("contentDigest").length)
        assertFalse(evidence.title.contains("offer", ignoreCase = true))
    }

    @Test
    fun captureIdentityIsStableAcrossSaveRetries() {
        val first = AccessibilityCapturePolicy.create("Browser", "com.example.browser", "A visible label", 100L)
        val retry = AccessibilityCapturePolicy.create("Browser", "com.example.browser", "A visible label", 100L)
        assertEquals(first.id, retry.id)
        assertEquals(first, retry)
    }

    @Test
    fun truncationDoesNotSplitUtf16SurrogatePairs() {
        val content = "x".repeat(14_999) + "😀"
        val evidence = AccessibilityCapturePolicy.create("Browser", "com.example.browser", content, 100L)
        assertEquals(14_999, evidence.content.length)
        assertFalse(evidence.content.last().isHighSurrogate())
        assertTrue(JSONObject(evidence.metadata).getBoolean("truncated"))
    }

    @Test
    fun rejectsMissingSourceIdentityOrEmptyContent() {
        assertThrows(IllegalArgumentException::class.java) {
            AccessibilityCapturePolicy.create("", "com.example.browser", "Visible text", 100L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AccessibilityCapturePolicy.create("Browser", "not a package", "Visible text", 100L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            AccessibilityCapturePolicy.create("Browser", "com.example.browser", "  ", 100L)
        }
    }

    @Test
    fun truncatesOversizedCaptureWithoutChangingItsEvidenceType() {
        val evidence = AccessibilityCapturePolicy.create("Browser", "com.example.browser", "x".repeat(30_000), 100L)
        assertEquals(15_000, evidence.content.length)
        assertEquals(AccessibilityCapturePolicy.KIND, evidence.kind)
        assertTrue(JSONObject(evidence.metadata).getString("contentDigest").isNotBlank())
        assertTrue(JSONObject(evidence.metadata).getBoolean("truncated"))
    }
}

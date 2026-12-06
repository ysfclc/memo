package app.memo.android.data

import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/**
 * Converts an explicit Android Accessibility capture into immutable source evidence.
 * It deliberately creates no EntityRecord, task, opportunity or inferred classification.
 */
object AccessibilityCapturePolicy {
    const val KIND = "ACCESSIBILITY_CAPTURE"
    private const val MAX_CONTENT_CHARS = 15_000

    fun create(
        sourceLabel: String,
        sourcePackage: String,
        content: String,
        capturedAt: Long
    ): EvidenceRecord {
        val label = sourceLabel.trim().take(120)
        val packageName = sourcePackage.trim().take(240)
        require(label.isNotBlank()) { "The source app label is missing." }
        val packageSegments = packageName.split('.')
        require(packageSegments.size >= 2 && packageSegments.all { segment ->
            segment.isNotEmpty() && segment.all { it.isLetterOrDigit() || it == '_' }
        }) { "The source app package is invalid." }
        require(content.isNotBlank()) { "The capture contains no accessible text." }
        require(capturedAt > 0L) { "The capture timestamp is invalid." }

        val end = minOf(content.length, MAX_CONTENT_CHARS)
        val safeEnd = if (
            end > 0 && end < content.length &&
            Character.isHighSurrogate(content[end - 1]) &&
            Character.isLowSurrogate(content[end])
        ) end - 1 else end
        val capturedContent = content.substring(0, safeEnd)
        val digest = sha256(capturedContent)
        val stableId = UUID.nameUUIDFromBytes(
            "memo-accessibility-capture|$packageName|$capturedAt|$digest".toByteArray(Charsets.UTF_8)
        ).toString()
        val metadata = JSONObject()
            .put("sourceType", "ANDROID_ACCESSIBILITY")
            .put("captureMethod", "ACCESSIBILITY_LABELS")
            .put("sourceLabel", label)
            .put("sourcePackage", packageName)
            .put("capturedAt", capturedAt)
            .put("contentDigest", digest)
            .put("truncated", capturedContent.length < content.length)
            .put("classification", "UNCLASSIFIED")
            .toString()

        return EvidenceRecord(
            id = stableId,
            title = "Capture from $label",
            sourceUrl = "",
            kind = KIND,
            content = capturedContent,
            summary = "",
            capturedAt = capturedAt,
            metadata = metadata
        )
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

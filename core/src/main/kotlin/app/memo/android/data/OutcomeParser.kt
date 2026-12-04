package app.memo.android.data

import org.json.JSONObject
import java.util.Locale

/** A bounded, source-checked proposal returned by the selected model. */
data class OutcomeProposal(
    val type: String,
    val title: String,
    val description: String,
    val properties: Map<String, String>,
    val evidence: String
)

/** A model row that was preserved for inspection but was not converted into a workspace entity. */
data class OutcomeTriageItem(
    val index: Int,
    val rawType: String,
    val title: String,
    val evidence: String,
    val reason: String,
    val rawCandidate: String
) {
    fun toEvidenceRecord(
        taskId: String,
        sourceConversationId: String = "",
        sourceEvidenceId: String = "",
        sourceUrl: String = "",
        sourceMessageId: String = ""
    ): EvidenceRecord {
        val metadata = JSONObject().apply {
            put("triageVersion", 1)
            put("triageKind", "REJECTED_ROW")
            put("candidateIndex", index)
            put("candidateType", rawType.take(64))
            put("reason", reason.take(500))
            put("sourceConversationId", sourceConversationId.take(128))
            put("sourceEvidenceId", sourceEvidenceId.take(128))
            put("sourceMessageId", sourceMessageId.take(128))
            put("requiresHumanReview", true)
        }
        val fallback = buildString {
            appendLine("Candidate type: $rawType")
            appendLine("Candidate title: $title")
            appendLine("Candidate evidence: $evidence")
            append("Reason: $reason")
        }
        val displayTitle = title.ifBlank { rawType.ifBlank { "Candidate ${index + 1}" } }
        return EvidenceRecord(
            taskId = taskId,
            title = "Needs classification · $displayTitle".take(240),
            sourceUrl = sourceUrl.take(2_048),
            kind = "CAPTURE_TRIAGE",
            content = rawCandidate.ifBlank { fallback }.take(15_000),
            summary = reason.take(1_000),
            metadata = metadata.toString()
        )
    }
}

/** Structured parse outcome: valid proposals and rejected rows are both retained explicitly. */
data class OutcomeParseResult(
    val proposals: List<OutcomeProposal>,
    val triage: List<OutcomeTriageItem>,
    val unprocessedCount: Int = 0
) {
    fun toEvidenceRecords(
        taskId: String,
        sourceConversationId: String = "",
        sourceEvidenceId: String = "",
        sourceUrl: String = "",
        unprocessedRawOutput: String = ""
    ): List<EvidenceRecord> = buildList {
        triage.forEach { item ->
            add(item.toEvidenceRecord(taskId, sourceConversationId, sourceEvidenceId, sourceUrl))
        }
        if (unprocessedCount > 0) {
            val boundedRawOutput = unprocessedRawOutput.take(14_000)
            add(
                EvidenceRecord(
                    taskId = taskId,
                    title = "Unprocessed capture candidates",
                    sourceUrl = sourceUrl.take(2_048),
                    kind = "CAPTURE_TRIAGE",
                    content = buildString {
                        appendLine("$unprocessedCount candidate row(s) were beyond the safe parser inspection limit.")
                        appendLine("Original model output (bounded to the workspace evidence limit):")
                        append(boundedRawOutput.ifBlank { "The original model output was unavailable to this preservation step." })
                    }.take(15_000),
                    summary = "Candidate rows were not evaluated because the parser reached its bounded processing limit.",
                    metadata = JSONObject().apply {
                        put("triageVersion", 1)
                        put("triageKind", "UNPROCESSED_OUTPUT")
                        put("unprocessedCount", unprocessedCount)
                        put("sourceConversationId", sourceConversationId.take(128))
                        put("sourceEvidenceId", sourceEvidenceId.take(128))
                        put("rawOutputIncluded", boundedRawOutput.isNotBlank())
                        put("rawOutputTruncated", unprocessedRawOutput.length > 14_000)
                        put("requiresHumanReview", true)
                    }.toString()
                )
            )
        }
    }

    /** Counts candidate rows that were not fully represented by the evidence records that fit. */
    fun unpreservedCandidateCount(savedEvidenceRecords: List<EvidenceRecord>): Int {
        val savedRejectedRows = savedEvidenceRecords.count { record ->
            runCatching { JSONObject(record.metadata).optString("triageKind") == "REJECTED_ROW" }.getOrDefault(false)
        }.coerceAtMost(triage.size)
        val unprocessedRecord = savedEvidenceRecords.firstOrNull { record ->
            runCatching { JSONObject(record.metadata).optString("triageKind") == "UNPROCESSED_OUTPUT" }.getOrDefault(false)
        }
        val unprocessedFullyPreserved = unprocessedCount == 0 || unprocessedRecord?.let { record ->
            runCatching {
                val metadata = JSONObject(record.metadata)
                metadata.optBoolean("rawOutputIncluded") && !metadata.optBoolean("rawOutputTruncated")
            }.getOrDefault(false)
        } == true
        return (triage.size - savedRejectedRows) +
            if (unprocessedCount > 0 && !unprocessedFullyPreserved) unprocessedCount else 0
    }
}

object OutcomeParser {
    /**
     * Compatibility helper for callers that intentionally need only valid proposals.
     * Production capture flows should use parseDetailed so rejected rows are not hidden.
     */
    fun parse(raw: String, sourceText: String, maxItems: Int = 20): List<OutcomeProposal> =
        parseDetailed(raw, sourceText, maxItems).proposals

    /**
     * Parses model output as untrusted data. Every inspected row is either a source-grounded,
     * schema-valid proposal or a bounded triage item with its original row and rejection reason.
     */
    fun parseDetailed(raw: String, sourceText: String, maxItems: Int = 20): OutcomeParseResult {
        require(maxItems in 1..50) { "Proposal limit must be between 1 and 50." }
        require(raw.length <= 32_000) { "Model output is too large to parse safely." }
        require(normalize(sourceText).isNotBlank()) { "The source conversation is empty." }

        val json = extractJson(raw)
        val root = JSONObject(json)
        val rows = root.optJSONArray("entities")
            ?: throw IllegalArgumentException("The model response did not contain an entities array.")
        val sourceNormalized = normalize(sourceText)
        val results = mutableListOf<OutcomeProposal>()
        val triage = mutableListOf<OutcomeTriageItem>()
        val seen = mutableSetOf<String>()
        val processLimit = maxItems * 3

        fun reject(index: Int, rawValue: String, reason: String, rawType: String = "", title: String = "", evidence: String = "") {
            triage += OutcomeTriageItem(
                index = index,
                rawType = rawType.take(64),
                title = title.take(240),
                evidence = evidence.take(2_000),
                reason = reason.take(500),
                rawCandidate = rawValue.take(4_000)
            )
        }

        for (index in 0 until minOf(rows.length(), processLimit)) {
            val value = rows.opt(index)
            val row = value as? JSONObject
            if (row == null) {
                reject(index, value?.toString().orEmpty(), "Candidate row is not a JSON object.")
                continue
            }

            val rawRow = row.toString()
            val rawTypeValue = row.opt("type")
            val rawTitleValue = row.opt("title")
            val rawDescriptionValue = row.opt("description")
            val rawEvidenceValue = row.opt("evidence")
            val rawType = (rawTypeValue as? String).orEmpty().trim()
            val title = (rawTitleValue as? String).orEmpty().trim()
            val description = (rawDescriptionValue as? String).orEmpty().trim()
            val evidence = (rawEvidenceValue as? String).orEmpty().trim()

            if (rawTypeValue !is String) {
                reject(index, rawRow, "Candidate type is missing or is not text.", rawType, title, evidence)
                continue
            }
            val type = EntityTypeRegistry.normalize(rawType)
            if (type == null) {
                reject(index, rawRow, "Unsupported entity type '$rawType'. It was not converted or guessed.", rawType, title, evidence)
                continue
            }
            if (!EntityTypeRegistry.isModelCreatable(type)) {
                reject(index, rawRow, "$type is not a model-creatable domain entity.", rawType, title, evidence)
                continue
            }
            if (rawTitleValue !is String || title.length !in 2..240) {
                reject(index, rawRow, "Candidate title must contain 2–240 characters.", rawType, title, evidence)
                continue
            }
            if (rawDescriptionValue != null && rawDescriptionValue !is String) {
                reject(index, rawRow, "Candidate description must be text.", rawType, title, evidence)
                continue
            }
            if (description.length > 12_000) {
                reject(index, rawRow, "Candidate description exceeds the 12,000-character limit.", rawType, title, evidence)
                continue
            }
            if (rawEvidenceValue !is String || evidence.length !in 8..2_000) {
                reject(index, rawRow, "Candidate needs a verbatim source excerpt of 8–2,000 characters.", rawType, title, evidence)
                continue
            }
            if (!sourceNormalized.contains(normalize(evidence))) {
                reject(index, rawRow, "Evidence excerpt does not occur in the supplied source.", rawType, title, evidence)
                continue
            }

            val properties = linkedMapOf<String, String>()
            val rawPropertiesValue = row.opt("properties")
            if (rawPropertiesValue != null && rawPropertiesValue !is JSONObject) {
                reject(index, rawRow, "Candidate properties must be a JSON object.", rawType, title, evidence)
                continue
            }
            val rawProperties = rawPropertiesValue as? JSONObject
            var invalidProperties = false
            if (rawProperties != null) {
                if (rawProperties.length() > 40) {
                    reject(index, rawRow, "Candidate contains more than 40 properties.", rawType, title, evidence)
                    continue
                }
                val keys = rawProperties.keys()
                while (keys.hasNext()) {
                    val key = keys.next().trim()
                    val propertyValue = rawProperties.opt(key)
                    if (!key.matches(Regex("[A-Za-z][A-Za-z0-9_.-]{0,79}")) || propertyValue !is String || propertyValue.length > 2_000) {
                        invalidProperties = true
                        break
                    }
                    if (propertyValue.isNotBlank()) properties[key] = propertyValue.trim()
                }
            }
            if (invalidProperties) {
                reject(index, rawRow, "Candidate contains an invalid property name or non-text/oversized property value.", rawType, title, evidence)
                continue
            }

            val schemaError = EntityTypeRegistry.validateModelProposal(type, title, description, properties)
            if (schemaError != null) {
                reject(index, rawRow, schemaError, rawType, title, evidence)
                continue
            }
            val duplicateKey = "$type|${title.lowercase(Locale.ROOT)}"
            if (!seen.add(duplicateKey)) {
                reject(index, rawRow, "Duplicate candidate in this extraction: $title.", rawType, title, evidence)
                continue
            }

            if (results.size >= maxItems) {
                reject(index, rawRow, "The extraction reached its $maxItems-proposal limit; this candidate was not saved.", rawType, title, evidence)
                continue
            }
            results += OutcomeProposal(
                type = type,
                title = title,
                description = description,
                properties = EntityTypeRegistry.canonicalizeProperties(type, properties),
                evidence = evidence
            )
        }

        return OutcomeParseResult(
            proposals = results,
            triage = triage,
            unprocessedCount = (rows.length() - processLimit).coerceAtLeast(0)
        )
    }

    fun sourceExcerptMatches(sourceText: String, excerpt: String): Boolean =
        normalize(sourceText).contains(normalize(excerpt)) && normalize(excerpt).isNotBlank()

    private fun extractJson(raw: String): String {
        val trimmed = raw.trim()
        val withoutFence = trimmed.replace(Regex("^\u0060\u0060\u0060(?:json)?\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*\u0060\u0060\u0060$"), "").trim()
        if (withoutFence.startsWith("{") && withoutFence.endsWith("}")) return withoutFence
        val start = withoutFence.indexOf('{')
        if (start < 0) throw IllegalArgumentException("No JSON object was found in the model response.")
        var depth = 0
        var inString = false
        var escaped = false
        for (index in start until withoutFence.length) {
            val char = withoutFence[index]
            if (inString) {
                if (escaped) escaped = false
                else if (char == '\\') escaped = true
                else if (char == '"') inString = false
            } else {
                when (char) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return withoutFence.substring(start, index + 1)
                    }
                }
            }
        }
        throw IllegalArgumentException("The model response contained incomplete JSON.")
    }

    private fun normalize(value: String): String =
        value.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
}

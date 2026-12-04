package app.memo.android.data

import java.util.Locale

/**
 * Canonical entity-type boundary for records created by Memo.
 *
 * Persisted EntityRecord.type remains a String so older workspace backups can be read without
 * rewriting or dropping historical types. New writes and model proposals must resolve here.
 */
enum class EntityTypeDefinition(
    val modelCreatable: Boolean,
    val applicationCreatable: Boolean = true
) {
    PROJECT(true),
    TASK(true),
    OPPORTUNITY(true),
    APPLICATION(true),
    PERSON(true),
    ORGANIZATION(true),
    DECISION(true),
    NOTE(true),
    // Legacy persisted types remain readable but are no longer valid new writes.
    KNOWLEDGE(false, applicationCreatable = false),
    ARTIFACT(false, applicationCreatable = false),
    SELF_MODEL_FACT(true),

    // Application-owned records. These are not model-selected domain entities.
    BROWSER_WORKFLOW(false),
    FRONTIER_RESPONSE(false),
    FRONTIER_CONSULTATION(false),
    CONSULTATION_SUMMARY(false),
    CONVERSATION(false, applicationCreatable = false)
}

object EntityTypeRegistry {
    private val definitions = EntityTypeDefinition.entries.associateBy { it.name }
    private val opportunityKinds = setOf("JOB", "COMMERCIAL")

    /** Returns a canonical registered name, or null for unknown/invalid values. */
    fun normalize(raw: String): String? {
        val candidate = raw.trim().uppercase(Locale.ROOT)
        if (!candidate.matches(Regex("[A-Z][A-Z0-9_]{1,63}"))) return null
        return candidate.takeIf(definitions::containsKey)
    }

    fun isKnown(raw: String): Boolean = normalize(raw) != null

    fun isModelCreatable(raw: String): Boolean =
        normalize(raw)?.let { definitions[it]?.modelCreatable } == true

    /** Store discriminator properties in one canonical form after validating their meaning. */
    fun canonicalizeProperties(type: String, properties: Map<String, String>): Map<String, String> {
        val canonicalType = normalize(type) ?: return properties
        if (canonicalType != "OPPORTUNITY") return properties
        val kind = properties["opportunityKind"] ?: return properties
        return properties + ("opportunityKind" to kind.trim().uppercase(Locale.ROOT))
    }

    /**
     * Validate a model-proposed domain record before it can enter the human-review queue.
     * This deliberately rejects internal record types and ambiguous opportunity subtypes.
     */
    fun validateModelProposal(
        type: String,
        title: String,
        description: String,
        properties: Map<String, String>
    ): String? = validate(type, title, description, properties, modelProposal = true)

    /** Validate a record created through an explicit application/user action. */
    fun validateApplicationCreation(
        type: String,
        title: String,
        description: String,
        properties: Map<String, String>
    ): String? = validate(type, title, description, properties, modelProposal = false)

    private fun validate(
        type: String,
        title: String,
        description: String,
        properties: Map<String, String>,
        modelProposal: Boolean
    ): String? {
        val canonicalType = normalize(type)
            ?: return "Unsupported entity type. Choose a type from Memo's registered entity catalogue."
        val definition = definitions[canonicalType]
            ?: return "Unsupported entity type. Choose a type from Memo's registered entity catalogue."
        if (modelProposal && !definition.modelCreatable) {
            return "$canonicalType is an application-owned record type and cannot be proposed by a model."
        }
        if (!modelProposal && !definition.applicationCreatable) {
            return "$canonicalType is created only by Memo's conversation lifecycle."
        }
        if (title.trim().length !in 2..240) return "Entity title must contain 2–240 characters."
        if (description.length > 12_000) return "Entity description exceeds the 12,000-character limit."
        if (properties.size > 40) return "An entity can contain at most 40 typed properties."
        properties.forEach { (key, value) ->
            if (!key.matches(Regex("[A-Za-z][A-Za-z0-9_.-]{0,79}"))) {
                return "Entity property names must be stable identifiers (letters, numbers, dot, underscore or hyphen)."
            }
            if (value.length > 2_000) return "Entity property '$key' exceeds the 2,000-character limit."
        }

        if (canonicalType == "OPPORTUNITY") {
            val kind = properties["opportunityKind"]?.trim()?.uppercase(Locale.ROOT)
            if (kind !in opportunityKinds) {
                return "An opportunity must declare opportunityKind as JOB or COMMERCIAL before it can be saved."
            }
        }
        return null
    }
}

package app.memo.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EntityTypeRegistryTest {
    @Test fun registeredDomainTypesAreModelCreatable() {
        listOf(
            "PROJECT", "TASK", "OPPORTUNITY", "APPLICATION", "PERSON",
            "ORGANIZATION", "DECISION", "NOTE", "SELF_MODEL_FACT"
        ).forEach { assertTrue("$it should be a registered model type", EntityTypeRegistry.isModelCreatable(it.lowercase())) }
    }

    @Test fun offerAndUnknownTypesAreNotSilentlyNormalized() {
        assertNull(EntityTypeRegistry.normalize("OFFER"))
        assertNull(EntityTypeRegistry.normalize("SALES_DEAL"))
        assertNull(EntityTypeRegistry.normalize("custom type"))
        assertFalse(EntityTypeRegistry.isModelCreatable("CONVERSATION"))
        assertFalse(EntityTypeRegistry.isModelCreatable("FRONTIER_RESPONSE"))
        assertFalse(EntityTypeRegistry.isModelCreatable("KNOWLEDGE"))
        assertFalse(EntityTypeRegistry.isModelCreatable("ARTIFACT"))
        assertNotNull(EntityTypeRegistry.validateApplicationCreation("KNOWLEDGE", "Legacy fact", "", emptyMap()))
        assertNotNull(EntityTypeRegistry.validateApplicationCreation("ARTIFACT", "Legacy artifact", "", emptyMap()))
    }

    @Test fun opportunityRequiresAnExplicitKind() {
        val missing = EntityTypeRegistry.validateModelProposal("OPPORTUNITY", "Backend role", "", emptyMap())
        assertNotNull(missing)
        assertTrue(missing!!.contains("opportunityKind"))

        assertNull(
            EntityTypeRegistry.validateModelProposal(
                "OPPORTUNITY",
                "Backend role",
                "A role at Example",
                mapOf("opportunityKind" to "JOB")
            )
        )
        assertNull(
            EntityTypeRegistry.validateModelProposal(
                "OPPORTUNITY",
                "Potential client",
                "A commercial lead",
                mapOf("opportunityKind" to "COMMERCIAL")
            )
        )
    }

    @Test fun opportunityDiscriminatorIsStoredCanonically() {
        val properties = EntityTypeRegistry.canonicalizeProperties(
            "opportunity",
            mapOf("opportunityKind" to " job ")
        )
        assertEquals("JOB", properties["opportunityKind"])
    }

    @Test fun invalidEntityFieldsAreRejectedAtBothCreationBoundaries() {
        assertNotNull(EntityTypeRegistry.validateApplicationCreation("PROJECT", " ", "", emptyMap()))
        assertNotNull(EntityTypeRegistry.validateApplicationCreation("PROJECT", "Valid title", "x".repeat(12_001), emptyMap()))
        assertNotNull(EntityTypeRegistry.validateModelProposal("PROJECT", "Valid title", "", mapOf("bad key" to "value")))
        assertNotNull(EntityTypeRegistry.validateModelProposal("PROJECT", "Valid title", "", mapOf("validKey" to "x".repeat(2_001))))
    }

    @Test fun modelCannotCreateApplicationOwnedRecords() {
        assertNotNull(EntityTypeRegistry.validateModelProposal("BROWSER_WORKFLOW", "Workflow", "", emptyMap()))
        assertNotNull(EntityTypeRegistry.validateModelProposal("CONVERSATION", "Chat", "", emptyMap()))
        assertNull(EntityTypeRegistry.validateApplicationCreation("BROWSER_WORKFLOW", "Workflow", "", emptyMap()))
        assertNotNull(EntityTypeRegistry.validateApplicationCreation("CONVERSATION", "Chat", "", emptyMap()))
    }

    @Test fun schemaEightBackupRoundTripsNewTypesAndPreservesLegacyUnknownTypes() {
        val snapshot = AppSnapshot(
            entities = listOf(
                EntityRecord(
                    type = "OPPORTUNITY",
                    title = "Backend role",
                    properties = mapOf("opportunityKind" to "JOB"),
                    reviewStatus = "PROPOSED"
                ),
                EntityRecord(type = "OFFER", title = "Legacy imported record")
            )
        )
        val restored = AppSnapshot.fromJson(snapshot.toJson())
        assertEquals(8, org.json.JSONObject(snapshot.toJson()).optInt("schemaVersion"))
        assertEquals("OPPORTUNITY", restored.entities.first().type)
        assertEquals("JOB", restored.entities.first().properties["opportunityKind"])
        assertEquals("OFFER", restored.entities.last().type)
    }
}

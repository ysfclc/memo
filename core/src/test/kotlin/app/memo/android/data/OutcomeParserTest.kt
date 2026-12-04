package app.memo.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Test

class OutcomeParserTest {
    @Test fun onlySourceGroundedProposalsAreReturned() {
        val source = "We decided to launch the Polish store in November. Yusuf will compare three suppliers by Friday."
        val raw = """```json
          {"entities":[
            {"type":"PROJECT","title":"Polish store launch","description":"Launch plan","evidence":"launch the Polish store in November"},
            {"type":"TASK","title":"Compare suppliers","description":"Compare three suppliers","evidence":"compare three suppliers by Friday"},
            {"type":"PERSON","title":"Invented person","description":"No evidence","evidence":"Alice owns all operations in perpetuity"}
          ]}
        ```"""
        val result = OutcomeParser.parse(raw, source)
        assertEquals(2, result.size)
        assertTrue(result.all { it.evidence.isNotBlank() })
    }

    @Test fun selfModelFactsRequireAnExactSourceExcerpt() {
        val source = "I managed 15 DACH partners at SALESmanago and built an outbound workflow in Airtable."
        val raw = """{"entities":[
          {"type":"SELF_MODEL_FACT","title":"Partner management","description":"Managed 15 DACH partners","properties":{"claimType":"experience"},"evidence":"15 DACH partners at SALESmanago"},
          {"type":"SELF_MODEL_FACT","title":"Invented revenue growth","description":"Claimed 300% growth","evidence":"grew revenue by 300%"}
        ]}"""
        val result = OutcomeParser.parse(raw, source)
        assertEquals(1, result.size)
        assertEquals("SELF_MODEL_FACT", result.single().type)
        assertTrue(result.single().evidence.isNotBlank())
    }

    @Test fun invalidTypesAndDuplicateNamesAreIgnoredByCompatibilityHelper() {
        val source = "Create an online store before December."
        val raw = """{"entities":[
          {"type":"EXECUTE_CODE","title":"Online store","evidence":"online store before December"},
          {"type":"PROJECT","title":"Online store","evidence":"online store before December"},
          {"type":"PROJECT","title":" online store ","evidence":"online store before December"}
        ]}"""
        assertEquals(1, OutcomeParser.parse(raw, source).size)
    }

    @Test fun unsupportedOfferAndInvalidRowsArePreservedForTriage() {
        val source = "The job offer arrived on Monday. We will compare three suppliers by Friday."
        val raw = """{"entities":[
          {"type":"OFFER","title":"Job offer","description":"A proposed offer record","evidence":"job offer arrived on Monday"},
          {"type":"TASK","title":"Compare suppliers","evidence":"compare three suppliers by Friday"},
          {"type":"TASK","title":"Missing evidence","evidence":"invented claim not in source"},
          "not-an-object"
        ]}"""
        val result = OutcomeParser.parseDetailed(raw, source)
        assertEquals(1, result.proposals.size)
        assertEquals(3, result.triage.size)
        assertTrue(result.triage.any { it.rawType == "OFFER" && it.reason.contains("Unsupported entity type") })
        assertTrue(result.triage.any { it.reason.contains("does not occur") })
        assertTrue(result.triage.any { it.reason.contains("not a JSON object") })
        assertTrue(result.triage.all { it.rawCandidate.isNotBlank() })
        assertEquals("CAPTURE_TRIAGE", result.triage.first().toEvidenceRecord("job-1").kind)
    }

    @Test fun opportunityMustDeclareJobOrCommercialKind() {
        val source = "A backend developer job is open at Example. The commercial lead is Acme."
        val missingKind = """{"entities":[
          {"type":"OPPORTUNITY","title":"Backend developer job","evidence":"backend developer job is open at Example"}
        ]}"""
        val invalidKind = """{"entities":[
          {"type":"OPPORTUNITY","title":"Backend developer job","properties":{"opportunityKind":"OFFER"},"evidence":"backend developer job is open at Example"}
        ]}"""
        val validJob = """{"entities":[
          {"type":"OPPORTUNITY","title":"Backend developer job","properties":{"opportunityKind":"JOB"},"evidence":"backend developer job is open at Example"}
        ]}"""
        assertEquals(0, OutcomeParser.parseDetailed(missingKind, source).proposals.size)
        assertEquals(0, OutcomeParser.parseDetailed(invalidKind, source).proposals.size)
        assertEquals("JOB", OutcomeParser.parseDetailed(validJob, source).proposals.single().properties["opportunityKind"])
    }

    @Test fun overLimitTriageRetainsOriginalBoundedModelOutput() {
        val rawOutput = """{"entities":[{"type":"OFFER","title":"A preserved unsupported row"}]}"""
        val result = OutcomeParseResult(
            proposals = emptyList(),
            triage = emptyList(),
            unprocessedCount = 1
        )
        val evidence = result.toEvidenceRecords(
            taskId = "job-1",
            unprocessedRawOutput = rawOutput
        ).single()
        val metadata = JSONObject(evidence.metadata)
        assertTrue(evidence.content.contains(rawOutput))
        assertTrue(metadata.optBoolean("rawOutputIncluded"))
        assertEquals(1, metadata.optInt("unprocessedCount"))
    }

    @Test fun unpreservedCandidateCountReflectsSavedRowsAndRawOutputCompleteness() {
        val result = OutcomeParseResult(
            proposals = emptyList(),
            triage = listOf(
                OutcomeTriageItem(0, "OFFER", "Unsupported offer", "source excerpt", "Unsupported type", """{"type":"OFFER"}""")
            ),
            unprocessedCount = 2
        )
        val completeEvidence = result.toEvidenceRecords(taskId = "job-1", unprocessedRawOutput = """{"entities":[]}""")
        assertEquals(0, result.unpreservedCandidateCount(completeEvidence))
        assertEquals(3, result.unpreservedCandidateCount(emptyList()))

        val truncatedEvidence = result.toEvidenceRecords(taskId = "job-1", unprocessedRawOutput = "x".repeat(15_000))
        assertEquals(2, result.unpreservedCandidateCount(truncatedEvidence))
    }

    @Test fun overLimitRawOutputHonorsEncryptedEvidenceContentLimit() {
        val rawOutput = "x".repeat(15_000)
        val evidence = OutcomeParseResult(
            proposals = emptyList(),
            triage = emptyList(),
            unprocessedCount = 1
        ).toEvidenceRecords(taskId = "job-1", unprocessedRawOutput = rawOutput).single()
        val metadata = JSONObject(evidence.metadata)
        assertTrue(evidence.content.length <= 15_000)
        assertTrue(metadata.optBoolean("rawOutputTruncated"))
    }

    @Test fun triageEvidenceRetainsExactConversationAndMessageProvenance() {
        val record = OutcomeTriageItem(
            index = 0,
            rawType = "OFFER",
            title = "Unsupported offer candidate",
            evidence = "The source message excerpt",
            reason = "Unsupported entity type.",
            rawCandidate = """{"type":"OFFER","title":"Unsupported offer candidate"}"""
        ).toEvidenceRecord(
            taskId = "",
            sourceConversationId = "conversation-1",
            sourceMessageId = "message-1"
        )
        val metadata = JSONObject(record.metadata)
        assertEquals("CAPTURE_TRIAGE", record.kind)
        assertEquals("conversation-1", metadata.optString("sourceConversationId"))
        assertEquals("message-1", metadata.optString("sourceMessageId"))
        assertTrue(metadata.optBoolean("requiresHumanReview"))
    }

    @Test fun opportunityKindIsCanonicalizedInParsedProposal() {
        val source = "A backend developer job is open at Example."
        val raw = """{"entities":[
          {"type":"OPPORTUNITY","title":"Backend developer job","properties":{"opportunityKind":" job "},"evidence":"backend developer job is open at Example"}
        ]}"""
        val result = OutcomeParser.parseDetailed(raw, source)
        assertEquals("JOB", result.proposals.single().properties["opportunityKind"])
    }

    @Test fun processingLimitIsReportedInsteadOfSilentlyDiscardingRows() {
        val source = "This source contains a candidate."
        val rows = (1..7).joinToString(",") { """{"type":"PROJECT","title":"Candidate $it","evidence":"candidate"}""" }
        val result = OutcomeParser.parseDetailed("""{"entities":[$rows]}""", source, maxItems = 2)
        assertEquals(2, result.proposals.size)
        assertEquals(4, result.triage.size)
        assertEquals(1, result.unprocessedCount)
    }
}

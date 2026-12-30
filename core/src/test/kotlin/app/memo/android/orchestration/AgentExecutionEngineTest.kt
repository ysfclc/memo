package app.memo.android.orchestration

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentExecutionEngineTest {
    private val schema = """{"type":"object","properties":{"query":{"type":"string","minLength":1,"maxLength":120}},"required":["query"],"additionalProperties":false}"""

    private fun verifiedTestResult(result: AgentToolResult, description: String) = AgentToolPostconditionVerification(
        verified = result.status == AgentToolStatus.SUCCEEDED && result.output.isNotBlank(),
        description = description,
        evidenceReference = result.evidenceReference
    )

    @Test
    fun modelChoosesToolThenUsesObservedResultBeforeFinalAnswer() = runBlocking {
        val prompts = mutableListOf<String>()
        val modelResponses = ArrayDeque(
            listOf(
                """{"type":"tool_call","tool":"workspace.search","arguments":{"query":"vendor list"}}""",
                """{"type":"final","content":"I found three matching records."}"""
            )
        )
        val model = AgentModelProvider { _, prompt ->
            prompts += prompt
            modelResponses.removeFirst()
        }
        var invocations = 0
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition("workspace.search", "Search saved records.", schema)
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                invocations++
                assertEquals("vendor list", arguments.getString("query"))
                assertTrue(invocation.idempotencyKey.isNotBlank())
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Three records with source IDs.", "Found three records.", "evidence:123")
            }
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult) =
                verifiedTestResult(result, "The search output and evidence reference were checked by the test adapter.")
        }
        val events = mutableListOf<AgentExecutionEvent>()
        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Find vendor records") { events += it }

        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertEquals("I found three matching records.", result.finalMessage)
        assertEquals(2, result.modelCalls)
        assertEquals(1, result.toolCalls)
        assertEquals(1, result.successfulToolCalls)
        assertEquals(1, invocations)
        assertTrue(prompts.last().contains("Three records with source IDs."))
        assertEquals("evidence:123", events.first { it.type == AgentExecutionEventType.TOOL_FINISHED }.evidenceReference)
        assertEquals(1, events.first { it.type == AgentExecutionEventType.TOOL_FINISHED }.toolVersion)
        assertEquals(
            listOf(AgentExecutionEventType.RUN_STARTED, AgentExecutionEventType.TOOL_STARTED, AgentExecutionEventType.TOOL_FINISHED, AgentExecutionEventType.RUN_FINISHED),
            events.map { it.type }
        )
    }

    @Test
    fun callerSuppliedRunIdIsUsedForAllLifecycleEvents() = runBlocking {
        val events = mutableListOf<AgentExecutionEvent>()
        val result = AgentExecutionEngine(
            AgentModelProvider { _, _ -> """{"type":"final","content":"Done"}""" },
            emptyList()
        ).executeWithRunId(
            executionRunId = "stable-run-id-123",
            goal = "Give a direct answer",
            onEvent = { events += it }
        )
        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertTrue(events.isNotEmpty())
        assertTrue(events.all { it.runId == "stable-run-id-123" })
    }

    @Test
    fun unknownCapabilityIsBlockedWithoutRetryOrExecution() = runBlocking {
        var calls = 0
        val events = mutableListOf<AgentExecutionEvent>()
        val model = AgentModelProvider { _, _ ->
            calls++
            """{"type":"tool_call","tool":"device.shell","arguments":{"query":"anything"}}"""
        }
        val result = AgentExecutionEngine(model, emptyList()).execute("Do something") { events += it }

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertEquals(1, calls)
        assertEquals(0, result.toolCalls)
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_BLOCKED && it.status == "NO_CAPABILITIES" })
        assertFalse(events.any { it.type == AgentExecutionEventType.RUN_FINISHED })
    }

    @Test
    fun schemaRejectsUnknownFieldsAndOversizedStrings() {
        val extraField = AgentToolSchemaValidator.validate(schema, JSONObject("""{"query":"ok","shell":"rm -rf"}"""))
        val longField = AgentToolSchemaValidator.validate(schema, JSONObject("""{"query":"xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"}"""))

        assertTrue(extraField?.contains("Unexpected field") == true)
        assertTrue(longField?.contains("maximum length") == true)
        assertFalse(AgentToolSchemaValidator.validate(schema, JSONObject("""{"query":"ok"}""")) != null)
    }

    @Test
    fun externalOrDestructiveCapabilityPausesBeforeInvocation() = runBlocking {
        var executed = false
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "browser.submit_prompt",
                "Submit an external form.",
                schema,
                executionClass = AgentToolExecutionClass.EXTERNAL_WRITE,
                requiresUserApproval = true,
                runtimeId = "runtime.browser"
            )
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                executed = true
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "sent")
            }
        }
        val model = AgentModelProvider { _, _ ->
            """{"type":"tool_call","tool":"browser.submit_prompt","arguments":{"query":"send now"}}"""
        }
        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Submit the form")

        assertEquals(AgentRunStatus.NEEDS_REVIEW, result.status)
        assertFalse(executed)
        assertEquals(0, result.toolCalls)
    }

    @Test
    fun approvedExternalCapabilityRunsOnlyAfterExactApprovalGrant() = runBlocking {
        val envelope = AgentApprovalEnvelope(
            runtimeId = "runtime.browser",
            capabilityId = "browser.submit_prompt",
            destination = "https://chat.example.com/",
            title = "Send reviewed prompt",
            payload = "Summarize the current report.",
            risk = "EXTERNAL_WRITE"
        )
        var approvedExecutionCount = 0
        var ordinaryExecutionCount = 0
        var approvalRequest: AgentApprovalRequest? = null
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                id = "browser.submit_prompt",
                description = "Send an exact reviewed prompt to the current page.",
                inputSchemaJson = schema,
                executionClass = AgentToolExecutionClass.EXTERNAL_WRITE,
                requiresUserApproval = true,
                runtimeId = "runtime.browser"
            )
            override fun isAvailable() = true
            override fun approvalEnvelope(arguments: JSONObject) = envelope
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                ordinaryExecutionCount++
                return AgentToolResult(AgentToolStatus.FAILED, "The unapproved invoke path must not run.")
            }
            override suspend fun invokeApproved(
                arguments: JSONObject,
                invocation: AgentToolInvocation,
                grant: AgentApprovalGrant
            ): AgentToolResult {
                assertEquals("action-1", grant.actionId)
                assertEquals("sha256-exact-envelope", grant.contentHash)
                assertEquals("send now", arguments.getString("query"))
                approvedExecutionCount++
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "The visible conversation confirms the prompt.", evidenceReference = "evidence:prompt-1")
            }
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult) =
                verifiedTestResult(result, "The test observed the approved prompt response and exact evidence reference.")
        }
        val events = mutableListOf<AgentExecutionEvent>()
        val responses = ArrayDeque(
            listOf(
                """{"type":"tool_call","tool":"browser.submit_prompt","arguments":{"query":"send now"}}""",
                """{"type":"final","content":"The prompt was submitted and verified."}"""
            )
        )
        val engine = AgentExecutionEngine(AgentModelProvider { _, _ -> responses.removeFirst() }, listOf(adapter))
        val result = engine.execute(
            "Submit the approved prompt",
            onApprovalRequired = { request ->
                approvalRequest = request
                AgentApprovalGrant("action-1", "sha256-exact-envelope")
            },
            onEvent = { events += it }
        )

        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertEquals(envelope, approvalRequest?.envelope)
        assertEquals(1, approvedExecutionCount)
        assertEquals(0, ordinaryExecutionCount)
        assertEquals(1, result.toolCalls)
        assertEquals(1, result.successfulToolCalls)
        assertTrue(events.map { it.type }.containsAll(listOf(
            AgentExecutionEventType.TOOL_APPROVAL_REQUESTED,
            AgentExecutionEventType.TOOL_APPROVAL_GRANTED,
            AgentExecutionEventType.TOOL_STARTED,
            AgentExecutionEventType.TOOL_FINISHED
        )))
    }

    @Test
    fun rejectedExternalApprovalNeverInvokesCapability() = runBlocking {
        var invoked = false
        var asked = false
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                id = "browser.submit_prompt",
                description = "Send an exact reviewed prompt.",
                inputSchemaJson = schema,
                executionClass = AgentToolExecutionClass.EXTERNAL_WRITE,
                requiresUserApproval = true,
                runtimeId = "runtime.browser"
            )
            override fun isAvailable() = true
            override fun approvalEnvelope(arguments: JSONObject) = AgentApprovalEnvelope(
                "runtime.browser", "browser.submit_prompt", "https://chat.example.com/",
                "Send reviewed prompt", arguments.getString("query")
            )
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                invoked = true
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "must not run")
            }
            override suspend fun invokeApproved(arguments: JSONObject, invocation: AgentToolInvocation, grant: AgentApprovalGrant): AgentToolResult {
                invoked = true
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "must not run")
            }
        }
        val model = AgentModelProvider { _, _ ->
            """{"type":"tool_call","tool":"browser.submit_prompt","arguments":{"query":"send now"}}"""
        }
        val events = mutableListOf<AgentExecutionEvent>()
        val result = AgentExecutionEngine(model, listOf(adapter)).execute(
            "Submit the prompt",
            onApprovalRequired = { asked = true; null },
            onEvent = { events += it }
        )

        assertTrue(asked)
        assertFalse(invoked)
        assertEquals(AgentRunStatus.NEEDS_REVIEW, result.status)
        assertEquals(0, result.toolCalls)
        assertTrue(events.any { it.type == AgentExecutionEventType.TOOL_APPROVAL_REJECTED })
    }

    @Test
    fun mismatchedApprovalEnvelopeCannotReachHumanApprovalHandler() = runBlocking {
        var approvalUiOpened = false
        var invoked = false
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                id = "browser.submit_prompt",
                description = "Send an exact reviewed prompt.",
                inputSchemaJson = schema,
                executionClass = AgentToolExecutionClass.EXTERNAL_WRITE,
                requiresUserApproval = true,
                runtimeId = "runtime.browser"
            )
            override fun isAvailable() = true
            override fun approvalEnvelope(arguments: JSONObject) = AgentApprovalEnvelope(
                "runtime.other", "browser.submit_prompt", "https://chat.example.com/",
                "Send reviewed prompt", arguments.getString("query")
            )
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                invoked = true
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "must not run")
            }
        }
        val model = AgentModelProvider { _, _ ->
            """{"type":"tool_call","tool":"browser.submit_prompt","arguments":{"query":"send now"}}"""
        }
        val result = AgentExecutionEngine(model, listOf(adapter)).execute(
            "Submit the prompt",
            onApprovalRequired = { approvalUiOpened = true; AgentApprovalGrant("action-1", "hash") }
        )

        assertEquals(AgentRunStatus.NEEDS_REVIEW, result.status)
        assertFalse(approvalUiOpened)
        assertFalse(invoked)
        assertEquals(0, result.toolCalls)
    }

    @Test
    fun localWriteExceptionPausesForReviewAndNeverBlindlyRetries() = runBlocking {
        var modelCalls = 0
        var toolCalls = 0
        val model = AgentModelProvider { _, _ ->
            modelCalls++
            """{"type":"tool_call","tool":"workspace.save_note","arguments":{"query":"save"}}"""
        }
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "workspace.save_note",
                "Save a private workspace item.",
                schema,
                executionClass = AgentToolExecutionClass.LOCAL_WRITE
            )
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                toolCalls++
                error("Vault write may have completed before the storage layer failed.")
            }
        }

        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Save this")
        assertEquals(AgentRunStatus.NEEDS_REVIEW, result.status)
        assertEquals(1, modelCalls)
        assertEquals(1, toolCalls)
    }

    @Test
    fun jsonWithoutProtocolTypeIsNotMistakenForAnAction() = runBlocking {
        val model = AgentModelProvider { _, _ -> """{"answer":"ordinary text"}""" }
        val result = AgentExecutionEngine(model, emptyList()).execute("Explain JSON")
        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertEquals("""{"answer":"ordinary text"}""", result.finalMessage)
        assertEquals(0, result.toolCalls)
    }

    @Test
    fun compoundGoalsAreDirectedToTheDurableWorkPlanCapability() = runBlocking {
        var capturedSystemPrompt = ""
        val engine = AgentExecutionEngine(
            model = AgentModelProvider { systemPrompt, _ ->
                capturedSystemPrompt = systemPrompt
                """{"type":"final","content":"I can help with that."}"""
            },
            adapters = emptyList()
        )

        val result = engine.execute("Plan a multi-step project with milestones.")

        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertTrue(capturedSystemPrompt.contains("workspace.create_work_plan"))
        assertTrue(capturedSystemPrompt.contains("saves a DRAFT only"))
    }

    @Test
    fun plainTextModelResponseStillWorksAsDirectAnswer() = runBlocking {
        val model = AgentModelProvider { _, _ -> "Hello. What would you like to accomplish?" }
        val result = AgentExecutionEngine(model, emptyList()).execute("Hello")

        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertEquals("Hello. What would you like to accomplish?", result.finalMessage)
    }

    @Test
    fun capabilitiesAreRediscoveredAfterEachSuccessfulStep() = runBlocking {
        var pageReady = false
        val systemPrompts = mutableListOf<String>()
        val responses = ArrayDeque(
            listOf(
                """{"type":"tool_call","tool":"browser.navigate_https","arguments":{"url":"https://example.com/"}}""",
                """{"type":"tool_call","tool":"browser.capture_evidence","arguments":{}}""",
                """{"type":"final","content":"I opened the supplied page and saved its evidence."}"""
            )
        )
        val navigate = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                id = "browser.navigate_https",
                description = "Open the HTTPS URL supplied by the user.",
                inputSchemaJson = """{"type":"object","properties":{"url":{"type":"string","minLength":8,"maxLength":2048}},"required":["url"],"additionalProperties":false}""",
                runtimeId = "runtime.browser"
            )
            override fun isAvailable() = !pageReady
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                assertEquals("https://example.com/", arguments.getString("url"))
                pageReady = true
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Visible page loaded.", "Opened example.com.", "browser.navigation:example.com")
            }
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult) =
                verifiedTestResult(result, "The test confirms the visible page navigation state.")
        }
        val capture = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                id = "browser.capture_evidence",
                description = "Capture the currently visible page into encrypted Memo evidence.",
                inputSchemaJson = """{"type":"object","properties":{},"required":[],"additionalProperties":false}""",
                executionClass = AgentToolExecutionClass.LOCAL_WRITE,
                runtimeId = "runtime.browser"
            )
            override fun isAvailable() = pageReady
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult =
                AgentToolResult(AgentToolStatus.SUCCEEDED, "Page text and source URL saved.", "Evidence saved.", "evidence:web-1")
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult) =
                verifiedTestResult(result, "The test confirms page evidence was saved under the returned ID.")
        }
        val model = AgentModelProvider { systemPrompt, _ ->
            systemPrompts += systemPrompt
            responses.removeFirst()
        }

        val result = AgentExecutionEngine(model, listOf(navigate, capture))
            .execute("Open and inspect https://example.com/")

        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertEquals(2, result.toolCalls)
        val firstPrompt = systemPrompts.first()
        val unavailableSection = firstPrompt
            .substringAfter("REGISTERED BUT CURRENTLY UNAVAILABLE CAPABILITIES")
            .substringBefore("ACTUALLY CALLABLE CAPABILITIES")
        val callableSection = firstPrompt.substringAfter("ACTUALLY CALLABLE CAPABILITIES")
        assertTrue(unavailableSection.contains("browser.capture_evidence"))
        assertFalse(callableSection.contains("browser.capture_evidence"))
        assertTrue(systemPrompts[1].contains("browser.capture_evidence"))
        assertTrue(systemPrompts[2].contains("browser.capture_evidence"))
    }

    @Test
    fun successfulReadOnlyResultWithoutVerifierFailsAndAllowsReplanning() = runBlocking {
        var modelCalls = 0
        val responses = ArrayDeque(
            listOf(
                """{"type":"tool_call","tool":"workspace.search","arguments":{"query":"records"}}""",
                """{"type":"final","content":"I can answer without claiming that the unverified search succeeded."}"""
            )
        )
        val model = AgentModelProvider { _, _ -> modelCalls++; responses.removeFirst() }
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition("workspace.search", "Search saved records.", schema)
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation) =
                AgentToolResult(AgentToolStatus.SUCCEEDED, "A result was returned.")
        }
        val events = mutableListOf<AgentExecutionEvent>()
        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Search records") { events += it }

        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertEquals(2, modelCalls)
        assertEquals(1, result.toolCalls)
        assertEquals(0, result.successfulToolCalls)
        assertTrue(events.any { it.type == AgentExecutionEventType.TOOL_FAILED && it.status == AgentToolStatus.FAILED.name })
        assertTrue(events.none { it.type == AgentExecutionEventType.TOOL_FINISHED })
    }

    @Test
    fun localWriteWithoutPostconditionVerifierStopsForReview() = runBlocking {
        var modelCalls = 0
        val model = AgentModelProvider { _, _ ->
            modelCalls++
            """{"type":"tool_call","tool":"workspace.save_note","arguments":{"query":"unused"}}"""
        }
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "workspace.save_note", "Save a local note.", schema,
                executionClass = AgentToolExecutionClass.LOCAL_WRITE
            )
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation) =
                AgentToolResult(AgentToolStatus.SUCCEEDED, "Saved note.", evidenceReference = "evidence:note-1")
        }
        val events = mutableListOf<AgentExecutionEvent>()
        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Save a note") { events += it }

        assertEquals(AgentRunStatus.NEEDS_REVIEW, result.status)
        assertEquals(1, modelCalls)
        assertEquals(1, result.toolCalls)
        assertEquals(0, result.successfulToolCalls)
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_NEEDS_REVIEW })
        assertTrue(result.finalMessage.contains("Review"))
    }

    @Test
    fun cancellationDuringLocalWriteInvocationRequiresReview() = runBlocking {
        var modelCalls = 0
        var invocations = 0
        val invocationStarted = CompletableDeferred<Unit>()
        val events = mutableListOf<AgentExecutionEvent>()
        val model = AgentModelProvider { _, _ ->
            modelCalls++
            """{"type":"tool_call","tool":"workspace.save_note","arguments":{"query":"save"}}"""
        }
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "workspace.save_note", "Save a local note.", schema,
                executionClass = AgentToolExecutionClass.LOCAL_WRITE
            )
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                invocations++
                invocationStarted.complete(Unit)
                awaitCancellation()
            }
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult): AgentToolPostconditionVerification =
                error("Verification must not run after an interrupted write invocation.")
        }
        val job = launch { AgentExecutionEngine(model, listOf(adapter)).execute("Save a note") { events += it } }
        invocationStarted.await()
        job.cancelAndJoin()

        assertEquals(1, modelCalls)
        assertEquals(1, invocations)
        assertTrue(events.any { it.type == AgentExecutionEventType.TOOL_FAILED && it.status == AgentToolStatus.NEEDS_REVIEW.name })
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_NEEDS_REVIEW })
        assertFalse(events.any { it.type == AgentExecutionEventType.RUN_CANCELLED })
    }

    @Test
    fun cancellationDuringLocalWriteVerificationRequiresReview() = runBlocking {
        var modelCalls = 0
        var invocations = 0
        val verificationStarted = CompletableDeferred<Unit>()
        val events = mutableListOf<AgentExecutionEvent>()
        val model = AgentModelProvider { _, _ ->
            modelCalls++
            """{"type":"tool_call","tool":"workspace.save_note","arguments":{"query":"save"}}"""
        }
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "workspace.save_note", "Save a local note.", schema,
                executionClass = AgentToolExecutionClass.LOCAL_WRITE
            )
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                invocations++
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Saved note.", evidenceReference = "evidence:note-1")
            }
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult): AgentToolPostconditionVerification {
                verificationStarted.complete(Unit)
                awaitCancellation()
            }
        }
        val job = launch { AgentExecutionEngine(model, listOf(adapter)).execute("Save a note") { events += it } }
        verificationStarted.await()
        job.cancelAndJoin()

        assertEquals(1, modelCalls)
        assertEquals(1, invocations)
        assertTrue(events.any { it.type == AgentExecutionEventType.TOOL_FAILED && it.status == AgentToolStatus.NEEDS_REVIEW.name && it.evidenceReference == "evidence:note-1" })
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_NEEDS_REVIEW && it.evidenceReference == "evidence:note-1" })
        assertFalse(events.any { it.type == AgentExecutionEventType.RUN_CANCELLED })
    }

    @Test
    fun failedWriteAdapterStopsForReviewInsteadOfReplanning() = runBlocking {
        var modelCalls = 0
        var invocations = 0
        val model = AgentModelProvider { _, _ ->
            modelCalls++
            """{"type":"tool_call","tool":"workspace.save_note","arguments":{"query":"save"}}"""
        }
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "workspace.save_note", "Save a local note.", schema,
                executionClass = AgentToolExecutionClass.LOCAL_WRITE
            )
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                invocations++
                return AgentToolResult(AgentToolStatus.FAILED, "The adapter reported failure.")
            }
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult): AgentToolPostconditionVerification =
                error("A failed write adapter result cannot be accepted without review.")
        }
        val events = mutableListOf<AgentExecutionEvent>()
        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Save a note") { events += it }

        assertEquals(AgentRunStatus.NEEDS_REVIEW, result.status)
        assertEquals(1, modelCalls)
        assertEquals(1, invocations)
        assertEquals(0, result.successfulToolCalls)
        assertTrue(events.any { it.type == AgentExecutionEventType.TOOL_FAILED && it.status == AgentToolStatus.NEEDS_REVIEW.name })
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_NEEDS_REVIEW })
    }

    @Test
    fun writePostconditionMustMatchReturnedEvidenceReference() = runBlocking {
        var modelCalls = 0
        val model = AgentModelProvider { _, _ ->
            modelCalls++
            """{"type":"tool_call","tool":"workspace.save_note","arguments":{"query":"unused"}}"""
        }
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "workspace.save_note", "Save a local note.", schema,
                executionClass = AgentToolExecutionClass.LOCAL_WRITE
            )
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation) =
                AgentToolResult(AgentToolStatus.SUCCEEDED, "Saved note.", evidenceReference = "evidence:note-1")
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult) =
                AgentToolPostconditionVerification(true, "The note was checked after saving.", "evidence:note-2")
        }
        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Save a note")

        assertEquals(AgentRunStatus.NEEDS_REVIEW, result.status)
        assertEquals(1, modelCalls)
        assertEquals(0, result.successfulToolCalls)
        assertTrue(result.finalMessage.contains("Review"))
    }

    @Test
    fun eventPersistenceFailureAfterToolExecutionStopsRunForReview() = runBlocking {
        var modelCalls = 0
        var capabilityCalls = 0
        val model = AgentModelProvider { _, _ ->
            modelCalls++
            if (modelCalls == 1) {
                """{"type":"tool_call","tool":"workspace.search","arguments":{"query":"records"}}"""
            } else {
                """{"type":"final","content":"Finished"}"""
            }
        }
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition("workspace.search", "Search saved records.", schema)
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                capabilityCalls++
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Search result returned.")
            }
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult) =
                verifiedTestResult(result, "The test confirms the search result was observed.")
        }
        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Search records") { event ->
            if (event.type == AgentExecutionEventType.TOOL_FINISHED) error("event store unavailable")
        }

        assertEquals(AgentRunStatus.NEEDS_REVIEW, result.status)
        assertEquals(1, modelCalls)
        assertEquals(1, capabilityCalls)
        assertEquals(1, result.toolCalls)
        assertTrue(result.finalMessage.contains("review the action outcome"))
    }



    @Test
    fun unknownCapabilityIsBlockedBeforeAnyActionStarts() = runBlocking {
        var invocations = 0
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition("workspace.save_note", "Save a private note.", schema, executionClass = AgentToolExecutionClass.LOCAL_WRITE)
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                invocations++
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Saved.")
            }
        }
        val events = mutableListOf<AgentExecutionEvent>()
        val model = AgentModelProvider { _, _ -> """{"type":"tool_call","tool":"android.open_app","arguments":{"query":"Settings"}}""" }

        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Open Android Settings") { events += it }

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertEquals(0, invocations)
        assertEquals(0, result.toolCalls)
        assertTrue(result.finalMessage.contains("android.open_app"))
        assertTrue(result.finalMessage.contains("Not executed:"))
        assertTrue(result.finalMessage.contains("Next action:"))
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_BLOCKED && it.status == "UNKNOWN_CAPABILITY" })
        assertFalse(events.any { it.type == AgentExecutionEventType.RUN_FINISHED })
    }

    @Test
    fun registeredButUnavailableCapabilityIsDistinctFromUnknown() = runBlocking {
        var invocations = 0
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition("workspace.save_note", "Save a private note.", schema, executionClass = AgentToolExecutionClass.LOCAL_WRITE)
            override fun isAvailable() = false
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                invocations++
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Saved.")
            }
        }
        val events = mutableListOf<AgentExecutionEvent>()
        val model = AgentModelProvider { _, _ -> """{"type":"tool_call","tool":"workspace.save_note","arguments":{"query":"save"}}""" }

        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Save a note") { events += it }

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertEquals(0, invocations)
        assertEquals(0, result.toolCalls)
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_BLOCKED && it.status == "CAPABILITY_UNAVAILABLE" })
        assertTrue(result.finalMessage.contains("Next action:"))
    }

    @Test
    fun emptyCapabilitySetUsesFirstClassBlockedProtocol() = runBlocking {
        val model = AgentModelProvider { systemPrompt, _ ->
            assertTrue(systemPrompt.contains("None are currently available"))
            """{"type":"blocked","capability":"android.open_app","reason":"Memo cannot operate Android apps in this release.","next_action":"Open the app manually or choose a supported Talk action."}"""
        }
        val events = mutableListOf<AgentExecutionEvent>()

        val result = AgentExecutionEngine(model, emptyList()).execute("Open Android Settings") { events += it }

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertEquals(0, result.toolCalls)
        assertTrue(result.finalMessage.contains("Open the app manually"))
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_BLOCKED && it.status == "NO_CAPABILITIES" })
        assertFalse(events.any { it.type == AgentExecutionEventType.RUN_FINISHED })
    }

    @Test
    fun plainCapabilityRefusalCannotBeRecordedAsSuccessfulFinish() = runBlocking {
        val model = AgentModelProvider { _, _ -> "I cannot open Android apps or change their settings in this release." }
        val events = mutableListOf<AgentExecutionEvent>()

        val result = AgentExecutionEngine(model, emptyList()).execute("Open Android Settings") { events += it }

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertTrue(result.finalMessage.contains("Not executed:"))
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_BLOCKED })
        assertFalse(events.any { it.type == AgentExecutionEventType.RUN_FINISHED })
    }

    @Test
    fun researchThenSavePrivateNoteFinishesOnlyAfterVerifiedWrites() = runBlocking {
        var searches = 0
        var saves = 0
        val responses = ArrayDeque(listOf(
            """{"type":"tool_call","tool":"workspace.search","arguments":{"query":"supplier research"}}""",
            """{"type":"tool_call","tool":"workspace.save_note","arguments":{"title":"Supplier research","content":"Verified findings and source references."}}""",
            """{"type":"final","content":"I researched the saved workspace sources and saved a private note with the findings."}"""
        ))
        val searchAdapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition("workspace.search", "Search permitted local research and saved evidence.", schema)
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                searches++
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Supplier A is listed in the saved source set.", evidenceReference = "evidence:source-1")
            }
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult) =
                verifiedTestResult(result, "The permitted research result and evidence reference were recomputed.")
        }
        val noteSchema = """{"type":"object","properties":{"title":{"type":"string","minLength":1,"maxLength":120},"content":{"type":"string","minLength":1,"maxLength":12000}},"required":["title","content"],"additionalProperties":false}"""
        val noteAdapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition("workspace.save_note", "Save a private editable note in the encrypted workspace.", noteSchema, executionClass = AgentToolExecutionClass.LOCAL_WRITE)
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                saves++
                assertEquals("Supplier research", arguments.getString("title"))
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Private note saved.", evidenceReference = "evidence:note-1")
            }
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult) =
                verifiedTestResult(result, "The note content and evidence reference were read back.")
        }
        val events = mutableListOf<AgentExecutionEvent>()

        val result = AgentExecutionEngine(
            AgentModelProvider { _, _ -> responses.removeFirst() },
            listOf(searchAdapter, noteAdapter)
        ).execute("Research supplier records and save a private note") { events += it }

        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertEquals(1, searches)
        assertEquals(1, saves)
        assertEquals(2, result.successfulToolCalls)
        assertEquals(2, events.count { it.type == AgentExecutionEventType.TOOL_FINISHED })
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_FINISHED })
    }

    @Test
    fun modelDeclaredBlockedUnknownCapabilityIsClassifiedAsUnknown() = runBlocking {
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition("workspace.save_note", "Save a private note.", schema, executionClass = AgentToolExecutionClass.LOCAL_WRITE)
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation) =
                AgentToolResult(AgentToolStatus.SUCCEEDED, "Saved.")
        }
        val model = AgentModelProvider { _, _ ->
            """{"type":"blocked","capability":"android.open_app","reason":"Cannot open Android Settings.","next_action":"Use a supported Talk action."}"""
        }
        val events = mutableListOf<AgentExecutionEvent>()

        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Open Android Settings") { events += it }

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_BLOCKED && it.status == "UNKNOWN_CAPABILITY" })
        assertTrue(result.finalMessage.contains("does not implement the requested capability"))
        assertTrue(result.finalMessage.contains("Not executed:"))
    }

    @Test
    fun modelDeclaredBlockedUnavailableCapabilityIsClassifiedAsUnavailable() = runBlocking {
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition("workspace.save_note", "Save a private note.", schema, executionClass = AgentToolExecutionClass.LOCAL_WRITE)
            override fun isAvailable() = false
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation) =
                AgentToolResult(AgentToolStatus.SUCCEEDED, "Saved.")
        }
        val model = AgentModelProvider { systemPrompt, _ ->
            assertTrue(systemPrompt.contains("REGISTERED BUT CURRENTLY UNAVAILABLE CAPABILITIES"))
            assertTrue(systemPrompt.contains("workspace.save_note"))
            """{"type":"blocked","capability":"workspace.save_note","reason":"The workspace cannot be written.","next_action":"Try later."}"""
        }
        val events = mutableListOf<AgentExecutionEvent>()

        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Save a private note") { events += it }

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_BLOCKED && it.status == "CAPABILITY_UNAVAILABLE" })
        assertTrue(result.finalMessage.contains("registered, but its runtime is not ready"))
        assertTrue(result.finalMessage.contains("Unlock the encrypted workspace"))
    }

    @Test
    fun blockedReadCannotBecomeFinished() = runBlocking {
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition("workspace.search", "Search saved records.", schema)
            override fun isAvailable() = true
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation) =
                AgentToolResult(AgentToolStatus.BLOCKED, "Workspace is locked.", "Workspace is locked.")
        }
        val events = mutableListOf<AgentExecutionEvent>()
        val model = AgentModelProvider { _, _ ->
            """{"type":"tool_call","tool":"workspace.search","arguments":{"query":"notes"}}"""
        }
        val result = AgentExecutionEngine(model, listOf(adapter)).execute("Search notes") { events += it }
        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertTrue(result.finalMessage.contains("Workspace is locked"))
        assertTrue(result.finalMessage.contains("Next action:"))
        assertFalse(events.any { it.type == AgentExecutionEventType.RUN_FINISHED })
    }

    @Test
    fun namedPublicWebsiteVisitUsesTheSharedBrowserCapabilityAndExactApproval() = runBlocking {
        val schema = """{"type":"object","properties":{"url":{"type":"string","minLength":8,"maxLength":2048}},"required":["url"],"additionalProperties":false}"""
        val destination = "https://example.org/"
        var unapprovedInvocations = 0
        var approvedInvocations = 0
        var approvalRequest: AgentApprovalRequest? = null
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                id = "browser.open_proposed_destination",
                description = "Open a proposed public website after exact approval.",
                inputSchemaJson = schema,
                executionClass = AgentToolExecutionClass.EXTERNAL_WRITE,
                requiresUserApproval = true,
                runtimeId = "runtime.browser"
            )
            override fun isAvailable() = true
            override fun approvalEnvelope(arguments: JSONObject) = AgentApprovalEnvelope(
                runtimeId = "runtime.browser",
                capabilityId = "browser.open_proposed_destination",
                destination = arguments.getString("url"),
                title = "Open proposed website",
                payload = arguments.getString("url"),
                risk = "EXTERNAL_NAVIGATION"
            )
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                unapprovedInvocations++
                return AgentToolResult(AgentToolStatus.FAILED, "The unapproved path must not navigate.")
            }
            override suspend fun invokeApproved(arguments: JSONObject, invocation: AgentToolInvocation, grant: AgentApprovalGrant): AgentToolResult {
                assertEquals("approved-action", grant.actionId)
                assertEquals("approved-url-hash", grant.contentHash)
                assertEquals(destination, arguments.getString("url"))
                approvedInvocations++
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "The visible browser page loaded.", evidenceReference = "evidence:browser-visit")
            }
            override suspend fun verifyPostcondition(arguments: JSONObject, invocation: AgentToolInvocation, result: AgentToolResult) =
                verifiedTestResult(result, "The approved destination and settled visible browser page were read back.")
        }
        val responses = ArrayDeque(listOf(
            """{"type":"tool_call","tool":"browser.open_proposed_destination","arguments":{"url":"$destination"}}""",
            """{"type":"final","content":"The requested public website is open in Memo's browser."}"""
        ))
        val events = mutableListOf<AgentExecutionEvent>()
        val result = AgentExecutionEngine(
            AgentModelProvider { systemPrompt, _ ->
                assertTrue(systemPrompt.contains("visit, open or go to a named public website"))
                assertTrue(systemPrompt.contains("browser.open_proposed_destination"))
                assertTrue(systemPrompt.contains("canonical public HTTPS URL"))
                responses.removeFirst()
            },
            listOf(adapter)
        ).execute(
            "Visit the Acme public website",
            onApprovalRequired = { request ->
                approvalRequest = request
                AgentApprovalGrant("approved-action", "approved-url-hash")
            },
            onEvent = { events += it }
        )

        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertEquals(destination, approvalRequest?.envelope?.destination)
        assertEquals("browser.open_proposed_destination", approvalRequest?.envelope?.capabilityId)
        assertEquals(0, unapprovedInvocations)
        assertEquals(1, approvedInvocations)
        assertEquals(1, result.successfulToolCalls)
        assertTrue(events.map { it.type }.containsAll(listOf(
            AgentExecutionEventType.TOOL_APPROVAL_REQUESTED,
            AgentExecutionEventType.TOOL_APPROVAL_GRANTED,
            AgentExecutionEventType.TOOL_STARTED,
            AgentExecutionEventType.TOOL_FINISHED,
            AgentExecutionEventType.RUN_FINISHED
        )))
    }

    @Test
    fun unavailablePublicWebsiteNavigationReturnsBlockedOutcomeWithoutInvokingAdapter() = runBlocking {
        val schema = """{"type":"object","properties":{"url":{"type":"string","minLength":8,"maxLength":2048}},"required":["url"],"additionalProperties":false}"""
        var invocations = 0
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                id = "browser.open_proposed_destination",
                description = "Open a proposed public website after exact approval.",
                inputSchemaJson = schema,
                executionClass = AgentToolExecutionClass.EXTERNAL_WRITE,
                requiresUserApproval = true,
                runtimeId = "runtime.browser"
            )
            override fun isAvailable() = false
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                invocations++
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Must never be invoked.")
            }
        }
        val events = mutableListOf<AgentExecutionEvent>()
        val result = AgentExecutionEngine(
            AgentModelProvider { systemPrompt, _ ->
                assertTrue(systemPrompt.contains("REGISTERED BUT CURRENTLY UNAVAILABLE CAPABILITIES"))
                assertTrue(systemPrompt.contains("browser.open_proposed_destination"))
                """{"type":"blocked","capability":"browser.open_proposed_destination","reason":"The Memo browser is unavailable.","next_action":"Open Memo's Browser and retry the public destination."}"""
            },
            listOf(adapter)
        ).execute("Visit the Acme public website") { events += it }

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertEquals(0, invocations)
        assertTrue(result.finalMessage.contains("Not executed:"))
        assertTrue(result.finalMessage.contains("Next action:"))
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_BLOCKED && it.status == "CAPABILITY_UNAVAILABLE" })
        assertFalse(events.any { it.type == AgentExecutionEventType.TOOL_STARTED })
        assertFalse(events.any { it.type == AgentExecutionEventType.RUN_FINISHED })
    }

    @Test
    fun deterministicBrowserChatRouteRunsBeforeModelAndRequiresExactSequentialApprovals() = runBlocking {
        val destination = "https://chatgpt.com/"
        val prompt = "the meaning of life"
        var modelCalls = 0
        var opened = 0
        var sent = 0
        val approvals = mutableListOf<AgentApprovalEnvelope>()
        fun adapter(id: String, schema: String, isOpen: Boolean) = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                id = id,
                description = "Approved browser action.",
                inputSchemaJson = schema,
                executionClass = AgentToolExecutionClass.EXTERNAL_WRITE,
                requiresUserApproval = true,
                runtimeId = "runtime.browser"
            )
            override fun isAvailable() = true
            override fun approvalEnvelope(arguments: JSONObject) = AgentApprovalEnvelope(
                runtimeId = "runtime.browser",
                capabilityId = id,
                destination = destination,
                title = if (isOpen) "Open ChatGPT" else "Send prompt to ChatGPT",
                payload = if (isOpen) arguments.getString("url") else arguments.getString("prompt"),
                risk = "EXTERNAL_WRITE"
            )
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation) =
                AgentToolResult(AgentToolStatus.NEEDS_REVIEW, "Approval required.")
            override suspend fun invokeApproved(
                arguments: JSONObject,
                invocation: AgentToolInvocation,
                grant: AgentApprovalGrant
            ): AgentToolResult {
                assertFalse(arguments.toString().contains("PRIVATE_CONTEXT_SENTINEL"))
                if (isOpen) {
                    assertEquals(destination, arguments.getString("url"))
                    opened++
                } else {
                    assertEquals(prompt, arguments.getString("prompt"))
                    sent++
                }
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Verified browser action.", evidenceReference = "evidence:$id")
            }
            override suspend fun verifyPostcondition(
                arguments: JSONObject,
                invocation: AgentToolInvocation,
                result: AgentToolResult
            ) = verifiedTestResult(result, "Exact browser postcondition was read back.")
        }
        val openSchema = """{"type":"object","properties":{"url":{"type":"string","minLength":8,"maxLength":2048}},"required":["url"],"additionalProperties":false}"""
        val sendSchema = """{"type":"object","properties":{"prompt":{"type":"string","minLength":1,"maxLength":12000}},"required":["prompt"],"additionalProperties":false}"""
        val route = AgentPreModelRoute.ToolCalls(
            listOf(
                AgentPreModelToolCall("browser.open_proposed_destination", JSONObject().put("url", destination).toString()),
                AgentPreModelToolCall("browser.submit_prompt", JSONObject().put("prompt", prompt).toString())
            ),
            "Opened ChatGPT and sent the approved prompt."
        )
        val events = mutableListOf<AgentExecutionEvent>()
        val result = AgentExecutionEngine(
            model = AgentModelProvider { _, _ ->
                modelCalls++
                error("The model must not be called before deterministic browser routing and approvals.")
            },
            adapters = listOf(
                adapter("browser.open_proposed_destination", openSchema, true),
                adapter("browser.submit_prompt", sendSchema, false)
            ),
            preModelRoute = { route }
        ).execute(
            "Can you chat with ChatGPT about the meaning of life?",
            conversationContext = "PRIVATE_CONTEXT_SENTINEL",
            onApprovalRequired = { request ->
                approvals += request.envelope
                AgentApprovalGrant("approved-${request.envelope.capabilityId}", "hash-${request.envelope.capabilityId}")
            },
            onEvent = { events += it }
        )

        assertEquals(AgentRunStatus.FINISHED, result.status)
        assertEquals(0, modelCalls)
        assertEquals(0, result.modelCalls)
        assertEquals(2, result.toolCalls)
        assertEquals(2, result.successfulToolCalls)
        assertEquals(1, opened)
        assertEquals(1, sent)
        assertEquals(destination, approvals[0].destination)
        assertEquals(destination, approvals[1].destination)
        assertEquals(prompt, approvals[1].payload)
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_FINISHED })
    }

    @Test
    fun rejectedDeterministicBrowserApprovalDoesNotOpenOrFinish() = runBlocking {
        var modelCalls = 0
        var invocations = 0
        val schema = """{"type":"object","properties":{"url":{"type":"string","minLength":8,"maxLength":2048}},"required":["url"],"additionalProperties":false}"""
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "browser.open_proposed_destination", "Open approved website.", schema,
                AgentToolExecutionClass.EXTERNAL_WRITE, true, runtimeId = "runtime.browser"
            )
            override fun isAvailable() = true
            override fun approvalEnvelope(arguments: JSONObject) = AgentApprovalEnvelope(
                "runtime.browser", definition.id, arguments.getString("url"), "Open ChatGPT",
                arguments.getString("url"), "EXTERNAL_NAVIGATION"
            )
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation): AgentToolResult {
                invocations++
                return AgentToolResult(AgentToolStatus.SUCCEEDED, "Must not run.")
            }
        }
        val result = AgentExecutionEngine(
            model = AgentModelProvider { _, _ -> modelCalls++; error("Model must not be consulted.") },
            adapters = listOf(adapter),
            preModelRoute = {
                AgentPreModelRoute.ToolCalls(
                    listOf(AgentPreModelToolCall("browser.open_proposed_destination", JSONObject().put("url", "https://chatgpt.com/").toString())),
                    "Opened ChatGPT."
                )
            }
        ).execute("Open ChatGPT", onApprovalRequired = { null })

        assertEquals(AgentRunStatus.NEEDS_REVIEW, result.status)
        assertEquals(0, modelCalls)
        assertEquals(0, invocations)
        assertFalse(result.status == AgentRunStatus.FINISHED)
    }

    @Test
    fun unavailableDeterministicBrowserCapabilityBlocksBeforeModel() = runBlocking {
        var modelCalls = 0
        val schema = """{"type":"object","properties":{"url":{"type":"string","minLength":8,"maxLength":2048}},"required":["url"],"additionalProperties":false}"""
        val adapter = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "browser.open_proposed_destination", "Open approved website.", schema,
                AgentToolExecutionClass.EXTERNAL_WRITE, true, runtimeId = "runtime.browser"
            )
            override fun isAvailable() = false
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation) =
                AgentToolResult(AgentToolStatus.SUCCEEDED, "Must not run.")
        }
        val result = AgentExecutionEngine(
            model = AgentModelProvider { _, _ -> modelCalls++; error("Model must not be consulted.") },
            adapters = listOf(adapter),
            preModelRoute = {
                AgentPreModelRoute.ToolCalls(
                    listOf(AgentPreModelToolCall("browser.open_proposed_destination", JSONObject().put("url", "https://chatgpt.com/").toString())),
                    "Opened ChatGPT."
                )
            }
        ).execute("Open ChatGPT")

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertEquals(0, modelCalls)
        assertEquals(0, result.modelCalls)
        assertFalse(result.status == AgentRunStatus.FINISHED)
        assertTrue(result.finalMessage.contains("Not executed:"))
    }

    @Test
    fun directAccessRefusalWithAlternativesCannotFinishAnActionRequest() = runBlocking {
        val events = mutableListOf<AgentExecutionEvent>()
        val result = AgentExecutionEngine(
            AgentModelProvider { _, _ ->
                "I do not have direct access to ChatGPT, but I can offer four alternatives."
            },
            emptyList()
        ).execute("Can you chat with ChatGPT about the meaning of life?", onEvent = { events += it })

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertTrue(result.finalMessage.contains("Not executed:"))
        assertTrue(events.any { it.type == AgentExecutionEventType.RUN_BLOCKED })
        assertFalse(events.any { it.type == AgentExecutionEventType.RUN_FINISHED })
    }

    @Test
    fun promptCapabilityUnavailableAfterOpenReportsDestinationOpenAndPromptNotSent() = runBlocking {
        var modelCalls = 0
        val destination = "https://chatgpt.com/"
        val openSchema = """{"type":"object","properties":{"url":{"type":"string","minLength":8,"maxLength":2048}},"required":["url"],"additionalProperties":false}"""
        val promptSchema = """{"type":"object","properties":{"prompt":{"type":"string","minLength":1,"maxLength":12000}},"required":["prompt"],"additionalProperties":false}"""
        val open = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "browser.open_proposed_destination", "Open approved website.", openSchema,
                AgentToolExecutionClass.EXTERNAL_WRITE, true, runtimeId = "runtime.browser"
            )
            override fun isAvailable() = true
            override fun approvalEnvelope(arguments: JSONObject) = AgentApprovalEnvelope(
                "runtime.browser", definition.id, arguments.getString("url"), "Open ChatGPT",
                arguments.getString("url"), "EXTERNAL_NAVIGATION"
            )
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation) =
                AgentToolResult(AgentToolStatus.NEEDS_REVIEW, "Approval required.")
            override suspend fun invokeApproved(
                arguments: JSONObject,
                invocation: AgentToolInvocation,
                grant: AgentApprovalGrant
            ) = AgentToolResult(AgentToolStatus.SUCCEEDED, "Opened.", evidenceReference = "navigation-evidence")
            override suspend fun verifyPostcondition(
                arguments: JSONObject,
                invocation: AgentToolInvocation,
                result: AgentToolResult
            ) = verifiedTestResult(result, "Loaded destination verified.")
        }
        val submit = object : AgentCapabilityAdapter {
            override val definition = AgentToolDefinition(
                "browser.submit_prompt", "Submit approved prompt.", promptSchema,
                AgentToolExecutionClass.EXTERNAL_WRITE, true, runtimeId = "runtime.browser"
            )
            override fun isAvailable() = false
            override suspend fun invoke(arguments: JSONObject, invocation: AgentToolInvocation) =
                AgentToolResult(AgentToolStatus.SUCCEEDED, "Must not run.")
        }
        val route = AgentPreModelRoute.ToolCalls(
            listOf(
                AgentPreModelToolCall("browser.open_proposed_destination", JSONObject().put("url", destination).toString()),
                AgentPreModelToolCall("browser.submit_prompt", JSONObject().put("prompt", "Let's discuss the meaning of life.").toString())
            ),
            "Opened ChatGPT and sent the approved prompt."
        )
        val result = AgentExecutionEngine(
            model = AgentModelProvider { _, _ -> modelCalls++; error("Model must not be consulted.") },
            adapters = listOf(open, submit),
            preModelRoute = { route }
        ).execute("Can you chat with ChatGPT about the meaning of life?", onApprovalRequired = {
            AgentApprovalGrant("approved-${it.envelope.capabilityId}", "hash-${it.envelope.capabilityId}")
        })

        assertEquals(AgentRunStatus.BLOCKED, result.status)
        assertEquals(0, modelCalls)
        assertEquals(0, result.modelCalls)
        assertEquals(1, result.successfulToolCalls)
        assertTrue(result.finalMessage.contains("Opened: $destination"))
        assertTrue(result.finalMessage.contains("Not sent:"))
        assertFalse(result.status == AgentRunStatus.FINISHED)
    }

}

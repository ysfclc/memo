package app.memo.android.orchestration

import app.memo.android.data.AgentRunRecord
import app.memo.android.data.WorkGraphExecutionRecord
import app.memo.android.data.WorkJobRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkGraphBudgetPolicyTest {
    private fun fixture(): Pair<WorkJobRecord, WorkGraphExecutionRecord> {
        val graph = WorkflowGraph(
            goal = "Complete a bounded multi-node request",
            budget = WorkflowBudget(maxNodes = 2, maxDurationMs = 10_000, maxModelCalls = 6, maxExternalWrites = 0),
            nodes = listOf(
                node("first", emptyList(), "a".repeat(64)),
                node("second", listOf("first"), "b".repeat(64))
            )
        )
        val job = WorkJobRecord(
            id = "job-budget",
            title = "Budget test",
            goal = graph.goal,
            sourceConversationId = "conversation-budget",
            sourceMessageId = "message-budget",
            workflowGraphJson = graph.toJson()
        )
        val journal = WorkGraphExecutionRecord.createFor(
            job,
            executionId = "execution-budget",
            invocationIdFactory = { "invoke-$it" },
            at = 100L
        )
        return job to journal
    }

    private fun node(id: String, dependencies: List<String>, key: String) = TaskSpec(
        id = id,
        title = "Node $id",
        kind = WorkflowNodeKind.ARTIFACT,
        participant = WorkflowParticipant.LOCAL_MODEL,
        runtimeId = "app.models",
        requiredCapabilities = listOf("model.generate"),
        dependsOn = dependencies,
        inputContract = "Bounded input",
        outputContract = "Verified private output",
        postcondition = "The output is durably observable",
        timeoutMs = 6_000,
        maxRetries = 0,
        idempotencyKey = key,
        toolCapabilities = listOf(
            WorkflowCapabilityRef("app.workspace", "workspace.search"),
            WorkflowCapabilityRef("app.workspace", "workspace.save_artifact")
        )
    )

    @Test
    fun allowanceSubtractsOnlyRunsOwnedByThisGraphAndBoundsTheSelectedNode() {
        val (job, journal) = fixture()
        val runs = listOf(
            AgentRunRecord(
                id = "invoke-first",
                conversationId = job.sourceConversationId,
                goal = "First node",
                modelCalls = 2,
                toolCalls = 2,
                createdAt = 100L,
                finishedAt = 1_100L
            ),
            AgentRunRecord(
                id = "unrelated-run",
                conversationId = "other-conversation",
                goal = "Unrelated task",
                modelCalls = 99,
                toolCalls = 99,
                createdAt = 100L,
                finishedAt = 9_900L
            )
        )
        val allowance = WorkGraphBudgetPolicy.allowance(job, journal, runs, "second", at = 5_000L)
        assertEquals(4, allowance.maxModelCalls)
        assertEquals(2, allowance.maxToolCalls)
        assertEquals(6_000L, allowance.maxDurationMs)
        assertEquals(6_000L, allowance.modelTimeoutMs)
        assertEquals(6_000L, allowance.toolTimeoutMs)
    }

    @Test
    fun allowanceRejectsExhaustedModelAndTimeBudgets() {
        val (job, journal) = fixture()
        val exhaustedModel = AgentRunRecord(
            id = "invoke-first",
            conversationId = job.sourceConversationId,
            goal = "First node",
            modelCalls = 6,
            createdAt = 100L,
            finishedAt = 200L
        )
        assertTrue(runCatching {
            WorkGraphBudgetPolicy.allowance(job, journal, listOf(exhaustedModel), "second", at = 500L)
        }.isFailure)

        val exhaustedTime = exhaustedModel.copy(modelCalls = 1, finishedAt = 10_100L)
        assertTrue(runCatching {
            WorkGraphBudgetPolicy.allowance(job, journal, listOf(exhaustedTime), "second", at = 10_200L)
        }.isFailure)
    }

    @Test
    fun allowanceCountsElapsedTimeForAnOpenInvocationAndRejectsShortNodeTimeout() {
        val (job, journal) = fixture()
        val openRun = AgentRunRecord(
            id = "invoke-first",
            conversationId = job.sourceConversationId,
            goal = "First node",
            modelCalls = 1,
            createdAt = 100L,
            finishedAt = 0L
        )
        val allowance = WorkGraphBudgetPolicy.allowance(job, journal, listOf(openRun), "second", at = 5_100L)
        assertEquals(5_000L, allowance.maxDurationMs)

        val shortGraph = WorkflowGraph.fromJson(job.workflowGraphJson).copy(nodes =
            WorkflowGraph.fromJson(job.workflowGraphJson).nodes.map { it.copy(timeoutMs = 500L) }
        )
        val shortJob = job.copy(workflowGraphJson = shortGraph.toJson())
        val shortJournal = WorkGraphExecutionRecord.createFor(
            shortJob, executionId = "execution-short", invocationIdFactory = { "short-$it" }, at = 100L
        )
        assertTrue(runCatching {
            WorkGraphBudgetPolicy.allowance(shortJob, shortJournal, emptyList(), "second", at = 100L)
        }.isFailure)
    }
}

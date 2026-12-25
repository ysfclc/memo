package app.memo.android.orchestration

import app.memo.android.data.JobStepRecord
import app.memo.android.data.VerifiedWorkOutput
import app.memo.android.data.WorkGraphExecutionRecord
import app.memo.android.data.WorkJobRecord
import app.memo.android.data.WorkNodeInvocationRecord
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TEST_DIGEST = "cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc"

class WorkGraphExecutorTest {

    private fun fixture(participant: WorkflowParticipant = WorkflowParticipant.DETERMINISTIC, runtime: String = "app.workspace"): Pair<WorkJobRecord, WorkGraphExecutionRecord> {
        val graph = WorkflowGraph(
            goal = "Complete a source-linked workflow",
            budget = WorkflowBudget(maxNodes = 2, maxDurationMs = 120_000, maxModelCalls = 0, maxExternalWrites = 0),
            nodes = listOf(
                TaskSpec("first", "First operation", WorkflowNodeKind.DOMAIN_WORK, participant, runtime,
                    emptyList(), emptyList(), "Input", "Output", "Persisted output is readable.", idempotencyKey = "a".repeat(64)),
                TaskSpec("second", "Second operation", WorkflowNodeKind.VERIFICATION, participant, runtime,
                    emptyList(), listOf("first"), "Input from first", "Verified output", "Output TEST_DIGEST matches.", idempotencyKey = "b".repeat(64))
            )
        )
        val job = WorkJobRecord(
            id = "job-executor", title = "Executor test", goal = graph.goal,
            sourceConversationId = "conversation-executor", sourceMessageId = "message-executor",
            workflowGraphJson = graph.toJson(),
            steps = listOf(JobStepRecord(title = "First"), JobStepRecord(title = "Second"))
        )
        return job to WorkGraphExecutionRecord.createFor(job, "execution-executor", { "invoke-" + it }, System.currentTimeMillis())
    }

    private class MemoryStore(job: WorkJobRecord, journal: WorkGraphExecutionRecord) : WorkGraphExecutionStore {
        var job = job
        var journal = journal
        val transitions = mutableListOf<String>()
        override suspend fun load(jobId: String) = job to journal
        override suspend fun markReady(jobId: String, executionId: String, nodeId: String) {
            journal = journal.markReady(nodeId); transitions += "READY:" + nodeId
        }
        override suspend fun prepare(jobId: String, executionId: String, nodeId: String, exactInput: String) {
            journal = journal.prepare(nodeId, sha256(exactInput)); transitions += "PREPARED:" + nodeId
        }
        override suspend fun start(jobId: String, executionId: String, nodeId: String) {
            journal = journal.start(nodeId); transitions += "RUNNING:" + nodeId
        }
        override suspend fun allowance(job: WorkJobRecord, journal: WorkGraphExecutionRecord, nodeId: String) = null
        override suspend fun finish(jobId: String, executionId: String, nodeId: String, outcome: String,
            verifiedOutput: VerifiedWorkOutput?, error: String) {
            journal = journal.finish(nodeId, outcome, verifiedOutput, error); transitions += outcome + ":" + nodeId
        }
        private fun sha256(value: String) = java.security.MessageDigest.getInstance("SHA-256")
            .TEST_DIGEST(value.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private class SuccessExecutor(
        override val key: WorkGraphExecutorKey,
        private val available: Boolean = true
    ) : WorkGraphNodeExecutor {
        var calls = 0
        override fun isAvailable(context: WorkGraphNodeContext) = available
        override suspend fun execute(context: WorkGraphNodeContext): WorkGraphNodeResult {
            calls++
            return WorkGraphNodeResult(WorkGraphNodeOutcome.SUCCEEDED, "evidence:" + context.node.id, TEST_DIGEST, TEST_DIGEST, "Read-back verified.")
        }
    }

    @Test fun coordinatorRunsDagInDependencyOrderAndPersistsEveryBoundary() = runBlocking {
        val (job, journal) = fixture()
        val store = MemoryStore(job, journal)
        val executor = SuccessExecutor(WorkGraphExecutorKey(WorkflowParticipant.DETERMINISTIC, "app.workspace"))
        val coordinator = WorkGraphCoordinator(store, WorkGraphExecutorRegistry(listOf(executor))) { _, node -> "exact input:" + node.id }
        val result = coordinator.run(job.id)
        assertTrue(result is WorkGraphCoordinatorResult.Completed)
        assertEquals(2, (result as WorkGraphCoordinatorResult.Completed).completedNodes)
        assertEquals(2, executor.calls)
        assertEquals(listOf(
            "READY:first", "PREPARED:first", "RUNNING:first", "SUCCEEDED:first",
            "READY:second", "PREPARED:second", "RUNNING:second", "SUCCEEDED:second"
        ), store.transitions)
        assertEquals(WorkGraphExecutionRecord.STATUS_COMPLETED, store.journal.status)
    }

    @Test fun missingExecutorAndUnavailableRuntimeAreHonestBlockedWithoutDispatch() = runBlocking {
        val (job, journal) = fixture()
        val missing = WorkGraphCoordinator(MemoryStore(job, journal), WorkGraphExecutorRegistry(emptyList())) { _, _ -> "input" }
        assertTrue(missing.run(job.id) is WorkGraphCoordinatorResult.Blocked)

        val store = MemoryStore(job, journal)
        val unavailable = SuccessExecutor(WorkGraphExecutorKey(WorkflowParticipant.DETERMINISTIC, "app.workspace"), false)
        val result = WorkGraphCoordinator(store, WorkGraphExecutorRegistry(listOf(unavailable))) { _, _ -> "input" }.run(job.id)
        assertTrue(result is WorkGraphCoordinatorResult.Blocked)
        assertEquals(0, unavailable.calls)
        assertTrue(store.transitions.isEmpty())
    }

    @Test fun manualUserCheckpointIsNeverSentToAnAutomatedExecutor() = runBlocking {
        val (job, original) = fixture()
        val graph = WorkflowGraph(
            goal = job.goal,
            budget = WorkflowBudget(maxNodes = 1, maxDurationMs = 60_000, maxModelCalls = 0, maxExternalWrites = 0),
            nodes = listOf(TaskSpec("human", "Human action", WorkflowNodeKind.REVIEW, WorkflowParticipant.USER,
                "app.jobs", emptyList(), emptyList(), "User input", "Human result", "User confirms completion.", idempotencyKey = "d".repeat(64)))
        )
        val manualJob = job.copy(workflowGraphJson = graph.toJson())
        val journal = WorkGraphExecutionRecord.createFor(manualJob, "manual-execution")
        val store = MemoryStore(manualJob, journal)
        val result = WorkGraphCoordinator(store, WorkGraphExecutorRegistry(emptyList())) { _, _ -> "input" }.run(manualJob.id)
        assertTrue(result is WorkGraphCoordinatorResult.Blocked)
        assertEquals(WorkNodeInvocationRecord.STATUS_BLOCKED, store.journal.invocations.single().status)
        assertTrue(store.transitions.isEmpty())
    }

    @Test fun outputDigestMismatchCannotBecomeSucceeded() = runBlocking {
        val (job, journal) = fixture()
        val store = MemoryStore(job, journal)
        val executor = object : WorkGraphNodeExecutor {
            override val key = WorkGraphExecutorKey(WorkflowParticipant.DETERMINISTIC, "app.workspace")
            override fun isAvailable(context: WorkGraphNodeContext) = true
            override suspend fun execute(context: WorkGraphNodeContext) =
                WorkGraphNodeResult(WorkGraphNodeOutcome.SUCCEEDED, "evidence:bad", TEST_DIGEST, "e".repeat(64), "Claimed success.")
        }
        val result = WorkGraphCoordinator(store, WorkGraphExecutorRegistry(listOf(executor))) { _, _ -> "input" }.run(job.id)
        assertTrue(result is WorkGraphCoordinatorResult.NeedsReview)
        assertEquals(WorkNodeInvocationRecord.STATUS_NEEDS_REVIEW, store.journal.invocations.single { it.nodeId == "first" }.status)
    }

    @Test fun preparedInvocationIsReviewOnlyAndNeverReplayed() = runBlocking {
        val (job, journal) = fixture()
        val prepared = journal.markReady("first").prepare("first", TEST_DIGEST)
        val store = MemoryStore(job, prepared)
        val executor = SuccessExecutor(WorkGraphExecutorKey(WorkflowParticipant.DETERMINISTIC, "app.workspace"))
        val result = WorkGraphCoordinator(store, WorkGraphExecutorRegistry(listOf(executor))) { _, _ -> "input" }.run(job.id)
        assertTrue(result is WorkGraphCoordinatorResult.NeedsReview)
        assertEquals(0, executor.calls)
    }

    @Test fun approvalGatedNodeCannotDispatchWithoutExactInputHashBinding() = runBlocking {
        val graph = WorkflowGraph(
            goal = "Prepare an approved private note",
            budget = WorkflowBudget(maxNodes = 2, maxDurationMs = 120_000, maxModelCalls = 0, maxExternalWrites = 1),
            nodes = listOf(
                TaskSpec("approval", "Review exact action", WorkflowNodeKind.APPROVAL, WorkflowParticipant.USER,
                    "app.approvals", emptyList(), emptyList(), "Exact action envelope", "Approval decision",
                    "The exact action is approved.", requiresApproval = true, externalWrite = true,
                    idempotencyKey = "f".repeat(64)),
                TaskSpec("note", "Save approved note", WorkflowNodeKind.DOMAIN_WORK, WorkflowParticipant.DETERMINISTIC,
                    "app.workspace", listOf("workspace.save_note"), listOf("approval"),
                    """{"title":"Approved","content":"Exact approved content"}""", "Private note",
                    "The exact note is saved.", requiresApproval = true,
                    idempotencyKey = "e".repeat(64))
            )
        )
        val job = WorkJobRecord(
            id = "job-approval", title = "Approval test", goal = graph.goal,
            sourceConversationId = "conversation-approval", sourceMessageId = "message-approval",
            workflowGraphJson = graph.toJson(),
            steps = listOf(JobStepRecord(title = "Review"), JobStepRecord(title = "Save"))
        )
        val initial = WorkGraphExecutionRecord.createFor(job, "approval-execution")
        val approvedGate = initial.markReady("approval").prepare("approval", TEST_DIGEST).start("approval")
            .finish("approval", WorkNodeInvocationRecord.STATUS_SUCCEEDED,
                VerifiedWorkOutput.verifyObserved("evidence:approval", TEST_DIGEST, TEST_DIGEST))
        val store = MemoryStore(job, approvedGate)
        val executor = SuccessExecutor(WorkGraphExecutorKey(WorkflowParticipant.DETERMINISTIC, "app.workspace"))
        val result = WorkGraphCoordinator(store, WorkGraphExecutorRegistry(listOf(executor))) { _, node -> node.inputContract }.run(job.id)
        assertTrue(result is WorkGraphCoordinatorResult.AwaitingApproval)
        assertEquals(0, executor.calls)
        assertEquals(listOf("READY:note"), store.transitions)
        assertEquals(WorkNodeInvocationRecord.STATUS_READY, store.journal.invocations.single { it.nodeId == "note" }.status)
    }

    @Test fun exhaustedGraphDurationBlocksBeforeAnyNodeIsPrepared() = runBlocking {
        val (job, journal) = fixture()
        val expired = journal.copy(createdAt = 1L)
        val store = MemoryStore(job, expired)
        val executor = SuccessExecutor(WorkGraphExecutorKey(WorkflowParticipant.DETERMINISTIC, "app.workspace"))
        val result = WorkGraphCoordinator(store, WorkGraphExecutorRegistry(listOf(executor))) { _, _ -> "input" }.run(job.id)
        assertTrue(result is WorkGraphCoordinatorResult.Blocked)
        assertEquals(0, executor.calls)
        assertTrue(store.transitions.isEmpty())
    }

    @Test fun duplicateRuntimeRegistrationFailsClosed() {
        val key = WorkGraphExecutorKey(WorkflowParticipant.DETERMINISTIC, "app.workspace")
        val first = SuccessExecutor(key)
        val second = SuccessExecutor(key)
        assertTrue(runCatching { WorkGraphExecutorRegistry(listOf(first, second)) }.isFailure)
    }
}

package app.memo.android.orchestration

import app.memo.android.data.WorkGraphExecutionRecord
import app.memo.android.data.WorkJobRecord
import app.memo.android.data.WorkNodeInvocationRecord
import app.memo.android.data.VerifiedWorkOutput

/** Exact runtime dispatch key. Participant and runtime must both match. */
data class WorkGraphExecutorKey(val participant: WorkflowParticipant, val runtimeId: String)

data class WorkGraphNodeContext(
    val job: WorkJobRecord,
    val graph: WorkflowGraph,
    val node: TaskSpec,
    val invocation: WorkNodeInvocationRecord,
    val exactInput: String,
    val inputSha256: String,
    val budget: WorkGraphBudgetPolicy.Allowance?
)

enum class WorkGraphNodeOutcome { SUCCEEDED, WAITING_FOR_APPROVAL, BLOCKED, FAILED, NEEDS_REVIEW, CANCELLED }

/**
 * A success result is only a proposal. The coordinator independently compares the expected
 * output digest with the digest observed after persistence before it can settle SUCCEEDED.
 */
data class WorkGraphNodeResult(
    val outcome: WorkGraphNodeOutcome,
    val outputReference: String = "",
    val expectedOutputSha256: String = "",
    val observedOutputSha256: String = "",
    val detail: String
)

interface WorkGraphNodeExecutor {
    val key: WorkGraphExecutorKey
    fun isAvailable(context: WorkGraphNodeContext): Boolean
    suspend fun execute(context: WorkGraphNodeContext): WorkGraphNodeResult
}

/** Duplicate participant/runtime registrations fail closed. */
class WorkGraphExecutorRegistry(executors: List<WorkGraphNodeExecutor>) {
    private val byKey = executors.associateBy { it.key }.also {
        require(it.size == executors.size) { "Duplicate Work executor registration." }
    }

    fun resolve(participant: WorkflowParticipant, runtimeId: String): WorkGraphNodeExecutor? =
        byKey[WorkGraphExecutorKey(participant, runtimeId)]

    fun keys(): Set<WorkGraphExecutorKey> = byKey.keys
}

/** Adapter over the existing encrypted ViewModel journal operations. */
interface WorkGraphExecutionStore {
    suspend fun load(jobId: String): Pair<WorkJobRecord, WorkGraphExecutionRecord>
    suspend fun markReady(jobId: String, executionId: String, nodeId: String)
    suspend fun prepare(jobId: String, executionId: String, nodeId: String, exactInput: String)
    suspend fun start(jobId: String, executionId: String, nodeId: String)
    suspend fun allowance(job: WorkJobRecord, journal: WorkGraphExecutionRecord, nodeId: String): WorkGraphBudgetPolicy.Allowance?
    suspend fun finish(
        jobId: String,
        executionId: String,
        nodeId: String,
        outcome: String,
        verifiedOutput: VerifiedWorkOutput? = null,
        error: String = ""
    )
}

sealed interface WorkGraphCoordinatorResult {
    data class Completed(val executionId: String, val completedNodes: Int) : WorkGraphCoordinatorResult
    data class Blocked(val nodeId: String, val reason: String) : WorkGraphCoordinatorResult
    data class AwaitingApproval(val nodeId: String) : WorkGraphCoordinatorResult
    data class NeedsReview(val nodeId: String, val reason: String) : WorkGraphCoordinatorResult
    data class Failed(val nodeId: String, val reason: String) : WorkGraphCoordinatorResult
    data class Cancelled(val nodeId: String) : WorkGraphCoordinatorResult
    data class Stopped(val reason: String) : WorkGraphCoordinatorResult
}

/**
 * Sequential graph coordinator. Reuses WorkGraphScheduler and the durable journal, persists
 * every transition before dispatch, and never replays an interrupted or ambiguous invocation.
 */
class WorkGraphCoordinator(
    private val store: WorkGraphExecutionStore,
    private val registry: WorkGraphExecutorRegistry,
    private val inputFor: (WorkJobRecord, TaskSpec) -> String
) {
    suspend fun run(jobId: String): WorkGraphCoordinatorResult {
        var completed = 0
        while (true) {
            val loaded = try {
                store.load(jobId)
            } catch (error: Throwable) {
                return WorkGraphCoordinatorResult.Stopped(error.message ?: "The durable Work graph could not be loaded.")
            }
            val job = loaded.first
            val journal = loaded.second
            val graph = try {
                WorkflowGraph.fromJson(job.workflowGraphJson)
            } catch (error: Throwable) {
                return WorkGraphCoordinatorResult.Stopped(error.message ?: "The persisted workflow graph is invalid.")
            }
            val graphBudget = graph.budget
            val graphBudgetExpired =
                (System.currentTimeMillis() - journal.createdAt).coerceAtLeast(0L) >= graphBudget.maxDurationMs
            val decision = try {
                WorkGraphScheduler.next(job, journal)
            } catch (error: Throwable) {
                return WorkGraphCoordinatorResult.Stopped(error.message ?: "The persisted graph state was rejected.")
            }
            when (decision) {
                WorkGraphScheduler.Decision.Completed ->
                    return WorkGraphCoordinatorResult.Completed(journal.id, completed)
                is WorkGraphScheduler.Decision.AwaitingApproval ->
                    return WorkGraphCoordinatorResult.AwaitingApproval(decision.nodeId)
                is WorkGraphScheduler.Decision.AwaitingRecovery ->
                    return WorkGraphCoordinatorResult.NeedsReview(
                        decision.nodeId,
                        "An interrupted invocation requires inspection. Memo will not replay it."
                    )
                is WorkGraphScheduler.Decision.Blocked ->
                    return WorkGraphCoordinatorResult.Blocked(
                        decision.nodeIds.firstOrNull().orEmpty(),
                        "The remaining graph nodes have unfinished dependencies or are not runnable."
                    )
                is WorkGraphScheduler.Decision.Stopped ->
                    return WorkGraphCoordinatorResult.Stopped(decision.reason)
                is WorkGraphScheduler.Decision.Eligible -> {
                    if (graphBudgetExpired) {
                        return WorkGraphCoordinatorResult.Blocked(decision.node.id, "The workflow's total elapsed-time budget has been exhausted.")
                    }
                    if (decision.node.participant == WorkflowParticipant.USER) {
                        return WorkGraphCoordinatorResult.Blocked(
                            decision.node.id,
                            "This step requires the user. Memo has not executed it or marked it complete."
                        )
                    }
                    val executor = registry.resolve(decision.node.participant, decision.node.runtimeId)
                        ?: return WorkGraphCoordinatorResult.Blocked(
                            decision.node.id,
                            "No executor is registered for " + decision.node.participant.name + "/" + decision.node.runtimeId + ". No action was started."
                        )
                    val invocation = journal.invocations.singleOrNull { it.nodeId == decision.node.id }
                        ?: return WorkGraphCoordinatorResult.Stopped("The eligible node has no unique durable invocation.")
                    val exactInput = try {
                        inputFor(job, decision.node)
                    } catch (error: Throwable) {
                        return WorkGraphCoordinatorResult.Blocked(decision.node.id, error.message ?: "The node input could not be assembled.")
                    }
                    if (exactInput.isBlank()) return WorkGraphCoordinatorResult.Blocked(decision.node.id, "The exact node input is empty.")
                    val inputHash = sha256(exactInput)
                    if (decision.node.requiresApproval && invocation.approvalBindingHash != inputHash) {
                        return WorkGraphCoordinatorResult.AwaitingApproval(decision.node.id)
                    }
                    val budget = if (decision.node.participant == WorkflowParticipant.LOCAL_MODEL ||
                        decision.node.participant == WorkflowParticipant.FRONTIER_WEB
                    ) {
                        try {
                            store.allowance(job, journal, decision.node.id)
                        } catch (error: Throwable) {
                            return WorkGraphCoordinatorResult.Blocked(decision.node.id, error.message ?: "The graph budget is unavailable.")
                        }
                    } else null
                    val context = WorkGraphNodeContext(job, graph, decision.node, invocation, exactInput, inputHash, budget)
                    if (!executor.isAvailable(context)) {
                        return WorkGraphCoordinatorResult.Blocked(decision.node.id, "The registered executor is unavailable or its typed input is invalid. No action was started.")
                    }
                    try {
                        store.markReady(job.id, journal.id, decision.node.id)
                    } catch (error: Throwable) {
                        return WorkGraphCoordinatorResult.Blocked(
                            decision.node.id,
                            error.message ?: "The READY transition was not durably verified."
                        )
                    }
                }
                is WorkGraphScheduler.Decision.Ready -> {
                    val node = decision.node
                    if (graphBudgetExpired) {
                        return WorkGraphCoordinatorResult.Blocked(node.id, "The workflow's total elapsed-time budget has been exhausted.")
                    }
                    if (node.participant == WorkflowParticipant.USER) {
                        return WorkGraphCoordinatorResult.Blocked(
                            node.id,
                            "This step requires the user. Memo has not executed it or marked it complete."
                        )
                    }
                    val executor = registry.resolve(node.participant, node.runtimeId)
                        ?: return WorkGraphCoordinatorResult.Blocked(
                            node.id,
                            "No executor is registered for " + node.participant.name + "/" + node.runtimeId + ". No action was started."
                        )
                    val invocation = journal.invocations.singleOrNull { it.nodeId == node.id }
                        ?: return WorkGraphCoordinatorResult.Stopped("The selected node has no unique durable invocation.")
                    val exactInput = try {
                        inputFor(job, node)
                    } catch (error: Throwable) {
                        return WorkGraphCoordinatorResult.Blocked(node.id, error.message ?: "The node input could not be assembled.")
                    }
                    if (exactInput.isBlank()) return WorkGraphCoordinatorResult.Blocked(node.id, "The exact node input is empty.")
                    val inputHash = sha256(exactInput)
                    if (node.requiresApproval && invocation.approvalBindingHash != inputHash) {
                        return WorkGraphCoordinatorResult.AwaitingApproval(node.id)
                    }
                    val budget = if (node.participant == WorkflowParticipant.LOCAL_MODEL ||
                        node.participant == WorkflowParticipant.FRONTIER_WEB
                    ) {
                        try {
                            store.allowance(job, journal, node.id)
                        } catch (error: Throwable) {
                            return WorkGraphCoordinatorResult.Blocked(node.id, error.message ?: "The graph budget is unavailable.")
                        }
                    } else null
                    val context = WorkGraphNodeContext(
                        job, graph, node, invocation,
                        exactInput, inputHash, budget
                    )
                    if (!executor.isAvailable(context)) {
                        return WorkGraphCoordinatorResult.Blocked(node.id, "The registered executor is unavailable. No action was started.")
                    }
                    try {
                        store.prepare(job.id, journal.id, node.id, exactInput)
                        store.start(job.id, journal.id, node.id)
                    } catch (error: Throwable) {
                        return WorkGraphCoordinatorResult.Blocked(
                            node.id,
                            error.message ?: "The invocation could not be durably prepared and started."
                        )
                    }
                    val result = try {
                        kotlinx.coroutines.withTimeout(node.timeoutMs) { executor.execute(context) }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        runCatching {
                            store.finish(
                                job.id, journal.id, node.id, WorkNodeInvocationRecord.STATUS_NEEDS_REVIEW,
                                error = "Execution was interrupted after dispatch. Inspect evidence; do not replay."
                            )
                        }
                        return WorkGraphCoordinatorResult.NeedsReview(
                            node.id,
                            "Execution was interrupted after dispatch. Inspect evidence; do not replay."
                        )
                    } catch (error: Throwable) {
                        val reason = error.message ?: "The executor failed after dispatch."
                        runCatching {
                            store.finish(job.id, journal.id, node.id, WorkNodeInvocationRecord.STATUS_NEEDS_REVIEW, error = reason)
                        }
                        return WorkGraphCoordinatorResult.NeedsReview(node.id, reason)
                    }
                    when (result.outcome) {
                        WorkGraphNodeOutcome.SUCCEEDED -> {
                            val verified = runCatching {
                                VerifiedWorkOutput.verifyObserved(
                                    result.outputReference,
                                    result.expectedOutputSha256,
                                    result.observedOutputSha256
                                )
                            }.getOrElse { error ->
                                val reason = error.message ?: "The persisted output did not verify."
                                runCatching {
                                    store.finish(job.id, journal.id, node.id, WorkNodeInvocationRecord.STATUS_NEEDS_REVIEW, error = reason)
                                }
                                return WorkGraphCoordinatorResult.NeedsReview(node.id, reason)
                            }
                            try {
                                store.finish(
                                    job.id, journal.id, node.id,
                                    WorkNodeInvocationRecord.STATUS_SUCCEEDED, verified
                                )
                            } catch (error: Throwable) {
                                return WorkGraphCoordinatorResult.NeedsReview(
                                    node.id,
                                    error.message ?: "The verified output could not be durably settled."
                                )
                            }
                            completed++
                        }
                        WorkGraphNodeOutcome.WAITING_FOR_APPROVAL ->
                            return WorkGraphCoordinatorResult.AwaitingApproval(node.id)
                        WorkGraphNodeOutcome.BLOCKED -> {
                            runCatching {
                                store.finish(job.id, journal.id, node.id, WorkNodeInvocationRecord.STATUS_FAILED, error = result.detail)
                            }
                            return WorkGraphCoordinatorResult.Failed(node.id, result.detail)
                        }
                        WorkGraphNodeOutcome.FAILED -> {
                            runCatching {
                                store.finish(job.id, journal.id, node.id, WorkNodeInvocationRecord.STATUS_FAILED, error = result.detail)
                            }
                            return WorkGraphCoordinatorResult.Failed(node.id, result.detail)
                        }
                        WorkGraphNodeOutcome.NEEDS_REVIEW -> {
                            runCatching {
                                store.finish(job.id, journal.id, node.id, WorkNodeInvocationRecord.STATUS_NEEDS_REVIEW, error = result.detail)
                            }
                            return WorkGraphCoordinatorResult.NeedsReview(node.id, result.detail)
                        }
                        WorkGraphNodeOutcome.CANCELLED -> {
                            runCatching {
                                store.finish(job.id, journal.id, node.id, WorkNodeInvocationRecord.STATUS_CANCELLED, error = result.detail)
                            }
                            return WorkGraphCoordinatorResult.Cancelled(node.id)
                        }
                    }
                }
            }
        }
    }

    private fun sha256(value: String): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

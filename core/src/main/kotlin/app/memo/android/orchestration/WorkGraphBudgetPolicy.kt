package app.memo.android.orchestration

import app.memo.android.data.AgentRunRecord
import app.memo.android.data.WorkGraphExecutionRecord
import app.memo.android.data.WorkJobRecord

/**
 * Computes the remaining graph-wide model-call and elapsed-time allowance from the existing
 * durable AgentRunRecord entries. A graph invocation ID is also its AgentRunRecord ID.
 */
object WorkGraphBudgetPolicy {
    data class Allowance(
        val maxModelCalls: Int,
        val maxToolCalls: Int,
        val maxDurationMs: Long,
        val modelTimeoutMs: Long,
        val toolTimeoutMs: Long
    )

    fun allowance(
        job: WorkJobRecord,
        journal: WorkGraphExecutionRecord,
        runs: List<AgentRunRecord>,
        nodeId: String,
        at: Long = System.currentTimeMillis()
    ): Allowance {
        journal.validateFor(job)
        val graph = WorkflowGraph.fromJson(job.workflowGraphJson)
        val node = graph.nodes.singleOrNull { it.id == nodeId }
            ?: throw IllegalArgumentException("The requested node is not part of this Work graph.")
        val invocationIds = journal.invocations.map { it.invocationId }.toSet()
        val graphRuns = runs.filter { it.id in invocationIds }
        require(graphRuns.map { it.id }.distinct().size == graphRuns.size) {
            "The Work graph contains duplicate durable agent run identities."
        }
        val usedModelCalls = graphRuns.sumOf { it.modelCalls.coerceAtLeast(0) }
        val elapsedMs = graphRuns.sumOf { run ->
            val end = run.finishedAt.takeIf { it > 0L } ?: at
            (end - run.createdAt).coerceAtLeast(0L)
        }
        val remainingModelCalls = graph.budget.maxModelCalls - usedModelCalls
        val remainingDurationMs = graph.budget.maxDurationMs - elapsedMs
        require(remainingModelCalls > 0) { "The Work graph has exhausted its model-call budget." }
        require(remainingDurationMs >= 1_000L) { "The Work graph has exhausted its time budget." }
        val maxToolCalls = node.toolCapabilities.size.coerceAtMost(16)
        require(maxToolCalls > 0) { "The Work node has no explicitly granted callable tools." }
        val duration = minOf(node.timeoutMs, remainingDurationMs)
        require(duration >= 1_000L) { "The selected Work node has less than one second of its declared time budget remaining." }
        return Allowance(
            maxModelCalls = remainingModelCalls.coerceAtMost(20),
            maxToolCalls = maxToolCalls,
            maxDurationMs = duration,
            modelTimeoutMs = duration.coerceAtMost(5 * 60 * 1_000L),
            toolTimeoutMs = duration.coerceAtMost(5 * 60 * 1_000L)
        )
    }
}

package app.memo.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import app.memo.android.ui.MemoText as Text
import androidx.compose.material3.Text as RawText
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.memo.android.data.ActionApprovalRecord
import app.memo.android.data.AgentRunRecord
import app.memo.android.data.AgentRunContinuationPolicy
import app.memo.android.data.ChatMessageRecord
import app.memo.android.data.AppSnapshot
import app.memo.android.data.TaskRecord
import app.memo.android.data.TaskStatus
import app.memo.android.browser.BrowserWorkflowUiState
import app.memo.android.ui.components.EmptyState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveWorkspaceScreen(
    snapshot: AppSnapshot,
    browserState: BrowserWorkflowUiState,
    onOpenBrowser: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenApprovals: () -> Unit,
    onOpenWork: () -> Unit,
    onOpenTalk: (String) -> Unit,
    onContinueRun: (AgentRunRecord) -> Unit,
    onResumeTask: (TaskRecord) -> Unit
) {
    val activeJobs = snapshot.jobs
        .filter { it.status in setOf("RUNNING", "WAITING_FOR_USER", "NEEDS_REVIEW", "FAILED", "BLOCKED") }
        .sortedByDescending { it.updatedAt }
    val attentionTasks = snapshot.tasks
        .filter { it.status in setOf(TaskStatus.QUEUED, TaskStatus.RUNNING, TaskStatus.NEEDS_REVIEW, TaskStatus.FAILED, TaskStatus.BLOCKED) }
        .sortedByDescending { it.updatedAt }
    val reviewActions = snapshot.actionApprovals
        .filter { it.status in setOf("PENDING", "APPROVED", "IN_PROGRESS", "NEEDS_REVIEW") }
        .sortedByDescending { it.createdAt }
    val recentAgentRuns = snapshot.agentRuns.sortedByDescending { it.updatedAt }.take(6)
    val recentActivity = snapshot.activity.sortedByDescending { it.at }.take(10)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = MemoTokens.Spacing.pageMargin, vertical = MemoTokens.Spacing.md),
        verticalArrangement = Arrangement.spacedBy(MemoTokens.Spacing.md)
    ) {
        item {
            MemoPageHeader(
                title = "Doing",
                description = "See what needs you and what is in progress."
            )
        }
        val actionGroups = listOf(
            "Needs you" to snapshot.actionApprovals.filter { it.status == "PENDING" },
            "Doing" to snapshot.actionApprovals.filter { it.status in setOf("APPROVED", "IN_PROGRESS") },
            "Done with proof" to snapshot.actionApprovals.filter { verifiedActionProof(it, snapshot) != null },
            "Stuck" to snapshot.actionApprovals.filter {
                it.status in setOf("NEEDS_REVIEW", "FAILED") ||
                    (it.status == "COMPLETED" && verifiedActionProof(it, snapshot) == null)
            },
            "Parked" to snapshot.actionApprovals.filter { it.status in setOf("REJECTED", "EXPIRED", "CANCELLED", "INVALIDATED") }
        )
        actionGroups.forEach { (label, actions) ->
            item {
                MemoSectionHeading(label, supporting = "${actions.size}")
            }
            items(actions, key = { "action-group-${it.id}" }) { action ->
                MemoPanel {
                    Text(action.title, style = MaterialTheme.typography.titleMedium)
                    Text(action.destination, style = MaterialTheme.typography.bodySmall)
                    val proof = verifiedActionProof(action, snapshot)
                    if (proof != null) {
                        Text(proof.sourceUrl, style = MaterialTheme.typography.bodySmall)
                        Text(formatLiveTime(proof.capturedAt), style = MaterialTheme.typography.labelSmall)
                    }
                    if (proof == null) {
                        TextButton(onClick = onOpenApprovals) { Text("Review action") }
                    }
                }
            }
        }
        items(recentAgentRuns.filter { it.status == "NEEDS_REVIEW" }, key = { "run-" + it.id }) { run ->
            val continuation = AgentRunContinuationPolicy.assess(run)
            MemoPanel {
                Text(run.goal, style = MaterialTheme.typography.titleMedium)
                Text(continuation.reason, style = MaterialTheme.typography.bodyMedium)
                if (continuation.allowed) {
                    OutlinedButton(onClick = { onContinueRun(run) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text("Continue in Talk")
                    }
                }
            }
        }
        items(activeJobs, key = { "job-" + it.id }) { job ->
            MemoPanel {
                Text(job.title, style = MaterialTheme.typography.titleMedium)
                Text(job.goal.substringBefore("\n\nMemo route:").take(180), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onOpenWork, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Open")
                }
            }
        }
        items(attentionTasks, key = { "task-" + it.id }) { task ->
            MemoPanel {
                Text(task.title, style = MaterialTheme.typography.titleMedium)
                if (task.lastMessage.isNotBlank()) Text(task.lastMessage, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                OutlinedButton(onClick = { onResumeTask(task) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(if (task.status == TaskStatus.NEEDS_REVIEW || task.status == TaskStatus.FAILED || task.status == TaskStatus.BLOCKED) "Inspect before resuming" else "Open task")
                }
            }
        }
        if (snapshot.actionApprovals.isEmpty() && activeJobs.isEmpty() && attentionTasks.isEmpty()) {
            item { Text("Nothing needs your attention right now.", style = MaterialTheme.typography.bodyMedium) }
        }

    }
}


internal fun agentRunTimelineMessages(snapshot: AppSnapshot, run: AgentRunRecord): List<ChatMessageRecord> {
    val conversation = snapshot.conversations.firstOrNull { it.id == run.conversationId } ?: return emptyList()
    val runMarker = "Run ID: ${run.id}"
    return conversation.messages
        .asSequence()
        .filter { it.sourceType == "AGENT_EVENT" }
        .filter { message ->
            val metadataLine = message.content.lineSequence().lastOrNull()?.trim().orEmpty()
            metadataLine == runMarker || metadataLine.startsWith("$runMarker · ")
        }
        .sortedBy { it.createdAt }
        .toList()
}

@Composable
private fun AgentRunSummary(
    run: AgentRunRecord,
    eventMessages: List<ChatMessageRecord>,
    onOpenConversation: () -> Unit,
    onOpenApprovals: () -> Unit,
    onContinueRun: () -> Unit
) {
    val continuation = AgentRunContinuationPolicy.assess(run)
    val tone = when (run.status) {
        "NEEDS_REVIEW", "WAITING_FOR_APPROVAL" -> MemoStatusTone.WARNING
        "FAILED", "BLOCKED" -> MemoStatusTone.ERROR
        "COMPLETED" -> MemoStatusTone.INFO
        else -> MemoStatusTone.INFO
    }
    MemoPanel {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(run.goal, style = MaterialTheme.typography.titleSmall, maxLines = 3)
            MemoStatusTag(label = agentRunStatusLabel(run.status), tone = tone)
            if (run.parentRunId.isNotBlank()) {
                Text("Continues prior run", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (run.stage.isNotBlank()) {
                Text("Last recorded stage", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(run.stage, style = MaterialTheme.typography.bodySmall, maxLines = 3)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column {
                    Text("Model calls", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(run.modelCalls.toString(), style = MaterialTheme.typography.bodyMedium)
                }
                Column {
                    Text("Capability calls", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(run.toolCalls.toString(), style = MaterialTheme.typography.bodyMedium)
                }
                Column {
                    Text("Succeeded", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(run.successfulToolCalls.toString(), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Started", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatLiveTime(run.createdAt), style = MaterialTheme.typography.bodySmall)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Updated", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatLiveTime(run.updatedAt), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (run.lastEventType.isNotBlank()) {
                Text("Last durable event", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(run.lastEventType.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall)
            }
            if (run.lastToolId.isNotBlank()) {
                Text("Last capability", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(run.lastToolId, style = MaterialTheme.typography.bodySmall)
            }
            if (run.pendingApprovalCallId.isNotBlank()) {
                MemoStatusTag(label = "Approval call requires inspection", tone = MemoStatusTone.WARNING)
                Text("A pending approval reference is recorded. It is not reusable after restart.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (run.recoveryReason.isNotBlank()) Text(run.recoveryReason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (run.status == "NEEDS_REVIEW") {
                Text("This run is preserved as history. Memo will not replay its last step automatically.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                if (continuation.allowed) {
                    OutlinedButton(
                        onClick = onContinueRun,
                        modifier = Modifier.fillMaxWidth().height(MemoTokens.Spacing.minimumTouch)
                    ) {
                        Text("Continue in Talk")
                    }
                } else {
                    Text(continuation.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            if (run.finalMessage.isNotBlank()) {
                Text("Recorded final result", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                RawText(run.finalMessage, style = MaterialTheme.typography.bodySmall, maxLines = 4)
            }
            if (run.lastEvidenceReference.isNotBlank()) {
                Text("Latest evidence reference", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                RawText(run.lastEvidenceReference, style = MaterialTheme.typography.bodySmall)
            }
            MemoSectionHeading(
                "Execution timeline",
                supporting = "Recorded state, rationale, result and evidence for this run"
            )
            if (eventMessages.isEmpty()) {
                Text(
                    "No detailed event records are available. Open the originating conversation to inspect the full trace.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                eventMessages.takeLast(4).asReversed().forEach { event ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(formatLiveTime(event.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        RawText(event.content, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (eventMessages.size > 4) {
                    Text(
                        "Showing the latest four events. Open the conversation for the full trace.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onOpenConversation) { Text("Open conversation") }
                if (run.status in setOf("WAITING_FOR_APPROVAL", "NEEDS_REVIEW")) {
                    TextButton(onClick = onOpenApprovals) { Text("Review actions") }
                }
            }
        }
    }
}

private fun agentRunStatusLabel(status: String): String = when (status) {
    "RUNNING" -> "Running"
    "WAITING_FOR_APPROVAL" -> "Waiting for approval"
    "TOOL_RUNNING" -> "Using a capability"
    "FINALIZING" -> "Saving result"
    "COMPLETED" -> "Run ended — review result"
    "BLOCKED" -> "Blocked — action not executed"
    "LIMIT_REACHED" -> "Limit reached"
    "NEEDS_REVIEW" -> "Needs review"
    "FAILED" -> "Failed"
    "CANCELLED" -> "Stopped"
    else -> "Needs review"
}

@Composable
private fun ActionSummary(action: ActionApprovalRecord, onOpen: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(action.title, style = MaterialTheme.typography.titleSmall)
        Text(action.destination, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        MemoStatusTag(
            label = action.status.replace('_', ' '),
            tone = when (action.status) {
                "PENDING", "NEEDS_REVIEW" -> MemoStatusTone.WARNING
                "FAILED", "BLOCKED" -> MemoStatusTone.ERROR
                "COMPLETED", "SUCCEEDED" -> MemoStatusTone.WARNING
                else -> MemoStatusTone.INFO
            }
        )
                TextButton(onClick = onOpen) { Text("Review exact action") }
    }
}

private fun formatLiveTime(timestamp: Long): String = runCatching {
    SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault()).format(Date(timestamp))
}.getOrDefault("Unknown time")

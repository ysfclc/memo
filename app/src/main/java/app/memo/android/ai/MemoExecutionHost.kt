package app.memo.android.ai

import app.memo.android.browser.BrowserSession
import app.memo.android.browser.BrowserModelProviders
import app.memo.android.context.ContextCandidate
import app.memo.android.data.MemoWorkspaceViewModel
import app.memo.android.orchestration.AgentExecutionConfig
import app.memo.android.orchestration.AgentExecutionEngine
import app.memo.android.orchestration.AgentExecutionEvent
import app.memo.android.orchestration.AgentExecutionResult
import app.memo.android.orchestration.AgentPreModelRoute
import app.memo.android.orchestration.AgentModelProvider
import app.memo.android.orchestration.WorkflowCapabilityRef
import app.memo.android.orchestration.WorkGraphBudgetPolicy

sealed interface MemoExecutionProfile {
    data class Talk(
        val includeWorkspaceSearch: Boolean,
        val includeBrowserPageContent: Boolean
    ) : MemoExecutionProfile

    data class WorkStep(
        val toolCapabilities: List<WorkflowCapabilityRef>,
        val budget: WorkGraphBudgetPolicy.Allowance
    ) : MemoExecutionProfile
}

data class MemoExecutionRequest(
    val runId: String,
    val conversationId: String,
    val sourceMessageId: String,
    val goal: String,
    val conversationContext: String,
    val sourceExcerpt: String,
    val selectedModelId: String,
    val allowRemote: Boolean,
    val language: String,
    val contextCandidates: List<ContextCandidate>,
    val profile: MemoExecutionProfile
)

/** A deterministic browser request must not inherit private workspace context. */
internal fun isolateBrowserRequest(request: MemoExecutionRequest): Pair<MemoExecutionRequest, AgentPreModelRoute?> {
    val route = if (request.profile is MemoExecutionProfile.Talk)
        BrowserActionRequestRouter.resolve(request.goal, BrowserModelProviders.all) else null
    if (route == null) return request to null
    val profile = request.profile as MemoExecutionProfile.Talk
    return request.copy(
        conversationContext = "",
        contextCandidates = emptyList(),
        sourceExcerpt = request.goal,
        profile = profile.copy(includeWorkspaceSearch = false, includeBrowserPageContent = false)
    ) to route
}

/**
 * One application-owned composition boundary for every Talk/Work model-directed run.
 * It creates the shared engine, resolves real adapters and durably journals every event.
 * It owns no coroutine, run ID, scheduler or persistence store; MemoWorkspaceViewModel does.
 */
class MemoExecutionHost(
    private val viewModel: MemoWorkspaceViewModel,
    private val runtime: AiRuntimeViewModel,
    private val browser: BrowserSession
) {
    suspend fun execute(
        request: MemoExecutionRequest,
        onEvent: (AgentExecutionEvent) -> Unit = {}
    ): AgentExecutionResult {
        require(request.runId.isNotBlank() && request.conversationId.isNotBlank()) {
            "A Memo execution requires its durable run and conversation IDs."
        }
        require(request.sourceMessageId.isNotBlank() && request.goal.isNotBlank()) {
            "A Memo execution requires its exact source message and goal."
        }
        require(request.selectedModelId.isNotBlank()) { "Select an available intelligence provider before execution." }

        val (safeRequest, browserRoute) = isolateBrowserRequest(request)
        val (tools, config, allowRemote) = when (val profile = safeRequest.profile) {
            is MemoExecutionProfile.Talk -> Triple(
                MemoWorkspaceAgentTools.build(
                    viewModel = viewModel,
                    contextCandidates = safeRequest.contextCandidates,
                    includeWorkspaceSearch = profile.includeWorkspaceSearch,
                    sourceConversationId = request.conversationId,
                    sourceMessageId = request.sourceMessageId,
                    sourceExcerpt = safeRequest.sourceExcerpt,
                    browser = browser,
                    includeBrowserPageContent = profile.includeBrowserPageContent
                ),
                AgentExecutionConfig(),
                request.allowRemote
            )
            is MemoExecutionProfile.WorkStep -> {
                require(!request.allowRemote && request.selectedModelId != REMOTE_MODEL_ID) {
                    "Work artifact nodes must execute with the selected local model."
                }
                Triple(
                    MemoWorkspaceAgentTools.buildWorkStep(
                        viewModel = viewModel,
                        contextCandidates = safeRequest.contextCandidates,
                        sourceConversationId = request.conversationId,
                        sourceMessageId = request.sourceMessageId,
                        sourceExcerpt = safeRequest.sourceExcerpt,
                        toolCapabilities = profile.toolCapabilities,
                        browser = browser
                    ),
                    AgentExecutionConfig(
                        maxModelCalls = profile.budget.maxModelCalls,
                        maxToolCalls = profile.budget.maxToolCalls,
                        maxDurationMs = profile.budget.maxDurationMs,
                        modelTimeoutMs = profile.budget.modelTimeoutMs,
                        toolTimeoutMs = profile.budget.toolTimeoutMs
                    ),
                    false
                )
            }
        }

        val engine = AgentExecutionEngine(
            model = AgentModelProvider { systemPrompt, agentPrompt ->
                runtime.generateAgentTurn(
                    rawPrompt = agentPrompt,
                    systemInstruction = systemPrompt,
                    selectedModelId = request.selectedModelId,
                    allowRemote = allowRemote
                )
            },
            adapters = tools,
            config = config,
            preModelRoute = { browserRoute }
        )
        return engine.executeWithRunId(
            executionRunId = request.runId,
            goal = request.goal,
            conversationContext = safeRequest.conversationContext,
            onApprovalRequired = { approval -> viewModel.awaitAgentApproval(request.conversationId, approval) },
            onEvent = { event ->
                viewModel.updateAgentExecutionStage(event.summary)
                if (event.toolId.startsWith("browser.")) {
                    viewModel.markAgentBrowserActivity(request.conversationId)
                }
                val journalError = viewModel.appendAgentEventDurably(
                    runId = request.runId,
                    conversationId = request.conversationId,
                    content = agentEventTranscriptMessage(event, request.language),
                    event = event,
                    modelId = request.selectedModelId
                )
                if (journalError != null) {
                    throw IllegalStateException(
                        "Memo could not durably record its execution trace. No subsequent capability will be started. $journalError"
                    )
                }
                onEvent(event)
            }
        )
    }
}

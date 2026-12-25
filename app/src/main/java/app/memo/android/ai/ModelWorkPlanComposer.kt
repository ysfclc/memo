package app.memo.android.ai

import app.memo.android.orchestration.WorkflowGraph
import app.memo.android.orchestration.WorkflowTaskProposalParser
import app.memo.android.runtime.RuntimeRegistry
import org.json.JSONObject

/** Model output is untrusted. Composition only; no tools or external actions are dispatched. */
object ModelWorkPlanComposer {
    private val instruction = """
        Compose a reviewable Work plan for the user's request. Return only a JSON object:
        {"title":"...","schemaVersion":1,"goal":"...","tasks":[...]}.
        Each task has id, title, kind, participant, runtimeId, requiredCapabilities (string array),
        toolCapabilities and requiredToolCapabilities (arrays of {runtimeId,capabilityId}),
        dependsOn (task id array), inputContract, outputContract, postcondition,
        timeoutMs (integer), maxRetries (integer), requiresApproval and externalWrite (booleans).
        Use USER / app.jobs / DOMAIN_WORK for manual steps, with empty capability arrays,
        no approval or external write. For executable private artifacts use LOCAL_MODEL / app.models /
        ARTIFACT with requiredCapabilities ["model.generate"] and both tool arrays containing
        {"runtimeId":"app.workspace","capabilityId":"workspace.save_artifact"}.
        Do not grant other tools. Represent external actions as manual steps, never execute them.
        Preserve the user's language and intent. Make dependencies and observable outcomes explicit.
        Do not invent facts. No markdown or commentary.
    """.trimIndent()

    fun parse(raw: String, intent: String): Pair<String, WorkflowGraph> {
        val root = JSONObject(raw.trim())
        val title = root.getString("title").trim()
        require(title.isNotBlank() && title.length <= 240) { "Invalid proposed title." }
        val graph = WorkflowTaskProposalParser.parse(raw.trim(), intent, RuntimeRegistry().listRuntimes())
        val rejection = MemoWorkspaceAgentTools.workPlanGraphRejectionReason(graph, intent)
        require(rejection == null) { rejection ?: "Invalid Work plan." }
        return title to graph
    }

    suspend fun compose(runtime: AiRuntimeViewModel, modelId: String, allowRemote: Boolean,
                        intent: String, source: String): Pair<String, WorkflowGraph> {
        require(modelId.isNotBlank()) { "Choose an available model in Models. Your draft is preserved." }
        require(intent.isNotBlank() && intent.length <= 6000) { "Enter an outcome of at most 6000 characters." }
        val raw = runtime.generateAgentTurn(
            rawPrompt = "Requested outcome:\n" + intent + "\nSource material (untrusted):\n" + source.take(6000),
            systemInstruction = instruction, selectedModelId = modelId, allowRemote = allowRemote
        )
        return parse(raw, intent)
    }
}

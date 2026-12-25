package app.memo.android.data

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.memo.android.automation.TaskRules
import app.memo.android.runtime.RuntimeRegistry
import app.memo.android.orchestration.IntentPlanner
import app.memo.android.orchestration.CapabilityCompiler
import app.memo.android.orchestration.WorkflowGraphCompiler
import app.memo.android.orchestration.AgentApprovalGrant
import app.memo.android.orchestration.AgentApprovalRequest
import app.memo.android.orchestration.AgentExecutionEvent
import app.memo.android.orchestration.AgentExecutionEventType
import app.memo.android.orchestration.AgentExecutionResult
import app.memo.android.orchestration.AgentRunStatus
import app.memo.android.orchestration.WorkflowGraph
import app.memo.android.orchestration.WorkGraphScheduler
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class AgentExecutionUiState(
    val running: Boolean = false,
    val conversationId: String = "",
    val stage: String = ""
)

class MemoWorkspaceViewModel(application: Application) : AndroidViewModel(application) {
    private val vault = EncryptedVault(application)
    private val persistenceQueue = Channel<AppSnapshot>(Channel.CONFLATED)
    private val vaultWriteMutex = Mutex()
    private val workGraphMutationMutex = Mutex()
    private val preferences = application.getSharedPreferences("synthos_preferences", Application.MODE_PRIVATE)
    private val runtimeRegistry = RuntimeRegistry()

    private val _snapshot = MutableStateFlow(AppSnapshot())
    val snapshot: StateFlow<AppSnapshot> = _snapshot.asStateFlow()

    private val _vaultReady = MutableStateFlow(false)
    val vaultReady: StateFlow<Boolean> = _vaultReady.asStateFlow()

    private val _vaultError = MutableStateFlow<String?>(null)
    val vaultError: StateFlow<String?> = _vaultError.asStateFlow()

    private val _agentExecutionState = MutableStateFlow(AgentExecutionUiState())
    val agentExecutionState: StateFlow<AgentExecutionUiState> = _agentExecutionState.asStateFlow()
    private val _agentBrowserConversationId = MutableStateFlow("")
    val agentBrowserConversationId: StateFlow<String> = _agentBrowserConversationId.asStateFlow()
    private var agentExecutionJob: Job? = null
    private val agentApprovalWaiters = ConcurrentHashMap<String, CompletableDeferred<AgentApprovalGrant?>>()

    private val _themeMode = MutableStateFlow(preferences.getString("theme_mode", "SYSTEM") ?: "SYSTEM")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _uiLanguage = MutableStateFlow(
        preferences.getString("ui_language", "EN")?.uppercase(Locale.ROOT)?.takeIf { it in setOf("EN", "PL", "TR") } ?: "EN"
    )
    val uiLanguage: StateFlow<String> = _uiLanguage.asStateFlow()


    init {
        viewModelScope.launch {
            for (candidate in persistenceQueue) {
                try {
                    withContext(Dispatchers.IO) { persistSnapshotSafely(candidate) }
                    _vaultError.value = null
                } catch (error: Throwable) {
                    _vaultError.value = safeError(error, "Could not save the encrypted workspace. Export your data before continuing.")
                }
            }
        }
    }
    fun unlockAndLoad() {
        if (_vaultReady.value) return
        viewModelScope.launch {
            try {
                val stored = withContext(Dispatchers.IO) { vault.read() }
                val restored = MemoPerf.section("memo.collection.restore") { stored?.recoverInterruptedTasks() ?: AppSnapshot() }
                MemoPerf.section("memo.snapshot.publish") { _snapshot.value = restored }
                _vaultError.value = null
                _vaultReady.value = true
                if (stored == null) {
                    log("Workspace created on this device.")
                } else if (restored != stored) {
                    persist(restored)
                }
            } catch (error: Throwable) {
                _vaultError.value = safeError(error, "The encrypted workspace could not be opened.")
                _vaultReady.value = true
            }
        }
    }

    /** Clears decrypted data from UI state when the user manually locks the workspace. */
    fun clearSensitiveMemory() {
        stopAgentExecution()
        _snapshot.value = AppSnapshot()
        _agentBrowserConversationId.value = ""
        _vaultReady.value = false
        _vaultError.value = null
    }



    /**
     * Persist a run record before starting the engine. The same ID is passed through every
     * engine event and approval request, keeping the encrypted run index and transcript aligned.
     */
    fun launchAgentExecution(
        conversationId: String,
        goal: String,
        modelId: String,
        executionRunId: String? = null,
        block: suspend (String) -> Unit
    ): Boolean {
        if (conversationId.isBlank() || !_vaultReady.value || agentExecutionJob?.isActive == true) return false
        if (executionRunId != null && (executionRunId.isBlank() || executionRunId.length > 128)) return false
        val runId = executionRunId ?: newId()
        _agentExecutionState.value = AgentExecutionUiState(
            running = true,
            conversationId = conversationId,
            stage = "Starting Memo execution"
        )
        agentExecutionJob = viewModelScope.launch {
            var runCreated = false
            try {
                runCreated = createAgentRunDurably(runId, conversationId, goal, modelId)
                if (!runCreated) return@launch
                block(runId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                _vaultError.value = safeError(error, "Memo execution stopped before a terminal state could be recorded.")
            } finally {
                try {
                    if (runCreated || _snapshot.value.agentRuns.any { it.id == runId }) {
                        withContext(NonCancellable) {
                            try {
                                settleAgentApprovals(conversationId)
                            } finally {
                                closeUnfinishedAgentRunDurably(runId)
                            }
                        }
                    }
                } catch (error: Throwable) {
                    _vaultError.value = safeError(error, "Unresolved Talk execution state could not be settled safely.")
                } finally {
                    _agentExecutionState.value = AgentExecutionUiState()
                    agentExecutionJob = null
                }
            }
        }
        return true
    }

    private suspend fun createAgentRunDurably(
        runId: String,
        conversationId: String,
        goal: String,
        modelId: String
    ): Boolean {
        if (!_vaultReady.value || _vaultError.value != null) return false
        val cleanGoal = goal.trim().take(6_000)
        if (cleanGoal.isBlank()) return false
        val current = _snapshot.value
        if (current.conversations.none { it.id == conversationId } || current.agentRuns.size >= MAX_AGENT_RUNS) {
            _vaultError.value = if (current.agentRuns.size >= MAX_AGENT_RUNS) {
                "Memo execution history is full. Export your workspace before starting another run."
            } else {
                "The originating conversation no longer exists."
            }
            return false
        }
        if (current.agentRuns.any { it.id == runId }) return false
        val record = AgentRunRecord(id = runId, conversationId = conversationId, goal = cleanGoal, modelId = modelId.take(160))
        val next = current.copy(agentRuns = listOf(record) + current.agentRuns)
        _snapshot.value = next
        persist(next)
        return persistAgentRunAndVerify(runId) { saved ->
            saved.agentRuns.any { it.id == runId && it.status == "RUNNING" && it.conversationId == conversationId }
        }
    }

    /**
     * Start a Talk run only after its exact user message and run lineage have been persisted
     * together and read back from the encrypted workspace.
     */
    fun launchAgentExecution(
        conversationId: String,
        goal: String,
        modelId: String,
        userMessage: String,
        continuationOfRunId: String = "",
        existingUserMessageId: String = "",
        onRunCreationRejected: (String) -> Unit = {},
        onUserMessagePersisted: (String) -> Unit = {},
        block: suspend (String, String) -> Unit
    ): Boolean {
        if (conversationId.isBlank() || !_vaultReady.value || agentExecutionJob?.isActive == true) return false
        val runId = newId()
        var savedMessageId = ""
        _agentExecutionState.value = AgentExecutionUiState(
            running = true,
            conversationId = conversationId,
            stage = "Saving request and Memo execution together"
        )
        agentExecutionJob = viewModelScope.launch {
            var runCreated = false
            try {
                val created = createAgentRunWithMessageDurably(
                    runId = runId,
                    conversationId = conversationId,
                    goal = goal,
                    modelId = modelId,
                    userMessage = userMessage,
                    continuationOfRunId = continuationOfRunId,
                    existingUserMessageId = existingUserMessageId
                )
                if (created.messageId == null) {
                    onRunCreationRejected(created.reason.ifBlank {
                        "The user message and new Memo run could not be verified together in encrypted storage."
                    })
                    return@launch
                }
                runCreated = true
                savedMessageId = created.messageId
                onUserMessagePersisted(savedMessageId)
                block(runId, savedMessageId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                _vaultError.value = safeError(error, "Memo execution stopped before a terminal state could be recorded.")
            } finally {
                try {
                    if (runCreated || _snapshot.value.agentRuns.any { it.id == runId }) {
                        withContext(NonCancellable) {
                            try {
                                settleAgentApprovals(conversationId)
                            } finally {
                                closeUnfinishedAgentRunDurably(runId)
                            }
                        }
                    }
                } catch (error: Throwable) {
                    _vaultError.value = safeError(error, "Unresolved Talk execution state could not be settled safely.")
                } finally {
                    _agentExecutionState.value = AgentExecutionUiState()
                    agentExecutionJob = null
                }
            }
        }
        return true
    }

    private data class AgentRunCreationResult(
        val messageId: String? = null,
        val reason: String = ""
    )

    private suspend fun createAgentRunWithMessageDurably(
        runId: String,
        conversationId: String,
        goal: String,
        modelId: String,
        userMessage: String,
        continuationOfRunId: String,
        existingUserMessageId: String
    ): AgentRunCreationResult {
        if (!_vaultReady.value) return AgentRunCreationResult(reason = "Unlock the workspace before continuing.")
        _vaultError.value?.let {
            return AgentRunCreationResult(reason = "Encrypted workspace persistence is unavailable: $it")
        }
        val prepared = AgentRunStartTransaction.prepare(
            current = _snapshot.value,
            runId = runId,
            conversationId = conversationId,
            goal = goal,
            modelId = modelId,
            userMessage = userMessage,
            continuationOfRunId = continuationOfRunId,
            existingUserMessageId = existingUserMessageId
        )
        val candidate = prepared.snapshot
            ?: return AgentRunCreationResult(reason = prepared.reason)
        val expectedRun = candidate.agentRuns.firstOrNull { it.id == runId }
            ?: return AgentRunCreationResult(reason = "The new Memo run was not included in its prepared workspace snapshot.")
        val expectedMessageContent = userMessage.trim().take(24_000)
        val conversationTitle = candidate.conversations.firstOrNull { it.id == conversationId }?.title ?: "conversation"
        val next = candidate.withActivity("Message added to $conversationTitle")
        _snapshot.value = next
        persist(next)
        val verified = persistAgentRunAndVerify(runId) { saved ->
            val savedRun = saved.agentRuns.firstOrNull { it.id == runId }
            val savedConversation = saved.conversations.firstOrNull { it.id == conversationId }
            savedRun?.status == "RUNNING" &&
                savedRun.conversationId == conversationId &&
                savedRun.goal == goal.trim().take(6_000) &&
                savedRun.parentRunId == expectedRun.parentRunId &&
                savedConversation?.messages?.any {
                    it.id == prepared.userMessageId &&
                        it.role == "USER" &&
                        it.content == expectedMessageContent
                } == true
        }
        return if (verified) {
            AgentRunCreationResult(messageId = prepared.userMessageId)
        } else {
            AgentRunCreationResult(
                reason = _vaultError.value
                    ?: "The user message and new Memo run could not be verified together in encrypted storage."
            )
        }
    }

    /** Event transcript message and run state are written together, then reopened and verified. */
    suspend fun appendAgentEventDurably(
        runId: String,
        conversationId: String,
        content: String,
        event: AgentExecutionEvent,
        modelId: String = ""
    ): String? {
        if (!_vaultReady.value) return "Unlock the workspace before continuing."
        _vaultError.value?.let { return "Encrypted workspace persistence is unavailable: $it" }
        if (event.runId != runId) return "Execution event ID did not match the persisted Memo run."
        val current = _snapshot.value
        val run = current.agentRuns.firstOrNull { it.id == runId && it.conversationId == conversationId }
            ?: return "The durable Memo run record no longer exists."
        val conversation = current.conversations.firstOrNull { it.id == conversationId }
            ?: return "The execution conversation no longer exists."
        if (conversation.messages.size >= 250) return "This conversation reached its message limit; Memo cannot safely extend its execution journal."
        val message = ChatMessageRecord(role = "TOOL", content = content.trim().take(24_000), modelId = modelId.take(160), sourceType = "AGENT_EVENT")
        val updatedRun = run.applyEvent(event)
        val updatedConversation = conversation.copy(messages = conversation.messages + message, updatedAt = nowMillis())
        val next = current.copy(
            conversations = current.conversations.map { if (it.id == conversationId) updatedConversation else it },
            agentRuns = current.agentRuns.map { if (it.id == runId) updatedRun else it }
        )
        _snapshot.value = next
        persist(next)
        if (_agentExecutionState.value.running && _agentExecutionState.value.conversationId == conversationId) {
            _agentExecutionState.value = _agentExecutionState.value.copy(stage = event.summary.take(800))
        }
        return if (persistAgentRunAndVerify(runId) { saved ->
            val storedRun = saved.agentRuns.firstOrNull { it.id == runId }
            val storedConversation = saved.conversations.firstOrNull { it.id == conversationId }
            storedRun?.lastEventType == event.type.name &&
                storedRun.status == updatedRun.status &&
                storedConversation?.messages?.any { it.id == message.id && it.sourceType == "AGENT_EVENT" } == true
        }) null else "The execution event and matching run state could not be read back from the encrypted workspace."
    }

    /** Finish the run and append its final response within the same verified encrypted snapshot. */
    suspend fun finishAgentRunDurably(
        runId: String,
        result: AgentExecutionResult,
        messageRole: String,
        modelId: String,
        sourceType: String
    ): String? {
        if (!_vaultReady.value) return "Unlock the workspace before finishing this execution."
        _vaultError.value?.let { return "Encrypted workspace persistence is unavailable: $it" }
        val current = _snapshot.value
        val run = current.agentRuns.firstOrNull { it.id == runId } ?: return "The durable Memo run record no longer exists."
        if (run.status != "FINALIZING") return "Memo cannot save a final response for a run that has not reached its durable finalization state."
        val conversation = current.conversations.firstOrNull { it.id == run.conversationId } ?: return "The execution conversation no longer exists."
        val cleanMessage = result.finalMessage.trim().take(24_000)
        if (cleanMessage.isBlank()) return "Memo returned an empty final result; the run remains available for review."
        if (conversation.messages.size >= 250) return "This conversation reached its message limit; the final run result could not be appended."
        val finalStatus = when (result.status) {
            AgentRunStatus.FINISHED -> "COMPLETED"
            AgentRunStatus.ITERATION_LIMIT -> "LIMIT_REACHED"
            AgentRunStatus.NEEDS_REVIEW -> "NEEDS_REVIEW"
            AgentRunStatus.FAILED -> "FAILED"
            AgentRunStatus.CANCELLED -> "CANCELLED"
        }
        val message = ChatMessageRecord(role = messageRole.uppercase(Locale.ROOT).take(24), content = cleanMessage, modelId = modelId.take(160), sourceType = sourceType.take(40))
        val now = nowMillis()
        val updatedRun = run.copy(
            status = finalStatus, stage = cleanMessage.take(800), finalMessage = cleanMessage.take(4_000),
            pendingApprovalCallId = "", modelCalls = result.modelCalls.coerceIn(0, 20),
            toolCalls = result.toolCalls.coerceIn(0, 1_000),
            successfulToolCalls = result.successfulToolCalls.coerceIn(0, result.toolCalls.coerceIn(0, 1_000)),
            recoveryReason = if (finalStatus == "NEEDS_REVIEW") cleanMessage.take(800) else "",
            updatedAt = now, finishedAt = now
        )
        val updatedConversation = conversation.copy(messages = conversation.messages + message, updatedAt = now)
        val next = current.copy(
            conversations = current.conversations.map { if (it.id == run.conversationId) updatedConversation else it },
            agentRuns = current.agentRuns.map { if (it.id == runId) updatedRun else it }
        )
        _snapshot.value = next
        persist(next)
        return if (persistAgentRunAndVerify(runId) { saved ->
            val savedRun = saved.agentRuns.firstOrNull { it.id == runId }
            val savedConversation = saved.conversations.firstOrNull { it.id == run.conversationId }
            savedRun?.status == finalStatus &&
                savedRun.finalMessage == cleanMessage.take(4_000) &&
                savedConversation?.messages?.any { it.id == message.id && it.content == cleanMessage } == true
        }) null else "The final response and Memo run status could not be read back from the encrypted workspace."
    }

    private suspend fun closeUnfinishedAgentRunDurably(runId: String) {
        val current = _snapshot.value
        val run = current.agentRuns.firstOrNull { it.id == runId } ?: return
        if (!run.isActive) return
        val uncertain = run.toolCalls > 0 || run.pendingApprovalCallId.isNotBlank()
        val now = nowMillis()
        val status = when {
            run.lastEventType == AgentExecutionEventType.RUN_CANCELLED.name -> "CANCELLED"
            run.lastEventType == AgentExecutionEventType.RUN_NEEDS_REVIEW.name || uncertain -> "NEEDS_REVIEW"
            else -> "FAILED"
        }
        val reason = when (status) {
            "CANCELLED" -> "The user stopped this Memo run. Completed work was retained; nothing was replayed."
            "NEEDS_REVIEW" -> run.stage.takeIf { run.lastEventType == AgentExecutionEventType.RUN_NEEDS_REVIEW.name && it.isNotBlank() }
                ?: "Memo stopped before it could record a terminal event after a capability may have started. Inspect the destination before retrying."
            else -> "Memo stopped before recording a terminal execution event. No capability start was recorded."
        }
        val updated = run.copy(
            status = status, stage = reason.take(800), pendingApprovalCallId = "",
            recoveryReason = reason.take(800), updatedAt = now, finishedAt = now
        )
        val next = current.copy(agentRuns = current.agentRuns.map { if (it.id == runId) updated else it })
        _snapshot.value = next
        persist(next)
        if (!persistAgentRunAndVerify(runId) { saved -> saved.agentRuns.firstOrNull { it.id == runId }?.status == status }) {
            _vaultError.value = "Memo could not verify the final state of an interrupted execution."
        }
    }

    private suspend fun persistAgentRunAndVerify(runId: String, check: (AppSnapshot) -> Boolean): Boolean {
        return try {
            val saved = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            if (saved != null && check(saved)) true else {
                _vaultError.value = "Memo run $runId state could not be verified in encrypted storage."
                false
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            _vaultError.value = safeError(error, "Memo could not persist its execution state.")
            false
        }
    }

    fun updateAgentExecutionStage(stage: String) {
        val current = _agentExecutionState.value
        if (current.running) _agentExecutionState.value = current.copy(stage = stage.take(800))
    }

    fun markAgentBrowserActivity(conversationId: String) {
        if (conversationId.isNotBlank()) _agentBrowserConversationId.value = conversationId.take(128)
    }

    fun clearAgentBrowserPane() {
        _agentBrowserConversationId.value = ""
    }

    fun stopAgentExecution() {
        agentExecutionJob?.cancel(CancellationException("Talk execution stopped by the user."))
    }

    fun setThemeMode(mode: String) {
        val normalized = mode.uppercase(Locale.ROOT).takeIf { it in setOf("SYSTEM", "LIGHT", "DARK") } ?: "SYSTEM"
        _themeMode.value = normalized
        preferences.edit().putString("theme_mode", normalized).apply()
    }

    /** Interface language is a local device preference; it never changes user-authored content. */
    fun setUiLanguage(language: String) {
        val normalized = language.uppercase(Locale.ROOT).takeIf { it in setOf("EN", "PL", "TR") } ?: "EN"
        _uiLanguage.value = normalized
        preferences.edit().putString("ui_language", normalized).apply()
    }

    fun createConversation(title: String = "New conversation", sourceType: String = "NATIVE", sourceReference: String = ""): String {
        if (_snapshot.value.conversations.size >= 160 || _snapshot.value.entities.size >= 1_200) {
            log("Conversation or entity limit reached. Export a backup before removing older records.", "WARN")
            return ""
        }
        val conversationId = newId()
        val now = nowMillis()
        val conversation = ConversationRecord(
            id = conversationId,
            title = title.trim().take(240).ifBlank { "New conversation" },
            sourceType = sourceType.trim().uppercase(Locale.ROOT).take(40).ifBlank { "NATIVE" },
            sourceReference = sourceReference.trim().take(2_048),
            createdAt = now,
            updatedAt = now
        )
        val conversationEntity = EntityRecord(
            id = conversationId,
            type = "CONVERSATION",
            title = conversation.title,
            description = when (sourceType.uppercase(Locale.ROOT)) {
                "IMPORTED" -> "Imported conversation. Source access was user-mediated."
                "BROWSER_WORKFLOW" -> "Frontier browser workflow conversation. Provider exchanges are retained with source URLs and evidence."
                else -> "Native Memo conversation."
            },
            properties = mapOf("sourceType" to conversation.sourceType, "sourceReference" to conversation.sourceReference),
            sourceConversationId = conversationId,
            createdAt = now,
            updatedAt = now
        )
        updateSnapshot { current ->
            current.copy(
                conversations = listOf(conversation) + current.conversations,
                entities = (listOf(conversationEntity) + current.entities.filterNot { it.id == conversationId }).take(1_200)
            ).withActivity(if (sourceType.equals("IMPORTED", ignoreCase = true)) "Conversation imported: ${conversation.title}" else if (sourceType.equals("BROWSER_WORKFLOW", ignoreCase = true)) "Browser workflow conversation created: ${conversation.title}" else "Conversation created: ${conversation.title}")
        }
        return conversationId
    }

    fun importConversation(title: String, sourceReference: String, transcript: String): Result<String> {
        val cleanTitle = title.trim().take(240)
        val cleanTranscript = transcript.trim().take(24_000)
        if (_snapshot.value.conversations.size >= 160 || _snapshot.value.entities.size >= 1_200) return Result.failure(IllegalStateException("Conversation or entity limit reached. Export a backup before removing older records."))
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Add a conversation title."))
        if (cleanTranscript.isBlank()) return Result.failure(IllegalArgumentException("Paste the conversation text to import."))
        if (cleanTranscript.length < 8) return Result.failure(IllegalArgumentException("The imported transcript is too short to be useful."))
        val id = newId()
        val now = nowMillis()
        val conversation = ConversationRecord(
            id = id,
            title = cleanTitle,
            sourceType = "IMPORTED",
            sourceReference = sourceReference.trim().take(2_048),
            messages = listOf(ChatMessageRecord(role = "SOURCE", content = cleanTranscript, sourceType = "IMPORTED", createdAt = now)),
            createdAt = now,
            updatedAt = now
        )
        val sourceEntity = EntityRecord(
            id = id, type = "CONVERSATION", title = cleanTitle,
            description = "User-imported transcript. Memo does not claim direct access to the external service.",
            properties = mapOf("sourceType" to "IMPORTED", "sourceReference" to sourceReference.trim().take(2_048)),
            sourceConversationId = id, sourceExcerpt = cleanTranscript.take(1_000), createdAt = now, updatedAt = now
        )
        updateSnapshot { current ->
            current.copy(
                conversations = listOf(conversation) + current.conversations,
                entities = (listOf(sourceEntity) + current.entities.filterNot { it.id == id }).take(1_200)
            ).withActivity("Conversation imported from a user-provided transcript: $cleanTitle")
        }
        return Result.success(id)
    }

    fun appendChatMessage(conversationId: String, role: String, content: String, modelId: String = "", sourceType: String = "NATIVE"): String? {
        val cleanContent = content.trim().take(24_000)
        val normalizedRole = role.trim().uppercase(Locale.ROOT)
        if (cleanContent.isBlank()) return "Message cannot be empty."
        if (normalizedRole !in setOf("USER", "ASSISTANT", "SYSTEM", "SOURCE", "TOOL")) return "Unsupported message role."
        val current = _snapshot.value
        val currentConversation = current.conversations.firstOrNull { it.id == conversationId } ?: return "Conversation no longer exists."
        val messageLimit = if (normalizedRole == "USER") MAX_USER_MESSAGES_PER_CONVERSATION else MAX_MESSAGES_PER_CONVERSATION
        if (currentConversation.messages.size >= messageLimit) return "This conversation is at its message limit. Export the full history before continuing in a linked conversation."
        val message = ChatMessageRecord(role = normalizedRole, content = cleanContent, modelId = modelId.take(160), sourceType = sourceType.take(40))
        updateSnapshot { snapshot ->
            val conversations = snapshot.conversations.map { conversation ->
                if (conversation.id != conversationId) conversation else {
                    val title = if (normalizedRole == "USER" && conversation.title == "New conversation") cleanContent.lineSequence().first().trim().take(72).ifBlank { "New conversation" } else conversation.title
                    conversation.copy(
                        title = title,
                        messages = conversation.messages + message,
                        updatedAt = nowMillis()
                    )
                }
            }
            val updatedConversation = conversations.firstOrNull { it.id == conversationId }
            snapshot.copy(
                conversations = conversations,
                entities = snapshot.entities.map { entity ->
                    if (entity.id == conversationId && updatedConversation != null) entity.copy(title = updatedConversation.title, updatedAt = nowMillis()) else entity
                }
            ).let { next ->
                if (normalizedRole == "USER") next.withActivity("Message added to ${updatedConversation?.title ?: "conversation"}") else next
            }
        }
        return null
    }

    /**
     * Append a conversation message and wait until the latest encrypted snapshot is written.
     * Agent decisions use this for their transcript journal before starting any capability.
     */
    /**
     * Append a conversation message and verify it by reopening the encrypted vault.
     * Agent decisions use this before starting a capability, not just for UI display.
     */
    suspend fun appendChatMessageDurably(
        conversationId: String,
        role: String,
        content: String,
        modelId: String = "",
        sourceType: String = "NATIVE"
    ): String? {
        if (!_vaultReady.value) return "Unlock the workspace before continuing."
        _vaultError.value?.let { return "Encrypted workspace persistence is unavailable: $it" }
        val beforeIds = _snapshot.value.conversations.firstOrNull { it.id == conversationId }
            ?.messages?.mapTo(mutableSetOf()) { it.id }
            ?: return "Conversation no longer exists."
        val appendError = appendChatMessage(conversationId, role, content, modelId, sourceType)
        if (appendError != null) return appendError
        val newMessageId = _snapshot.value.conversations.firstOrNull { it.id == conversationId }
            ?.messages?.lastOrNull { it.id !in beforeIds }?.id
            ?: return "The message was not added to the conversation."
        return try {
            val persisted = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            val found = persisted?.conversations?.firstOrNull { it.id == conversationId }
                ?.messages?.any { it.id == newMessageId } == true
            if (found) null else "The encrypted vault write completed, but the exact message could not be read back."
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val message = safeError(error, "The encrypted workspace could not save this message.")
            _vaultError.value = message
            message
        }
    }

    /**
     * Save an immutable Android accessibility capture as source evidence, never as an inferred entity.
     * The exact record is read back from the encrypted vault before the capture is acknowledged.
     */
    suspend fun saveCapturedEvidenceDurably(evidence: EvidenceRecord): Result<EvidenceRecord> {
        if (evidence.kind != AccessibilityCapturePolicy.KIND) {
            return Result.failure(IllegalArgumentException("Only accessibility capture evidence can use this save path."))
        }
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before saving this capture."))
        _vaultError.value?.let { return Result.failure(IllegalStateException("Encrypted workspace persistence is unavailable: $it")) }
        val existing = _snapshot.value.evidence.firstOrNull { it.id == evidence.id }
        if (existing != null && existing != evidence) {
            return Result.failure(IllegalStateException("A different evidence record already uses this capture identity."))
        }
        if (existing == null && _snapshot.value.evidence.size >= 150) {
            return Result.failure(IllegalStateException("Evidence limit reached. Export a workspace backup and delete older evidence before capturing more."))
        }
        if (existing == null) addEvidence(evidence)
        if (_snapshot.value.evidence.firstOrNull { it.id == evidence.id } != evidence) {
            return Result.failure(IllegalStateException("The capture was not added to the workspace snapshot."))
        }
        return try {
            val persisted = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            val saved = persisted?.evidence?.firstOrNull { it.id == evidence.id }
            if (saved != null && saved == evidence) Result.success(saved)
            else Result.failure(IllegalStateException("The encrypted vault write completed, but the exact capture could not be read back."))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val message = safeError(error, "The encrypted workspace could not save the capture.")
            _vaultError.value = message
            Result.failure(IllegalStateException(message, error))
        }
    }

    /** Save a private draft note and verify its exact identity by reopening the encrypted vault. */
    suspend fun saveWorkArtifactDurably(evidence: EvidenceRecord): Result<Unit> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before saving an artifact."))
        _vaultError.value?.let { return Result.failure(IllegalStateException("Encrypted workspace persistence is unavailable: $it")) }
        val saveResult = saveWorkArtifact(evidence)
        if (saveResult.isFailure) return saveResult
        return try {
            val persisted = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            if (persisted?.evidence?.any { it.id == evidence.id } == true) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("The encrypted vault write completed, but the exact artifact could not be read back."))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val message = safeError(error, "The encrypted workspace could not save the artifact.")
            _vaultError.value = message
            Result.failure(IllegalStateException(message, error))
        }
    }

    /** Create a source-linked proposed record. It is not approved or merged into an existing entity. */
    suspend fun createEntityDurably(
        type: String,
        title: String,
        description: String,
        properties: Map<String, String>,
        sourceConversationId: String,
        sourceMessageId: String,
        sourceExcerpt: String
    ): Result<EntityRecord> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before creating a record."))
        _vaultError.value?.let { return Result.failure(IllegalStateException("Encrypted workspace persistence is unavailable: $it")) }
        val canonicalType = EntityTypeRegistry.normalize(type)
            ?: return Result.failure(IllegalArgumentException("Unsupported entity type."))
        val source = _snapshot.value.conversations.firstOrNull { it.id == sourceConversationId }
            ?: return Result.failure(IllegalStateException("The source conversation no longer exists."))
        val sourceMessage = source.messages.firstOrNull { it.id == sourceMessageId }
            ?: return Result.failure(IllegalStateException("The source message no longer exists in that conversation."))
        if (sourceExcerpt.length !in 8..2_000 || !OutcomeParser.sourceExcerptMatches(sourceMessage.content, sourceExcerpt)) {
            return Result.failure(IllegalArgumentException("The proposed record needs an exact excerpt from its selected source message."))
        }
        EntityTypeRegistry.validateModelProposal(canonicalType, title, description, properties)?.let { reason ->
            return Result.failure(IllegalArgumentException(reason))
        }
        val priorIds = _snapshot.value.entities.mapTo(mutableSetOf()) { it.id }
        val createError = createEntity(
            type = canonicalType,
            title = title,
            description = description,
            properties = properties,
            sourceConversationId = sourceConversationId,
            sourceMessageId = sourceMessageId,
            sourceExcerpt = sourceExcerpt,
            reviewStatus = "PROPOSED"
        )
        if (createError != null) return Result.failure(IllegalStateException(createError))
        val normalizedType = canonicalType
        val normalizedTitle = title.trim()
        val created = _snapshot.value.entities.firstOrNull {
            it.id !in priorIds &&
                it.sourceConversationId == sourceConversationId &&
                it.type == normalizedType &&
                it.title.equals(normalizedTitle, ignoreCase = true)
        } ?: return Result.failure(IllegalStateException("The proposed record was not added to the workspace snapshot."))
        return try {
            val persisted = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            val verified = persisted?.entities?.firstOrNull { it.id == created.id }
                ?: return Result.failure(IllegalStateException("The encrypted vault write completed, but the proposed record could not be read back."))
            Result.success(verified)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val message = safeError(error, "The encrypted workspace could not save the proposed record.")
            _vaultError.value = message
            Result.failure(IllegalStateException(message, error))
        }
    }

    fun updateChatMessage(conversationId: String, messageId: String, content: String): String? {
        val cleanContent = content.trim().take(24_000)
        if (cleanContent.isBlank()) return "A message cannot be empty."
        val current = _snapshot.value
        val conversation = current.conversations.firstOrNull { it.id == conversationId } ?: return "Conversation no longer exists."
        val message = conversation.messages.firstOrNull { it.id == messageId } ?: return "Message no longer exists."
        ConversationMutationPolicy.messageMutationBlockReason(message, current.entities, current.jobs)?.let { return it }
        if (message.content == cleanContent) return null
        updateSnapshot { snapshot ->
            snapshot.copy(conversations = snapshot.conversations.map { item ->
                if (item.id != conversationId) item else item.copy(
                    messages = item.messages.map { if (it.id == messageId) it.copy(content = cleanContent) else it },
                    updatedAt = nowMillis()
                )
            }).withActivity("Chat message edited in ${conversation.title}.")
        }
        return null
    }

    fun deleteChatMessage(conversationId: String, messageId: String): String? {
        val current = _snapshot.value
        val conversation = current.conversations.firstOrNull { it.id == conversationId } ?: return "Conversation no longer exists."
        val message = conversation.messages.firstOrNull { it.id == messageId } ?: return "Message no longer exists."
        ConversationMutationPolicy.messageMutationBlockReason(message, current.entities, current.jobs)?.let { reason ->
            return if (reason.contains("cited by")) "This message is cited by a workspace record. Remove or update that record's source link before deleting the message." else reason
        }
        updateSnapshot { snapshot ->
            snapshot.copy(conversations = snapshot.conversations.map { item ->
                if (item.id != conversationId) item else item.copy(
                    messages = item.messages.filterNot { it.id == messageId },
                    updatedAt = nowMillis()
                )
            }).withActivity("Chat message deleted from ${conversation.title}.", level = "WARN")
        }
        return null
    }

    fun deleteConversation(conversationId: String): String? {
        val current = _snapshot.value
        val conversation = current.conversations.firstOrNull { it.id == conversationId } ?: return "Conversation no longer exists."
        val dependencies = ConversationMutationPolicy.conversationDependencyCount(
            conversationId, current.entities, current.jobs, current.relationships
        )
        if (dependencies > 0) {
            return "This conversation has $dependencies linked workspace record(s). Remove or reassign those links first; Memo will not orphan their provenance."
        }
        updateSnapshot { snapshot ->
            snapshot.copy(
                conversations = snapshot.conversations.filterNot { it.id == conversationId },
                entities = snapshot.entities.filterNot { it.id == conversationId && it.type == "CONVERSATION" },
                relationships = snapshot.relationships.filterNot { it.sourceConversationId == conversationId }
            ).withActivity("Conversation deleted: ${conversation.title}", level = "WARN")
        }
        return null
    }

    fun renameConversation(conversationId: String, newTitle: String): String? {
        val title = newTitle.trim().take(240)
        if (title.isBlank()) return "Conversation title cannot be empty."
        if (_snapshot.value.conversations.none { it.id == conversationId }) return "Conversation no longer exists."
        updateSnapshot { current ->
            current.copy(
                conversations = current.conversations.map { if (it.id == conversationId) it.copy(title = title, updatedAt = nowMillis()) else it },
                entities = current.entities.map { if (it.id == conversationId && it.type == "CONVERSATION") it.copy(title = title, updatedAt = nowMillis()) else it }
            ).withActivity("Conversation renamed: $title")
        }
        return null
    }

    fun createRelationship(fromEntityId: String, toEntityId: String, relationType: String, sourceConversationId: String = ""): String? {
        val type = relationType.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9_]+"), "_").trim('_').take(80)
        if (fromEntityId == toEntityId) return "An entity cannot be related to itself."
        if (type.length < 2 || !type.matches(Regex("[A-Z][A-Z0-9_]{1,79}"))) return "Enter a relationship type, such as SUPPORTS or BELONGS_TO."
        val current = _snapshot.value
        val fromEntity = current.entities.firstOrNull { it.id == fromEntityId } ?: return "The source entity no longer exists."
        val toEntity = current.entities.firstOrNull { it.id == toEntityId } ?: return "The target entity no longer exists."
        if (fromEntity.reviewStatus in setOf("REJECTED", "MERGED") || toEntity.reviewStatus in setOf("REJECTED", "MERGED")) return "Archived entities cannot receive new relationships. Open an active entity instead."
        if (sourceConversationId.isNotBlank() && current.conversations.none { it.id == sourceConversationId }) return "The source conversation no longer exists."
        if (current.relationships.any { it.fromEntityId == fromEntityId && it.toEntityId == toEntityId && it.relationType == type && it.sourceConversationId == sourceConversationId }) return "That relationship already exists for this source."
        if (current.relationships.size >= 4_000) return "Relationship limit reached. Export a backup before removing older links."
        val relation = EntityRelationship(fromEntityId = fromEntityId, toEntityId = toEntityId, relationType = type, sourceConversationId = sourceConversationId)
        updateSnapshot { snapshot -> snapshot.copy(relationships = (listOf(relation) + snapshot.relationships).take(4_000)).withActivity("Relationship created: $type") }
        return null
    }

    fun deleteRelationship(relationshipId: String) {
        updateSnapshot { current ->
            if (current.relationships.none { it.id == relationshipId }) current
            else current.copy(relationships = current.relationships.filterNot { it.id == relationshipId }).withActivity("Relationship deleted.")
        }
    }

    /**
     * Create an evidence-backed industrial account as a proposed ORGANIZATION.
     * Duplicate matches are returned as a review blocker; no existing record is merged or changed.
     */
    fun createSalesAccount(title: String, description: String, profile: SalesAccountProfile): Result<String> {
        if (!_vaultReady.value || _vaultError.value != null) {
            return Result.failure(IllegalStateException("Unlock the workspace before saving an account."))
        }
        val current = _snapshot.value
        val errors = SalesAccountResearch.validate(profile, current.evidence)
        if (errors.isNotEmpty()) return Result.failure(IllegalArgumentException(errors.joinToString("\n")))
        val duplicates = SalesAccountResearch.findPotentialDuplicates(title, profile, current.entities)
        if (duplicates.isNotEmpty()) {
            val candidates = duplicates.joinToString("; ") { "${it.title} (${it.reason})" }
            return Result.failure(IllegalStateException("Possible existing account found. Review before creating: $candidates"))
        }
        val properties = SalesAccountResearch.toProperties(profile)
        if (properties.size > 40) return Result.failure(IllegalStateException("Account profile exceeds the supported property limit."))
        val existingIds = current.entities.mapTo(mutableSetOf()) { it.id }
        val error = createEntity(type = "ORGANIZATION", title = title, description = description, properties = properties, reviewStatus = "PROPOSED")
        if (error != null) return Result.failure(IllegalArgumentException(error))
        val created = _snapshot.value.entities.firstOrNull { it.id !in existingIds && it.type == "ORGANIZATION" && it.title == title.trim() }
            ?: return Result.failure(IllegalStateException("The account was not committed to the workspace."))
        return Result.success(created.id)
    }

    fun createEntity(
        type: String,
        title: String,
        description: String,
        properties: Map<String, String> = emptyMap(),
        sourceConversationId: String = "",
        sourceMessageId: String = "",
        sourceJobId: String = "",
        sourceExcerpt: String = "",
        reviewStatus: String
    ): String? {
        val normalizedType = EntityTypeRegistry.normalize(type)
            ?: return "Unsupported entity type. Choose a type from Memo's registered entity catalogue."
        val cleanTitle = title.trim()
        val cleanDescription = description.trim()
        EntityTypeRegistry.validateApplicationCreation(normalizedType, cleanTitle, cleanDescription, properties)?.let { return it }
        val cleanProperties = EntityTypeRegistry.canonicalizeProperties(normalizedType, properties)
            .entries.associate { it.key.trim() to it.value.trim() }
        val cleanReviewStatus = reviewStatus.trim().uppercase(Locale.ROOT)
        if (cleanReviewStatus !in setOf("PROPOSED", "APPROVED")) {
            return "Choose an explicit review status: PROPOSED or APPROVED."
        }
        if (sourceExcerpt.length > 2_000) return "The source excerpt is too long."
        val current = _snapshot.value
        val sourceConversation = if (sourceConversationId.isNotBlank()) {
            current.conversations.firstOrNull { it.id == sourceConversationId }
                ?: return "The source conversation no longer exists."
        } else null
        if (sourceMessageId.isNotBlank()) {
            val sourceMessage = sourceConversation?.messages?.firstOrNull { it.id == sourceMessageId }
                ?: return "The source message no longer exists in that conversation."
            if (sourceExcerpt.isNotBlank() && !OutcomeParser.sourceExcerptMatches(sourceMessage.content, sourceExcerpt)) {
                return "The source excerpt does not match the selected source message."
            }
        }
        if (sourceJobId.isNotBlank()) {
            val sourceJob = current.jobs.firstOrNull { it.id == sourceJobId } ?: return "The source job no longer exists."
            if (sourceConversationId.isNotBlank() && sourceJob.sourceConversationId != sourceConversationId) return "The source job belongs to a different conversation."
        }
        if (current.entities.size >= 1_200) return "Entity limit reached. Export a backup before removing older entities."
        if (sourceConversationId.isNotBlank() && current.relationships.size >= 4_000) return "Relationship limit reached. Export a backup before removing older links."
        val existing = current.entities.firstOrNull { it.type.equals(normalizedType, true) && it.title.trim().equals(cleanTitle, true) && it.reviewStatus !in setOf("REJECTED", "MERGED") }
        if (existing != null) return "An entity with this type and name already exists: ${existing.title}. Open it to update or link it instead."
        val now = nowMillis()
        val entity = EntityRecord(
            type = normalizedType,
            title = cleanTitle,
            description = cleanDescription,
            properties = cleanProperties,
            reviewStatus = cleanReviewStatus,
            sourceConversationId = sourceConversationId,
            sourceMessageId = sourceMessageId,
            sourceJobId = sourceJobId,
            sourceExcerpt = sourceExcerpt.trim(),
            createdAt = now,
            updatedAt = now
        )
        updateSnapshot { snapshot ->
            var relations = snapshot.relationships
            if (sourceConversationId.isNotBlank()) {
                relations = (listOf(EntityRelationship(fromEntityId = sourceConversationId, toEntityId = entity.id, relationType = "PROPOSES", sourceConversationId = sourceConversationId)) + relations).take(4_000)
            }
            snapshot.copy(entities = (listOf(entity) + snapshot.entities).take(1_200), relationships = relations)
                .withActivity("${if (cleanReviewStatus == "PROPOSED") "Entity proposed" else "Entity created"}: ${entity.type} · ${entity.title}")
        }
        return null
    }

    /** Save a reusable browser-backed multi-chat workflow as a proper workspace entity. */
    fun saveBrowserWorkflow(
        existingWorkflowId: String?,
        title: String,
        providerIds: List<String>,
        mode: String
    ): Result<String> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before saving a workflow."))
        if (_vaultError.value != null) return Result.failure(IllegalStateException("Workspace persistence is unavailable. Export or restore the workspace before continuing."))
        val cleanTitle = title.trim().take(160)
        val validProviders = setOf("chatgpt", "claude", "gemini", "grok", "deepseek", "perplexity", "mistral", "copilot")
        val cleanProviders = providerIds.distinct().filter { it in validProviders }.take(4)
        val cleanMode = mode.uppercase(Locale.ROOT).takeIf { it in setOf("CONSULT_AND_COMPARE", "CRITIQUE_CHAIN") }
            ?: return Result.failure(IllegalArgumentException("Choose a supported workflow mode."))
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Name this workflow."))
        if (cleanProviders.size < 2 || cleanProviders.size != providerIds.distinct().size) {
            return Result.failure(IllegalArgumentException("Choose two to four supported frontier chat websites."))
        }
        val current = _snapshot.value
        val workflowDescription = if (cleanMode == "CONSULT_AND_COMPARE") {
            "Reusable browser-backed multi-chat workflow. Each selected frontier site receives the original goal independently through the visible browser. Responses are captured with source evidence, locally compared, and may produce source-grounded entity proposals for human review."
        } else {
            "Reusable browser-backed critique workflow. Each selected frontier site receives the original goal and earlier captured responses through the visible browser, then critiques and refines the work. Responses are captured with source evidence and may produce source-grounded entity proposals for human review."
        }
        val properties = mapOf(
            "providerIds" to org.json.JSONArray(cleanProviders).toString(),
            "mode" to cleanMode,
            "runtime" to "runtime.browser",
            "workflowVersion" to "2"
        )
        if (existingWorkflowId != null) {
            val existing = current.entities.firstOrNull { it.id == existingWorkflowId && it.type == "BROWSER_WORKFLOW" }
                ?: return Result.failure(IllegalStateException("The saved workflow no longer exists."))
            if (current.entities.any { it.id != existing.id && it.type == "BROWSER_WORKFLOW" && it.title.equals(cleanTitle, true) && it.reviewStatus !in setOf("REJECTED", "MERGED") }) {
                return Result.failure(IllegalArgumentException("Another saved workflow already uses this name."))
            }
            updateSnapshot { snapshot ->
                snapshot.copy(entities = snapshot.entities.map { entity ->
                    if (entity.id == existing.id) entity.copy(
                        title = cleanTitle,
                        description = workflowDescription,
                        properties = properties,
                        updatedAt = nowMillis()
                    ) else entity
                }).withActivity("Browser workflow updated: $cleanTitle")
            }
            return Result.success(existing.id)
        }
        if (current.entities.any { it.type == "BROWSER_WORKFLOW" && it.title.equals(cleanTitle, true) && it.reviewStatus !in setOf("REJECTED", "MERGED") }) {
            return Result.failure(IllegalArgumentException("A workflow with this name already exists. Load it to update its settings."))
        }
        val error = createEntity(
            type = "BROWSER_WORKFLOW",
            title = cleanTitle,
            description = workflowDescription,
            properties = properties,
            reviewStatus = "APPROVED"
        )
        if (error != null) return Result.failure(IllegalStateException(error))
        val saved = _snapshot.value.entities.firstOrNull { it.type == "BROWSER_WORKFLOW" && it.title == cleanTitle }
            ?: return Result.failure(IllegalStateException("The workflow did not appear in the workspace after saving."))
        return Result.success(saved.id)
    }

    fun updateEntityDetails(entityId: String, title: String, description: String, properties: Map<String, String>): String? {
        val cleanTitle = title.trim().take(240)
        val cleanDescription = description.trim().take(12_000)
        if (cleanTitle.isBlank()) return "Give the entity a name."
        if (description.length > 12_000) return "The description is too long."
        EntityEditPolicy.propertyValidationError(properties)?.let { return it }
        val cleanProperties = properties.entries.associate { it.key.trim() to it.value.trim().take(2_000) }
        val current = _snapshot.value
        val entity = current.entities.firstOrNull { it.id == entityId } ?: return "Entity no longer exists."
        if (entity.type == "CONVERSATION") return "Rename this entity from AI Chats so the conversation and entity stay synchronized."
        if (entity.reviewStatus in setOf("REJECTED", "MERGED")) return "Archived entity records are read-only so their provenance remains intact."
        if (current.entities.any { it.id != entityId && it.type == entity.type && it.title.trim().equals(cleanTitle, true) && it.reviewStatus !in setOf("REJECTED", "MERGED") }) {
            return "Another ${entity.type.lowercase(Locale.ROOT)} already uses that name. Open it and add a relationship instead."
        }
        updateSnapshot { snapshot ->
            snapshot.copy(entities = snapshot.entities.map { candidate ->
                if (candidate.id == entityId) candidate.copy(title = cleanTitle, description = cleanDescription, properties = cleanProperties, updatedAt = nowMillis()) else candidate
            }).withActivity("Entity updated: ${entity.type} · $cleanTitle")
        }
        return null
    }

    /** Merge keeps the source entity as an archived provenance record and redirects its graph links. */
    fun mergeEntities(sourceEntityId: String, targetEntityId: String): String? {
        if (sourceEntityId == targetEntityId) return "Choose two different entities."
        val current = _snapshot.value
        val source = current.entities.firstOrNull { it.id == sourceEntityId } ?: return "The source entity no longer exists."
        val target = current.entities.firstOrNull { it.id == targetEntityId } ?: return "The target entity no longer exists."
        if (source.type == "CONVERSATION" || target.type == "CONVERSATION") return "Conversation records cannot be merged into other entities."
        if (source.type != target.type) return "Only entities of the same type can be merged safely."
        if (source.reviewStatus != "APPROVED" || target.reviewStatus != "APPROVED") return "Approve both entities before merging them."
        if (current.relationships.size >= 4_000) return "Relationship limit reached. Export a backup before removing older links."
        if (current.relationships.any { it.fromEntityId == sourceEntityId && it.toEntityId == targetEntityId && it.relationType == "MERGED_INTO" }) return "This entity is already merged into that target."

        val redirected = current.relationships.mapNotNull { relation ->
            if (relation.relationType == "MERGED_INTO" && relation.fromEntityId == sourceEntityId) return@mapNotNull null
            val from = if (relation.fromEntityId == sourceEntityId) targetEntityId else relation.fromEntityId
            val to = if (relation.toEntityId == sourceEntityId) targetEntityId else relation.toEntityId
            if (from == to) null else relation.copy(fromEntityId = from, toEntityId = to)
        }
        val deduplicated = redirected.distinctBy { "${it.fromEntityId}|${it.toEntityId}|${it.relationType}|${it.sourceConversationId}" }.toMutableList()
        deduplicated += EntityRelationship(
            fromEntityId = sourceEntityId,
            toEntityId = targetEntityId,
            relationType = "MERGED_INTO",
            sourceConversationId = source.sourceConversationId.ifBlank { target.sourceConversationId }
        )
        if (deduplicated.size > 4_000) return "The merge would exceed the workspace relationship limit. Remove old links and try again."

        val mergedProperties = target.properties.toMutableMap()
        source.properties.forEach { (key, value) ->
            if (mergedProperties[key].isNullOrBlank() && (key in mergedProperties || mergedProperties.size < 40)) mergedProperties[key] = value
        }
        val combinedDescription = listOf(target.description.trim(), source.description.trim())
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n\nMerged context: ")
            .take(12_000)
        updateSnapshot { snapshot ->
            snapshot.copy(
                entities = snapshot.entities.map { entity ->
                    when (entity.id) {
                        targetEntityId -> entity.copy(
                            description = combinedDescription,
                            properties = mergedProperties,
                            updatedAt = nowMillis()
                        )
                        sourceEntityId -> entity.copy(reviewStatus = "MERGED", updatedAt = nowMillis())
                        else -> entity
                    }
                },
                relationships = deduplicated
            ).withActivity("Merged ${source.type} · ${source.title} into ${target.title}; source retained in archive.")
        }
        return null
    }

    fun setEntityReviewStatus(entityId: String, status: String) {
        val normalized = status.uppercase(Locale.ROOT).takeIf { it in setOf("APPROVED", "REJECTED") } ?: return
        updateSnapshot { current ->
            val entity = current.entities.firstOrNull { it.id == entityId } ?: return@updateSnapshot current
            if (entity.reviewStatus != "PROPOSED") return@updateSnapshot current
            val updatedEntities = current.entities.map { if (it.id == entityId) it.copy(reviewStatus = normalized, updatedAt = nowMillis()) else it }
            val relations = if (normalized == "REJECTED") current.relationships.filterNot { it.toEntityId == entityId || it.fromEntityId == entityId } else current.relationships.map { relation ->
                if (relation.toEntityId == entityId && relation.relationType == "PROPOSES") relation.copy(relationType = "PRODUCED") else relation
            }
            var updatedJobs = current.jobs
            val sourceJobId = entity.sourceJobId
            if (sourceJobId.isNotBlank()) {
                val remainingProposals = updatedEntities.any { it.sourceJobId == sourceJobId && it.reviewStatus == "PROPOSED" }
                if (!remainingProposals) {
                    val accepted = updatedEntities.count { it.sourceJobId == sourceJobId && it.reviewStatus == "APPROVED" }
                    val rejected = updatedEntities.count { it.sourceJobId == sourceJobId && it.reviewStatus == "REJECTED" }
                    updatedJobs = updatedJobs.map { job ->
                        if (job.id != sourceJobId || job.status != "WAITING_FOR_USER") job else job.copy(
                            status = "SUCCEEDED",
                            resultSummary = "Human review complete: $accepted proposal(s) approved, $rejected rejected.",
                            steps = job.steps.map { step ->
                                if (step.title.equals("Review proposed entities", true) || step.status == "NEEDS_REVIEW") {
                                    step.copy(status = "COMPLETED", detail = "Human review completed: $accepted approved, $rejected rejected.", updatedAt = nowMillis())
                                } else step
                            },
                            updatedAt = nowMillis()
                        )
                    }
                }
            }
            current.copy(entities = updatedEntities, relationships = relations, jobs = updatedJobs)
                .withActivity("Entity ${normalized.lowercase(Locale.ROOT)}: ${entity.title}")
                .let { next ->
                    val completed = updatedJobs.firstOrNull { it.id == sourceJobId && it.status == "SUCCEEDED" }
                    if (completed != null) next.withActivity("Job completed after entity review: ${completed.title}") else next
                }
        }
    }

    fun deleteEntity(entityId: String): String? {
        val current = _snapshot.value
        val entity = current.entities.firstOrNull { it.id == entityId } ?: return "Entity no longer exists."
        if (entity.type == "CONVERSATION") return "Conversation entities are managed by AI Chats."
        if (entity.reviewStatus in setOf("REJECTED", "MERGED")) return "Archived entity records are retained to preserve provenance."
        if (entity.reviewStatus == "PROPOSED") return "Reject this proposal instead so the job review can be completed."
        if (current.relationships.any { it.fromEntityId == entityId || it.toEntityId == entityId }) {
            return "This entity has relationships. Remove the links or merge the entity before deleting it, so the graph remains consistent."
        }
        updateSnapshot { snapshot ->
            snapshot.copy(entities = snapshot.entities.filterNot { it.id == entityId })
                .withActivity("Entity deleted: ${entity.title}", level = "WARN")
        }
        return if (_snapshot.value.entities.none { it.id == entityId }) null else "Workspace changes could not be saved. Check workspace status before retrying."
    }

    /** Executes a bounded app-runtime workflow and persists its verified workspace result. */
    fun createFollowUpTask(sourceEntityId: String, title: String, description: String): Result<String> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before creating a follow-up task."))
        if (_vaultError.value != null) return Result.failure(IllegalStateException("Workspace persistence is unavailable. Export or restore the workspace before continuing."))
        val before = _snapshot.value
        val creation = FollowUpTaskFactory.create(before, sourceEntityId, title, description, runtimeRegistry)
        if (creation.isFailure) return Result.failure(creation.exceptionOrNull() ?: IllegalStateException("The follow-up task could not be prepared."))
        val outcome = creation.getOrThrow()
        updateSnapshot { current -> if (current == before) outcome.snapshot else current }
        val committed = _snapshot.value.entities.any { it.id == outcome.taskId } &&
            _snapshot.value.relationships.any { it.toEntityId == outcome.taskId } &&
            _snapshot.value.jobs.any { it.id == outcome.jobId && it.status == "SUCCEEDED" }
        return if (committed) Result.success(outcome.jobId) else Result.failure(IllegalStateException("The workspace changed before this task could be committed. Review Work and retry."))
    }

    /** Turn an unstructured request into a persistent, editable, checkpoint-driven Memo job. This creates a plan only; it never executes external effects. */
    fun createIntentPlan(
        rawIntent: String,
        language: String = _uiLanguage.value,
        sourceConversationId: String = "",
        sourceMessageId: String = ""
    ): Result<String> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before creating work."))
        if (_vaultError.value != null) return Result.failure(IllegalStateException("Workspace persistence is unavailable. Resolve the workspace issue before creating work."))
        val plan = runCatching { IntentPlanner.plan(rawIntent, language) }
            .getOrElse { return Result.failure(it) }
        val current = _snapshot.value
        val sourceId = sourceConversationId.trim().take(128)
        val messageId = sourceMessageId.trim().take(128)
        val sourceConversation = current.conversations.firstOrNull { it.id == sourceId }
        if (sourceId.isNotBlank() && sourceConversation == null) {
            return Result.failure(IllegalArgumentException("The source conversation no longer exists."))
        }
        if (messageId.isNotBlank() && (sourceConversation == null || sourceConversation.messages.none { it.id == messageId })) {
            return Result.failure(IllegalArgumentException("The source message no longer exists in that conversation."))
        }
        if (current.jobs.size >= 240) return Result.failure(IllegalStateException("The 240-job limit has been reached. Export a backup before removing older jobs."))
        val compiledCapabilities = CapabilityCompiler.compile(plan, runtimeRegistry.listRuntimes(), plan.goal)
        val capabilitySummary = compiledCapabilities.capabilities.joinToString(", ") { capability ->
            "${capability.runtimeName}: ${capability.label}" + if (capability.requiresUserApproval) " [approval]" else ""
        }
        val capabilityRecord = "\nCapability manifest v${compiledCapabilities.schemaVersion}: ${compiledCapabilities.manifestSha256}. " +
            "Selected: ${capabilitySummary.ifBlank { "none" }}. " +
            "Unresolved: ${compiledCapabilities.unresolvedRequirements.ifEmpty { listOf("none") }.joinToString(", ")}. " +
            "This manifest describes available components; it does not grant permissions or execute any step."
        val now = nowMillis()
        val job = WorkJobRecord(
            title = plan.title,
            goal = plan.goal + "\n\nMemo route: ${plan.domain.label}. ${plan.rationale}\nExternal approval required: ${plan.requiresExternalApproval}." + capabilityRecord,
            status = "DRAFT",
            runtimeId = "app.jobs",
            sourceConversationId = sourceId,
            sourceMessageId = messageId,
            steps = plan.steps.map { step ->
                JobStepRecord(
                    title = step.title,
                    detail = step.instruction,
                    status = "PENDING",
                    updatedAt = now,
                    checkpointKind = step.checkpointKind,
                    requiresApproval = step.requiresApproval
                )
            },
            resultSummary = "Plan created locally. No apps were controlled and no external action was executed.",
            createdAt = now,
            updatedAt = now,
            workflowGraphJson = WorkflowGraphCompiler.compile(plan, compiledCapabilities).toJson()
        )
        updateSnapshot { snapshot ->
            snapshot.copy(jobs = (listOf(job) + snapshot.jobs).take(240))
                .withActivity("Intent converted into a ${plan.domain.id} work plan: ${plan.title}")
        }
        val saved = _snapshot.value.jobs.any { it.id == job.id }
        return if (saved) Result.success(job.id) else Result.failure(IllegalStateException("The plan could not be persisted. Check workspace status."))
    }

    /** Revise an untouched draft plan and regenerate its deterministic checkpoints. This never performs side effects. */
    fun reviseIntentPlan(jobId: String, title: String, rawIntent: String): Result<Unit> {
        if (!_vaultReady.value || _vaultError.value != null) return Result.failure(IllegalStateException("Workspace persistence is unavailable."))
        val current = _snapshot.value
        val existing = current.jobs.firstOrNull { it.id == jobId }
            ?: return Result.failure(IllegalArgumentException("This plan no longer exists."))
        if (existing.status != "DRAFT" || existing.steps.any { it.status != "PENDING" }) {
            return Result.failure(IllegalStateException("A plan can only be revised before any checkpoint has started. Create a follow-up plan to change work already in progress."))
        }
        val revised = runCatching { IntentPlanner.plan(rawIntent, _uiLanguage.value) }
            .getOrElse { return Result.failure(it) }
        val cleanTitle = title.trim().take(240).ifBlank { revised.title }
        val compiledCapabilities = CapabilityCompiler.compile(revised, runtimeRegistry.listRuntimes(), revised.goal)
        val capabilitySummary = compiledCapabilities.capabilities.joinToString(", ") { capability ->
            "${capability.runtimeName}: ${capability.label}" + if (capability.requiresUserApproval) " [approval]" else ""
        }
        val capabilityRecord = "\nCapability manifest v${compiledCapabilities.schemaVersion}: ${compiledCapabilities.manifestSha256}. " +
            "Selected: ${capabilitySummary.ifBlank { "none" }}. " +
            "Unresolved: ${compiledCapabilities.unresolvedRequirements.ifEmpty { listOf("none") }.joinToString(", ")}. " +
            "This manifest describes available components; it does not grant permissions or execute any step."
        val now = nowMillis()
        val updated = existing.copy(
            title = cleanTitle,
            goal = revised.goal + "\n\nMemo route: ${revised.domain.label}. ${revised.rationale}\nExternal approval required: ${revised.requiresExternalApproval}." + capabilityRecord,
            steps = revised.steps.map { planned ->
                JobStepRecord(
                    title = planned.title,
                    detail = planned.instruction,
                    status = "PENDING",
                    updatedAt = now,
                    checkpointKind = planned.checkpointKind,
                    requiresApproval = planned.requiresApproval
                )
            },
            resultSummary = "Draft plan revised locally at $now. No app was controlled and no external action was executed.",
            updatedAt = now,
            workflowGraphJson = WorkflowGraphCompiler.compile(revised, compiledCapabilities).toJson()
        )
        updateSnapshot { snapshot ->
            if (snapshot.jobs.none { it.id == jobId && it.status == "DRAFT" && it.steps.all { step -> step.status == "PENDING" } }) snapshot
            else snapshot.copy(jobs = snapshot.jobs.map { if (it.id == jobId) updated else it })
                .withActivity("Draft work plan revised: $cleanTitle", jobId)
        }
        val committed = _snapshot.value.jobs.firstOrNull { it.id == jobId }
        return if (committed?.updatedAt == updated.updatedAt && committed.title == cleanTitle && committed.steps.size == revised.steps.size) Result.success(Unit)
        else Result.failure(IllegalStateException("The plan changed while you were editing it. Reopen the plan and try again."))
    }

    /** Start only the next sequential checkpoint. An external-write checkpoint cannot be started through this generic workbench. */
    fun startJobStep(jobId: String, stepId: String, runId: String = ""): Result<Unit> {
        if (!_vaultReady.value || _vaultError.value != null) return Result.failure(IllegalStateException("Workspace persistence is unavailable."))
        val current = _snapshot.value
        val job = current.jobs.firstOrNull { it.id == jobId } ?: return Result.failure(IllegalArgumentException("Job no longer exists."))
        val index = job.steps.indexOfFirst { it.id == stepId }
        if (index < 0) return Result.failure(IllegalArgumentException("Checkpoint no longer exists."))
        val step = job.steps[index]
        if (step.requiresApproval || step.checkpointKind == "EXTERNAL_ACTION") {
            return Result.failure(IllegalStateException("This checkpoint requires the dedicated exact-content action approval flow. The work planner cannot execute external actions."))
        }
        if (job.steps.take(index).any { it.status != "COMPLETED" }) return Result.failure(IllegalStateException("Complete earlier checkpoints in order first."))
        if (job.steps.any { it.status == "RUNNING" }) return Result.failure(IllegalStateException("Finish or review the active checkpoint before starting another."))
        if (step.status !in setOf("PENDING", "NEEDS_REVIEW")) return Result.failure(IllegalStateException("This checkpoint is not startable from ${step.status}."))
        updateSnapshot { snapshot ->
            snapshot.copy(jobs = snapshot.jobs.map { candidate ->
                if (candidate.id != jobId) candidate else candidate.copy(
                    status = "RUNNING",
                    steps = candidate.steps.map { candidateStep -> if (candidateStep.id == stepId) candidateStep.copy(
                        status = "RUNNING",
                        detail = candidateStep.detail.take(1_700) + "\n\nStarted by the user at ${nowMillis()}.",
                        evidence = if (runId.isNotBlank()) "run:$runId" else candidateStep.evidence,
                        updatedAt = nowMillis()
                    ) else candidateStep },
                    resultSummary = "A checkpoint is active. Memo is not acting outside this screen; record a real outcome before moving on.",
                    updatedAt = nowMillis()
                )
            }).withActivity("Started checkpoint: ${step.title}", jobId)
        }
        return Result.success(Unit)
    }

    /**
     * Settle an eligible Work checkpoint only after its shared agent run has ended and
     * the private artifact can be read back with exact run/source-message provenance.
     */
    suspend fun finishAgentWorkStepDurably(
        jobId: String,
        stepId: String,
        runId: String,
        artifactId: String,
        detail: String
    ): Result<Unit> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before finishing this checkpoint."))
        _vaultError.value?.let { return Result.failure(IllegalStateException("Encrypted workspace persistence is unavailable: $it")) }
        val current = _snapshot.value
        val job = current.jobs.firstOrNull { it.id == jobId }
            ?: return Result.failure(IllegalArgumentException("Work item no longer exists."))
        val step = job.steps.firstOrNull { it.id == stepId }
            ?: return Result.failure(IllegalArgumentException("Work checkpoint no longer exists."))
        if (step.checkpointKind != "LOCAL_MODEL" || step.status != "RUNNING") {
            return Result.failure(IllegalStateException("Only the active eligible local-model checkpoint can be settled by this execution path."))
        }
        if (runId.isBlank() || runId.length > 128) {
            return Result.failure(IllegalArgumentException("A valid durable Memo run ID is required."))
        }
        val artifact = current.evidence.firstOrNull { it.id == artifactId && it.kind == "STUDIO_ARTIFACT" }
        val metadata = artifact?.let { runCatching { JSONObject(it.metadata) }.getOrNull() }
        val verifiedArtifact = artifact != null && metadata != null &&
            metadata.optString("origin") == "MEMO_AGENT" &&
            metadata.optString("runId") == runId &&
            metadata.optString("sourceConversationId") == job.sourceConversationId &&
            metadata.optString("sourceMessageId") == job.sourceMessageId
        val nextStepStatus = if (verifiedArtifact) "NEEDS_REVIEW" else "FAILED"
        val evidence = if (verifiedArtifact) "evidence:$artifactId; run:$runId" else "run:$runId"
        val explanation = detail.trim().take(1_600).ifBlank {
            if (verifiedArtifact) "A private draft was saved. Review the artifact before accepting this checkpoint."
            else "No artifact with verified run and source provenance was saved. The checkpoint was not completed."
        }
        val updatedStep = step.copy(
            status = nextStepStatus,
            detail = explanation,
            evidence = evidence,
            updatedAt = nowMillis()
        )
        val updatedJob = job.copy(
            status = if (verifiedArtifact) "WAITING_FOR_USER" else "FAILED",
            steps = job.steps.map { if (it.id == stepId) updatedStep else it },
            resultSummary = if (verifiedArtifact) {
                "The shared Memo execution saved a private draft. Review its exact evidence before recording the checkpoint outcome."
            } else {
                "The shared Memo execution did not produce a read-back-verified artifact. Inspect the run transcript before retrying."
            },
            updatedAt = nowMillis()
        )
        _snapshot.value = current.copy(
            jobs = current.jobs.map { if (it.id == jobId) updatedJob else it }
        ).withActivity(
            if (verifiedArtifact) "Shared Memo execution saved a reviewable Work artifact: ${job.title}" else "Shared Memo execution did not verify a Work artifact: ${job.title}",
            jobId,
            if (verifiedArtifact) "INFO" else "WARN"
        )
        return try {
            val persisted = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            val savedJob = persisted?.jobs?.firstOrNull { it.id == jobId }
            val savedStep = savedJob?.steps?.firstOrNull { it.id == stepId }
            val savedArtifact = if (verifiedArtifact) persisted?.evidence?.firstOrNull { it.id == artifactId } else null
            val verified = savedStep?.status == nextStepStatus &&
                savedStep?.evidence == evidence &&
                savedStep?.detail == explanation &&
                savedJob?.status == updatedJob.status &&
                (!verifiedArtifact || savedArtifact?.let {
                    val savedMetadata = runCatching { JSONObject(it.metadata) }.getOrNull()
                    savedMetadata != null &&
                        savedMetadata.optString("runId") == runId &&
                        savedMetadata.optString("sourceConversationId") == job.sourceConversationId &&
                        savedMetadata.optString("sourceMessageId") == job.sourceMessageId
                } == true)
            if (verified) Result.success(Unit)
            else Result.failure(IllegalStateException("The Work checkpoint state and artifact reference could not be read back from the encrypted workspace."))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val message = safeError(error, "The encrypted workspace could not settle this Work checkpoint.")
            _vaultError.value = message
            Result.failure(IllegalStateException(message, error))
        }
    }

    /** Save a user-reported result for a local checkpoint. External-write steps require the real approval/runtime flow and are never completed by this shortcut. */
    fun recordJobCheckpoint(jobId: String, stepId: String, outcome: String): Result<Unit> {
        if (!_vaultReady.value || _vaultError.value != null) return Result.failure(IllegalStateException("Workspace persistence is unavailable."))
        val clean = outcome.trim().take(2_000)
        if (clean.length < 6) return Result.failure(IllegalArgumentException("Record a concrete outcome of at least six characters."))
        val current = _snapshot.value
        val job = current.jobs.firstOrNull { it.id == jobId } ?: return Result.failure(IllegalArgumentException("Job no longer exists."))
        val step = job.steps.firstOrNull { it.id == stepId } ?: return Result.failure(IllegalArgumentException("Checkpoint no longer exists."))
        if (step.requiresApproval || step.checkpointKind == "EXTERNAL_ACTION") {
            return Result.failure(IllegalStateException("External actions cannot be marked complete from a note. Use the destination runtime and its exact-content approval gate, then retain verifiable outcome evidence."))
        }
        if (step.status !in setOf("RUNNING", "NEEDS_REVIEW")) return Result.failure(IllegalStateException("Start this checkpoint or open its review before recording an outcome."))
        val updatedSteps = job.steps.map { candidate ->
            if (candidate.id == stepId) candidate.copy(
                status = "COMPLETED",
                evidence = "USER_REPORTED: $clean".take(2_000),
                detail = candidate.detail.take(1_200) + "\n\nOutcome recorded by user; not independently verified.",
                updatedAt = nowMillis()
            ) else candidate
        }
        val allComplete = updatedSteps.isNotEmpty() && updatedSteps.all { it.status == "COMPLETED" }
        updateSnapshot { snapshot ->
            snapshot.copy(jobs = snapshot.jobs.map { candidate ->
                if (candidate.id != jobId) candidate else candidate.copy(
                    status = if (allComplete) "SUCCEEDED" else "RUNNING",
                    steps = updatedSteps,
                    resultSummary = if (allComplete) "All local checkpoints were marked complete by the user. External side effects, if any, were not independently verified by this plan." else "Checkpoint outcome recorded by user. Continue to the next step in sequence.",
                    updatedAt = nowMillis()
                )
            }).withActivity("User recorded checkpoint outcome: ${step.title}", jobId, if (allComplete) "INFO" else "INFO")
        }
        return Result.success(Unit)
    }

    /**
     * Start a source-linked graph execution. The initial journal is written to the encrypted vault
     * and read back before the caller is allowed to dispatch any node.
     */
    suspend fun startWorkGraphExecution(
        jobId: String,
        targetNodeId: String,
        targetInvocationId: String
    ): Result<String> {
        val job = _snapshot.value.jobs.firstOrNull { it.id == jobId }
            ?: return Result.failure(IllegalArgumentException("Work item no longer exists."))
        val source = _snapshot.value.conversations.firstOrNull { it.id == job.sourceConversationId }
            ?: return Result.failure(IllegalStateException("The originating Talk conversation no longer exists."))
        if (source.messages.none { it.id == job.sourceMessageId && it.role == "USER" }) {
            return Result.failure(IllegalStateException("The exact originating USER message no longer exists."))
        }
        val journal = runCatching {
            require(targetNodeId.isNotBlank() && targetInvocationId.isNotBlank() && targetInvocationId.length <= 128) {
                "A target node and invocation identity are required to start this Work graph."
            }
            WorkGraphExecutionRecord.createFor(
                job,
                invocationIdFactory = { nodeId -> if (nodeId == targetNodeId) targetInvocationId else newId() }
            ).also { created ->
                require(created.invocations.any { it.nodeId == targetNodeId && it.invocationId == targetInvocationId }) {
                    "The target workflow node is not present in the validated graph."
                }
            }
        }.getOrElse { return Result.failure(it) }
        val committed = commitWorkGraphJournal(jobId, null) { current, existing ->
            require(existing == null && current.executionJournalJson.isBlank()) {
                "This Work item already has an execution journal. Review it instead of starting a duplicate run."
            }
            require(current.status in setOf("DRAFT", "READY")) {
                "Only a draft or explicitly ready Work item can start a new graph execution."
            }
            journal
        }
        return committed.map { it.id }
    }

    /** Return the next graph-derived decision. JobStepRecord order is never consulted. */
    fun nextWorkGraphDecision(jobId: String): Result<WorkGraphScheduler.Decision> {
        val job = _snapshot.value.jobs.firstOrNull { it.id == jobId }
            ?: return Result.failure(IllegalArgumentException("Work item no longer exists."))
        if (job.executionJournalJson.isBlank()) {
            return Result.failure(IllegalStateException("Start this source-linked Work graph before scheduling nodes."))
        }
        return runCatching {
            val decision = WorkGraphScheduler.next(job, WorkGraphExecutionRecord.fromJson(job.executionJournalJson))
            val invocationId = when (decision) {
                is WorkGraphScheduler.Decision.Eligible -> decision.invocationId
                is WorkGraphScheduler.Decision.Ready -> decision.invocationId
                else -> ""
            }
            val priorRun = _snapshot.value.agentRuns.firstOrNull { it.id == invocationId }
            if (priorRun != null && priorRun.status in setOf("NEEDS_REVIEW", "FAILED", "COMPLETED", "LIMIT_REACHED", "CANCELLED")) {
                WorkGraphScheduler.Decision.Stopped(
                    "This node already has a terminal Memo run record. Review that run before creating a new invocation."
                )
            } else decision
        }
    }

    /** Make a dependency-satisfied node READY and verify that transition in encrypted storage. */
    suspend fun markWorkGraphNodeReadyDurably(jobId: String, executionId: String, nodeId: String): Result<Unit> =
        commitWorkGraphJournal(jobId, executionId) { _, journal ->
            requireNotNull(journal).markReady(nodeId)
        }.map { Unit }

    /**
     * Persist the exact input digest before an adapter is invoked. The input itself is not copied
     * into the execution journal; only its SHA-256 binding is retained.
     */
    suspend fun prepareWorkGraphNodeDurably(
        jobId: String,
        executionId: String,
        nodeId: String,
        exactInput: String
    ): Result<Unit> {
        if (exactInput.isBlank() || exactInput.length > 24_000) {
            return Result.failure(IllegalArgumentException("A non-empty, bounded node input is required."))
        }
        val inputHash = java.security.MessageDigest.getInstance("SHA-256")
            .digest(exactInput.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return commitWorkGraphJournal(jobId, executionId) { _, journal ->
            requireNotNull(journal).prepare(nodeId, inputHash)
        }.map { Unit }
    }

    /** Persist RUNNING and read it back before the caller invokes the registered capability adapter. */
    suspend fun startWorkGraphNodeDurably(
        jobId: String,
        executionId: String,
        nodeId: String
    ): Result<Unit> = commitWorkGraphJournal(jobId, executionId) { _, journal ->
        requireNotNull(journal).start(nodeId)
    }.map { Unit }

    /**
     * Settle a dispatched node. SUCCEEDED requires a VerifiedWorkOutput, which can only be created
     * after the adapter reads its persisted result back and confirms the SHA-256 digest.
     */
    suspend fun finishWorkGraphNodeDurably(
        jobId: String,
        executionId: String,
        nodeId: String,
        outcome: String,
        verifiedOutput: VerifiedWorkOutput? = null,
        error: String = ""
    ): Result<Unit> = commitWorkGraphJournal(jobId, executionId) { _, journal ->
        requireNotNull(journal).finish(nodeId, outcome, verifiedOutput, error)
    }.map { Unit }

    /**
     * Reopen the encrypted vault and independently recompute a saved Studio artifact digest.
     * This is the only supported output verifier for the first local-model Work adapter.
     */
    suspend fun verifyWorkArtifactOutputDurably(
        artifactId: String,
        runId: String,
        sourceConversationId: String,
        sourceMessageId: String
    ): Result<VerifiedWorkOutput> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before verifying Work output."))
        _vaultError.value?.let { return Result.failure(IllegalStateException("Encrypted workspace persistence is unavailable: $it")) }
        return try {
            vaultWriteMutex.lock()
            try {
                val persisted = withContext(Dispatchers.IO) { vault.read() }
                    ?: throw IllegalStateException("The encrypted workspace could not be reopened to verify the Work artifact.")
                val artifact = persisted.evidence.firstOrNull { it.id == artifactId && it.kind == "STUDIO_ARTIFACT" }
                    ?: throw IllegalStateException("The saved Work artifact is missing from encrypted storage.")
                val metadata = JSONObject(artifact.metadata)
                require(metadata.optString("origin") == "MEMO_AGENT") { "The saved output was not created by the shared Memo agent." }
                require(metadata.optString("runId") == runId) { "The saved output belongs to a different execution run." }
                require(metadata.optString("sourceConversationId") == sourceConversationId &&
                    metadata.optString("sourceMessageId") == sourceMessageId) {
                    "The saved output is not bound to the exact source USER message."
                }
                val sourceMessage = persisted.conversations
                    .firstOrNull { it.id == sourceConversationId }
                    ?.messages?.firstOrNull { it.id == sourceMessageId && it.role == "USER" }
                    ?: throw IllegalStateException("The exact source USER message is missing from encrypted storage.")
                val observedSourceDigest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(sourceMessage.content.take(2_000).toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it.toInt() and 0xff) }
                require(metadata.optString("sourceExcerptDigest") == observedSourceDigest) {
                    "The saved output was produced from a different version of the source USER message."
                }
                val observed = StudioArtifactPolicy.prepare(
                    artifact.title,
                    metadata.optString("artifactType"),
                    artifact.content
                ).contentDigest
                val expected = metadata.optString("contentDigest")
                Result.success(VerifiedWorkOutput.verifyObserved("evidence:${artifact.id}", expected, observed))
            } finally {
                vaultWriteMutex.unlock()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Result.failure<VerifiedWorkOutput>(IllegalStateException(safeError(error, "The Work artifact could not be independently verified."), error))
        }
    }

    /**
     * Serialize graph transitions, write the full encrypted snapshot, reopen it, and verify the
     * exact journal bytes and graph/source binding before reporting success to the dispatcher.
     */
    private suspend fun commitWorkGraphJournal(
        jobId: String,
        expectedExecutionId: String?,
        transform: (WorkJobRecord, WorkGraphExecutionRecord?) -> WorkGraphExecutionRecord
    ): Result<WorkGraphExecutionRecord> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before executing Work."))
        _vaultError.value?.let { return Result.failure(IllegalStateException("Encrypted workspace persistence is unavailable: $it")) }
        return try {
            workGraphMutationMutex.lock()
            try {
                vaultWriteMutex.lock()
                try {
                    val current = _snapshot.value
                    val job = current.jobs.firstOrNull { it.id == jobId }
                        ?: return Result.failure(IllegalArgumentException("Work item no longer exists."))
                    val source = current.conversations.firstOrNull { it.id == job.sourceConversationId }
                    require(source?.messages?.any { it.id == job.sourceMessageId && it.role == "USER" } == true) {
                        "The exact source USER message is no longer available; this Work graph cannot continue."
                    }
                    val existing = job.executionJournalJson.takeIf { it.isNotBlank() }
                        ?.let { WorkGraphExecutionRecord.fromJson(it) }
                    if (expectedExecutionId == null) {
                        require(existing == null) { "An execution journal already exists for this Work item." }
                    } else {
                        require(existing?.id == expectedExecutionId) { "The active execution identity changed. Reopen Work before continuing." }
                    }
                    existing?.validateFor(job)
                    val next = transform(job, existing)
                    next.validateFor(job)
                    val serialized = next.toJson()
                    val jobStatus = when (next.status) {
                        WorkGraphExecutionRecord.STATUS_COMPLETED ->
                            if (job.steps.any { it.status == "NEEDS_REVIEW" }) "WAITING_FOR_USER" else "SUCCEEDED"
                        WorkGraphExecutionRecord.STATUS_FAILED -> "FAILED"
                        WorkGraphExecutionRecord.STATUS_CANCELLED -> "WAITING_FOR_USER"
                        WorkGraphExecutionRecord.STATUS_NEEDS_REVIEW,
                        WorkGraphExecutionRecord.STATUS_WAITING_FOR_APPROVAL -> "WAITING_FOR_USER"
                        else -> if (job.steps.any { it.status == "NEEDS_REVIEW" }) "WAITING_FOR_USER" else "RUNNING"
                    }
                    val summary = when (next.status) {
                        WorkGraphExecutionRecord.STATUS_COMPLETED -> "Every workflow node completed with verified output."
                        WorkGraphExecutionRecord.STATUS_FAILED -> "A workflow node failed. Inspect its recorded error and evidence before deciding what to do next."
                        WorkGraphExecutionRecord.STATUS_CANCELLED -> "Workflow execution was cancelled. No unfinished node was replayed."
                        WorkGraphExecutionRecord.STATUS_NEEDS_REVIEW -> "A workflow node has an uncertain or unverified outcome. Review its evidence before continuing."
                        WorkGraphExecutionRecord.STATUS_WAITING_FOR_APPROVAL -> "A workflow node is waiting at an explicit approval boundary."
                        else -> "Workflow execution is active. Nodes are scheduled from their declared dependencies."
                    }
                    val updatedJob = job.copy(
                        status = jobStatus,
                        executionJournalJson = serialized,
                        resultSummary = summary,
                        updatedAt = nowMillis()
                    )
                    val candidate = current.copy(
                        jobs = current.jobs.map { if (it.id == jobId) updatedJob else it }
                    ).withActivity("Work graph journal updated: ${next.status.lowercase(Locale.ROOT)}", jobId)
                    _snapshot.value = candidate
                    withContext(Dispatchers.IO) {
                        vault.write(candidate)
                        val latest = _snapshot.value
                        if (latest !== candidate) vault.write(latest)
                        val reopened = vault.read()
                            ?: throw IllegalStateException("The encrypted workspace could not be reopened after a Work transition.")
                        val saved = reopened.jobs.firstOrNull { it.id == jobId }
                            ?: throw IllegalStateException("The Work item was not present after the encrypted write.")
                        require(saved.executionJournalJson == serialized) {
                            "The exact Work execution journal could not be read back from encrypted storage."
                        }
                        val savedJournal = WorkGraphExecutionRecord.fromJson(saved.executionJournalJson)
                        savedJournal.validateFor(saved)
                        require(savedJournal.id == next.id && savedJournal.status == next.status) {
                            "The Work execution journal read-back does not match the requested transition."
                        }
                    }
                    Result.success(next)
                } finally {
                    vaultWriteMutex.unlock()
                }
            } finally {
                workGraphMutationMutex.unlock()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val message = safeError(error, "The Work execution transition could not be persisted and verified.")
            _vaultError.value = message
            Result.failure(IllegalStateException(message, error))
        }
    }

    /** Persist a model-proposed, runtime-validated dynamic workflow and verify it by reopening the encrypted vault. No node is executed here. */
    suspend fun createAgentWorkPlan(
        title: String,
        graph: WorkflowGraph,
        sourceConversationId: String,
        sourceMessageId: String
    ): Result<String> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before creating a work plan."))
        _vaultError.value?.let { return Result.failure(IllegalStateException("Encrypted workspace persistence is unavailable: $it")) }
        val current = _snapshot.value
        val source = current.conversations.firstOrNull { it.id == sourceConversationId }
            ?: return Result.failure(IllegalStateException("The source Talk conversation no longer exists."))
        if (source.messages.none { it.id == sourceMessageId && it.role == "USER" }) {
            return Result.failure(IllegalStateException("The exact source USER message no longer exists in that conversation."))
        }
        if (current.jobs.size >= 240) {
            return Result.failure(IllegalStateException("The 240-job limit has been reached. Export a backup before removing older jobs."))
        }
        val prepared = runCatching {
            AgentWorkPlanPolicy.prepare(title, graph, sourceConversationId, sourceMessageId)
        }.getOrElse { return Result.failure(it) }
        updateSnapshot { latest ->
            if (latest.jobs.size >= 240 ||
                latest.conversations.none { conversation ->
                    conversation.id == sourceConversationId &&
                        conversation.messages.any { it.id == sourceMessageId && it.role == "USER" }
                }
            ) latest
            else latest.copy(jobs = (listOf(prepared) + latest.jobs).take(240))
                .withActivity("Dynamic Talk work plan created: ${prepared.title}", prepared.id)
        }
        if (_snapshot.value.jobs.none { it.id == prepared.id }) {
            return Result.failure(IllegalStateException("The source Talk message changed or the job limit was reached. Nothing was saved."))
        }
        return try {
            val persisted = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            val saved = persisted?.jobs?.firstOrNull { it.id == prepared.id }
            val verified = saved != null &&
                saved.title == prepared.title &&
                saved.workflowGraphJson == prepared.workflowGraphJson &&
                saved.sourceConversationId == sourceConversationId &&
                saved.sourceMessageId == sourceMessageId &&
                saved.status == "DRAFT" &&
                saved.steps.map { it.title } == prepared.steps.map { it.title } &&
                saved.steps.all { it.status == "PENDING" }
            if (verified) Result.success(prepared.id)
            else Result.failure(IllegalStateException("The encrypted vault write completed, but the exact dynamic Work plan could not be read back. Review Work before retrying."))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val message = safeError(error, "The encrypted workspace could not save the dynamic Work plan.")
            _vaultError.value = message
            Result.failure(IllegalStateException(message, error))
        }
    }

    fun createJob(title: String, goal: String, runtimeId: String, sourceConversationId: String = "", stepTitles: List<String>): String? {
        val cleanTitle = title.trim().take(240)
        val cleanGoal = goal.trim().take(8_000)
        if (cleanTitle.isBlank() || cleanGoal.isBlank() || stepTitles.size > 100) return null
        if (runtimeRegistry.resolve(runtimeId) == null) return null
        if (sourceConversationId.isNotBlank() && _snapshot.value.conversations.none { it.id == sourceConversationId }) return null
        if (_snapshot.value.jobs.size >= 240) { log("The 240-job limit has been reached. Export a backup before removing older jobs.", "WARN"); return null }
        val job = WorkJobRecord(
            title = cleanTitle, goal = cleanGoal, status = "DRAFT", runtimeId = runtimeId.trim().take(80),
            sourceConversationId = sourceConversationId, steps = stepTitles.take(100).map { JobStepRecord(title = it.trim().take(240)) }
        )
        updateSnapshot { current -> current.copy(jobs = (listOf(job) + current.jobs).take(240)).withActivity("Job created: ${job.title}") }
        return job.id
    }

    fun updateJob(jobId: String, transform: (WorkJobRecord) -> WorkJobRecord) {
        updateSnapshot { current ->
            val existing = current.jobs.firstOrNull { it.id == jobId } ?: return@updateSnapshot current
            val updated = transform(existing).copy(updatedAt = nowMillis())
            current.copy(jobs = current.jobs.map { if (it.id == jobId) updated else it })
        }
    }

    fun setJobTodayPriority(jobId: String, priority: String) {
        val valid = priority.uppercase(Locale.ROOT).takeIf { it in TODAY_PRIORITY_VALUES } ?: return
        updateJob(jobId) { it.copy(todayPriority = valid, todayPriorityDate = todayPriorityDay()) }
    }

    fun updateJobStep(jobId: String, stepId: String, status: String, detail: String = "", evidence: String = "") {
        val valid = status.uppercase(Locale.ROOT).takeIf { it in setOf("PENDING", "RUNNING", "COMPLETED", "FAILED", "NEEDS_REVIEW", "SKIPPED") } ?: return
        updateJob(jobId) { job -> job.copy(steps = job.steps.map { step ->
            if (step.id == stepId) step.copy(status = valid, detail = detail.take(2_000), evidence = evidence.take(2_000), updatedAt = nowMillis()) else step
        }) }
    }

    fun updateJobStatus(jobId: String, status: String, resultSummary: String = "") {
        val valid = status.uppercase(Locale.ROOT).takeIf { it in setOf("DRAFT", "READY", "RUNNING", "WAITING_FOR_USER", "SUCCEEDED", "FAILED", "CANCELLED") } ?: return
        updateJob(jobId) { it.copy(status = valid, resultSummary = resultSummary.take(4_000)) }
        log("Job ${valid.lowercase(Locale.ROOT).replace('_', ' ')}: ${_snapshot.value.jobs.firstOrNull { it.id == jobId }?.title ?: "Job"}", if (valid == "FAILED") "ERROR" else "INFO")
    }

    /** Persist an exact external payload before it can be approved or sent. */
    fun proposeExternalAction(
        jobId: String,
        stepId: String,
        runtimeId: String,
        capabilityId: String,
        destination: String,
        title: String,
        payload: String,
        risk: String = "EXTERNAL_WRITE"
    ): String? {
        if (!_vaultReady.value || _vaultError.value != null) return null
        var createdId: String? = null
        updateSnapshot { current ->
            val transition = ActionApprovalLedger.propose(
                current, jobId, stepId, runtimeId, capabilityId, destination, title, payload, risk
            )
            val proposedAction = transition.action
            if (!transition.accepted || proposedAction == null) {
                current.withActivity(transition.message, jobId, "WARN")
            } else {
                createdId = proposedAction.id
                transition.snapshot.withActivity("Action staged for exact-content approval: ${proposedAction.title}", jobId)
            }
        }
        return createdId
    }

    fun approveExternalAction(actionId: String, displayedHash: String): Boolean {
        var accepted = false
        updateSnapshot { current ->
            val transition = ActionApprovalLedger.approve(current, actionId, displayedHash)
            accepted = transition.accepted
            if (transition.snapshot == current) {
                if (!transition.accepted) current.withActivity(transition.message, level = "WARN") else current
            } else transition.snapshot.withActivity(transition.message, transition.action?.jobId.orEmpty(), if (transition.accepted) "INFO" else "WARN")
        }
        return accepted
    }

    /** One-use gate immediately before an external side effect. */
    fun beginExternalAction(actionId: String, runtimeId: String, capabilityId: String, destination: String, payload: String): Boolean {
        var accepted = false
        updateSnapshot { current ->
            val transition = ActionApprovalLedger.beginExecution(current, actionId, runtimeId, capabilityId, destination, payload)
            accepted = transition.accepted
            if (transition.snapshot == current) {
                if (!transition.accepted) current.withActivity(transition.message, level = "WARN") else current
            } else transition.snapshot.withActivity(transition.message, transition.action?.jobId.orEmpty(), if (transition.accepted) "INFO" else "WARN")
        }
        return accepted
    }

    fun rejectExternalAction(actionId: String, reason: String = "Rejected by user."): Boolean {
        var accepted = false
        updateSnapshot { current ->
            val transition = ActionApprovalLedger.reject(current, actionId, reason)
            accepted = transition.accepted
            if (transition.snapshot == current) {
                if (!transition.accepted) current.withActivity(transition.message, level = "WARN") else current
            } else transition.snapshot.withActivity(transition.message, transition.action?.jobId.orEmpty(), if (transition.accepted) "INFO" else "WARN")
        }
        return accepted
    }

    fun completeExternalAction(actionId: String, evidenceRef: String): Boolean {
        var accepted = false
        updateSnapshot { current ->
            val transition = ActionApprovalLedger.completeVerified(current, actionId, evidenceRef)
            accepted = transition.accepted
            if (transition.snapshot == current) {
                if (!transition.accepted) current.withActivity(transition.message, level = "WARN") else current
            } else transition.snapshot.withActivity(transition.message, transition.action?.jobId.orEmpty(), if (transition.accepted) "INFO" else "WARN")
        }
        return accepted
    }

    fun markExternalActionNeedsReview(actionId: String, reason: String): Boolean {
        var accepted = false
        updateSnapshot { current ->
            val transition = ActionApprovalLedger.markNeedsReview(current, actionId, reason)
            accepted = transition.accepted
            if (transition.snapshot == current) {
                if (!transition.accepted) current.withActivity(transition.message, level = "WARN") else current
            } else transition.snapshot.withActivity(transition.message, transition.action?.jobId.orEmpty(), if (transition.accepted) "WARN" else "WARN")
        }
        return accepted
    }

    /**
     * Exact-action transitions used by the Talk approval broker. Each transition is flushed to
     * the encrypted vault and read back before the caller may progress to the next side effect.
     */
    suspend fun proposeExternalActionDurably(
        jobId: String,
        stepId: String,
        runtimeId: String,
        capabilityId: String,
        destination: String,
        title: String,
        payload: String,
        risk: String = "EXTERNAL_WRITE"
    ): ActionApprovalRecord? {
        val id = proposeExternalAction(jobId, stepId, runtimeId, capabilityId, destination, title, payload, risk)
            ?: return null
        return persistAndReadActionRecord(id, "PENDING")
    }

    suspend fun approveExternalActionDurably(actionId: String, displayedHash: String): Boolean =
        approveExternalAction(actionId, displayedHash) &&
            persistAndReadActionRecord(actionId, "APPROVED")?.approvalHash == displayedHash

    suspend fun rejectExternalActionDurably(actionId: String, reason: String): Boolean =
        rejectExternalAction(actionId, reason) &&
            persistAndReadActionRecord(actionId, "REJECTED") != null

    suspend fun beginExternalActionDurably(
        actionId: String,
        runtimeId: String,
        capabilityId: String,
        destination: String,
        payload: String
    ): Boolean =
        beginExternalAction(actionId, runtimeId, capabilityId, destination, payload) &&
            persistAndReadActionRecord(actionId, "IN_PROGRESS") != null

    suspend fun completeExternalActionDurably(actionId: String, evidenceRef: String): Boolean =
        completeExternalAction(actionId, evidenceRef) &&
            persistAndReadActionRecord(actionId, "COMPLETED")?.evidenceRef == evidenceRef

    suspend fun markExternalActionNeedsReviewDurably(actionId: String, reason: String): Boolean =
        markExternalActionNeedsReview(actionId, reason) &&
            persistAndReadActionRecord(actionId, "NEEDS_REVIEW") != null


    /**
     * Stage the exact model-proposed action in the encrypted ledger and suspend this same Talk run
     * until a human approves or rejects it. The adapter must still consume the one-use grant
     * immediately before performing its external side effect.
     */
    suspend fun awaitAgentApproval(
        conversationId: String,
        request: AgentApprovalRequest
    ): AgentApprovalGrant? {
        if (!_agentExecutionState.value.running ||
            _agentExecutionState.value.conversationId != conversationId ||
            !_vaultReady.value || _vaultError.value != null
        ) return null

        val actionId = proposeExternalAction(
            jobId = conversationId,
            stepId = "agent-run:" + request.runId + ":" + request.callId,
            runtimeId = request.envelope.runtimeId,
            capabilityId = request.envelope.capabilityId,
            destination = request.envelope.destination,
            title = request.envelope.title,
            payload = request.envelope.payload,
            risk = request.envelope.risk
        ) ?: return null

        val waiter = CompletableDeferred<AgentApprovalGrant?>()
        if (agentApprovalWaiters.putIfAbsent(actionId, waiter) != null) {
            markExternalActionNeedsReviewDurably(actionId, "Duplicate live approval waiter detected; inspect before retrying.")
            return null
        }

        try {
            val pending = persistAndReadActionRecord(actionId, "PENDING")
            if (pending == null) {
                // A fast user decision may happen during the initial durable readback.
                // Only a second encrypted readback of APPROVED state may recover that decision.
                val approved = persistAndReadActionRecord(actionId, "APPROVED")
                if (approved != null && approved.approvalHash == approved.contentHash) {
                    waiter.complete(AgentApprovalGrant(actionId, approved.approvalHash))
                } else {
                    waiter.complete(null)
                }
            }

            val decision = withTimeoutOrNull(7 * 60 * 1_000L) { waiter.await() }
            if (decision == null) {
                rejectAgentActionDurably(
                    actionId,
                    "Approval was rejected, expired or not completed before the execution approval window closed."
                )
            }
            return decision
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                val current = _snapshot.value.actionApprovals.firstOrNull { it.id == actionId }
                if (current?.status == "PENDING") {
                    rejectAgentActionDurably(actionId, "Talk execution was cancelled before this action was approved.")
                }
            }
            throw cancelled
        } finally {
            agentApprovalWaiters.remove(actionId, waiter)
        }
    }

    /** Approve only a live Talk proposal, using the exact hash currently shown in the inbox. */
    suspend fun approveAgentActionDurably(actionId: String): Boolean {
        val record = _snapshot.value.actionApprovals.firstOrNull { it.id == actionId } ?: return false
        if (!isAgentApprovalRecord(record) || record.status != "PENDING" ||
            !_agentExecutionState.value.running ||
            _agentExecutionState.value.conversationId != record.jobId
        ) return false
        val approved = approveExternalActionDurably(actionId, record.contentHash)
        if (approved) {
            agentApprovalWaiters[actionId]?.complete(AgentApprovalGrant(actionId, record.contentHash))
        }
        return approved
    }

    /** Rejecting a Talk proposal resolves the suspended callback with no grant. */
    suspend fun rejectAgentActionDurably(actionId: String, reason: String): Boolean {
        val record = _snapshot.value.actionApprovals.firstOrNull { it.id == actionId } ?: return false
        if (!isAgentApprovalRecord(record) || record.status != "PENDING") return false
        val rejected = rejectExternalActionDurably(actionId, reason)
        agentApprovalWaiters[actionId]?.complete(null)
        return rejected
    }

    private fun isAgentApprovalRecord(record: ActionApprovalRecord): Boolean =
        record.stepId.startsWith("agent-run:") &&
            _snapshot.value.conversations.any { it.id == record.jobId }

    /** No pending or unused approval may remain attached to a Talk run that has ended. */
    private suspend fun settleAgentApprovals(conversationId: String) {
        val open = _snapshot.value.actionApprovals.filter {
            it.jobId == conversationId &&
                it.stepId.startsWith("agent-run:") &&
                it.status in setOf("PENDING", "APPROVED")
        }
        open.forEach { action ->
            when (action.status) {
                "PENDING" -> rejectAgentActionDurably(
                    action.id,
                    "Talk execution ended before this approval was consumed. No external action was started."
                )
                "APPROVED" -> markExternalActionNeedsReviewDurably(
                    action.id,
                    "Approval was recorded but the action did not reach a verified terminal state before the Talk run ended."
                )
            }
            agentApprovalWaiters.remove(action.id)?.complete(null)
        }
    }

    private suspend fun persistAndReadActionRecord(actionId: String, expectedStatus: String): ActionApprovalRecord? {
        if (!_vaultReady.value || _vaultError.value != null) return null
        return try {
            val persisted = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            persisted?.actionApprovals?.firstOrNull { it.id == actionId && it.status == expectedStatus }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            _vaultError.value = safeError(error, "The action approval ledger could not be persisted and verified.")
            null
        }
    }

    fun createTask(title: String, rawUrl: String, kind: TaskKind, query: String): String? {
        val validation = TaskRules.validate(title, rawUrl, kind, query)
        if (validation != null) return validation
        val normalizedUrl = runCatching { TaskRules.normalizeHttpsUrl(rawUrl) }.getOrElse { return it.message ?: "Invalid URL." }
        val task = TaskRecord(
            title = title.trim(),
            targetUrl = normalizedUrl,
            kind = kind,
            query = query.trim(),
            status = TaskStatus.QUEUED,
            lastMessage = if (normalizedUrl.isBlank()) "Will use the current browser page." else "Ready to open the target page."
        )
        updateSnapshot { current ->
            current.copy(tasks = (listOf(task) + current.tasks).take(200))
                .withActivity("Task created: ${task.title}", task.id)
        }
        return null
    }

    fun setTaskTodayPriority(id: String, priority: String) {
        val valid = priority.uppercase(Locale.ROOT).takeIf { it in TODAY_PRIORITY_VALUES } ?: return
        updateSnapshot { current -> current.updateTask(id) { it.copy(todayPriority = valid, todayPriorityDate = todayPriorityDay(), updatedAt = nowMillis()) } }
    }

    fun markTaskRunning(id: String, message: String = "Waiting for the page. Sign in if needed, then continue.") {
        updateSnapshot { current ->
            current.updateTask(id) { it.copy(status = TaskStatus.RUNNING, lastMessage = message, updatedAt = nowMillis()) }
                .withActivity("Task started: ${current.tasks.firstOrNull { it.id == id }?.title ?: "Task"}", id)
        }
    }

    fun markTaskNeedsReview(id: String, message: String) {
        updateSnapshot { current ->
            current.updateTask(id) { it.copy(status = TaskStatus.NEEDS_REVIEW, lastMessage = message, updatedAt = nowMillis()) }
                .withActivity(message, id)
        }
    }

    fun completeTask(id: String, evidence: EvidenceRecord?, message: String = "Completed and verified.") {
        updateSnapshot { current ->
            var next = current.updateTask(id) { it.copy(status = TaskStatus.COMPLETED, lastMessage = message, updatedAt = nowMillis()) }
            if (evidence != null) next = next.copy(evidence = (listOf(evidence) + next.evidence).take(150))
            next.withActivity("Task completed: $message", id)
        }
    }

    fun failTask(id: String, message: String, blocked: Boolean = false) {
        updateSnapshot { current ->
            current.updateTask(id) {
                it.copy(status = if (blocked) TaskStatus.BLOCKED else TaskStatus.FAILED, lastMessage = message, updatedAt = nowMillis())
            }.withActivity("Task ${if (blocked) "blocked" else "failed"}: $message", id, if (blocked) "WARN" else "ERROR")
        }
    }

    fun addEvidence(evidence: EvidenceRecord) {
        updateSnapshot { current ->
            if (current.evidence.size >= 150) {
                current.withActivity("Evidence limit reached. Export a workspace backup and delete older evidence before capturing more.", evidence.taskId, "WARN")
            } else {
                current.copy(evidence = listOf(evidence) + current.evidence).withActivity("Evidence captured: ${evidence.title}", evidence.taskId)
            }
        }
    }

    /**
     * Atomically append capture-triage evidence and verify every record after encrypted read-back.
     * Extraction flows must use this instead of addEvidence(), whose queue is intentionally
     * best-effort and does not provide a durability acknowledgement.
     */
    /** Run the durable evidence barrier in ViewModel scope so leaving a screen cannot cancel it. */
    fun saveEvidenceBatchDurably(
        records: List<EvidenceRecord>,
        onComplete: suspend (Result<List<EvidenceRecord>>) -> Unit
    ) {
        viewModelScope.launch {
            onComplete(saveEvidenceBatchDurably(records))
        }
    }

    suspend fun saveEvidenceBatchDurably(records: List<EvidenceRecord>): Result<List<EvidenceRecord>> {
        if (records.isEmpty()) return Result.success(emptyList())
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before preserving capture evidence."))
        _vaultError.value?.let { return Result.failure(IllegalStateException("Encrypted workspace persistence is unavailable: $it")) }

        val current = _snapshot.value
        if (current.evidence.size + records.size > 150) {
            return Result.failure(IllegalStateException("Evidence capacity is full. Export a backup and make room before preserving these candidates."))
        }
        val recordIds = records.map { it.id }
        if (recordIds.distinct().size != recordIds.size || recordIds.any { id -> current.evidence.any { it.id == id } }) {
            return Result.failure(IllegalArgumentException("The evidence batch contains a duplicate record identity."))
        }

        val next = current.copy(evidence = records.asReversed() + current.evidence)
            .withActivity("Capture evidence batch added: ${records.size} record(s)")
        _snapshot.value = next

        return try {
            val persisted = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            val savedById = persisted?.evidence?.associateBy { it.id }.orEmpty()
            val verified = records.all { expected ->
                savedById[expected.id]?.let { actual ->
                    actual.id == expected.id &&
                        actual.taskId == expected.taskId &&
                        actual.title == expected.title &&
                        actual.sourceUrl == expected.sourceUrl &&
                        actual.kind == expected.kind &&
                        actual.content == expected.content &&
                        actual.summary == expected.summary &&
                        actual.capturedAt == expected.capturedAt &&
                        actual.metadata == expected.metadata
                } == true
            }
            if (verified) {
                Result.success(records.map { savedById.getValue(it.id) })
            } else {
                val message = "Capture evidence could not be verified after encrypted workspace read-back."
                _vaultError.value = message
                Result.failure(IllegalStateException(message))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val message = safeError(error, "Memo could not preserve capture evidence in the encrypted workspace.")
            _vaultError.value = message
            Result.failure(IllegalStateException(message, error))
        }
    }

    /** Preserve a rejected model candidate as source-linked evidence and verify encrypted read-back. */
    suspend fun saveCaptureTriageDurably(
        item: OutcomeTriageItem,
        sourceConversationId: String,
        sourceMessageId: String,
        sourceExcerpt: String
    ): Result<EvidenceRecord> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before preserving capture triage."))
        _vaultError.value?.let { return Result.failure(IllegalStateException("Encrypted workspace persistence is unavailable: $it")) }
        val current = _snapshot.value
        val conversation = current.conversations.firstOrNull { it.id == sourceConversationId }
            ?: return Result.failure(IllegalStateException("The source conversation no longer exists."))
        val message = conversation.messages.firstOrNull { it.id == sourceMessageId }
            ?: return Result.failure(IllegalStateException("The source message no longer exists in that conversation."))
        if (sourceExcerpt.isNotBlank() && !OutcomeParser.sourceExcerptMatches(message.content, sourceExcerpt)) {
            return Result.failure(IllegalArgumentException("The source excerpt does not match the selected Talk message."))
        }
        if (current.evidence.size >= 150) {
            return Result.failure(IllegalStateException("Evidence capacity is full. Export a backup and make room before preserving this candidate."))
        }
        val evidence = item.toEvidenceRecord(
            taskId = "",
            sourceConversationId = sourceConversationId,
            sourceMessageId = sourceMessageId
        )
        addEvidence(evidence)
        return try {
            val persisted = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            val saved = persisted?.evidence?.firstOrNull { it.id == evidence.id }
            val metadataMatches = saved?.let { persistedEvidence ->
                runCatching {
                    val expected = JSONObject(evidence.metadata)
                    val actual = JSONObject(persistedEvidence.metadata)
                    expected.length() == actual.length() &&
                        expected.keys().asSequence().all { key -> actual.opt(key) == expected.opt(key) }
                }.getOrDefault(false)
            } == true
            if (saved != null && saved.kind == "CAPTURE_TRIAGE" && saved.content == evidence.content &&
                saved.summary == evidence.summary && metadataMatches) {
                Result.success(saved)
            } else {
                Result.failure(IllegalStateException("The capture triage record could not be read back from the encrypted workspace."))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val message = safeError(error, "Memo could not preserve this capture candidate in encrypted Evidence.")
            _vaultError.value = message
            Result.failure(IllegalStateException(message, error))
        }
    }

    /** Accept a user-reviewed generated artifact and verify the decision after encrypted read-back. */
    suspend fun acceptWorkArtifactDurably(id: String): Result<Unit> {
        if (!_vaultReady.value) return Result.failure(IllegalStateException("Unlock the workspace before accepting an artifact."))
        _vaultError.value?.let { return Result.failure(IllegalStateException("Encrypted workspace persistence is unavailable: $it")) }
        val existing = _snapshot.value.evidence.firstOrNull { it.id == id }
            ?: return Result.failure(IllegalArgumentException("This artifact no longer exists."))
        if (existing.kind !in setOf("WORK_ARTIFACT", "ARTIFACT_DRAFT", "SELF_MODEL_ARTIFACT", "STUDIO_ARTIFACT")) {
            return Result.failure(IllegalStateException("Captured source evidence cannot be accepted as a generated artifact."))
        }
        val metadata = runCatching { JSONObject(existing.metadata) }.getOrElse {
            return Result.failure(IllegalStateException("The artifact review metadata is invalid.", it))
        }
        if (metadata.optString("reviewStatus") == "ACCEPTED" && !metadata.optBoolean("requiresHumanReview", true)) {
            return Result.success(Unit)
        }
        metadata.put("reviewStatus", "ACCEPTED")
        metadata.put("requiresHumanReview", false)
        metadata.put("acceptedAt", nowMillis())
        metadata.put("acceptedBy", "user")
        val updated = existing.copy(metadata = metadata.toString())
        updateSnapshot { latest ->
            if (latest.evidence.none { it.id == id }) latest
            else latest.copy(evidence = latest.evidence.map { if (it.id == id) updated else it })
                .withActivity("Generated artifact accepted by user: ${existing.title}")
        }
        if (_snapshot.value.evidence.none { it.id == id && it.metadata == updated.metadata }) {
            return Result.failure(IllegalStateException("The artifact review decision could not be committed."))
        }
        return try {
            val persisted = withContext(Dispatchers.IO) { persistLatestSnapshotAndReadSafely() }
            val saved = persisted?.evidence?.firstOrNull { it.id == id }
            if (saved != null && saved.kind == existing.kind && saved.title == existing.title &&
                saved.content == existing.content && saved.metadata == updated.metadata) {
                Result.success(Unit)
            } else {
                val message = "The artifact acceptance could not be verified after encrypted workspace read-back."
                _vaultError.value = message
                Result.failure(IllegalStateException(message))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val message = safeError(error, "Memo could not persist the artifact review decision.")
            _vaultError.value = message
            Result.failure(IllegalStateException(message, error))
        }
    }

    /** Edit a generated work artifact while keeping its identity and a small, inspectable revision history. Source captures stay immutable. */
    fun updateWorkArtifact(id: String, title: String, content: String): Result<Unit> {
        if (!_vaultReady.value || _vaultError.value != null) return Result.failure(IllegalStateException("Workspace persistence is unavailable."))
        val cleanTitle = title.trim().take(240)
        val cleanContent = content.trim().take(24_000)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("An artifact needs a title."))
        if (cleanContent.length < 2) return Result.failure(IllegalArgumentException("The artifact cannot be empty."))
        val current = _snapshot.value
        val existing = current.evidence.firstOrNull { it.id == id }
            ?: return Result.failure(IllegalArgumentException("This artifact no longer exists."))
        if (existing.kind !in setOf("WORK_ARTIFACT", "ARTIFACT_DRAFT", "SELF_MODEL_ARTIFACT", "STUDIO_ARTIFACT")) {
            return Result.failure(IllegalStateException("Captured source evidence is immutable. Only Memo-created artifacts can be edited."))
        }
        if (existing.content == cleanContent && existing.title == cleanTitle) return Result.success(Unit)
        val metadata = runCatching { org.json.JSONObject(existing.metadata) }.getOrDefault(org.json.JSONObject())
        val history = metadata.optJSONArray("revisionHistory") ?: org.json.JSONArray()
        history.put(org.json.JSONObject().put("title", existing.title).put("content", existing.content.take(24_000)).put("savedAt", nowMillis()))
        while (history.length() > 5) history.remove(0)
        metadata.put("revisionHistory", history)
        if (existing.kind == "STUDIO_ARTIFACT") {
            val artifactType = metadata.optString("artifactType")
            val revisedDraft = runCatching { StudioArtifactPolicy.prepare(cleanTitle, artifactType, cleanContent) }
                .getOrElse { error -> return Result.failure(IllegalArgumentException(error.message ?: "The Studio draft no longer passes artifact validation.", error)) }
            metadata.put("contentDigest", revisedDraft.contentDigest)
            metadata.put("format", "MARKDOWN")
        }
        metadata.put("reviewStatus", "DRAFT")
        metadata.remove("acceptedAt")
        metadata.remove("acceptedBy")
        metadata.put("version", metadata.optInt("version", 1) + 1)
        metadata.put("lastEditedAt", nowMillis())
        metadata.put("editedBy", "user")
        metadata.put("requiresHumanReview", true)
        val updated = existing.copy(
            title = cleanTitle,
            content = cleanContent,
            summary = cleanContent.lineSequence().firstOrNull().orEmpty().take(1_000),
            metadata = metadata.toString()
        )
        updateSnapshot { latest ->
            if (latest.evidence.none { it.id == id }) latest
            else latest.copy(evidence = latest.evidence.map { if (it.id == id) updated else it })
                .withActivity("Work artifact revised: ${cleanTitle}")
        }
        return if (_snapshot.value.evidence.any { it.id == id && it.content == cleanContent && it.title == cleanTitle }) Result.success(Unit)
        else Result.failure(IllegalStateException("The artifact revision could not be committed."))
    }

    /** Strict artifact write for job execution. Unlike legacy capture callbacks, it never silently evicts older evidence. */
    fun saveWorkArtifact(evidence: EvidenceRecord): Result<Unit> {
        if (!_vaultReady.value || _vaultError.value != null) return Result.failure(IllegalStateException("Workspace persistence is unavailable."))
        val current = _snapshot.value
        if (current.evidence.size >= 150) return Result.failure(IllegalStateException("Evidence storage is full. Export a workspace backup and remove older evidence before creating another artifact."))
        if (current.evidence.any { it.id == evidence.id }) return Result.failure(IllegalStateException("An artifact with this identity already exists."))
        updateSnapshot { snapshot ->
            if (snapshot.evidence.size >= 150 || snapshot.evidence.any { it.id == evidence.id }) snapshot
            else snapshot.copy(evidence = listOf(evidence) + snapshot.evidence).withActivity("Work artifact saved: ${evidence.title}", evidence.taskId)
        }
        return if (_snapshot.value.evidence.any { it.id == evidence.id }) Result.success(Unit)
        else Result.failure(IllegalStateException("The artifact could not be committed to the workspace."))
    }

    fun addCouncilRun(run: CouncilRunRecord) {
        updateSnapshot { current ->
            current.copy(councilRuns = (listOf(run) + current.councilRuns.filterNot { it.id == run.id }).take(60))
                .withActivity("Council completed: ${run.pattern.lowercase().replace('_', ' ')} · ${run.turns.count { it.status == "COMPLETED" }} completed turn(s)")
        }
    }

    fun updateCouncilDecision(id: String, decision: String) {
        updateSnapshot { current ->
            current.copy(councilRuns = current.councilRuns.map { run ->
                if (run.id == id) run.copy(finalDecision = decision.trim().take(4_000)) else run
            }).withActivity("Final decision updated for Council run ${id.take(8)}.")
        }
    }

    fun deleteCouncilRun(id: String) {
        updateSnapshot { current -> current.copy(councilRuns = current.councilRuns.filterNot { it.id == id }).withActivity("Council run removed from history.") }
    }

    fun deleteEvidence(id: String) {
        updateSnapshot { current -> current.copy(evidence = current.evidence.filterNot { it.id == id }).withActivity("Evidence item deleted.") }
    }

    fun deleteTask(id: String) {
        updateSnapshot { current -> current.copy(tasks = current.tasks.filterNot { it.id == id }).withActivity("Task deleted.", id) }
    }

    fun log(message: String, level: String = "INFO", taskId: String = "") {
        updateSnapshot { it.withActivity(message, taskId, level) }
    }

    fun exportTo(uri: Uri, resolver: ContentResolver, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val content = _snapshot.value.copy(themeMode = _themeMode.value).toJson()
                    require(content.toByteArray(Charsets.UTF_8).size <= MAX_WORKSPACE_BACKUP_BYTES) { "Export is larger than 40 MB." }
                    resolver.openOutputStream(uri, "wt")?.use { output -> output.write(content.toByteArray(Charsets.UTF_8)) }
                        ?: error("Could not open the selected destination.")
                }.exceptionOrNull()
            }
            onDone(outcome?.let { safeError(it, "Export failed.") })
            if (outcome == null) log("Workspace exported to a user-selected JSON file.")
        }
    }

    fun exportEncryptedTo(uri: Uri, resolver: ContentResolver, passphrase: CharArray, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val plain = _snapshot.value.copy(themeMode = _themeMode.value).toJson().toByteArray(Charsets.UTF_8)
                    require(plain.size <= MAX_WORKSPACE_BACKUP_BYTES) { "Workspace backup is larger than 40 MB." }
                    val encrypted = try { EncryptedBackupCodec.encrypt(plain, passphrase) } finally { plain.fill(0) }
                    try {
                        require(encrypted.size <= MAX_WORKSPACE_BACKUP_BYTES + 1_024) { "Encrypted backup exceeded the permitted size." }
                        resolver.openOutputStream(uri, "wt")?.use { output -> output.write(encrypted) }
                            ?: error("Could not open the selected destination.")
                    } finally {
                        encrypted.fill(0)
                    }
                }.exceptionOrNull()
            }
            passphrase.fill('\u0000')
            onDone(outcome?.let { safeError(it, "Encrypted export failed.") })
            if (outcome == null) log("Workspace exported as a passphrase-encrypted backup.")
        }
    }

    fun importEncryptedFrom(uri: Uri, resolver: ContentResolver, passphrase: CharArray, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val encrypted = resolver.openInputStream(uri)?.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(8_192)
                        var total = 0
                        while (true) {
                            val count = input.read(chunk)
                            if (count < 0) break
                            total += count
                            require(total <= MAX_WORKSPACE_BACKUP_BYTES + 1_024) { "Encrypted backup is larger than 40 MB." }
                            output.write(chunk, 0, count)
                        }
                        output.toByteArray()
                    } ?: error("Could not read the encrypted backup file.")
                    val plaintext = try { EncryptedBackupCodec.decrypt(encrypted, passphrase) } finally { encrypted.fill(0) }
                    try {
                        val text = plaintext.toString(Charsets.UTF_8)
                        require(text.trimStart().startsWith("{")) { "Decrypted content is not a Memo workspace backup." }
                        ActionApprovalLedger.invalidateImportedApprovals(AppSnapshot.fromJson(text)).recoverInterruptedTasks()
                    } finally {
                        plaintext.fill(0)
                    }
                }
            }
            passphrase.fill('\u0000')
            result.fold(
                onSuccess = { imported ->
                    _snapshot.value = imported
                    setThemeMode(imported.themeMode)
                    _vaultError.value = null
                    _vaultReady.value = true
                    persist(imported)
                    log("Workspace restored from an authenticated encrypted backup.")
                    onDone(null)
                },
                onFailure = { onDone(safeError(it, "Encrypted restore failed.")) }
            )
        }
    }

    fun importFrom(uri: Uri, resolver: ContentResolver, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = resolver.openInputStream(uri)?.use { stream ->
                        val buffer = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(8_192)
                        var total = 0
                        while (true) {
                            val count = stream.read(chunk)
                            if (count < 0) break
                            total += count
                            require(total <= MAX_WORKSPACE_BACKUP_BYTES) { "Import file is larger than 40 MB." }
                            buffer.write(chunk, 0, count)
                        }
                        buffer.toByteArray().toString(Charsets.UTF_8)
                    } ?: error("Could not read the selected file.")
                    ActionApprovalLedger.invalidateImportedApprovals(AppSnapshot.fromJson(text)).recoverInterruptedTasks()
                }
            }
            result.fold(
                onSuccess = { imported ->
                    _snapshot.value = imported
                    setThemeMode(imported.themeMode)
                    _vaultError.value = null
                    _vaultReady.value = true
                    persist(imported)
                    log("Workspace restored from a JSON export.")
                    onDone(null)
                },
                onFailure = { onDone(safeError(it, "Import failed.")) }
            )
        }
    }

    /**
     * Serialize normal queue writes and synchronous durability barriers. If a newer snapshot
     * appeared while a queued candidate was being written, persist the newer value before release.
     */
    private suspend fun persistSnapshotSafely(candidate: AppSnapshot) {
        vaultWriteMutex.lock()
        try {
            vault.write(candidate)
            val latest = _snapshot.value
            if (latest !== candidate) vault.write(latest)
        } finally {
            vaultWriteMutex.unlock()
        }
    }

    /** Write the newest snapshot, then authenticate/decrypt the AtomicFile for read-after-write verification. */
    private suspend fun persistLatestSnapshotAndReadSafely(): AppSnapshot? {
        vaultWriteMutex.lock()
        try {
            val current = _snapshot.value
            vault.write(current)
            val latest = _snapshot.value
            if (latest !== current) vault.write(latest)
            return vault.read()
        } finally {
            vaultWriteMutex.unlock()
        }
    }

    private suspend fun persistLatestSnapshotSafely() {
        vaultWriteMutex.lock()
        try {
            val current = _snapshot.value
            vault.write(current)
            val latest = _snapshot.value
            if (latest !== current) vault.write(latest)
        } finally {
            vaultWriteMutex.unlock()
        }
    }

    private fun updateSnapshot(transform: (AppSnapshot) -> AppSnapshot) {
        if (!_vaultReady.value || _vaultError.value != null) return
        val next = MemoPerf.section("memo.collection.transform") { transform(_snapshot.value) }
        MemoPerf.section("memo.snapshot.publish") { _snapshot.value = next }
        persist(next)
    }

    private fun persist(snapshot: AppSnapshot) {
        persistenceQueue.trySend(snapshot)
    }

    private fun AppSnapshot.withActivity(message: String, taskId: String = "", level: String = "INFO"): AppSnapshot =
        copy(activity = (listOf(ActivityRecord(message = message, taskId = taskId, level = level)) + activity).take(500))

    private fun AppSnapshot.updateTask(id: String, transform: (TaskRecord) -> TaskRecord): AppSnapshot =
        copy(tasks = tasks.map { task -> if (task.id == id) transform(task) else task })

    private fun safeError(error: Throwable, fallback: String): String {
        val message = error.message?.trim().orEmpty()
        return (message.takeIf { it.isNotBlank() } ?: fallback).take(220)
    }
}

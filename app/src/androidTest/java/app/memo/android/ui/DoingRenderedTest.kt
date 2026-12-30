package app.memo.android.ui

import androidx.compose.ui.platform.ComposeView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.memo.android.MainActivity
import app.memo.android.browser.BrowserWorkflowUiState
import app.memo.android.data.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DoingRenderedTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun show(snapshot: AppSnapshot) {
        rule.runOnUiThread {
            rule.activity.setContentView(ComposeView(rule.activity).apply {
                setContent {
                    MemoTheme(themeMode = "DARK") {
                        LiveWorkspaceScreen(snapshot, BrowserWorkflowUiState(), {}, {}, {}, {}, {}, {}, {})
                    }
                }
            })
        }
        rule.waitForIdle()
    }

    private fun assertVisibleDictionary() {
        for (word in listOf("Work graph", "Capability", "Execution", "MEMO / CONTROL",
            "Graf pracy", "Zdolność", "Wykonanie", "İş grafiği", "Yetenek", "Yürütme")) {
            rule.onNodeWithText(word, substring = true, ignoreCase = true).assertDoesNotExist()
        }
    }

    private fun capture(name: String) {
        assertVisibleDictionary()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        // Compose semantics can be ready before the corresponding frame is drawn.
        Thread.sleep(1000)
        instrumentation.waitForIdleSync()
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "d016-rendered")
        check(dir.mkdirs() || dir.isDirectory)
        File(dir, "$name.png").outputStream().use { check(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        // Preserve screenshots before Gradle uninstalls the test application.
        val automation = instrumentation.uiAutomation
        fun shell(command: String): String = android.os.ParcelFileDescriptor.AutoCloseInputStream(
            automation.executeShellCommand(command)
        ).bufferedReader().use { it.readText() }
        shell("mkdir -p /sdcard/Download/d016-rendered")
        shell("cp ${dir.absolutePath}/$name.png /sdcard/Download/d016-rendered/$name.png")
        check(shell("ls /sdcard/Download/d016-rendered/$name.png").contains("$name.png"))
    }

    @Test fun nowEmptyThreadAndKeyboard() {
        val application = rule.activity.application
        val vm = app.memo.android.data.MemoWorkspaceViewModel(application)
        val runtime = app.memo.android.ai.AiRuntimeViewModel(application)
        lateinit var browser: app.memo.android.browser.BrowserSession
        rule.runOnUiThread { browser = app.memo.android.browser.BrowserSession(rule.activity, { _, _ -> }, {}) }
        val host = app.memo.android.ai.MemoExecutionHost(vm, runtime, browser)
        val conversation = ConversationRecord(id = "thread", title = "A continuing thought",
            messages = listOf(ChatMessageRecord(role = "USER", content = "A question")))
        fun showNow(snapshot: AppSnapshot, selected: String?) {
            rule.runOnUiThread {
                rule.activity.setContentView(ComposeView(rule.activity).apply {
                    setContent {
                        MemoTheme(themeMode = "DARK") {
                            ChatsWorkspaceScreen(snapshot = snapshot, runtime = runtime,
                                runtimeState = app.memo.android.ai.ModelRuntimeUiState(), viewModel = vm,
                                browser = browser, executionHost = host, selectedConversationId = selected,
                                onSelectConversation = {}, onOpenModels = {}, onOpenWork = {}, onOpenCouncil = {},
                                onOpenBrowser = {}, onOpenApprovals = {}, onStartConversation = { false }, onShowMessage = {})
                        }
                    }
                })
            }
            rule.waitForIdle()
        }
        showNow(AppSnapshot(), null)
        rule.onAllNodesWithText("Start with Memo").onFirst().assertExists()
        capture("now-empty")
        rule.onNodeWithText("What do you want Memo to help you accomplish?").performClick()
        rule.waitForIdle()
        capture("now-keyboard")
        showNow(AppSnapshot(conversations = listOf(conversation)), conversation.id)
        rule.onNodeWithText("A continuing thought").assertExists()
        capture("now-thread")
    }

    @Test fun localizedLandingVocabulary() {
        for (language in listOf("EN", "PL", "TR")) {
            rule.runOnUiThread {
                rule.activity.setContentView(ComposeView(rule.activity).apply {
                    setContent {
                        CompositionLocalProvider(LocalMemoLanguage provides language) {
                            MemoTheme(themeMode = "DARK") { MemoryWorkspaceScreen(AppSnapshot(), {}, {}) }
                        }
                    }
                })
            }
            rule.waitForIdle()
            assertVisibleDictionary()
            rule.onNodeWithText(MemoLocalization.translate("Memory", language)).assertExists()
            rule.onNodeWithText(MemoLocalization.translate("No saved items yet", language)).assertExists()
            for (word in listOf("Work graph", "Capability", "Execution", "MEMO / CONTROL", "Graf pracy", "İş grafiği")) {
                rule.onNodeWithText(word, substring = true, ignoreCase = true).assertDoesNotExist()
            }
        }
    }

    @Test fun localizedDoingAndMakeVocabulary() {
        val vm = app.memo.android.data.MemoWorkspaceViewModel(rule.activity.application)
        for (language in listOf("EN", "PL", "TR")) {
            for (doing in listOf(true, false)) {
                rule.runOnUiThread {
                    rule.activity.setContentView(ComposeView(rule.activity).apply {
                        setContent {
                            CompositionLocalProvider(LocalMemoLanguage provides language) {
                                MemoTheme(themeMode = "DARK") {
                                    if (doing) LiveWorkspaceScreen(AppSnapshot(), BrowserWorkflowUiState(), {}, {}, {}, {}, {}, {}, {})
                                    else MakeWorkspaceScreen(AppSnapshot(), vm, {}, {}, {})
                                }
                            }
                        }
                    })
                }
                rule.waitForIdle()
                rule.onAllNodesWithText(MemoLocalization.translate(if (doing) "Doing" else "Make", language)).onFirst().assertExists()
                assertVisibleDictionary()
            }
        }
    }

    @Test fun memoryEmptyAndPopulated() {
        fun showMemory(snapshot: AppSnapshot) {
            rule.runOnUiThread {
                rule.activity.setContentView(ComposeView(rule.activity).apply {
                    setContent { MemoTheme(themeMode = "DARK") { MemoryWorkspaceScreen(snapshot, {}, {}) } }
                })
            }
            rule.waitForIdle()
        }
        showMemory(AppSnapshot())
        rule.onNodeWithText("No saved items yet").assertExists()
        capture("memory-empty")
        val item = EvidenceRecord(id = "saved", title = "A saved note", sourceUrl = "",
            kind = "NOTE", content = "A note", summary = "A note", capturedAt = 1000)
        showMemory(AppSnapshot(evidence = listOf(item)))
        rule.onNodeWithText("A saved note").assertExists()
        rule.onNodeWithText("Open saved item").assertExists()
        capture("memory-populated")
    }

    @Test fun makeEmptyAndDraft() {
        val vm = app.memo.android.data.MemoWorkspaceViewModel(rule.activity.application)
        rule.runOnUiThread {
            rule.activity.setContentView(ComposeView(rule.activity).apply {
                setContent {
                    MemoTheme(themeMode = "DARK") {
                        MakeWorkspaceScreen(AppSnapshot(), vm, {}, {}, {})
                    }
                }
            })
        }
        rule.waitForIdle()
        rule.onNodeWithText("No drafts yet").assertExists()
        capture("make-empty")
        rule.onNodeWithText("New draft").performClick()
        rule.onNodeWithText("Draft title").assertExists()
        rule.onNodeWithText("Draft text").assertExists()
        rule.onNodeWithText("Draft title").performTextInput("A draft")
        rule.onNodeWithText("Draft text").performTextInput("A private draft")
        capture("make-draft")
        for (word in listOf("Work graph", "Capability", "Execution", "MEMO / CONTROL")) {
            rule.onNodeWithText(word, substring = true, ignoreCase = true).assertDoesNotExist()
        }
    }

    @Test fun approvalAndStuckAreNotDone() {
        val proposed = ActionApprovalLedger.propose(AppSnapshot(), "conversation", "agent-run:run:call",
            "runtime.browser", "browser.open_proposed_destination", "https://chatgpt.com/", "Open ChatGPT", "https://chatgpt.com/", now = 1000)
        val action = requireNotNull(proposed.action)
        show(proposed.snapshot)
        rule.onNodeWithText("Needs you").assertExists()
        capture("doing-approval")
        show(proposed.snapshot.copy(actionApprovals = listOf(action.copy(status = "COMPLETED"))))
        rule.onNodeWithText("Stuck").assertExists()
        capture("doing-stuck")
    }

    @Test fun proofBackedDone() {
        val url = "https://chatgpt.com/"
        val runtime = "runtime.browser"
        val capability = "browser.open_proposed_destination"
        val proposal = ActionApprovalLedger.propose(AppSnapshot(), "conversation", "agent-run:run:call",
            runtime, capability, url, "Open ChatGPT", url, now = 1000)
        val a = requireNotNull(proposal.action)
        val approved = ActionApprovalLedger.approve(proposal.snapshot, a.id, a.contentHash, now = 1100)
        val started = ActionApprovalLedger.beginExecution(approved.snapshot, a.id, runtime, capability, url, url, now = 1200)
        val meta = org.json.JSONObject().put("actionId", a.id).put("approvalHash", a.contentHash)
            .put("destination", url).put("runtimeId", runtime).put("capabilityId", capability)
            .put("sourceConversationId", "conversation").put("sourceMessageId", "message").put("runId", "run").put("callId", "call")
            .put("observedUrl", url).put("observedTitle", "ChatGPT").put("observedAt", 1300)
        val evidence = EvidenceRecord(id = "proof", taskId = "conversation", title = "Navigation",
            sourceUrl = url, kind = "BROWSER_APPROVED_NAVIGATION", content = url, summary = "", capturedAt = 1300, metadata = meta.toString())
        val done = ActionApprovalLedger.completeVerified(started.snapshot.copy(evidence = listOf(evidence)), a.id, "evidence:proof", now = 1400)
        show(done.snapshot)
        rule.onNodeWithText("Done with proof").assertExists()
        rule.onAllNodesWithText(url).assertCountEquals(2)
        capture("doing-done")
    }
}

package app.memo.android.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.memo.android.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TalkPageRegressionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun show(content: @Composable () -> Unit) {
        composeRule.runOnUiThread {
            composeRule.activity.setContentView(
                ComposeView(composeRule.activity).apply {
                    setContent {
                        MemoTheme(themeMode = "LIGHT") { content() }
                    }
                }
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun controlsAreCollapsedByDefaultAndBothPageActionsRemainReachable() {
        show {
            TalkPageScrollColumn(scrollState = rememberScrollState()) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    var expanded by remember { mutableStateOf(false) }
                    TalkRequestControls(
                        modelLabel = "Local model",
                        workspaceContextEnabled = false,
                        expanded = expanded,
                        onToggle = { expanded = !expanded }
                    ) {
                        Text("Saved context internals must stay hidden.")
                    }
                    repeat(28) { index -> Text("Conversation message $index") }
                    TalkConversationActions {
                        OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text("Work graph") }
                        OutlinedButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text("Extract outcomes") }
                    }
                }
            }
        }
        composeRule.onNodeWithText("Saved context internals must stay hidden.").assertDoesNotExist()
        composeRule.onNodeWithText("Request controls").assertExists().performClick()
        composeRule.onNodeWithText("Saved context internals must stay hidden.").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Work graph"))
        composeRule.onNodeWithText("Work graph").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Extract outcomes"))
        composeRule.onNodeWithText("Extract outcomes").assertIsDisplayed()
    }

    @Test
    fun pendingWebsiteApprovalShowsExactDestinationAndOpensExistingInbox() {
        var openedInbox = false
        show {
            TalkPageScrollColumn(scrollState = rememberScrollState()) {
                TalkPendingApprovalCard(
                    destination = "https://example.org/",
                    prompt = "the meaning of life",
                    onReview = { openedInbox = true }
                )
            }
        }
        composeRule.onNodeWithText("Approval required").assertIsDisplayed()
        composeRule.onNodeWithText("https://example.org/").assertIsDisplayed()
        composeRule.onNodeWithText("Exact prompt to send").assertIsDisplayed()
        composeRule.onNodeWithText("the meaning of life").assertIsDisplayed()
        composeRule.onNodeWithText("Review exact prompt").performClick()
        composeRule.runOnIdle { assertTrue(openedInbox) }
    }
}

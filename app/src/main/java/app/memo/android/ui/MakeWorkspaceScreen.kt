package app.memo.android.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.memo.android.data.AppSnapshot
import app.memo.android.data.EvidenceRecord
import app.memo.android.data.MemoWorkspaceViewModel
import app.memo.android.ui.MemoText as Text

/** Local drafts only. This screen has no send or export action. */
@Composable
fun MakeWorkspaceScreen(
    snapshot: AppSnapshot,
    viewModel: MemoWorkspaceViewModel,
    onOpenEvidence: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    val drafts = snapshot.evidence.filter { it.kind == "ARTIFACT_DRAFT" }.sortedByDescending { it.capturedAt }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { MemoPageHeader("Make") }
        item { TextButton(onClick = onOpenProfile) { Text("Profile tools") } }
        item { Text("Drafts stay here until you approve an action to send them.", style = MaterialTheme.typography.bodyMedium) }
        if (editing) {
            item {
                OutlinedTextField(title, { title = it.take(240) }, label = { Text("Draft title") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
            item {
                OutlinedTextField(body, { body = it.take(24000) }, label = { Text("Draft text") },
                    modifier = Modifier.fillMaxWidth(), minLines = 6)
            }
            item {
                Button(onClick = {
                    val record = EvidenceRecord(title = title.trim(), sourceUrl = "", kind = "ARTIFACT_DRAFT",
                        content = body.trim(), summary = body.trim().take(240))
                    viewModel.saveWorkArtifact(record).fold(
                        onSuccess = { title = ""; body = ""; editing = false },
                        onFailure = { onShowMessage(it.message ?: "Draft could not be saved.") }
                    )
                }, enabled = title.isNotBlank() && body.isNotBlank(), modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Save draft")
                }
            }
        } else {
            item {
                Button(onClick = { editing = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("New draft") }
            }
        }
        item { MemoSectionHeading("Saved drafts") }
        if (drafts.isEmpty()) item { Text("No drafts yet") }
        items(drafts, key = { it.id }) { draft ->
            MemoPanel {
                Text(draft.title, style = MaterialTheme.typography.titleMedium)
                Text(draft.content.take(180), style = MaterialTheme.typography.bodySmall, maxLines = 3)
                TextButton(onClick = { onOpenEvidence(draft.id) }, modifier = Modifier.heightIn(min = 44.dp)) { Text("Open draft") }
            }
        }
    }
}

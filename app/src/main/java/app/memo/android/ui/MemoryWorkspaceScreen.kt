package app.memo.android.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.memo.android.data.AppSnapshot
import app.memo.android.ui.MemoText as Text

/** The saved material landing page. Editing remains in the existing library tools. */
@Composable
fun MemoryWorkspaceScreen(snapshot: AppSnapshot, onOpenEvidence: (String) -> Unit, onOpenLibrary: () -> Unit) {
    val saved = snapshot.evidence.sortedByDescending { it.capturedAt }
    val people = snapshot.entities.filter { it.reviewStatus !in setOf("REJECTED", "MERGED") }
        .sortedByDescending { it.updatedAt }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { MemoPageHeader("Memory") }
        item { Text("Things you have saved in Memo.", style = MaterialTheme.typography.bodyMedium) }
        item {
            OutlinedButton(onClick = onOpenLibrary, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Browse saved items")
            }
        }
        if (saved.isEmpty() && people.isEmpty()) item { Text("No saved items yet") }
        items(saved, key = { "saved-" + it.id }) { item ->
            MemoPanel {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text(item.summary.take(160), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { onOpenEvidence(item.id) }, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text("Open saved item")
                }
            }
        }
        items(people, key = { "entity-" + it.id }) { item ->
            MemoPanel {
                Text(item.title, style = MaterialTheme.typography.titleMedium)
                Text(item.description.take(160), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onOpenLibrary, modifier = Modifier.heightIn(min = 44.dp)) { Text("Browse saved items") }
            }
        }
    }
}

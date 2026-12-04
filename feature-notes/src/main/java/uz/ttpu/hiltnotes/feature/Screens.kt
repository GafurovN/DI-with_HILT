package uz.ttpu.hiltnotes.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun NotesScreen(viewModel: NotesViewModel, openNote: (Long) -> Unit, openDraft: (() -> Unit)? = null) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val saving by viewModel.isSaving.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "editor") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Note title") }, singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = !saving)
                OutlinedTextField(body, { body = it }, label = { Text("Note body") }, minLines = 2, modifier = Modifier.fillMaxWidth(), enabled = !saving)
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = {
                    viewModel.add(title, body) {
                        title = ""
                        body = ""
                    }
                }, enabled = !saving) { Text("Add note") }
                if (openDraft != null) TextButton(onClick = openDraft) { Text("Two-step draft") }
            }
        }
        if (notes.isEmpty()) item(key = "empty") { Text("No notes yet.") }
        items(notes, key = { it.id }) { note ->
            Card(onClick = { openNote(note.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(note.title, style = MaterialTheme.typography.titleLarge)
                    if (note.body.isNotBlank()) Text(note.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { viewModel.delete(note.id) }) { Text("Delete") }
                }
            }
        }
    }
}

@Composable
fun DetailScreen(viewModel: NoteDetailViewModel, goBack: () -> Unit) {
    val note by viewModel.note.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = goBack) { Text("Back to notes") }
        Text(note?.title ?: "Note unavailable", style = MaterialTheme.typography.headlineSmall)
        note?.let { Text(it.body) }
    }
}

@Composable
fun EditTitle(viewModel: DraftViewModel, next: () -> Unit, cancel: () -> Unit) {
    val title by viewModel.title.collectAsStateWithLifecycle()
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Draft title", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(title, viewModel::setTitle, label = { Text("Draft note title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row {
            Button(onClick = next, enabled = title.isNotBlank()) { Text("Next") }
            TextButton(onClick = cancel) { Text("Cancel draft") }
        }
    }
}

@Composable
fun EditBody(viewModel: DraftViewModel, saved: () -> Unit, cancel: () -> Unit) {
    val title by viewModel.title.collectAsStateWithLifecycle()
    val body by viewModel.body.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val saving by viewModel.isSaving.collectAsStateWithLifecycle()
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(body, viewModel::setBody, label = { Text("Draft note body") }, minLines = 3, modifier = Modifier.fillMaxWidth(), enabled = !saving)
        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row {
            Button(onClick = { viewModel.save(saved) }, enabled = !saving) { Text("Save draft") }
            TextButton(onClick = cancel, enabled = !saving) { Text("Cancel draft") }
        }
    }
}

@Composable
fun UsersScreen(viewModel: UsersViewModel) {
    val users by viewModel.users.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("GitHub users", style = MaterialTheme.typography.headlineSmall)
            Button(onClick = viewModel::refresh, enabled = !refreshing) { Text("Refresh users") }
            if (refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (users.isEmpty() && !refreshing) Text("No cached users.")
        }
        items(users, key = { it.id }) { Text(it.login) }
    }
}

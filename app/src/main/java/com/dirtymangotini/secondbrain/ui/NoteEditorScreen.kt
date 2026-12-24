package com.dirtymangotini.secondbrain.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.data.NoteWithTags
import com.dirtymangotini.secondbrain.ui.theme.Cream
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Line
import com.dirtymangotini.secondbrain.ui.theme.Muted

data class NoteDraft(
    val title: String,
    val body: String,
    val tags: List<String>,
    val inInbox: Boolean,
    val pinned: Boolean,
    val archived: Boolean
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    existing: NoteWithTags?,
    onBack: () -> Unit,
    onSave: (NoteDraft) -> Unit
) {
    val note = existing?.note
    var title by remember(note?.id, note?.updatedAt) { mutableStateOf(note?.title.orEmpty()) }
    var body by remember(note?.id, note?.updatedAt) { mutableStateOf(note?.body.orEmpty()) }
    var tags by remember(note?.id, note?.updatedAt) { mutableStateOf(existing?.tags?.map { it.name }.orEmpty()) }
    var inInbox by remember(note?.id, note?.updatedAt) { mutableStateOf(note?.inInbox ?: true) }
    var pinned by remember(note?.id, note?.updatedAt) { mutableStateOf(note?.pinned ?: false) }
    var archived by remember(note?.id, note?.updatedAt) { mutableStateOf(note?.archived ?: false) }
    var tagInput by rememberSaveable { mutableStateOf("") }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = Cream,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream),
                title = {
                    Text(
                        text = if (note == null) "New note" else "Edit note",
                        style = MaterialTheme.typography.titleLarge,
                        color = Ink
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back")) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            onSave(
                                NoteDraft(
                                    title = title,
                                    body = body,
                                    tags = tags,
                                    inInbox = inInbox,
                                    pinned = pinned,
                                    archived = archived
                                )
                            )
                        },
                        enabled = title.isNotBlank() || body.isNotBlank(),
                        modifier = Modifier.testTag("save_note")
                    ) { Text("Save") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (note?.dailyDate != null) {
                Text(
                    text = "Daily note for ${note.dailyDate}. It starts in the Inbox.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("note_title")
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Tags")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { tagInput = it.take(30) },
                        placeholder = { Text("Add a tag") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("tag_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val clean = tagInput.trim().removePrefix("#").trim()
                            if (clean.isNotEmpty() && tags.none { it.equals(clean, ignoreCase = true) } && tags.size < 30) {
                                tags = tags + clean
                            }
                            tagInput = ""
                        },
                        enabled = tagInput.isNotBlank(),
                        modifier = Modifier.testTag("add_tag")
                    ) { Text("Add") }
                }
                if (tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tags.forEach { tag ->
                            InputChip(
                                selected = false,
                                onClick = { tags = tags - tag },
                                label = { Text("#$tag") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove $tag",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("tag_chip")
                            )
                        }
                    }
                }
            }
            PaperCard {
                Column {
                    StatusToggle(
                        title = "In Inbox",
                        description = "Turn off when you file this note.",
                        checked = inInbox,
                        onChange = { inInbox = it },
                        tag = "inbox_toggle"
                    )
                    HorizontalDivider(color = Line.copy(alpha = 0.6f))
                    StatusToggle(
                        title = "Pinned",
                        description = "Keep this note at the top.",
                        checked = pinned,
                        onChange = { pinned = it },
                        tag = "pin_toggle"
                    )
                    HorizontalDivider(color = Line.copy(alpha = 0.6f))
                    StatusToggle(
                        title = "Archived",
                        description = "Hide it from normal lists. Restore it from Notes → Archive.",
                        checked = archived,
                        onChange = { archived = it },
                        tag = "archive_toggle"
                    )
                }
            }
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Note") },
                placeholder = { Text("Write freely. Plain text is enough.") },
                minLines = 10,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("note_body")
            )
            Text(
                text = "Tasks: start a line with - [ ] and add a due date, for example:\n" +
                    "- [ ] Call Sam @due(2026-12-31)\n" +
                    "Tick a task in the Tasks tab, or change [ ] to [x] here.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatusToggle(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .testTag(tag)
            .padding(vertical = 8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Ink)
            Text(description, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

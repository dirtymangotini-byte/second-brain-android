package com.dirtymangotini.secondbrain.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dirtymangotini.secondbrain.data.NoteLinkRow
import com.dirtymangotini.secondbrain.data.NoteWithTags
import com.dirtymangotini.secondbrain.domain.VoiceText
import com.dirtymangotini.secondbrain.domain.WikiLinks
import com.dirtymangotini.secondbrain.ui.theme.Cream
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Line
import com.dirtymangotini.secondbrain.ui.theme.Muted
import com.dirtymangotini.secondbrain.voice.VoiceMemoController

data class NoteDraft(
    val title: String,
    val body: String,
    val tags: List<String>,
    val inInbox: Boolean,
    val pinned: Boolean,
    val archived: Boolean
)

/** A note that links to the open note. */
data class BacklinkItem(val id: Long, val title: String)

private data class EditableLink(
    val label: String,
    val targetId: Long?,
    val targetTitle: String?,
    val archived: Boolean
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    existing: NoteWithTags?,
    allNotes: List<NoteWithTags>,
    savedLinks: List<NoteLinkRow>,
    backlinks: List<BacklinkItem>,
    onBack: () -> Unit,
    onSave: (NoteDraft) -> Unit,
    onOpenLinked: (NoteDraft, Long) -> Unit,
    onCreateLinked: (NoteDraft, String) -> Unit
) {
    val note = existing?.note
    var title by remember(note?.id, note?.updatedAt) { mutableStateOf(note?.title.orEmpty()) }
    var bodyValue by remember(note?.id, note?.updatedAt) {
        mutableStateOf(TextFieldValue(note?.body.orEmpty()))
    }
    var tags by remember(note?.id, note?.updatedAt) { mutableStateOf(existing?.tags?.map { it.name }.orEmpty()) }
    var inInbox by remember(note?.id, note?.updatedAt) { mutableStateOf(note?.inInbox ?: true) }
    var pinned by remember(note?.id, note?.updatedAt) { mutableStateOf(note?.pinned ?: false) }
    var archived by remember(note?.id, note?.updatedAt) { mutableStateOf(note?.archived ?: false) }
    var tagInput by rememberSaveable { mutableStateOf("") }
    var voiceStatus by remember(note?.id, note?.updatedAt) { mutableStateOf<String?>(null) }
    var listening by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val currentBody = rememberUpdatedState(bodyValue)
    val voice = remember { VoiceMemoController(context) }
    DisposableEffect(voice) {
        onDispose { voice.destroy() }
    }

    val startVoice: () -> Unit = {
        voice.onText = { recognised ->
            val current = currentBody.value
            val cursor = if (current.selection.start >= 0) current.selection.start else current.text.length
            val inserted = VoiceText.insert(current.text, cursor, recognised)
            bodyValue = TextFieldValue(inserted.text, selection = TextRange(inserted.cursor))
        }
        voice.onStatus = { message ->
            voiceStatus = message
            listening = voice.listening
        }
        if (voice.listening) voice.stop() else voice.start()
        listening = voice.listening
    }
    val voicePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoice()
        } else {
            voiceStatus = "Microphone permission is needed for voice. Type instead. No cloud speech is used."
        }
    }
    val onVoiceClick: () -> Unit = {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed) startVoice() else voicePermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun currentDraft(): NoteDraft = NoteDraft(
        title = title,
        body = bodyValue.text,
        tags = tags,
        inInbox = inInbox,
        pinned = pinned,
        archived = archived
    )

    val cursor = bodyValue.selection.start.coerceIn(0, bodyValue.text.length)
    val open = WikiLinks.openQuery(bodyValue.text, cursor)
    val suggestions = if (open != null) {
        WikiLinks.suggestions(
            query = open.query,
            titles = allNotes.map { it.note.title },
            excludeTitle = title.takeIf { it.isNotBlank() }
        )
    } else {
        emptyList()
    }

    val noteById = allNotes.associateBy { it.note.id }
    val noteByTitle = allNotes.associateBy { WikiLinks.normalizeTitle(it.note.title) }
    val savedByLabel = savedLinks.associateBy { WikiLinks.normalizeTitle(it.targetTitle) }
    val linkItems = WikiLinks.parse(bodyValue.text).map { label ->
        val key = WikiLinks.normalizeTitle(label)
        val saved = savedByLabel[key]
        val savedTargetId = saved?.targetNoteId?.takeIf { noteById.containsKey(it) }
        val targetId = savedTargetId ?: noteByTitle[key]?.note?.id
        val target = targetId?.let { noteById[it] }
        EditableLink(
            label = label,
            targetId = targetId?.takeIf { target != null },
            targetTitle = target?.note?.title,
            archived = target?.note?.archived ?: false
        )
    }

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
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { onSave(currentDraft()) },
                        enabled = title.isNotBlank() || bodyValue.text.isNotBlank(),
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
                value = bodyValue,
                onValueChange = { bodyValue = it },
                label = { Text("Note") },
                placeholder = { Text("Write freely. Plain text is enough. Type [[ to link another note.") },
                minLines = 10,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("note_body")
            )
            if (open != null) {
                PaperCard(modifier = Modifier.testTag("wiki_suggestions")) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionLabel(if (open.query.isBlank()) "Link a note" else "Link a note matching “${open.query}”")
                        if (suggestions.isEmpty()) {
                            Text(
                                "No note matches yet. Finish typing [[Note name]], save, then use Create note in Links below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted
                            )
                        } else {
                            suggestions.forEach { suggestion ->
                                TextButton(
                                    onClick = {
                                        val completed = WikiLinks.complete(bodyValue.text, cursor, suggestion)
                                        if (completed != null) {
                                            bodyValue = TextFieldValue(
                                                completed.text,
                                                selection = TextRange(completed.cursor)
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("wiki_suggestion")
                                ) { Text("[[$suggestion]]") }
                            }
                        }
                    }
                }
            }
            PaperCard(modifier = Modifier.testTag("voice_card")) {
                Column {
                    OutlinedButton(
                        onClick = onVoiceClick,
                        modifier = Modifier.testTag("voice_memo")
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (listening) "Stop voice" else "Voice memo")
                    }
                    Text(
                        text = "Voice uses on-device speech in English only. No cloud speech is used. " +
                            "If the English offline language pack is missing, speech will not run; type instead.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        modifier = Modifier.padding(top = 8.dp).testTag("voice_disclosure")
                    )
                    voiceStatus?.let { status ->
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = Ink,
                            modifier = Modifier.padding(top = 6.dp).testTag("voice_status")
                        )
                    }
                }
            }
            Text(
                text = "Tasks: start a line with - [ ] and add a due date, for example:\n" +
                    "- [ ] Call Sam @due(2026-12-31)\n" +
                    "Tick a task in the Tasks tab, or change [ ] to [x] here.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
            PaperCard(modifier = Modifier.testTag("links_panel")) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionLabel("Links in this note")
                    if (linkItems.isEmpty()) {
                        Text(
                            text = "No wiki links yet. Type [[Note name]] in the note.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                    } else {
                        linkItems.forEachIndexed { index, link ->
                            val targetId = link.targetId
                            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Text("[[${link.label}]]", style = MaterialTheme.typography.titleSmall, color = Ink)
                                if (targetId != null) {
                                    Text(
                                        text = "Links to: ${link.targetTitle}" + if (link.archived) " (archived)" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Muted
                                    )
                                    TextButton(
                                        onClick = { onOpenLinked(currentDraft(), targetId) },
                                        modifier = Modifier.testTag("open_link_${link.label}")
                                    ) { Text("Open note") }
                                } else {
                                    Text(
                                        text = "No note has this name yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Muted
                                    )
                                    TextButton(
                                        onClick = { onCreateLinked(currentDraft(), link.label) },
                                        modifier = Modifier.testTag("create_link_${link.label}")
                                    ) { Text("Create note") }
                                }
                            }
                            if (index < linkItems.lastIndex) {
                                HorizontalDivider(color = Line.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }
            PaperCard(modifier = Modifier.testTag("backlinks_panel")) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionLabel("Backlinks")
                    when {
                        note == null -> Text(
                            text = "Save this note, then other notes that link to it will show here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                        backlinks.isEmpty() -> Text(
                            text = "No notes link here yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted
                        )
                        else -> backlinks.forEach { backlink ->
                            TextButton(
                                onClick = { onOpenLinked(currentDraft(), backlink.id) },
                                modifier = Modifier.fillMaxWidth().testTag("backlink_item")
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(backlink.title, style = MaterialTheme.typography.titleSmall, color = Ink)
                                    Text("Links to this note", style = MaterialTheme.typography.bodySmall, color = Muted)
                                }
                            }
                        }
                    }
                }
            }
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

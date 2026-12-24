package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.domain.ai.NoteProposal
import com.dirtymangotini.secondbrain.domain.ai.Proposals
import com.dirtymangotini.secondbrain.ui.theme.Cream
import com.dirtymangotini.secondbrain.ui.theme.Danger
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Muted

private data class ProposalDraft(
    val keep: Boolean,
    val title: String,
    val body: String,
    val tasks: String,
    val tags: String,
    val links: String
) {
    fun toProposal(): NoteProposal = NoteProposal(
        title = title.trim(),
        body = body.trim(),
        tasks = Proposals.parseTasksText(tasks),
        tags = Proposals.parseTagsText(tags),
        links = Proposals.parseLinksText(links)
    )

    companion object {
        fun from(proposal: NoteProposal): ProposalDraft = ProposalDraft(
            keep = true,
            title = proposal.title,
            body = proposal.body,
            tasks = Proposals.tasksToText(proposal.tasks),
            tags = Proposals.tagsToText(proposal.tags),
            links = Proposals.linksToText(proposal.links)
        )
    }
}

@Composable
fun BrainDumpConfirmScreen(
    proposals: List<NoteProposal>,
    saving: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSave: (List<NoteProposal>) -> Unit
) {
    val focus = LocalFocusManager.current
    var drafts by remember(proposals) { mutableStateOf(proposals.map { ProposalDraft.from(it) }) }
    val keptCount = drafts.count { it.keep }

    Surface(color = Cream, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp)
            ) {
                TextButton(
                    onClick = onBack,
                    enabled = !saving,
                    modifier = Modifier.testTag("proposals_back")
                ) {
                    Text("Back")
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { onSave(drafts.filter { it.keep }.map { it.toProposal() }) },
                    enabled = keptCount > 0 && !saving,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("save_proposals")
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Saving…")
                    } else {
                        Text("Save kept")
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ScreenHeader(
                    "Check proposals",
                    "Nothing is saved yet. Edit, drop or keep each note, then tap Save kept. Dropped notes are ignored."
                )
                Text(
                    text = if (keptCount == 1) "1 note will be saved to the Inbox." else "$keptCount notes will be saved to the Inbox.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                    modifier = Modifier.testTag("proposals_count")
                )
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Danger,
                        modifier = Modifier.testTag("proposals_error")
                    )
                }

                drafts.forEachIndexed { index, draft ->
                    PaperCard(modifier = Modifier.testTag("proposal_card_$index")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                SectionLabel("Proposal ${index + 1}")
                                Text(
                                    text = if (draft.keep) "Keep this note" else "Dropped",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (draft.keep) Ink else Muted,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Switch(
                                checked = draft.keep,
                                onCheckedChange = { keep ->
                                    drafts = drafts.toMutableList().also { it[index] = draft.copy(keep = keep) }
                                },
                                modifier = Modifier.testTag("proposal_keep_$index")
                            )
                        }
                        if (draft.keep) {
                            OutlinedTextField(
                                value = draft.title,
                                onValueChange = { title ->
                                    drafts = drafts.toMutableList().also { it[index] = draft.copy(title = title) }
                                },
                                label = { Text("Title") },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("proposal_title_$index")
                            )
                            OutlinedTextField(
                                value = draft.body,
                                onValueChange = { body ->
                                    drafts = drafts.toMutableList().also { it[index] = draft.copy(body = body) }
                                },
                                label = { Text("Note text") },
                                minLines = 3,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("proposal_body_$index")
                            )
                            OutlinedTextField(
                                value = draft.tasks,
                                onValueChange = { tasks ->
                                    drafts = drafts.toMutableList().also { it[index] = draft.copy(tasks = tasks) }
                                },
                                label = { Text("Tasks (one per line, add @due(YYYY-MM-DD))") },
                                placeholder = { Text("Buy seeds @due(2026-12-31)") },
                                minLines = 2,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("proposal_tasks_$index")
                            )
                            OutlinedTextField(
                                value = draft.tags,
                                onValueChange = { tags ->
                                    drafts = drafts.toMutableList().also { it[index] = draft.copy(tags = tags) }
                                },
                                label = { Text("Tags (comma separated)") },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("proposal_tags_$index")
                            )
                            OutlinedTextField(
                                value = draft.links,
                                onValueChange = { links ->
                                    drafts = drafts.toMutableList().also { it[index] = draft.copy(links = links) }
                                },
                                label = { Text("Link to existing notes (titles, comma separated)") },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("proposal_links_$index")
                            )
                        }
                    }
                }
                Text(
                    text = "Each kept note starts in the Inbox. Tasks become checklist lines in the note, and links become [[wiki links]].",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }
        }
    }
}

package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.data.NoteWithTags
import com.dirtymangotini.secondbrain.data.TaskRow
import com.dirtymangotini.secondbrain.domain.ReviewPlanner
import com.dirtymangotini.secondbrain.ui.theme.Danger
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Muted
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One place to clear the local backlog: tasks now due, undated open loops, stale active
 * notes, and notes left in the Inbox. Every action is a normal local action; no AI is used.
 */
@Composable
fun ReviewScreen(
    notes: List<NoteWithTags>,
    tasks: List<TaskRow>,
    onBack: () -> Unit,
    onToggleTask: (String) -> Unit,
    onOpenNote: (Long) -> Unit,
    onFileNote: (Long) -> Unit,
    onArchiveNote: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val plan = remember(notes, tasks, today) { ReviewPlanner.plan(notes, tasks, today) }
    val dateFormat = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("review_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            TextButton(onClick = onBack, modifier = Modifier.testTag("review_back")) {
                Text("Back to Inbox")
            }
        }
        item {
            ScreenHeader(
                "Review",
                "Open loops, stale notes, tasks now due and notes left in the Inbox. Clear your backlog in one place. All of this runs on this phone."
            )
        }
        item {
            PaperCard {
                SectionLabel("Backlog at a glance")
                Text(
                    text = "Tasks now due: ${plan.tasksNowDue.size} · Open loops: ${plan.openLoops.size} · " +
                        "Stale notes: ${plan.staleNotes.size} · In Inbox: ${plan.inboxNotes.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                    modifier = Modifier.padding(top = 8.dp).testTag("review_summary")
                )
            }
        }
        if (plan.empty) {
            item {
                EmptyState(
                    icon = Icons.Rounded.CheckCircle,
                    title = "Nothing needs review",
                    body = "No tasks are due now, no undated open loops, no stale notes and nothing is left in the Inbox."
                )
            }
        }

        if (plan.tasksNowDue.isNotEmpty()) {
            item { SectionLabel("Tasks now due (${plan.tasksNowDue.size})", Modifier.padding(top = 6.dp)) }
            item {
                Text(
                    text = "Open tasks due today or overdue. Tick one to finish it, or open its note.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
            items(plan.tasksNowDue, key = { "due_${it.task.id}" }) { row ->
                val due = row.task.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val dueText = when {
                    due != null && due.isBefore(today) -> "Overdue · ${due.format(dateFormat)}"
                    else -> "Due today"
                }
                ReviewTaskRow(
                    row = row,
                    dueText = dueText,
                    isOverdue = due?.isBefore(today) == true,
                    cardTag = "review_due_task",
                    checkboxTag = "review_due_check",
                    onToggle = { onToggleTask(row.task.id) },
                    onOpen = { onOpenNote(row.task.noteId) }
                )
            }
        }

        if (plan.openLoops.isNotEmpty()) {
            item { SectionLabel("Open loops (${plan.openLoops.size})", Modifier.padding(top = 6.dp)) }
            item {
                Text(
                    text = "Open tasks with no due date. Tick one to finish it, or open its note to set a date.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
            items(plan.openLoops, key = { "loop_${it.task.id}" }) { row ->
                ReviewTaskRow(
                    row = row,
                    dueText = "No due date",
                    isOverdue = false,
                    cardTag = "review_loop_task",
                    checkboxTag = "review_loop_check",
                    onToggle = { onToggleTask(row.task.id) },
                    onOpen = { onOpenNote(row.task.noteId) }
                )
            }
        }

        if (plan.staleNotes.isNotEmpty()) {
            item { SectionLabel("Stale notes (${plan.staleNotes.size})", Modifier.padding(top = 6.dp)) }
            item {
                Text(
                    text = "Active notes not changed for ${ReviewPlanner.STALE_DAYS} days or more. Open one to bring it up to date, or archive it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
            items(plan.staleNotes, key = { "stale_${it.noteId}" }) { stale ->
                PaperCard(modifier = Modifier.testTag("review_stale_note")) {
                    Text(
                        text = stale.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Last changed ${formatShortDate(stale.updatedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenNote(stale.noteId) },
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("review_stale_open")
                        ) { Text("Open") }
                        OutlinedButton(
                            onClick = { onArchiveNote(stale.noteId) },
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("review_stale_archive")
                        ) { Text("Archive") }
                    }
                }
            }
        }

        if (plan.inboxNotes.isNotEmpty()) {
            item { SectionLabel("Left in Inbox (${plan.inboxNotes.size})", Modifier.padding(top = 6.dp)) }
            item {
                Text(
                    text = "Notes still waiting in the Inbox. File one to clear it, or open it to edit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
            items(plan.inboxNotes, key = { "inbox_${it.note.id}" }) { item ->
                PaperCard(modifier = Modifier.testTag("review_inbox_note")) {
                    Text(
                        text = item.note.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "In Inbox · changed ${formatShortDate(item.note.updatedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenNote(item.note.id) },
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("review_inbox_open")
                        ) { Text("Open") }
                        OutlinedButton(
                            onClick = { onFileNote(item.note.id) },
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("review_inbox_file")
                        ) { Text("File") }
                    }
                }
            }
        }
        item { Column(Modifier.padding(bottom = 12.dp)) {} }
    }
}

@Composable
private fun ReviewTaskRow(
    row: TaskRow,
    dueText: String,
    isOverdue: Boolean,
    cardTag: String,
    checkboxTag: String,
    onToggle: () -> Unit,
    onOpen: () -> Unit
) {
    PaperCard(modifier = Modifier.testTag(cardTag)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = false,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag(checkboxTag)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpen() }
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = row.task.text,
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink
                )
                Text(
                    text = "in ${row.noteTitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = dueText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOverdue) Danger else Muted,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

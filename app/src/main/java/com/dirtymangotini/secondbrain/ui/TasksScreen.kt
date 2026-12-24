package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.data.TaskRow
import com.dirtymangotini.secondbrain.ui.theme.Danger
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Muted
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TasksScreen(
    tasks: List<TaskRow>,
    onToggle: (String) -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val overdue = remember(tasks) {
        tasks.filter { row -> parseDate(row)?.isBefore(today) == true }
    }
    val dueToday = remember(tasks) {
        tasks.filter { row -> parseDate(row) == today }
    }
    val upcoming = remember(tasks) {
        tasks.filter { row -> parseDate(row)?.isAfter(today) == true }
    }
    val noDueDate = remember(tasks) {
        tasks.filter { row -> parseDate(row) == null }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("tasks_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenHeader("Tasks", "Open tasks across your notes. Tap a task to open its note.")
        }
        if (tasks.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.TaskAlt,
                    title = "No open tasks",
                    body = "Add a line like - [ ] Call Sam @due(2026-12-31) inside any note."
                )
            }
        }
        taskSection("Overdue", overdue, today, onToggle, onOpen)
        taskSection("Today", dueToday, today, onToggle, onOpen)
        taskSection("Upcoming", upcoming, today, onToggle, onOpen)
        taskSection("No due date", noDueDate, today, onToggle, onOpen)
    }
}

private fun parseDate(row: TaskRow): LocalDate? =
    row.task.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

private fun LazyListScope.taskSection(
    label: String,
    rows: List<TaskRow>,
    today: LocalDate,
    onToggle: (String) -> Unit,
    onOpen: (Long) -> Unit
) {
    if (rows.isEmpty()) return
    item(key = "header_$label") {
        SectionLabel(label, Modifier.padding(top = 8.dp))
    }
    items(rows, key = { it.task.id }) { row ->
        val due = parseDate(row)
        val isOverdue = due?.isBefore(today) == true
        PaperCard(modifier = Modifier.testTag("task_card")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = row.task.done,
                    onCheckedChange = { onToggle(row.task.id) },
                    modifier = Modifier.testTag("task_checkbox")
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpen(row.task.noteId) }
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
                    if (due != null) {
                        val dueText = when {
                            due.isBefore(today) -> "Overdue · ${due.format(shortDateFormat())}"
                            due == today -> "Due today"
                            else -> "Due ${due.format(shortDateFormat())}"
                        }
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
    }
}

private fun shortDateFormat(): DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

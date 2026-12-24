package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.data.NoteWithTags
import com.dirtymangotini.secondbrain.ui.theme.Muted
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InboxScreen(
    notes: List<NoteWithTags>,
    onQuickCapture: (String) -> Unit,
    onOpen: (Long) -> Unit,
    onFile: (Long) -> Unit,
    onDaily: () -> Unit,
    onNewNote: () -> Unit,
    reviewCount: Int = 0,
    onOpenReview: () -> Unit = {},
    modifier: Modifier = Modifier,
    focusQuickCapture: Int = 0
) {
    val inbox = remember(notes) {
        notes.filter { it.note.inInbox && !it.note.archived }
            .sortedWith(compareByDescending<NoteWithTags> { it.note.pinned }.thenByDescending { it.note.updatedAt })
    }
    var quick by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val todayLabel = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())) }

    // A tap on the widget or tile asks for the quick capture box with the keyboard up.
    LaunchedEffect(focusQuickCapture) {
        if (focusQuickCapture > 0) {
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
            delay(80)
            keyboard?.show()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("inbox_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "Inbox",
                subtitle = "Everything you capture lands here first. File it when you are ready."
            )
        }
        item {
            PaperCard {
                OutlinedTextField(
                    value = quick,
                    onValueChange = { quick = it },
                    placeholder = { Text("Write a thought…") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("quick_capture")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                ) {
                    OutlinedButton(
                        onClick = onNewNote,
                        modifier = Modifier.testTag("open_new_note")
                    ) { Text("Open editor") }
                    Button(
                        onClick = {
                            val text = quick.trim()
                            if (text.isNotEmpty()) {
                                onQuickCapture(text)
                                quick = ""
                                focus.clearFocus()
                            }
                        },
                        enabled = quick.isNotBlank(),
                        modifier = Modifier.testTag("save_quick")
                    ) { Text("Save to Inbox") }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onDaily,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("daily_note")
            ) {
                Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Daily note · $todayLabel")
            }
        }
        item {
            PaperCard {
                SectionLabel("Review")
                Text(
                    text = if (reviewCount == 0) {
                        "Backlog is clear: no tasks due now, no open loops, no stale notes and nothing left in the Inbox."
                    } else {
                        "$reviewCount ${if (reviewCount == 1) "item needs" else "items need"} a look: tasks now due, open loops, stale notes and notes left in the Inbox."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 8.dp).testTag("review_summary")
                )
                OutlinedButton(
                    onClick = onOpenReview,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("open_review")
                ) {
                    Text(if (reviewCount == 0) "Open review" else "Review backlog · $reviewCount")
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("In Inbox", Modifier.weight(1f))
                Text(
                    text = "${inbox.size} ${if (inbox.size == 1) "note" else "notes"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted
                )
            }
        }
        if (inbox.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Inbox,
                    title = "Nothing waiting",
                    body = "Capture a quick thought above. It will wait here until you file it."
                )
            }
        } else {
            items(inbox, key = { it.note.id }) { item ->
                NoteCard(
                    item = item,
                    onClick = { onOpen(item.note.id) },
                    onFile = { onFile(item.note.id) }
                )
            }
        }
    }
}

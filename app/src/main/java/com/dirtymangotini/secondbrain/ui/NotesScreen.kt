package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.data.NoteWithTags

@Composable
fun NotesScreen(
    notes: List<NoteWithTags>,
    onOpen: (Long) -> Unit,
    onRestore: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showArchive by rememberSaveable { mutableStateOf(false) }
    val active = remember(notes) {
        notes.filter { !it.note.archived }
            .sortedWith(compareByDescending<NoteWithTags> { it.note.pinned }.thenByDescending { it.note.updatedAt })
    }
    val archived = remember(notes) {
        notes.filter { it.note.archived }.sortedByDescending { it.note.updatedAt }
    }
    val shown = if (showArchive) archived else active

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("notes_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader("Notes", "Tags, pins and archived notes live here.")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showArchive,
                    onClick = { showArchive = false },
                    label = { Text("Active (${active.size})") },
                    modifier = Modifier.testTag("chip_active")
                )
                FilterChip(
                    selected = showArchive,
                    onClick = { showArchive = true },
                    label = { Text("Archive (${archived.size})") },
                    modifier = Modifier.testTag("chip_archive")
                )
            }
        }
        if (shown.isEmpty()) {
            item {
                EmptyState(
                    icon = if (showArchive) Icons.Rounded.Archive else Icons.Rounded.Description,
                    title = if (showArchive) "No archived notes" else "No notes yet",
                    body = if (showArchive) {
                        "Archived notes wait here. Tap Restore to bring one back."
                    } else {
                        "Write a quick note in the Inbox, or open the editor to start a longer one."
                    }
                )
            }
        } else {
            items(shown, key = { it.note.id }) { item ->
                NoteCard(
                    item = item,
                    onClick = { onOpen(item.note.id) },
                    onRestore = if (showArchive) ({ onRestore(item.note.id) }) else null
                )
            }
        }
    }
}

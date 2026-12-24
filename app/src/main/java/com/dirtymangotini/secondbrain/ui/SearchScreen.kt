package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.data.SearchHit
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Line
import com.dirtymangotini.secondbrain.ui.theme.Muted
import com.dirtymangotini.secondbrain.ui.theme.Paper

@Composable
fun SearchScreen(
    query: String,
    includeArchived: Boolean,
    results: List<SearchHit>,
    onQueryChange: (String) -> Unit,
    onIncludeArchivedChange: (Boolean) -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("search_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenHeader("Search", "Find words in titles, notes and tags. Text search only in this version.")
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search your notes") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("search_input")
            )
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = includeArchived,
                    onCheckedChange = onIncludeArchivedChange,
                    modifier = Modifier.testTag("include_archived")
                )
                Text(
                    text = "Include archived notes",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Spacer(Modifier.weight(1f))
                if (query.isNotBlank()) {
                    Text(
                        text = "${results.size} found",
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted
                    )
                }
            }
        }
        if (query.isBlank()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Search,
                    title = "Search your second brain",
                    body = "Try a word, a name or a tag."
                )
            }
        } else if (results.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = "No matches",
                    body = "Try fewer or different words, or include archived notes."
                )
            }
        } else {
            items(results, key = { it.noteId }) { hit ->
                SearchHitCard(hit, query, onOpen)
            }
        }
    }
}

@Composable
private fun SearchHitCard(hit: SearchHit, query: String, onOpen: (Long) -> Unit) {
    Surface(
        onClick = { onOpen(hit.noteId) },
        shape = RoundedCornerShape(18.dp),
        color = Paper,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth().testTag("search_result")
    ) {
        Column(Modifier.padding(16.dp)) {
            HighlightedText(
                text = hit.title,
                query = query,
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                maxLines = 2
            )
            HighlightedText(
                text = hit.snippet.ifBlank { "No text yet." },
                query = query,
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                maxLines = 3,
                modifier = Modifier.padding(top = 6.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 10.dp)
            ) {
                if (hit.inInbox && !hit.archived) InboxPill()
                hit.tags.take(3).forEach { TagPill(it) }
                if (hit.archived) {
                    Text("Archived", style = MaterialTheme.typography.labelSmall, color = Muted)
                }
            }
        }
    }
}

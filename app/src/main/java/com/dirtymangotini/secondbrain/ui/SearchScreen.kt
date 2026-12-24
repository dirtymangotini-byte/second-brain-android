package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import com.dirtymangotini.secondbrain.data.EmbeddingIndexState
import com.dirtymangotini.secondbrain.data.SearchHit
import com.dirtymangotini.secondbrain.domain.search.SearchMode
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Line
import com.dirtymangotini.secondbrain.ui.theme.Muted
import com.dirtymangotini.secondbrain.ui.theme.Paper
import com.dirtymangotini.secondbrain.ui.theme.Sage
import kotlin.math.roundToInt

@Composable
fun SearchScreen(
    query: String,
    includeArchived: Boolean,
    results: List<SearchHit>,
    mode: SearchMode,
    indexState: EmbeddingIndexState,
    onModeChange: (SearchMode) -> Unit,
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
            ScreenHeader(
                "Search",
                "Find notes by words or by meaning on this phone. Keyword search matches titles, notes and tags. Meaning search uses the bundled on-phone model with no key and no network."
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        if (mode == SearchMode.MEANING) "Describe what the note is about"
                        else "Search your notes"
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("search_input")
            )
        }
        item {
            PaperCard {
                SectionLabel("Search mode")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    SearchMode.values().forEach { item ->
                        FilterChip(
                            selected = mode == item,
                            onClick = { onModeChange(item) },
                            label = { Text(item.label) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("search_mode_${item.id}")
                        )
                    }
                }
                Text(
                    text = if (mode == SearchMode.KEYWORD) {
                        "Search mode: Keyword. Matches the words in titles, notes and tags, the same as before."
                    } else {
                        "Search mode: Meaning. Finds notes with a similar meaning, even when they use different words. Runs on this phone."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                    modifier = Modifier.padding(top = 6.dp).testTag("search_mode_label")
                )
                if (mode == SearchMode.MEANING) {
                    Text(
                        text = indexState.statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (indexState.complete) Sage else Muted,
                        modifier = Modifier.padding(top = 6.dp).testTag("meaning_index_status")
                    )
                }
            }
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
                    title = if (mode == SearchMode.KEYWORD) "Search your second brain" else "Search by meaning",
                    body = if (mode == SearchMode.KEYWORD) {
                        "Try a word, a name or a tag."
                    } else {
                        "Describe the idea in your own words. No key and no network are needed."
                    }
                )
            }
        } else if (results.isEmpty()) {
            item {
                val stillBuilding = mode == SearchMode.MEANING && indexState.pendingNotes > 0
                EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = when {
                        stillBuilding && indexState.indexedNotes == 0 -> "Meaning index is still building"
                        stillBuilding -> "No meaning matches yet"
                        mode == SearchMode.MEANING -> "No meaning matches"
                        else -> "No matches"
                    },
                    body = when {
                        stillBuilding && indexState.indexedNotes == 0 ->
                            "${indexState.pendingNotes} of ${indexState.totalNotes} notes are not indexed yet. Meaning search can only look at indexed notes. Try Keyword search, or wait a moment."
                        stillBuilding ->
                            "${indexState.pendingNotes} notes are not indexed yet, so a match may still appear. Try Keyword search, or wait a moment."
                        mode == SearchMode.MEANING ->
                            "Try different words, or switch to Keyword search for exact words."
                        else -> "Try fewer or different words, or include archived notes."
                    }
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
            if (hit.score != null) {
                Text(
                    text = "Meaning match ${(hit.score * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = Sage,
                    modifier = Modifier.padding(top = 6.dp).testTag("meaning_score")
                )
            }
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

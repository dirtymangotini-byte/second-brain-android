package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.domain.ChangelogEntry
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Muted
import com.dirtymangotini.secondbrain.ui.theme.Sage
import com.dirtymangotini.secondbrain.ui.theme.SageSoft

/**
 * Settings → What's new. Reads the changelog bundled from the repo-root CHANGELOG.md.
 * It works offline and marks the version that is installed on this phone.
 */
@Composable
fun ChangelogScreen(
    entries: List<ChangelogEntry>,
    currentVersion: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("changelog_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack, modifier = Modifier.testTag("changelog_back")) {
            Text("Back to Settings")
        }
        ScreenHeader(
            "What's new",
            "Bundled with this app and read from one local file. Works offline. Newest version first, back to v0.1.0."
        )
        if (entries.isEmpty()) {
            Text(
                text = "The bundled changelog could not be read.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                modifier = Modifier.testTag("changelog_empty")
            )
        } else {
            entries.forEach { entry ->
                ChangelogCard(entry = entry, isCurrent = entry.version == currentVersion)
            }
        }
        Column(Modifier.padding(bottom = 12.dp)) {}
    }
}

@Composable
private fun ChangelogCard(entry: ChangelogEntry, isCurrent: Boolean) {
    PaperCard(modifier = Modifier.fillMaxWidth().testTag("changelog_version_${entry.version}")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Version ${entry.version}",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                modifier = Modifier.weight(1f)
            )
            if (isCurrent) {
                Surface(
                    shape = CircleShape,
                    color = SageSoft,
                    modifier = Modifier.testTag("changelog_current")
                ) {
                    Text(
                        text = "This version",
                        style = MaterialTheme.typography.labelSmall,
                        color = Sage,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
        Text(
            text = entry.body
                .lines()
                .joinToString("\n") { line ->
                    if (line.trimStart().startsWith("- ")) {
                        "• " + line.trimStart().removePrefix("- ")
                    } else {
                        line
                    }
                },
            style = MaterialTheme.typography.bodyMedium,
            color = Ink,
            modifier = Modifier.padding(top = 8.dp).testTag("changelog_body_${entry.version}")
        )
    }
}

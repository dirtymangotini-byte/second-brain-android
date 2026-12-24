package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.AiSettingsUi
import com.dirtymangotini.secondbrain.domain.ai.AiEngine
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Muted

@Composable
fun AiHubScreen(
    settings: AiSettingsUi,
    onOpenSettings: () -> Unit,
    onOpenBrainDump: () -> Unit,
    onOpenAskNotes: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("ai_hub_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            "AI",
            "Use the optional on-device model with no key, or your own key. Your notes stay on the phone unless you choose to send a brain dump or a context pack to your provider."
        )

        PaperCard {
            SectionLabel("Status")
            val status = when {
                settings.engine == AiEngine.ON_DEVICE && settings.onDeviceAvailable ->
                    "AI is on with the on-device model. No key is used. Nothing leaves this phone."
                settings.engine == AiEngine.ON_DEVICE ->
                    (settings.onDeviceReason ?: "The on-device model is not available on this phone.") +
                        " On-device AI is off. Use your own key, or the no-key options in Brain dump and Ask your notes."
                settings.ready ->
                    "AI is on with ${settings.provider.label} (${settings.model}). Calls go only to ${settings.baseUrl} using your saved key."
                settings.hasKey ->
                    "A key is saved, but AI settings are incomplete. Add a base URL and model in AI settings."
                else ->
                    "No AI key is set. AI is off. You can still save a brain dump as one note, split it on this phone, and preview a retrieval context pack. No provider is called without your key."
            }
            Text(
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                modifier = Modifier.padding(top = 8.dp).testTag("ai_hub_status")
            )
            OutlinedButton(
                onClick = onOpenSettings,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("open_ai_settings")
            ) {
                Text(
                    when {
                        settings.engine == AiEngine.ON_DEVICE -> "AI settings"
                        settings.hasKey -> "AI provider settings"
                        else -> "Add an AI key in settings"
                    }
                )
            }
            Text(
                text = "With your own key, the key is encrypted with Android Keystore. It never goes into backups, exports or logs. The on-device model needs no key and no network.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        PaperCard {
            SectionLabel("Brain dump")
            Text(
                text = "Paste a messy stream of thought. AI can split it into separate proposed notes, pull out tasks with dates, suggest tags and suggest links to existing notes. Every proposal opens on a confirm screen where you can edit, drop or keep each one. Nothing is saved until you tap Save kept.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                modifier = Modifier.padding(top = 8.dp)
            )
            Button(
                onClick = onOpenBrainDump,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("open_brain_dump")
            ) {
                Text("Open Brain dump")
            }
            Text(
                text = "With the on-device model, splitting runs here with no key and no network. With no AI at all, you can still save the text as one note or split it on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        PaperCard {
            SectionLabel("Ask your notes")
            Text(
                text = "Ask a question across your notes. Second Brain searches your notes on this phone, builds a small context pack inside a token budget, and lets you preview exactly what will be sent. Answers must cite your notes and list them as tappable sources. If your notes do not cover the question, the answer says so instead of guessing.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                modifier = Modifier.padding(top = 8.dp)
            )
            Button(
                onClick = onOpenAskNotes,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("open_ask_notes")
            ) {
                Text("Open Ask your notes")
            }
            Text(
                text = "With the on-device model, answers are quoted from your notes with real sources and no key. With no AI, you can still preview the context pack. Archived notes are not searched.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        Text(
            text = "AI never runs on its own. Nothing is sent at app start. The on-device model stays on this phone, and no provider is set by default.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }
}

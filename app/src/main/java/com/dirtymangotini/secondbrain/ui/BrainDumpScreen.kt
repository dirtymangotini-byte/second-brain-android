package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.AiSettingsUi
import com.dirtymangotini.secondbrain.BrainDumpUiState
import com.dirtymangotini.secondbrain.domain.ai.AiEngine
import com.dirtymangotini.secondbrain.ui.theme.Danger
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Muted

@Composable
fun BrainDumpScreen(
    text: String,
    onTextChange: (String) -> Unit,
    settings: AiSettingsUi,
    state: BrainDumpUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onSplitWithAi: () -> Unit,
    onSplitLocally: () -> Unit,
    onSaveAsOneNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("brain_dump_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack, enabled = !state.busy, modifier = Modifier.testTag("brain_dump_back")) {
            Text("Back to AI")
        }
        ScreenHeader(
            "Brain dump",
            "Paste a messy stream of thought. The assistant can propose separate notes, tasks with dates, tags and links. Nothing is saved until you confirm on the next screen."
        )

        if (!settings.ready) {
            PaperCard(modifier = Modifier.testTag("brain_dump_no_key")) {
                SectionLabel(
                    when {
                        settings.engine == AiEngine.ON_DEVICE -> "On-device model unavailable"
                        !settings.hasKey -> "No key is set"
                        else -> "AI settings are incomplete"
                    }
                )
                Text(
                    text = when {
                        settings.engine == AiEngine.ON_DEVICE ->
                            (settings.onDeviceReason ?: "The on-device model is not available on this phone.") +
                                " Fall back: save this as one plain note, or split it on this phone into drafts you check first. Neither path uses the network."
                        !settings.hasKey ->
                            "No AI key is set. AI splitting is off. You can save this as one plain note, or split it on this phone into drafts you check first. Neither path uses the network."
                        else ->
                            "A key is saved, but the base URL or model is missing. Add them in AI settings. You can still save this as one plain note or split it on this phone."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                    modifier = Modifier.padding(top = 8.dp)
                )
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("open_ai_settings_from_dump")
                ) {
                    Text("Open AI settings")
                }
            }
        } else {
            PaperCard {
                SectionLabel(if (settings.engine == AiEngine.ON_DEVICE) "On-device AI is ready" else "AI is ready")
                Text(
                    text = if (settings.engine == AiEngine.ON_DEVICE) {
                        "Split with AI runs on this phone with the built-in on-device model. It splits the text below into drafts and reads #tags, checklist tasks, dates and existing note titles. No key, no network and nothing leaves this phone. Nothing is saved until you tap Save kept."
                    } else {
                        "Split with AI sends the text below and your note titles to ${settings.provider.label} at ${settings.baseUrl} using your key. It does not send other note bodies. The assistant cannot save anything; only your tap on Save kept does."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                    modifier = Modifier.padding(top = 8.dp).testTag("brain_dump_ai_disclosure")
                )
            }
        }

        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text("Your brain dump") },
            placeholder = { Text("Paste or type anything that is on your mind…") },
            minLines = 6,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().testTag("brain_dump_input")
        )
        Text(
            text = if (settings.engine == AiEngine.ON_DEVICE) {
                "On-device mode sends nothing anywhere. Split on this phone never uses the network."
            } else {
                "Nothing here is sent until you tap Split with AI. Split on this phone never uses the network."
            },
            style = MaterialTheme.typography.bodySmall,
            color = Muted
        )

        state.error?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = Danger,
                modifier = Modifier.testTag("brain_dump_error")
            )
        }

        if (settings.ready) {
            Button(
                onClick = onSplitWithAi,
                enabled = !state.busy && text.isNotBlank(),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("split_with_ai")
            ) {
                if (state.busy) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (settings.engine == AiEngine.ON_DEVICE) "Splitting on this phone…" else "Splitting with AI…")
                } else {
                    Text("Split with AI")
                }
            }
            OutlinedButton(
                onClick = onSplitLocally,
                enabled = !state.busy && text.isNotBlank(),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("split_locally")
            ) {
                Text("Split on this phone (no AI, no network)")
            }
            OutlinedButton(
                onClick = onSaveAsOneNote,
                enabled = !state.busy && text.isNotBlank(),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("save_as_one_note")
            ) {
                Text("Save as one note (no AI)")
            }
        } else {
            Button(
                onClick = onSaveAsOneNote,
                enabled = !state.busy && text.isNotBlank(),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("save_as_one_note")
            ) {
                if (state.busy) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Saving…")
                } else {
                    Text("Save as one note")
                }
            }
            Text(
                text = "Adds the whole text below as one Inbox note. No AI is used.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
            OutlinedButton(
                onClick = onSplitLocally,
                enabled = !state.busy && text.isNotBlank(),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("split_locally")
            ) {
                Text("Split on this phone (no AI, no network)")
            }
            Text(
                text = "Splits on blank lines and reads #tags, checklist tasks and existing note titles. You can edit, drop or keep every proposal before saving.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
        }
        Spacer(Modifier.size(12.dp))
    }
}

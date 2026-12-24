package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.AiChatMessage
import com.dirtymangotini.secondbrain.AiChatUiState
import com.dirtymangotini.secondbrain.AiSettingsUi
import com.dirtymangotini.secondbrain.domain.ai.AiEngine
import com.dirtymangotini.secondbrain.domain.ai.ContextPack
import com.dirtymangotini.secondbrain.ui.theme.Cream
import com.dirtymangotini.secondbrain.ui.theme.Danger
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Muted
import kotlinx.coroutines.launch

@Composable
fun AiChatScreen(
    settings: AiSettingsUi,
    chat: AiChatUiState,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onAsk: (String) -> Unit,
    onClearError: () -> Unit,
    onOpenNote: (Long) -> Unit,
    onPreview: suspend (String) -> ContextPack?,
    modifier: Modifier = Modifier
) {
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var question by rememberSaveable { mutableStateOf("") }
    var previewError by remember { mutableStateOf<String?>(null) }
    var previewPack by remember { mutableStateOf<ContextPack?>(null) }
    var previewTitle by remember { mutableStateOf("What will be sent") }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("ai_chat_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = onBack, modifier = Modifier.testTag("chat_back")) {
                Text("Back to AI")
            }
        }
        item {
            ScreenHeader(
                "Ask your notes",
                "The context pack is built on this phone from search results. You can preview it before sending. Archived notes are not searched."
            )
        }
        if (!settings.ready) {
            item {
                PaperCard(modifier = Modifier.testTag("chat_no_key")) {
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
                                    " Fall back: you can still preview the context pack, or add your own key in AI settings."
                            !settings.hasKey ->
                                "No AI key is set. You can preview the context pack, but asking needs your own key. Add one in AI settings. No provider is called without your key."
                            else ->
                                "A key is saved, but the base URL or model is missing. Add them in AI settings. You can still preview the context pack."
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
                            .testTag("open_ai_settings_from_chat")
                    ) {
                        Text("Open AI settings")
                    }
                }
            }
        } else {
            item {
                PaperCard {
                    SectionLabel(if (settings.engine == AiEngine.ON_DEVICE) "On this phone" else "Provider")
                    Text(
                        text = if (settings.engine == AiEngine.ON_DEVICE) {
                            "Answers come from the built-in on-device model. It quotes the best matching lines from the context pack, with real note sources. No key and no network are used. Nothing leaves this phone."
                        } else {
                            "Answers come from ${settings.provider.label} (${settings.model}) using your saved key. Only the context pack you preview is sent to ${settings.baseUrl}."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink,
                        modifier = Modifier.padding(top = 8.dp).testTag("chat_provider")
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = question,
                onValueChange = {
                    question = it
                    previewError = null
                    onClearError()
                },
                label = { Text("Your question") },
                placeholder = { Text("What did I decide about…") },
                minLines = 2,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().testTag("retrieval_question")
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onAsk(question) },
                    enabled = settings.ready && question.isNotBlank() && !chat.busy,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("ask_notes")
                ) {
                    if (chat.busy) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Asking…")
                    } else {
                        Text("Ask notes")
                    }
                }
                OutlinedButton(
                    onClick = {
                        val clean = question.trim()
                        if (clean.isEmpty()) {
                            previewError = "Type a question first."
                        } else {
                            scope.launch {
                                val pack = onPreview(clean)
                                if (pack == null) {
                                    previewError = "Could not build the context pack."
                                } else {
                                    previewError = null
                                    previewTitle = "What will be sent"
                                    previewPack = pack
                                }
                            }
                        }
                    },
                    enabled = question.isNotBlank() && !chat.busy,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("preview_context")
                ) {
                    Text("Preview what is sent")
                }
            }
        }
        previewError?.let { message ->
            item {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Danger,
                    modifier = Modifier.testTag("preview_error")
                )
            }
        }
        chat.error?.let { message ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("chat_error")
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Danger,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
        if (chat.busy) {
            item {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (settings.engine == AiEngine.ON_DEVICE) {
                            "Searching your notes and asking the on-device model…"
                        } else {
                            "Searching your notes and asking the provider…"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted
                    )
                }
            }
        }
        if (chat.messages.isEmpty() && !chat.busy) {
            item {
                Text(
                    text = "No answers yet. Ask a question above. If your notes do not cover it, the answer will say so.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                    modifier = Modifier.padding(top = 4.dp).testTag("chat_empty")
                )
            }
        } else if (chat.messages.isNotEmpty()) {
            item { SectionLabel("Answers") }
            items(chat.messages, key = { it.id }) { message ->
                ChatAnswerCard(
                    message = message,
                    onOpenNote = onOpenNote,
                    onShowPack = {
                        previewTitle = "What was sent"
                        previewPack = message.pack
                    }
                )
            }
        }
        item { Spacer(Modifier.size(12.dp)) }
    }

    previewPack?.let { pack ->
        ContextPreviewDialog(
            title = previewTitle,
            pack = pack,
            onDevice = settings.engine == AiEngine.ON_DEVICE && settings.onDeviceAvailable,
            onDismiss = { previewPack = null }
        )
    }
}

@Composable
private fun ChatAnswerCard(
    message: AiChatMessage,
    onOpenNote: (Long) -> Unit,
    onShowPack: () -> Unit
) {
    PaperCard(modifier = Modifier.testTag("chat_message_${message.id}")) {
        Text("You asked", style = MaterialTheme.typography.labelSmall, color = Muted)
        Text(
            text = message.question,
            style = MaterialTheme.typography.titleSmall,
            color = Ink,
            modifier = Modifier.padding(top = 2.dp)
        )
        Text(
            text = if (message.notCovered) "Not covered by your notes" else "Answer from your notes",
            style = MaterialTheme.typography.labelSmall,
            color = Muted,
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(
            text = message.answer,
            style = MaterialTheme.typography.bodyMedium,
            color = Ink,
            modifier = Modifier.padding(top = 4.dp).testTag("chat_answer_${message.id}")
        )
        if (message.sources.isNotEmpty()) {
            Text(
                text = "Sources used",
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                modifier = Modifier.padding(top = 12.dp)
            )
            message.sources.forEach { source ->
                OutlinedButton(
                    onClick = { onOpenNote(source.noteId) },
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("source_${source.noteId}")
                ) {
                    Text(source.title)
                }
            }
            Text(
                text = "Tap a source to open that note.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        TextButton(
            onClick = onShowPack,
            modifier = Modifier.padding(top = 4.dp).testTag("preview_sent_${message.id}")
        ) {
            Text("Preview what was sent")
        }
    }
}

@Composable
private fun ContextPreviewDialog(
    title: String,
    pack: ContextPack,
    onDevice: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("context_preview_dialog"),
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (pack.notes.isEmpty()) {
                    Text(
                        text = "No matching notes were found. The assistant is not called, and the answer says your notes do not cover the question.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink,
                        modifier = Modifier.testTag("context_no_notes")
                    )
                } else {
                    Text(
                        text = "About ${pack.approxTokens} tokens, inside a budget of about ${pack.budgetTokens} tokens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        modifier = Modifier.testTag("context_tokens")
                    )
                    Text(
                        text = "Notes in this pack: " + pack.notes.joinToString(", ") { it.title },
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        modifier = Modifier.padding(top = 4.dp).testTag("context_notes")
                    )
                }
                Text(
                    text = if (onDevice) {
                        "This is the exact context pack the on-device model reads on this phone. Nothing is sent anywhere."
                    } else {
                        "This is the exact text sent to your provider with your key:"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    modifier = Modifier.padding(top = 10.dp)
                )
                Surface(
                    color = Cream,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    Text(
                        text = pack.previewText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = Ink,
                        modifier = Modifier.padding(10.dp).testTag("context_preview_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("close_preview")
            ) {
                Text("Close")
            }
        }
    )
}

package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.AiSettingsUi
import com.dirtymangotini.secondbrain.AiTestUi
import com.dirtymangotini.secondbrain.domain.ai.AiProvider
import com.dirtymangotini.secondbrain.ui.theme.Danger
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Muted
import com.dirtymangotini.secondbrain.ui.theme.Sage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiSettingsScreen(
    settings: AiSettingsUi,
    test: AiTestUi,
    onBack: () -> Unit,
    onSave: (AiProvider, String, String, String) -> Boolean,
    onRemoveKey: () -> Unit,
    onTest: (AiProvider, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focus = LocalFocusManager.current
    var providerId by rememberSaveable(settings.provider.id) { mutableStateOf(settings.provider.id) }
    var baseUrl by rememberSaveable(settings.baseUrl) { mutableStateOf(settings.baseUrl) }
    var model by rememberSaveable(settings.model) { mutableStateOf(settings.model) }
    var apiKey by rememberSaveable { mutableStateOf("") }
    val provider = AiProvider.fromId(providerId)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("ai_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack, modifier = Modifier.testTag("ai_settings_back")) {
            Text("Back to AI")
        }
        ScreenHeader(
            "AI provider",
            "Use your own key with OpenAI-compatible endpoints, Anthropic Claude or Google Gemini."
        )

        PaperCard {
            SectionLabel("Provider")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                AiProvider.values().forEach { item ->
                    FilterChip(
                        selected = providerId == item.id,
                        onClick = { providerId = item.id },
                        label = { Text(item.label) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("ai_provider_${item.id}")
                    )
                }
            }
            Text(
                text = when (provider) {
                    AiProvider.OPENAI_COMPATIBLE ->
                        "OpenAI-compatible: paste the API base URL. It usually ends in /v1. Example: https://api.openai.com/v1"
                    AiProvider.ANTHROPIC ->
                        "Anthropic Claude: use the API base URL. Example: https://api.anthropic.com"
                    AiProvider.GEMINI ->
                        "Google Gemini: use the API base URL without /v1beta. Example: https://generativelanguage.googleapis.com"
                },
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        PaperCard {
            SectionLabel("Connection")
            Text(
                text = "Second Brain does not fill in a provider address for you. Enter the base URL, model name and your own API key. The base URL must start with https://.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 6.dp)
            )
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base URL") },
                placeholder = { Text("https://…") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("ai_base_url")
            )
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Model name") },
                placeholder = { Text("Exact model name from the provider") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("ai_model")
            )
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API key") },
                placeholder = {
                    Text(if (settings.hasKey) "Type a new key only to replace it" else "Paste your key")
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("ai_api_key")
            )
            Text(
                text = if (settings.hasKey) {
                    "A key is saved safely on this phone. It is kept in Android Keystore."
                } else {
                    "No key is saved."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (settings.hasKey) Sage else Muted,
                modifier = Modifier.padding(top = 6.dp).testTag("ai_key_state")
            )
            Text(
                text = "Test connection uses these fields. It does not save. Save stores the fields and encrypts the key. If the key field is empty, a saved key is kept.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 6.dp)
            )

            Button(
                onClick = {
                    if (onSave(provider, baseUrl, model, apiKey)) {
                        apiKey = ""
                    }
                },
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("save_ai_settings")
            ) {
                Text("Save settings")
            }

            OutlinedButton(
                onClick = { onTest(provider, baseUrl, model, apiKey) },
                enabled = !test.testing,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("test_connection")
            ) {
                if (test.testing) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Testing the connection…")
                } else {
                    Text("Test connection")
                }
            }
            test.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (test.success) Sage else Danger,
                    modifier = Modifier.padding(top = 10.dp).testTag("ai_test_result")
                )
            }
            settings.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (settings.messageIsError) Danger else Ink,
                    modifier = Modifier.padding(top = 10.dp).testTag("ai_settings_message")
                )
            }
            if (settings.hasKey) {
                OutlinedButton(
                    onClick = {
                        apiKey = ""
                        onRemoveKey()
                    },
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("remove_ai_key")
                ) {
                    Text("Remove saved key")
                }
            }
        }

        PaperCard {
            SectionLabel("What is sent and where")
            Text(
                text = "• The key is encrypted with Android Keystore and kept only on this phone.\n" +
                    "• The key is never in plain preferences, exports, JSON backups or logs.\n" +
                    "• No provider is set by default. AI stays off until you add a key.\n" +
                    "• Test connection sends a short test message to the provider you entered.\n" +
                    "• Brain dump sends the text you paste and your note titles, not other note bodies.\n" +
                    "• Ask your notes sends only the context pack you can preview, with your question.\n" +
                    "• Nothing is sent until you tap Test connection, Split with AI or Ask notes.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                modifier = Modifier.padding(top = 8.dp)
            )
            Row(modifier = Modifier.padding(top = 8.dp)) {
                Text(
                    text = "Calls go only to the base URL you enter here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }

        Spacer(Modifier.size(12.dp))
    }
}

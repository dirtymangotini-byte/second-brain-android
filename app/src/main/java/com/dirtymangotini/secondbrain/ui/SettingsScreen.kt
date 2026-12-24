package com.dirtymangotini.secondbrain.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dirtymangotini.secondbrain.BuildConfig
import com.dirtymangotini.secondbrain.UpdateUiState
import com.dirtymangotini.secondbrain.data.ExportKind
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Muted

@Composable
fun SettingsScreen(
    update: UpdateUiState,
    aiSummary: String,
    onOpenAiSettings: () -> Unit,
    onOpenChangelog: () -> Unit,
    canInstall: () -> Boolean,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenInstallSettings: () -> Unit,
    onExport: (ExportKind) -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader("Settings", "AI, updates, what's new, backups and plain facts about your data.")

        PaperCard {
            SectionLabel("AI (your own key)")
            Text(
                text = aiSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                modifier = Modifier.padding(top = 8.dp).testTag("ai_settings_summary")
            )
            Text(
                text = "AI is off until you choose the on-device model or add your own key. The on-device model needs no key and no network. With your own key, the key is encrypted with Android Keystore and stays on this phone. No provider is set by default.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 6.dp)
            )
            SettingsButton("AI provider settings", "open_ai_settings", Modifier.padding(top = 10.dp), onClick = onOpenAiSettings)
        }

        PaperCard {
            SectionLabel("App updates")
            Text(
                text = "Second Brain uses the internet to check GitHub Releases for a newer version and download its APK. It also makes AI calls only when you tap Test connection, Split with AI or Ask notes, and only to the provider you entered with your own key. Notes, tasks, search, shared text, voice text and exports stay on this phone unless you submit them to your chosen provider.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = installedVersionText(),
                style = MaterialTheme.typography.titleSmall,
                color = Ink,
                modifier = Modifier.padding(top = 12.dp)
            )
            OutlinedButton(
                onClick = onCheckUpdates,
                enabled = !update.checking && !update.downloading,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).defaultMinSize(minHeight = 48.dp).testTag("check_updates")
            ) {
                if (update.checking) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Checking GitHub…")
                } else {
                    Text("Check for updates")
                }
            }
            update.info?.let { info ->
                Text(
                    text = "Version ${info.versionName} (build ${info.buildNumber}) is available",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                    modifier = Modifier.padding(top = 14.dp)
                )
                Text(
                    text = "What changed:\n${info.notes}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Button(
                    onClick = {
                        when {
                            update.downloading -> Unit
                            update.downloadedPath == null -> onDownloadUpdate()
                            canInstall() -> onInstallUpdate()
                            else -> onOpenInstallSettings()
                        }
                    },
                    enabled = !update.downloading,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).defaultMinSize(minHeight = 48.dp).testTag("update_action")
                ) {
                    if (update.downloading) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Downloading…")
                    } else {
                        Text(if (update.downloadedPath == null) "Update" else "Install update")
                    }
                }
                Text(
                    text = if (update.downloadedPath == null) {
                        "Android opens its own installer after the download. Second Brain never installs anything unless you tap the update button and confirm."
                    } else {
                        "Tap Install update to open Android's installer. If Android asks, allow installs from Second Brain, then tap Install update again."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            update.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink,
                    modifier = Modifier.padding(top = 10.dp).testTag("update_message")
                )
            }
            Text(
                text = "Older installs can still open github.com/dirtymangotini-byte/second-brain-android/releases/tag/android-latest to catch up.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        PaperCard {
            SectionLabel("What's new")
            Text(
                text = "Read the changelog bundled with this app. It works offline, newest version first, back to v0.1.0.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                modifier = Modifier.padding(top = 8.dp)
            )
            SettingsButton("What's new", "open_changelog", Modifier.padding(top = 10.dp), onClick = onOpenChangelog)
        }

        PaperCard {
            SectionLabel("Your data")
            Text(
                text = "Exports go through Android's file picker. Nothing is uploaded. A JSON backup can be restored on this phone or a new one.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                modifier = Modifier.padding(top = 8.dp)
            )
            SettingsButton("Export Markdown (.zip)", "export_markdown", Modifier.padding(top = 12.dp)) {
                onExport(ExportKind.MARKDOWN_ZIP)
            }
            SettingsButton("Export plain text (.zip)", "export_text", Modifier.padding(top = 8.dp)) {
                onExport(ExportKind.TEXT_ZIP)
            }
            SettingsButton("Back up as JSON", "export_json", Modifier.padding(top = 8.dp)) {
                onExport(ExportKind.JSON)
            }
            SettingsButton("Restore from JSON…", "restore_json", Modifier.padding(top = 8.dp)) {
                onRestore()
            }
            Text(
                text = "A restore replaces all notes on this phone after a preview. It saves a safety copy of the current notes inside the app first.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        PaperCard {
            SectionLabel("Privacy and permissions")
            Text(
                text = "• No account, no cloud sync, no analytics, no server of ours, no Firebase.\n" +
                    "• Notes live in a private database on this phone. Android backup and device transfer are off.\n" +
                    "• INTERNET is used for the GitHub update check and APK download, and for AI calls you start with your own key to the provider you enter in AI settings.\n" +
                    "• Meaning search uses a bundled model on this phone. It needs no key and never uses the network.\n" +
                    "• The optional on-device model and the Review screen run on this phone with no key and no network.\n" +
                    "• Your AI key is encrypted with Android Keystore. It is never stored in plain text, exports, backups or logs.\n" +
                    "• With your own key, AI sends only what you see in the preview: brain dump text, note titles, or the context pack for a question. No AI call happens without your tap.\n" +
                    "• RECORD_AUDIO is used only while you tap Voice memo. Speech runs on-device, in English, with no cloud speech fallback.\n" +
                    "• Shared text, the widget and the tile only add text to your local Inbox. Shared pages are not fetched.\n" +
                    "• REQUEST_INSTALL_PACKAGES lets Second Brain hand a downloaded update to Android's installer. Android still asks you.\n" +
                    "• With no AI key and no on-device model, every note feature, meaning search, Review and What's new work offline and AI stays off.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Text(
            text = "Second Brain ${BuildConfig.VERSION_NAME}. A private, phone-first notebook.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }
}

@Composable
private fun SettingsButton(
    text: String,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag(tag)
    ) {
        Text(text)
    }
}

fun installedVersionText(): String =
    if (BuildConfig.BUILD_NUMBER > 0) {
        "Second Brain ${BuildConfig.VERSION_NAME} (build ${BuildConfig.BUILD_NUMBER})"
    } else {
        "Second Brain ${BuildConfig.VERSION_NAME}"
    }

package com.dirtymangotini.secondbrain

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dirtymangotini.secondbrain.data.ExportKind
import com.dirtymangotini.secondbrain.ui.BacklinkItem
import com.dirtymangotini.secondbrain.ui.InboxScreen
import com.dirtymangotini.secondbrain.ui.NoteEditorScreen
import com.dirtymangotini.secondbrain.ui.NotesScreen
import com.dirtymangotini.secondbrain.ui.SearchScreen
import com.dirtymangotini.secondbrain.ui.SettingsScreen
import com.dirtymangotini.secondbrain.ui.TasksScreen
import com.dirtymangotini.secondbrain.ui.UpdateBanner
import com.dirtymangotini.secondbrain.ui.theme.Cream
import com.dirtymangotini.secondbrain.ui.theme.Ink
import com.dirtymangotini.secondbrain.ui.theme.Muted
import com.dirtymangotini.secondbrain.ui.theme.Paper
import com.dirtymangotini.secondbrain.ui.theme.Sage
import com.dirtymangotini.secondbrain.ui.theme.SageSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class BottomTab(val id: String, val label: String, val icon: ImageVector)

@Composable
fun SecondBrainApp(vm: MainViewModel) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val results by vm.searchResults.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    val entryRequest by vm.entryRequest.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf("inbox") }
    var editorTarget by remember { mutableStateOf<Long?>(null) }
    var quickCaptureTick by rememberSaveable { mutableStateOf(0) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var includeArchived by rememberSaveable { mutableStateOf(false) }
    var restoreCandidate by remember { mutableStateOf<RestoreCandidate?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }
    LaunchedEffect(Unit) {
        vm.openNoteRequests.collect { editorTarget = it }
    }
    val request = entryRequest
    LaunchedEffect(request?.id) {
        val req = request ?: return@LaunchedEffect
        if (req.openInbox) {
            tab = "inbox"
            editorTarget = null
        }
        if (req.quickCapture) quickCaptureTick += 1
        vm.consumeEntryRequest()
    }
    LaunchedEffect(tab) {
        if (tab == "search") {
            vm.setSearchQuery(searchText)
            vm.setIncludeArchived(includeArchived)
        }
    }

    val writeExport: (Uri, ExportKind) -> Unit = { uri, kind ->
        scope.launch {
            runCatching {
                val bytes = vm.exportBytes(kind)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("The selected file could not be opened.")
                }
            }.onSuccess {
                snackbar.showSnackbar("Export saved.")
            }.onFailure {
                snackbar.showSnackbar("Could not save the export.")
            }
        }
    }

    val createMarkdown = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let { writeExport(it, ExportKind.MARKDOWN_ZIP) } }
    val createText = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let { writeExport(it, ExportKind.TEXT_ZIP) } }
    val createJson = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { writeExport(it, ExportKind.JSON) } }
    val openJson = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("The selected file could not be read.")
                    }
                }.getOrNull()
                if (bytes == null) {
                    snackbar.showSnackbar("Could not read that file.")
                } else {
                    val candidate = vm.parseBackup(bytes)
                    if (candidate != null) restoreCandidate = candidate
                }
            }
        }
    }

    val editingId = editorTarget
    if (editingId != null) {
        val existing = if (editingId == 0L) null else notes.firstOrNull { it.note.id == editingId }
        val editingNoteId = editingId.takeIf { it != 0L }
        val noteLinks = if (editingNoteId == null) emptyList() else links.filter { it.sourceNoteId == editingNoteId }
        val backlinks = if (editingNoteId == null) {
            emptyList()
        } else {
            links.filter { it.targetNoteId == editingNoteId }
                .mapNotNull { link ->
                    notes.firstOrNull { it.note.id == link.sourceNoteId }?.let { source ->
                        BacklinkItem(source.note.id, source.note.title)
                    }
                }
                .distinctBy { it.id }
        }
        NoteEditorScreen(
            existing = existing,
            allNotes = notes,
            savedLinks = noteLinks,
            backlinks = backlinks,
            onBack = { editorTarget = null },
            onSave = { draft ->
                vm.saveNote(
                    noteId = editingNoteId,
                    title = draft.title,
                    body = draft.body,
                    tags = draft.tags,
                    inInbox = draft.inInbox,
                    pinned = draft.pinned,
                    archived = draft.archived
                ) { editorTarget = null }
            },
            onOpenLinked = { draft, targetId ->
                vm.saveNoteAndOpen(editingNoteId, draft, targetId)
            },
            onCreateLinked = { draft, label ->
                vm.createLinkedNote(editingNoteId, draft, label)
            }
        )
    } else {
        val tabs = listOf(
            BottomTab("inbox", "Inbox", Icons.Rounded.Inbox),
            BottomTab("notes", "Notes", Icons.Rounded.Description),
            BottomTab("tasks", "Tasks", Icons.Rounded.TaskAlt),
            BottomTab("search", "Search", Icons.Rounded.Search),
            BottomTab("settings", "Settings", Icons.Rounded.Settings)
        )
        Scaffold(
            containerColor = Cream,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar(containerColor = Paper, tonalElevation = 0.dp) {
                    tabs.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item.id,
                            onClick = { tab = item.id },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Sage,
                                selectedTextColor = Ink,
                                indicatorColor = SageSoft,
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            ),
                            modifier = Modifier.testTag("tab_${item.id}")
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                update.info?.let { info ->
                    UpdateBanner(
                        info = info,
                        onUpdate = { tab = "settings" },
                        onDismiss = { vm.dismissUpdate() }
                    )
                }
                when (tab) {
                    "inbox" -> InboxScreen(
                        notes = notes,
                        onQuickCapture = vm::quickCapture,
                        onOpen = { editorTarget = it },
                        onFile = vm::fileNote,
                        onDaily = vm::openDailyNote,
                        onNewNote = { editorTarget = 0L },
                        modifier = Modifier.weight(1f),
                        focusQuickCapture = quickCaptureTick
                    )
                    "notes" -> NotesScreen(
                        notes = notes,
                        onOpen = { editorTarget = it },
                        onRestore = { vm.setArchived(it, false) },
                        modifier = Modifier.weight(1f)
                    )
                    "tasks" -> TasksScreen(
                        tasks = tasks,
                        onToggle = vm::toggleTask,
                        onOpen = { editorTarget = it },
                        modifier = Modifier.weight(1f)
                    )
                    "search" -> SearchScreen(
                        query = searchText,
                        includeArchived = includeArchived,
                        results = results,
                        onQueryChange = {
                            searchText = it
                            vm.setSearchQuery(it)
                        },
                        onIncludeArchivedChange = {
                            includeArchived = it
                            vm.setIncludeArchived(it)
                        },
                        onOpen = { editorTarget = it },
                        modifier = Modifier.weight(1f)
                    )
                    else -> SettingsScreen(
                        update = update,
                        canInstall = { vm.canInstallUpdates() },
                        onCheckUpdates = vm::checkForUpdates,
                        onDownloadUpdate = vm::downloadUpdate,
                        onInstallUpdate = vm::installDownloadedUpdate,
                        onOpenInstallSettings = {
                            vm.openInstallPermissionSettings()
                            vm.message("Allow installs from Second Brain, then tap Install update again.")
                        },
                        onExport = { kind ->
                            when (kind) {
                                ExportKind.MARKDOWN_ZIP -> createMarkdown.launch("second-brain-notes.zip")
                                ExportKind.TEXT_ZIP -> createText.launch("second-brain-text.zip")
                                ExportKind.JSON -> createJson.launch("second-brain-backup.json")
                            }
                        },
                        onRestore = {
                            openJson.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    restoreCandidate?.let { candidate ->
        val preview = candidate.preview
        AlertDialog(
            onDismissRequest = { restoreCandidate = null },
            title = { Text("Restore this backup?") },
            text = {
                Column {
                    Text(
                        text = "${preview.noteCount} notes, ${preview.tagCount} tags and ${preview.openTaskCount} open tasks. " +
                            "${preview.inboxCount} notes are in the Inbox and ${preview.archivedCount} are archived.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink
                    )
                    Text(
                        text = "This replaces all notes on this phone. A safety copy of the current notes is saved inside the app first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.restore(candidate.file)
                        restoreCandidate = null
                        editorTarget = null
                        tab = "inbox"
                    },
                    modifier = Modifier.testTag("confirm_restore")
                ) { Text("Replace notes") }
            },
            dismissButton = {
                TextButton(onClick = { restoreCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

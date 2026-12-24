package com.dirtymangotini.secondbrain

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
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
import com.dirtymangotini.secondbrain.domain.ChangelogParser
import com.dirtymangotini.secondbrain.domain.ReviewPlanner
import com.dirtymangotini.secondbrain.domain.ai.AiEngine
import com.dirtymangotini.secondbrain.domain.ai.NoteProposal
import com.dirtymangotini.secondbrain.domain.search.SearchMode
import com.dirtymangotini.secondbrain.ui.AiChatScreen
import com.dirtymangotini.secondbrain.ui.AiHubScreen
import com.dirtymangotini.secondbrain.ui.AiSettingsScreen
import com.dirtymangotini.secondbrain.ui.BacklinkItem
import com.dirtymangotini.secondbrain.ui.BrainDumpConfirmScreen
import com.dirtymangotini.secondbrain.ui.BrainDumpScreen
import com.dirtymangotini.secondbrain.ui.ChangelogScreen
import com.dirtymangotini.secondbrain.ui.InboxScreen
import com.dirtymangotini.secondbrain.ui.NoteEditorScreen
import com.dirtymangotini.secondbrain.ui.NotesScreen
import com.dirtymangotini.secondbrain.ui.ReviewScreen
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
import java.time.LocalDate

private data class BottomTab(val id: String, val label: String, val icon: ImageVector)

@Composable
fun SecondBrainApp(vm: MainViewModel) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val results by vm.searchResults.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    val entryRequest by vm.entryRequest.collectAsStateWithLifecycle()
    val aiSettings by vm.aiSettings.collectAsStateWithLifecycle()
    val aiTest by vm.aiTest.collectAsStateWithLifecycle()
    val brainDump by vm.brainDump.collectAsStateWithLifecycle()
    val chat by vm.chat.collectAsStateWithLifecycle()
    val embeddingIndex by vm.embeddingIndex.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf("inbox") }
    var aiScreen by rememberSaveable { mutableStateOf("hub") }
    var searchMode by rememberSaveable { mutableStateOf(SearchMode.KEYWORD.id) }
    var showReview by rememberSaveable { mutableStateOf(false) }
    var showChangelog by rememberSaveable { mutableStateOf(false) }
    var brainDumpText by rememberSaveable { mutableStateOf("") }
    var dumpProposals by remember { mutableStateOf<List<NoteProposal>?>(null) }
    var editorTarget by remember { mutableStateOf<Long?>(null) }
    var quickCaptureTick by rememberSaveable { mutableStateOf(0) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var includeArchived by rememberSaveable { mutableStateOf(false) }
    var restoreCandidate by remember { mutableStateOf<RestoreCandidate?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val reviewPlan = remember(notes, tasks) { ReviewPlanner.plan(notes, tasks, LocalDate.now()) }
    val changelog = remember(context) {
        runCatching {
            context.assets.open("changelog.md").bufferedReader(Charsets.UTF_8).use { reader ->
                ChangelogParser.parse(reader.readText())
            }
        }.getOrDefault(emptyList())
    }

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }
    LaunchedEffect(Unit) {
        vm.openNoteRequests.collect { editorTarget = it }
    }
    LaunchedEffect(Unit) {
        vm.brainDumpEvents.collect { event ->
            when (event) {
                is BrainDumpEvent.Proposals -> dumpProposals = event.proposals
                is BrainDumpEvent.SavedOne -> {
                    dumpProposals = null
                    brainDumpText = ""
                    aiScreen = "hub"
                    tab = "inbox"
                    snackbar.showSnackbar("Saved as one note in the Inbox.")
                }
                is BrainDumpEvent.Saved -> {
                    dumpProposals = null
                    brainDumpText = ""
                    aiScreen = "hub"
                    tab = "inbox"
                    val message = when (event.count) {
                        0 -> "No notes were saved. Empty proposals were skipped."
                        1 -> "Saved 1 note to the Inbox."
                        else -> "Saved ${event.count} notes to the Inbox."
                    }
                    snackbar.showSnackbar(message)
                }
            }
        }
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
    val proposals = dumpProposals
    if (showChangelog) {
        ChangelogScreen(
            entries = changelog,
            currentVersion = BuildConfig.VERSION_NAME,
            onBack = { showChangelog = false }
        )
    } else if (showReview) {
        ReviewScreen(
            notes = notes,
            tasks = tasks,
            onBack = { showReview = false },
            onToggleTask = vm::toggleTask,
            onOpenNote = { id ->
                showReview = false
                editorTarget = id
            },
            onFileNote = vm::fileNote,
            onArchiveNote = { id -> vm.setArchived(id, true) }
        )
    } else if (editingId != null) {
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
    } else if (proposals != null) {
        BrainDumpConfirmScreen(
            proposals = proposals,
            saving = brainDump.busy,
            error = brainDump.error,
            onBack = {
                if (!brainDump.busy) {
                    dumpProposals = null
                    vm.clearBrainDumpError()
                }
            },
            onSave = { kept -> vm.saveBrainDumpProposals(kept) }
        )
    } else {
        val tabs = listOf(
            BottomTab("inbox", "Inbox", Icons.Rounded.Inbox),
            BottomTab("notes", "Notes", Icons.Rounded.Description),
            BottomTab("tasks", "Tasks", Icons.Rounded.TaskAlt),
            BottomTab("search", "Search", Icons.Rounded.Search),
            BottomTab("ai", "AI", Icons.Rounded.AutoAwesome),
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
                        reviewCount = reviewPlan.totalItems,
                        onOpenReview = { showReview = true },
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
                        mode = SearchMode.fromId(searchMode),
                        indexState = embeddingIndex,
                        onModeChange = {
                            searchMode = it.id
                            vm.setSearchMode(it)
                        },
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
                    "ai" -> when (aiScreen) {
                        "settings" -> AiSettingsScreen(
                            settings = aiSettings,
                            test = aiTest,
                            onBack = { aiScreen = "hub" },
                            onSave = { engine, provider, baseUrl, model, key ->
                                vm.saveAiSettings(engine, provider, baseUrl, model, key)
                            },
                            onRemoveKey = vm::removeAiKey,
                            onTest = { engine, provider, baseUrl, model, key ->
                                vm.testAiConnection(engine, provider, baseUrl, model, key)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        "dump" -> BrainDumpScreen(
                            text = brainDumpText,
                            onTextChange = {
                                brainDumpText = it
                                vm.clearBrainDumpError()
                            },
                            settings = aiSettings,
                            state = brainDump,
                            onBack = { aiScreen = "hub" },
                            onOpenSettings = { aiScreen = "settings" },
                            onSplitWithAi = { vm.aiSplitBrainDump(brainDumpText) },
                            onSplitLocally = { vm.splitBrainDumpOnPhone(brainDumpText) },
                            onSaveAsOneNote = { vm.saveBrainDumpAsOneNote(brainDumpText) },
                            modifier = Modifier.weight(1f)
                        )
                        "chat" -> AiChatScreen(
                            settings = aiSettings,
                            chat = chat,
                            onBack = { aiScreen = "hub" },
                            onOpenSettings = { aiScreen = "settings" },
                            onAsk = vm::askNotes,
                            onClearError = vm::clearChatError,
                            onOpenNote = { editorTarget = it },
                            onPreview = { question -> vm.contextPreview(question) },
                            modifier = Modifier.weight(1f)
                        )
                        else -> AiHubScreen(
                            settings = aiSettings,
                            onOpenSettings = { aiScreen = "settings" },
                            onOpenBrainDump = {
                                vm.clearBrainDumpError()
                                aiScreen = "dump"
                            },
                            onOpenAskNotes = {
                                vm.clearChatError()
                                aiScreen = "chat"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    else -> SettingsScreen(
                        update = update,
                        aiSummary = when {
                            aiSettings.engine == AiEngine.ON_DEVICE && aiSettings.onDeviceAvailable ->
                                "AI is on with the on-device model. No key is used. Nothing leaves this phone."
                            aiSettings.engine == AiEngine.ON_DEVICE ->
                                (aiSettings.onDeviceReason ?: "The on-device model is not available on this phone.") +
                                    " On-device AI is off. Use your own key or the no-key local options."
                            !aiSettings.hasKey -> "No AI key is set. AI is off. Notes stay local."
                            !aiSettings.ready -> "A key is saved, but the base URL or model is missing."
                            else -> "AI is on with ${aiSettings.provider.label} (${aiSettings.model}). Calls go only to ${aiSettings.baseUrl} using your saved key."
                        },
                        onOpenAiSettings = {
                            aiScreen = "settings"
                            tab = "ai"
                        },
                        onOpenChangelog = { showChangelog = true },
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

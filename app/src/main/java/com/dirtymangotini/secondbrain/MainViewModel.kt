package com.dirtymangotini.secondbrain

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dirtymangotini.secondbrain.capture.CaptureEntry
import com.dirtymangotini.secondbrain.data.AppDatabase
import com.dirtymangotini.secondbrain.data.AppRepository
import com.dirtymangotini.secondbrain.data.ExportKind
import com.dirtymangotini.secondbrain.data.NoteLinkRow
import com.dirtymangotini.secondbrain.data.SearchHit
import com.dirtymangotini.secondbrain.data.TaskRow
import com.dirtymangotini.secondbrain.data.UpdatePrefs
import com.dirtymangotini.secondbrain.domain.BackupCodec
import com.dirtymangotini.secondbrain.domain.BackupFile
import com.dirtymangotini.secondbrain.domain.RestorePreview
import com.dirtymangotini.secondbrain.ui.NoteDraft
import com.dirtymangotini.secondbrain.updates.UpdateCheck
import com.dirtymangotini.secondbrain.updates.UpdateInfo
import com.dirtymangotini.secondbrain.updates.UpdateManager
import com.dirtymangotini.secondbrain.updates.UpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

data class UpdateUiState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val info: UpdateInfo? = null,
    val downloadedPath: String? = null,
    val message: String? = null
)

data class RestoreCandidate(
    val file: BackupFile,
    val preview: RestorePreview
)

/** A one-shot request from a share intent, the widget or the tile. */
data class EntryRequest(
    val openInbox: Boolean = false,
    val quickCapture: Boolean = false,
    val id: Long = System.nanoTime()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val repository = AppRepository(app, AppDatabase.get(app))
    private val updatePrefs = UpdatePrefs(app)
    private val updates = UpdateManager(app)

    val notes = repository.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tasks: StateFlow<List<TaskRow>> = repository.observeOpenTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val links: StateFlow<List<NoteLinkRow>> = repository.observeLinks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val searchQuery = MutableStateFlow("")
    private val includeArchived = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val searchResults: StateFlow<List<SearchHit>> =
        combine(searchQuery.debounce(120), includeArchived, notes) { query, archived, _ ->
            query to archived
        }.mapLatest { (query, archived) ->
            if (query.isBlank()) emptyList() else repository.search(query, archived)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _update = MutableStateFlow(UpdateUiState())
    val update: StateFlow<UpdateUiState> = _update.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _openNoteRequests = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    val openNoteRequests = _openNoteRequests.asSharedFlow()

    private val _entryRequest = MutableStateFlow<EntryRequest?>(null)
    val entryRequest: StateFlow<EntryRequest?> = _entryRequest.asStateFlow()

    init {
        // One quiet check at app start, at most once a day, never blocking the UI.
        viewModelScope.launch { autoCheckForUpdate() }
    }

    fun message(text: String) {
        viewModelScope.launch { _messages.emit(text) }
    }

    // ---------------------------------------------------------------- Notes and capture

    /** Handles a share (ACTION_SEND text/plain) or a quick capture request from the widget or tile. */
    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (CaptureEntry.isQuickCapture(intent)) {
            _entryRequest.value = EntryRequest(openInbox = true, quickCapture = true)
            return
        }
        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/plain") == true) {
            val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            _entryRequest.value = EntryRequest(openInbox = true)
            if (text.isNotEmpty()) {
                viewModelScope.launch {
                    runCatching { repository.quickCapture(text) }
                        .onSuccess { _messages.emit("Shared text saved to Inbox.") }
                        .onFailure { _messages.emit("Could not save the shared text.") }
                }
            }
        }
    }

    fun consumeEntryRequest() {
        _entryRequest.value = null
    }

    fun quickCapture(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            runCatching { repository.quickCapture(text) }
                .onFailure { _messages.emit("Could not save the note.") }
        }
    }

    fun openDailyNote() {
        viewModelScope.launch {
            runCatching { repository.openDailyNote(LocalDate.now()) }
                .onSuccess { _openNoteRequests.emit(it) }
                .onFailure { _messages.emit("Could not open today's daily note.") }
        }
    }

    private suspend fun saveDraft(noteId: Long?, draft: NoteDraft): Long =
        repository.saveNote(
            noteId = noteId,
            title = draft.title,
            body = draft.body,
            tags = draft.tags,
            inInbox = draft.inInbox,
            pinned = draft.pinned,
            archived = draft.archived
        )

    fun saveNote(
        noteId: Long?,
        title: String,
        body: String,
        tags: List<String>,
        inInbox: Boolean,
        pinned: Boolean,
        archived: Boolean,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            runCatching {
                repository.saveNote(noteId, title, body, tags, inInbox, pinned, archived)
            }.onSuccess {
                onSaved()
                _messages.emit("Note saved.")
            }.onFailure {
                _messages.emit("Could not save the note. Your text is still in the editor.")
            }
        }
    }

    /** Saves the open draft first, then opens the linked note by its stored ID. */
    fun saveNoteAndOpen(noteId: Long?, draft: NoteDraft, targetId: Long) {
        viewModelScope.launch {
            runCatching {
                saveDraft(noteId, draft)
                targetId
            }.onSuccess { _openNoteRequests.emit(it) }
                .onFailure { _messages.emit("Could not save the note. Your text is still in the editor.") }
        }
    }

    /** Saves the open draft first, then creates (or opens) the note for an unresolved link. */
    fun createLinkedNote(noteId: Long?, draft: NoteDraft, label: String) {
        viewModelScope.launch {
            runCatching {
                saveDraft(noteId, draft)
                repository.createLinkedNote(label)
            }.onSuccess {
                _openNoteRequests.emit(it)
                _messages.emit("Linked note is ready in the Inbox.")
            }.onFailure {
                _messages.emit("Could not create the linked note. Your text is still in the editor.")
            }
        }
    }

    fun fileNote(noteId: Long) {
        viewModelScope.launch {
            runCatching { repository.fileNote(noteId) }
                .onSuccess { _messages.emit("Filed out of the Inbox.") }
                .onFailure { _messages.emit("Could not file the note.") }
        }
    }

    fun setArchived(noteId: Long, archived: Boolean) {
        viewModelScope.launch {
            runCatching { repository.setArchived(noteId, archived) }
                .onSuccess { _messages.emit(if (archived) "Note archived." else "Note restored.") }
                .onFailure { _messages.emit("Could not update the archive.") }
        }
    }

    fun toggleTask(taskId: String) {
        viewModelScope.launch {
            runCatching { repository.toggleTask(taskId) }
                .onFailure { _messages.emit("Could not update the task.") }
        }
    }

    // ---------------------------------------------------------------- Search

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setIncludeArchived(include: Boolean) {
        includeArchived.value = include
    }

    // ---------------------------------------------------------------- Export and restore

    suspend fun exportBytes(kind: ExportKind): ByteArray = repository.exportBytes(kind)

    /** Reads a backup file and builds a preview. Shows a message and returns null when it is bad. */
    suspend fun parseBackup(bytes: ByteArray): RestoreCandidate? {
        return runCatching {
            withContext(Dispatchers.Default) {
                val file = BackupCodec.decode(String(bytes, Charsets.UTF_8))
                RestoreCandidate(file, BackupCodec.preview(file))
            }
        }.getOrElse { error ->
            _messages.emit(error.message ?: "This is not a valid Second Brain backup.")
            null
        }
    }

    fun restore(file: BackupFile) {
        viewModelScope.launch {
            runCatching { repository.restore(file) }
                .onSuccess { count ->
                    _messages.emit(
                        "Restored $count notes. A safety copy of the previous notes was saved inside the app."
                    )
                }
                .onFailure { _messages.emit("Could not restore the backup. Your current notes were not changed.") }
        }
    }

    // ---------------------------------------------------------------- In-app update

    private suspend fun autoCheckForUpdate() {
        val today = LocalDate.now().toEpochDay()
        if (updatePrefs.lastCheckDay.first() == today) return
        updatePrefs.setLastCheckDay(today)
        when (val result = updates.fetchLatest()) {
            is UpdateResult.Ok -> {
                val info = result.value
                val newer = UpdateCheck.isNewer(info, BuildConfig.VERSION_NAME, BuildConfig.BUILD_NUMBER)
                if (newer && info.key != updatePrefs.dismissedUpdate.first()) {
                    _update.update { it.copy(info = info, message = null) }
                }
            }
            is UpdateResult.Error -> Unit // Quiet on the automatic check; manual checks show errors.
        }
    }

    /** Manual "Check for updates". Shows "You are up to date" or the new version and notes. */
    fun checkForUpdates() {
        if (_update.value.checking || _update.value.downloading) return
        viewModelScope.launch {
            _update.update {
                it.copy(checking = true, downloading = false, downloadedPath = null, message = null, info = null)
            }
            updatePrefs.setLastCheckDay(LocalDate.now().toEpochDay())
            when (val result = updates.fetchLatest()) {
                is UpdateResult.Ok -> {
                    val info = result.value
                    if (UpdateCheck.isNewer(info, BuildConfig.VERSION_NAME, BuildConfig.BUILD_NUMBER)) {
                        updatePrefs.clearDismissedUpdate()
                        _update.update {
                            it.copy(
                                checking = false,
                                info = info,
                                message = "Version ${info.versionName} (build ${info.buildNumber}) is ready to download."
                            )
                        }
                    } else {
                        _update.update {
                            it.copy(checking = false, info = null, message = "You are up to date.")
                        }
                    }
                }
                is UpdateResult.Error -> _update.update {
                    it.copy(checking = false, message = result.message)
                }
            }
        }
    }

    /** Hides this offered update until a newer release appears. */
    fun dismissUpdate() {
        val info = _update.value.info ?: return
        viewModelScope.launch {
            updatePrefs.setDismissedUpdate(info.key)
            _update.update { it.copy(info = null, message = null, downloadedPath = null) }
        }
    }

    /** Downloads the APK to the cache and checks it opens. Installing needs a second tap. */
    fun downloadUpdate() {
        val info = _update.value.info ?: return
        if (_update.value.downloading) return
        viewModelScope.launch {
            _update.update { it.copy(downloading = true, message = "Downloading the update…") }
            when (val result = updates.downloadApk(info.apkUrl)) {
                is UpdateResult.Ok -> _update.update {
                    it.copy(
                        downloading = false,
                        downloadedPath = result.value.absolutePath,
                        message = "Update downloaded. Tap Install update to open the Android installer."
                    )
                }
                is UpdateResult.Error -> _update.update {
                    it.copy(downloading = false, message = result.message)
                }
            }
        }
    }

    /** True when Android allows Second Brain to open its own update installer. */
    fun canInstallUpdates(): Boolean = updates.canInstall()

    /** Opens the Android installer for the downloaded APK. Only called from an Update tap. */
    fun installDownloadedUpdate() {
        val path = _update.value.downloadedPath ?: return
        when (val result = updates.install(File(path))) {
            is UpdateResult.Ok -> _update.update {
                it.copy(message = "Follow the Android installer to finish the update.")
            }
            is UpdateResult.Error -> _update.update {
                it.copy(message = result.message)
            }
        }
    }

    /** Opens the Android settings page where installs from Second Brain are allowed. */
    fun openInstallPermissionSettings() {
        try {
            app.startActivity(updates.installSettingsIntent())
        } catch (t: Throwable) {
            message("Could not open the install permission settings. Open Settings → Apps → Second Brain.")
        }
    }

    fun installSettingsIntent(): Intent = updates.installSettingsIntent()
}

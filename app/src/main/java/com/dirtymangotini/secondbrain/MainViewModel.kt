package com.dirtymangotini.secondbrain

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dirtymangotini.secondbrain.ai.AiSettingsStore
import com.dirtymangotini.secondbrain.ai.AndroidOnDeviceCapability
import com.dirtymangotini.secondbrain.ai.HttpAiClient
import com.dirtymangotini.secondbrain.ai.OnDeviceCapability
import com.dirtymangotini.secondbrain.capture.CaptureEntry
import com.dirtymangotini.secondbrain.data.AppDatabase
import com.dirtymangotini.secondbrain.data.AppRepository
import com.dirtymangotini.secondbrain.data.EmbeddingIndexState
import com.dirtymangotini.secondbrain.data.EmbeddingIndexer
import com.dirtymangotini.secondbrain.data.ExportKind
import com.dirtymangotini.secondbrain.data.NoteLinkRow
import com.dirtymangotini.secondbrain.data.SearchHit
import com.dirtymangotini.secondbrain.data.TaskRow
import com.dirtymangotini.secondbrain.data.UpdatePrefs
import com.dirtymangotini.secondbrain.domain.BackupCodec
import com.dirtymangotini.secondbrain.domain.BackupFile
import com.dirtymangotini.secondbrain.domain.RestorePreview
import com.dirtymangotini.secondbrain.domain.ai.AiClient
import com.dirtymangotini.secondbrain.domain.ai.AiConfig
import com.dirtymangotini.secondbrain.domain.ai.AiEngine
import com.dirtymangotini.secondbrain.domain.ai.AiPrompt
import com.dirtymangotini.secondbrain.domain.ai.AiProtocols
import com.dirtymangotini.secondbrain.domain.ai.AiProvider
import com.dirtymangotini.secondbrain.domain.ai.AiResult
import com.dirtymangotini.secondbrain.domain.ai.BrainDumpLocal
import com.dirtymangotini.secondbrain.domain.ai.BrainDumpParseException
import com.dirtymangotini.secondbrain.domain.ai.BrainDumpParser
import com.dirtymangotini.secondbrain.domain.ai.BrainDumpPrompt
import com.dirtymangotini.secondbrain.domain.ai.BuiltInOnDeviceModel
import com.dirtymangotini.secondbrain.domain.ai.ContextPack
import com.dirtymangotini.secondbrain.domain.ai.NoteProposal
import com.dirtymangotini.secondbrain.domain.ai.NoteSource
import com.dirtymangotini.secondbrain.domain.ai.OnDeviceModel
import com.dirtymangotini.secondbrain.domain.ai.RetrievalEngine
import com.dirtymangotini.secondbrain.domain.ai.RetrievalResult
import com.dirtymangotini.secondbrain.domain.search.SearchMode
import com.dirtymangotini.secondbrain.ui.NoteDraft
import com.dirtymangotini.secondbrain.updates.UpdateCheck
import com.dirtymangotini.secondbrain.updates.UpdateInfo
import com.dirtymangotini.secondbrain.updates.UpdateManager
import com.dirtymangotini.secondbrain.updates.UpdateResult
import kotlinx.coroutines.CancellationException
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

data class AiSettingsUi(
    val provider: AiProvider = AiProvider.OPENAI_COMPATIBLE,
    val baseUrl: String = "",
    val model: String = "",
    val hasKey: Boolean = false,
    val message: String? = null,
    val messageIsError: Boolean = false,
    val engine: AiEngine = AiEngine.BYOK,
    val onDeviceAvailable: Boolean = false,
    val onDeviceReason: String? = null
) {
    val ready: Boolean get() = when (engine) {
        AiEngine.BYOK -> hasKey && baseUrl.isNotBlank() && model.isNotBlank()
        AiEngine.ON_DEVICE -> onDeviceAvailable
    }
}

data class AiTestUi(
    val testing: Boolean = false,
    val message: String? = null,
    val success: Boolean = false
)

data class BrainDumpUiState(
    val busy: Boolean = false,
    val error: String? = null
)

sealed interface BrainDumpEvent {
    data class Proposals(val proposals: List<NoteProposal>) : BrainDumpEvent
    data class SavedOne(val noteId: Long) : BrainDumpEvent
    data class Saved(val count: Int) : BrainDumpEvent
}

data class AiChatMessage(
    val id: Long,
    val question: String,
    val answer: String,
    val sources: List<NoteSource>,
    val notCovered: Boolean,
    val pack: ContextPack
)

data class AiChatUiState(
    val busy: Boolean = false,
    val error: String? = null,
    val messages: List<AiChatMessage> = emptyList()
)

/** A one-shot request from a share intent, the widget or the tile. */
data class EntryRequest(
    val openInbox: Boolean = false,
    val quickCapture: Boolean = false,
    val id: Long = System.nanoTime()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val database = AppDatabase.get(app)
    private val repository = AppRepository(app, database)
    private val embeddingIndexer = EmbeddingIndexer(database.appDao(), repository.embeddingModel)
    val embeddingIndex: StateFlow<EmbeddingIndexState> = embeddingIndexer.state
    private val updatePrefs = UpdatePrefs(app)
    private val updates = UpdateManager(app)
    private val aiStore = AiSettingsStore(app)
    private val aiClient: AiClient = HttpAiClient()
    private val retrieval = RetrievalEngine(aiClient)
    private val onDeviceModel: OnDeviceModel = BuiltInOnDeviceModel()
    private val onDeviceCheck = AndroidOnDeviceCapability(app)
    private var onDeviceCapability = OnDeviceCapability(false)
    private var aiApiKey: String? = null

    private val _aiSettings = MutableStateFlow(AiSettingsUi())
    val aiSettings: StateFlow<AiSettingsUi> = _aiSettings.asStateFlow()

    private val _aiTest = MutableStateFlow(AiTestUi())
    val aiTest: StateFlow<AiTestUi> = _aiTest.asStateFlow()

    private val _brainDump = MutableStateFlow(BrainDumpUiState())
    val brainDump: StateFlow<BrainDumpUiState> = _brainDump.asStateFlow()

    private val _brainDumpEvents = MutableSharedFlow<BrainDumpEvent>(extraBufferCapacity = 4)
    val brainDumpEvents = _brainDumpEvents.asSharedFlow()

    private val _chat = MutableStateFlow(AiChatUiState())
    val chat: StateFlow<AiChatUiState> = _chat.asStateFlow()
    private var nextChatMessageId = 0L

    val notes = repository.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tasks: StateFlow<List<TaskRow>> = repository.observeOpenTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val links: StateFlow<List<NoteLinkRow>> = repository.observeLinks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val searchQuery = MutableStateFlow("")
    private val includeArchived = MutableStateFlow(false)
    private val searchMode = MutableStateFlow(SearchMode.KEYWORD)

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val searchResults: StateFlow<List<SearchHit>> =
        combine(
            searchQuery.debounce(120),
            includeArchived,
            searchMode,
            notes,
            embeddingIndex
        ) { query, archived, mode, _, _ -> Triple(query, archived, mode) }
            .mapLatest { (query, archived, mode) ->
                when {
                    query.isBlank() -> emptyList()
                    mode == SearchMode.MEANING -> repository.searchByMeaning(query, archived)
                    else -> repository.search(query, archived)
                }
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
        onDeviceCapability = runCatching { onDeviceCheck.check() }.getOrElse {
            OnDeviceCapability(false, AndroidOnDeviceCapability.LOW_MEMORY_REASON)
        }
        // Build the meaning index little by little in the background on this phone.
        embeddingIndexer.start(viewModelScope)
        // One quiet check at app start, at most once a day, never blocking the UI.
        viewModelScope.launch { autoCheckForUpdate() }
        loadAiSettings()
    }

    private fun loadAiSettings() {
        runCatching { aiStore.load() }
            .onSuccess { stored ->
                aiApiKey = stored.apiKey
                _aiSettings.value = AiSettingsUi(
                    provider = stored.provider,
                    baseUrl = stored.baseUrl,
                    model = stored.model,
                    hasKey = !stored.apiKey.isNullOrBlank(),
                    engine = stored.engine,
                    onDeviceAvailable = onDeviceCapability.available,
                    onDeviceReason = onDeviceCapability.reason
                )
            }
            .onFailure {
                aiApiKey = null
                _aiSettings.value = AiSettingsUi(
                    onDeviceAvailable = onDeviceCapability.available,
                    onDeviceReason = onDeviceCapability.reason
                )
            }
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

    fun setSearchMode(mode: SearchMode) {
        searchMode.value = mode
    }

    // ---------------------------------------------------------------- AI (on-device model or own key)

    private fun onDeviceUnavailableMessage(): String =
        _aiSettings.value.onDeviceReason ?: AndroidOnDeviceCapability.LOW_MEMORY_REASON

    /**
     * Saves the chosen AI engine and provider settings. In own-key mode a new key is encrypted.
     * In on-device mode no key is needed and nothing leaves the phone.
     */
    fun saveAiSettings(
        engine: AiEngine,
        provider: AiProvider,
        baseUrl: String,
        model: String,
        keyInput: String
    ): Boolean {
        val cleanBase = baseUrl.trim()
        val cleanModel = model.trim()
        if (engine == AiEngine.BYOK && cleanBase.isNotEmpty()) {
            val problem = AiProtocols.validateBaseUrl(cleanBase)
            if (problem != null) {
                _aiSettings.update { it.copy(message = problem, messageIsError = true) }
                return false
            }
        }
        val newKey = keyInput.trim().takeIf { it.isNotEmpty() }
        val saved = runCatching { aiStore.save(provider, cleanBase, cleanModel, newKey, engine) }
        if (saved.isFailure) {
            _aiSettings.update {
                it.copy(
                    message = "Could not save the key safely on this phone. Nothing was changed.",
                    messageIsError = true
                )
            }
            return false
        }
        if (newKey != null) aiApiKey = newKey
        val hasKey = !aiApiKey.isNullOrBlank()
        val onDevice = engine == AiEngine.ON_DEVICE
        val complete = if (onDevice) {
            onDeviceCapability.available
        } else {
            hasKey && cleanBase.isNotEmpty() && cleanModel.isNotEmpty()
        }
        _aiTest.value = AiTestUi()
        _aiSettings.value = AiSettingsUi(
            provider = provider,
            baseUrl = cleanBase,
            model = cleanModel,
            hasKey = hasKey,
            engine = engine,
            onDeviceAvailable = onDeviceCapability.available,
            onDeviceReason = onDeviceCapability.reason,
            message = when {
                onDevice && !onDeviceCapability.available -> onDeviceUnavailableMessage()
                onDevice -> "Saved. The on-device model is on. AI works on this phone with no key and no network."
                complete -> "Saved. The key is encrypted with Android Keystore and kept on this phone."
                else -> "Saved. Add a base URL, model and key to turn on AI."
            },
            messageIsError = onDevice && !onDeviceCapability.available
        )
        return true
    }

    fun removeAiKey() {
        runCatching { aiStore.clearKey() }
            .onSuccess {
                aiApiKey = null
                _aiTest.value = AiTestUi()
                _aiSettings.update {
                    it.copy(hasKey = false, message = "Saved key removed. AI is off until you add a key again.", messageIsError = false)
                }
            }
            .onFailure {
                _aiSettings.update {
                    it.copy(message = "Could not remove the key. Try again.", messageIsError = true)
                }
            }
    }

    /** Tests the form values (or the saved key when the field is blank). Never saves by itself. */
    fun testAiConnection(engine: AiEngine, provider: AiProvider, baseUrl: String, model: String, keyInput: String) {
        if (_aiTest.value.testing) return
        if (engine == AiEngine.ON_DEVICE) {
            _aiTest.value = if (onDeviceCapability.available) {
                AiTestUi(
                    testing = false,
                    message = "On-device model works on this phone. No network or key is needed.",
                    success = true
                )
            } else {
                AiTestUi(testing = false, message = onDeviceUnavailableMessage(), success = false)
            }
            return
        }
        val cleanBase = baseUrl.trim()
        val cleanModel = model.trim()
        val key = keyInput.trim().ifBlank { aiApiKey.orEmpty() }
        val problem = AiProtocols.configProblem(provider, cleanBase, cleanModel, key)
        if (problem != null) {
            _aiTest.value = AiTestUi(testing = false, message = problem, success = false)
            return
        }
        val config = AiConfig(provider = provider, baseUrl = cleanBase, model = cleanModel, apiKey = key)
        _aiTest.value = AiTestUi(testing = true)
        viewModelScope.launch {
            try {
                when (val result = retrieval.testConnection(config)) {
                    is AiResult.Ok -> _aiTest.value = AiTestUi(
                        testing = false,
                        message = "Connection works. The key and model answered.",
                        success = true
                    )
                    is AiResult.Error -> _aiTest.value = AiTestUi(
                        testing = false,
                        message = result.message,
                        success = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _aiTest.value = AiTestUi(
                    testing = false,
                    message = "The connection test could not finish. Check your network and try again.",
                    success = false
                )
            }
        }
    }

    private fun savedAiConfig(): AiConfig? {
        val state = _aiSettings.value
        if (state.engine != AiEngine.BYOK) return null
        val key = aiApiKey ?: return null
        if (AiProtocols.configProblem(state.provider, state.baseUrl, state.model, key) != null) return null
        return AiConfig(provider = state.provider, baseUrl = state.baseUrl, model = state.model, apiKey = key)
    }

    private fun aiSettingsMissingMessage(): String = when {
        _aiSettings.value.engine == AiEngine.ON_DEVICE -> onDeviceUnavailableMessage()
        !_aiSettings.value.hasKey ->
            "No AI key is set. Open AI settings and add your own key, base URL and model."
        else -> "AI settings are incomplete. Add a base URL and model in AI settings."
    }

    fun clearBrainDumpError() {
        if (!_brainDump.value.busy && _brainDump.value.error != null) {
            _brainDump.update { it.copy(error = null) }
        }
    }

    /** Calls the provider with the brain dump text and current note titles. Saves nothing. */
    fun aiSplitBrainDump(text: String) {
        val body = text.trim()
        if (body.isEmpty()) {
            _brainDump.value = BrainDumpUiState(error = "Write or paste some text first.")
            return
        }
        if (_brainDump.value.busy) return
        if (_aiSettings.value.engine == AiEngine.ON_DEVICE) {
            if (!onDeviceCapability.available) {
                _brainDump.value = BrainDumpUiState(error = onDeviceUnavailableMessage())
                return
            }
            _brainDump.value = BrainDumpUiState(busy = true)
            viewModelScope.launch {
                try {
                    val titles = repository.allNoteTitles()
                    val proposals = withContext(Dispatchers.Default) {
                        onDeviceModel.splitBrainDump(body, titles, LocalDate.now())
                    }
                    if (proposals.isEmpty()) {
                        _brainDump.value = BrainDumpUiState(error = "Write or paste some text first.")
                    } else {
                        _brainDump.value = BrainDumpUiState()
                        _brainDumpEvents.emit(BrainDumpEvent.Proposals(proposals))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    _brainDump.value = BrainDumpUiState(error = "The on-device model could not split the text. Nothing was saved. Your text is still here.")
                }
            }
            return
        }
        val config = savedAiConfig()
        if (config == null) {
            _brainDump.value = BrainDumpUiState(error = aiSettingsMissingMessage())
            return
        }
        _brainDump.value = BrainDumpUiState(busy = true)
        viewModelScope.launch {
            try {
                val titles = repository.allNoteTitles()
                val prompt = BrainDumpPrompt.build(body, titles, LocalDate.now())
                when (val result = aiClient.complete(config, prompt)) {
                    is AiResult.Error -> _brainDump.value = BrainDumpUiState(error = result.message)
                    is AiResult.Ok -> {
                        val proposals = try {
                            BrainDumpParser.parse(result.value, titles)
                        } catch (e: BrainDumpParseException) {
                            _brainDump.value = BrainDumpUiState(error = e.message ?: "The AI reply could not be read. Nothing was saved.")
                            return@launch
                        } catch (t: Throwable) {
                            _brainDump.value = BrainDumpUiState(error = "The AI reply could not be read. Nothing was saved.")
                            return@launch
                        }
                        _brainDump.value = BrainDumpUiState()
                        _brainDumpEvents.emit(BrainDumpEvent.Proposals(proposals))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _brainDump.value = BrainDumpUiState(error = "The AI call could not finish. Nothing was saved. Try again.")
            }
        }
    }

    /** Splits on the phone with no network. The proposals still go to the confirm screen. */
    fun splitBrainDumpOnPhone(text: String) {
        val body = text.trim()
        if (body.isEmpty()) {
            _brainDump.value = BrainDumpUiState(error = "Write or paste some text first.")
            return
        }
        if (_brainDump.value.busy) return
        viewModelScope.launch {
            try {
                val titles = repository.allNoteTitles()
                val proposals = BrainDumpLocal.split(body, titles)
                if (proposals.isEmpty()) {
                    _brainDump.value = BrainDumpUiState(error = "Write or paste some text first.")
                } else {
                    _brainDump.value = BrainDumpUiState()
                    _brainDumpEvents.emit(BrainDumpEvent.Proposals(proposals))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _brainDump.value = BrainDumpUiState(error = "Could not split the text. Your text is still here.")
            }
        }
    }

    /** The plain path that needs no AI: one Inbox note with the whole text. */
    fun saveBrainDumpAsOneNote(text: String) {
        val body = text.trim()
        if (body.isEmpty()) {
            _brainDump.value = BrainDumpUiState(error = "Write or paste some text first.")
            return
        }
        if (_brainDump.value.busy) return
        _brainDump.value = BrainDumpUiState(busy = true)
        viewModelScope.launch {
            try {
                val id = repository.quickCapture(body)
                _brainDump.value = BrainDumpUiState()
                _brainDumpEvents.emit(BrainDumpEvent.SavedOne(id))
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _brainDump.value = BrainDumpUiState(error = "Could not save the note. Your text is still here.")
            }
        }
    }

    /** Saves only the proposals the user kept on the confirm screen. */
    fun saveBrainDumpProposals(proposals: List<NoteProposal>) {
        if (proposals.isEmpty()) return
        if (_brainDump.value.busy) return
        _brainDump.value = BrainDumpUiState(busy = true)
        viewModelScope.launch {
            try {
                val count = repository.saveProposals(proposals)
                _brainDump.value = BrainDumpUiState()
                _brainDumpEvents.emit(BrainDumpEvent.Saved(count))
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _brainDump.value = BrainDumpUiState(error = "Could not save the notes. Your proposals are still here.")
            }
        }
    }

    fun clearChatError() {
        if (!_chat.value.busy && _chat.value.error != null) {
            _chat.update { it.copy(error = null) }
        }
    }

    /** Builds the context pack locally for the preview dialog. Makes no network call. */
    suspend fun contextPreview(question: String): ContextPack? {
        val clean = question.trim()
        if (clean.isEmpty()) return null
        return runCatching { repository.buildContextPack(clean) }.getOrNull()
    }

    /**
     * Builds a context pack from local search, then asks the provider. An error never
     * becomes an answer. An uncited answer is rejected by the retrieval engine.
     */
    fun askNotes(question: String) {
        val clean = question.trim()
        if (clean.isEmpty()) {
            _chat.update { it.copy(error = "Type a question first.") }
            return
        }
        if (_chat.value.busy) return
        if (_aiSettings.value.engine == AiEngine.ON_DEVICE) {
            if (!onDeviceCapability.available) {
                _chat.update { it.copy(error = onDeviceUnavailableMessage()) }
                return
            }
            _chat.update { it.copy(busy = true, error = null) }
            viewModelScope.launch {
                try {
                    val pack = repository.buildContextPack(clean)
                    val result = withContext(Dispatchers.Default) { onDeviceModel.answer(clean, pack) }
                    when (result) {
                        is RetrievalResult.Error -> _chat.update {
                            it.copy(busy = false, error = result.message)
                        }
                        is RetrievalResult.Answered -> {
                            val answer = result.answer
                            val message = AiChatMessage(
                                id = ++nextChatMessageId,
                                question = clean,
                                answer = answer.answer,
                                sources = answer.sources,
                                notCovered = answer.notCovered,
                                pack = pack
                            )
                            _chat.update { state ->
                                state.copy(busy = false, error = null, messages = state.messages + message)
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    _chat.update {
                        it.copy(busy = false, error = "The on-device answer could not finish. Nothing was shown. Try again.")
                    }
                }
            }
            return
        }
        val config = savedAiConfig()
        if (config == null) {
            _chat.update { it.copy(error = aiSettingsMissingMessage()) }
            return
        }
        _chat.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                val pack = repository.buildContextPack(clean)
                when (val result = retrieval.answer(config, pack)) {
                    is RetrievalResult.Error -> _chat.update {
                        it.copy(busy = false, error = result.message)
                    }
                    is RetrievalResult.Answered -> {
                        val answer = result.answer
                        val message = AiChatMessage(
                            id = ++nextChatMessageId,
                            question = clean,
                            answer = answer.answer,
                            sources = answer.sources,
                            notCovered = answer.notCovered,
                            pack = pack
                        )
                        _chat.update { state ->
                            state.copy(busy = false, error = null, messages = state.messages + message)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _chat.update {
                    it.copy(busy = false, error = "The notes question could not finish. Nothing was shown. Try again.")
                }
            }
        }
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

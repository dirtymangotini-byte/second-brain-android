package com.dirtymangotini.secondbrain.data

import com.dirtymangotini.secondbrain.domain.search.EmbeddingCodec
import com.dirtymangotini.secondbrain.domain.search.EmbeddingModel
import com.dirtymangotini.secondbrain.domain.search.OnPhoneEmbeddingModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How much of the local meaning index is ready. Shown plainly on the Search screen. */
data class EmbeddingIndexState(
    val totalNotes: Int = 0,
    val indexedNotes: Int = 0,
    val running: Boolean = false
) {
    val pendingNotes: Int get() = (totalNotes - indexedNotes).coerceAtLeast(0)
    val hasNotes: Boolean get() = totalNotes > 0
    val complete: Boolean get() = totalNotes == 0 || indexedNotes >= totalNotes

    /** Plain sentence that never pretends a partial index is complete. */
    val statusText: String
        get() = when {
            totalNotes == 0 -> "Meaning index: no notes to index yet."
            complete -> "Meaning index complete: all $totalNotes ${if (totalNotes == 1) "note is" else "notes are"} indexed on this phone."
            else -> "Meaning index: $indexedNotes of $totalNotes notes indexed. $pendingNotes " +
                "${if (pendingNotes == 1) "note is" else "notes are"} not indexed yet, so meaning search may miss ${if (pendingNotes == 1) "it" else "them"}."
        }
}

/**
 * Builds and refreshes the meaning index in small background batches on the phone.
 * Nothing leaves the device. A note whose text changed loses its old vector on save and
 * is indexed again here. If the app stops, the next run continues where it left off.
 */
class EmbeddingIndexer(
    private val dao: AppDao,
    private val model: EmbeddingModel = OnPhoneEmbeddingModel,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val batchSize: Int = 4,
    private val pauseMillis: Long = 150L
) {
    private val _state = MutableStateFlow(EmbeddingIndexState())
    val state: StateFlow<EmbeddingIndexState> = _state.asStateFlow()

    /** Indexes at most [limit] notes that are new, edited or from an older model. */
    suspend fun indexPendingBatch(limit: Int = batchSize): Int {
        val notes = dao.getAllNotes()
        if (notes.isEmpty()) {
            if (dao.getAllEmbeddings().isNotEmpty()) dao.clearEmbeddings()
            publishState(notes, running = _state.value.running)
            return 0
        }
        val existing = dao.getAllEmbeddings().associateBy { it.noteId }
        var indexedNow = 0
        for (item in notes) {
            if (indexedNow >= limit) break
            val text = noteText(item)
            val hash = EmbeddingCodec.contentHash(model.id, text)
            val old = existing[item.note.id]
            if (isCurrent(old, hash)) continue
            val vector = try {
                withContext(dispatcher) { model.embed(text) }
            } catch (_: Throwable) {
                continue
            }
            if (vector.isEmpty()) continue
            dao.upsertEmbedding(
                NoteEmbeddingEntity(
                    noteId = item.note.id,
                    modelId = model.id,
                    contentHash = hash,
                    dimensions = vector.size,
                    vector = EmbeddingCodec.encode(vector),
                    updatedAt = System.currentTimeMillis()
                )
            )
            indexedNow++
        }
        publishState(notes, running = _state.value.running)
        return indexedNow
    }

    /** Refreshes the visible count without indexing anything. */
    suspend fun refreshStatus() {
        publishState(dao.getAllNotes(), running = _state.value.running)
    }

    /** Indexes everything now. Used by tests and by a manual catch-up if needed. */
    suspend fun indexUntilComplete(maxBatches: Int = 2000): Int {
        var total = 0
        var batches = 0
        while (batches < maxBatches) {
            val done = indexPendingBatch()
            total += done
            batches++
            if (done == 0) break
        }
        return total
    }

    /** Starts the gradual background loop. Safe to call once from the app view model. */
    fun start(scope: CoroutineScope): Job = scope.launch(dispatcher) {
        _state.value = _state.value.copy(running = true)
        while (isActive) {
            val done = runCatching { indexPendingBatch() }.getOrDefault(0)
            if (done == 0) delay(1_000L) else delay(pauseMillis)
        }
    }

    private fun isCurrent(row: NoteEmbeddingEntity?, expectedHash: String): Boolean =
        row != null && row.modelId == model.id && row.dimensions == model.dimensions && row.contentHash == expectedHash

    private suspend fun publishState(notes: List<NoteWithTags>, running: Boolean) {
        val rows = dao.getAllEmbeddings().associateBy { it.noteId }
        var indexed = 0
        for (item in notes) {
            val hash = EmbeddingCodec.contentHash(model.id, noteText(item))
            if (isCurrent(rows[item.note.id], hash)) indexed++
        }
        _state.value = EmbeddingIndexState(totalNotes = notes.size, indexedNotes = indexed, running = running)
    }

    companion object {
        fun noteText(item: NoteWithTags): String =
            OnPhoneEmbeddingModel.noteText(item.note.title, item.note.body, item.tags.map { it.name })

        fun noteText(note: NoteEntity, tags: List<String>): String =
            OnPhoneEmbeddingModel.noteText(note.title, note.body, tags)

        /** Minimum similarity for a meaning hit. Below this, a note is not shown. */
        const val MIN_SCORE = 0.20f
    }
}

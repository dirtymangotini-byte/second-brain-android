package com.dirtymangotini.secondbrain.data

import android.content.Context
import androidx.room.withTransaction
import com.dirtymangotini.secondbrain.BuildConfig
import com.dirtymangotini.secondbrain.domain.BackupCodec
import com.dirtymangotini.secondbrain.domain.BackupFile
import com.dirtymangotini.secondbrain.domain.BackupLink
import com.dirtymangotini.secondbrain.domain.BackupNote
import com.dirtymangotini.secondbrain.domain.ExportCodec
import com.dirtymangotini.secondbrain.domain.SearchQuery
import com.dirtymangotini.secondbrain.domain.TaskParser
import com.dirtymangotini.secondbrain.domain.WikiLinks
import com.dirtymangotini.secondbrain.domain.ai.ContextPack
import com.dirtymangotini.secondbrain.domain.ai.ContextPacker
import com.dirtymangotini.secondbrain.domain.ai.NoteCandidate
import com.dirtymangotini.secondbrain.domain.ai.NoteProposal
import com.dirtymangotini.secondbrain.domain.ai.Proposals
import com.dirtymangotini.secondbrain.domain.normalizeTags
import com.dirtymangotini.secondbrain.domain.search.EmbeddingCodec
import com.dirtymangotini.secondbrain.domain.search.EmbeddingModel
import com.dirtymangotini.secondbrain.domain.search.OnPhoneEmbeddingModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.Locale

enum class ExportKind { MARKDOWN_ZIP, TEXT_ZIP, JSON }

/** All reads and writes of local notes. No network code lives in this class. */
class AppRepository(
    context: Context,
    private val db: AppDatabase,
    val embeddingModel: EmbeddingModel = OnPhoneEmbeddingModel
) {

    private val appContext = context.applicationContext
    private val dao = db.appDao()

    fun observeNotes(): Flow<List<NoteWithTags>> = dao.observeNotes()

    fun observeOpenTasks(): Flow<List<TaskRow>> = dao.observeOpenTasks()

    fun observeLinks(): Flow<List<NoteLinkRow>> = dao.observeLinks()

    /** Saves a quick note straight into the Inbox. */
    suspend fun quickCapture(text: String): Long {
        val body = text.trim()
        require(body.isNotEmpty()) { "Write something first." }
        return saveNote(
            noteId = null,
            title = deriveTitle(body),
            body = body,
            tags = emptyList(),
            inInbox = true,
            pinned = false,
            archived = false
        )
    }

    /**
     * Returns the note with this title, creating an empty Inbox note when none exists.
     * Pending `[[title]]` links from other notes are resolved to the returned note ID.
     */
    suspend fun createLinkedNote(label: String): Long = db.withTransaction {
        val title = WikiLinks.cleanLabel(label).ifBlank { "Untitled" }
        dao.findNoteIdByTitle(title)?.let { existing ->
            dao.resolveLinksForTitle(existing, title)
            return@withTransaction existing
        }
        val now = System.currentTimeMillis()
        val note = NoteEntity(
            title = title,
            body = "",
            createdAt = now,
            updatedAt = now,
            inInbox = true,
            pinned = false,
            archived = false
        )
        val id = dao.insertNote(note)
        persistChildren(id, note.copy(id = id), emptyList(), now)
        dao.resolveLinksForTitle(id, title)
        id
    }

    /** Opens today's daily note, creating it in the Inbox if it does not exist yet. */
    suspend fun openDailyNote(date: LocalDate): Long = db.withTransaction {
        dao.findDailyNote(date.toString())?.let { return@withTransaction it.note.id }
        val now = System.currentTimeMillis()
        val note = NoteEntity(
            title = "Daily note — $date",
            body = "",
            createdAt = now,
            updatedAt = now,
            inInbox = true,
            pinned = false,
            archived = false,
            dailyDate = date.toString()
        )
        val id = dao.insertNote(note)
        persistChildren(id, note.copy(id = id), emptyList(), now)
        id
    }

    suspend fun saveNote(
        noteId: Long?,
        title: String,
        body: String,
        tags: List<String>,
        inInbox: Boolean,
        pinned: Boolean,
        archived: Boolean
    ): Long = db.withTransaction {
        val existing = noteId?.let { dao.getNote(it)?.note }
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { "Untitled" }
        val cleanTags = normalizeTags(tags)
        val note = if (existing == null) {
            NoteEntity(
                title = cleanTitle,
                body = body,
                createdAt = now,
                updatedAt = now,
                inInbox = inInbox,
                pinned = pinned,
                archived = archived
            )
        } else {
            existing.copy(
                title = cleanTitle,
                body = body,
                updatedAt = now,
                inInbox = inInbox,
                pinned = pinned,
                archived = archived
            )
        }
        if (existing == null) {
            val id = dao.insertNote(note)
            persistChildren(id, note.copy(id = id), cleanTags, now)
            id
        } else {
            dao.updateNote(note)
            persistChildren(note.id, note, cleanTags, now)
            note.id
        }
    }

    /** Takes a note out of the Inbox without changing anything else. */
    suspend fun fileNote(noteId: Long) {
        val existing = dao.getNote(noteId) ?: return
        saveNote(
            noteId = noteId,
            title = existing.note.title,
            body = existing.note.body,
            tags = existing.tags.map { it.name },
            inInbox = false,
            pinned = existing.note.pinned,
            archived = existing.note.archived
        )
    }

    /** Moves a note into or out of the archive. */
    suspend fun setArchived(noteId: Long, archived: Boolean) {
        val existing = dao.getNote(noteId) ?: return
        saveNote(
            noteId = noteId,
            title = existing.note.title,
            body = existing.note.body,
            tags = existing.tags.map { it.name },
            inInbox = existing.note.inInbox,
            pinned = existing.note.pinned,
            archived = archived
        )
    }

    /** Ticks or unticks a task in its note body, then rebuilds the task index. */
    suspend fun toggleTask(taskId: String): Boolean {
        val noteId = taskId.substringBefore(':', "").toLongOrNull() ?: return false
        val lineIndex = taskId.substringAfter(':', "").toIntOrNull() ?: return false
        val existing = dao.getNote(noteId) ?: return false
        val nextBody = TaskParser.toggle(existing.note.body, lineIndex) ?: return false
        saveNote(
            noteId = noteId,
            title = existing.note.title,
            body = nextBody,
            tags = existing.tags.map { it.name },
            inInbox = existing.note.inInbox,
            pinned = existing.note.pinned,
            archived = existing.note.archived
        )
        return true
    }

    suspend fun search(query: String, includeArchived: Boolean): List<SearchHit> {
        val match = SearchQuery.ftsMatch(query) ?: return emptyList()
        val words = SearchQuery.tokens(query)
        val hits = dao.searchFts(match)
        if (hits.isEmpty()) return emptyList()
        val notes = dao.getAllNotes().associateBy { it.note.id }
        return hits.mapNotNull { hit ->
            val item = notes[hit.noteId] ?: return@mapNotNull null
            if (item.note.archived && !includeArchived) return@mapNotNull null
            val tags = item.tags.map { it.name }
            SearchHit(
                noteId = item.note.id,
                title = item.note.title,
                snippet = SearchQuery.snippet(item.note.body, tags, query),
                tags = tags,
                inInbox = item.note.inInbox,
                archived = item.note.archived,
                pinned = item.note.pinned,
                updatedAt = item.note.updatedAt
            )
        }.sortedWith(
            compareByDescending<SearchHit> { hit ->
                val title = hit.title.lowercase(Locale.ROOT)
                words.any { title.contains(it) }
            }.thenByDescending { it.pinned }.thenByDescending { it.updatedAt }
        )
    }

    /**
     * Finds notes by meaning on the phone. Only notes with a current vector in the local
     * index can match. Notes still waiting for the background index are skipped, and the
     * Search screen says how many are not indexed yet.
     */
    suspend fun searchByMeaning(query: String, includeArchived: Boolean): List<SearchHit> {
        val clean = query.trim()
        if (clean.isEmpty()) return emptyList()
        val queryVector = withContext(Dispatchers.Default) { embeddingModel.embed(clean) }
        if (queryVector.isEmpty()) return emptyList()
        val rows = dao.getAllEmbeddings()
            .filter { it.modelId == embeddingModel.id && it.dimensions == embeddingModel.dimensions }
            .associateBy { it.noteId }
        if (rows.isEmpty()) return emptyList()
        val items = dao.getAllNotes()
        val hits = ArrayList<SearchHit>()
        for (item in items) {
            if (item.note.archived && !includeArchived) continue
            val row = rows[item.note.id] ?: continue
            val text = EmbeddingIndexer.noteText(item)
            if (row.contentHash != EmbeddingCodec.contentHash(embeddingModel.id, text)) continue
            val vector = EmbeddingCodec.decode(row.vector)
            val score = EmbeddingCodec.cosine(queryVector, vector)
            if (score < EmbeddingIndexer.MIN_SCORE) continue
            val tags = item.tags.map { it.name }
            hits += SearchHit(
                noteId = item.note.id,
                title = item.note.title,
                snippet = SearchQuery.snippet(item.note.body, tags, clean),
                tags = tags,
                inInbox = item.note.inInbox,
                archived = item.note.archived,
                pinned = item.note.pinned,
                updatedAt = item.note.updatedAt,
                score = score
            )
        }
        return hits.sortedWith(
            compareByDescending<SearchHit> { it.score ?: 0f }
                .thenByDescending { it.pinned }
                .thenByDescending { it.updatedAt }
        ).take(50)
    }

    // ---------------------------------------------------------------- AI local helpers

    /** Titles of active notes, used for link suggestions and local splitting. */
    suspend fun allNoteTitles(): List<String> =
        dao.getAllNotes().filter { !it.note.archived }.map { it.note.title }

    /**
     * Saves the proposals the user kept on the confirm screen. Calls only after that tap.
     * Each proposal becomes an Inbox note. Tasks and links become plain text lines that
     * the P1 task parser and P2 link code understand.
     */
    suspend fun saveProposals(proposals: List<NoteProposal>): Int = db.withTransaction {
        var saved = 0
        for (proposal in proposals) {
            val body = Proposals.composeBody(proposal)
            val rawTitle = proposal.title.trim()
            if (rawTitle.isEmpty() && body.isEmpty()) continue
            val now = System.currentTimeMillis() + saved
            val title = (rawTitle.ifBlank { deriveTitle(body.ifBlank { "Untitled" }) }).ifBlank { "Untitled" }
            val note = NoteEntity(
                title = title,
                body = body,
                createdAt = now,
                updatedAt = now,
                inInbox = true,
                pinned = false,
                archived = false
            )
            val id = dao.insertNote(note)
            persistChildren(id, note.copy(id = id), normalizeTags(proposal.tags), now)
            saved++
        }
        saved
    }

    /**
     * Builds a context pack from local full-text search results. Search runs on the phone.
     * Active notes only. The phrase search runs first, then each meaningful word so one
     * missing word does not hide a useful note. The packer enforces the token budget.
     */
    suspend fun buildContextPack(
        question: String,
        budgetTokens: Int = ContextPacker.DEFAULT_BUDGET_TOKENS
    ): ContextPack {
        val active = dao.getAllNotes().filter { !it.note.archived }
        val candidates = active.map { item ->
            NoteCandidate(
                id = item.note.id,
                title = item.note.title,
                body = item.note.body,
                tags = item.tags.map { it.name },
                updatedAt = item.note.updatedAt
            )
        }
        val terms = ContextPacker.searchTerms(question)
        val scores = LinkedHashMap<Long, Int>()
        if (terms.isNotEmpty()) {
            runCatching { search(terms.joinToString(" "), includeArchived = false) }
                .getOrDefault(emptyList())
                .forEachIndexed { index, hit ->
                    scores[hit.noteId] = (scores[hit.noteId] ?: 0) + 1000 - index
                }
            for (term in terms) {
                runCatching { search(term, includeArchived = false) }
                    .getOrDefault(emptyList())
                    .forEachIndexed { index, hit ->
                        scores[hit.noteId] = (scores[hit.noteId] ?: 0) + 100 - index.coerceAtMost(90)
                    }
            }
        }
        // Meaning hits add notes that share meaning but not the question's words.
        if (terms.isNotEmpty()) {
            runCatching { searchByMeaning(question, includeArchived = false) }
                .getOrDefault(emptyList())
                .forEach { hit ->
                    val semantic = 400 + ((hit.score ?: 0f) * 500f).toInt()
                    scores[hit.noteId] = (scores[hit.noteId] ?: 0) + semantic
                }
        }
        val updatedAt = active.associate { it.note.id to it.note.updatedAt }
        val rankedIds = scores.entries
            .sortedWith(
                compareByDescending<Map.Entry<Long, Int>> { it.value }
                    .thenByDescending { updatedAt[it.key] ?: 0L }
            )
            .map { it.key }
        return ContextPacker.build(question, rankedIds, candidates, budgetTokens)
    }

    suspend fun exportBytes(kind: ExportKind): ByteArray = withContext(Dispatchers.IO) {
        val notes = allBackupNotes()
        when (kind) {
            ExportKind.MARKDOWN_ZIP -> ExportCodec.markdownZip(notes)
            ExportKind.TEXT_ZIP -> ExportCodec.textZip(notes)
            ExportKind.JSON -> BackupCodec.encode(notes, BuildConfig.VERSION_NAME).toByteArray(Charsets.UTF_8)
        }
    }

    /** Replaces all local notes with the backup, after writing a safety copy of current data. */
    suspend fun restore(file: BackupFile): Int = withContext(Dispatchers.IO) {
        db.withTransaction {
            writeSafetyBackup()
            dao.clearFts()
            dao.clearNoteTags()
            dao.clearTasks()
            dao.clearTags()
            dao.clearLinks()
            dao.clearEmbeddings()
            dao.clearNotes()

            val now = System.currentTimeMillis()
            val restoredIds = file.notes.map { it.id }.toSet()
            // Insert every note first so link targets exist before any link row is written.
            for (backup in file.notes) {
                dao.restoreNote(
                    NoteEntity(
                        id = backup.id,
                        title = backup.title,
                        body = backup.body,
                        createdAt = backup.createdAt,
                        updatedAt = backup.updatedAt,
                        inInbox = backup.inInbox,
                        pinned = backup.pinned,
                        archived = backup.archived,
                        dailyDate = backup.dailyDate
                    )
                )
            }
            for (backup in file.notes) {
                val note = NoteEntity(
                    id = backup.id,
                    title = backup.title,
                    body = backup.body,
                    createdAt = backup.createdAt,
                    updatedAt = backup.updatedAt,
                    inInbox = backup.inInbox,
                    pinned = backup.pinned,
                    archived = backup.archived,
                    dailyDate = backup.dailyDate
                )
                persistChildren(
                    noteId = note.id,
                    note = note,
                    tags = backup.tags,
                    now = now,
                    storedLinks = backup.links,
                    validLinkTargets = restoredIds
                )
            }
            file.notes.size
        }
    }

    private suspend fun persistChildren(
        noteId: Long,
        note: NoteEntity,
        tags: List<String>,
        now: Long,
        storedLinks: List<BackupLink>? = null,
        validLinkTargets: Set<Long>? = null
    ) {
        dao.deleteNoteTags(noteId)
        if (tags.isNotEmpty()) {
            tags.forEach { dao.insertTag(TagEntity(name = it, createdAt = now)) }
            dao.insertNoteTags(tags.map { NoteTagEntity(noteId = noteId, tagName = it) })
        }
        dao.deleteTasks(noteId)
        val tasks = TaskParser.parse(note.body).map { task ->
            TaskEntity(
                id = "$noteId:${task.lineIndex}",
                noteId = noteId,
                lineIndex = task.lineIndex,
                text = task.text,
                dueDate = task.dueDate,
                done = task.done
            )
        }
        if (tasks.isNotEmpty()) dao.insertTasks(tasks)
        dao.upsertFts(
            NoteFtsEntity(
                rowId = noteId,
                title = note.title,
                body = note.body,
                tags = tags.joinToString(" ")
            )
        )

        // Keep existing target IDs for labels that stay in the body. That is what makes a
        // link survive a rename of the target note. New labels resolve by current title.
        val previous = LinkedHashMap<String, Long?>()
        if (storedLinks != null) {
            storedLinks.forEach { link ->
                val target = link.targetNoteId.takeIf { validLinkTargets == null || it in validLinkTargets }
                previous[WikiLinks.normalizeTitle(link.targetTitle)] = target
            }
        } else {
            dao.getLinksForSource(noteId).forEach { link ->
                val key = WikiLinks.normalizeTitle(link.targetTitle)
                if (!previous.containsKey(key)) previous[key] = link.targetNoteId
            }
        }
        // The old meaning vector no longer matches the text. The background indexer rebuilds it.
        dao.deleteEmbedding(noteId)
        dao.deleteLinksForSource(noteId)
        val rows = WikiLinks.parse(note.body).mapNotNull { label ->
            val key = WikiLinks.normalizeTitle(label)
            val alreadyResolved = previous.containsKey(key)
            val targetId = if (alreadyResolved) previous[key] else dao.findNoteIdByTitle(label)
            if (targetId == noteId) {
                null
            } else {
                NoteLinkEntity(sourceNoteId = noteId, targetNoteId = targetId, targetTitle = label)
            }
        }
        if (rows.isNotEmpty()) dao.insertLinks(rows)
        // A title change can make pending links from other notes resolve to this note.
        dao.resolveLinksForTitle(noteId, note.title)
    }

    private suspend fun allBackupNotes(): List<BackupNote> =
        dao.getAllNotes().map { item ->
            val links = dao.getLinksForSource(item.note.id).mapNotNull { link ->
                val targetId = link.targetNoteId ?: return@mapNotNull null
                BackupLink(targetNoteId = targetId, targetTitle = link.targetTitle)
            }
            BackupNote(
                id = item.note.id,
                title = item.note.title,
                body = item.note.body,
                tags = item.tags.map { it.name },
                createdAt = item.note.createdAt,
                updatedAt = item.note.updatedAt,
                inInbox = item.note.inInbox,
                pinned = item.note.pinned,
                archived = item.note.archived,
                dailyDate = item.note.dailyDate,
                links = links
            )
        }

    private suspend fun writeSafetyBackup() {
        val dir = File(appContext.filesDir, "safety-backups").apply { mkdirs() }
        val json = BackupCodec.encode(allBackupNotes(), BuildConfig.VERSION_NAME)
        File(dir, "pre-restore-${System.currentTimeMillis()}.json").writeText(json, Charsets.UTF_8)
    }

    private fun deriveTitle(text: String): String {
        val firstLine = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        if (firstLine.length <= 60) return firstLine
        return firstLine.take(60).trimEnd() + "…"
    }
}

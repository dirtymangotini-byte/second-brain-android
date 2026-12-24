package com.dirtymangotini.secondbrain.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dirtymangotini.secondbrain.domain.BackupCodec
import com.dirtymangotini.secondbrain.domain.ai.NoteProposal
import com.dirtymangotini.secondbrain.domain.ai.ProposedTask
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Runs the real Room database, FTS table and repository on the JVM with Robolectric. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: AppRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = AppRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun captureTagSearchTaskArchiveAndRestoreRoundTrip() = runBlocking {
        val id = repo.quickCapture("Plan the Morden house move\n- [ ] Call Sam about boxes @due(2026-12-31)")
        val captured = repo.observeNotes().first().single()
        assertEquals("Plan the Morden house move", captured.note.title)
        assertTrue(captured.note.inInbox)

        repo.saveNote(
            noteId = id,
            title = captured.note.title,
            body = captured.note.body,
            tags = listOf("Moving", "moving", " home "),
            inInbox = false,
            pinned = true,
            archived = false
        )
        val filed = repo.observeNotes().first().single()
        assertEquals(listOf("Moving", "home"), filed.tags.map { it.name })
        assertFalse(filed.note.inInbox)
        assertTrue(filed.note.pinned)

        assertEquals(1, repo.search("Morden", false).size)
        assertEquals(1, repo.search("moving", false).size)
        assertEquals(1, repo.search("moving", true).size)
        assertEquals(1, repo.search("boxes", false).size)

        val openTask = repo.observeOpenTasks().first().single()
        assertEquals("Call Sam about boxes", openTask.task.text)
        assertEquals("2026-12-31", openTask.task.dueDate)
        assertTrue(repo.toggleTask(openTask.task.id))
        assertTrue(repo.observeOpenTasks().first().isEmpty())
        val toggledNote = repo.observeNotes().first().single()
        assertTrue(toggledNote.note.body.contains("- [x] Call Sam about boxes @due(2026-12-31)"))

        val json = String(repo.exportBytes(ExportKind.JSON), Charsets.UTF_8)
        val backup = BackupCodec.decode(json)
        assertEquals(1, backup.notes.size)
        assertEquals(listOf("Moving", "home"), backup.notes.single().tags)
        assertTrue(backup.notes.single().body.contains("- [x] Call Sam"))
        assertTrue(repo.exportBytes(ExportKind.MARKDOWN_ZIP).isNotEmpty())
        assertTrue(repo.exportBytes(ExportKind.TEXT_ZIP).isNotEmpty())

        repo.saveNote(id, "Different note", "Change me", emptyList(), true, false, false)
        assertEquals("Different note", repo.observeNotes().first().single().note.title)

        assertEquals(1, repo.restore(backup))
        val restored = repo.observeNotes().first().single()
        assertEquals("Plan the Morden house move", restored.note.title)
        assertTrue(restored.note.pinned)
        assertEquals(listOf("Moving", "home"), restored.tags.map { it.name })
        assertTrue(restored.note.body.contains("- [x] Call Sam"))
        assertTrue(repo.observeOpenTasks().first().isEmpty())
        assertEquals(1, repo.search("Morden", false).size)
        assertNotNull(context.filesDir.listFiles())
    }

    @Test
    fun dailyNoteIsCreatedOnceAndStartsInTheInbox() = runBlocking {
        val date = LocalDate.of(2026, 12, 24)
        val first = repo.openDailyNote(date)
        val second = repo.openDailyNote(date)
        assertEquals(first, second)
        val note = repo.observeNotes().first().single()
        assertEquals("Daily note — 2026-12-24", note.note.title)
        assertEquals("2026-12-24", note.note.dailyDate)
        assertTrue(note.note.inInbox)
    }

    @Test
    fun archivedNotesLeaveTheInboxSearchAndTasksUntilRestored() = runBlocking {
        val id = repo.quickCapture("Old plan\n- [ ] Do the thing")
        repo.setArchived(id, true)
        assertTrue(repo.search("plan", false).isEmpty())
        assertEquals(1, repo.search("plan", true).size)
        assertTrue(repo.observeOpenTasks().first().isEmpty())

        repo.setArchived(id, false)
        assertEquals(1, repo.search("plan", false).size)
        assertEquals(1, repo.observeOpenTasks().first().size)
    }

    @Test
    fun wikiLinksResolveCreateSurviveRenameAndRestore() = runBlocking {
        val sourceId = repo.quickCapture("Link source")
        repo.saveNote(
            noteId = sourceId,
            title = "Link source",
            body = "See [[Target note]] and [[Missing note]].",
            tags = emptyList(),
            inInbox = true,
            pinned = false,
            archived = false
        )
        val unresolved = repo.observeLinks().first()
        assertEquals(2, unresolved.size)
        assertTrue(unresolved.all { it.targetNoteId == null })
        assertEquals(listOf("Target note", "Missing note"), unresolved.map { it.targetTitle })

        // Create note for an unresolved link. The source gets the new target ID at once.
        val targetId = repo.createLinkedNote("Target note")
        val missingId = repo.createLinkedNote("Missing note")
        val linked = repo.observeLinks().first()
        assertEquals(targetId, linked.single { it.targetTitle == "Target note" }.targetNoteId)
        assertEquals(missingId, linked.single { it.targetTitle == "Missing note" }.targetNoteId)
        assertTrue(repo.observeNotes().first().any { it.note.id == targetId && it.note.title == "Target note" })
        assertEquals(targetId, repo.createLinkedNote("Target note"))

        // Rename the target. The stored ID, the current title and the backlink all survive.
        repo.saveNote(targetId, "Target renamed", "Target body", emptyList(), true, false, false)
        val afterRename = repo.observeLinks().first().single { it.targetTitle == "Target note" }
        assertEquals(sourceId, afterRename.sourceNoteId)
        assertEquals(targetId, afterRename.targetNoteId)
        assertEquals("Target renamed", afterRename.currentTitle)
        assertEquals(1, repo.observeLinks().first().count { it.targetNoteId == targetId })

        // Saving the source again keeps the target ID even though the body label is old.
        repo.saveNote(
            noteId = sourceId,
            title = "Link source",
            body = "See [[Target note]] and [[Missing note]].\nExtra line.",
            tags = listOf("links"),
            inInbox = true,
            pinned = false,
            archived = false
        )
        assertEquals(
            targetId,
            repo.observeLinks().first().single { it.targetTitle == "Target note" }.targetNoteId
        )

        // A JSON backup keeps the resolved target ID after the label no longer matches a title.
        val backup = BackupCodec.decode(String(repo.exportBytes(ExportKind.JSON), Charsets.UTF_8))
        assertEquals(
            targetId,
            backup.notes.single { it.id == sourceId }.links.single { it.targetTitle == "Target note" }.targetNoteId
        )
        repo.saveNote(sourceId, "Link source", "No links now.", emptyList(), true, false, false)
        assertTrue(repo.observeLinks().first().none { it.sourceNoteId == sourceId })
        repo.restore(backup)
        val restored = repo.observeLinks().first()
            .single { it.sourceNoteId == sourceId && it.targetTitle == "Target note" }
        assertEquals(targetId, restored.targetNoteId)
        assertEquals("Target renamed", restored.currentTitle)
    }

    @Test
    fun backfillBuildsLinksFromOldBodiesOnceAndSkipsSelfLinks() = runBlocking {
        val alphaId = repo.quickCapture("Alpha")
        val betaId = repo.quickCapture("Beta")
        repo.saveNote(alphaId, "Alpha", "Go to [[Beta]], [[Missing]] and [[Alpha]].", emptyList(), true, false, false)
        repo.saveNote(betaId, "Beta", "Go to [[Alpha]].", emptyList(), true, false, false)

        val raw = db.openHelper.writableDatabase
        raw.execSQL("DELETE FROM note_links")
        assertTrue(repo.observeLinks().first().isEmpty())
        AppDatabase.ensureLinksBackfilled(raw)
        val rows = repo.observeLinks().first()
        assertEquals(3, rows.size)
        assertEquals(betaId, rows.single { it.sourceNoteId == alphaId && it.targetTitle == "Beta" }.targetNoteId)
        assertEquals(null, rows.single { it.sourceNoteId == alphaId && it.targetTitle == "Missing" }.targetNoteId)
        assertEquals(alphaId, rows.single { it.sourceNoteId == betaId && it.targetTitle == "Alpha" }.targetNoteId)

        // A second backfill must not overwrite IDs after a rename.
        repo.saveNote(betaId, "Beta renamed", "Go to [[Alpha]].", emptyList(), true, false, false)
        AppDatabase.ensureLinksBackfilled(raw)
        assertEquals(
            betaId,
            repo.observeLinks().first().single { it.targetTitle == "Beta" }.targetNoteId
        )
    }

    @Test
    fun searchIsPrefixBasedAndRequiresAllWords() = runBlocking {
        repo.quickCapture("Morden house visit notes")
        repo.quickCapture("Morden bakery list")
        assertEquals(2, repo.search("mord", false).size)
        assertEquals(1, repo.search("morden bakery", false).size)
        assertTrue(repo.search("morden castle", false).isEmpty())
        assertTrue(repo.search("!!", false).isEmpty())
    }

    @Test
    fun savedProposalsBecomeNormalNotesAndContextPackUsesLocalSearchHits() = runBlocking {
        val gardenId = repo.quickCapture("Garden plans for spring onions")
        repo.quickCapture("Car repair receipts")

        val proposals = listOf(
            NoteProposal(
                title = "Tools",
                body = "Need a new rake.",
                tasks = listOf(ProposedTask("Buy rake", "2026-12-31")),
                tags = listOf("shed"),
                links = listOf("Garden plans for spring onions")
            )
        )
        assertEquals(1, repo.saveProposals(proposals))
        val saved = repo.observeNotes().first().first { it.note.title == "Tools" }
        assertTrue(saved.note.inInbox)
        assertEquals(listOf("shed"), saved.tags.map { it.name })
        assertTrue(saved.note.body.contains("- [ ] Buy rake @due(2026-12-31)"))
        assertTrue(saved.note.body.contains("[[Garden plans for spring onions]]"))
        val link = repo.observeLinks().first().single { it.sourceNoteId == saved.note.id }
        assertEquals(gardenId, link.targetNoteId)
        assertTrue(repo.observeOpenTasks().first().any { it.task.text == "Buy rake" })
        assertTrue(repo.allNoteTitles().contains("Tools"))

        val pack = repo.buildContextPack("What did I plan for the garden onions?")
        assertTrue(pack.notes.isNotEmpty())
        assertEquals("Garden plans for spring onions", pack.notes.first().title)
        assertEquals(gardenId, pack.notes.first().noteId)
        assertTrue(pack.approxTokens <= pack.budgetTokens)
        assertTrue(pack.userPrompt.contains("Garden plans for spring onions"))
        assertFalse(pack.userPrompt.contains("Car repair receipts"))
        assertTrue(pack.previewText.contains("Question: What did I plan for the garden onions?"))

        // Archived notes do not go into a context pack.
        repo.setArchived(gardenId, true)
        val afterArchive = repo.buildContextPack("What did I plan for the garden onions?")
        assertFalse(afterArchive.notes.any { it.noteId == gardenId })
    }
}

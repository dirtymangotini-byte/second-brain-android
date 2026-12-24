package com.dirtymangotini.secondbrain.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.dirtymangotini.secondbrain.domain.BackupCodec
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
    fun searchIsPrefixBasedAndRequiresAllWords() = runBlocking {
        repo.quickCapture("Morden house visit notes")
        repo.quickCapture("Morden bakery list")
        assertEquals(2, repo.search("mord", false).size)
        assertEquals(1, repo.search("morden bakery", false).size)
        assertTrue(repo.search("morden castle", false).isEmpty())
        assertTrue(repo.search("!!", false).isEmpty())
    }
}

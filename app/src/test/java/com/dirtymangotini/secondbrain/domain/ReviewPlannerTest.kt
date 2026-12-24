package com.dirtymangotini.secondbrain.domain

import com.dirtymangotini.secondbrain.data.NoteEntity
import com.dirtymangotini.secondbrain.data.NoteWithTags
import com.dirtymangotini.secondbrain.data.TagEntity
import com.dirtymangotini.secondbrain.data.TaskEntity
import com.dirtymangotini.secondbrain.data.TaskRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReviewPlannerTest {

    private val today = LocalDate.of(2026, 12, 24)

    private fun millis(date: LocalDate): Long =
        date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun note(
        id: Long,
        title: String,
        updated: LocalDate,
        inInbox: Boolean = false,
        archived: Boolean = false
    ) = NoteWithTags(
        note = NoteEntity(
            id = id,
            title = title,
            body = "",
            createdAt = millis(updated),
            updatedAt = millis(updated),
            inInbox = inInbox,
            pinned = false,
            archived = archived
        ),
        tags = emptyList<TagEntity>()
    )

    private fun task(noteId: Long, line: Int, text: String, due: String?, done: Boolean = false) = TaskRow(
        task = TaskEntity(
            id = "$noteId:$line",
            noteId = noteId,
            lineIndex = line,
            text = text,
            dueDate = due,
            done = done
        ),
        noteTitle = "Note $noteId",
        noteInInbox = false
    )

    @Test
    fun groupsDueTodayOverdueOpenLoopsStaleAndInboxNotes() {
        val notes = listOf(
            note(1, "Inbox recent", today.minusDays(2), inInbox = true),
            note(2, "Stale filed", today.minusDays(31)),
            note(3, "Just under stale", today.minusDays(29), inInbox = true),
            note(4, "Archived old", today.minusDays(90), inInbox = true, archived = true)
        )
        val tasks = listOf(
            task(1, 0, "Overdue task", today.minusDays(1).toString()),
            task(1, 1, "Due today task", today.toString()),
            task(2, 0, "Future task", today.plusDays(3).toString()),
            task(2, 1, "Undated loop", null),
            task(3, 0, "Bad date loop", "not-a-date"),
            task(3, 1, "Done task", today.toString(), done = true)
        )
        val plan = ReviewPlanner.plan(notes, tasks, today)
        assertEquals(listOf("Overdue task", "Due today task"), plan.tasksNowDue.map { it.task.text })
        assertEquals(listOf("Undated loop", "Bad date loop"), plan.openLoops.map { it.task.text })
        assertEquals(listOf(2L), plan.staleNotes.map { it.noteId })
        assertEquals(listOf(1L, 3L), plan.inboxNotes.map { it.note.id })
        assertEquals(7, plan.totalItems)
        assertFalse(plan.empty)
    }

    @Test
    fun staleBoundaryIsThirtyDays() {
        val notes = listOf(
            note(1, "Exactly 30 days", today.minusDays(30)),
            note(2, "Thirty one days", today.minusDays(31))
        )
        val plan = ReviewPlanner.plan(notes, emptyList(), today)
        assertEquals(listOf(2L), plan.staleNotes.map { it.noteId })
    }

    @Test
    fun emptyBacklogReportsEmpty() {
        val plan = ReviewPlanner.plan(
            listOf(note(1, "Fresh", today.minusDays(1))),
            listOf(task(1, 0, "Future", today.plusDays(5).toString())),
            today
        )
        assertTrue(plan.empty)
        assertEquals(0, plan.totalItems)
        assertTrue(plan.tasksNowDue.isEmpty())
        assertTrue(plan.openLoops.isEmpty())
        assertTrue(plan.staleNotes.isEmpty())
        assertTrue(plan.inboxNotes.isEmpty())
    }
}

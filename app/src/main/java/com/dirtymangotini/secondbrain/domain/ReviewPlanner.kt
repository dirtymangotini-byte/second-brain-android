package com.dirtymangotini.secondbrain.domain

import com.dirtymangotini.secondbrain.data.NoteWithTags
import com.dirtymangotini.secondbrain.data.TaskRow
import java.time.LocalDate
import java.time.ZoneId

/** A note that has not changed for a while. */
data class StaleNote(
    val noteId: Long,
    val title: String,
    val updatedAt: Long
)

/** Everything on the Review screen, built only from local notes and open tasks. */
data class ReviewPlan(
    val tasksNowDue: List<TaskRow>,
    val openLoops: List<TaskRow>,
    val staleNotes: List<StaleNote>,
    val inboxNotes: List<NoteWithTags>
) {
    val totalItems: Int
        get() = tasksNowDue.size + openLoops.size + staleNotes.size + inboxNotes.size
    val empty: Boolean get() = totalItems == 0
}

/**
 * Sorts the local backlog into four clear groups:
 * - tasks now due: open tasks due today or overdue;
 * - open loops: open tasks with no due date (or an invalid date);
 * - stale notes: active notes not updated for 30 days or more;
 * - left in Inbox: active notes still in the Inbox.
 */
object ReviewPlanner {

    const val STALE_DAYS = 30L

    fun plan(notes: List<NoteWithTags>, openTasks: List<TaskRow>, today: LocalDate): ReviewPlan {
        val active = notes.filter { !it.note.archived }
        val due = ArrayList<TaskRow>()
        val loops = ArrayList<TaskRow>()
        for (row in openTasks) {
            if (row.task.done) continue
            val date = row.task.dueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (date == null) {
                loops += row
            } else if (!date.isAfter(today)) {
                due += row
            }
        }
        due.sortWith(compareBy<TaskRow> { it.task.dueDate.orEmpty() }.thenBy { it.task.lineIndex })
        val staleCutoff = today.minusDays(STALE_DAYS)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val stale = active
            .filter { it.note.updatedAt < staleCutoff }
            .sortedBy { it.note.updatedAt }
            .map { StaleNote(noteId = it.note.id, title = it.note.title, updatedAt = it.note.updatedAt) }
        val inbox = active
            .filter { it.note.inInbox }
            .sortedByDescending { it.note.updatedAt }
        return ReviewPlan(
            tasksNowDue = due,
            openLoops = loops,
            staleNotes = stale,
            inboxNotes = inbox
        )
    }
}

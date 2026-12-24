package com.dirtymangotini.secondbrain.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskParserTest {

    @Test
    fun parsesOpenAndDoneTasksWithDueDates() {
        val body = """
            Plan the week.
            - [ ] Call Sam about boxes @due(2026-12-31)
            * [x] Book the van
              - [X] Buy tape @due(2027-01-05)
            Not a task: - [ ] no bullet
        """.trimIndent()

        val tasks = TaskParser.parse(body)
        assertEquals(3, tasks.size)

        assertEquals(1, tasks[0].lineIndex)
        assertEquals("Call Sam about boxes", tasks[0].text)
        assertEquals("2026-12-31", tasks[0].dueDate)
        assertFalse(tasks[0].done)

        assertEquals("Book the van", tasks[1].text)
        assertNull(tasks[1].dueDate)
        assertTrue(tasks[1].done)

        assertEquals(3, tasks[2].lineIndex)
        assertEquals("Buy tape", tasks[2].text)
        assertEquals("2027-01-05", tasks[2].dueDate)
        assertTrue(tasks[2].done)
    }

    @Test
    fun ignoresInvalidDatesButStillReadsTheTask() {
        val tasks = TaskParser.parse("- [ ] Send the form @due(2026-02-30)")
        assertEquals(1, tasks.size)
        assertEquals("Send the form", tasks[0].text)
        assertNull(tasks[0].dueDate)
    }

    @Test
    fun ignoresEmptyOrNonTaskLines() {
        assertTrue(TaskParser.parse("Just text\n- [ ] \n- nope\n[]").isEmpty())
    }

    @Test
    fun toggleChangesOnlyTheCheckboxAndKeepsEverythingElse() {
        val body = "Intro\n- [ ] First @due(2026-12-31)\n- [x] Second\nOutro"
        val once = TaskParser.toggle(body, 1)
        assertEquals("Intro\n- [x] First @due(2026-12-31)\n- [x] Second\nOutro", once)
        val twice = TaskParser.toggle(once!!, 1)
        assertEquals(body, twice)
        val unchecked = TaskParser.toggle(body, 2)
        assertEquals("Intro\n- [ ] First @due(2026-12-31)\n- [ ] Second\nOutro", unchecked)
        assertNull(TaskParser.toggle(body, 0))
        assertNull(TaskParser.toggle(body, 99))
    }
}

package com.dirtymangotini.secondbrain.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProposalsTest {

    @Test
    fun composeBodyWritesTasksAndLinksInPlainFormatWithNoDuplicates() {
        val proposal = NoteProposal(
            title = "Tools",
            body = "Need a rake.",
            tasks = listOf(ProposedTask("Buy rake", "2026-12-31"), ProposedTask("Clean shed"), ProposedTask("Buy rake", null)),
            tags = listOf("shed"),
            links = listOf("Garden plans", "[[Garden plans]]", "Alpha")
        )
        val body = Proposals.composeBody(proposal)
        assertTrue(body.startsWith("Need a rake."))
        assertTrue(body.contains("- [ ] Buy rake @due(2026-12-31)"))
        assertTrue(body.contains("- [ ] Clean shed"))
        assertEquals(1, Regex("""- \[ ] Buy rake""").findAll(body).count())
        assertEquals(1, Regex("""\[\[Garden plans]]""").findAll(body).count())
        assertTrue(body.contains("[[Alpha]]"))
    }

    @Test
    fun composeBodySkipsTasksAndLinksAlreadyInTheBody() {
        val proposal = NoteProposal(
            title = "Existing",
            body = "Buy rake and see [[Garden plans]].",
            tasks = listOf(ProposedTask("Buy rake", "2026-12-31")),
            links = listOf("Garden plans")
        )
        val body = Proposals.composeBody(proposal)
        assertEquals("Buy rake and see [[Garden plans]].", body)
        assertFalse(body.contains("- [ ]"))
    }

    @Test
    fun taskTextRoundTripsWithValidDatesAndKeepsInvalidOnesAsText() {
        val tasks = listOf(
            ProposedTask("Buy rake", "2026-12-31"),
            ProposedTask("Clean shed", null)
        )
        val text = Proposals.tasksToText(tasks)
        assertEquals("Buy rake @due(2026-12-31)\nClean shed", text)
        assertEquals(tasks, Proposals.parseTasksText(text))
        assertEquals(
            listOf(ProposedTask("Buy rake", "2026-12-31")),
            Proposals.parseTasksText("- [ ] Buy rake @due(2026-12-31)")
        )
        val invalid = Proposals.parseTasksText("Call Sam @due(2026-02-30)").single()
        assertEquals("Call Sam @due(2026-02-30)", invalid.text)
        assertEquals(null, invalid.dueDate)
    }

    @Test
    fun tagAndLinkTextRoundTripAndCleanInput() {
        assertEquals(listOf("Shed", "home"), Proposals.parseTagsText("Shed, shed, home"))
        assertEquals("Shed, home", Proposals.tagsToText(listOf("Shed", "home")))
        assertEquals(listOf("Garden plans", "Alpha"), Proposals.parseLinksText("Garden plans, [[Garden plans]], Alpha"))
        assertEquals("Garden plans, Alpha", Proposals.linksToText(listOf("Garden plans", "Alpha")))
    }
}

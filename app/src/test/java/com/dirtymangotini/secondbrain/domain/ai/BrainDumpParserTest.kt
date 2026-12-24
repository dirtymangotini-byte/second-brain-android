package com.dirtymangotini.secondbrain.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BrainDumpParserTest {

    @Test
    fun parsesProposalsWithTasksTagsAndOnlyExistingLinks() {
        val raw = """
            ```json
            {"notes":[
              {"title":"Garden plans","body":"Buy seeds for the beds.",
               "tasks":[{"text":"Buy seeds","dueDate":"2026-12-31"},{"text":"Call Sam","dueDate":"not-a-date"}],
               "tags":["Garden","garden"," home "],
               "links":["Garden plans","Other note","Missing note"]},
              {"title":"","body":"No title here"}
            ]}
            ```
        """.trimIndent()
        val proposals = BrainDumpParser.parse(raw, listOf("Garden plans", "Other note"))
        assertEquals(2, proposals.size)
        val first = proposals[0]
        assertEquals("Garden plans", first.title)
        assertEquals("Buy seeds for the beds.", first.body)
        assertEquals(
            listOf(ProposedTask("Buy seeds", "2026-12-31"), ProposedTask("Call Sam", null)),
            first.tasks
        )
        assertEquals(listOf("Garden", "home"), first.tags)
        assertEquals(listOf("Other note"), first.links)
        assertEquals("Untitled idea", proposals[1].title)
        assertEquals("No title here", proposals[1].body)
    }

    @Test
    fun acceptsTopLevelArrayAndCapsTitleLength() {
        val longTitle = "A".repeat(200)
        val raw = """[{"title":"$longTitle","body":"Text","tasks":[],"tags":[],"links":[]}]"""
        val proposals = BrainDumpParser.parse(raw, emptyList())
        assertEquals(1, proposals.size)
        assertEquals(120, proposals.single().title.length)
    }

    @Test
    fun malformedOrEmptyReplyThrowsPlainMessage() {
        val malformed = assertThrows(BrainDumpParseException::class.java) {
            BrainDumpParser.parse("I could not do that.", emptyList())
        }
        assertTrue(malformed.message!!.contains("not valid note data"))

        val empty = assertThrows(BrainDumpParseException::class.java) {
            BrainDumpParser.parse("""{"notes":[]}""", emptyList())
        }
        assertTrue(empty.message!!.contains("no note proposals"))

        val emptyArray = assertThrows(BrainDumpParseException::class.java) {
            BrainDumpParser.parse("""{"notes":"not an array"}""", emptyList())
        }
        assertTrue(emptyArray.message!!.contains("no note proposals"))
    }

    @Test
    fun promptIncludesTodayExistingTitlesAndBrainDumpTextButNoBodies() {
        val prompt = BrainDumpPrompt.build(
            text = "Call Sam tomorrow about the van",
            existingTitles = listOf("Alpha target note", "Garden plans"),
            today = LocalDate.of(2026, 12, 24)
        )
        assertTrue(prompt.system.contains("2026-12-24"))
        assertTrue(prompt.system.contains("dueDate"))
        assertTrue(prompt.system.contains("links"))
        assertTrue(prompt.user.contains("- Alpha target note"))
        assertTrue(prompt.user.contains("- Garden plans"))
        assertTrue(prompt.user.contains("Call Sam tomorrow about the van"))
        assertFalse(prompt.system.contains("Alpha target note"))
    }

    @Test
    fun localSplitterUsesBlankLinesTasksTagsAndExistingTitlesWithoutNetwork() {
        val existing = listOf("Garden plans", "Alpha target note")
        val text = "Garden plans\nBuy seeds for the beds #garden #home\n" +
            "- [ ] Order compost @due(2026-12-31)\n\n" +
            "Call Sam about [[Alpha target note]]"
        val proposals = BrainDumpLocal.split(text, existing)
        assertEquals(2, proposals.size)

        val first = proposals[0]
        assertEquals("Garden plans", first.title)
        assertTrue(first.body.contains("Buy seeds for the beds"))
        assertFalse(first.body.contains("Order compost"))
        assertEquals(listOf(ProposedTask("Order compost", "2026-12-31")), first.tasks)
        assertEquals(setOf("garden", "home"), first.tags.map { it.lowercase() }.toSet())
        assertFalse(first.links.contains("Garden plans"))

        val second = proposals[1]
        assertEquals("Call Sam about [[Alpha target note]]", second.title)
        assertEquals(listOf("Alpha target note"), second.links)
        assertTrue(BrainDumpLocal.split("   \n\n  ", existing).isEmpty())
    }
}

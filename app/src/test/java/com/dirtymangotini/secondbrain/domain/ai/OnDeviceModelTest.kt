package com.dirtymangotini.secondbrain.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OnDeviceModelTest {

    private val model = BuiltInOnDeviceModel()
    private val candidates = listOf(
        NoteCandidate(1L, "Garden plans for spring onions", "Plant onions in bed 2. Buy seeds for the vegetable patch.", listOf("garden"), 100L),
        NoteCandidate(2L, "Tools", "Need a new rake for the shed.", listOf("shed"), 50L)
    )

    @Test
    fun splitBrainDumpUsesLocalTitlesTasksTagsAndLinks() {
        val proposals = model.splitBrainDump(
            "Garden plans\nBuy seeds for the beds #garden\n- [ ] Order onions @due(2027-03-01)\nSee [[Tools]]\n\nTools\nNeed a new rake #shed",
            listOf("Tools"),
            LocalDate.of(2026, 12, 24)
        )
        assertEquals(2, proposals.size)
        val first = proposals.first()
        assertEquals("Garden plans", first.title)
        assertTrue(first.tags.contains("garden"))
        assertTrue(first.tasks.any { it.text == "Order onions" && it.dueDate == "2027-03-01" })
        assertTrue(first.links.contains("Tools"))
        assertEquals("Tools", proposals[1].title)
        assertTrue(proposals[1].tags.contains("shed"))
    }

    @Test
    fun answerQuotesMatchingLinesAndReturnsRealSources() {
        val pack = ContextPacker.build("Where do onions go?", listOf(1L, 2L), candidates, 2000)
        val result = model.answer("Where do onions go?", pack) as RetrievalResult.Answered
        assertFalse(result.answer.notCovered)
        assertTrue(result.answer.answer.contains("onions", ignoreCase = true))
        assertTrue(result.answer.answer.contains("[S1]"))
        assertTrue(result.answer.sources.any { it.noteId == 1L && it.title == "Garden plans for spring onions" })
    }

    @Test
    fun questionNotInTheNotesIsPlainNotCoveredWithNoSources() {
        val pack = ContextPacker.build("What is my blood type?", listOf(1L), candidates, 2000)
        val result = model.answer("What is my blood type?", pack) as RetrievalResult.Answered
        assertTrue(result.answer.notCovered)
        assertEquals(RetrievalEngine.NOT_COVERED_TEXT, result.answer.answer)
        assertTrue(result.answer.sources.isEmpty())
    }

    @Test
    fun emptyPackIsNotCoveredAndNeverInventsAnAnswer() {
        val pack = ContextPacker.build("Where do onions go?", emptyList(), candidates, 1000)
        val result = model.answer("Where do onions go?", pack) as RetrievalResult.Answered
        assertTrue(result.answer.notCovered)
        assertTrue(result.answer.sources.isEmpty())
        assertEquals(RetrievalEngine.NOT_COVERED_TEXT, result.answer.answer)
    }
}

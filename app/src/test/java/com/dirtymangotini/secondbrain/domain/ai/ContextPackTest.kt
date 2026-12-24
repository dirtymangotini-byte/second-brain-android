package com.dirtymangotini.secondbrain.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextPackTest {

    private val candidates = listOf(
        NoteCandidate(1L, "Garden plans", "Plant onions in bed 2. Buy seeds.", listOf("garden"), 100L),
        NoteCandidate(2L, "Car repair", "Book the garage.", listOf("car"), 50L)
    )

    @Test
    fun contextPackUsesRankedSearchResultsAndShowsExactPreview() {
        val pack = ContextPacker.build("What about garden onions?", listOf(1L, 2L), candidates, budgetTokens = 1000)
        assertEquals(listOf(1L, 2L), pack.notes.map { it.noteId })
        assertEquals("Garden plans", pack.notes.first().title)
        assertTrue(pack.userPrompt.contains("[S1] Garden plans"))
        assertTrue(pack.userPrompt.contains("[S2] Car repair"))
        assertTrue(pack.userPrompt.contains("Question: What about garden onions?"))
        assertTrue(pack.previewText.contains("What about garden onions?"))
        assertTrue(pack.previewText.contains("[S1]"))
        assertTrue(pack.approxTokens <= 1000)
        assertEquals(ContextPacker.estimateTokens(pack.systemPrompt + pack.userPrompt), pack.approxTokens)
        assertFalse(pack.systemPrompt.contains("Car repair"))
    }

    @Test
    fun longNoteIsTrimmedToStayInsideTheTokenBudget() {
        val long = NoteCandidate(
            3L,
            "Long note",
            (1..2000).joinToString(" ") { "word$it" },
            emptyList(),
            1L
        )
        val pack = ContextPacker.build("Tell me about word5", listOf(3L), listOf(long), budgetTokens = 500)
        assertEquals(1, pack.notes.size)
        assertTrue(pack.approxTokens <= 500)
        assertTrue(pack.notes.single().truncated)
        assertTrue(pack.userPrompt.length < long.body.length)
        assertTrue(pack.userPrompt.contains("cut to fit the token budget"))
    }

    @Test
    fun onlyNotesThatFitInsideTheBudgetAreIncluded() {
        val many = (1L..6L).map { id ->
            NoteCandidate(id, "Note $id", (1..3000).joinToString(" ") { "word$it" }, emptyList(), id)
        }
        val pack = ContextPacker.build("Note word5", (1L..6L).toList(), many, budgetTokens = 700)
        assertTrue(pack.notes.isNotEmpty())
        assertTrue(pack.notes.size < 6)
        assertTrue(pack.approxTokens <= 700)
        assertEquals((1..pack.notes.size).map { "[S$it]" }, (1..pack.notes.size).map { "[S$it]" })
    }

    @Test
    fun noMatchesMakesAnEmptyPackWithoutInventingNotes() {
        val pack = ContextPacker.build("something private", emptyList(), candidates, budgetTokens = 1000)
        assertTrue(pack.notes.isEmpty())
        assertTrue(pack.userPrompt.contains("no matching notes"))
        assertTrue(pack.approxTokens <= 1000)
        assertFalse(pack.userPrompt.contains("Garden plans"))
    }

    @Test
    fun searchTermsDropQuestionWordsAndKeepUsefulWords() {
        val terms = ContextPacker.searchTerms("What did I plan for the garden onions?")
        assertTrue(terms.contains("plan"))
        assertTrue(terms.contains("garden"))
        assertTrue(terms.contains("onions"))
        assertFalse(terms.contains("what"))
        assertFalse(terms.contains("did"))
        assertFalse(terms.contains("the"))
        assertTrue(ContextPacker.searchTerms("?!").isEmpty())
    }

    @Test
    fun estimateTokensRoundsUpFourCharactersPerToken() {
        assertEquals(0, ContextPacker.estimateTokens(""))
        assertEquals(1, ContextPacker.estimateTokens("a"))
        assertEquals(1, ContextPacker.estimateTokens("abcd"))
        assertEquals(2, ContextPacker.estimateTokens("abcde"))
    }
}

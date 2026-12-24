package com.dirtymangotini.secondbrain.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryTest {

    @Test
    fun tokensAreLowercaseUniqueAndLimited() {
        assertEquals(listOf("morden", "house", "2026"), SearchQuery.tokens("Morden, house! morden 2026"))
        assertTrue(SearchQuery.tokens(" ... !!! ").isEmpty())
        assertNull(SearchQuery.ftsMatch(" ... "))
    }

    @Test
    fun ftsMatchRequiresEveryWordAndUsesPrefixes() {
        assertEquals("morden* house*", SearchQuery.ftsMatch("Morden house"))
        assertEquals("morden*", SearchQuery.ftsMatch("  Morden  "))
    }

    @Test
    fun snippetShowsTextAroundTheFirstMatch() {
        val body = "A long note about many things. ".repeat(10) + " The Morden house needs a new roof. " + "More words. ".repeat(10)
        val snippet = SearchQuery.snippet(body, emptyList(), "morden")
        assertTrue(snippet.contains("Morden house"))
        assertTrue(snippet.startsWith("…"))
        assertTrue(snippet.endsWith("…"))
    }

    @Test
    fun snippetFallsBackToTagsWhenTheBodyIsEmpty() {
        assertEquals("Home, moving", SearchQuery.snippet("   ", listOf("Home", "moving"), "moving"))
    }

    @Test
    fun highlightRangesFindEveryOccurrence() {
        val ranges = SearchQuery.highlightRanges("morden house, Morden road", "morden")
        assertEquals(listOf(0 until 6, 14 until 20), ranges)
        assertTrue(SearchQuery.highlightRanges("nothing here", "morden").isEmpty())
        assertTrue(SearchQuery.highlightRanges("anything", "  ").isEmpty())
    }
}

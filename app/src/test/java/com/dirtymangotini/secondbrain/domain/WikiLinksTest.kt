package com.dirtymangotini.secondbrain.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WikiLinksTest {

    @Test
    fun parseFindsUniqueLabelsInOrderAndIgnoresEmptyOrBrokenOnes() {
        val body = "See [[Target note]], then [[target note]] and [[Another]].\n" +
            "Empty [[]] and [[   ]] are ignored. Across [[line\nbreak]] no. [[Final note]]."
        assertEquals(listOf("Target note", "target note", "Another", "Final note"), WikiLinks.parse(body))
    }

    @Test
    fun normalizeAndCleanCollapseSpacesAndIgnoreCase() {
        assertEquals("my note", WikiLinks.normalizeTitle("  My   Note  "))
        assertEquals("My Note", WikiLinks.cleanLabel("  My   Note  "))
        assertEquals("", WikiLinks.normalizeTitle("   "))
    }

    @Test
    fun openQueryFindsOnlyAnUnclosedLinkAtTheCursor() {
        val text = "See [[Al"
        val open = WikiLinks.openQuery(text, text.length)
        assertNotNull(open)
        assertEquals(4, open!!.start)
        assertEquals(text.length, open.end)
        assertEquals("Al", open.query)

        assertEquals("", WikiLinks.openQuery("[[", 2)?.query)
        assertEquals("two words", WikiLinks.openQuery("A [[two words", 13)?.query)
        assertNull(WikiLinks.openQuery("See [[Alpha]] more", 16))
        assertNull(WikiLinks.openQuery("No brackets here", 16))
        assertNull(WikiLinks.openQuery("See [[Alpha\nmore", 15))
        assertNull(WikiLinks.openQuery("[[outer [inner", 13))
        assertNull(WikiLinks.openQuery("See [[Al", 0))
    }

    @Test
    fun completeReplacesTheOpenQueryAndPlacesTheCursorAfterTheLink() {
        val text = "See [[Al and more"
        val completed = WikiLinks.complete(text, 8, "Alpha target note")
        assertNotNull(completed)
        assertEquals("See [[Alpha target note]] and more", completed!!.text)
        assertEquals("See [[Alpha target note]]".length, completed.cursor)
        assertNull(WikiLinks.complete("No open link", 12, "Alpha"))
        assertNull(WikiLinks.complete("See [[Al", 8, "   "))
    }

    @Test
    fun completeKeepsTextAfterTheCursor() {
        val completed = WikiLinks.complete("One [[Be two", 8, "Beta target")!!
        assertEquals("One [[Beta target]] two", completed.text)
        assertEquals("One [[Beta target]]".length, completed.cursor)
    }

    @Test
    fun suggestionsPutPrefixMatchesFirstAndLeaveOutTheCurrentNote() {
        val titles = listOf(
            "Alpha target note",
            "Beta target note",
            "My Alpha note",
            "alpha target note",
            "Unrelated",
            "   "
        )
        val result = WikiLinks.suggestions("al", titles, excludeTitle = "Unrelated")
        assertEquals(listOf("Alpha target note", "My Alpha note"), result)
    }

    @Test
    fun suggestionsExcludeTheOpenNoteAndLimitResults() {
        val titles = listOf("Source note", "Alpha one", "Alpha two", "Alpha three", "Alpha four")
        assertEquals(
            // Same prefix rank, so they sort by title.
            listOf("Alpha four", "Alpha one", "Alpha three", "Alpha two"),
            WikiLinks.suggestions("alpha", titles, excludeTitle = "Source note", limit = 10)
        )
        val limited = WikiLinks.suggestions("", titles, excludeTitle = "Source note", limit = 2)
        assertEquals(2, limited.size)
        assertTrue(limited.none { it == "Source note" })
    }
}

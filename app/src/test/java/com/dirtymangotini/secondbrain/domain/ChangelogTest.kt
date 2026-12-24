package com.dirtymangotini.secondbrain.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChangelogTest {

    @Test
    fun parserReadsVersionsNewestFirstAndMarksCurrent() {
        val entries = ChangelogParser.parse(
            """
            # Changelog

            ## 0.4.0 — current
            - New thing.
            - Another thing.

            ## 0.3.0
            - Older thing.

            ## 0.2.0
            - Even older.
            """.trimIndent()
        )
        assertEquals(listOf("0.4.0", "0.3.0", "0.2.0"), entries.map { it.version })
        assertTrue(entries.first().markedCurrent)
        assertFalse(entries[1].markedCurrent)
        assertTrue(entries.first().body.contains("New thing."))
        assertTrue(entries[1].body.contains("Older thing."))
    }

    @Test
    fun rootChangelogIsTheSingleSourceWithAllVersionsBackTo010() {
        val candidates = listOf(File("../CHANGELOG.md"), File("CHANGELOG.md"))
        val file = candidates.firstOrNull { it.isFile }
        assertTrue("CHANGELOG.md must exist at the repo root", file != null)
        val entries = ChangelogParser.parse(file!!.readText())
        assertEquals(listOf("0.4.0", "0.3.0", "0.2.0", "0.1.0"), entries.map { it.version })
        assertTrue(entries.first().markedCurrent)
        assertTrue(entries.all { it.body.isNotBlank() })
        val current = entries.first()
        assertTrue(current.body.contains("Meaning search"))
        assertTrue(current.body.contains("on-device model", ignoreCase = true))
        assertTrue(current.body.contains("Review screen", ignoreCase = true))
        assertTrue(current.body.contains("What's new", ignoreCase = true))
    }
}

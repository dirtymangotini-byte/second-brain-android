package com.dirtymangotini.secondbrain.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class ExportCodecTest {

    private val notes = listOf(
        BackupNote(
            id = 1,
            title = "Morden house / plan?",
            body = "Move in May.\n- [ ] Call Sam @due(2026-12-31)",
            tags = listOf("Home", "moving"),
            createdAt = 1_700_000_000_000,
            updatedAt = 1_700_000_100_000,
            inInbox = true,
            pinned = true,
            archived = false,
            dailyDate = null
        ),
        BackupNote(
            id = 2,
            title = "Morden house / plan?",
            body = "Second note with the same title.",
            tags = emptyList(),
            createdAt = 1_700_000_200_000,
            updatedAt = 1_700_000_300_000,
            inInbox = false,
            pinned = false,
            archived = true,
            dailyDate = "2026-12-24"
        )
    )

    private fun unzip(bytes: ByteArray): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                out[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        return out
    }

    @Test
    fun markdownZipHasOneReadableMarkdownFilePerNoteWithUniqueNames() {
        val entries = unzip(ExportCodec.markdownZip(notes))
        assertEquals(2, entries.size)
        val names = entries.keys.toList()
        assertTrue(names[0].endsWith(".md"))
        assertTrue(names[1].endsWith(".md"))
        assertTrue(names[0] != names[1])
        val first = entries.values.first()
        assertTrue(first.startsWith("---\n"))
        assertTrue(first.contains("title: \"Morden house / plan?\""))
        assertTrue(first.contains("tags: [\"Home\", \"moving\"]"))
        assertTrue(first.contains("in_inbox: true"))
        assertTrue(first.contains("- [ ] Call Sam @due(2026-12-31)"))
        val second = entries.values.last()
        assertTrue(second.contains("archived: true"))
        assertTrue(second.contains("daily_date: 2026-12-24"))
    }

    @Test
    fun textZipHasPlainTextFilesWithHeaderAndBody() {
        val entries = unzip(ExportCodec.textZip(notes))
        assertEquals(2, entries.size)
        assertTrue(entries.keys.all { it.endsWith(".txt") })
        val first = entries.values.first()
        assertTrue(first.contains("Title: Morden house / plan?"))
        assertTrue(first.contains("Tags: Home, moving"))
        assertTrue(first.contains("Inbox: yes"))
        assertTrue(first.contains("Move in May."))
        val second = entries.values.last()
        assertTrue(second.contains("Archived: yes"))
        assertTrue(second.contains("Daily note date: 2026-12-24"))
    }

    @Test
    fun emptyExportIsStillAValidEmptyZip() {
        assertTrue(ExportCodec.markdownZip(emptyList()).isNotEmpty())
        assertTrue(unzip(ExportCodec.textZip(emptyList())).isEmpty())
    }
}

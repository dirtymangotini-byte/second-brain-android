package com.dirtymangotini.secondbrain.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class BackupCodecTest {

    private fun note(
        id: Long = 1,
        title: String = "Morden house",
        body: String = "Notes\n- [ ] Call Sam @due(2026-12-31)\n- [x] Measure the hall",
        tags: List<String> = listOf("Home", "home", "  moving  "),
        inInbox: Boolean = true,
        pinned: Boolean = true,
        archived: Boolean = false,
        dailyDate: String? = null
    ) = BackupNote(
        id = id,
        title = title,
        body = body,
        tags = tags,
        createdAt = 1_700_000_000_000,
        updatedAt = 1_700_000_100_000,
        inInbox = inInbox,
        pinned = pinned,
        archived = archived,
        dailyDate = dailyDate
    )

    @Test
    fun roundTripKeepsAllFieldsAndNormalisesTags() {
        val raw = BackupCodec.encode(listOf(note(dailyDate = "2026-12-24")), "0.1.0", Instant.parse("2026-12-24T10:00:00Z"))
        val file = BackupCodec.decode(raw)
        assertEquals(1, file.schemaVersion)
        assertEquals("Second Brain", file.app)
        assertEquals("0.1.0", file.appVersion)
        assertEquals("2026-12-24T10:00:00Z", file.exportedAt)
        val restored = file.notes.single()
        assertEquals("Morden house", restored.title)
        assertEquals(listOf("Home", "moving"), restored.tags)
        assertEquals("2026-12-24", restored.dailyDate)
        assertTrue(restored.inInbox)
        assertTrue(restored.pinned)
        assertFalse(restored.archived)
    }

    @Test
    fun previewCountsNotesTagsInboxArchiveAndOpenTasks() {
        val file = BackupFile(
            schemaVersion = 1,
            app = "Second Brain",
            appVersion = "0.1.0",
            exportedAt = "2026-12-24T10:00:00Z",
            notes = listOf(
                note(id = 1),
                note(id = 2, title = "Old plan", body = "No tasks", tags = listOf("home", "old"), inInbox = false, archived = true)
            )
        )
        val preview = BackupCodec.preview(file)
        assertEquals(2, preview.noteCount)
        assertEquals(3, preview.tagCount)
        assertEquals(1, preview.inboxCount)
        assertEquals(1, preview.archivedCount)
        assertEquals(1, preview.openTaskCount)
    }

    @Test
    fun decodeRejectsDamagedOrForeignFiles() {
        val good = BackupCodec.encode(listOf(note()), "0.1.0")
        assertTrue(runCatching { BackupCodec.decode("{not json") }.isFailure)
        assertTrue(runCatching { BackupCodec.decode(good.replace("\"Second Brain\"", "\"Other App\"")) }.isFailure)
        assertTrue(runCatching { BackupCodec.decode(good.replace("\"schemaVersion\": 1", "\"schemaVersion\": 99")) }.isFailure)
        assertTrue(runCatching { BackupCodec.decode(good.replace("\"title\": \"Morden house\"", "\"title\": \"   \"")) }.isFailure)
        assertTrue(runCatching { BackupCodec.decode(good.replace("\"dailyDate\": null", "\"dailyDate\": \"2026-02-30\"")) }.isFailure)
        assertTrue(
            runCatching {
                BackupCodec.decode(
                    BackupCodec.encode(listOf(note(id = 1), note(id = 1)), "0.1.0")
                )
            }.isFailure
        )
        assertNull(runCatching { BackupCodec.decode(good.replace("\"notes\"", "\"unknownField\": 1, \"notes\"")) }.getOrNull())
    }
}

package com.dirtymangotini.secondbrain.domain

import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Builds the readable exports: Markdown files or plain-text files inside one zip. */
object ExportCodec {

    private val DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun markdownZip(notes: List<BackupNote>): ByteArray =
        zip(notes, "md") { note -> markdown(note) }

    fun textZip(notes: List<BackupNote>): ByteArray =
        zip(notes, "txt") { note -> plainText(note) }

    private fun zip(
        notes: List<BackupNote>,
        extension: String,
        render: (BackupNote) -> String
    ): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            notes.forEachIndexed { index, note ->
                zip.putNextEntry(ZipEntry(fileName(index, note.title, extension)))
                zip.write(render(note).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    fun markdown(note: BackupNote): String = buildString {
        appendLine("---")
        appendLine("title: \"${yaml(note.title)}\"")
        appendLine("tags: [${note.tags.joinToString(", ") { "\"${yaml(it)}\"" }}]")
        appendLine("in_inbox: ${note.inInbox}")
        appendLine("pinned: ${note.pinned}")
        appendLine("archived: ${note.archived}")
        note.dailyDate?.let { appendLine("daily_date: $it") }
        appendLine("created: ${Instant.ofEpochMilli(note.createdAt)}")
        appendLine("updated: ${Instant.ofEpochMilli(note.updatedAt)}")
        appendLine("---")
        appendLine()
        append(note.body.trimEnd())
        appendLine()
    }

    fun plainText(note: BackupNote): String = buildString {
        appendLine("Title: ${note.title}")
        appendLine("Tags: ${note.tags.joinToString(", ")}")
        appendLine("Inbox: ${if (note.inInbox) "yes" else "no"}")
        appendLine("Pinned: ${if (note.pinned) "yes" else "no"}")
        appendLine("Archived: ${if (note.archived) "yes" else "no"}")
        note.dailyDate?.let { appendLine("Daily note date: $it") }
        appendLine("Created: ${localTime(note.createdAt)}")
        appendLine("Updated: ${localTime(note.updatedAt)}")
        appendLine()
        appendLine(note.body)
    }

    private fun localTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DATE_TIME)

    private fun yaml(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ")

    private fun fileName(index: Int, title: String, extension: String): String {
        val slug = title.lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}]+"""), "-")
            .trim('-')
            .take(48)
            .ifBlank { "note" }
        return "%03d-%s.%s".format(Locale.ROOT, index + 1, slug, extension)
    }
}

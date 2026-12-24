package com.dirtymangotini.secondbrain.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate

/** A resolved wiki link in a backup. [targetNoteId] keeps the link working after a rename. */
@Serializable
data class BackupLink(
    val targetNoteId: Long,
    val targetTitle: String
)

/** One note in a versioned JSON backup. Tasks are derived from [body]. */
@Serializable
data class BackupNote(
    val id: Long,
    val title: String,
    val body: String,
    val tags: List<String>,
    val createdAt: Long,
    val updatedAt: Long,
    val inInbox: Boolean,
    val pinned: Boolean,
    val archived: Boolean,
    val dailyDate: String?,
    val links: List<BackupLink> = emptyList()
)

@Serializable
data class BackupFile(
    val schemaVersion: Int,
    val app: String,
    val appVersion: String,
    val exportedAt: String,
    val notes: List<BackupNote>
)

data class RestorePreview(
    val noteCount: Int,
    val tagCount: Int,
    val inboxCount: Int,
    val archivedCount: Int,
    val openTaskCount: Int
)

/** Encodes and checks the JSON backup. Pure JVM code, covered by unit tests. */
object BackupCodec {

    const val SCHEMA_VERSION = 1
    const val APP_NAME = "Second Brain"

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = false
        isLenient = false
    }

    fun encode(
        notes: List<BackupNote>,
        appVersion: String,
        now: Instant = Instant.now()
    ): String = json.encodeToString(
        BackupFile(
            schemaVersion = SCHEMA_VERSION,
            app = APP_NAME,
            appVersion = appVersion,
            exportedAt = now.toString(),
            notes = notes
        )
    )

    /**
     * Reads and checks a backup. Throws [IllegalArgumentException] with a plain message when
     * the file is not a Second Brain backup or is damaged.
     */
    fun decode(raw: String): BackupFile {
        val file = try {
            json.decodeFromString<BackupFile>(raw)
        } catch (e: Exception) {
            throw IllegalArgumentException("This is not a valid Second Brain backup.", e)
        }
        require(file.app == APP_NAME) { "This is not a Second Brain backup." }
        require(file.schemaVersion == SCHEMA_VERSION) {
            "This backup uses format ${file.schemaVersion}. This version of Second Brain reads format $SCHEMA_VERSION."
        }
        require(file.notes.map { it.id }.distinct().size == file.notes.size) {
            "The backup has duplicate note IDs."
        }
        val clean = file.notes.map { note ->
            require(note.id > 0) { "The backup has a note with an invalid ID." }
            require(note.title.isNotBlank()) { "The backup has a note with no title." }
            require(note.createdAt >= 0 && note.updatedAt >= 0) { "The backup has a note with an invalid date." }
            val daily = note.dailyDate?.let { value ->
                runCatching { LocalDate.parse(value).toString() }.getOrElse {
                    throw IllegalArgumentException("The backup has a note with an invalid daily date.")
                }
            }
            val links = note.links.map { link ->
                require(link.targetNoteId > 0) { "The backup has a link with an invalid target." }
                val label = link.targetTitle.trim()
                require(label.isNotEmpty()) { "The backup has a link with no label." }
                link.copy(targetTitle = label)
            }.distinctBy { it.targetTitle.lowercase() }
            note.copy(
                title = note.title.trim(),
                tags = normalizeTags(note.tags),
                dailyDate = daily,
                links = links
            )
        }
        return file.copy(notes = clean)
    }

    fun preview(file: BackupFile): RestorePreview = RestorePreview(
        noteCount = file.notes.size,
        tagCount = file.notes.flatMap { it.tags }.distinctBy { it.lowercase() }.size,
        inboxCount = file.notes.count { it.inInbox },
        archivedCount = file.notes.count { it.archived },
        openTaskCount = file.notes.sumOf { note -> TaskParser.parse(note.body).count { !it.done } }
    )
}

/** Trims tags, drops blanks and removes case-only duplicates while keeping the first spelling. */
fun normalizeTags(raw: List<String>): List<String> =
    raw.asSequence()
        .map { it.trim().removePrefix("#").trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(30)
        .toList()

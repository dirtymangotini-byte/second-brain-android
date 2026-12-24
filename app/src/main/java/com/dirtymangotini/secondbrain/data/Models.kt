package com.dirtymangotini.secondbrain.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val createdAt: Long,
    val updatedAt: Long,
    val inInbox: Boolean,
    val pinned: Boolean,
    val archived: Boolean,
    val dailyDate: String? = null
)

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey val name: String,
    val createdAt: Long
)

@Entity(
    tableName = "note_tags",
    primaryKeys = ["noteId", "tagName"],
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["name"],
            childColumns = ["tagName"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("tagName")]
)
data class NoteTagEntity(
    val noteId: Long,
    val tagName: String
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("noteId")]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val noteId: Long,
    val lineIndex: Int,
    val text: String,
    val dueDate: String?,
    val done: Boolean
)

/**
 * A standalone FTS4 index. rowid is the note ID. It holds title, body and tags so one
 * search covers all three. The repository keeps it in step with every note save.
 */
@Fts4(tokenizer = "unicode61")
@Entity(tableName = "notes_fts")
data class NoteFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Long,
    val title: String,
    val body: String,
    val tags: String
)

data class NoteWithTags(
    @Embedded val note: NoteEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "name",
        associateBy = Junction(
            value = NoteTagEntity::class,
            parentColumn = "noteId",
            entityColumn = "tagName"
        )
    )
    val tags: List<TagEntity>
)

data class TaskRow(
    @Embedded val task: TaskEntity,
    @ColumnInfo(name = "noteTitle") val noteTitle: String,
    @ColumnInfo(name = "noteInInbox") val noteInInbox: Boolean
)

data class FtsHit(
    @ColumnInfo(name = "noteId") val noteId: Long
)

data class SearchHit(
    val noteId: Long,
    val title: String,
    val snippet: String,
    val tags: List<String>,
    val inInbox: Boolean,
    val archived: Boolean,
    val pinned: Boolean,
    val updatedAt: Long,
    /** Meaning similarity score for meaning search; null for a keyword hit. */
    val score: Float? = null
)

/**
 * One `[[label]]` found in a note body. [targetNoteId] is the stable link to the target;
 * it is null while the target note does not exist yet. [targetTitle] is the label as typed.
 */
@Entity(
    tableName = "note_links",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceNoteId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["targetNoteId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("sourceNoteId"), Index("targetNoteId"), Index("targetTitle")]
)
data class NoteLinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceNoteId: Long,
    val targetNoteId: Long? = null,
    val targetTitle: String
)

/** A link with the current title of its target, so a rename shows the new name. */
data class NoteLinkRow(
    @ColumnInfo(name = "sourceNoteId") val sourceNoteId: Long,
    @ColumnInfo(name = "targetNoteId") val targetNoteId: Long?,
    @ColumnInfo(name = "targetTitle") val targetTitle: String,
    @ColumnInfo(name = "currentTitle") val currentTitle: String?,
    @ColumnInfo(name = "currentArchived") val currentArchived: Boolean?
)

/**
 * One note's meaning vector, built on the phone by the bundled embedding model.
 * [contentHash] covers the model ID and the note text, so an edited note is indexed
 * again. This table is private, local and is not part of exports or backups.
 */
@Entity(
    tableName = "note_embeddings",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class NoteEmbeddingEntity(
    @PrimaryKey val noteId: Long,
    val modelId: String,
    val contentHash: String,
    val dimensions: Int,
    val vector: ByteArray,
    val updatedAt: Long
)

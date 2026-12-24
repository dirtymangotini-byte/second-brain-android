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
    val updatedAt: Long
)

package com.dirtymangotini.secondbrain.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    @Transaction
    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC")
    fun observeNotes(): Flow<List<NoteWithTags>>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getNote(id: Long): NoteWithTags?

    @Transaction
    @Query("SELECT * FROM notes")
    suspend fun getAllNotes(): List<NoteWithTags>

    @Transaction
    @Query("SELECT * FROM notes WHERE dailyDate = :date LIMIT 1")
    suspend fun findDailyNote(date: String): NoteWithTags?

    @Query(
        "SELECT t.*, n.title AS noteTitle, n.inInbox AS noteInInbox " +
            "FROM tasks t JOIN notes n ON n.id = t.noteId " +
            "WHERE n.archived = 0 AND t.done = 0 " +
            "ORDER BY CASE WHEN t.dueDate IS NULL THEN 1 ELSE 0 END, t.dueDate ASC, t.lineIndex ASC"
    )
    fun observeOpenTasks(): Flow<List<TaskRow>>

    @Insert
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreNote(note: NoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNoteTags(rows: List<NoteTagEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(rows: List<TaskEntity>)

    @Query("DELETE FROM note_tags WHERE noteId = :noteId")
    suspend fun deleteNoteTags(noteId: Long)

    @Query("DELETE FROM tasks WHERE noteId = :noteId")
    suspend fun deleteTasks(noteId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFts(row: NoteFtsEntity)

    // FTS4 MATCH needs the table name on the left, not a column.
    @Query("SELECT rowid AS noteId FROM notes_fts WHERE notes_fts MATCH :match LIMIT 100")
    suspend fun searchFts(match: String): List<FtsHit>

    @Query("DELETE FROM notes_fts")
    suspend fun clearFts()

    // ---------------------------------------------------------------- Wiki links

    @Query("SELECT * FROM note_links WHERE sourceNoteId = :noteId ORDER BY id ASC")
    suspend fun getLinksForSource(noteId: Long): List<NoteLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(rows: List<NoteLinkEntity>)

    @Query("DELETE FROM note_links WHERE sourceNoteId = :noteId")
    suspend fun deleteLinksForSource(noteId: Long)

    @Query("SELECT id FROM notes WHERE lower(title) = lower(:title) ORDER BY updatedAt DESC LIMIT 1")
    suspend fun findNoteIdByTitle(title: String): Long?

    /** Fills pending links that were waiting for a note with this title. */
    @Query("UPDATE note_links SET targetNoteId = :noteId WHERE targetNoteId IS NULL AND lower(targetTitle) = lower(:title) AND sourceNoteId != :noteId")
    suspend fun resolveLinksForTitle(noteId: Long, title: String)

    @Query(
        "SELECT l.sourceNoteId AS sourceNoteId, l.targetNoteId AS targetNoteId, " +
            "l.targetTitle AS targetTitle, n.title AS currentTitle, n.archived AS currentArchived " +
            "FROM note_links l LEFT JOIN notes n ON n.id = l.targetNoteId ORDER BY l.id ASC"
    )
    fun observeLinks(): Flow<List<NoteLinkRow>>

    @Query("DELETE FROM note_links")
    suspend fun clearLinks()

    @Query("DELETE FROM note_tags")
    suspend fun clearNoteTags()

    @Query("DELETE FROM tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM tags")
    suspend fun clearTags()

    @Query("DELETE FROM notes")
    suspend fun clearNotes()

    // ---------------------------------------------------------------- Meaning index (on phone)

    @Query("SELECT * FROM note_embeddings")
    suspend fun getAllEmbeddings(): List<NoteEmbeddingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmbedding(row: NoteEmbeddingEntity)

    @Query("DELETE FROM note_embeddings WHERE noteId = :noteId")
    suspend fun deleteEmbedding(noteId: Long)

    @Query("DELETE FROM note_embeddings")
    suspend fun clearEmbeddings()
}

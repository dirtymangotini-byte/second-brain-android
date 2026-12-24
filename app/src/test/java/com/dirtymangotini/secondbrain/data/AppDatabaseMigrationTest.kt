package com.dirtymangotini.secondbrain.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Real migration test. Creates a version 2 database from the exported P3 schema, inserts a
 * P3 note and its search row, then runs MIGRATION_2_3 and validates the version 3 schema.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java.canonicalName,
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migration2To3KeepsNotesAndAddsEmptyMeaningIndex() {
        val dbName = "migration-2-3-test.db"
        helper.createDatabase(dbName, 2).use { db ->
            db.execSQL(
                "INSERT INTO notes (id, title, body, createdAt, updatedAt, inInbox, pinned, archived, dailyDate) " +
                    "VALUES (1, 'Old garden note', 'Buy seeds for the beds #garden', 100, 200, 1, 0, 0, NULL)"
            )
            db.execSQL("INSERT INTO tags (name, createdAt) VALUES ('garden', 100)")
            db.execSQL("INSERT INTO note_tags (noteId, tagName) VALUES (1, 'garden')")
            db.execSQL(
                "INSERT INTO tasks (id, noteId, lineIndex, text, dueDate, done) " +
                    "VALUES ('1:1', 1, 1, 'Buy seeds', '2026-12-31', 0)"
            )
            db.execSQL("INSERT INTO notes_fts (rowid, title, body, tags) VALUES (1, 'Old garden note', 'Buy seeds for the beds #garden', 'garden')")
            db.execSQL("INSERT INTO note_links (sourceNoteId, targetNoteId, targetTitle) VALUES (1, NULL, 'Missing note')")
        }

        helper.runMigrationsAndValidate(dbName, 3, true, AppDatabase.MIGRATION_2_3).use { db ->
            db.query("SELECT COUNT(*) FROM notes").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT title, body FROM notes WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Old garden note", cursor.getString(0))
                assertTrue(cursor.getString(1).contains("Buy seeds"))
            }
            db.query("SELECT COUNT(*) FROM tasks").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM note_links").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM note_embeddings").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
            // The new table accepts a row and its foreign key points at the existing note.
            db.execSQL(
                "INSERT INTO note_embeddings (noteId, modelId, contentHash, dimensions, vector, updatedAt) " +
                    "VALUES (1, 'second-brain-semantic-v1', 'hash', 2, X'0000803F00000000', 300)"
            )
            db.query("SELECT COUNT(*) FROM note_embeddings").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        }
    }
}

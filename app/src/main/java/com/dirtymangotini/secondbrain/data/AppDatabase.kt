package com.dirtymangotini.secondbrain.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.dirtymangotini.secondbrain.domain.WikiLinks

@Database(
    entities = [
        NoteEntity::class,
        TagEntity::class,
        NoteTagEntity::class,
        TaskEntity::class,
        NoteFtsEntity::class,
        NoteLinkEntity::class,
        NoteEmbeddingEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** Adds the link table. Links are filled in by [ensureLinksBackfilled] when the database opens. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `note_links` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`sourceNoteId` INTEGER NOT NULL, " +
                        "`targetNoteId` INTEGER, " +
                        "`targetTitle` TEXT NOT NULL, " +
                        "FOREIGN KEY(`sourceNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`targetNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_links_sourceNoteId` ON `note_links` (`sourceNoteId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_links_targetNoteId` ON `note_links` (`targetNoteId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_links_targetTitle` ON `note_links` (`targetTitle`)")
            }
        }

        /** Adds the on-phone meaning index table. Existing notes are indexed in the background. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `note_embeddings` (" +
                        "`noteId` INTEGER NOT NULL, " +
                        "`modelId` TEXT NOT NULL, " +
                        "`contentHash` TEXT NOT NULL, " +
                        "`dimensions` INTEGER NOT NULL, " +
                        "`vector` BLOB NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`noteId`), " +
                        "FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
            }
        }

        /**
         * P1 notes stored links only as `[[name]]` text. When the link table is still empty,
         * scan bodies once and fill it. If the table already has rows it is left alone, so
         * stored target IDs (and links to renamed notes) are never overwritten by a title scan.
         */
        fun ensureLinksBackfilled(db: SupportSQLiteDatabase) {
            try {
                val existing = db.query("SELECT COUNT(*) FROM note_links").use { cursor ->
                    if (cursor.moveToFirst()) cursor.getInt(0) else 0
                }
                if (existing > 0) return
                db.beginTransaction()
                try {
                    val recheck = db.query("SELECT COUNT(*) FROM note_links").use { cursor ->
                        if (cursor.moveToFirst()) cursor.getInt(0) else 0
                    }
                    if (recheck == 0) {
                        val notes = ArrayList<Pair<Long, String>>()
                        val titleToId = HashMap<String, Long>()
                        db.query("SELECT id, title, body FROM notes ORDER BY id ASC").use { cursor ->
                            while (cursor.moveToNext()) {
                                val id = cursor.getLong(0)
                                val title = cursor.getString(1) ?: ""
                                val body = cursor.getString(2) ?: ""
                                notes += id to body
                                val key = WikiLinks.normalizeTitle(title)
                                if (key.isNotEmpty() && !titleToId.containsKey(key)) titleToId[key] = id
                            }
                        }
                        val insert = db.compileStatement(
                            "INSERT INTO note_links (sourceNoteId, targetNoteId, targetTitle) VALUES (?, ?, ?)"
                        )
                        for ((sourceId, body) in notes) {
                            for (label in WikiLinks.parse(body)) {
                                val matchedId = titleToId[WikiLinks.normalizeTitle(label)]
                                // A link to the note itself is ignored, the same as on a normal save.
                                if (matchedId == sourceId) continue
                                val targetId = matchedId
                                insert.clearBindings()
                                insert.bindLong(1, sourceId)
                                if (targetId == null) insert.bindNull(2) else insert.bindLong(2, targetId)
                                insert.bindString(3, label)
                                insert.executeInsert()
                            }
                        }
                        insert.close()
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            } catch (_: Throwable) {
                // A failed backfill must never stop the app from opening. Links rebuild on save.
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "second-brain.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            ensureLinksBackfilled(db)
                        }
                    })
                    .build()
                    .also { instance = it }
            }
    }
}

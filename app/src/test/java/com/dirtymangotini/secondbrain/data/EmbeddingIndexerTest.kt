package com.dirtymangotini.secondbrain.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs the real Room database, repository and background indexer on the JVM. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmbeddingIndexerTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: AppRepository
    private lateinit var indexer: EmbeddingIndexer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = AppRepository(context, db)
        indexer = EmbeddingIndexer(db.appDao(), repo.embeddingModel, batchSize = 2)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun indexBuildsInGradualBatchesAndReportsPartialProgressHonestly() = runBlocking {
        repeat(5) { i -> repo.quickCapture("Note number $i about many different things") }
        assertTrue(indexer.state.value.indexedNotes == 0)

        val first = indexer.indexPendingBatch()
        assertEquals(2, first)
        val partial = indexer.state.value
        assertEquals(5, partial.totalNotes)
        assertEquals(2, partial.indexedNotes)
        assertEquals(3, partial.pendingNotes)
        assertFalse(partial.complete)
        assertTrue(partial.statusText.contains("2 of 5"))
        assertTrue(partial.statusText.contains("not indexed yet"))
        assertTrue(partial.statusText.contains("may miss"))

        val next = indexer.indexPendingBatch()
        assertEquals(2, next)
        assertEquals(4, indexer.state.value.indexedNotes)
        assertFalse(indexer.state.value.complete)

        assertEquals(1, indexer.indexUntilComplete())
        val done = indexer.state.value
        assertEquals(5, done.indexedNotes)
        assertEquals(0, done.pendingNotes)
        assertTrue(done.complete)
        assertTrue(done.statusText.contains("complete"))
        assertTrue(done.statusText.contains("all 5 notes"))
    }

    @Test
    fun meaningSearchFindsNotesWithoutTheQueryWordAndSkipsArchivedUnlessAsked() = runBlocking {
        val gardenId = repo.quickCapture("Buy seeds for the vegetable patch and rake the beds")
        repo.quickCapture("Car repair receipts for the garage")
        val archivedId = repo.quickCapture("Plant flowers in the garden")
        repo.setArchived(archivedId, true)
        indexer.indexUntilComplete()
        assertTrue(indexer.state.value.complete)

        // The query word "gardening" is not in any note, but the meaning matches the garden note.
        val hits = repo.searchByMeaning("gardening", includeArchived = false)
        assertEquals(listOf(gardenId), hits.map { it.noteId })
        assertTrue((hits.single().score ?: 0f) > 0.20f)
        assertTrue(hits.single().score != null)
        assertFalse(hits.any { it.title.contains("Car repair") })

        // Archived notes appear only when the user asks to include them.
        val withArchived = repo.searchByMeaning("gardening", includeArchived = true)
        assertTrue(withArchived.any { it.noteId == archivedId })
        assertTrue(withArchived.any { it.noteId == gardenId })
        assertFalse(withArchived.any { it.noteId == gardenId && it.archived })

        // Keyword search still works exactly as before and does not match the meaning query.
        assertTrue(repo.search("gardening", includeArchived = false).isEmpty())
        assertEquals(1, repo.search("seeds", includeArchived = false).size)
    }

    @Test
    fun editingANoteMarksItUnindexedUntilTheNextBatchAndOldVectorIsNotUsed() = runBlocking {
        val id = repo.quickCapture("Garden plans with seeds and a rake")
        indexer.indexUntilComplete()
        assertEquals(1, repo.searchByMeaning("gardening", false).size)

        repo.saveNote(
            noteId = id,
            title = "Tax paperwork",
            body = "Pay the invoice and check the budget for the tax bill.",
            tags = emptyList(),
            inInbox = true,
            pinned = false,
            archived = false
        )
        // Saving removes the old vector at once, so the old meaning is not used while stale.
        assertTrue(repo.searchByMeaning("gardening", false).isEmpty())
        assertTrue(repo.searchByMeaning("money", false).isEmpty())

        // The next batch indexes the edited note.
        assertEquals(1, indexer.indexPendingBatch())
        assertEquals(1, indexer.state.value.totalNotes)
        assertEquals(1, indexer.state.value.indexedNotes)
        assertTrue(indexer.state.value.complete)
        assertTrue(repo.searchByMeaning("gardening", false).isEmpty())
        assertEquals(1, repo.searchByMeaning("money", false).size)

        // A fresh note adds a pending item until the next batch picks it up.
        val second = repo.quickCapture("Doctor appointment at the clinic")
        indexer.refreshStatus()
        val status = indexer.state.value
        assertEquals(2, status.totalNotes)
        assertTrue(status.pendingNotes >= 1)
        indexer.indexUntilComplete()
        assertTrue(indexer.state.value.complete)
        assertTrue(repo.searchByMeaning("physician", false).any { it.noteId == second })
    }

    @Test
    fun deletedNotesLeaveTheIndexThroughCascade() = runBlocking {
        val id = repo.quickCapture("Garden plans for spring onions")
        indexer.indexUntilComplete()
        assertEquals(1, db.appDao().getAllEmbeddings().size)
        db.openHelper.writableDatabase.execSQL("DELETE FROM notes WHERE id = $id")
        assertEquals(0, db.appDao().getAllEmbeddings().size)
        indexer.indexUntilComplete()
        assertEquals(0, indexer.state.value.totalNotes)
        assertTrue(indexer.state.value.complete)
        assertTrue(indexer.state.value.statusText.contains("no notes"))
    }
}

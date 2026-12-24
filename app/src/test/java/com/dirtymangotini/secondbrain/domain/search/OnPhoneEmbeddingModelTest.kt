package com.dirtymangotini.secondbrain.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class OnPhoneEmbeddingModelTest {

    private val model = OnPhoneEmbeddingModel

    @Test
    fun sameTextGivesSameVectorWithUnitLengthAndStableSize() {
        val a = model.embed("Buy seeds for the garden beds")
        val b = model.embed("Buy seeds for the garden beds")
        assertTrue(a.size == model.dimensions)
        assertEquals(a.size, b.size)
        for (i in a.indices) assertEquals(a[i], b[i], 0.0f)
        var norm = 0f
        for (value in a) norm += value * value
        assertEquals(1f, sqrt(norm), 0.001f)
        assertTrue(model.embed("").all { it == 0f })
    }

    @Test
    fun relatedMeaningScoresHigherThanUnrelatedTextEvenWithNoSharedWords() {
        val query = model.embed("gardening")
        val related = model.embed("Buy seeds for the vegetable patch and rake the beds")
        val unrelated = model.embed("Car repair receipts for the garage")
        val relatedScore = EmbeddingCodec.cosine(query, related)
        val unrelatedScore = EmbeddingCodec.cosine(query, unrelated)
        assertTrue("related=$relatedScore unrelated=$unrelatedScore", relatedScore > 0.30f)
        assertTrue("related=$relatedScore unrelated=$unrelatedScore", relatedScore > unrelatedScore + 0.15f)
        assertTrue(unrelatedScore < 0.20f)
    }

    @Test
    fun healthAndMoneyWordsLandNearTheirMeaningGroups() {
        val doctor = model.embed("doctor appointment")
        val physician = model.embed("Visit the physician at the clinic for a prescription")
        val food = model.embed("Bake a cake for dinner")
        val money = model.embed("pay the invoice and budget the rent")
        val bill = model.embed("The bill is due, check the expense")
        assertTrue(EmbeddingCodec.cosine(doctor, physician) > EmbeddingCodec.cosine(doctor, food))
        assertTrue(EmbeddingCodec.cosine(money, bill) > EmbeddingCodec.cosine(money, food))
    }

    @Test
    fun codecRoundTripsBytesAndCosineHandlesMismatches() {
        val vector = model.embed("Garden plans")
        val bytes = EmbeddingCodec.encode(vector)
        val decoded = EmbeddingCodec.decode(bytes)
        assertEquals(vector.size, decoded.size)
        for (i in vector.indices) assertEquals(vector[i], decoded[i], 0.0f)
        assertEquals(1f, EmbeddingCodec.cosine(vector, decoded), 0.001f)
        assertEquals(0f, EmbeddingCodec.cosine(vector, FloatArray(3)), 0.0f)
        assertEquals(0f, EmbeddingCodec.cosine(FloatArray(0), FloatArray(0)), 0.0f)
        assertTrue(EmbeddingCodec.decode(byteArrayOf(1, 2, 3)).isEmpty())
    }

    @Test
    fun contentHashChangesWithTextAndModel() {
        val a = EmbeddingCodec.contentHash("m1", "Garden plans")
        val b = EmbeddingCodec.contentHash("m1", "Garden plans")
        val c = EmbeddingCodec.contentHash("m1", "Garden plans edited")
        val d = EmbeddingCodec.contentHash("m2", "Garden plans")
        assertEquals(a, b)
        assertFalse(a == c)
        assertFalse(a == d)
        assertEquals(64, a.length)
    }
}

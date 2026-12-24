package com.dirtymangotini.secondbrain.domain.ai

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetrievalEngineTest {

    private val candidates = listOf(
        NoteCandidate(1L, "Garden plans", "Plant onions in bed 2.", emptyList(), 1L),
        NoteCandidate(2L, "Tools", "Buy a rake.", emptyList(), 2L)
    )
    private val pack = ContextPacker.build("Where do onions go?", listOf(1L, 2L), candidates, 2000)
    private val config = AiConfig(
        provider = AiProvider.OPENAI_COMPATIBLE,
        baseUrl = "https://provider.test/v1",
        model = "test-model",
        apiKey = "test-key"
    )

    private class FakeAiClient(var result: AiResult<String>) : AiClient {
        val prompts = ArrayList<AiPrompt>()
        override suspend fun complete(config: AiConfig, prompt: AiPrompt): AiResult<String> {
            prompts += prompt
            return result
        }
    }

    @Test
    fun answerListsOnlyCitedNotesAsSourcesAndSendsThePack() = runBlocking {
        val fake = FakeAiClient(AiResult.Ok("Plant onions in bed 2 [S1].\nSOURCES: S1"))
        val engine = RetrievalEngine(fake)
        val result = engine.answer(config, pack) as RetrievalResult.Answered
        assertFalse(result.answer.notCovered)
        assertEquals("Plant onions in bed 2 [S1].", result.answer.answer)
        assertEquals(listOf(NoteSource(1L, "Garden plans")), result.answer.sources)
        assertEquals(1, fake.prompts.size)
        assertEquals(pack.systemPrompt, fake.prompts.single().system)
        assertTrue(fake.prompts.single().user.contains("Question: Where do onions go?"))
        assertTrue(fake.prompts.single().user.contains("[S1] Garden plans"))
        assertTrue(fake.prompts.single().user.contains("[S1]"))
        assertEquals(pack, result.answer.pack)
    }

    @Test
    fun answerCanCiteTwoNotesAndKeepsTheirOrder() = runBlocking {
        val fake = FakeAiClient(AiResult.Ok("Onions go in bed 2 [S1]. Use a rake [S2].\nSOURCES: S2, S1"))
        val result = RetrievalEngine(fake).answer(config, pack) as RetrievalResult.Answered
        assertEquals(
            listOf(NoteSource(1L, "Garden plans"), NoteSource(2L, "Tools")),
            result.answer.sources
        )
    }

    @Test
    fun notCoveredReplyBecomesPlainRefusalWithNoSources() = runBlocking {
        val fake = FakeAiClient(AiResult.Ok("NOT_COVERED: The notes do not mention onions."))
        val result = RetrievalEngine(fake).answer(config, pack) as RetrievalResult.Answered
        assertTrue(result.answer.notCovered)
        assertEquals("Your notes do not cover this question.", result.answer.answer)
        assertTrue(result.answer.sources.isEmpty())
        assertEquals(1, fake.prompts.size)
    }

    @Test
    fun answerWithoutCitationsIsRejectedAndNeverShown() = runBlocking {
        val fake = FakeAiClient(AiResult.Ok("The garden has onions."))
        val result = RetrievalEngine(fake).answer(config, pack)
        assertTrue(result is RetrievalResult.Error)
        val error = result as RetrievalResult.Error
        assertEquals(AiErrorKind.BAD_RESPONSE, error.kind)
        assertTrue(error.message.contains("did not cite any of your notes"))
    }

    @Test
    fun citationsToMissingNotesOnlyAreRejected() = runBlocking {
        val fake = FakeAiClient(AiResult.Ok("Onions are in bed 9 [S9].\nSOURCES: S9"))
        val result = RetrievalEngine(fake).answer(config, pack)
        assertTrue(result is RetrievalResult.Error)
    }

    @Test
    fun providerErrorIsPassedBackAndNeverBecomesAnAnswer() = runBlocking {
        val providerError = AiResult.Error(
            AiErrorKind.RATE_LIMIT,
            "The provider says you are sending too many requests or the quota is used up. Wait a little and try again."
        )
        val fake = FakeAiClient(providerError)
        val result = RetrievalEngine(fake).answer(config, pack)
        assertTrue(result is RetrievalResult.Error)
        val error = result as RetrievalResult.Error
        assertEquals(AiErrorKind.RATE_LIMIT, error.kind)
        assertEquals(providerError.message, error.message)
    }

    @Test
    fun emptyPackSaysNotCoveredWithoutCallingTheProvider() = runBlocking {
        val emptyPack = ContextPacker.build("Where do onions go?", emptyList(), candidates, 1000)
        val fake = FakeAiClient(AiResult.Ok("Guess from outside knowledge [S1]."))
        val result = RetrievalEngine(fake).answer(config, emptyPack) as RetrievalResult.Answered
        assertTrue(result.answer.notCovered)
        assertEquals("Your notes do not cover this question.", result.answer.answer)
        assertTrue(result.answer.sources.isEmpty())
        assertTrue(fake.prompts.isEmpty())
    }

    @Test
    fun testConnectionUsesAShortPromptAndReportsSuccessOrEmptyFailure() = runBlocking {
        val ok = FakeAiClient(AiResult.Ok("OK"))
        val engine = RetrievalEngine(ok)
        assertEquals(AiResult.Ok("OK"), engine.testConnection(config))
        assertEquals(1, ok.prompts.size)
        assertEquals(12, ok.prompts.single().maxTokens)

        val empty = RetrievalEngine(FakeAiClient(AiResult.Ok("")))
        assertTrue(empty.testConnection(config) is AiResult.Error)
    }
}

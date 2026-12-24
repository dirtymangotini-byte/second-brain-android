package com.dirtymangotini.secondbrain.domain.ai

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiProtocolsTest {

    private val prompt = AiPrompt(system = "System rule", user = "User text", maxTokens = 50, temperature = 0.1)

    private fun config(provider: AiProvider, baseUrl: String = "https://provider.test", model: String = "my-model") =
        AiConfig(provider = provider, baseUrl = baseUrl, model = model, apiKey = "secret-key-123")

    @Test
    fun openAiCompatibleBuildsChatCompletionsRequestWithKeyInHeaderOnly() {
        val spec = AiProtocols.buildRequest(
            config(AiProvider.OPENAI_COMPATIBLE, "https://api.openai.com/v1/"),
            prompt
        )
        assertEquals("POST", spec.method)
        assertEquals("https://api.openai.com/v1/chat/completions", spec.url)
        assertEquals("Bearer secret-key-123", spec.headers["Authorization"])
        assertFalse(spec.url.contains("secret-key-123"))
        val body = JSONObject(spec.body)
        assertEquals("my-model", body.getString("model"))
        assertEquals(50, body.getInt("max_tokens"))
        val messages = body.getJSONArray("messages")
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertEquals("System rule", messages.getJSONObject(0).getString("content"))
        assertEquals("User text", messages.getJSONObject(1).getString("content"))
    }

    @Test
    fun anthropicBuildsMessagesRequestAndDoesNotDoubleV1() {
        val root = AiProtocols.buildRequest(
            config(AiProvider.ANTHROPIC, "https://api.anthropic.com"),
            prompt
        )
        assertEquals("https://api.anthropic.com/v1/messages", root.url)
        assertEquals("secret-key-123", root.headers["x-api-key"])
        assertEquals(AiProtocols.ANTHROPIC_VERSION, root.headers["anthropic-version"])
        assertFalse(root.url.contains("secret-key-123"))
        val body = JSONObject(root.body)
        assertEquals("System rule", body.getString("system"))
        assertEquals("User text", body.getJSONArray("messages").getJSONObject(0).getString("content"))

        val versioned = AiProtocols.buildRequest(
            config(AiProvider.ANTHROPIC, "https://api.anthropic.com/v1/"),
            prompt
        )
        assertEquals("https://api.anthropic.com/v1/messages", versioned.url)
    }

    @Test
    fun geminiBuildsGenerateContentWithKeyInHeaderOnlyAndStripsModelsPrefix() {
        val spec = AiProtocols.buildRequest(
            config(AiProvider.GEMINI, "https://generativelanguage.googleapis.com/", "models/gemini-test"),
            prompt
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-test:generateContent",
            spec.url
        )
        assertEquals("secret-key-123", spec.headers["x-goog-api-key"])
        assertFalse(spec.url.contains("secret-key-123"))
        val body = JSONObject(spec.body)
        assertEquals(
            "System rule",
            body.getJSONObject("system_instruction").getJSONArray("parts").getJSONObject(0).getString("text")
        )
        assertEquals(
            "User text",
            body.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text")
        )
        assertEquals(50, body.getJSONObject("generationConfig").getInt("maxOutputTokens"))

        val versioned = AiProtocols.buildRequest(
            config(AiProvider.GEMINI, "https://generativelanguage.googleapis.com/v1beta", "gemini-test"),
            prompt
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-test:generateContent",
            versioned.url
        )
    }

    @Test
    fun baseUrlAndConfigValidationGivePlainMessages() {
        assertNull(AiProtocols.validateBaseUrl("https://api.openai.com/v1"))
        assertNotNull(AiProtocols.validateBaseUrl(""))
        assertNotNull(AiProtocols.validateBaseUrl("http://api.openai.com/v1"))
        assertTrue(AiProtocols.validateBaseUrl("http://api.openai.com/v1")!!.contains("https://"))
        assertNotNull(AiProtocols.validateBaseUrl("https://"))
        assertNotNull(AiProtocols.validateBaseUrl("https://api.openai.com/v1?key=abc"))
        assertNotNull(AiProtocols.validateBaseUrl("https://api.openai.com/v1 extra"))

        assertNotNull(AiProtocols.configProblem(AiProvider.OPENAI_COMPATIBLE, "https://api.openai.com/v1", "", "key"))
        assertNotNull(AiProtocols.configProblem(AiProvider.OPENAI_COMPATIBLE, "https://api.openai.com/v1", "model", ""))
        assertNull(AiProtocols.configProblem(AiProvider.OPENAI_COMPATIBLE, "https://api.openai.com/v1", "model", "key"))
    }

    @Test
    fun parsesAnswersFromAllThreeProviders() {
        val openAi = AiProtocols.parseAnswer(
            AiProvider.OPENAI_COMPATIBLE,
            """{"choices":[{"message":{"role":"assistant","content":"Hello from OpenAI"}}]}"""
        )
        assertEquals(AiResult.Ok("Hello from OpenAI"), openAi)

        val anthropic = AiProtocols.parseAnswer(
            AiProvider.ANTHROPIC,
            """{"content":[{"type":"text","text":"Hello "},{"type":"text","text":"from Claude"}]}"""
        )
        assertEquals(AiResult.Ok("Hello from Claude"), anthropic)

        val gemini = AiProtocols.parseAnswer(
            AiProvider.GEMINI,
            """{"candidates":[{"content":{"parts":[{"text":"Hello from Gemini"}]}}]}"""
        )
        assertEquals(AiResult.Ok("Hello from Gemini"), gemini)
    }

    @Test
    fun emptyOrBrokenAnswersBecomePlainErrors() {
        val empty = AiProtocols.parseAnswer(AiProvider.OPENAI_COMPATIBLE, """{"choices":[]}""")
        assertTrue(empty is AiResult.Error)
        assertTrue((empty as AiResult.Error).message.contains("returned no text"))

        val broken = AiProtocols.parseAnswer(AiProvider.ANTHROPIC, "not json")
        assertTrue(broken is AiResult.Error)
        assertEquals(AiErrorKind.BAD_RESPONSE, (broken as AiResult.Error).kind)

        val blocked = AiProtocols.parseAnswer(
            AiProvider.GEMINI,
            """{"promptFeedback":{"blockReason":"SAFETY"}}"""
        )
        assertEquals(AiErrorKind.BAD_RESPONSE, (blocked as AiResult.Error).kind)
    }

    @Test
    fun httpErrorsMapToBadKeyRateLimitWrongUrlModelNotFoundAndServerProblem() {
        val badKey = AiProtocols.errorFor(401, """{"error":{"message":"Incorrect API key provided"}}""")
        assertEquals(AiErrorKind.BAD_KEY, badKey.kind)
        assertTrue(badKey.message.contains("rejected the API key"))

        val forbidden = AiProtocols.errorFor(403, "")
        assertEquals(AiErrorKind.BAD_KEY, forbidden.kind)

        val rateLimit = AiProtocols.errorFor(429, """{"error":{"message":"rate limit"}}""")
        assertEquals(AiErrorKind.RATE_LIMIT, rateLimit.kind)
        assertTrue(rateLimit.message.contains("too many requests"))

        val modelOpenAi = AiProtocols.errorFor(404, """{"error":{"message":"The model 'x' does not exist","code":"model_not_found"}}""")
        assertEquals(AiErrorKind.MODEL_NOT_FOUND, modelOpenAi.kind)
        assertTrue(modelOpenAi.message.contains("model name"))

        val modelAnthropic = AiProtocols.errorFor(404, """{"type":"not_found_error","error":{"type":"not_found_error","message":"model: claude-x"}}""")
        assertEquals(AiErrorKind.MODEL_NOT_FOUND, modelAnthropic.kind)

        val modelGemini = AiProtocols.errorFor(404, """{"error":{"message":"models/gemini-x is not found for API version v1beta"}}""")
        assertEquals(AiErrorKind.MODEL_NOT_FOUND, modelGemini.kind)

        val wrongUrl = AiProtocols.errorFor(404, """{"error":{"message":"Invalid URL (POST /chat/completions)"}}""")
        assertEquals(AiErrorKind.WRONG_URL, wrongUrl.kind)
        assertTrue(wrongUrl.message.contains("base URL"))

        val redirect = AiProtocols.errorFor(301, "")
        assertEquals(AiErrorKind.WRONG_URL, redirect.kind)

        val server = AiProtocols.errorFor(503, "unavailable")
        assertEquals(AiErrorKind.PROVIDER_ERROR, server.kind)
        assertTrue(server.message.contains("server problem"))

        val badRequest = AiProtocols.errorFor(400, """{"error":{"message":"invalid request"}}""")
        assertEquals(AiErrorKind.BAD_RESPONSE, badRequest.kind)
    }

    @Test
    fun networkFailuresMapToReadableMessagesWithoutRawDetails() {
        assertEquals(AiErrorKind.NO_NETWORK, AiProtocols.networkError(java.net.UnknownHostException("api.test")).kind)
        assertEquals(AiErrorKind.NO_NETWORK, AiProtocols.networkError(java.net.SocketTimeoutException("slow")).kind)
        assertEquals(AiErrorKind.NO_NETWORK, AiProtocols.networkError(java.net.ConnectException("refused")).kind)
        assertEquals(AiErrorKind.WRONG_URL, AiProtocols.networkError(java.net.MalformedURLException("bad")).kind)
        assertTrue(AiProtocols.networkError(java.net.SocketTimeoutException("slow")).message.contains("did not answer in time"))
    }
}

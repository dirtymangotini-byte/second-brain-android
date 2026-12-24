package com.dirtymangotini.secondbrain.domain.ai

/** The three provider families Second Brain can call with the user's own key. */
enum class AiProvider(val id: String, val label: String) {
    OPENAI_COMPATIBLE("openai_compatible", "OpenAI-compatible"),
    ANTHROPIC("anthropic", "Anthropic Claude"),
    GEMINI("gemini", "Google Gemini");

    companion object {
        fun fromId(id: String?): AiProvider =
            values().firstOrNull { it.id == id } ?: OPENAI_COMPATIBLE
    }
}

/** Where AI work runs: the bundled on-device model or the user's own provider key. */
enum class AiEngine(val id: String, val label: String) {
    BYOK("byok", "Your own key"),
    ON_DEVICE("on_device", "On this phone (no key)");

    companion object {
        fun fromId(id: String?): AiEngine =
            values().firstOrNull { it.id == id } ?: BYOK
    }
}

/** Everything needed for one provider call. The key stays in memory only. */
data class AiConfig(
    val provider: AiProvider,
    val baseUrl: String,
    val model: String,
    val apiKey: String
)

/** A single system + user request. No conversation history is kept by the client. */
data class AiPrompt(
    val system: String,
    val user: String,
    val maxTokens: Int = 1200,
    val temperature: Double = 0.2
)

enum class AiErrorKind {
    NOT_CONFIGURED,
    BAD_KEY,
    WRONG_URL,
    RATE_LIMIT,
    NO_NETWORK,
    MODEL_NOT_FOUND,
    BAD_RESPONSE,
    PROVIDER_ERROR,
    UNKNOWN
}

sealed interface AiResult<out T> {
    data class Ok<T>(val value: T) : AiResult<T>
    data class Error(val kind: AiErrorKind, val message: String) : AiResult<Nothing>
}

/** The single provider boundary. Tests use a fake; the app uses HTTP. */
interface AiClient {
    suspend fun complete(config: AiConfig, prompt: AiPrompt): AiResult<String>
}

/** A note shown as a tappable source under a retrieval answer. */
data class NoteSource(val noteId: Long, val title: String)

package com.dirtymangotini.secondbrain.domain.ai

import java.util.Locale

data class RetrievalAnswer(
    val answer: String,
    val sources: List<NoteSource>,
    val notCovered: Boolean,
    val pack: ContextPack
)

sealed interface RetrievalResult {
    data class Answered(val answer: RetrievalAnswer) : RetrievalResult
    data class Error(val kind: AiErrorKind, val message: String) : RetrievalResult
}

/**
 * Sends one context pack to the provider and turns the reply into an answer with
 * tappable sources. It never invents sources and never shows an uncited answer.
 */
class RetrievalEngine(private val ai: AiClient) {

    suspend fun answer(config: AiConfig, pack: ContextPack): RetrievalResult {
        if (pack.notes.isEmpty()) {
            return RetrievalResult.Answered(
                RetrievalAnswer(
                    answer = NOT_COVERED_TEXT,
                    sources = emptyList(),
                    notCovered = true,
                    pack = pack
                )
            )
        }
        val prompt = AiPrompt(
            system = pack.systemPrompt,
            user = pack.userPrompt,
            maxTokens = 900,
            temperature = 0.1
        )
        return when (val result = ai.complete(config, prompt)) {
            is AiResult.Error -> RetrievalResult.Error(result.kind, result.message)
            is AiResult.Ok -> RetrievalAnswerParser.parse(result.value, pack)
        }
    }

    suspend fun testConnection(config: AiConfig): AiResult<String> {
        val prompt = AiPrompt(
            system = "You are a connection test. Reply with the single word OK.",
            user = "Reply with OK.",
            maxTokens = 12,
            temperature = 0.0
        )
        return when (val result = ai.complete(config, prompt)) {
            is AiResult.Error -> result
            is AiResult.Ok -> if (result.value.isBlank()) {
                AiResult.Error(AiErrorKind.BAD_RESPONSE, "The provider returned no text. Check the model name and try again.")
            } else {
                result
            }
        }
    }

    companion object {
        const val NOT_COVERED_TEXT = "Your notes do not cover this question."
    }
}

/** Reads citations from a provider answer and keeps only real notes from the pack. */
object RetrievalAnswerParser {

    private val INLINE_CITATION = Regex("""\[S(\d+)]""", RegexOption.IGNORE_CASE)
    private val SOURCES_LINE = Regex("""(?im)^\s*SOURCES\s*:\s*(.+)$""")
    private val LISTED_SOURCE = Regex("""S(\d+)""", RegexOption.IGNORE_CASE)

    fun parse(raw: String, pack: ContextPack): RetrievalResult {
        val cleaned = stripFences(raw.trim())
        if (cleaned.isBlank()) {
            return error("The provider returned an empty answer. Nothing was shown.")
        }
        val firstLine = cleaned.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        if (firstLine.uppercase(Locale.ROOT).startsWith("NOT_COVERED")) {
            return RetrievalResult.Answered(
                RetrievalAnswer(
                    answer = RetrievalEngine.NOT_COVERED_TEXT,
                    sources = emptyList(),
                    notCovered = true,
                    pack = pack
                )
            )
        }
        val sourceLine = SOURCES_LINE.find(cleaned)?.groupValues?.get(1).orEmpty()
        val cited = ArrayList<Int>()
        INLINE_CITATION.findAll(cleaned).forEach { match ->
            match.groupValues[1].toIntOrNull()?.let { cited += it }
        }
        LISTED_SOURCE.findAll(sourceLine).forEach { match ->
            match.groupValues[1].toIntOrNull()?.let { cited += it }
        }
        val valid = cited.filter { it in 1..pack.notes.size }.distinct()
        if (valid.isEmpty()) {
            return error("The assistant's answer did not cite any of your notes, so it was not shown. Try again.")
        }
        val answerText = SOURCES_LINE.replace(cleaned, "").trim()
        if (answerText.isBlank()) {
            return error("The assistant returned no answer text. Nothing was shown. Try again.")
        }
        val sources = valid.map { number ->
            val note = pack.notes[number - 1]
            NoteSource(noteId = note.noteId, title = note.title)
        }
        return RetrievalResult.Answered(
            RetrievalAnswer(
                answer = answerText,
                sources = sources,
                notCovered = false,
                pack = pack
            )
        )
    }

    private fun stripFences(text: String): String {
        if (!text.startsWith("```")) return text
        var body = text.removePrefix("```").substringAfter('\n', "")
        val end = body.lastIndexOf("```")
        if (end >= 0) body = body.substring(0, end)
        return body.trim()
    }

    private fun error(message: String): RetrievalResult.Error =
        RetrievalResult.Error(AiErrorKind.BAD_RESPONSE, message)
}

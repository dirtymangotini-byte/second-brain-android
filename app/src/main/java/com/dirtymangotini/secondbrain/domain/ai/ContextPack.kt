package com.dirtymangotini.secondbrain.domain.ai

import java.util.Locale
import kotlin.math.ceil

/** A local note that may go into a context pack. */
data class NoteCandidate(
    val id: Long,
    val title: String,
    val body: String,
    val tags: List<String>,
    val updatedAt: Long
)

/** One note excerpt that fits inside the token budget. */
data class ContextNote(
    val noteId: Long,
    val title: String,
    val bodyExcerpt: String,
    val tags: List<String>,
    val truncated: Boolean
)

/**
 * The exact context sent for one question. [approxTokens] is a character-based estimate
 * (four characters per token); the phone has no tokeniser library.
 */
data class ContextPack(
    val question: String,
    val notes: List<ContextNote>,
    val approxTokens: Int,
    val budgetTokens: Int,
    val systemPrompt: String,
    val userPrompt: String
) {
    val previewText: String
        get() = "SYSTEM INSTRUCTIONS\n$systemPrompt\n\nMESSAGE TO PROVIDER\n$userPrompt"
}

/**
 * Builds the context pack on the phone from ranked search results. Only the highest
 * ranked notes go in, each body is trimmed to fit the budget, and the whole prompt
 * (instructions plus notes plus question) stays inside [DEFAULT_BUDGET_TOKENS].
 */
object ContextPacker {

    const val DEFAULT_BUDGET_TOKENS = 3000
    const val MAX_NOTES = 6
    private const val MAX_NOTES_CHARS = 6000
    private const val MAX_QUESTION_CHARS = 1000

    val SYSTEM_PROMPT = """
        You answer questions about the user's personal notes.
        Use ONLY the note excerpts in the user message. Do not use outside knowledge and do not guess.
        If the notes do not contain enough information to answer the question, reply on the first line exactly:
        NOT_COVERED: <short reason>
        and write nothing else.
        If the notes do cover the question, answer briefly and plainly.
        Cite every fact with the note marker [S1], [S2], and so on. Use only markers that appear in the notes.
        End with one line in this exact form: SOURCES: S1, S2
        List on that line only the markers you used.
    """.trimIndent()

    private val STOPWORDS = setOf(
        "a", "about", "after", "all", "also", "am", "an", "and", "any", "anything", "are", "as", "at",
        "be", "been", "before", "being", "but", "by", "can", "could", "did", "do", "does", "doing",
        "for", "from", "get", "give", "had", "has", "have", "having", "he", "her", "here", "him",
        "his", "how", "i", "if", "in", "into", "is", "it", "its", "just", "know", "like", "list",
        "me", "more", "most", "my", "no", "not", "note", "notes", "now", "of", "on", "or", "our",
        "out", "over", "please", "said", "say", "she", "should", "show", "so", "some", "summarize",
        "summary", "tell", "than", "that", "the", "their", "them", "then", "there", "these", "they",
        "this", "those", "to", "too", "up", "us", "very", "was", "we", "were", "what", "when",
        "where", "which", "while", "who", "why", "will", "with", "would", "you", "your"
    )

    private val WORD = Regex("""[\p{L}\p{N}]+""")

    /** Meaningful search words from a natural question, in order, at most eight. */
    fun searchTerms(question: String): List<String> {
        val candidate = WORD.findAll(question.lowercase(Locale.ROOT))
            .map { it.value }
            .filter { it.length >= 2 && it !in STOPWORDS }
            .distinct()
            .take(8)
            .toList()
        return candidate.ifEmpty {
            WORD.findAll(question.lowercase(Locale.ROOT))
                .map { it.value }
                .filter { it.length >= 2 && it !in setOf("what", "when", "where", "who", "why", "how", "did", "do", "does", "is", "are", "the", "a", "an", "my", "i", "me", "to", "of", "in", "on", "for", "and", "or", "with") }
                .distinct()
                .take(4)
                .toList()
        }
    }

    /** Rough token count, rounded up. Kept simple and predictable for the budget. */
    fun estimateTokens(text: String): Int =
        if (text.isEmpty()) 0 else ceil(text.length / 4.0).toInt()

    fun build(
        question: String,
        rankedIds: List<Long>,
        candidates: List<NoteCandidate>,
        budgetTokens: Int = DEFAULT_BUDGET_TOKENS
    ): ContextPack {
        val cleanQuestion = question.trim().take(MAX_QUESTION_CHARS).ifBlank { "(no question)" }
        val byId = candidates.associateBy { it.id }
        val header = "Question: $cleanQuestion\n\nYour notes (use only these):\n"
        val footer = "\n\nAnswer using only the notes above. Follow the citation and NOT_COVERED rules exactly."
        val system = SYSTEM_PROMPT
        val sections = ArrayList<String>()
        val included = ArrayList<ContextNote>()
        val seen = HashSet<Long>()

        for (id in rankedIds) {
            if (included.size >= MAX_NOTES) break
            if (!seen.add(id)) continue
            val candidate = byId[id] ?: continue
            val prefix = "[S${included.size + 1}] ${candidate.title.trim().ifBlank { "Untitled" }}" +
                tagsLine(candidate.tags) + "\nBody:\n"
            val rawBody = candidate.body.trim().ifBlank { "(no body text)" }
            val previousTokens = estimateTokens(system + userText(header, sections, footer))
            val roomTokens = budgetTokens - previousTokens - estimateTokens("\n\n" + prefix)
            if (roomTokens < 25) break
            var maxChars = (roomTokens * 4).coerceAtMost(MAX_NOTES_CHARS)
            if (maxChars < 40) break
            var excerpt = truncateAtWord(rawBody, maxChars)
            var truncated = excerpt.length < rawBody.length
            var section = prefix + excerpt + if (truncated) "\n[cut to fit the token budget]" else ""
            var total = estimateTokens(system + userText(header, sections + section, footer))
            var guard = 0
            while (total > budgetTokens && excerpt.length > 40 && guard < 20) {
                guard++
                maxChars = (excerpt.length * 3) / 4
                excerpt = truncateAtWord(rawBody, maxChars)
                truncated = excerpt.length < rawBody.length
                section = prefix + excerpt + if (truncated) "\n[cut to fit the token budget]" else ""
                total = estimateTokens(system + userText(header, sections + section, footer))
            }
            if (total > budgetTokens) break
            sections += section
            included += ContextNote(
                noteId = candidate.id,
                title = candidate.title.ifBlank { "Untitled" },
                bodyExcerpt = excerpt,
                tags = candidate.tags,
                truncated = truncated
            )
        }

        val user = userText(header, sections, footer)
        return ContextPack(
            question = cleanQuestion,
            notes = included,
            approxTokens = estimateTokens(system + user),
            budgetTokens = budgetTokens,
            systemPrompt = system,
            userPrompt = user
        )
    }

    private fun tagsLine(tags: List<String>): String =
        if (tags.isEmpty()) "" else "\nTags: ${tags.joinToString(", ") { "#$it" }}"

    private fun userText(header: String, sections: List<String>, footer: String): String =
        if (sections.isEmpty()) header + "(no matching notes found)" + footer
        else header + sections.joinToString("\n\n") + footer

    private fun truncateAtWord(text: String, maxChars: Int): String {
        if (maxChars <= 1) return ""
        if (text.length <= maxChars) return text
        val slice = text.substring(0, maxChars - 1)
        val space = slice.lastIndexOf(' ')
        val cut = if (space > slice.length * 2 / 3) space else slice.length
        return slice.substring(0, cut).trimEnd() + "…"
    }
}

package com.dirtymangotini.secondbrain.domain

import java.util.Locale

/** Pure helpers for full-text search: safe FTS4 queries, snippets and highlight ranges. */
object SearchQuery {

    private val TOKEN = Regex("""[\p{L}\p{N}_]+""")

    fun tokens(query: String): List<String> =
        TOKEN.findAll(query.lowercase(Locale.ROOT))
            .map { it.value }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)
            .toList()

    /**
     * Builds an FTS4 MATCH expression. Every word must appear, and the last word may be a
     * prefix while the user is still typing. Returns null when there is nothing to search for.
     */
    fun ftsMatch(query: String): String? {
        val words = tokens(query)
        if (words.isEmpty()) return null
        // Tokens contain only letters, numbers and underscores, so each word is a safe
        // bare FTS4 prefix term. FTS4 joins terms with an implicit AND.
        return words.joinToString(" ") { "$it*" }
    }

    /** A short piece of the note body around the first matching word. */
    fun snippet(body: String, tags: List<String>, query: String, maxLength: Int = 150): String {
        val clean = body.replace(Regex("""\s+"""), " ").trim()
        val source = clean.ifBlank { tags.joinToString(", ") }
        val lower = source.lowercase(Locale.ROOT)
        val hit = tokens(query).map { lower.indexOf(it) }.filter { it >= 0 }.minOrNull()
        if (hit == null || source.length <= maxLength) {
            return source.take(maxLength) + if (source.length > maxLength) "…" else ""
        }
        val start = (hit - maxLength / 3).coerceAtLeast(0)
        val end = (start + maxLength).coerceAtMost(source.length)
        return buildString {
            if (start > 0) append('…')
            append(source.substring(start, end))
            if (end < source.length) append('…')
        }
    }

    /** Character ranges to highlight for [query] inside [text]. */
    fun highlightRanges(text: String, query: String): List<IntRange> {
        val lower = text.lowercase(Locale.ROOT)
        val ranges = ArrayList<IntRange>()
        for (word in tokens(query)) {
            var from = 0
            while (true) {
                val at = lower.indexOf(word, from)
                if (at < 0) break
                ranges += at until (at + word.length)
                from = at + word.length
            }
        }
        return ranges.sortedBy { it.first }
    }
}

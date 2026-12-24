package com.dirtymangotini.secondbrain.domain

import java.util.Locale

/** Result of inserting text, with the cursor position after the insertion. */
data class TextInsertion(val text: String, val cursor: Int)

/** The open `[[query` that ends at the cursor, if one exists. */
data class OpenLinkQuery(val start: Int, val end: Int, val query: String)

/**
 * Plain-Kotlin helpers for `[[Note name]]` wiki links. The note body holds the text; the
 * database stores resolved target note IDs so a later rename does not break a link.
 */
object WikiLinks {

    private val LINK = Regex("""\[\[([^\[\]\n]+)]]""")
    private val SPACES = Regex("""\s+""")
    private const val MAX_LABEL = 120
    private const val MAX_QUERY = 80

    fun normalizeTitle(value: String): String =
        value.trim().replace(SPACES, " ").lowercase(Locale.ROOT)

    fun cleanLabel(value: String): String =
        value.trim().replace(SPACES, " ").take(MAX_LABEL)

    /** Unique link labels in body order. Empty labels are ignored. */
    fun parse(body: String): List<String> {
        val labels = LinkedHashSet<String>()
        for (match in LINK.findAll(body)) {
            val label = cleanLabel(match.groupValues[1])
            if (label.isNotEmpty()) labels += label
        }
        return labels.toList()
    }

    /** Finds an unclosed `[[` query that ends at [cursor]. */
    fun openQuery(text: String, cursor: Int): OpenLinkQuery? {
        val at = cursor.coerceIn(0, text.length)
        val before = text.substring(0, at)
        val start = before.lastIndexOf("[[")
        if (start < 0) return null
        val afterOpen = before.substring(start + 2)
        if (afterOpen.contains("]]") || afterOpen.contains('[') ||
            afterOpen.contains('\n') || afterOpen.contains('\r') || afterOpen.length > MAX_QUERY
        ) return null
        return OpenLinkQuery(start, at, cleanLabel(afterOpen))
    }

    /** Replaces the open `[[query` with a full link and puts the cursor after it. */
    fun complete(text: String, cursor: Int, title: String): TextInsertion? {
        val open = openQuery(text, cursor) ?: return null
        val label = cleanLabel(title)
        if (label.isEmpty()) return null
        val insertion = "[[$label]]"
        val next = text.substring(0, open.start) + insertion + text.substring(open.end)
        return TextInsertion(next, open.start + insertion.length)
    }

    /**
     * Titles that match [query]: a prefix match comes before a word inside the title.
     * Duplicates and the note being edited are left out.
     */
    fun suggestions(
        query: String,
        titles: List<String>,
        excludeTitle: String? = null,
        limit: Int = 6
    ): List<String> {
        val q = normalizeTitle(query)
        val excluded = excludeTitle?.let { normalizeTitle(it) }
        return titles.asSequence()
            .map { cleanLabel(it) }
            .filter { it.isNotEmpty() }
            .filter { excluded == null || normalizeTitle(it) != excluded }
            .distinctBy { normalizeTitle(it) }
            .filter { q.isEmpty() || normalizeTitle(it).contains(q) }
            .sortedWith(
                compareBy<String> { if (normalizeTitle(it).startsWith(q)) 0 else 1 }
                    .thenBy { normalizeTitle(it) }
            )
            .take(limit)
            .toList()
    }
}

package com.dirtymangotini.secondbrain.domain

/** One version section from the bundled changelog. */
data class ChangelogEntry(
    val version: String,
    val markedCurrent: Boolean,
    val body: String
)

/**
 * Reads CHANGELOG.md. The same file at the repo root is bundled into the APK, so the
 * What's new screen works fully offline and never has a second copy to fall out of date.
 * Versions stay in file order (newest first).
 */
object ChangelogParser {

    private val HEADING = Regex("""^##\s+v?(\d+\.\d+\.\d+)(?:\s*[—–-]\s*current)?\s*$""", RegexOption.IGNORE_CASE)

    fun parse(markdown: String): List<ChangelogEntry> {
        val entries = ArrayList<ChangelogEntry>()
        var version: String? = null
        var markedCurrent = false
        val body = ArrayList<String>()

        fun flush() {
            val currentVersion = version ?: return
            entries += ChangelogEntry(
                version = currentVersion,
                markedCurrent = markedCurrent,
                body = body.joinToString("\n").trim()
            )
        }

        for (rawLine in markdown.replace("\r\n", "\n").lines()) {
            val line = rawLine.trimEnd()
            if (line.startsWith("## ")) {
                val match = HEADING.matchEntire(line.trim())
                if (match != null) {
                    flush()
                    version = match.groupValues[1]
                    markedCurrent = line.contains("current", ignoreCase = true)
                    body.clear()
                    continue
                }
            }
            if (version != null) body += line
        }
        flush()
        return entries
    }
}

package com.dirtymangotini.secondbrain.domain.ai

import com.dirtymangotini.secondbrain.domain.normalizeTags
import java.time.LocalDate

/**
 * Text helpers for the brain dump confirm screen. Tasks become plain checklist lines
 * that the P1 task parser reads. Links become [[wiki links]] that the P2 link code reads.
 */
object Proposals {

    private val DUE_AT_END = Regex("""\s*@due\((\d{4}-\d{2}-\d{2})\)\s*$""")
    private val BULLET_PREFIX = Regex("""^\s*[-*]\s+\[\s?]\s*""")

    fun composeBody(proposal: NoteProposal): String {
        val body = proposal.body.trim()
        val lines = ArrayList<String>()
        if (body.isNotEmpty()) lines += body
        val existingLower = body.lowercase()
        val seenTasks = HashSet<String>()
        proposal.tasks.forEach { task ->
            val text = task.text.trim()
            if (text.isEmpty()) return@forEach
            if (!seenTasks.add(text.lowercase())) return@forEach
            val due = task.dueDate?.let { runCatching { LocalDate.parse(it).toString() }.getOrNull() }
            val line = "- [ ] $text" + if (due != null) " @due($due)" else ""
            if (!existingLower.contains(text.lowercase())) lines += line
        }
        val seenLinks = HashSet<String>()
        proposal.links.forEach { link ->
            val title = cleanLinkTitle(link)
            if (title.isEmpty()) return@forEach
            val key = title.lowercase()
            if (!seenLinks.add(key)) return@forEach
            if (!existingLower.contains("[[$key]]")) lines += "[[$title]]"
        }
        return lines.joinToString("\n")
    }

    fun cleanLinkTitle(raw: String): String =
        raw.trim().removePrefix("[[").removeSuffix("]]").trim().take(120)

    fun tasksToText(tasks: List<ProposedTask>): String =
        tasks.joinToString("\n") { task ->
            val due = task.dueDate?.let { " @due($it)" }.orEmpty()
            task.text.trim() + due
        }

    fun parseTasksText(text: String): List<ProposedTask> =
        text.lines().mapNotNull { rawLine ->
            var line = rawLine.trim().replace(BULLET_PREFIX, "").trim()
            if (line.isEmpty()) return@mapNotNull null
            val match = DUE_AT_END.find(line)
            var due: String? = null
            if (match != null) {
                val candidate = match.groupValues[1]
                val valid = runCatching { LocalDate.parse(candidate).toString() }.getOrNull()
                if (valid != null) {
                    due = valid
                    line = line.substring(0, match.range.first).trim()
                }
            }
            if (line.isEmpty()) null else ProposedTask(line.take(300), due)
        }.take(50)

    fun tagsToText(tags: List<String>): String = tags.joinToString(", ")

    fun parseTagsText(text: String): List<String> =
        normalizeTags(text.split(',', '\n').map { it.trim() })

    fun linksToText(links: List<String>): String = links.joinToString(", ")

    fun parseLinksText(text: String): List<String> =
        text.split(',', '\n')
            .map { cleanLinkTitle(it) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(20)
}

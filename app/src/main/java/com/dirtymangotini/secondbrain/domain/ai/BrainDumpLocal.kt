package com.dirtymangotini.secondbrain.domain.ai

import com.dirtymangotini.secondbrain.domain.TaskParser
import com.dirtymangotini.secondbrain.domain.normalizeTags
import java.util.Locale

/**
 * A small, fully offline splitter used when the user has no key or chooses not to call
 * a provider. It splits on blank lines, reads checklist lines as tasks, reads #tags and
 * suggests links to existing notes by exact title words. It never uses the network.
 */
object BrainDumpLocal {

    private val TAG = Regex("""(?i)(?:^|\s)#([A-Za-z0-9_-]{1,30})""")

    fun split(text: String, existingTitles: List<String>): List<NoteProposal> {
        val blocks = text.trim()
            .split(Regex("""\n\s*\n"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (blocks.isEmpty()) return emptyList()
        val titles = existingTitles.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return blocks.take(20).map { block -> proposalFor(block, titles) }
    }

    private fun proposalFor(block: String, existingTitles: List<String>): NoteProposal {
        val parsedTasks = TaskParser.parse(block)
        val taskLines = parsedTasks.map { it.lineIndex }.toSet()
        val lines = block.lines().map { it.trimEnd('\r') }
        val nonTask = lines.filterIndexed { index, _ -> index !in taskLines }
        val nonTaskText = nonTask.joinToString("\n").trim().ifBlank { block }
        val firstLine = nonTaskText.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        val hasMoreLines = nonTaskText.lineSequence().count { it.isNotBlank() } > 1
        val titleOnly = hasMoreLines && firstLine.length <= 60 && !endsLikeSentence(firstLine)
        val title = when {
            titleOnly -> firstLine
            firstLine.length <= 60 -> firstLine
            else -> firstLine.take(60).trimEnd() + "…"
        }.ifBlank { "Untitled idea" }
        val body = if (titleOnly) {
            nonTaskText.lineSequence().drop(1).joinToString("\n").trim()
        } else {
            nonTaskText
        }
        val tasks = parsedTasks.map { ProposedTask(text = it.text, dueDate = it.dueDate) }
        val tags = normalizeTags(TAG.findAll(nonTaskText).map { it.groupValues[1] }.toList())
        val links = existingTitles.filter { existing ->
            !existing.equals(title, ignoreCase = true) && mentionsTitle(block, existing)
        }.take(20)
        return NoteProposal(title = title, body = body, tasks = tasks, tags = tags, links = links)
    }

    private fun endsLikeSentence(line: String): Boolean {
        val last = line.trimEnd().lastOrNull() ?: return false
        return last == '.' || last == '!' || last == '?' || last == ':' || last == ','
    }

    private fun mentionsTitle(text: String, title: String): Boolean {
        val pattern = Regex(
            "(?i)(?<![A-Za-z0-9])" + Regex.escape(title) + "(?![A-Za-z0-9])"
        )
        return pattern.containsMatchIn(text) && text.lowercase(Locale.ROOT).contains(title.lowercase(Locale.ROOT))
    }
}

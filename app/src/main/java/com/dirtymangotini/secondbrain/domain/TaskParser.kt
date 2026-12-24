package com.dirtymangotini.secondbrain.domain

import java.time.LocalDate

/**
 * Tasks are plain checklist lines inside a note:
 *
 *     - [ ] Call Sam @due(2026-12-31)
 *     - [x] Book the van
 *
 * The note body is the only stored text. The task table is rebuilt from it after every
 * save, so the editor, the Tasks list and the Markdown export always agree.
 */
object TaskParser {

    data class ParsedTask(
        val lineIndex: Int,
        val text: String,
        val dueDate: String?,
        val done: Boolean,
        val rawLine: String
    )

    private val TASK_LINE = Regex("""^(\s*)[-*]\s+\[([ xX])]\s+(.+?)\s*$""")
    private val DUE_MARKER = Regex("""@due\((\d{4}-\d{2}-\d{2})\)""")
    private val EXTRA_SPACES = Regex("""\s{2,}""")
    private val CHECKBOX = Regex("""^(\s*[-*]\s+)\[[ xX]]""")

    fun parse(body: String): List<ParsedTask> =
        body.split('\n').mapIndexedNotNull { index, line -> parseLine(index, line) }

    private fun parseLine(index: Int, rawLine: String): ParsedTask? {
        val line = rawLine.trimEnd('\r')
        val match = TASK_LINE.matchEntire(line) ?: return null
        val content = match.groupValues[3]
        val due = DUE_MARKER.findAll(content).firstNotNullOfOrNull { marker ->
            runCatching { LocalDate.parse(marker.groupValues[1]).toString() }.getOrNull()
        }
        val text = content.replace(DUE_MARKER, " ").replace(EXTRA_SPACES, " ").trim()
        if (text.isEmpty()) return null
        return ParsedTask(
            lineIndex = index,
            text = text,
            dueDate = due,
            done = match.groupValues[2] != " ",
            rawLine = rawLine
        )
    }

    /** Flips the checkbox on [lineIndex]. Returns the new body, or null when that line is not a task. */
    fun toggle(body: String, lineIndex: Int): String? {
        val lines = body.split('\n').toMutableList()
        val raw = lines.getOrNull(lineIndex) ?: return null
        val line = raw.trimEnd('\r')
        val match = TASK_LINE.matchEntire(line) ?: return null
        val next = if (match.groupValues[2] == " ") "x" else " "
        val box = CHECKBOX.find(line) ?: return null
        val changed = line.replaceRange(box.range, box.groupValues[1] + "[$next]")
        lines[lineIndex] = changed + if (raw.endsWith("\r")) "\r" else ""
        return lines.joinToString("\n")
    }
}

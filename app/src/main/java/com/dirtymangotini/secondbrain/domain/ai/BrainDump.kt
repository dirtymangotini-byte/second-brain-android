package com.dirtymangotini.secondbrain.domain.ai

import com.dirtymangotini.secondbrain.domain.normalizeTags
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

/** One task pulled out of a brain dump. [dueDate] is an ISO date or null. */
data class ProposedTask(val text: String, val dueDate: String? = null)

/** One note the assistant proposes. Nothing is saved until the user confirms. */
data class NoteProposal(
    val title: String,
    val body: String,
    val tasks: List<ProposedTask> = emptyList(),
    val tags: List<String> = emptyList(),
    val links: List<String> = emptyList()
)

class BrainDumpParseException(message: String) : Exception(message)

object BrainDumpPrompt {
    fun build(text: String, existingTitles: List<String>, today: LocalDate): AiPrompt {
        val titles = existingTitles.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val titleList = if (titles.isEmpty()) "(no existing notes)" else titles.joinToString("\n") { "- $it" }
        val system = """
            You split a messy brain dump into separate notes for a private notebook.
            Return ONLY one valid JSON object, with no markdown, no code fences and no text outside the JSON.
            Shape:
            {"notes":[{"title":"short title","body":"clean note text","tasks":[{"text":"task","dueDate":"YYYY-MM-DD or null"}],"tags":["tag"],"links":["exact existing note title"]}]}
            Rules:
            - Today is $today. Resolve relative dates such as tomorrow from today.
            - Put each action in "tasks", not in "body". dueDate is an ISO date only when the text gives or implies a date; otherwise null.
            - Tags are short lowercase words without the # sign. Suggest one or two tags per note when useful.
            - "links" may contain only exact titles from the existing note list. Never invent a title. Use an empty list when unsure.
            - Do not invent facts. Keep the user's meaning and words where you can.
            - Make one note per separate topic. Do not merge unrelated topics.
            - Keep titles under 60 characters. If there are no notes, return {"notes":[]}.
        """.trimIndent()
        val user = "Existing note titles:\n$titleList\n\nBrain dump:\n${text.trim()}"
        return AiPrompt(system = system, user = user, maxTokens = 2500, temperature = 0.2)
    }
}

object BrainDumpParser {

    private const val MAX_NOTES = 20
    private const val MAX_BODY_CHARS = 20_000
    private const val MAX_TITLE_CHARS = 120
    private const val MAX_TASKS = 50
    private const val MAX_LINKS = 20

    /**
     * Reads the provider's JSON into proposals. Links are kept only when they match an
     * existing note title, under its current spelling. Throws [BrainDumpParseException]
     * with a plain message when nothing usable can be read.
     */
    @Throws(BrainDumpParseException::class)
    fun parse(raw: String, existingTitles: List<String>): List<NoteProposal> {
        val json = extractJson(raw)
        val array = try {
            when {
                json.startsWith("[") -> JSONArray(json)
                else -> JSONObject(json).optJSONArray("notes") ?: JSONArray()
            }
        } catch (e: JSONException) {
            throw BrainDumpParseException("The AI reply was not valid note data. Nothing was saved. Try again.")
        }
        val known = LinkedHashMap<String, String>()
        existingTitles.forEach { title ->
            val clean = title.trim()
            if (clean.isNotEmpty()) known.putIfAbsent(clean.lowercase(Locale.ROOT), clean)
        }
        val proposals = ArrayList<NoteProposal>()
        for (i in 0 until array.length()) {
            if (proposals.size >= MAX_NOTES) break
            val obj = array.optJSONObject(i) ?: continue
            val title = obj.optString("title", "").trim().take(MAX_TITLE_CHARS).ifBlank { "Untitled idea" }
            val body = obj.optString("body", "").trim().take(MAX_BODY_CHARS)
            val tags = normalizeTags(stringList(obj.optJSONArray("tags")))
            val tasks = parseTasks(obj.optJSONArray("tasks"))
            val links = parseLinks(obj.optJSONArray("links"), title, known)
            proposals += NoteProposal(title = title, body = body, tasks = tasks, tags = tags, links = links)
        }
        if (proposals.isEmpty()) {
            throw BrainDumpParseException("The AI reply had no note proposals. Nothing was saved. Try again.")
        }
        return proposals
    }

    private fun stringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val out = ArrayList<String>()
        for (i in 0 until array.length()) {
            val value = array.optString(i, "").trim()
            if (value.isNotEmpty()) out += value
        }
        return out
    }

    private fun parseTasks(array: JSONArray?): List<ProposedTask> {
        if (array == null) return emptyList()
        val out = ArrayList<ProposedTask>()
        for (i in 0 until array.length()) {
            if (out.size >= MAX_TASKS) break
            val obj = array.optJSONObject(i) ?: continue
            val text = obj.optString("text", "").trim()
            if (text.isEmpty()) continue
            val due = obj.optString("dueDate", "").trim().takeIf { it.isNotEmpty() }
                ?.let { candidate -> runCatching { LocalDate.parse(candidate).toString() }.getOrNull() }
            out += ProposedTask(text = text.take(300), dueDate = due)
        }
        return out
    }

    private fun parseLinks(array: JSONArray?, ownTitle: String, known: Map<String, String>): List<String> {
        if (array == null) return emptyList()
        val out = ArrayList<String>()
        val seen = HashSet<String>()
        for (i in 0 until array.length()) {
            if (out.size >= MAX_LINKS) break
            val raw = array.optString(i, "").trim()
                .removePrefix("[[")
                .removeSuffix("]]")
                .trim()
            if (raw.isEmpty()) continue
            val key = raw.lowercase(Locale.ROOT)
            val canonical = known[key] ?: continue
            if (canonical.equals(ownTitle, ignoreCase = true)) continue
            if (seen.add(key)) out += canonical
        }
        return out
    }

    private fun extractJson(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```")) {
            text = text.removePrefix("```json").removePrefix("```JSON").removePrefix("```")
            val endFence = text.lastIndexOf("```")
            if (endFence >= 0) text = text.substring(0, endFence)
            text = text.trim()
        }
        val objectStart = text.indexOf('{')
        val arrayStart = text.indexOf('[')
        val start = listOf(objectStart, arrayStart).filter { it >= 0 }.minOrNull() ?: return text
        val objectEnd = text.lastIndexOf('}')
        val arrayEnd = text.lastIndexOf(']')
        val end = maxOf(objectEnd, arrayEnd)
        if (end <= start) return text
        return text.substring(start, end + 1)
    }
}

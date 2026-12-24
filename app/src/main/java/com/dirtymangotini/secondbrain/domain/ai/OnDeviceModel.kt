package com.dirtymangotini.secondbrain.domain.ai

import com.dirtymangotini.secondbrain.domain.search.EmbeddingCodec
import com.dirtymangotini.secondbrain.domain.search.OnPhoneEmbeddingModel
import java.time.LocalDate
import java.util.Locale

/**
 * The optional on-device model. It runs inside the app with no key, no download and no
 * network. It splits a brain dump with the local splitter, and answers a notes question
 * by quoting the best matching sentences from the context pack, with real citations.
 *
 * This is a small built-in extractive model, not a cloud large language model. It never
 * writes facts that are not in the pack.
 */
interface OnDeviceModel {
    val id: String
    val label: String

    /** Proposals for the same confirm screen the provider path uses. Nothing is saved here. */
    fun splitBrainDump(text: String, existingTitles: List<String>, today: LocalDate): List<NoteProposal>

    /** Answers only from [pack]; returns the shared retrieval result shape. */
    fun answer(question: String, pack: ContextPack): RetrievalResult
}

class BuiltInOnDeviceModel : OnDeviceModel {

    override val id: String = "second-brain-on-device-v1"
    override val label: String = "On-device model"

    override fun splitBrainDump(
        text: String,
        existingTitles: List<String>,
        today: LocalDate
    ): List<NoteProposal> = BrainDumpLocal.split(text, existingTitles)

    override fun answer(question: String, pack: ContextPack): RetrievalResult {
        if (pack.notes.isEmpty()) {
            return RetrievalResult.Answered(
                RetrievalAnswer(
                    answer = RetrievalEngine.NOT_COVERED_TEXT,
                    sources = emptyList(),
                    notCovered = true,
                    pack = pack
                )
            )
        }
        val terms = ContextPacker.searchTerms(question)
        val queryVector = OnPhoneEmbeddingModel.embed(question)
        data class Candidate(val score: Float, val noteNumber: Int, val sentence: String)

        val candidates = ArrayList<Candidate>()
        pack.notes.forEachIndexed { index, note ->
            val noteNumber = index + 1
            val titleLower = note.title.lowercase(Locale.ROOT)
            val sentences = note.bodyExcerpt
                .split(SENTENCE_BREAK)
                .map { it.trim().replace(WHITESPACE, " ") }
                .filter { it.length >= 3 }
            for (sentence in sentences) {
                val lower = sentence.lowercase(Locale.ROOT)
                val sentenceOverlap = terms.count { it.length >= 2 && lower.contains(it) }
                val titleOverlap = terms.count { it.length >= 2 && titleLower.contains(it) }
                val cosine = EmbeddingCodec.cosine(queryVector, OnPhoneEmbeddingModel.embed(sentence))
                val score = cosine + sentenceOverlap * 0.25f + titleOverlap * 0.08f
                val strongSemantic = cosine >= 0.42f
                if (sentenceOverlap > 0 || strongSemantic) {
                    candidates += Candidate(score, noteNumber, sentence)
                }
            }
        }
        if (candidates.isEmpty()) {
            return RetrievalAnswerParser.parse("NOT_COVERED: The note excerpts do not answer this question.", pack)
        }
        val chosen = candidates
            .sortedWith(compareByDescending<Candidate> { it.score }.thenBy { it.noteNumber })
            .distinctBy { it.sentence.lowercase(Locale.ROOT) }
            .take(3)
            .sortedBy { it.noteNumber }
        val usedNotes = chosen.map { it.noteNumber }.distinct()
        val answerText = chosen.joinToString(" ") { candidate ->
            val trimmed = candidate.sentence.trimEnd('.', '!', '?', ';', ':').trim()
            val clipped = if (trimmed.length > 280) trimmed.take(280).trimEnd() + "…" else trimmed
            "$clipped [S${candidate.noteNumber}]."
        }
        val raw = answerText + "\nSOURCES: " + usedNotes.joinToString(", ") { "S$it" }
        return RetrievalAnswerParser.parse(raw, pack)
    }

    private companion object {
        val SENTENCE_BREAK = Regex("""(?<=[.!?])\s+|\n+""")
        val WHITESPACE = Regex("""\s+""")
    }
}

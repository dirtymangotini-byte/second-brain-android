package com.dirtymangotini.secondbrain.domain

/**
 * Text helpers for on-device voice memos. There is no cloud speech code in this app.
 * SpeechRecognizer error numbers are matched here so the messages can be unit tested.
 */
object VoiceText {

    private const val ERROR_AUDIO = 3
    private const val ERROR_SPEECH_TIMEOUT = 6
    private const val ERROR_NO_MATCH = 7
    private const val ERROR_RECOGNIZER_BUSY = 8
    private const val ERROR_INSUFFICIENT_PERMISSIONS = 9
    private const val ERROR_LANGUAGE_UNAVAILABLE = 12
    private const val ERROR_LANGUAGE_NOT_SUPPORTED = 13

    /** Puts [recognised] at [cursor], adding spaces only where needed. The text stays editable. */
    fun insert(body: String, cursor: Int, recognised: String): TextInsertion {
        val clean = recognised.trim()
        val at = cursor.coerceIn(0, body.length)
        if (clean.isEmpty()) return TextInsertion(body, at)
        val before = body.substring(0, at)
        val after = body.substring(at)
        val prefix = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
        val suffix = if (after.isNotEmpty() && !after.first().isWhitespace()) " " else ""
        val insertion = prefix + clean + suffix
        return TextInsertion(before + insertion + after, at + insertion.length)
    }

    /** A plain message for a speech error. Every message tells the user they can type instead. */
    fun messageForError(code: Int): String = when (code) {
        ERROR_NO_MATCH -> "No speech was recognised. Tap Voice memo and try again, or type instead."
        ERROR_SPEECH_TIMEOUT -> "Voice timed out before speech started. Tap Voice memo and try again, or type instead."
        ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE ->
            "English offline speech is missing or not available. Install English in Android speech settings, or type instead."
        ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed for voice. Type instead. No cloud speech is used."
        ERROR_AUDIO -> "Microphone audio was not available. Close other apps and try again, or type instead."
        ERROR_RECOGNIZER_BUSY -> "The speech service is busy. Wait a moment and try again, or type instead."
        else -> "On-device speech could not run. Type instead. No cloud speech was used."
    }
}

package com.dirtymangotini.secondbrain.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTextTest {

    @Test
    fun insertIntoEmptyBodyPutsTextAtStart() {
        val result = VoiceText.insert("", 0, "  buy milk  ")
        assertEquals("buy milk", result.text)
        assertEquals(8, result.cursor)
    }

    @Test
    fun insertAddsSpacesOnlyWhereNeeded() {
        val atEnd = VoiceText.insert("Call Sam", 8, "tomorrow")
        assertEquals("Call Sam tomorrow", atEnd.text)
        assertEquals("Call Sam tomorrow".length, atEnd.cursor)

        val beforeWord = VoiceText.insert("Call tomorrow", 5, "Sam")
        assertEquals("Call Sam tomorrow", beforeWord.text)
        // The cursor sits after the added trailing space, ready for the next word.
        assertEquals("Call Sam ".length, beforeWord.cursor)

        val afterSpace = VoiceText.insert("Call ", 5, "Sam")
        assertEquals("Call Sam", afterSpace.text)
        assertEquals("Call Sam".length, afterSpace.cursor)

        val betweenSpaces = VoiceText.insert("Call  now", 5, "Sam")
        assertEquals("Call Sam now", betweenSpaces.text)
    }

    @Test
    fun blankRecognitionLeavesBodyAndCursorAlone() {
        val result = VoiceText.insert("Keep this", 4, "   ")
        assertEquals("Keep this", result.text)
        assertEquals(4, result.cursor)
    }

    @Test
    fun cursorOutsideTheBodyIsClamped() {
        assertEquals("Voice text", VoiceText.insert("", 99, "Voice text").text)
        assertEquals("Voice text", VoiceText.insert("", -5, "Voice text").text)
    }

    @Test
    fun errorMessagesMentionTypingAndNeverMentionCloudFallbackAsAnOption() {
        for (code in listOf(3, 6, 7, 8, 9, 12, 13, 99)) {
            val message = VoiceText.messageForError(code)
            assertTrue("code $code should mention typing", message.contains("type", ignoreCase = true) || message.contains("Type"))
            assertFalse("code $code must not offer cloud speech", message.contains("cloud speech will", ignoreCase = true))
        }
        assertEquals(
            "No speech was recognised. Tap Voice memo and try again, or type instead.",
            VoiceText.messageForError(7)
        )
        assertTrue(VoiceText.messageForError(13).contains("offline", ignoreCase = true))
        assertTrue(VoiceText.messageForError(9).contains("permission", ignoreCase = true))
    }
}

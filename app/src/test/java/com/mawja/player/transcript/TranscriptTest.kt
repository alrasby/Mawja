package com.mawja.player.transcript

import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptTest {
    @Test
    fun searchSupportsEnglishAndArabicNormalization() {
        val english = TranscriptSegment(800, "Mountain Weather")
        val arabic = TranscriptSegment(6_000, "أَحْوَالُ الـطَّقْس")
        val transcript = listOf(english, arabic)

        assertEquals(listOf(english), transcript.matching(" weather "))
        assertEquals(listOf(arabic), transcript.matching("احوال الطقس"))
        assertEquals(transcript, transcript.matching(" "))
        assertEquals(emptyList<TranscriptSegment>(), transcript.matching("الإذاعة"))
    }

    @Test
    fun nativeRowsKeepUtf8AndOffsetsAndRejectInvalidEntries() {
        val rows = listOf("0\t العربية 🎙️", "2410\t English", "2500\t past end", "-10\t negative",
            "bad\t invalid", "incorrect", "140\t ").map { it.encodeToByteArray() }.toTypedArray()

        assertEquals(
            listOf(TranscriptSegment(25_000, "العربية 🎙️"), TranscriptSegment(27_410, "English")),
            transcriptRows(rows, offsetMs = 25_000, lengthMs = 2_500),
        )
    }
}

package com.mawja.player.transcript

import java.text.Normalizer
import java.util.Locale

internal data class TranscriptSegment(val startMs: Long, val text: String)

private val diacritics = Regex("\\p{Mn}|ـ")

private fun normalize(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(diacritics, "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا')
        .replace('ى', 'ي')
        .trim()

internal fun List<TranscriptSegment>.matching(query: String): List<TranscriptSegment> {
    val term = normalize(query)
    return if (term.isEmpty()) this else filter { normalize(it.text).contains(term) }
}

internal fun transcriptRows(rows: Array<ByteArray>, offsetMs: Long, lengthMs: Long): List<TranscriptSegment> =
    rows.mapNotNull { row ->
        val value = row.decodeToString()
        val separator = value.indexOf('\t')
        if (separator < 0) return@mapNotNull null
        val elapsedMs = value.substring(0, separator).toLongOrNull() ?: return@mapNotNull null
        val text = value.substring(separator + 1).trim()
        if (text.isEmpty() || elapsedMs !in 0..<lengthMs) return@mapNotNull null
        TranscriptSegment(offsetMs + elapsedMs, text)
    }

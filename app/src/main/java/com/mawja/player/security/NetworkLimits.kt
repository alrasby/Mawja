package com.mawja.player.security

import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.IOException

/** Metadata/HTML only. Never apply this cap to continuous audio/video streams. */
internal fun ResponseBody.readTextLimited(maxBytes: Long = 2L * 1024 * 1024): String {
    require(maxBytes in 1 until Int.MAX_VALUE.toLong())
    if (contentLength() > maxBytes) throw IOException("Metadata response exceeds limit")
    val bytes = source().readAtMost(maxBytes + 1)
    if (bytes.size > maxBytes) throw IOException("Metadata response exceeds limit")
    return bytes.toResponseBody(contentType()).string()
}

private fun okio.BufferedSource.readAtMost(limit: Long): ByteArray {
    val buffer = okio.Buffer()
    while (buffer.size < limit) {
        val count = read(buffer, minOf(8192L, limit - buffer.size))
        if (count == -1L) break
    }
    return buffer.readByteArray()
}

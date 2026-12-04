package com.mawja.player.transcript

internal object WhisperNative {
    val available: Boolean by lazy {
        try {
            System.loadLibrary("mawja_transcript")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    external fun open(path: String): Long
    external fun decode(handle: Long, pcm: FloatArray, language: String): Array<ByteArray>?
    external fun close(handle: Long)
}

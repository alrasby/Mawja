package com.mawja.player.transcript

import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import com.mawja.player.data.SourceType
import com.mawja.player.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

private const val MODEL_BYTES = 59_707_625L
private const val MODEL_SHA256 = "422f1ae452ade6f30a004d7e5c6a43195e4433bc370bf23fac9cc591f01a8898"
private const val MODEL_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/5359861c739e955e79d9a303bcbc70fb988958b1/ggml-base-q5_1.bin"
private const val EPISODE_BYTES = 256L * 1024 * 1024

internal object LocalTranscription {
    private val work = Mutex()
    private val client = OkHttpClient.Builder()
        .followSslRedirects(false)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .build()

    fun eligible(track: Track): Boolean {
        if (track.isLive || track.durationMs > TRANSCRIPT_MAX_MS) return false
        val scheme = track.playbackUri?.let(Uri::parse)?.scheme
        return when (track.source) {
            SourceType.LOCAL -> scheme == "content" || scheme == "file"
            SourceType.PODCAST -> scheme == "https"
            else -> false
        }
    }

    fun hasModel(context: Context): Boolean = modelFile(context).length() == MODEL_BYTES

    suspend fun installModel(context: Context) = withContext(Dispatchers.IO) {
        work.withLock {
            if (hasModel(context)) return@withLock
            val model = modelFile(context)
            check(model.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
            val temporary = File(model.parentFile, "${model.name}.part")
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                download(MODEL_URL, temporary, MODEL_BYTES, digest)
                check(temporary.length() == MODEL_BYTES)
                val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
                check(sha256 == MODEL_SHA256)
                currentCoroutineContext().ensureActive()
                check(temporary.renameTo(model))
            } finally {
                temporary.delete()
            }
        }
    }

    suspend fun run(context: Context, track: Track, language: String): List<TranscriptSegment> =
        withContext(Dispatchers.IO) {
            work.withLock {
                require(eligible(track) && language in setOf("ar", "en"))
                check(hasModel(context) && WhisperNative.available)
                val uri = Uri.parse(checkNotNull(track.playbackUri))
                val episode = File(context.cacheDir, "transcription-episode.part")
                val extractor = MediaExtractor()
                try {
                    if (track.source == SourceType.PODCAST) {
                        download(uri.toString(), episode, EPISODE_BYTES)
                        FileInputStream(episode).use { extractor.setDataSource(it.fd) }
                        episode.delete()
                    } else {
                        extractor.setDataSource(context, uri, null)
                    }
                    val model = WhisperNative.open(modelFile(context).absolutePath)
                    check(model != 0L)
                    try {
                        val job = currentCoroutineContext()
                        buildList {
                            transcribeAudio(extractor) { pcm, offsetMs ->
                                job.ensureActive()
                                val rows = checkNotNull(WhisperNative.decode(model, pcm, language))
                                job.ensureActive()
                                addAll(transcriptRows(rows, offsetMs, pcm.size * 1000L / TRANSCRIPT_RATE))
                            }
                        }
                    } finally {
                        WhisperNative.close(model)
                    }
                } finally {
                    extractor.release()
                    episode.delete()
                }
            }
        }

    private fun modelFile(context: Context) = File(context.noBackupFilesDir, "transcription/base-q5_1.bin")

    private suspend fun download(url: String, output: File, limit: Long, digest: MessageDigest? = null) {
        val request = Request.Builder().url(url).build()
        require(request.url.isHttps)
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful)
            val body = checkNotNull(response.body)
            check(body.contentLength() <= limit)
            body.byteStream().use { input ->
                output.outputStream().buffered().use { destination ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        check(total <= limit)
                        digest?.update(buffer, 0, count)
                        destination.write(buffer, 0, count)
                    }
                }
            }
        }
    }
}

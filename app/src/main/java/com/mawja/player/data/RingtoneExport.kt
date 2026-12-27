package com.mawja.player.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal const val MIN_RINGTONE_MS = 15_000L
internal const val MAX_RINGTONE_MS = 30_000L

internal fun ringtoneClip(source: Uri, startMs: Long, lengthMs: Long): MediaItem {
    require(startMs >= 0 && lengthMs in MIN_RINGTONE_MS..MAX_RINGTONE_MS)
    return MediaItem.Builder().setUri(source).setClippingConfiguration(
        MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(startMs + lengthMs)
            .build(),
    ).build()
}

@androidx.annotation.OptIn(UnstableApi::class)
@RequiresApi(Build.VERSION_CODES.Q)
internal suspend fun exportRingtone(context: Context, clip: MediaItem, title: String): Uri {
    require(clip.localConfiguration?.uri?.scheme in setOf("content", "file"))
    val temporary = File.createTempFile("ringtone-", ".m4a", context.cacheDir)
    try {
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { continuation ->
                val transformer = Transformer.Builder(context.applicationContext)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            continuation.resume(Unit)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException,
                        ) {
                            continuation.resumeWithException(exportException)
                        }
                    })
                    .build()
                continuation.invokeOnCancellation {
                    if (Looper.myLooper() == Looper.getMainLooper()) {
                        transformer.cancel()
                    } else {
                        Handler(Looper.getMainLooper()).post { transformer.cancel() }
                    }
                }
                val item = EditedMediaItem.Builder(clip).setRemoveVideo(true).build()
                transformer.start(item, temporary.path)
            }
        }
        return withContext(Dispatchers.IO) {
            if (temporary.length() == 0L) throw IOException("Empty ringtone export")
            val name = title.trim().replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_")
                .trim('.').take(80).ifBlank { "Mawja" }
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$name.m4a")
                put(MediaStore.Audio.Media.TITLE, name)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_RINGTONES + "/Mawja")
                put(MediaStore.Audio.Media.IS_RINGTONE, 1)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val ringtone = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: throw IOException("Unable to create ringtone")
            try {
                val output = resolver.openOutputStream(ringtone) ?: throw IOException("Unable to open ringtone")
                output.use { target -> temporary.inputStream().use { it.copyTo(target) } }
                val ready = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                if (resolver.update(ringtone, ready, null, null) != 1) throw IOException("Unable to publish ringtone")
                ringtone
            } catch (failure: Exception) {
                runCatching { resolver.delete(ringtone, null, null) }
                throw failure
            }
        }
    } finally {
        temporary.delete()
    }
}

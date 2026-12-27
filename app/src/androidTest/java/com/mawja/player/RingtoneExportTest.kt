package com.mawja.player

import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.mawja.player.data.exportRingtone
import com.mawja.player.data.ringtoneClip
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class RingtoneExportTest {
    @Test fun exportsClippedAudioFromAnAudioFile() = checkExport("tone.m4a", 4_000L, 15_000L)

    @Test fun exportsOnlyClippedAudioFromAVideoFile() = checkExport("video.mp4", 2_000L, 30_000L)

    private fun checkExport(asset: String, start: Long, length: Long) = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val source = File.createTempFile("ringtone-test-", "-$asset", context.cacheDir)
        var exported: Uri? = null
        try {
            instrumentation.context.assets.open("ringtones/$asset").use { input ->
                source.outputStream().use { input.copyTo(it) }
            }
            val clip = ringtoneClip(Uri.fromFile(source), start, length)
            assertEquals(start, clip.clippingConfiguration.startPositionMs)
            assertEquals(start + length, clip.clippingConfiguration.endPositionMs)
            val uri = withTimeout(30_000L) { exportRingtone(context, clip, "Mawja test $asset") }
            exported = uri
            MediaMetadataRetriever().use { audio ->
                audio.setDataSource(context, uri)
                val duration = audio.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                assertNotNull(duration)
                assertTrue("Unexpected audio duration: $duration", duration!! in length - 250..length + 250)
                assertEquals("yes", audio.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
                assertTrue(audio.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != "yes")
            }
            val columns = arrayOf(MediaStore.Audio.Media.IS_RINGTONE, MediaStore.Audio.Media.IS_PENDING)
            val row = requireNotNull(context.contentResolver.query(uri, columns, null, null, null))
            row.use {
                assertTrue(it.moveToFirst())
                assertEquals(1, it.getInt(0))
                assertEquals(0, it.getInt(1))
            }
        } finally {
            exported?.let { context.contentResolver.delete(it, null, null) }
            source.delete()
        }
    }
}

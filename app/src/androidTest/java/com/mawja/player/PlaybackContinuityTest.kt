package com.mawja.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.LocaleList
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mawja.player.data.resolveAppLocale
import com.mawja.player.playback.PlaybackService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class PlaybackContinuityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun languageUsesDeviceOrderUnlessExplicitlySelected() {
        val device = LocaleList.forLanguageTags("ja-JP,ar-OM,fr-FR")
        assertEquals("ar-OM", resolveAppLocale("", device).toLanguageTag())
        assertEquals("fr", resolveAppLocale("fr", device).language)
        assertEquals("en", resolveAppLocale("", LocaleList.forLanguageTags("ja-JP")).language)
    }

    @Test fun browserCanResumeAndReorderLocalPlayback() {
        val file = File.createTempFile("resume-", ".wav", context.cacheDir)
        writeLongWave(file)
        val first = MediaItem.Builder().setMediaId("local:${file.name}")
            .setUri(Uri.fromFile(file)).build()
        val second = first.buildUpon().setMediaId(first.mediaId + "-second").build()
        val browser = onMain {
            MediaBrowser.Builder(context, SessionToken(context, ComponentName(context, PlaybackService::class.java)))
                .buildAsync()
        }.get(15, TimeUnit.SECONDS)
        try {
            onMain { browser.setMediaItems(listOf(first, second)); browser.prepare() }
            await { browser.playbackState == Player.STATE_READY && browser.isCurrentMediaItemSeekable }
            onMain { browser.seekTo(62_000L) }
            await { browser.currentPosition == 62_000L }
            onMain { browser.clearMediaItems() }
            await { browser.mediaItemCount == 0 }
            onMain { browser.setMediaItems(listOf(first, second), 0, 0); browser.prepare() }
            await { browser.playbackState == Player.STATE_READY && browser.currentPosition == 62_000L }
            onMain { browser.moveMediaItem(1, 0) }
            await {
                browser.getMediaItemAt(0).mediaId == second.mediaId &&
                    browser.currentMediaItemIndex == 1 && browser.currentPosition == 62_000L
            }
            onMain { browser.removeMediaItem(0) }
            await { browser.mediaItemCount == 1 && browser.currentMediaItemIndex == 0 &&
                browser.playbackState == Player.STATE_READY }
            onMain { browser.seekTo(0L) }
            // Wait for the service checkpoint as the controller mirrors seek requests immediately.
            val positions = context.getSharedPreferences("media_resume", Context.MODE_PRIVATE)
            await { browser.currentPosition == 0L && !positions.contains(first.mediaId) }
            onMain { browser.clearMediaItems() }
            await { browser.mediaItemCount == 0 }
            onMain { browser.setMediaItem(first); browser.prepare() }
            await { browser.playbackState == Player.STATE_READY && browser.currentPosition == 0L }
            assertEquals(first.mediaId, onMain { browser.currentMediaItem?.mediaId })
        } finally {
            onMain { browser.clearMediaItems(); browser.release() }
            file.delete()
        }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15)
        while (System.nanoTime() < deadline) {
            if (onMain(condition)) return
            Thread.sleep(100)
        }
        assertTrue("Playback state did not reach the expected value", onMain(condition))
    }

    private fun <T> onMain(block: () -> T): T {
        val result = java.util.concurrent.atomic.AtomicReference<T>()
        instrumentation.runOnMainSync { result.set(block()) }
        return result.get()
    }

    private fun writeLongWave(file: File) {
        val bytes = 8_000 * 2 * 360
        RandomAccessFile(file, "rw").use { out ->
            out.writeBytes("RIFF")
            out.writeInt(Integer.reverseBytes(bytes + 36))
            out.writeBytes("WAVEfmt ")
            out.writeInt(Integer.reverseBytes(16))
            out.write(byteArrayOf(1, 0, 1, 0))
            out.writeInt(Integer.reverseBytes(8_000))
            out.writeInt(Integer.reverseBytes(16_000))
            out.write(byteArrayOf(2, 0, 16, 0))
            out.writeBytes("data")
            out.writeInt(Integer.reverseBytes(bytes))
            out.setLength(44L + bytes)
        }
    }
}

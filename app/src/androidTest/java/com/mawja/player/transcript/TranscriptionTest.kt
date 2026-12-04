package com.mawja.player.transcript

import android.net.Uri
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mawja.player.MainActivity
import com.mawja.player.MawjaApp
import com.mawja.player.data.SourceType
import com.mawja.player.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class TranscriptionTest {
    @Test
    fun localAacProducesSearchableTimedSpeech() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val fixture = File(context.cacheDir, "transcript-test.m4a")
        try {
            instrumentation.context.assets.open("transcript-synthetic.m4a").use { input ->
                fixture.outputStream().use { input.copyTo(it) }
            }
            val track = Track(
                id = "local:transcript-test",
                source = SourceType.LOCAL,
                title = "Synthetic speech",
                streamUrl = Uri.fromFile(fixture).toString(),
            )
            val transcript = LocalTranscription.run(context, track, "en")
            val matches = transcript.matching("weather")
            assertTrue("Expected timed speech, got $transcript", matches.any { it.startMs in 3_800L..8_000L })
            assertTrue(transcript.matching("nonexistent word").isEmpty())

            val positionMs = matches.first().startMs
            val player = (context.applicationContext as MawjaApp).container.player
            ActivityScenario.launch(MainActivity::class.java).use {
                withContext(Dispatchers.Main) {
                    try {
                        player.play(listOf(track), 0)
                        withTimeout(90_000) {
                            while (player.controllerState.value?.let { controller ->
                                    controller.playbackState == Player.STATE_READY &&
                                        controller.currentMediaItem?.mediaId == track.id &&
                                        controller.isCurrentMediaItemSeekable
                                } != true
                            ) delay(100)
                        }
                        val controller = checkNotNull(player.controllerState.value)
                        controller.pause()
                        player.seekInTrack(track.id, positionMs)
                        withTimeout(30_000) {
                            while (abs(controller.currentPosition - positionMs) > 500) delay(100)
                        }
                        player.seekInTrack("local:other-track", 0)
                        delay(500)
                        assertTrue(abs(controller.currentPosition - positionMs) <= 500)
                    } finally {
                        player.stop()
                    }
                }
            }
        } finally {
            fixture.delete()
        }
    }
}

package com.mawja.player.data.radio

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mawja.player.MainActivity
import com.mawja.player.MawjaApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorldRadioPlaybackTest {
    @Test(timeout = 480_000)
    fun loadsCountriesAndPlaysAudioFromEachSampledCountry() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val container = (context.applicationContext as MawjaApp).container
        val countries = "OM AE SA QA KW BH EG LB TN MA GB FR DE US CA BR IN JP AU ZA CN KR KN".split(' ')
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val playable = mutableListOf<String>()
        try {
            for (country in countries) {
                val local = country == "OM"
                val tracks = if (local) {
                    container.radio.stations(RadioFilters.local, 23.56, 58.37, country)
                } else {
                    container.radio.stations(RadioFilters.world, countryCode = country)
                }
                for (track in tracks.take(5)) {
                    val played = withContext(Dispatchers.Main) {
                        container.player.play(listOf(track), 0)
                        withTimeoutOrNull(8_000) {
                            while (true) {
                                val controller = container.player.controllerState.value
                                if (controller?.currentMediaItem?.mediaId == track.id) {
                                    if (controller.playerError != null) return@withTimeoutOrNull false
                                    if (controller.playbackState == Player.STATE_READY && controller.isPlaying &&
                                        controller.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO)
                                    ) {
                                        val start = controller.currentPosition
                                        delay(500)
                                        if (controller.isPlaying && controller.currentPosition > start + 200) {
                                            return@withTimeoutOrNull true
                                        }
                                    }
                                }
                                delay(100)
                            }
                            @Suppress("UNREACHABLE_CODE")
                            false
                        } ?: false
                    }
                    println("RADIO_PLAYBACK country=$country mode=${if (local) "local" else "world"} played=$played station=${track.title}")
                    if (played) {
                        playable += country
                        break
                    }
                }
                withContext(Dispatchers.Main) { container.player.stop() }
            }
            assertEquals("Missing decoded audio in one or more sampled countries", countries, playable)
        } finally {
            withContext(Dispatchers.Main) { container.player.stop() }
            scenario.close()
        }
    }
}

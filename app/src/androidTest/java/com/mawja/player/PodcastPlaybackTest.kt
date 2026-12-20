package com.mawja.player

import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mawja.player.data.SourceType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PodcastPlaybackTest {
    @Test
    fun playsEpisodeFromPublicRssFeed() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<MawjaApp>()
        val container = app.container
        val feed = "https://feeds.npr.org/500005/podcast.xml"
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(MainActivity::class.java).use {
            try {
                container.podcasts.subscribe(feed)
                val episode = container.podcasts.episodes.value.first { it.folder == feed }
                assertEquals(SourceType.PODCAST, episode.source)
                instrumentation.runOnMainSync { container.play(listOf(episode), 0) }
                val playback = withTimeout(40_000) {
                    container.player.state.first { state ->
                        state.track?.id == episode.id && (state.isPlaying || state.error != null)
                    }
                }
                assertTrue("Podcast playback failed: ${playback.error}", playback.isPlaying)
            } finally {
                instrumentation.runOnMainSync { container.player.stop() }
                container.podcasts.remove(feed)
            }
        }
    }
}

package com.mawja.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.media3.common.Player
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicReference

/** Isolate emulator codec/GPU errors from Compose, MediaController and app UI. */
class VideoDecoderProbeTest {
    @Test fun nativeAndSessionVideoOutputRemainRenderable() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val video = File(context.cacheDir, "native-video-probe.mp4")
        instrumentation.context.assets.open("portrait.mp4").use { input -> video.outputStream().use { input.copyTo(it) } }
        val report = File(context.filesDir, "video-decoder-probe.txt").apply { writeText("") }
        for (phase in listOf("default", "software", "default-late", "software-late", "controller", "service-direct", "service-late")) {
            val software = phase.startsWith("software")
            val lateAttach = phase.endsWith("-late") || phase == "controller"
            val holder = AtomicReference<Player>()
            val viewHolder = AtomicReference<PlayerView>()
            val firstFrames = java.util.concurrent.atomic.AtomicInteger()
            val listenerHolder = AtomicReference<Player.Listener>()
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                try {
                    scenario.onActivity { activity ->
                        val renderers = DefaultRenderersFactory(activity)
                        if (software) renderers.setMediaCodecSelector(MediaCodecSelector { mime, secure, tunneling ->
                            MediaCodecUtil.getDecoderInfos(mime, secure, tunneling).filter { it.softwareOnly }
                        })
                        val player: Player = if (phase == "controller") {
                            requireNotNull((context.applicationContext as MawjaApp).container.player.controllerState.value)
                        } else if (phase.startsWith("service-")) {
                            requireNotNull((context.applicationContext as MawjaApp).container.videoOutputPlayer.value)
                        } else ExoPlayer.Builder(activity, renderers).build()
                        holder.set(player)
                        val listener = object : Player.Listener {
                            override fun onRenderedFirstFrame() { firstFrames.incrementAndGet() }
                        }
                        listenerHolder.set(listener)
                        player.addListener(listener)
                        val view = PlayerView(activity).apply {
                            useController = false
                            setShutterBackgroundColor(Color.BLACK)
                            if (!lateAttach) this.player = player
                        }
                        viewHolder.set(view)
                        activity.setContentView(view)
                        player.setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(video)))
                        player.prepare(); player.play()
                    }
                    if (lateAttach) {
                        Thread.sleep(2500)
                        scenario.onActivity { viewHolder.get().player = holder.get() }
                    }
                    Thread.sleep(5000)
                    val image = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                    var colored = 0
                    for (y in image.height / 5 until image.height / 2) for (x in image.width * 3 / 10 until image.width * 7 / 10) {
                        val pixel = image.getPixel(x, y)
                        val rgb = listOf(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
                        if (rgb.max() > 110 && rgb.max() - rgb.min() > 90) colored++
                    }
                    File(context.filesDir, "video-decoder-$phase.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    image.recycle()
                    scenario.onActivity {
                        val player = holder.get()
                        report.appendText("$phase colored=$colored state=${player.playbackState} playing=${player.isPlaying} size=${player.videoSize} rendered=${(player as? ExoPlayer)?.videoDecoderCounters?.renderedOutputBufferCount} firstFrames=${firstFrames.get()} shutter=${viewHolder.get().findViewById<android.view.View>(androidx.media3.ui.R.id.exo_shutter).visibility} surfaceCommand=${player.isCommandAvailable(Player.COMMAND_SET_VIDEO_SURFACE)} videoSelected=${player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)} error=${player.playerError}\n")
                    }
                    // Require native references and the production direct service output.
                    // Keep the controller transport comparison as diagnostic evidence.
                    if (phase in listOf("default", "software", "service-direct")) assertTrue("Native $phase probe has no video: ${report.readText()}", colored > 500)
                } finally {
                    scenario.onActivity {
                        viewHolder.get()?.player = null
                        val player = holder.get()
                        listenerHolder.get()?.let { player?.removeListener(it) }
                        if (!phase.startsWith("service-") && phase != "controller") (player as? ExoPlayer)?.release() else player?.stop()
                    }
                }
            }
        }
        video.delete()
    }
}

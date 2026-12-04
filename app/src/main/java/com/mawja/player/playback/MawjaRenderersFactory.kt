package com.mawja.player.playback

import android.content.Context
import android.os.Build
import android.os.Handler
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/** Android 15 detached-surface mode can lose video when a view attaches after playback.
 * Keep a placeholder surface on that OS; preserve the default path elsewhere.
 * Upstream reproduction and recommended override: androidx/media#2059.
 */
@android.annotation.SuppressLint("UnsafeOptInUsageError")
internal class MawjaRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        super.buildVideoRenderers(context, extensionRendererMode, mediaCodecSelector,
            enableDecoderFallback, eventHandler, eventListener, allowedVideoJoiningTimeMs, out)
        if (Build.VERSION.SDK_INT != 35) return
        val index = out.indexOfFirst { it is MediaCodecVideoRenderer }
        if (index >= 0) out[index] = attachedRenderer(context, mediaCodecSelector,
            enableDecoderFallback, eventHandler, eventListener, allowedVideoJoiningTimeMs)
    }

    override fun buildSecondaryVideoRenderer(
        renderer: Renderer,
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
    ): Renderer? = if (Build.VERSION.SDK_INT == 35) {
        attachedRenderer(context, mediaCodecSelector, enableDecoderFallback,
            eventHandler, eventListener, allowedVideoJoiningTimeMs)
    } else {
        super.buildSecondaryVideoRenderer(renderer, context, extensionRendererMode,
            mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, allowedVideoJoiningTimeMs)
    }

    private fun attachedRenderer(context: Context, selector: MediaCodecSelector,
        fallback: Boolean, handler: Handler, listener: VideoRendererEventListener, joiningMs: Long,
    ): MediaCodecVideoRenderer = object : MediaCodecVideoRenderer(
        MediaCodecVideoRenderer.Builder(context).setCodecAdapterFactory(getCodecAdapterFactory())
            .setMediaCodecSelector(selector).setAllowedJoiningTimeMs(joiningMs)
            .setEnableDecoderFallback(fallback).setEventHandler(handler).setEventListener(listener)
            .setMaxDroppedFramesToNotify(DefaultRenderersFactory.MAX_DROPPED_VIDEO_FRAME_COUNT_TO_NOTIFY),
    ) {
        override fun shouldUseDetachedSurface(codecInfo: MediaCodecInfo): Boolean = false
    }
}

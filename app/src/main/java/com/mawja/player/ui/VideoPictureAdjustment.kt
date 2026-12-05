package com.mawja.player.ui

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.annotation.StringRes
import com.mawja.player.R
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.sqrt

internal enum class VideoPictureAdjustment(
    @param:StringRes val label: Int,
    private val gain: Float,
    private val offset: Float,
) {
    ORIGINAL(R.string.video_picture_original, 1f, 0f),
    BRIGHTER(R.string.video_picture_brighter, 0.94f, 19f),
    CONTRAST(R.string.video_picture_contrast, 1.16f, -20.4f);

    fun paint() = Paint().apply {
        colorFilter = ColorMatrixColorFilter(
            ColorMatrix(floatArrayOf(
                gain, 0f, 0f, 0f, offset,
                0f, gain, 0f, 0f, offset,
                0f, 0f, gain, 0f, offset,
                0f, 0f, 0f, 1f, 0f,
            )),
        )
    }
}

private const val SAMPLE_SIZE = 48

internal suspend fun analyzeVideoPicture(surface: View?): VideoPictureAdjustment? {
    val sample = when (surface) {
        is SurfaceView -> copyVideoFrame(surface)
        is TextureView -> surface.getBitmap(SAMPLE_SIZE, SAMPLE_SIZE)
        else -> null
    } ?: return null
    return try {
        val pixels = IntArray(SAMPLE_SIZE * SAMPLE_SIZE)
        sample.getPixels(pixels, 0, SAMPLE_SIZE, 0, 0, SAMPLE_SIZE, SAMPLE_SIZE)
        var sum = 0.0
        var squares = 0.0
        for (pixel in pixels) {
            val luminance = (0.2126 * ((pixel shr 16) and 255) +
                0.7152 * ((pixel shr 8) and 255) + 0.0722 * (pixel and 255)) / 255.0
            sum += luminance
            squares += luminance * luminance
        }
        val mean = sum / pixels.size
        val deviation = sqrt((squares / pixels.size - mean * mean).coerceAtLeast(0.0))
        if (deviation < .01) null else classifyVideoPicture(mean, deviation)
    } finally {
        sample.recycle()
    }
}

private suspend fun copyVideoFrame(surface: SurfaceView): Bitmap? = suspendCancellableCoroutine { continuation ->
    if (!surface.holder.surface.isValid) {
        continuation.resume(null)
        return@suspendCancellableCoroutine
    }
    val bitmap = Bitmap.createBitmap(SAMPLE_SIZE, SAMPLE_SIZE, Bitmap.Config.ARGB_8888)
    try {
        PixelCopy.request(surface, bitmap, { result ->
            if (result == PixelCopy.SUCCESS && continuation.isActive) {
                continuation.resume(bitmap) { _, unused, _ -> unused.recycle() }
            } else {
                bitmap.recycle()
                if (continuation.isActive) continuation.resume(null)
            }
        }, Handler(Looper.getMainLooper()))
    } catch (_: IllegalArgumentException) {
        bitmap.recycle()
        continuation.resume(null)
    }
}

// Nearest-centroid model trained on intact, underexposed and low-contrast synthetic samples.
// The training fixture and reproducible model inputs live in scripts/train-video-picture-model.py.
internal fun classifyVideoPicture(mean: Double, deviation: Double): VideoPictureAdjustment {
    val original = distance(mean, deviation, .504061, .208142)
    val dark = distance(mean, deviation, .260806, .107775)
    val flat = distance(mean, deviation, .501691, .082154)
    return when {
        dark < original && dark < flat -> VideoPictureAdjustment.BRIGHTER
        flat < original -> VideoPictureAdjustment.CONTRAST
        else -> VideoPictureAdjustment.ORIGINAL
    }
}

private fun distance(mean: Double, deviation: Double, centerMean: Double, centerDeviation: Double): Double {
    val meanDelta = mean - centerMean
    val deviationDelta = deviation - centerDeviation
    return meanDelta * meanDelta + deviationDelta * deviationDelta
}

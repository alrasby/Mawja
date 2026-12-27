package com.mawja.player.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.mawja.player.R
import com.mawja.player.data.MAX_RINGTONE_MS
import com.mawja.player.data.MIN_RINGTONE_MS
import com.mawja.player.data.ringtoneClip
import com.mawja.player.data.exportRingtone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.Q)
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun RingtoneDialog(
    source: Uri,
    title: String,
    durationMs: Long,
    onPreviewStart: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var savedUri by rememberSaveable(source.toString()) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<Int?>(null) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var preview by remember { mutableStateOf<ExoPlayer?>(null) }
    var previewing by remember { mutableStateOf(false) }
    var requestedLength by rememberSaveable(source.toString()) { mutableLongStateOf(20_000L) }
    var requestedStart by rememberSaveable(source.toString()) { mutableLongStateOf(0L) }
    val maxLength = durationMs.coerceIn(0L, MAX_RINGTONE_MS)
    val canClip = maxLength >= MIN_RINGTONE_MS
    val length = if (canClip) requestedLength.coerceIn(MIN_RINGTONE_MS, maxLength) else 0L
    val latestStart = if (canClip) durationMs - length else 0L
    val start = requestedStart.coerceIn(0L, latestStart)

    fun stopPreview() {
        preview?.release()
        preview = null
        previewing = false
    }

    DisposableEffect(lifecycle, source) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stopPreview()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            stopPreview()
        }
    }

    fun previewClip() {
        if (previewing) {
            stopPreview()
            return
        }
        onPreviewStart()
        message = null
        try {
            val clip = ringtoneClip(source, start, length)
            val audio = ExoPlayer.Builder(context).build()
            preview = audio
            previewing = true
            audio.setAudioAttributes(AudioAttributes.DEFAULT, true)
            audio.trackSelectionParameters = audio.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                .build()
            audio.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) stopPreview()
                }

                override fun onPlayerError(error: PlaybackException) {
                    stopPreview()
                    message = R.string.ringtone_preview_failed
                }
            })
            audio.setMediaItem(clip)
            audio.prepare()
            audio.play()
        } catch (_: Exception) {
            stopPreview()
            message = R.string.ringtone_preview_failed
        }
    }

    fun openSettings(intent: Intent, onOpened: () -> Unit = {}) {
        try {
            context.startActivity(intent)
            onOpened()
        } catch (_: ActivityNotFoundException) {
            message = R.string.ringtone_settings_unavailable
        } catch (_: SecurityException) {
            message = R.string.ringtone_settings_unavailable
        }
    }

    fun save(default: Boolean) {
        if (busy || !canClip) return
        stopPreview()
        if (default && !Settings.System.canWrite(context)) {
            openSettings(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.fromParts("package", context.packageName, null))) {
                message = R.string.ringtone_allow_settings
            }
            return
        }
        busy = true
        message = null
        scope.launch {
            try {
                val uri = savedUri?.let(Uri::parse) ?: exportRingtone(context, ringtoneClip(source, start, length), title).also {
                    savedUri = it.toString()
                }
                if (default) {
                    RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, uri)
                    message = if (RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE) == uri) {
                        R.string.ringtone_set_success
                    } else {
                        R.string.ringtone_saved_not_set
                    }
                } else {
                    message = R.string.ringtone_saved_for_sim
                    openSettings(Intent(Settings.ACTION_SOUND_SETTINGS))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                message = if (savedUri == null) R.string.ringtone_export_failed else R.string.ringtone_saved_not_set
            } finally {
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.ringtone_action)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.ringtone_explanation))
                if (canClip) {
                    val startLabel = stringResource(R.string.ringtone_clip_start, start / 1000.0)
                    Text(startLabel)
                    if (latestStart > 0L) {
                        Slider(
                            modifier = Modifier.semantics { contentDescription = startLabel },
                            value = start.toFloat(),
                            onValueChange = {
                                stopPreview()
                                requestedStart = it.toLong()
                                savedUri = null
                                message = null
                            },
                            valueRange = 0f..latestStart.toFloat(),
                            enabled = !busy,
                        )
                    }
                    val lengthLabel = stringResource(R.string.ringtone_clip_length, length / 1000.0)
                    Text(lengthLabel)
                    if (maxLength > MIN_RINGTONE_MS) {
                        Slider(
                            modifier = Modifier.semantics { contentDescription = lengthLabel },
                            value = length.toFloat(),
                            onValueChange = {
                                stopPreview()
                                requestedLength = it.toLong()
                                requestedStart = start.coerceAtMost(durationMs - requestedLength)
                                savedUri = null
                                message = null
                            },
                            valueRange = MIN_RINGTONE_MS.toFloat()..maxLength.toFloat(),
                            enabled = !busy,
                        )
                    }
                    TextButton(onClick = ::previewClip, enabled = !busy) {
                        Text(stringResource(if (previewing) R.string.ringtone_preview_stop else R.string.ringtone_preview))
                    }
                } else {
                    Text(stringResource(if (durationMs <= 0L) R.string.ringtone_wait_duration else R.string.ringtone_clip_too_short))
                }
                message?.let { Text(stringResource(it)) }
                if (busy) Text(stringResource(R.string.ringtone_preparing))
                TextButton(onClick = { save(default = true) }, enabled = !busy && canClip) {
                    Text(stringResource(R.string.ringtone_set_default))
                }
                TextButton(onClick = { save(default = false) }, enabled = !busy && canClip) {
                    Text(stringResource(R.string.ringtone_select_sim))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.close))
            }
        },
    )
}

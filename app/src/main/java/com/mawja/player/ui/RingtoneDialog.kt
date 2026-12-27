package com.mawja.player.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.content.ClipData
import android.content.ClipboardManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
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
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.mawja.player.R
import com.mawja.player.data.MAX_RINGTONE_MS
import com.mawja.player.data.MIN_RINGTONE_MS
import com.mawja.player.data.ringtoneClip
import com.mawja.player.data.renderRingtone
import com.mawja.player.data.ringtoneDisplayTitle
import java.io.File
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
    currentPositionMs: Long,
    onPreviewStart: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var savedUri by rememberSaveable(source.toString()) { mutableStateOf<String?>(null) }
    var choosingDestination by rememberSaveable { mutableStateOf(false) }
    var selectedSim by rememberSaveable { mutableStateOf<String?>(null) }
    var activeSims by remember { mutableStateOf<List<SubscriptionInfo>?>(null) }
    var canReadSims by remember { mutableStateOf(false) }
    fun refreshSims() {
        canReadSims = context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        activeSims = if (canReadSims) readActiveRingtoneSims(context) else null
    }
    val requestSimAccess = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshSims()
    }
    val savedName = ringtoneDisplayTitle(title)
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<Int?>(null) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var preview by remember { mutableStateOf<ExoPlayer?>(null) }
    var previewFile by remember { mutableStateOf<File?>(null) }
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
        previewFile?.delete()
        previewFile = null
        previewing = false
    }

    DisposableEffect(lifecycle, source) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stopPreview()
            if (event == Lifecycle.Event.ON_RESUME) refreshSims()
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
        busy = true
        scope.launch {
            try {
                val file = renderRingtone(context, ringtoneClip(source, start, length))
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    file.delete()
                    return@launch
                }
                previewFile = file
                val audio = ExoPlayer.Builder(context).build()
                preview = audio
                previewing = true
                audio.setAudioAttributes(AudioAttributes.DEFAULT, true)
                audio.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_ENDED) stopPreview()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        stopPreview()
                        message = R.string.ringtone_preview_failed
                    }
                })
                audio.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                audio.prepare()
                audio.play()
            } catch (cancelled: CancellationException) {
                stopPreview()
                throw cancelled
            } catch (_: Exception) {
                stopPreview()
                message = R.string.ringtone_preview_failed
            } finally {
                busy = false
            }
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

    fun save(default: Boolean, sim: String? = null) {
        selectedSim = sim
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
                    fun changeStart(value: Long) {
                        stopPreview()
                        requestedStart = value.coerceIn(0L, latestStart)
                        savedUri = null
                        message = null
                    }
                    RingtoneTimeControl(
                        label = stringResource(R.string.ringtone_clip_start, start / 1000.0),
                        value = start,
                        minimum = 0,
                        maximum = latestStart,
                        enabled = !busy,
                        onChange = ::changeStart,
                    )
                    TextButton(onClick = { changeStart(currentPositionMs) }, enabled = !busy && latestStart > 0) {
                        Text(stringResource(R.string.ringtone_start_here))
                    }
                    RingtoneTimeControl(
                        label = stringResource(R.string.ringtone_clip_length, length / 1000.0),
                        value = length,
                        minimum = MIN_RINGTONE_MS,
                        maximum = maxLength,
                        enabled = !busy,
                        onChange = { value ->
                            stopPreview()
                            requestedLength = value
                            requestedStart = start.coerceAtMost(durationMs - value)
                            savedUri = null
                            message = null
                        },
                    )
                    TextButton(onClick = ::previewClip, enabled = !busy) {
                        Text(stringResource(if (previewing) R.string.ringtone_preview_stop else R.string.ringtone_preview))
                    }
                } else {
                    Text(stringResource(if (durationMs <= 0L) R.string.ringtone_wait_duration else R.string.ringtone_clip_too_short))
                }
                message?.let { Text(stringResource(it)) }
                if (busy) Text(stringResource(R.string.ringtone_preparing))
                if (savedUri != null) {
                    Text(stringResource(R.string.ringtone_saved_name, savedName))
                    TextButton(onClick = {
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.ringtone_copy_name), savedName))
                    }) { Text(stringResource(R.string.ringtone_copy_name)) }
                    selectedSim?.let { Text(stringResource(R.string.ringtone_actual_sim_hint, it)) }
                    TextButton(onClick = { openSettings(Intent(Settings.ACTION_SOUND_SETTINGS)) }, enabled = !busy) {
                        Text(stringResource(R.string.ringtone_open_settings))
                    }
                }
                TextButton(onClick = { refreshSims(); choosingDestination = true }, enabled = !busy && canClip) {
                    Text(stringResource(R.string.ringtone_choose_destination))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.close))
            }
        },
    )
    if (choosingDestination) {
        AlertDialog(
            onDismissRequest = { choosingDestination = false },
            title = { Text(stringResource(R.string.ringtone_choose_destination)) },
            text = {
                Column {
                    Text(stringResource(R.string.ringtone_sim_system_note))
                    if (!canReadSims) {
                        Text(stringResource(R.string.ringtone_sim_permission_note))
                        TextButton(onClick = { requestSimAccess.launch(Manifest.permission.READ_PHONE_STATE) }) {
                            Text(stringResource(R.string.ringtone_show_active_sims))
                        }
                    } else if (activeSims.isNullOrEmpty()) {
                        Text(stringResource(R.string.ringtone_no_active_sims))
                    }
                    activeSims.orEmpty().forEach { info ->
                        val kind = stringResource(if (info.isEmbedded) R.string.ringtone_embedded_sim else R.string.ringtone_physical_sim)
                        val slot = info.simSlotIndex
                        val fallback = if (slot >= 0) stringResource(R.string.ringtone_sim_with_slot, kind, slot + 1) else kind
                        val name = info.displayName?.toString()?.trim().orEmpty()
                        val label = if (name.isBlank() || name.equals(fallback, ignoreCase = true)) fallback
                        else stringResource(R.string.ringtone_sim_display, name, fallback)
                        TextButton(onClick = {
                            refreshSims()
                            if (activeSims?.any { it.subscriptionId == info.subscriptionId } == true) {
                                choosingDestination = false
                                save(default = false, sim = label)
                            }
                        }) { Text(label) }
                    }
                    TextButton(onClick = {
                        choosingDestination = false
                        save(default = false)
                    }) { Text(stringResource(R.string.ringtone_save_without_sim)) }
                    TextButton(onClick = {
                        choosingDestination = false
                        save(default = true)
                    }) { Text(stringResource(R.string.ringtone_set_default)) }
                }
            },
            confirmButton = {
                TextButton(onClick = { choosingDestination = false }) { Text(stringResource(R.string.close)) }
            },
        )
    }
}

/** The public active list includes enabled eSIM profiles as well as physical subscriptions. */
@android.annotation.SuppressLint("MissingPermission")
private fun readActiveRingtoneSims(context: Context): List<SubscriptionInfo>? = try {
    context.getSystemService(SubscriptionManager::class.java)?.let { manager ->
        manager.activeSubscriptionInfoList.orEmpty()
            .sortedWith(compareBy(SubscriptionInfo::getSimSlotIndex, SubscriptionInfo::getSubscriptionId))
    }
} catch (_: SecurityException) {
    null
} catch (_: UnsupportedOperationException) {
    null
}

@Composable
private fun RingtoneTimeControl(
    label: String,
    value: Long,
    minimum: Long,
    maximum: Long,
    enabled: Boolean,
    onChange: (Long) -> Unit,
) {
    Text(label)
    if (minimum >= maximum) return
    val less = stringResource(R.string.ringtone_one_second_less, label)
    val more = stringResource(R.string.ringtone_one_second_more, label)
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = { onChange((value - 1000L).coerceAtLeast(minimum)) },
            enabled = enabled && value > minimum,
            modifier = Modifier.semantics { contentDescription = less },
        ) { Text("−") }
        Slider(
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            value = value.toFloat(),
            valueRange = minimum.toFloat()..maximum.toFloat(),
            onValueChange = { onChange(it.toLong().coerceIn(minimum, maximum)) },
            enabled = enabled,
        )
        TextButton(
            onClick = { onChange((value + 1000L).coerceAtMost(maximum)) },
            enabled = enabled && value < maximum,
            modifier = Modifier.semantics { contentDescription = more },
        ) { Text("+") }
    }
}

package com.mawja.player.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mawja.player.R
import com.mawja.player.data.exportRingtone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.Q)
@Composable
internal fun RingtoneDialog(source: Uri, title: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var savedUri by rememberSaveable(source.toString()) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<Int?>(null) }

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
        if (busy) return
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
                val uri = savedUri?.let(Uri::parse) ?: exportRingtone(context, source, title).also {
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
            Column {
                Text(stringResource(R.string.ringtone_explanation))
                message?.let { Text(stringResource(it)) }
                if (busy) Text(stringResource(R.string.ringtone_preparing))
                TextButton(onClick = { save(default = true) }, enabled = !busy) {
                    Text(stringResource(R.string.ringtone_set_default))
                }
                TextButton(onClick = { save(default = false) }, enabled = !busy) {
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

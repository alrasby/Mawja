package com.mawja.player.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.ui.R as Media3UiR
import com.mawja.player.R
import com.mawja.player.data.Track
import com.mawja.player.data.CustomEqualizer
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class AudioPlayerPanel { EQUALIZER, SPEED, LYRICS, DETAILS }

internal fun sharePlaybackFile(context: Context, uri: Uri) {
    runCatching {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = context.contentResolver.getType(uri) ?: "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, null))
    }.onFailure { Toast.makeText(context, R.string.player_share_failed, Toast.LENGTH_SHORT).show() }
}

@Composable
internal fun AudioPlayerTools(
    panel: AudioPlayerPanel,
    track: Track,
    durationMs: Long,
    positionMs: Long,
    player: Player?,
    onClose: () -> Unit,
) {
    val title = when (panel) {
        AudioPlayerPanel.EQUALIZER -> R.string.equalizer
        AudioPlayerPanel.SPEED -> Media3UiR.string.exo_controls_playback_speed
        AudioPlayerPanel.LYRICS -> R.string.player_lyrics
        AudioPlayerPanel.DETAILS -> R.string.player_details
    }
    GlassDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(title)) },
        text = {
            when (panel) {
                AudioPlayerPanel.EQUALIZER -> PlayerEqualizer()
                AudioPlayerPanel.SPEED -> if (player != null) PlaybackSpeedOptions(player, onClose) else Unit
                AudioPlayerPanel.LYRICS -> LocalLyrics(positionMs)
                AudioPlayerPanel.DETAILS -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(track.title, style = MaterialTheme.typography.titleLarge)
                    listOf(track.artist.ifBlank { track.subtitle }, track.album, track.folder)
                        .filter(String::isNotBlank).distinct().forEach { Text(it) }
                    if (durationMs > 0) Text(stringResource(R.string.player_length, formatTime(durationMs)))
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
internal fun PlaybackSpeedOptions(player: Player, onClose: () -> Unit) {
    val labels = LocalContext.current.resources.getStringArray(Media3UiR.array.exo_controls_playback_speeds)
    val speeds = listOf(.25f, .5f, .75f, 1f, 1.25f, 1.5f, 2f)
    for ((speed, label) in speeds.zip(labels.asList())) {
        VideoSettingOption(label, player.playbackParameters.speed == speed,
            enabled = player.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH)) {
            player.setPlaybackSpeed(speed)
            onClose()
        }
    }
}

@Composable
private fun PlayerEqualizer() {
    val prefs = LocalContainer.current.preferences
    val selected by prefs.equalizerPreset.collectAsStateWithLifecycle()
    var custom by remember(selected) { mutableStateOf(CustomEqualizer.parse(selected) ?: prefs.customEqualizer()) }
    Column {
        val presets = listOf(
            "off" to R.string.player_eq_off, "flat" to R.string.eq_flat, "bass" to R.string.eq_bass,
            "vocal" to R.string.eq_vocal, "treble" to R.string.eq_treble,
            "rock" to R.string.player_eq_rock, "pop" to R.string.player_eq_pop,
            custom.encode() to R.string.player_eq_custom,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(presets.size) { index ->
                val (preset, label) = presets[index]
                FilterChip(selected == preset, { prefs.setEqualizerPreset(preset) }, { Text(stringResource(label)) })
            }
        }
        for ((index, frequency) in CustomEqualizer.bandLabels.withIndex()) {
            GainSlider(frequency, custom.bands[index], -6f..6f) { value ->
                custom = custom.copy(bands = custom.bands.mapIndexed { band, gain -> if (band == index) value else gain })
            }
        }
        GainSlider(stringResource(R.string.player_eq_loudness), custom.loudness, 0f..6f) {
            custom = custom.copy(loudness = it)
        }
        TextButton(onClick = { prefs.setEqualizerPreset(custom.encode()) }) {
            Text(stringResource(R.string.player_eq_save))
        }
    }
}

@Composable
private fun GainSlider(label: String, value: Int, range: ClosedFloatingPointRange<Float>, onChange: (Int) -> Unit) {
    Text(stringResource(R.string.player_eq_level, label, value), style = MaterialTheme.typography.labelMedium)
    Slider(value.toFloat(), { onChange(it.roundToInt()) }, valueRange = range)
}

private data class Lyric(val timeMs: Long, val text: String)

@Composable
private fun LocalLyrics(positionMs: Long) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lyrics by remember { mutableStateOf<List<Lyric>?>(null) }
    var loading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            loading = true
            lyrics = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { input ->
                        val buffer = CharArray(65_537)
                        var size = 0
                        while (size < buffer.size) {
                            val count = input.read(buffer, size, buffer.size - size)
                            if (count <= 0) break
                            size += count
                        }
                        if (size == buffer.size) emptyList() else parseLyrics(String(buffer, 0, size))
                    }
                }.getOrNull().orEmpty()
            }
            loading = false
        }
    }
    TextButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !loading) {
        Text(stringResource(R.string.player_choose_lyrics))
    }
    val lines = lyrics
    if (lines.isNullOrEmpty()) {
        Text(stringResource(if (lines == null) R.string.player_lyrics_hint else R.string.player_lyrics_error))
    } else {
        val active = lines.indexOfLast { it.timeMs <= positionMs }
        val scroll = rememberLazyListState()
        LaunchedEffect(active) { if (active >= 0) scroll.scrollToItem(active) }
        LazyColumn(Modifier.heightIn(max = 300.dp), state = scroll) {
            itemsIndexed(lines) { index, line ->
                Text(line.text, Modifier.padding(vertical = 4.dp),
                    color = if (index == active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

private fun parseLyrics(text: String): List<Lyric> {
    val timestamp = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]""")
    return text.lineSequence().flatMap { line ->
        val words = line.substringAfterLast(']').trim()
        if (words.isBlank()) emptySequence()
        else timestamp.findAll(line).map { match ->
            val (minutes, seconds, fraction) = match.destructured
            Lyric(minutes.toLong() * 60_000 + seconds.toLong() * 1_000 +
                fraction.padEnd(3, '0').toLong(), words)
        }
    }.take(2_000).sortedBy { it.timeMs }.toList()
}

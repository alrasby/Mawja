package com.mawja.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mawja.player.R
import com.mawja.player.data.SourceType
import com.mawja.player.data.Track
import com.mawja.player.transcript.LocalTranscription
import com.mawja.player.transcript.TranscriptSegment
import com.mawja.player.transcript.matching
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun TranscriptDialog(
    track: Track,
    onSeek: (Long) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val initialLanguage = if (LocalConfiguration.current.locales[0].language == "ar") "ar" else "en"
    var language by remember { mutableStateOf(initialLanguage) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var modelReady by remember { mutableStateOf(false) }
    var segments by remember { mutableStateOf<List<TranscriptSegment>?>(null) }
    var query by remember { mutableStateOf("") }
    val results = remember(segments, query) { segments?.matching(query) }

    LaunchedEffect(Unit) { modelReady = LocalTranscription.hasModel(context) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.transcript_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (segments == null) {
                    Text(stringResource(R.string.transcript_privacy))
                    if (track.source == SourceType.PODCAST) {
                        Text(stringResource(R.string.transcript_episode_download))
                    }
                    if (!modelReady) Text(stringResource(R.string.transcript_model_download))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = language == "ar", enabled = !busy, onClick = { language = "ar" },
                            label = { Text(stringResource(R.string.transcript_arabic)) },
                        )
                        FilterChip(
                            selected = language == "en", enabled = !busy, onClick = { language = "en" },
                            label = { Text(stringResource(R.string.transcript_english)) },
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.transcript_search)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (results.isNullOrEmpty()) {
                        Text(stringResource(if (segments.isNullOrEmpty()) R.string.transcript_no_speech else R.string.transcript_no_matches))
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                            items(results) { segment ->
                                TextButton(onClick = { onSeek(segment.startMs) }) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text(formatTime(segment.startMs), style = MaterialTheme.typography.labelMedium)
                                        Text(segment.text)
                                    }
                                }
                            }
                        }
                    }
                }
                if (busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(stringResource(if (modelReady) R.string.transcript_processing else R.string.transcript_downloading))
                }
                if (failed) Text(stringResource(R.string.transcript_error), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            if (segments == null && !busy) {
                TextButton(onClick = {
                    busy = true
                    failed = false
                    scope.launch {
                        try {
                            LocalTranscription.installModel(context)
                            modelReady = true
                            segments = LocalTranscription.run(context, track, language)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            busy = false
                        }
                    }
                }) {
                    Text(stringResource(if (modelReady) R.string.transcript_start else R.string.transcript_download_start))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onClose) {
                Text(stringResource(if (busy) R.string.cancel else R.string.close))
            }
        },
    )
}

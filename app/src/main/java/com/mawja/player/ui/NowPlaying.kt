package com.mawja.player.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.graphics.Insets
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.VideoSize
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.ui.DefaultTrackNameProvider
import androidx.media3.ui.R as Media3UiR
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.mawja.player.R
import com.mawja.player.YouTubeFallbackActivity
import com.mawja.player.data.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

internal fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.getDefault(), "%d:%02d", total / 60, total % 60)
}

/** Picks a dark tone from the artwork so the player screen takes on the cover's colour. */
@Composable
private fun rememberArtworkColor(url: String?, fallback: Color): Color {
    val context = LocalContext.current
    var target by remember(url) { mutableStateOf(fallback) }
    LaunchedEffect(url) {
        if (url == null) return@LaunchedEffect
        val request = ImageRequest.Builder(context).data(url).allowHardware(false).size(128).build()
        val bitmap = (context.imageLoader.execute(request) as? SuccessResult)
            ?.drawable?.let { (it as? BitmapDrawable)?.bitmap }
            ?: return@LaunchedEffect
        val palette = withContext(Dispatchers.Default) { Palette.from(bitmap).generate() }
        target = Color(palette.getDarkMutedColor(palette.getDominantColor(fallback.toArgb())))
    }
    return animateColorAsState(target, tween(600), label = "artworkColor").value
}

@Composable
fun MiniPlayer(onOpen: () -> Unit) {
    val container = LocalContainer.current
    val state by container.player.state.collectAsStateWithLifecycle()
    val track = state.track ?: return
    val colors = MaterialTheme.colorScheme

    val accent = rememberArtworkColor(track.artworkUrl, colors.primary)
    Column(
        Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .glassSurface(RoundedCornerShape(26.dp), accent)
            .clickable(onClick = onOpen),
    ) {
        Column {
            if (!track.isLive && state.durationMs > 0) {
                LinearProgressIndicator(
                    progress = { (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                )
            }
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(track.artworkUrl, track.source, Modifier.size(44.dp), corner = 8.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurface,
                    )
                    Text(
                        state.liveText ?: track.subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                IconButton(onClick = container.player::toggle) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                            tint = colors.onSurface,
                        )
                    }
                }
                IconButton(onClick = container.player::stop) {
                    Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.stop), tint = colors.onSurface)
                }
                IconButton(onClick = container.player::next) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.next), tint = colors.onSurface)
                }
            }
        }
    }
}

@Composable
fun NowPlayingScreen(onClose: () -> Unit) {
    val container = LocalContainer.current
    val player = container.player
    val context = LocalContext.current
    val state by player.state.collectAsStateWithLifecycle()
    val renderPlayer = player.controllerState.collectAsStateWithLifecycle().value
    val favorites by container.library.favorites.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val track = state.track

    LaunchedEffect(track == null) { if (track == null) onClose() }
    if (track == null) return

    val tint = rememberArtworkColor(track.artworkUrl, colors.surfaceVariant)
    val isFavorite = favorites.any { it.id == track.id }
    var showSleep by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var audioPanel by remember(track.id) { mutableStateOf<AudioPlayerPanel?>(null) }
    val shareUri = track.playbackUri?.let(android.net.Uri::parse)?.takeIf {
        track.source == SourceType.LOCAL && it.scheme == "content"
    }
    val ringtoneUri = track.playbackUri?.let(android.net.Uri::parse)?.takeIf {
        track.source == SourceType.LOCAL && !track.isLive && (it.scheme == "content" || it.scheme == "file")
    }
    var showRingtone by rememberSaveable(track.id) { mutableStateOf(false) }
    if (android.os.Build.VERSION.SDK_INT >= 29 && ringtoneUri != null && showRingtone) {
        RingtoneDialog(ringtoneUri, track.title, state.durationMs, state.positionMs, player::pause) { showRingtone = false }
    }
    val queue by player.queue.collectAsStateWithLifecycle()
    var fullscreen by rememberSaveable(track.id) { mutableStateOf(false) }
    var zoom by rememberSaveable(track.id) { mutableStateOf(false) }
    var videoRatio by remember(renderPlayer, track.id) { mutableFloatStateOf(16f / 9f) }
    DisposableEffect(renderPlayer, track.id) {
        fun updateSize(size: VideoSize) {
            if (size.width > 0 && size.height > 0) {
                videoRatio = (size.width * size.pixelWidthHeightRatio / size.height)
                    .takeIf { it.isFinite() && it > 0f } ?: (16f / 9f)
            }
        }
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) = updateSize(videoSize)
        }
        renderPlayer?.let { updateSize(it.videoSize); it.addListener(listener) }
        onDispose { renderPlayer?.removeListener(listener) }
    }
    var dragging by remember(track.id) { mutableStateOf(false) }
    var dragValue by remember(track.id) { mutableFloatStateOf(0f) }
    val showRestart = !track.isLive && track.source == SourceType.LOCAL &&
        state.durationMs >= com.mawja.player.playback.MIN_RESUME_DURATION_MS

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(tint, colors.background)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = if (track.isVideo) 20.dp else 16.dp),
    ) {
        val fontScale = LocalDensity.current.fontScale
        val coverBudget = (maxHeight - 336.dp - (80 * (fontScale - 1f).coerceAtLeast(0f)).dp)
            .coerceIn(96.dp, 440.dp)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.close), tint = colors.onBackground)
                }
                Spacer(Modifier.weight(1f))
                if (showRestart) {
                    IconButton(onClick = { player.seekTo(0L) }) {
                        Icon(Icons.Rounded.Replay, stringResource(R.string.playback_start_over))
                    }
                }
                if (!track.isVideo) {
                    IconButton(onClick = player::stop) {
                        Icon(Icons.Rounded.Stop, stringResource(R.string.stop))
                    }
                }
                if (android.os.Build.VERSION.SDK_INT >= 29 && ringtoneUri != null) {
                    IconButton(onClick = { showRingtone = true }) {
                        Icon(Icons.Rounded.Notifications, stringResource(R.string.ringtone_action))
                    }
                }
                IconButton(onClick = { showSleep = true }) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = stringResource(R.string.sleep_timer),
                        tint = if (state.sleepRemainingMs > 0) colors.primary else colors.onBackground,
                    )
                }
                IconButton(onClick = { scope.launch { container.library.toggleFavorite(track) } }) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = stringResource(R.string.favorite),
                        tint = if (isFavorite) colors.primary else colors.onBackground,
                    )
                }
            }

            val contentScroll = key(track.isVideo) { rememberScrollState() }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(contentScroll),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(4.dp))
                if (track.isVideo && renderPlayer != null) {
                    BoxWithConstraints(Modifier.fillMaxWidth(0.92f)) {
                        val cap = minOf(400.dp,
                            (LocalConfiguration.current.screenHeightDp.dp * 0.55f).coerceAtLeast(96.dp))
                        val previewHeight = (maxWidth / videoRatio).coerceIn(96.dp, cap)
                        // Set a real bounded height instead of conflicting fixed-width /
                        // aspect-ratio constraints, which overflowed after rotation.
                        Box(Modifier.fillMaxWidth().height(previewHeight)
                            .clip(RoundedCornerShape(24.dp)).background(Color.Black)) {
                            // Only one view owns the controller's video surface at a time.
                            if (!fullscreen) VideoPlayerSurface(renderPlayer, Modifier.fillMaxSize())
                            IconButton(
                                onClick = { fullscreen = true },
                                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape),
                            ) {
                                Icon(Icons.Rounded.Fullscreen, stringResource(R.string.video_fullscreen), tint = Color.White)
                            }
                        }
                    }
                } else {
                    Artwork(
                        track.artworkUrl,
                        track.source,
                        Modifier.widthIn(max = coverBudget).fillMaxWidth().aspectRatio(1f),
                        corner = 28.dp,
                    )
                }
                Spacer(Modifier.height(10.dp))

                Text(
                    track.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                val secondLine = state.liveText ?: track.subtitle
                if (secondLine.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        secondLine,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.fillMaxWidth().glassSurface(RoundedCornerShape(28.dp), tint)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (track.isLive) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.primaryContainer)
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(colors.primary))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.live), color = colors.onPrimaryContainer, style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        val duration = state.durationMs.coerceAtLeast(1L).toFloat()
                        Slider(
                            value = if (dragging) dragValue else state.positionMs.toFloat().coerceIn(0f, duration),
                            onValueChange = { dragging = true; dragValue = it },
                            onValueChangeFinished = {
                                player.seekTo(dragValue.toLong())
                                dragging = false
                            },
                            valueRange = 0f..duration,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(formatTime(if (dragging) dragValue.toLong() else state.positionMs), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            Text(formatTime(state.durationMs), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!track.isLive) {
                            IconButton(onClick = player::toggleShuffle) {
                                Icon(
                                    Icons.Rounded.Shuffle,
                                    contentDescription = stringResource(R.string.shuffle),
                                    tint = if (state.shuffle) colors.primary else colors.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(onClick = player::previous, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.previous), tint = colors.onBackground, modifier = Modifier.size(36.dp))
                        }
                        FilledIconButton(onClick = player::toggle, modifier = Modifier.size(60.dp)) {
                            if (state.isBuffering) {
                                CircularProgressIndicator(Modifier.size(32.dp), color = colors.onPrimary, strokeWidth = 3.dp)
                            } else {
                                Icon(
                                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                                    modifier = Modifier.size(40.dp),
                                )
                            }
                        }
                        IconButton(onClick = player::next, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.next), tint = colors.onBackground, modifier = Modifier.size(36.dp))
                        }
                        if (!track.isLive) {
                            IconButton(onClick = player::cycleRepeat) {
                                Icon(
                                    if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = stringResource(R.string.repeat),
                                    tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) colors.primary else colors.onSurfaceVariant,
                                )
                            }
                        }
                        if (track.isVideo) {
                            IconButton(onClick = player::stop) {
                                Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.stop), tint = colors.onSurfaceVariant)
                            }
                        }
                    }

                }

                if (!track.isVideo) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        IconButton(onClick = { audioPanel = AudioPlayerPanel.EQUALIZER }) {
                            Icon(Icons.Rounded.Equalizer, stringResource(R.string.equalizer))
                        }
                        if (!track.isLive && renderPlayer != null) {
                            IconButton(onClick = { audioPanel = AudioPlayerPanel.SPEED }) {
                                Icon(Icons.Rounded.Speed, stringResource(Media3UiR.string.exo_controls_playback_speed))
                            }
                        }
                        if (track.source == SourceType.LOCAL) {
                            IconButton(onClick = { audioPanel = AudioPlayerPanel.LYRICS }) {
                                Icon(Icons.Rounded.Lyrics, stringResource(R.string.player_lyrics))
                            }
                        }
                        if (shareUri != null) {
                            IconButton(onClick = { sharePlaybackFile(context, shareUri) }) {
                                Icon(Icons.Rounded.Share, stringResource(R.string.player_share_file))
                            }
                        }
                        IconButton(onClick = { audioPanel = AudioPlayerPanel.DETAILS }) {
                            Icon(Icons.Rounded.Info, stringResource(R.string.player_details))
                        }
                        IconButton(onClick = { showQueue = true }, enabled = queue.titles.isNotEmpty()) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.playback_queue))
                        }
                    }
                }

                if (track.isVideo && queue.titles.size > 1) {
                    TextButton(onClick = { showQueue = true }) {
                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.playback_queue))
                    }
                }

                if (state.error != null) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        stringResource(R.string.playback_error),
                        color = colors.error,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    if (track.source == SourceType.YOUTUBE) {
                        TextButton(
                            onClick = {
                                val videoId = track.id.removePrefix("yt:")
                                context.startActivity(
                                    Intent(context, YouTubeFallbackActivity::class.java)
                                        .putExtra(YouTubeFallbackActivity.EXTRA_VIDEO_ID, videoId),
                                )
                            },
                        ) {
                            Text(stringResource(R.string.open_youtube_official))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (fullscreen && track.isVideo && renderPlayer != null) {
        FullscreenVideo(
            renderPlayer = renderPlayer,
            allowPictureAdjustment = track.source == SourceType.LOCAL,
            zoom = zoom,
            onToggleZoom = { zoom = !zoom },
            onExitFullscreen = { fullscreen = false },
            onBack = {
                fullscreen = false
                onClose()
            },
        )
    }

    audioPanel?.let { panel ->
        AudioPlayerTools(panel, track, state.durationMs, state.positionMs, renderPlayer) { audioPanel = null }
    }
    if (showQueue) {
        GlassDialog(
            onDismissRequest = { showQueue = false },
            title = { Text(stringResource(R.string.player_queue_count, queue.titles.size)) },
            text = {
                val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                LaunchedEffect(queue.currentIndex) {
                    if (queue.currentIndex in queue.titles.indices) listState.scrollToItem(queue.currentIndex)
                }
                LazyColumn(Modifier.heightIn(max = 440.dp), state = listState) {
                    itemsIndexed(queue.titles) { index, title ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                title,
                                modifier = Modifier.weight(1f).clickable {
                                    player.playQueueItem(index)
                                    showQueue = false
                                }.padding(vertical = 10.dp),
                                fontWeight = if (index == queue.currentIndex) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = if (index == queue.currentIndex) colors.primary else colors.onSurface,
                            )
                            IconButton(onClick = { player.moveQueueItem(index, index - 1) }, enabled = index > 0) {
                                Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.queue_move_up, title))
                            }
                            IconButton(onClick = { player.moveQueueItem(index, index + 1) }, enabled = index < queue.titles.lastIndex) {
                                Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.queue_move_down, title))
                            }
                            IconButton(onClick = { player.removeQueueItem(index) }, enabled = index != queue.currentIndex) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.queue_remove, title))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showQueue = false }) { Text(stringResource(R.string.close)) } },
        )
    }

    if (showSleep) {
        SleepTimerDialog(
            remainingMs = state.sleepRemainingMs,
            onPick = { minutes ->
                player.startSleepTimer(minutes)
                showSleep = false
            },
            onDismiss = { showSleep = false },
        )
    }
}

@Composable
@SuppressLint("UnsafeOptInUsageError")
private fun VideoPlayerSurface(
    renderPlayer: Player?,
    modifier: Modifier,
    zoom: Boolean = false,
    controllerInsets: Insets? = null,
    pictureAdjustment: VideoPictureAdjustment = VideoPictureAdjustment.ORIGINAL,
    onSurface: ((View?) -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
) {
    AndroidView(
        modifier = modifier.background(Color.Black),
        factory = { context ->
            val playerView = if (pictureAdjustment == VideoPictureAdjustment.ORIGINAL) PlayerView(context)
                else LayoutInflater.from(context).inflate(R.layout.enhanced_video_player, null) as PlayerView
            playerView.apply {
                useController = false
                if (onSettings != null) {
                    findViewById<View>(Media3UiR.id.exo_settings).setOnClickListener { onSettings() }
                }
                setEnableComposeSurfaceSyncWorkaround(true)
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            }
        },
        update = { view ->
            view.useController = controllerInsets != null
            if (controllerInsets != null) {
                // Inset the controller without shrinking the video surface.
                val controller = view.findViewById<View>(Media3UiR.id.exo_controller)
                val params = controller.layoutParams as FrameLayout.LayoutParams
                if (params.leftMargin != controllerInsets.left ||
                    params.topMargin != controllerInsets.top ||
                    params.rightMargin != controllerInsets.right ||
                    params.bottomMargin != controllerInsets.bottom
                ) {
                    params.setMargins(
                        controllerInsets.left, controllerInsets.top,
                        controllerInsets.right, controllerInsets.bottom,
                    )
                    controller.layoutParams = params
                }
            }
            view.resizeMode = if (zoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            view.player = renderPlayer
            (view.videoSurfaceView as? TextureView)?.setLayerPaint(pictureAdjustment.paint())
            onSurface?.invoke(view.videoSurfaceView)
        },
        onRelease = { view -> view.player = null },
    )
}

/** A separate window keeps immersive system bars scoped to fullscreen. */
@Composable
private fun FullscreenVideo(
    renderPlayer: Player,
    allowPictureAdjustment: Boolean,
    zoom: Boolean,
    onToggleZoom: () -> Unit,
    onExitFullscreen: () -> Unit,
    onBack: () -> Unit,
) {
    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as DialogWindowProvider).window
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.BLACK))
            val insets = WindowCompat.getInsetsController(window, view)
            insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insets.hide(WindowInsetsCompat.Type.systemBars())
            onDispose { insets.show(WindowInsetsCompat.Type.systemBars()) }
        }
        var showSettings by rememberSaveable { mutableStateOf(false) }
        var pictureAdjustment by rememberSaveable { mutableStateOf(VideoPictureAdjustment.ORIGINAL) }
        var videoSurface by remember { mutableStateOf<View?>(null) }
        val useEnhancedSurface = pictureAdjustment != VideoPictureAdjustment.ORIGINAL
        val safeInsets = WindowInsets.statusBarsIgnoringVisibility
            .union(WindowInsets.navigationBarsIgnoringVisibility)
            .union(WindowInsets.displayCutout)
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val controllerInsets = Insets.of(
            safeInsets.getLeft(density, layoutDirection),
            safeInsets.getTop(density),
            safeInsets.getRight(density, layoutDirection),
            safeInsets.getBottom(density) + with(density) { 16.dp.roundToPx() },
        )
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            key(useEnhancedSurface) {
                VideoPlayerSurface(
                    renderPlayer, Modifier.fillMaxSize(), zoom, controllerInsets, pictureAdjustment,
                    onSurface = { videoSurface = it },
                    onSettings = { showSettings = true },
                )
            }
            Box(Modifier.fillMaxSize().windowInsetsPadding(safeInsets).padding(8.dp)) {
                IconButton(
                    onClick = onToggleZoom,
                    modifier = Modifier.align(Alignment.TopStart)
                        .background(
                            if (zoom) Color.White.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.65f),
                            CircleShape,
                        ),
                ) {
                    Icon(
                        Icons.Rounded.AspectRatio,
                        stringResource(if (zoom) R.string.video_fit else R.string.video_zoom),
                        tint = if (zoom) Color.Black else Color.White,
                    )
                }
                IconButton(
                    onClick = onExitFullscreen,
                    modifier = Modifier.align(Alignment.TopEnd)
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape),
                ) {
                    Icon(Icons.Rounded.FullscreenExit, stringResource(R.string.video_exit_fullscreen), tint = Color.White)
                }
            }
        }
        if (showSettings) VideoPlaybackSettings(
            player = renderPlayer,
            allowPictureAdjustment = allowPictureAdjustment,
            pictureAdjustment = pictureAdjustment,
            onSetPicture = { pictureAdjustment = it },
            analyzePicture = { analyzeVideoPicture(videoSurface) },
            onClose = { showSettings = false },
        )
    }
}

private enum class VideoSettingsPage { MAIN, SPEED, AUDIO, PICTURE }

@Composable
@SuppressLint("UnsafeOptInUsageError")
private fun VideoPlaybackSettings(
    player: Player,
    allowPictureAdjustment: Boolean,
    pictureAdjustment: VideoPictureAdjustment,
    onSetPicture: (VideoPictureAdjustment) -> Unit,
    analyzePicture: suspend () -> VideoPictureAdjustment?,
    onClose: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(VideoSettingsPage.MAIN) }
    val resources = LocalContext.current.resources
    val scope = rememberCoroutineScope()
    var analyzing by remember { mutableStateOf(false) }
    var automaticResult by remember { mutableStateOf<VideoPictureAdjustment?>(null) }
    var analysisFailed by remember { mutableStateOf(false) }
    val names = remember(resources) { DefaultTrackNameProvider(resources) }
    val tracks = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
    val speedLabel = stringResource(Media3UiR.string.exo_controls_playback_speed)
    val audioLabel = stringResource(Media3UiR.string.exo_track_selection_title_audio)
    val back = { if (page == VideoSettingsPage.MAIN || analyzing) onClose() else page = VideoSettingsPage.MAIN }
    GlassDialog(
        onDismissRequest = back,
        title = {
            Text(when (page) {
                VideoSettingsPage.MAIN -> stringResource(R.string.settings)
                VideoSettingsPage.SPEED -> speedLabel
                VideoSettingsPage.AUDIO -> audioLabel
                VideoSettingsPage.PICTURE -> stringResource(R.string.video_picture)
            })
        },
        text = {
            when (page) {
                VideoSettingsPage.MAIN -> {
                    TextButton(
                        onClick = { page = VideoSettingsPage.SPEED },
                        enabled = player.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH),
                    ) { Text(speedLabel) }
                    TextButton(
                        onClick = { page = VideoSettingsPage.AUDIO },
                        enabled = tracks.isNotEmpty() && player.isCommandAvailable(Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS),
                    ) { Text(audioLabel) }
                    if (allowPictureAdjustment) {
                        TextButton(onClick = { page = VideoSettingsPage.PICTURE }) {
                            Text(stringResource(R.string.video_picture))
                        }
                    }
                }
                VideoSettingsPage.SPEED -> PlaybackSpeedOptions(player, onClose)
                VideoSettingsPage.PICTURE -> {
                    TextButton(
                        enabled = !analyzing,
                        onClick = {
                            scope.launch {
                                analyzing = true
                                analysisFailed = false
                                val result = analyzePicture()
                                automaticResult = result
                                analysisFailed = result == null
                                if (result != null) onSetPicture(result)
                                analyzing = false
                            }
                        },
                    ) { Text(stringResource(if (analyzing) R.string.video_picture_analyzing else R.string.video_picture_auto)) }
                    automaticResult?.let { result ->
                        Text(stringResource(R.string.video_picture_auto_result, stringResource(result.label)))
                    }
                    if (analysisFailed) Text(stringResource(R.string.video_picture_unavailable))
                    for (adjustment in VideoPictureAdjustment.entries) {
                        VideoSettingOption(
                            stringResource(adjustment.label),
                            adjustment == pictureAdjustment,
                            enabled = !analyzing,
                        ) {
                            automaticResult = null
                            analysisFailed = false
                            onSetPicture(adjustment)
                        }
                    }
                }
                VideoSettingsPage.AUDIO -> {
                    val parameters = player.trackSelectionParameters
                    val automatic = parameters.overrides.values.none { it.type == C.TRACK_TYPE_AUDIO }
                    VideoSettingOption(stringResource(Media3UiR.string.exo_track_selection_auto), automatic) {
                        if (player.isCommandAvailable(Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS)) {
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                .build()
                        }
                        onClose()
                    }
                    for (group in tracks) {
                        for (index in 0 until group.length) {
                            if (!group.isTrackSupported(index)) continue
                            val override = parameters.overrides[group.mediaTrackGroup]
                            VideoSettingOption(names.getTrackName(group.getTrackFormat(index)), override?.trackIndices?.contains(index) == true) {
                                if (player.isCommandAvailable(Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS)) {
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
                                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                        .build()
                                }
                                onClose()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = back) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
internal fun VideoSettingOption(label: String, isSelected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).selectable(isSelected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = null, enabled = enabled)
        Text(label, Modifier.padding(12.dp))
    }
}

@Composable
private fun SleepTimerDialog(remainingMs: Long, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sleep_timer)) },
        text = {
            Column {
                if (remainingMs > 0) {
                    Text(
                        stringResource(R.string.sleep_left, formatTime(remainingMs)),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                listOf(15, 30, 45, 60, 90).forEach { minutes ->
                    TextButton(onClick = { onPick(minutes) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.sleep_minutes, minutes))
                    }
                }
                if (remainingMs > 0) {
                    TextButton(onClick = { onPick(0) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.sleep_off))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

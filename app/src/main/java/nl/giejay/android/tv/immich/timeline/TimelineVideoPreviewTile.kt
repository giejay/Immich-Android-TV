package nl.giejay.android.tv.immich.timeline

import android.annotation.SuppressLint
import android.graphics.Color
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.api.util.ApiUtil
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme
import timber.log.Timber

private const val VIDEO_PREVIEW_DELAY_MS = 350L
private const val COUNTDOWN_INTERVAL_MS = 250L
private const val DURATION_ICON_DP = 11
private const val MILLIS_PER_SECOND = 1000L

@Composable
internal fun TimelineVideoPreviewTile(
    asset: TimelineAsset,
    hostName: String,
    apiKey: String,
    loadEdited: Boolean,
    forceOriginalVideo: Boolean,
    isFocused: Boolean,
    modifier: Modifier = Modifier,
) {
    val totalSeconds = remember(asset.duration) { TimelineVideoDuration.parseSeconds(asset.duration) ?: 0L }
    val isStarted = rememberIsLifecycleStarted()
    var remainingSeconds by remember(asset.id, totalSeconds) { mutableLongStateOf(totalSeconds) }
    var previewActive by remember(asset.id) { mutableStateOf(false) }
    var firstFrameRendered by remember(asset.id) { mutableStateOf(false) }

    LaunchedEffect(isFocused, isStarted, asset.id) {
        if (!isFocused || !isStarted) {
            previewActive = false
            firstFrameRendered = false
            remainingSeconds = totalSeconds
        } else {
            delay(VIDEO_PREVIEW_DELAY_MS)
            previewActive = true
        }
    }

    val thumbnailUrl = remember(hostName, asset.id, loadEdited) {
        ApiUtil.getThumbnailUrl(hostName, asset.id, "thumbnail", loadEdited)
    }

    Box(modifier = modifier) {
        if (previewActive && !LocalInspectionMode.current && hostName.isNotBlank()) {
            val videoUrl = remember(hostName, asset.id, forceOriginalVideo) {
                val path = if (forceOriginalVideo) "original" else "video/playback"
                "${hostName.lowercase().trimEnd('/')}/api/assets/${asset.id}/$path"
            }
            InlineMutedVideoPlayer(
                assetId = asset.id,
                videoUrl = videoUrl,
                apiKey = apiKey,
                totalSeconds = totalSeconds,
                onFirstFrame = { firstFrameRendered = true },
                onRemainingSeconds = { remainingSeconds = it },
                onFailed = {
                    firstFrameRendered = false
                    previewActive = false
                },
            )
        }
        ImmichAsyncImage(
            url = thumbnailUrl,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (firstFrameRendered) 0f else 1f),
        )
        if (totalSeconds > 0L) {
            VideoDurationBadge(
                seconds = remainingSeconds,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(ImmichTheme.spacing.xs),
            )
        }
    }
}

@Composable
private fun rememberIsLifecycleStarted(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> isStarted = true
                Lifecycle.Event.ON_STOP -> isStarted = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return isStarted
}

@SuppressLint("UnsafeOptInUsageError")
@Composable
private fun InlineMutedVideoPlayer(
    assetId: String,
    videoUrl: String,
    apiKey: String,
    totalSeconds: Long,
    onFirstFrame: () -> Unit,
    onRemainingSeconds: (Long) -> Unit,
    onFailed: () -> Unit,
) {
    val context = LocalContext.current
    var player by remember { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(videoUrl, apiKey) {
        val created = runCatching {
            val dataSourceFactory = DefaultHttpDataSource.Factory()
                .setDefaultRequestProperties(mapOf("x-api-key" to apiKey))
            val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(Uri.parse(videoUrl)))
            ExoPlayer.Builder(context.applicationContext).build().apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_ONE
                setMediaSource(mediaSource, 0L)
                prepare()
                playWhenReady = true
            }
        }.getOrNull()
        if (created == null) {
            onFailed()
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onRenderedFirstFrame() = onFirstFrame()
                override fun onPlayerError(error: PlaybackException) {
                    Timber.w(error, "Timeline focus video preview failed for %s", assetId)
                    onFailed()
                }
            }
            created.addListener(listener)
            player = created
            onDispose {
                created.removeListener(listener)
                created.release()
                player = null
            }
        }
    }

    val activePlayer = player ?: return
    LaunchedEffect(activePlayer, totalSeconds) {
        while (true) {
            if (activePlayer.isPlaying) {
                val remaining = totalSeconds - activePlayer.currentPosition / MILLIS_PER_SECOND
                onRemainingSeconds(remaining.coerceAtLeast(0L))
            }
            delay(COUNTDOWN_INTERVAL_MS)
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(Color.TRANSPARENT)
                setBackgroundColor(Color.TRANSPARENT)
                this.player = activePlayer
            }
        },
        update = { view -> view.player = activePlayer },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun VideoDurationBadge(
    seconds: Long,
    modifier: Modifier = Modifier,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Row(
        modifier = modifier
            .clip(ImmichTheme.shapes.pill)
            .background(colors.scrim)
            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bento_play),
            contentDescription = stringResource(R.string.asset_badge_video),
            tint = colors.onSurface,
            modifier = Modifier.size(DURATION_ICON_DP.dp),
        )
        Text(
            text = TimelineVideoDuration.format(seconds),
            style = ImmichTheme.typography.caption,
            color = colors.onSurface,
        )
    }
}

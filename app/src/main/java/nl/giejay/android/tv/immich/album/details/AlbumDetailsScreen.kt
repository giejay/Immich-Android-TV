package nl.giejay.android.tv.immich.album.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.AssetGridContent
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val HERO_HEIGHT_DP = 216
private const val SCRIM_START_ALPHA = 0.92f
private const val SCRIM_MID_ALPHA = 0.58f
private const val SCRIM_MID_STOP = 0.55f

@Composable
fun AlbumDetailsScreen(
    state: AlbumDetailsUiState,
    onAction: (AlbumDetailsAction) -> Unit,
    onPlaySlideshow: (shuffle: Boolean) -> Unit,
    onOpenAsset: (assetId: String) -> Unit,
    modifier: Modifier = Modifier,
    focusedAssetId: String? = null,
    onFocusedAssetConsumed: () -> Unit = {},
) {
    val spacing = ImmichTheme.spacing
    val playRequester = remember { FocusRequester() }

    LaunchedEffect(state.isLoading, focusedAssetId) {
        if (!state.isLoading && focusedAssetId == null) {
            runCatching { playRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .testTag("album_details_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.screenVertical),
    ) {
        when {
            state.isLoading && state.dayGroups.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.dayGroups.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.album_details_error_title) },
                onRetry = { onAction(AlbumDetailsAction.Refresh) },
            )
            else -> AssetGridContent(
                dayGroups = state.dayGroups,
                hasMore = state.hasMore,
                isLoadingMore = state.isLoadingMore,
                onLoadMore = { onAction(AlbumDetailsAction.LoadMore) },
                onClickAsset = onOpenAsset,
                focusedAssetId = focusedAssetId,
                onFocusedAssetConsumed = onFocusedAssetConsumed,
                headerContent = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AlbumHeroBanner(
                            state = state,
                            playRequester = playRequester,
                            onAction = onAction,
                            onPlaySlideshow = onPlaySlideshow,
                        )
                        if (state.dayGroups.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = spacing.xl),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.album_details_empty),
                                    style = ImmichTheme.typography.subtitle,
                                    color = ImmichTheme.colors.muted,
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumHeroBanner(
    state: AlbumDetailsUiState,
    playRequester: FocusRequester,
    onAction: (AlbumDetailsAction) -> Unit,
    onPlaySlideshow: (shuffle: Boolean) -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(HERO_HEIGHT_DP.dp)
            .clip(ImmichTheme.shapes.tile)
            .background(colors.surface),
    ) {
        ImmichAsyncImage(
            url = state.heroThumbnailUrl,
            contentDescription = state.albumName,
            fallbackLabel = state.albumName,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to colors.background.copy(alpha = SCRIM_START_ALPHA),
                        SCRIM_MID_STOP to colors.background.copy(alpha = SCRIM_MID_ALPHA),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "‹ " + stringResource(R.string.albums),
                style = ImmichTheme.typography.label,
                color = colors.muted,
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = state.albumName,
                    style = ImmichTheme.typography.display,
                    color = colors.onBackground,
                    maxLines = 1,
                )
                AlbumMetadataLine(state = state)
                Spacer(modifier = Modifier.height(spacing.xs))
                AlbumActionBar(
                    state = state,
                    playRequester = playRequester,
                    onAction = onAction,
                    onPlaySlideshow = onPlaySlideshow,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumActionBar(
    state: AlbumDetailsUiState,
    playRequester: FocusRequester,
    onAction: (AlbumDetailsAction) -> Unit,
    onPlaySlideshow: (shuffle: Boolean) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        TvPillButton(
            label = "▶ " + stringResource(R.string.album_play_slideshow),
            onClick = { onPlaySlideshow(false) },
            emphasized = true,
            modifier = Modifier
                .focusRequester(playRequester)
                .testTag("album_play_slideshow"),
        )
        TvChip(
            label = stringResource(R.string.album_shuffle),
            selected = false,
            onClick = { onPlaySlideshow(true) },
            modifier = Modifier.testTag("album_shuffle"),
        )
        TvChip(
            label = stringResource(state.sortOrder.titleRes),
            selected = false,
            onClick = { onAction(AlbumDetailsAction.CycleSort) },
            modifier = Modifier.testTag("album_sort_chip"),
        )
        TvChip(
            label = stringResource(state.contentType.titleRes),
            selected = false,
            onClick = { onAction(AlbumDetailsAction.CycleContentType) },
            modifier = Modifier.testTag("album_filter_chip"),
        )
        TvChip(
            label = "★ " + stringResource(R.string.album_favorites_chip),
            selected = state.favoritesOnly,
            onClick = { onAction(AlbumDetailsAction.ToggleFavoritesOnly) },
            modifier = Modifier.testTag("album_favorites_chip"),
        )
        TvChip(
            label = stringResource(
                if (state.isScreensaverAlbum) {
                    R.string.album_screensaver_active
                } else {
                    R.string.album_use_as_screensaver
                },
            ),
            selected = state.isScreensaverAlbum,
            onClick = { onAction(AlbumDetailsAction.ToggleUseAsScreensaver) },
            modifier = Modifier.testTag("album_screensaver_chip"),
        )
    }
}

@Composable
private fun AlbumMetadataLine(state: AlbumDetailsUiState) {
    val parts = buildList {
        val mediaParts = buildList {
            if (state.photoCount > 0) add(stringResource(R.string.album_photos_count, state.photoCount))
            if (state.videoCount > 0) add(stringResource(R.string.album_videos_count, state.videoCount))
        }
        if (mediaParts.isNotEmpty()) add(mediaParts.joinToString(" · "))
        state.dateRangeLabel?.let { add(it) }
        state.locationLabel?.let { add(it) }
    }
    if (parts.isEmpty()) return
    Text(
        text = parts.joinToString(" • "),
        style = ImmichTheme.typography.subtitle,
        color = ImmichTheme.colors.muted,
    )
}

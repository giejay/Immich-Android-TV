package nl.giejay.android.tv.immich.assets.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.AssetGridContent
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

/**
 * The shared grid for the photo feeds. Chips write to preferences, so the reload they trigger
 * arrives through [state] and the grid stays mounted while the new page loads.
 */
@Composable
fun AssetFeedScreen(
    state: AssetFeedUiState,
    onAction: (AssetFeedAction) -> Unit,
    onPlaySlideshow: (shuffle: Boolean) -> Unit,
    onOpenAsset: (assetId: String) -> Unit,
    modifier: Modifier = Modifier,
    focusedAssetId: String? = null,
    onFocusedAssetConsumed: () -> Unit = {},
) {
    val spacing = ImmichTheme.spacing
    val playRequester = remember { FocusRequester() }

    InitialPlayFocus(
        playRequester = playRequester,
        isLoading = state.isLoading,
        focusedAssetId = focusedAssetId,
    )

    Box(
        modifier = modifier
            .testTag("asset_feed_${state.source.name}")
            .fillMaxSize()
            .focusEntryTarget { playRequester }
            .background(ImmichTheme.colors.background)
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.screenVertical),
    ) {
        when {
            state.isLoading && state.dayGroups.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.dayGroups.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.asset_feed_error_title) },
                onRetry = { onAction(AssetFeedAction.Refresh) },
            )
            else -> AssetGridContent(
                dayGroups = state.dayGroups,
                hasMore = state.hasMore,
                isLoadingMore = state.isLoadingMore,
                onLoadMore = { onAction(AssetFeedAction.LoadMore) },
                onClickAsset = onOpenAsset,
                focusedAssetId = focusedAssetId,
                onFocusedAssetConsumed = onFocusedAssetConsumed,
                headerContent = {
                    AssetFeedHeader(
                        state = state,
                        playRequester = playRequester,
                        onAction = onAction,
                        onPlaySlideshow = onPlaySlideshow,
                    )
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Claims focus for the play button once. Re-asking on every reload (or when a restored asset id is
 * consumed) would yank the D-pad off a chip and make the next Center press start the slideshow.
 */
@Composable
private fun InitialPlayFocus(
    playRequester: FocusRequester,
    isLoading: Boolean,
    focusedAssetId: String?,
) {
    var focusPlaced by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading, focusedAssetId) {
        if (focusedAssetId != null) {
            focusPlaced = true
            return@LaunchedEffect
        }
        if (focusPlaced || isLoading) return@LaunchedEffect
        focusPlaced = true
        runCatching { playRequester.requestFocus() }
    }
}

@Composable
private fun AssetFeedHeader(
    state: AssetFeedUiState,
    playRequester: FocusRequester,
    onAction: (AssetFeedAction) -> Unit,
    onPlaySlideshow: (shuffle: Boolean) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
            Text(
                text = stringResource(state.source.titleRes),
                style = ImmichTheme.typography.display,
                color = ImmichTheme.colors.onBackground,
            )
            FeedSubtitle(state = state)
        }
        FeedActionBar(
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
                    text = stringResource(R.string.asset_feed_empty),
                    style = ImmichTheme.typography.subtitle,
                    color = ImmichTheme.colors.muted,
                )
            }
        }
    }
}

@Composable
private fun FeedSubtitle(state: AssetFeedUiState) {
    val subtitle = when (state.source) {
        AssetFeedSource.PHOTOS, AssetFeedSource.RANDOM -> null
        AssetFeedSource.RECENT -> stringResource(R.string.asset_feed_recent_subtitle, state.monthsBack)
        AssetFeedSource.SEASONAL ->
            stringResource(R.string.asset_feed_seasonal_subtitle, state.periodDays, state.yearsBack)
    } ?: return
    Text(
        text = subtitle,
        style = ImmichTheme.typography.subtitle,
        color = ImmichTheme.colors.muted,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedActionBar(
    state: AssetFeedUiState,
    playRequester: FocusRequester,
    onAction: (AssetFeedAction) -> Unit,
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
                .testTag("asset_feed_play"),
        )
        if (state.source.supportsSort) {
            TvChip(
                label = stringResource(R.string.album_shuffle),
                selected = false,
                onClick = { onPlaySlideshow(true) },
                modifier = Modifier.testTag("asset_feed_shuffle"),
            )
            TvChip(
                label = stringResource(state.sortOrder.titleRes),
                selected = false,
                onClick = { onAction(AssetFeedAction.CycleSort) },
                modifier = Modifier.testTag("asset_feed_sort_chip"),
            )
        } else {
            TvChip(
                label = stringResource(R.string.asset_feed_reshuffle),
                selected = false,
                onClick = { onAction(AssetFeedAction.Reshuffle) },
                modifier = Modifier.testTag("asset_feed_reshuffle"),
            )
        }
        TvChip(
            label = stringResource(state.contentType.titleRes),
            selected = false,
            onClick = { onAction(AssetFeedAction.CycleContentType) },
            modifier = Modifier.testTag("asset_feed_filter_chip"),
        )
        TvChip(
            label = "★ " + stringResource(R.string.album_favorites_chip),
            selected = state.favoritesOnly,
            onClick = { onAction(AssetFeedAction.ToggleFavoritesOnly) },
            modifier = Modifier.testTag("asset_feed_favorites_chip"),
        )
    }
}

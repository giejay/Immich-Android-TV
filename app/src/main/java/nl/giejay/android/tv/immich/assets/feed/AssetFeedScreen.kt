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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.AssetGridContent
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
    // D-pad entry starts at Play. The screen itself never asks for focus, so the nav rail keeps it
    // while the feed loads and a reload leaves it on the chip that triggered it.
    val playRequester = remember { FocusRequester() }

    Box(
        modifier = modifier
            .testTag("asset_feed_${state.source.name}")
            .fillMaxSize()
            .focusEntryTarget { playRequester }
            .background(ImmichTheme.colors.background)
            .padding(horizontal = spacing.screenHorizontal),
    ) {
        when {
            state.isLoading && state.dayGroups.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.dayGroups.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.asset_feed_error_title) },
                onRetry = { onAction(AssetFeedAction.Refresh) },
            )
            else -> AssetGridContent(
                dayGroups = state.dayGroups,
                photoLayout = state.photoLayout,
                hasMore = state.hasMore,
                isLoadingMore = state.isLoadingMore,
                onLoadMore = { onAction(AssetFeedAction.LoadMore) },
                onClickAsset = onOpenAsset,
                focusedAssetId = focusedAssetId,
                onFocusedAssetConsumed = onFocusedAssetConsumed,
                firstItemRequester = playRequester,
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
            label = stringResource(R.string.album_play_slideshow),
            onClick = { onPlaySlideshow(false) },
            emphasized = true,
            leadingIcon = R.drawable.ic_bento_play,
            modifier = Modifier
                .focusRequester(playRequester)
                .testTag("asset_feed_play"),
        )
        if (state.source.supportsSort) {
            TvPillButton(
                label = stringResource(R.string.album_shuffle),
                onClick = { onPlaySlideshow(true) },
                leadingIcon = R.drawable.ic_bento_shuffle,
                modifier = Modifier.testTag("asset_feed_shuffle"),
            )
            TvPillButton(
                label = stringResource(state.sortOrder.titleRes),
                onClick = { onAction(AssetFeedAction.CycleSort) },
                leadingIcon = R.drawable.ic_bento_sort,
                modifier = Modifier.testTag("asset_feed_sort_chip"),
            )
        } else {
            TvPillButton(
                label = stringResource(R.string.asset_feed_reshuffle),
                onClick = { onAction(AssetFeedAction.Reshuffle) },
                leadingIcon = R.drawable.ic_bento_shuffle,
                modifier = Modifier.testTag("asset_feed_reshuffle"),
            )
        }
        TvPillButton(
            label = stringResource(state.contentType.titleRes),
            onClick = { onAction(AssetFeedAction.CycleContentType) },
            leadingIcon = R.drawable.ic_bento_photos,
            modifier = Modifier.testTag("asset_feed_filter_chip"),
        )
        TvPillButton(
            label = stringResource(R.string.album_favorites_chip),
            onClick = { onAction(AssetFeedAction.ToggleFavoritesOnly) },
            emphasized = state.favoritesOnly,
            leadingIcon = R.drawable.ic_bento_star,
            modifier = Modifier.testTag("asset_feed_favorites_chip"),
        )
    }
}

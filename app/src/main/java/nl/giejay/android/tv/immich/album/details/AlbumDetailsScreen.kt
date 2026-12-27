package nl.giejay.android.tv.immich.album.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.sp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.AssetGridContent
import nl.giejay.android.tv.immich.ui.components.BackCrumb
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val HERO_HEIGHT_DP = 216
private const val SCRIM_START_ALPHA = 0.82f
private const val SCRIM_MID_ALPHA = 0.42f
private const val SCRIM_MID_STOP = 0.55f
private const val ALBUM_SQUARES_PER_ROW = 7
private const val ALBUM_TITLE_SP = 38
private const val ALBUM_TITLE_LINE_HEIGHT_SP = 42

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
    val viewPanel = remember { AlbumViewPanelState() }

    AlbumButtonFocus(state.isLoading, focusedAssetId, playRequester, viewPanel)

    Box(
        modifier = modifier
            .testTag("album_details_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(horizontal = spacing.screenHorizontal),
    ) {
        when {
            state.isLoading && state.dayGroups.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.dayGroups.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.album_details_error_title) },
                onRetry = { onAction(AlbumDetailsAction.Refresh) },
            )
            else -> AssetGridContent(
                dayGroups = state.dayGroups,
                photoLayout = state.photoLayout,
                hasMore = state.hasMore,
                isLoadingMore = state.isLoadingMore,
                onLoadMore = { onAction(AlbumDetailsAction.LoadMore) },
                onClickAsset = onOpenAsset,
                focusedAssetId = focusedAssetId,
                onFocusedAssetConsumed = onFocusedAssetConsumed,
                squaresPerRow = ALBUM_SQUARES_PER_ROW,
                firstItemRequester = playRequester,
                headerContent = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AlbumHeroBanner(
                            state = state,
                            playRequester = playRequester,
                            viewPanel = viewPanel,
                            onAction = onAction,
                            onPlaySlideshow = onPlaySlideshow,
                        )
                        if (state.dayGroups.isEmpty()) EmptyAlbumMessage()
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Outside the content above, which is replaced while a new sort or filter loads.
        if (viewPanel.isOpen) AlbumViewPanel(state, viewPanel, onAction)
    }
}

/**
 * Puts the focus on Play when the album opens, and back on the View button when its panel closes.
 * After returning to a photo the focus belongs to that photo, also once the grid has handled it.
 */
@Composable
private fun AlbumButtonFocus(
    isLoading: Boolean,
    focusedAssetId: String?,
    playRequester: FocusRequester,
    viewPanel: AlbumViewPanelState,
) {
    var returnedToPhoto by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading, focusedAssetId, viewPanel.isOpen) {
        val target = when {
            focusedAssetId != null -> {
                returnedToPhoto = true
                null
            }
            isLoading || viewPanel.isOpen -> null
            // Closing the panel drops focus, and it may close while the album still reloads.
            viewPanel.wasOpened -> viewPanel.buttonRequester
            else -> playRequester.takeUnless { returnedToPhoto }
        }
        runCatching { target?.requestFocus() }
    }
}

@Composable
private fun EmptyAlbumMessage() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ImmichTheme.spacing.xl),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.album_details_empty),
            style = ImmichTheme.typography.subtitle,
            color = ImmichTheme.colors.muted,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumHeroBanner(
    state: AlbumDetailsUiState,
    playRequester: FocusRequester,
    viewPanel: AlbumViewPanelState,
    onAction: (AlbumDetailsAction) -> Unit,
    onPlaySlideshow: (shuffle: Boolean) -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HERO_HEIGHT_DP.dp)
            .clip(ImmichTheme.shapes.tile)
            .background(colors.surface),
    ) {
        ImmichAsyncImage(
            url = state.heroThumbnailUrl,
            contentDescription = state.albumName,
            // A hero is a photo backdrop, never a monogram: an empty album gets the calm flat
            // surface + scrim instead of two stray letters floating in the middle of the card.
            fallbackLabel = null,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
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
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            BackCrumb(label = stringResource(R.string.albums))
            AlbumHeroFooter(
                state = state,
                playRequester = playRequester,
                viewPanel = viewPanel,
                onAction = onAction,
                onPlaySlideshow = onPlaySlideshow,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumHeroFooter(
    state: AlbumDetailsUiState,
    playRequester: FocusRequester,
    viewPanel: AlbumViewPanelState,
    onAction: (AlbumDetailsAction) -> Unit,
    onPlaySlideshow: (shuffle: Boolean) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = state.albumName,
            style = ImmichTheme.typography.hero.copy(
                fontSize = ALBUM_TITLE_SP.sp,
                lineHeight = ALBUM_TITLE_LINE_HEIGHT_SP.sp,
                letterSpacing = (-0.5).sp,
            ),
            color = ImmichTheme.colors.onBackground,
            maxLines = 1,
        )
        AlbumMetadataLine(state = state)
        Spacer(modifier = Modifier.height(spacing.xs))
        AlbumActionBar(
            state = state,
            playRequester = playRequester,
            viewPanel = viewPanel,
            onAction = onAction,
            onPlaySlideshow = onPlaySlideshow,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumActionBar(
    state: AlbumDetailsUiState,
    playRequester: FocusRequester,
    viewPanel: AlbumViewPanelState,
    onAction: (AlbumDetailsAction) -> Unit,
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
                .testTag("album_play_slideshow"),
        )
        TvPillButton(
            label = stringResource(R.string.album_shuffle),
            onClick = { onPlaySlideshow(true) },
            leadingIcon = R.drawable.ic_bento_shuffle,
            modifier = Modifier.testTag("album_shuffle"),
        )
        TvPillButton(
            label = stringResource(R.string.album_view),
            onClick = viewPanel::open,
            // A filter hides photos, so it stays visible on the button while the panel is closed.
            emphasized = state.isFiltered,
            leadingIcon = R.drawable.ic_bento_settings,
            modifier = Modifier
                .onGloballyPositioned { viewPanel.buttonBounds = it.boundsInWindow().roundToIntRect() }
                .focusRequester(viewPanel.buttonRequester)
                .testTag("album_view_button"),
        )
        TvPillButton(
            label = stringResource(
                if (state.isScreensaverAlbum) {
                    R.string.album_screensaver_active
                } else {
                    R.string.album_use_as_screensaver
                },
            ),
            onClick = { onAction(AlbumDetailsAction.ToggleUseAsScreensaver) },
            emphasized = state.isScreensaverAlbum,
            leadingIcon = R.drawable.ic_bento_moon,
            modifier = Modifier.testTag("album_screensaver_chip"),
        )
    }
}

@Composable
private fun AlbumMetadataLine(state: AlbumDetailsUiState) {
    val parts = buildList {
        itemCountLabel(state.itemCount)?.let { add(it) }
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

/** Null when there is nothing to count, so an empty album shows no "0 items". */
@Composable
private fun itemCountLabel(count: AlbumItemCount): String? = when (count) {
    is AlbumItemCount.PhotosAndVideos -> {
        val photos = if (count.photos > 0) stringResource(R.string.album_photos_count, count.photos) else null
        val videos = if (count.videos > 0) stringResource(R.string.album_videos_count, count.videos) else null
        listOfNotNull(photos, videos).joinToString(" · ").ifEmpty { null }
    }
    is AlbumItemCount.Items -> stringResource(R.string.album_item_count, count.total)
    is AlbumItemCount.AtLeast ->
        if (count.loaded > 0) stringResource(R.string.album_item_count_at_least, count.loaded) else null
}

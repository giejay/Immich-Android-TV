package nl.giejay.android.tv.immich.people.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.AssetGridContent
import nl.giejay.android.tv.immich.ui.components.BackCrumb
import nl.giejay.android.tv.immich.ui.components.ImmichAsyncImage
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.TvPillButton
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val AVATAR_SIZE_DP = 88

@Composable
fun PersonAssetsScreen(
    state: PersonAssetsUiState,
    onAction: (PersonAssetsAction) -> Unit,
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
            .testTag("person_assets_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(horizontal = spacing.screenHorizontal),
    ) {
        when {
            state.isLoading && state.dayGroups.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.dayGroups.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.person_assets_error_title) },
                onRetry = { onAction(PersonAssetsAction.Refresh) },
            )
            else -> AssetGridContent(
                dayGroups = state.dayGroups,
                photoLayout = state.photoLayout,
                hasMore = state.hasMore,
                isLoadingMore = state.isLoadingMore,
                onLoadMore = { onAction(PersonAssetsAction.LoadMore) },
                onClickAsset = onOpenAsset,
                focusedAssetId = focusedAssetId,
                onFocusedAssetConsumed = onFocusedAssetConsumed,
                firstItemRequester = playRequester,
                headerContent = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        PersonHeroHeader(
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
                                    text = stringResource(R.string.person_assets_empty),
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

/**
 * Claims focus for the play button once. Afterwards this screen, or [AssetGridContent] restoring
 * a tile after the slider, owns it; re-asking on every reload (or when the restored id is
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
private fun PersonHeroHeader(
    state: PersonAssetsUiState,
    playRequester: FocusRequester,
    onAction: (PersonAssetsAction) -> Unit,
    onPlaySlideshow: (shuffle: Boolean) -> Unit,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            ImmichAsyncImage(
                url = state.avatarUrl,
                contentDescription = state.personName,
                fallbackLabel = state.personName,
                modifier = Modifier
                    .size(AVATAR_SIZE_DP.dp)
                    .clip(CircleShape)
                    .background(colors.surface),
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                BackCrumb(label = stringResource(R.string.people))
                Text(
                    text = state.personName,
                    style = ImmichTheme.typography.display,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                PersonMetadataLine(state = state)
            }
        }
        PersonActionBar(
            state = state,
            playRequester = playRequester,
            onAction = onAction,
            onPlaySlideshow = onPlaySlideshow,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonActionBar(
    state: PersonAssetsUiState,
    playRequester: FocusRequester,
    onAction: (PersonAssetsAction) -> Unit,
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
                .testTag("person_play_slideshow"),
        )
        TvPillButton(
            label = stringResource(R.string.album_shuffle),
            onClick = { onPlaySlideshow(true) },
            leadingIcon = R.drawable.ic_bento_shuffle,
            modifier = Modifier.testTag("person_shuffle"),
        )
        TvPillButton(
            label = stringResource(state.sortOrder.titleRes),
            onClick = { onAction(PersonAssetsAction.CycleSort) },
            leadingIcon = R.drawable.ic_bento_sort,
            modifier = Modifier.testTag("person_sort_chip"),
        )
        TvPillButton(
            label = stringResource(state.contentType.titleRes),
            onClick = { onAction(PersonAssetsAction.CycleContentType) },
            leadingIcon = R.drawable.ic_bento_photos,
            modifier = Modifier.testTag("person_filter_chip"),
        )
        TvPillButton(
            label = stringResource(R.string.album_favorites_chip),
            onClick = { onAction(PersonAssetsAction.ToggleFavoritesOnly) },
            emphasized = state.favoritesOnly,
            leadingIcon = R.drawable.ic_bento_star,
            modifier = Modifier.testTag("person_favorites_chip"),
        )
        TvPillButton(
            label = stringResource(
                if (state.isScreensaverPerson) {
                    R.string.album_screensaver_active
                } else {
                    R.string.person_use_in_screensaver
                },
            ),
            onClick = { onAction(PersonAssetsAction.ToggleUseInScreensaver) },
            emphasized = state.isScreensaverPerson,
            leadingIcon = R.drawable.ic_bento_moon,
            modifier = Modifier.testTag("person_screensaver_chip"),
        )
    }
}

@Composable
private fun PersonMetadataLine(state: PersonAssetsUiState) {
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

package nl.giejay.android.tv.immich.people

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.ScrollToTopBackHandler
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val PEOPLE_GRID_COLUMNS = 6
private const val UNNAMED_CIRCLE_DP = 110
private const val UNNAMED_ICON_DP = 34

@Composable
fun PeopleScreen(
    state: PeopleUiState,
    onAction: (PeopleAction) -> Unit,
    onOpenPerson: (personId: String, personName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val itemRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val sortRequesters = rememberSortRequesters()
    var lastFocusedPersonId by rememberSaveable { mutableStateOf<String?>(null) }
    var gridPlaced by remember { mutableStateOf(false) }

    PickerInitialFocus(state = state, gridPlaced = gridPlaced, itemRequesters = itemRequesters)

    Column(
        modifier = modifier
            .testTag("people_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(
                start = spacing.contentStart,
                end = spacing.contentEnd,
                top = spacing.screenVertical,
                bottom = spacing.screenVertical,
            )
            .focusEntryTarget {
                val targetId = lastFocusedPersonId?.takeIf { id -> state.items.any { it.person.id == id } }
                    ?: state.items.firstOrNull()?.person?.id
                targetId?.let { itemRequesters[it] }
            },
    ) {
        PeopleHeader(state = state, onAction = onAction, sortRequesters = sortRequesters)
        when {
            state.isLoading && state.items.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.items.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.people_error_title) },
                onRetry = { onAction(PeopleAction.Refresh) },
            )
            state.items.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.people_empty),
                    style = ImmichTheme.typography.subtitle,
                    color = ImmichTheme.colors.muted,
                )
            }
            else -> PeopleGrid(
                state = state,
                itemRequesters = itemRequesters,
                lastFocusedPersonId = lastFocusedPersonId,
                upTarget = sortRequesters.getValue(state.sortOrder),
                onFocusItem = { lastFocusedPersonId = it },
                onGridPlaced = { gridPlaced = true },
                onClickItem = { item ->
                    if (state.selectionType != null) {
                        onAction(PeopleAction.ToggleSelection(item.person.id))
                    } else {
                        onOpenPerson(item.person.id, item.person.name)
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

/**
 * Claims focus for the first avatar the first time the picker's grid is placed. The picker is
 * shown without the app scaffold, so nothing else does it; asking again on later changes would
 * yank the D-pad back while the user toggles people.
 */
@Composable
private fun PickerInitialFocus(
    state: PeopleUiState,
    gridPlaced: Boolean,
    itemRequesters: Map<String, FocusRequester>,
) {
    var requested by remember { mutableStateOf(false) }
    LaunchedEffect(state.selectionType, gridPlaced) {
        if (!gridPlaced || requested || state.selectionType == null) return@LaunchedEffect
        val firstId = state.items.firstOrNull()?.person?.id ?: return@LaunchedEffect
        val requester = itemRequesters[firstId] ?: return@LaunchedEffect
        requested = true
        // A FocusRequester can only be used once its node is laid out.
        runCatching { requester.requestFocus() }
    }
}

/** One requester per sort pill, shared by the header and the grid's Up exit. */
@Composable
private fun rememberSortRequesters(): Map<PeopleSortOrder, FocusRequester> =
    remember { PeopleSortOrder.entries.associateWith { FocusRequester() } }

/** One calm header row: `People <count>` on the left, the pill filters right-aligned. */
@Composable
private fun PeopleHeader(
    state: PeopleUiState,
    onAction: (PeopleAction) -> Unit,
    sortRequesters: Map<PeopleSortOrder, FocusRequester>,
) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusEntryTarget { sortRequesters[state.sortOrder] },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = stringResource(R.string.people),
                style = ImmichTheme.typography.display,
                color = colors.onBackground,
            )
            Text(
                text = if (state.selectionType != null) {
                    stringResource(R.string.people_picker_subtitle, state.selectedCount)
                } else {
                    state.totalCount.toString()
                },
                style = ImmichTheme.typography.subtitle,
                color = colors.muted,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SortChip(
                order = PeopleSortOrder.MOST_PHOTOS,
                state = state,
                requester = sortRequesters.getValue(PeopleSortOrder.MOST_PHOTOS),
                onAction = onAction,
            )
            SortChip(
                order = PeopleSortOrder.NAME_ASC,
                state = state,
                requester = sortRequesters.getValue(PeopleSortOrder.NAME_ASC),
                onAction = onAction,
            )
            if (state.hiddenCount > 0 || state.showHidden) {
                TvChip(
                    label = stringResource(R.string.people_show_hidden),
                    selected = state.showHidden,
                    onClick = { onAction(PeopleAction.ToggleShowHidden) },
                    modifier = Modifier.testTag("people_show_hidden"),
                )
            }
        }
    }
}

/**
 * Sends Up from a top-row avatar to the sort pills. Compose's spatial search does not find them
 * when the grid has fewer cards than columns (the pills sit far to the right of an empty stretch),
 * which otherwise leaves the sort pills unreachable with the D-pad.
 */
private fun Modifier.upExitsTo(target: FocusRequester, firstRow: Boolean): Modifier =
    if (firstRow) focusProperties { up = target } else this

@Composable
private fun SortChip(
    order: PeopleSortOrder,
    state: PeopleUiState,
    requester: FocusRequester,
    onAction: (PeopleAction) -> Unit,
) {
    TvChip(
        label = stringResource(order.titleRes),
        selected = state.sortOrder == order,
        onClick = { onAction(PeopleAction.SelectSort(order)) },
        modifier = Modifier
            .focusRequester(requester)
            .testTag("people_sort_${order.name}"),
    )
}

@Composable
private fun PeopleGrid(
    state: PeopleUiState,
    itemRequesters: MutableMap<String, FocusRequester>,
    lastFocusedPersonId: String?,
    upTarget: FocusRequester,
    onFocusItem: (String) -> Unit,
    onGridPlaced: () -> Unit,
    onClickItem: (PersonGridItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val gridState = rememberLazyGridState()
    var hasRestoredScroll by remember { mutableStateOf(false) }

    val firstRequester = itemRequesters[state.items.firstOrNull()?.person?.id]

    ScrollToTopBackHandler(
        gridState = gridState,
        hasItems = state.items.isNotEmpty(),
        firstItemRequester = firstRequester,
    )

    LaunchedEffect(state.items) {
        if (hasRestoredScroll || state.items.isEmpty()) return@LaunchedEffect
        val targetId = lastFocusedPersonId
        if (targetId == null) {
            hasRestoredScroll = true
            return@LaunchedEffect
        }
        val index = state.items.indexOfFirst { it.person.id == targetId }
        if (index >= 0) {
            hasRestoredScroll = true
            withFrameNanos { }
            val isVisible = gridState.layoutInfo.visibleItemsInfo.any { it.index == index }
            if (!isVisible) {
                gridState.scrollToItem(index)
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(PEOPLE_GRID_COLUMNS),
        state = gridState,
        modifier = modifier
            .testTag("people_grid")
            .onPlaced { onGridPlaced() },
        contentPadding = PaddingValues(vertical = spacing.md),
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        itemsIndexed(state.items, key = { _, item -> item.person.id }) { index, item ->
            val requester = itemRequesters.getOrPut(item.person.id) { FocusRequester() }
            val badge = if (item.isHidden) stringResource(R.string.people_hidden_badge) else null
            ImmichTheme.components.PersonAvatar(
                model = item.person.copy(badge = badge),
                onClick = { onClickItem(item) },
                onFocus = { onFocusItem(item.person.id) },
                modifier = Modifier
                    .upExitsTo(upTarget, firstRow = index < PEOPLE_GRID_COLUMNS)
                    .testTag("person_avatar_${item.person.id}")
                    .focusRequester(requester),
            )
        }
        if (state.unnamedCount > 0 && state.selectionType == null) {
            item(key = "people_unnamed_tile") {
                UnnamedPeopleTile(count = state.unnamedCount)
            }
        }
    }
}

/**
 * The Bento "Unnamed" group tile: unnamed faces are named in Immich itself, so this is an
 * informational tile rather than a focus target.
 */
@Composable
private fun UnnamedPeopleTile(count: Int) {
    val colors = ImmichTheme.colors
    val spacing = ImmichTheme.spacing
    Column(
        modifier = Modifier
            .testTag("people_unnamed_tile")
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(UNNAMED_CIRCLE_DP.dp)
                .clip(CircleShape)
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_bento_person_outline),
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(UNNAMED_ICON_DP.dp),
            )
        }
        Text(
            text = stringResource(R.string.people_unnamed_tile_title),
            style = ImmichTheme.typography.title,
            color = colors.onSurface,
            maxLines = 1,
            modifier = Modifier.padding(top = spacing.xs),
        )
        Text(
            text = stringResource(R.string.people_unnamed_tile_subtitle, count),
            style = ImmichTheme.typography.caption,
            color = colors.muted,
            // A 6-column cell is too narrow for the full sentence on one line; wrap instead of
            // ellipsizing, the design's meaning matters more than its line count.
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
    }
}

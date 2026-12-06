package nl.giejay.android.tv.immich.people

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.TvChip
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private const val PEOPLE_GRID_COLUMNS = 6

@Composable
fun PeopleScreen(
    state: PeopleUiState,
    onAction: (PeopleAction) -> Unit,
    onOpenPerson: (personId: String, personName: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val itemRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var lastFocusedPersonId by remember { mutableStateOf<String?>(null) }
    var gridPlaced by remember { mutableStateOf(false) }

    PickerInitialFocus(state = state, gridPlaced = gridPlaced, itemRequesters = itemRequesters)

    Column(
        modifier = modifier
            .testTag("people_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.screenVertical)
            .focusEntryTarget {
                val targetId = lastFocusedPersonId?.takeIf { id -> state.items.any { it.person.id == id } }
                    ?: state.items.firstOrNull()?.person?.id
                targetId?.let { itemRequesters[it] }
            },
    ) {
        PeopleHeader(state = state)
        Spacer(modifier = Modifier.height(spacing.sm))
        PeopleToolbar(state = state, onAction = onAction)
        Spacer(modifier = Modifier.height(spacing.md))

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
                items = state.items,
                itemRequesters = itemRequesters,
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

@Composable
private fun PeopleHeader(state: PeopleUiState) {
    val colors = ImmichTheme.colors
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.md),
        ) {
            Text(
                text = stringResource(R.string.people),
                style = ImmichTheme.typography.display,
                color = colors.onBackground,
            )
            val countText = if (state.selectionType != null) {
                stringResource(R.string.people_picker_subtitle, state.selectedCount)
            } else {
                state.totalCount.toString()
            }
            Text(
                text = countText,
                style = ImmichTheme.typography.subtitle,
                color = colors.muted,
            )
        }
        if (state.unnamedCount > 0 && state.selectionType == null) {
            Text(
                text = stringResource(R.string.people_unnamed_count, state.unnamedCount),
                style = ImmichTheme.typography.caption,
                color = colors.muted,
            )
        }
    }
}

@Composable
private fun PeopleToolbar(
    state: PeopleUiState,
    onAction: (PeopleAction) -> Unit,
) {
    val spacing = ImmichTheme.spacing
    val sortRequesters = remember { PeopleSortOrder.entries.associateWith { FocusRequester() } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .focusEntryTarget { sortRequesters[state.sortOrder] },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
            TvChip(
                label = stringResource(PeopleSortOrder.MOST_PHOTOS.titleRes),
                selected = state.sortOrder == PeopleSortOrder.MOST_PHOTOS,
                onClick = { onAction(PeopleAction.SelectSort(PeopleSortOrder.MOST_PHOTOS)) },
                modifier = Modifier
                    .focusRequester(sortRequesters.getValue(PeopleSortOrder.MOST_PHOTOS))
                    .testTag("people_sort_MOST_PHOTOS"),
            )
            TvChip(
                label = stringResource(PeopleSortOrder.NAME_ASC.titleRes),
                selected = state.sortOrder == PeopleSortOrder.NAME_ASC,
                onClick = { onAction(PeopleAction.SelectSort(PeopleSortOrder.NAME_ASC)) },
                modifier = Modifier
                    .focusRequester(sortRequesters.getValue(PeopleSortOrder.NAME_ASC))
                    .testTag("people_sort_NAME_ASC"),
            )
        }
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

@Composable
private fun PeopleGrid(
    items: List<PersonGridItem>,
    itemRequesters: MutableMap<String, FocusRequester>,
    onFocusItem: (String) -> Unit,
    onGridPlaced: () -> Unit,
    onClickItem: (PersonGridItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    LazyVerticalGrid(
        columns = GridCells.Fixed(PEOPLE_GRID_COLUMNS),
        modifier = modifier
            .testTag("people_grid")
            .onPlaced { onGridPlaced() },
        contentPadding = PaddingValues(vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.gridGap),
        verticalArrangement = Arrangement.spacedBy(spacing.gridGap),
    ) {
        items(items, key = { it.person.id }) { item ->
            val requester = itemRequesters.getOrPut(item.person.id) { FocusRequester() }
            val badge = if (item.isHidden) stringResource(R.string.people_hidden_badge) else null
            ImmichTheme.components.PersonAvatar(
                model = item.person.copy(badge = badge),
                onClick = { onClickItem(item) },
                onFocus = { onFocusItem(item.person.id) },
                modifier = Modifier
                    .testTag("person_avatar_${item.person.id}")
                    .focusRequester(requester),
            )
        }
    }
}

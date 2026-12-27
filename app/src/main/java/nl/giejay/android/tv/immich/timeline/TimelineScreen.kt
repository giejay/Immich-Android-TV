package nl.giejay.android.tv.immich.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.ui.components.BackCrumb
import nl.giejay.android.tv.immich.ui.components.TvErrorState
import nl.giejay.android.tv.immich.ui.components.TvLoadingState
import nl.giejay.android.tv.immich.ui.components.focusEntryTarget
import nl.giejay.android.tv.immich.ui.components.mosaic.MosaicLayout
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private val MOSAIC_GAP_DP = 6.dp

private class TimelineFocusRefs(
    val listState: LazyListState,
    val cellRequesters: MutableMap<String, FocusRequester> = mutableMapOf(),
    val memoryRequesters: MutableMap<String, FocusRequester> = mutableMapOf(),
    val scrubberRequester: FocusRequester = FocusRequester(),
)

private class TimelineCallbacks(
    val onAction: (TimelineAction) -> Unit,
    val onOpenAsset: (String) -> Unit,
    val onOpenMemory: (String) -> Unit,
    val onMoveToAsset: (String) -> Unit,
    val onMoveToMemory: (String) -> Unit,
    val onReturnToMosaic: () -> Unit,
)

@Composable
fun TimelineScreen(
    state: TimelineUiState,
    onAction: (TimelineAction) -> Unit,
    onOpenAsset: (assetId: String) -> Unit,
    onOpenMemory: (memoryId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val refs = remember(listState) { TimelineFocusRefs(listState = listState) }
    val callbacks = remember(state, refs, onAction, onOpenAsset, onOpenMemory) {
        TimelineCallbacks(
            onAction = onAction,
            onOpenAsset = onOpenAsset,
            onOpenMemory = onOpenMemory,
            onMoveToAsset = { id ->
                scope.launch { focusMosaicAsset(id, state.items, refs.listState, refs.cellRequesters) }
            },
            onMoveToMemory = { id -> scope.launch { focusMemoryCard(id, refs.listState, refs.memoryRequesters) } },
            onReturnToMosaic = {
                val targetId = state.lastFocusedAssetId?.takeIf { it in refs.cellRequesters }
                    ?: firstVisibleAssetId(state.items, refs.listState)
                    ?: firstMosaicAssetId(state.items)
                if (targetId != null) {
                    scope.launch { focusMosaicAsset(targetId, state.items, refs.listState, refs.cellRequesters) }
                }
            },
        )
    }

    TimelineFocusEffects(state, refs.listState, refs.cellRequesters, refs.memoryRequesters, onAction)
    TimelineScreenContainer(state = state, refs = refs, callbacks = callbacks, modifier = modifier)
}

@Composable
private fun TimelineScreenContainer(
    state: TimelineUiState,
    refs: TimelineFocusRefs,
    callbacks: TimelineCallbacks,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    Column(
        modifier = modifier
            .testTag("timeline_screen")
            .fillMaxSize()
            .background(ImmichTheme.colors.background)
            .padding(
                start = spacing.contentStart,
                end = spacing.contentEnd,
                top = spacing.screenVertical,
                bottom = spacing.screenVertical,
            )
            .focusEntryTarget {
                resolveTimelineEntryRequester(state, refs.listState, refs.memoryRequesters, refs.cellRequesters)
            },
    ) {
        if (state.partnerName != null) {
            PartnerHeader(partnerName = state.partnerName)
            Spacer(modifier = Modifier.height(spacing.md))
        }
        TimelineBody(
            state = state,
            refs = refs,
            callbacks = callbacks,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

@Composable
private fun PartnerHeader(partnerName: String) {
    Column(
        modifier = Modifier.testTag("timeline_partner_header"),
        verticalArrangement = Arrangement.spacedBy(ImmichTheme.spacing.xs),
    ) {
        BackCrumb(label = stringResource(R.string.partners))
        Text(
            text = partnerName,
            style = ImmichTheme.typography.display,
            color = ImmichTheme.colors.onBackground,
        )
    }
}

@Composable
private fun TimelineBody(
    state: TimelineUiState,
    refs: TimelineFocusRefs,
    callbacks: TimelineCallbacks,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val density = LocalDensity.current
    val todayLabel = stringResource(R.string.today)
    val yesterdayLabel = stringResource(R.string.yesterday)

    BoxWithConstraints(modifier = modifier) {
        val availableWidth = (maxWidth - SCRUBBER_WIDTH_DP - spacing.xs).coerceAtLeast(1.dp)
        val widthPx = with(density) { availableWidth.roundToPx() }
        val rowHeightPx = with(density) { MosaicLayout.ROW_HEIGHT.roundToPx() }
        val gapPx = with(density) { MOSAIC_GAP_DP.roundToPx() }
        LaunchedEffect(widthPx, rowHeightPx, gapPx, todayLabel, yesterdayLabel) {
            callbacks.onAction(TimelineAction.SetViewport(widthPx, rowHeightPx, gapPx, todayLabel, yesterdayLabel))
        }

        when {
            state.isLoading && state.items.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.items.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.timeline_error_title) },
                onRetry = { callbacks.onAction(TimelineAction.Refresh) },
            )
            state.isEmpty -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.timeline_empty),
                    style = ImmichTheme.typography.subtitle,
                    color = ImmichTheme.colors.muted,
                )
            }
            else -> Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                MosaicLazyColumn(
                    state = state,
                    refs = refs,
                    callbacks = callbacks,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                TimelineScrubber(
                    buckets = state.buckets,
                    activeMonthKey = state.activeMonthKey,
                    scrubberRequester = refs.scrubberRequester,
                    onCommit = { monthKey, exit ->
                        callbacks.onAction(TimelineAction.JumpToMonth(monthKey, focusMosaic = exit))
                    },
                    onExitToMosaic = callbacks.onReturnToMosaic,
                )
            }
        }
    }
}

@Composable
private fun MosaicLazyColumn(
    state: TimelineUiState,
    refs: TimelineFocusRefs,
    callbacks: TimelineCallbacks,
    modifier: Modifier = Modifier,
) {
    val handleCellKey: (String, String, TimelineFocusAction) -> Boolean = { assetId, dayKey, action ->
        dispatchCellKeyAction(
            assetId = assetId,
            dayKey = dayKey,
            action = action,
            state = state,
            scrubberRequester = refs.scrubberRequester,
            onMoveToAsset = callbacks.onMoveToAsset,
            onMoveToMemory = callbacks.onMoveToMemory,
            onAction = callbacks.onAction,
        )
    }
    LazyColumn(
        state = refs.listState,
        modifier = modifier.testTag("timeline_mosaic_list"),
        contentPadding = PaddingValues(bottom = ImmichTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(MOSAIC_GAP_DP),
    ) {
        timelineMosaicItems(state, refs, callbacks, handleCellKey)
    }
}

private fun LazyListScope.timelineMosaicItems(
    state: TimelineUiState,
    refs: TimelineFocusRefs,
    callbacks: TimelineCallbacks,
    handleCellKey: (String, String, TimelineFocusAction) -> Boolean,
) {
    state.items.forEach { item ->
        when (item) {
            is TimelineMosaicItem.MemoriesRow -> item(key = "memories_row") {
                MemoriesListItem(item, state, refs, callbacks)
            }
            is TimelineMosaicItem.Header -> item(key = "header_${item.dayKey}") {
                Text(
                    text = item.label,
                    style = ImmichTheme.typography.title,
                    color = ImmichTheme.colors.onBackground,
                    modifier = Modifier.padding(top = ImmichTheme.spacing.md, bottom = ImmichTheme.spacing.xxs),
                )
            }
            is TimelineMosaicItem.Row -> item(key = "row_${item.rowId}") {
                TimelineMosaicRow(
                    row = item,
                    hostName = state.hostName,
                    apiKey = state.apiKey,
                    loadEdited = state.loadEdited,
                    forceOriginalVideo = state.forceOriginalVideo,
                    gapDp = MOSAIC_GAP_DP,
                    neighbors = state.neighbors,
                    cellRequesters = refs.cellRequesters,
                    onCellFocus = { id, dayKey -> callbacks.onAction(TimelineAction.FocusAsset(id, dayKey)) },
                    onCellClick = callbacks.onOpenAsset,
                    onCellKeyAction = handleCellKey,
                )
            }
        }
    }
}

@Composable
private fun MemoriesListItem(
    item: TimelineMosaicItem.MemoriesRow,
    state: TimelineUiState,
    refs: TimelineFocusRefs,
    callbacks: TimelineCallbacks,
) {
    TimelineMemoriesRow(
        memories = item.memories,
        hostName = state.hostName,
        loadEdited = state.loadEdited,
        memoryRequesters = refs.memoryRequesters,
        onMemoryFocused = { memoryId -> callbacks.onAction(TimelineAction.FocusMemory(memoryId)) },
        onMemoryClicked = callbacks.onOpenMemory,
        onExitDown = {
            val firstId = firstMosaicAssetId(state.items) ?: return@TimelineMemoriesRow false
            callbacks.onMoveToAsset(firstId)
            true
        },
        onExitRight = {
            if (state.buckets.isEmpty()) false else {
                runCatching { refs.scrubberRequester.requestFocus() }
                true
            }
        },
    )
}

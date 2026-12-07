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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import nl.giejay.android.tv.immich.ui.theme.ImmichTheme

private val MOSAIC_ROW_HEIGHT_DP = 145.dp
private val MOSAIC_GAP_DP = 6.dp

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
    val cellRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val memoryRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val scrubberRequester = remember { FocusRequester() }
    var lastAssetId by remember { mutableStateOf<String?>(null) }
    var lastMemoryId by remember { mutableStateOf<String?>(null) }

    TimelineFocusEffects(
        state = state,
        listState = listState,
        cellRequesters = cellRequesters,
        memoryRequesters = memoryRequesters,
        onAction = onAction,
    )

    TimelineScreenContainer(
        state = state,
        listState = listState,
        cellRequesters = cellRequesters,
        memoryRequesters = memoryRequesters,
        scrubberRequester = scrubberRequester,
        lastAssetId = lastAssetId,
        lastMemoryId = lastMemoryId,
        onFocusAsset = { assetId, dayKey ->
            lastAssetId = assetId
            lastMemoryId = null
            onAction(TimelineAction.FocusAsset(assetId, dayKey))
        },
        onFocusMemory = { memoryId ->
            lastMemoryId = memoryId
            onAction(TimelineAction.FocusMemory(memoryId))
        },
        onAction = onAction,
        onOpenAsset = onOpenAsset,
        onOpenMemory = onOpenMemory,
        onReturnToMosaic = {
            focusReturnAsset(state, listState, lastAssetId, cellRequesters, scope)
        },
        onMoveToAsset = { targetId ->
            scope.launch { focusMosaicAsset(targetId, state.items, listState, cellRequesters) }
        },
        modifier = modifier,
    )
}

@Suppress("LongParameterList")
@Composable
private fun TimelineScreenContainer(
    state: TimelineUiState,
    listState: LazyListState,
    cellRequesters: MutableMap<String, FocusRequester>,
    memoryRequesters: MutableMap<String, FocusRequester>,
    scrubberRequester: FocusRequester,
    lastAssetId: String?,
    lastMemoryId: String?,
    onFocusAsset: (String, String) -> Unit,
    onFocusMemory: (String) -> Unit,
    onAction: (TimelineAction) -> Unit,
    onOpenAsset: (String) -> Unit,
    onOpenMemory: (String) -> Unit,
    onReturnToMosaic: () -> Unit,
    onMoveToAsset: (String) -> Unit,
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
                resolveTimelineEntryRequester(
                    items = state.items,
                    lastMemoryId = lastMemoryId,
                    lastAssetId = lastAssetId,
                    memoryRequesters = memoryRequesters,
                    cellRequesters = cellRequesters,
                )
            },
    ) {
        if (state.partnerName != null) {
            PartnerHeader(partnerName = state.partnerName)
            Spacer(modifier = Modifier.height(spacing.md))
        }
        TimelineBody(
            state = state,
            listState = listState,
            cellRequesters = cellRequesters,
            memoryRequesters = memoryRequesters,
            scrubberRequester = scrubberRequester,
            onAction = onAction,
            onFocusAsset = onFocusAsset,
            onFocusMemory = onFocusMemory,
            onOpenAsset = onOpenAsset,
            onOpenMemory = onOpenMemory,
            onReturnToMosaic = onReturnToMosaic,
            onMoveToAsset = onMoveToAsset,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )
    }
}

private fun focusReturnAsset(
    state: TimelineUiState,
    listState: LazyListState,
    lastAssetId: String?,
    cellRequesters: Map<String, FocusRequester>,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val targetId = lastAssetId?.takeIf { it in cellRequesters }
        ?: firstVisibleAssetId(state.items, listState)
        ?: firstMosaicAssetId(state.items)
    if (targetId != null) {
        scope.launch { focusMosaicAsset(targetId, state.items, listState, cellRequesters) }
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
    listState: LazyListState,
    cellRequesters: MutableMap<String, FocusRequester>,
    memoryRequesters: MutableMap<String, FocusRequester>,
    scrubberRequester: FocusRequester,
    onAction: (TimelineAction) -> Unit,
    onFocusAsset: (assetId: String, dayKey: String) -> Unit,
    onFocusMemory: (memoryId: String) -> Unit,
    onOpenAsset: (assetId: String) -> Unit,
    onOpenMemory: (memoryId: String) -> Unit,
    onReturnToMosaic: () -> Unit,
    onMoveToAsset: (assetId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val density = LocalDensity.current
    val todayLabel = stringResource(R.string.today)
    val yesterdayLabel = stringResource(R.string.yesterday)

    BoxWithConstraints(modifier = modifier) {
        val availableWidth = (maxWidth - SCRUBBER_WIDTH_DP - spacing.xs).coerceAtLeast(1.dp)
        val widthPx = with(density) { availableWidth.roundToPx() }
        val rowHeightPx = with(density) { MOSAIC_ROW_HEIGHT_DP.roundToPx() }
        val gapPx = with(density) { MOSAIC_GAP_DP.roundToPx() }
        LaunchedEffect(widthPx, rowHeightPx, gapPx, todayLabel, yesterdayLabel) {
            onAction(TimelineAction.SetViewport(widthPx, rowHeightPx, gapPx, todayLabel, yesterdayLabel))
        }

        when {
            state.isLoading && state.items.isEmpty() -> TvLoadingState()
            state.errorMessage != null && state.items.isEmpty() -> TvErrorState(
                message = state.errorMessage.ifBlank { stringResource(R.string.timeline_error_title) },
                onRetry = { onAction(TimelineAction.Refresh) },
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
                    listState = listState,
                    cellRequesters = cellRequesters,
                    memoryRequesters = memoryRequesters,
                    scrubberRequester = scrubberRequester,
                    onFocusAsset = onFocusAsset,
                    onFocusMemory = onFocusMemory,
                    onOpenAsset = onOpenAsset,
                    onOpenMemory = onOpenMemory,
                    onMoveToAsset = onMoveToAsset,
                    onAction = onAction,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                TimelineScrubber(
                    buckets = state.buckets,
                    activeMonthKey = state.activeMonthKey,
                    scrubberRequester = scrubberRequester,
                    onCommit = { monthKey, exit ->
                        onAction(TimelineAction.JumpToMonth(monthKey, focusMosaic = exit))
                    },
                    onExitToMosaic = onReturnToMosaic,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun MosaicLazyColumn(
    state: TimelineUiState,
    listState: LazyListState,
    cellRequesters: MutableMap<String, FocusRequester>,
    memoryRequesters: MutableMap<String, FocusRequester>,
    scrubberRequester: FocusRequester,
    onFocusAsset: (String, String) -> Unit,
    onFocusMemory: (String) -> Unit,
    onOpenAsset: (String) -> Unit,
    onOpenMemory: (String) -> Unit,
    onMoveToAsset: (String) -> Unit,
    onAction: (TimelineAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = ImmichTheme.spacing
    val cellClick = remember(onOpenAsset) { onOpenAsset }
    val handleCellKey: (String, String, TimelineFocusAction) -> Boolean = { assetId, dayKey, action ->
        dispatchCellKeyAction(
            assetId = assetId,
            dayKey = dayKey,
            action = action,
            state = state,
            memoryRequesters = memoryRequesters,
            scrubberRequester = scrubberRequester,
            onMoveToAsset = onMoveToAsset,
            onAction = onAction,
        )
    }
    LazyColumn(
        state = listState,
        modifier = modifier.testTag("timeline_mosaic_list"),
        contentPadding = PaddingValues(bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(MOSAIC_GAP_DP),
    ) {
        timelineMosaicItems(
            state = state,
            cellRequesters = cellRequesters,
            memoryRequesters = memoryRequesters,
            scrubberRequester = scrubberRequester,
            onFocusAsset = onFocusAsset,
            onFocusMemory = onFocusMemory,
            cellClick = cellClick,
            onOpenMemory = onOpenMemory,
            onMoveToAsset = onMoveToAsset,
            handleCellKey = handleCellKey,
        )
    }
}

@Suppress("LongParameterList")
private fun androidx.compose.foundation.lazy.LazyListScope.timelineMosaicItems(
    state: TimelineUiState,
    cellRequesters: MutableMap<String, FocusRequester>,
    memoryRequesters: MutableMap<String, FocusRequester>,
    scrubberRequester: FocusRequester,
    onFocusAsset: (String, String) -> Unit,
    onFocusMemory: (String) -> Unit,
    cellClick: (String) -> Unit,
    onOpenMemory: (String) -> Unit,
    onMoveToAsset: (String) -> Unit,
    handleCellKey: (String, String, TimelineFocusAction) -> Boolean,
) {
    state.items.forEach { item ->
        when (item) {
            is TimelineMosaicItem.MemoriesRow -> item(key = "memories_row") {
                MemoriesListItem(
                    item = item,
                    state = state,
                    memoryRequesters = memoryRequesters,
                    scrubberRequester = scrubberRequester,
                    onFocusMemory = onFocusMemory,
                    onOpenMemory = onOpenMemory,
                    onMoveToAsset = onMoveToAsset,
                )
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
                    cellRequesters = cellRequesters,
                    onCellFocus = onFocusAsset,
                    onCellClick = cellClick,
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
    memoryRequesters: MutableMap<String, FocusRequester>,
    scrubberRequester: FocusRequester,
    onFocusMemory: (String) -> Unit,
    onOpenMemory: (String) -> Unit,
    onMoveToAsset: (String) -> Unit,
) {
    TimelineMemoriesRow(
        memories = item.memories,
        hostName = state.hostName,
        loadEdited = state.loadEdited,
        memoryRequesters = memoryRequesters,
        onMemoryFocused = onFocusMemory,
        onMemoryClicked = onOpenMemory,
        onExitDown = {
            val firstId = firstMosaicAssetId(state.items) ?: return@TimelineMemoriesRow false
            onMoveToAsset(firstId)
            true
        },
        onExitRight = {
            if (state.buckets.isEmpty()) false else {
                runCatching { scrubberRequester.requestFocus() }
                true
            }
        },
    )
}

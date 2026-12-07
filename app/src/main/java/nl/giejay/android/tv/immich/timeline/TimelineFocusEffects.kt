package nl.giejay.android.tv.immich.timeline

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.flow.distinctUntilChanged

private const val PREFETCH_ITEM_THRESHOLD = 4
private const val MONTH_PREFIX_LEN = 7

@Composable
internal fun TimelineFocusEffects(
    state: TimelineUiState,
    listState: LazyListState,
    cellRequesters: Map<String, FocusRequester>,
    memoryRequesters: Map<String, FocusRequester>,
    onAction: (TimelineAction) -> Unit,
) {
    val currentItems by rememberUpdatedState(state.items)
    val currentOnAction by rememberUpdatedState(onAction)
    var suppressNextMonthSync by remember { mutableStateOf(false) }
    var suppressedFirstIdx by remember { mutableIntStateOf(-1) }

    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val firstVisibleIdx = info.visibleItemsInfo.firstOrNull()?.index ?: 0
            lastVisible to firstVisibleIdx
        }.distinctUntilChanged().collect { (lastVisible, firstIdx) ->
            val items = currentItems
            if (items.isNotEmpty() && lastVisible >= items.lastIndex - PREFETCH_ITEM_THRESHOLD) {
                currentOnAction(TimelineAction.LoadMoreNearEnd)
            }
            if (suppressNextMonthSync) {
                suppressNextMonthSync = false
                suppressedFirstIdx = firstIdx
            } else if (firstIdx != suppressedFirstIdx) {
                suppressedFirstIdx = -1
                val visibleDay = firstVisibleDayKey(items, firstIdx)
                if (visibleDay != null && visibleDay.length >= MONTH_PREFIX_LEN) {
                    currentOnAction(TimelineAction.VisibleMonthChanged("${visibleDay.take(MONTH_PREFIX_LEN)}-01"))
                }
            }
        }
    }

    LaunchedEffect(state.focusRequest?.id, state.items) {
        val request = state.focusRequest ?: return@LaunchedEffect
        if (state.items.isEmpty()) return@LaunchedEffect
        when (val target = request.target) {
            is TimelineFocusTarget.Asset -> focusMosaicAsset(target.assetId, state.items, listState, cellRequesters)
            is TimelineFocusTarget.Memory -> focusMemoryCard(target.memoryId, listState, memoryRequesters)
            is TimelineFocusTarget.Month -> {
                suppressNextMonthSync = true
                suppressedFirstIdx = focusScrubberMonth(target, state.items, listState, cellRequesters)
                withFrameNanos { }
                suppressNextMonthSync = false
            }
        }
        currentOnAction(TimelineAction.ConsumeFocusRequest)
    }
}

private fun firstVisibleDayKey(items: List<TimelineMosaicItem>, firstIdx: Int): String? =
    items.drop(firstIdx).firstNotNullOfOrNull { item ->
        when (item) {
            is TimelineMosaicItem.Header -> item.dayKey
            is TimelineMosaicItem.Row -> item.dayKey
            is TimelineMosaicItem.MemoriesRow -> null
        }
    }

internal suspend fun focusMemoryCard(
    memoryId: String,
    listState: LazyListState,
    memoryRequesters: Map<String, FocusRequester>,
) {
    listState.scrollToItem(0)
    withFrameNanos { }
    runCatching { memoryRequesters[memoryId]?.requestFocus() }
}

private suspend fun focusScrubberMonth(
    target: TimelineFocusTarget.Month,
    items: List<TimelineMosaicItem>,
    listState: LazyListState,
    cellRequesters: Map<String, FocusRequester>,
): Int {
    val pos = TimelineMosaicIndex.positionForScrubberMonth(items, target.monthKey, target.dayKey)
    if (pos == TimelineMosaicIndex.NO_POSITION) return -1
    listState.scrollToItem(pos)
    val clampedFirstIdx = listState.firstVisibleItemIndex
    if (target.focusMosaic) {
        val assetId = firstAssetIdForMonth(items, target.monthKey, target.dayKey)
        if (assetId != null) {
            withFrameNanos { }
            runCatching { cellRequesters[assetId]?.requestFocus() }
        }
    }
    return clampedFirstIdx
}

@Suppress("LongParameterList")
internal fun dispatchCellKeyAction(
    assetId: String,
    dayKey: String,
    action: TimelineFocusAction,
    state: TimelineUiState,
    scrubberRequester: FocusRequester,
    onMoveToAsset: (String) -> Unit,
    onMoveToMemory: (String) -> Unit,
    onAction: (TimelineAction) -> Unit,
): Boolean = when (action) {
    is TimelineFocusAction.Move -> {
        onMoveToAsset(action.assetId)
        true
    }
    TimelineFocusAction.ExitScrubber -> {
        if (state.buckets.isEmpty()) false else {
            runCatching { scrubberRequester.requestFocus() }
            true
        }
    }
    TimelineFocusAction.LoadOlder -> {
        onAction(TimelineAction.LoadOlderFromFocus(dayKey))
        true
    }
    TimelineFocusAction.LoadNewer -> {
        val memoryId = (state.items.firstOrNull() as? TimelineMosaicItem.MemoriesRow)
            ?.memories?.firstOrNull()?.id
        if (memoryId != null && TimelineMosaicIndex.isInFirstMosaicRow(state.items, assetId)) {
            onMoveToMemory(memoryId)
        } else {
            onAction(TimelineAction.LoadNewerFromFocus(dayKey))
        }
        true
    }
    TimelineFocusAction.Pass, TimelineFocusAction.Ignore -> false
}

internal suspend fun focusMosaicAsset(
    assetId: String,
    items: List<TimelineMosaicItem>,
    listState: LazyListState,
    cellRequesters: Map<String, FocusRequester>,
) {
    val index = TimelineMosaicIndex.positionOfAsset(items, assetId)
    if (index == TimelineMosaicIndex.NO_POSITION) return
    val visible = listState.layoutInfo.visibleItemsInfo.any { it.index == index }
    if (!visible) {
        listState.scrollToItem(index)
        withFrameNanos { }
    }
    runCatching { cellRequesters[assetId]?.requestFocus() }
}

internal fun resolveTimelineEntryRequester(
    state: TimelineUiState,
    listState: LazyListState,
    memoryRequesters: Map<String, FocusRequester>,
    cellRequesters: Map<String, FocusRequester>,
): FocusRequester? {
    val rememberedMemory = state.lastFocusedMemoryId?.let { memoryRequesters[it] }
    val rememberedAsset = state.lastFocusedAssetId?.let { cellRequesters[it] }
    val firstMemory = (state.items.firstOrNull() as? TimelineMosaicItem.MemoriesRow)
        ?.memories?.firstOrNull()?.id?.let { memoryRequesters[it] }
    val firstVisible = firstVisibleAssetId(state.items, listState)?.let { cellRequesters[it] }
    val firstAsset = firstMosaicAssetId(state.items)?.let { cellRequesters[it] }
    return rememberedMemory ?: rememberedAsset ?: firstMemory ?: firstVisible ?: firstAsset
}

internal fun firstMosaicAssetId(items: List<TimelineMosaicItem>): String? =
    items.filterIsInstance<TimelineMosaicItem.Row>().firstOrNull()?.cells?.firstOrNull()?.asset?.id

internal fun firstVisibleAssetId(items: List<TimelineMosaicItem>, listState: LazyListState): String? {
    val visibleRows = listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
        items.getOrNull(info.index) as? TimelineMosaicItem.Row
    }
    return visibleRows.firstOrNull()?.cells?.firstOrNull()?.asset?.id
}

private fun firstAssetIdForMonth(
    items: List<TimelineMosaicItem>,
    monthKey: String,
    preferredDayKey: String?,
): String? {
    val prefix = monthKey.take(MONTH_PREFIX_LEN)
    val row = items.filterIsInstance<TimelineMosaicItem.Row>().firstOrNull { row ->
        (preferredDayKey != null && row.dayKey == preferredDayKey) || row.dayKey.startsWith(prefix)
    }
    return row?.cells?.firstOrNull()?.asset?.id
}

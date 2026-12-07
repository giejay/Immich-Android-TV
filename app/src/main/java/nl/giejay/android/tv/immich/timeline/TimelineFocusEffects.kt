package nl.giejay.android.tv.immich.timeline

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
    LaunchedEffect(listState, state.items) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val firstVisibleIdx = info.visibleItemsInfo.firstOrNull()?.index ?: 0
            lastVisible to firstVisibleIdx
        }.distinctUntilChanged().collect { (lastVisible, firstIdx) ->
            if (state.items.isNotEmpty() && lastVisible >= state.items.lastIndex - PREFETCH_ITEM_THRESHOLD) {
                onAction(TimelineAction.LoadMoreNearEnd)
            }
            val visibleDay = firstVisibleDayKey(state.items, firstIdx)
            if (visibleDay != null && visibleDay.length >= MONTH_PREFIX_LEN) {
                onAction(TimelineAction.VisibleMonthChanged("${visibleDay.take(MONTH_PREFIX_LEN)}-01"))
            }
        }
    }

    LaunchedEffect(state.focusRequest?.id, state.items) {
        val request = state.focusRequest ?: return@LaunchedEffect
        if (state.items.isEmpty()) return@LaunchedEffect
        when (val target = request.target) {
            is TimelineFocusTarget.Asset -> focusMosaicAsset(target.assetId, state.items, listState, cellRequesters)
            is TimelineFocusTarget.Memory -> focusMemoryCard(target.memoryId, listState, memoryRequesters)
            is TimelineFocusTarget.Month -> focusScrubberMonth(target, state.items, listState, cellRequesters)
        }
        onAction(TimelineAction.ConsumeFocusRequest)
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

private suspend fun focusMemoryCard(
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
) {
    val pos = TimelineMosaicIndex.positionForScrubberMonth(items, target.monthKey, target.dayKey)
    if (pos != TimelineMosaicIndex.NO_POSITION) listState.scrollToItem(pos)
    if (target.focusMosaic) {
        val assetId = firstAssetIdForMonth(items, target.monthKey, target.dayKey) ?: return
        withFrameNanos { }
        runCatching { cellRequesters[assetId]?.requestFocus() }
    }
}

internal fun dispatchCellKeyAction(
    assetId: String,
    dayKey: String,
    action: TimelineFocusAction,
    state: TimelineUiState,
    memoryRequesters: Map<String, FocusRequester>,
    scrubberRequester: FocusRequester,
    onMoveToAsset: (String) -> Unit,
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
            runCatching { memoryRequesters[memoryId]?.requestFocus() }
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
    items: List<TimelineMosaicItem>,
    lastMemoryId: String?,
    lastAssetId: String?,
    memoryRequesters: Map<String, FocusRequester>,
    cellRequesters: Map<String, FocusRequester>,
): FocusRequester? {
    val rememberedMemory = lastMemoryId?.let { memoryRequesters[it] }
    val rememberedAsset = lastAssetId?.let { cellRequesters[it] }
    val firstMemory = (items.firstOrNull() as? TimelineMosaicItem.MemoriesRow)
        ?.memories?.firstOrNull()?.id?.let { memoryRequesters[it] }
    val firstAsset = firstMosaicAssetId(items)?.let { cellRequesters[it] }
    return rememberedMemory ?: rememberedAsset ?: firstMemory ?: firstAsset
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

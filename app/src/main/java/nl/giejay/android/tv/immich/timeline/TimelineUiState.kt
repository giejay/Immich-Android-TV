package nl.giejay.android.tv.immich.timeline

import androidx.compose.runtime.Immutable
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary

@Immutable
data class TimelineUiState(
    val partnerName: String? = null,
    val hostName: String = "",
    val apiKey: String = "",
    val loadEdited: Boolean = false,
    val forceOriginalVideo: Boolean = false,
    val buckets: List<TimeBucketSummary> = emptyList(),
    val items: List<TimelineMosaicItem> = emptyList(),
    val neighbors: Map<String, TimelineFocusNeighbors> = emptyMap(),
    val days: List<TimelineDay> = emptyList(),
    val activeMonthKey: String? = null,
    val focusRequest: TimelineFocusRequest? = null,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
) {
    val isPartnerMode: Boolean get() = partnerName != null
    val isEmpty: Boolean get() = !isLoading && errorMessage == null && items.isEmpty()
}

@Immutable
data class TimelineFocusRequest(
    val target: TimelineFocusTarget,
    val id: Int,
)

sealed interface TimelineFocusTarget {
    data class Asset(val assetId: String, val scrollToPosition: Boolean) : TimelineFocusTarget
    data class Month(val monthKey: String, val dayKey: String?, val focusMosaic: Boolean) : TimelineFocusTarget
    data class Memory(val memoryId: String) : TimelineFocusTarget
}

sealed interface TimelineAction {
    data class SetViewport(
        val widthPx: Int,
        val rowHeightPx: Int,
        val gapPx: Int,
        val todayLabel: String,
        val yesterdayLabel: String,
    ) : TimelineAction

    data class FocusAsset(val assetId: String, val dayKey: String) : TimelineAction
    data class FocusMemory(val memoryId: String) : TimelineAction
    data class LoadOlderFromFocus(val dayKey: String) : TimelineAction
    data class LoadNewerFromFocus(val dayKey: String) : TimelineAction
    data object LoadMoreNearEnd : TimelineAction
    data class JumpToMonth(val monthKey: String, val focusMosaic: Boolean) : TimelineAction
    data class VisibleMonthChanged(val monthKey: String) : TimelineAction
    data object ConsumeFocusRequest : TimelineAction
    data object Refresh : TimelineAction
    data object ClearError : TimelineAction
}

data class TimelineSliderSeed(
    val initialAssets: List<Asset>,
    val startAssetId: String,
    val loadMore: suspend () -> Pair<List<Asset>, Boolean>,
)

package nl.giejay.android.tv.immich.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.giejay.android.tv.immich.home.HomeSliderLauncher

/** Wires [TimelineScreen] to [TimelineViewModel] for both the Home section and partner timelines. */
@Composable
fun TimelineRoute(
    viewModel: TimelineViewModel,
    onOpenAsset: (assetId: String) -> Unit,
    onOpenMemory: (memoryId: String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TimelineScreen(
        state = state,
        onAction = viewModel::onAction,
        onOpenAsset = onOpenAsset,
        onOpenMemory = onOpenMemory,
    )
}

internal fun launchTimelineAssetSlider(
    viewModel: TimelineViewModel,
    sliderLauncher: HomeSliderLauncher,
    assetId: String,
    navigate: () -> Unit,
) {
    val seed = viewModel.sliderSeedForAsset(assetId) ?: return
    sliderLauncher.launch(
        assets = seed.initialAssets,
        startAssetId = seed.startAssetId,
        timelineView = false,
        hideMediaCount = true,
        loadMoreAssets = seed.loadMore,
        onAssetSelected = { id -> viewModel.onReturnFromSlider(assetId = id) },
        navigate = navigate,
    )
}

internal fun launchTimelineMemorySlider(
    viewModel: TimelineViewModel,
    sliderLauncher: HomeSliderLauncher,
    memoryId: String,
    navigate: () -> Unit,
) {
    val memory = viewModel.memoryById(memoryId) ?: return
    if (memory.assets.isEmpty()) return
    sliderLauncher.launch(
        assets = memory.assets,
        timelineView = true,
        hideMediaCount = true,
        onAssetSelected = { viewModel.onReturnFromSlider(memoryId = memoryId) },
        navigate = navigate,
    )
}

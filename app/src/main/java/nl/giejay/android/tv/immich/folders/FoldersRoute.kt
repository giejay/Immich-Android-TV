package nl.giejay.android.tv.immich.folders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Wires [FoldersScreen] to its ViewModel; [onOpenSlider] starts the slider, optionally at an asset. */
@Composable
fun FoldersRoute(
    viewModel: FoldersViewModel,
    onOpenSlider: (startAssetId: String?) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FoldersScreen(
        state = state,
        onAction = viewModel::onAction,
        onOpenAsset = onOpenSlider,
        onPlayFolder = { onOpenSlider(null) },
    )
}

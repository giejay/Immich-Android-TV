package nl.giejay.android.tv.immich.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.giejay.android.tv.immich.api.model.Asset

@Composable
fun PhotoSearchRoute(viewModel: PhotoSearchViewModel, onAsset: (Asset) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PhotoSearchScreen(
        state = state,
        onEdit = viewModel::edit,
        onSubmit = viewModel::submit,
        onClear = viewModel::clear,
        onMore = viewModel::loadMore,
        onAsset = onAsset,
        onFocusRestored = viewModel::clearRestoredFocus,
    )
}

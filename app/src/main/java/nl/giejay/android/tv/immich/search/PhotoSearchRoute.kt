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
        onClearFilters = { viewModel.clearFilters() },
        onMore = viewModel::loadMore,
        onAsset = onAsset,
        onFocusRestored = viewModel::clearRestoredFocus,
        onPlacesOpened = viewModel::loadPlaces,
    )
}

private fun PhotoSearchViewModel.clearFilters() {
    edit { filters ->
        filters.copy(
            people = emptySet(),
            from = "",
            to = "",
            country = "",
            state = "",
            city = "",
            media = SearchMedia.ALL,
        )
    }
}

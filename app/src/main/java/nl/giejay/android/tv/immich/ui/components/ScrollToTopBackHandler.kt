package nl.giejay.android.tv.immich.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.launch

/**
 * Reusable BackHandler for scrollable pages:
 * When the grid/list is scrolled away from the top, pressing Back scrolls to the top
 * and focuses the first item. Pressing Back again passes through to the nav rail.
 */
@Composable
fun ScrollToTopBackHandler(
    hasItems: Boolean,
    firstItemRequester: FocusRequester?,
    onScrollToTop: suspend () -> Unit,
    canScrollUp: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    val enabled = hasItems && canScrollUp

    BackHandler(enabled = enabled) {
        scope.launch {
            onScrollToTop()
            withFrameNanos { }
            firstItemRequester?.let { runCatching { it.requestFocus() } }
        }
    }
}

/** [ScrollToTopBackHandler] overload for [LazyGridState]. */
@Composable
fun ScrollToTopBackHandler(
    gridState: LazyGridState,
    hasItems: Boolean,
    firstItemRequester: FocusRequester?,
) {
    val canScrollUp by remember(gridState) {
        derivedStateOf { gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0 }
    }
    ScrollToTopBackHandler(
        hasItems = hasItems,
        firstItemRequester = firstItemRequester,
        canScrollUp = canScrollUp,
        onScrollToTop = { gridState.scrollToItem(0) },
    )
}

/** [ScrollToTopBackHandler] overload for [LazyListState]. */
@Composable
fun ScrollToTopBackHandler(
    listState: LazyListState,
    hasItems: Boolean,
    firstItemRequester: FocusRequester?,
) {
    val canScrollUp by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
    }
    ScrollToTopBackHandler(
        hasItems = hasItems,
        firstItemRequester = firstItemRequester,
        canScrollUp = canScrollUp,
        onScrollToTop = { listState.scrollToItem(0) },
    )
}

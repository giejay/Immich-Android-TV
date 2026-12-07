package nl.giejay.android.tv.immich.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.launch

/**
 * Reports focus changes on the first item of a screen (e.g. the primary action button or top-left card).
 */
@Composable
fun Modifier.onFirstItemFocusChanged(onFocusChanged: (Boolean) -> Unit): Modifier =
    this.onFocusChanged { onFocusChanged(it.isFocused) }

/**
 * Reusable BackHandler for scrollable pages:
 * When focus is not on the first item or the page is scrolled down, pressing Back scrolls to the top
 * and focuses the first item. Pressing Back again passes through to the nav rail.
 */
@Composable
fun ScrollToTopBackHandler(
    hasItems: Boolean,
    isFirstItemFocused: Boolean,
    firstItemRequester: FocusRequester?,
    onScrollToTop: suspend () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val enabled = hasItems && !isFirstItemFocused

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
    isFirstItemFocused: Boolean,
    firstItemRequester: FocusRequester?,
) {
    ScrollToTopBackHandler(
        hasItems = hasItems,
        isFirstItemFocused = isFirstItemFocused,
        firstItemRequester = firstItemRequester,
        onScrollToTop = { gridState.scrollToItem(0) },
    )
}

/** [ScrollToTopBackHandler] overload for [LazyListState]. */
@Composable
fun ScrollToTopBackHandler(
    listState: LazyListState,
    hasItems: Boolean,
    isFirstItemFocused: Boolean,
    firstItemRequester: FocusRequester?,
) {
    ScrollToTopBackHandler(
        hasItems = hasItems,
        isFirstItemFocused = isFirstItemFocused,
        firstItemRequester = firstItemRequester,
        onScrollToTop = { listState.scrollToItem(0) },
    )
}

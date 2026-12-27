package nl.giejay.android.tv.immich.ui.components.mosaic

import android.view.KeyEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/**
 * One row of a photo mosaic. The caller draws the tiles; the modifier it gets for each one carries
 * the size, the focus requester and the D-pad handling.
 *
 * @param requesters filled with the focus requester of every tile on screen
 * @param onDpad handles a D-pad key code on a cell; false leaves it to the default focus search
 */
@Composable
fun <T> MosaicRow(
    cells: List<MosaicCell<T>>,
    gap: Dp,
    requesters: MutableMap<String, FocusRequester>,
    onDpad: (cell: MosaicCell<T>, keyCode: Int) -> Boolean,
    modifier: Modifier = Modifier,
    tile: @Composable (cell: MosaicCell<T>, modifier: Modifier) -> Unit,
) {
    val density = LocalDensity.current
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(gap)) {
        cells.forEach { cell ->
            key(cell.id) {
                val requester = remember { FocusRequester() }
                DisposableEffect(requester) {
                    requesters[cell.id] = requester
                    onDispose {
                        // The cell may already be on screen again in another row.
                        if (requesters[cell.id] === requester) requesters.remove(cell.id)
                    }
                }
                val tileModifier = with(density) { Modifier.size(cell.widthPx.toDp(), cell.heightPx.toDp()) }
                    .focusRequester(requester)
                    .onPreviewKeyEvent { event ->
                        val keyCode = if (event.type == KeyEventType.KeyDown) event.key.toDpadKeyCode() else null
                        keyCode != null && onDpad(cell, keyCode)
                    }
                tile(cell, tileModifier)
            }
        }
    }
}

/** Focuses a cell of the row at [rowIndex], and scrolls there first when the row is not on screen. */
suspend fun focusMosaicCell(
    cellId: String,
    rowIndex: Int,
    listState: LazyListState,
    requesters: Map<String, FocusRequester>,
) {
    if (listState.layoutInfo.visibleItemsInfo.none { it.index == rowIndex }) {
        listState.scrollToItem(rowIndex)
        withFrameNanos { }
    }
    runCatching { requesters[cellId]?.requestFocus() }
}

private fun Key.toDpadKeyCode(): Int? = when (this) {
    Key.DirectionLeft -> KeyEvent.KEYCODE_DPAD_LEFT
    Key.DirectionRight -> KeyEvent.KEYCODE_DPAD_RIGHT
    Key.DirectionUp -> KeyEvent.KEYCODE_DPAD_UP
    Key.DirectionDown -> KeyEvent.KEYCODE_DPAD_DOWN
    else -> null
}

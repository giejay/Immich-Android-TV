package nl.giejay.android.tv.immich.settings.prefs

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester

private const val FOCUS_ATTEMPTS = 5

/**
 * Focus memory for one pref screen in the settings pane. Rows are identified by their focus key.
 *
 * - Focus entering the pane goes to [entryTarget]: the row focused last, else the first row.
 * - [focus] moves focus to a row after the content changed. It updates the memory first, so the
 *   entry redirect and the request agree on the target.
 */
@Stable
class PaneFocusState {
    private val requesters = mutableMapOf<String, FocusRequester>()
    private var lastFocusedKey by mutableStateOf<String?>(null)
    private var focusedKey by mutableStateOf<String?>(null)

    fun requesterFor(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

    fun onFocusEvent(key: String, hasFocus: Boolean) {
        if (hasFocus) {
            lastFocusedKey = key
            focusedKey = key
        } else if (focusedKey == key) {
            focusedKey = null
        }
    }

    fun entryTarget(focusKeys: List<String>): FocusRequester? {
        val key = lastFocusedKey?.takeIf { it in focusKeys } ?: focusKeys.firstOrNull()
        return key?.let { requesters[it] }
    }

    /**
     * Moves focus to the row with [key], at [index] in [listState]. When the focused row was just
     * removed (a sub-screen opened, a choice collapsed), Compose re-homes focus a frame later and
     * can override a single request, so this retries until the target reports focus.
     */
    suspend fun focus(key: String, index: Int, listState: LazyListState) {
        lastFocusedKey = key
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.scrollToItem(index)
        repeat(FOCUS_ATTEMPTS) {
            // The target may only be composed after the scroll is laid out.
            withFrameNanos { }
            if (focusedKey == key) return
            runCatching { requesters[key]?.requestFocus() }
        }
    }
}

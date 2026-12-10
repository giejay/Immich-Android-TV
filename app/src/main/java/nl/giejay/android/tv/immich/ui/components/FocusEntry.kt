package nl.giejay.android.tv.immich.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent

/**
 * Makes this node a focus group that hands focus entering it from outside to [target] — typically
 * the selected item of a menu — instead of the child nearest to where focus came from. Without this,
 * pressing right from the bottom of the nav rail lands on whatever sits lowest in the next column.
 *
 * [target] is read when focus enters, so it may change between compositions. When it returns `null`
 * or a requester that is not attached (an off-screen lazy item), the default geometric search runs.
 * Moves between children of the group, and explicit focus requests for a child, are not affected.
 */
fun Modifier.focusEntryTarget(target: () -> FocusRequester?): Modifier = this
    .focusProperties {
        onEnter = {
            if (requestedFocusDirection.isDpadMove()) {
                target()?.let { requester -> runCatching { requester.requestFocus() } }
            }
        }
    }
    .focusGroup()

/**
 * Makes this node a focus group that remembers its focused child: focus entering from outside
 * returns to that child, or goes to [fallback] (usually the first item) the first time.
 *
 * Used instead of Compose's `focusRestorer`, which in nested shell/content layouts fell back to the
 * nearest child on first entry; the behaviour here is pinned by `BentoHomeScreenTest`.
 */
@Composable
fun Modifier.focusMemory(fallback: FocusRequester): Modifier {
    val group = remember { FocusRequester() }
    return this
        // A key event passes this ancestor before it moves focus, so the child is saved while it
        // still has focus; saving in onExit is too late (the child has already lost focus there).
        .onPreviewKeyEvent {
            group.saveFocusedChild()
            false
        }
        .focusRequester(group)
        .focusProperties {
            onEnter = {
                if (requestedFocusDirection.isDpadMove() && !group.restoreFocusedChild()) {
                    runCatching { fallback.requestFocus() }
                }
            }
        }
        .focusGroup()
}

/** Only D-pad moves are redirected; an explicit `requestFocus` on a child must keep its target. */
private fun FocusDirection.isDpadMove(): Boolean =
    this == FocusDirection.Left || this == FocusDirection.Right ||
        this == FocusDirection.Up || this == FocusDirection.Down

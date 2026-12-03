package nl.giejay.android.tv.immich.ui.shell

import android.content.Context
import android.graphics.Rect
import android.view.KeyEvent
import android.view.View
import android.view.ViewParent
import android.widget.FrameLayout
import java.lang.ref.WeakReference

/**
 * Wraps a View-based fragment container hosted inside a Compose `AndroidView`:
 * - unhandled directional D-pad keys resolve internal focus moves (`View.focusSearch`) before
 *   Compose's parent focus search can pull focus out to an adjacent navigation rail or top bar;
 * - focus entering from Compose (e.g. right from the nav rail) returns to the view focused here
 *   last, as long as it is still shown, instead of the view nearest to the nav item.
 */
class FocusPreservingHost(context: Context) : FrameLayout(context) {

    private var lastFocused: WeakReference<View>? = null

    override fun requestChildFocus(child: View?, focused: View?) {
        super.requestChildFocus(child, focused)
        lastFocused = focused?.let(::WeakReference)
    }

    override fun onRequestFocusInDescendants(direction: Int, previouslyFocusedRect: Rect?): Boolean {
        val remembered = lastFocused?.get()
            ?.takeIf { it.isAttachedToWindow && it.isShown && isStrictDescendant(it) }
        return remembered?.requestFocus() == true ||
            super.onRequestFocusInDescendants(direction, previouslyFocusedRect)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        super.dispatchKeyEvent(event) || moveInternalFocusIfPossible(event)

    private fun moveInternalFocusIfPossible(event: KeyEvent): Boolean {
        val direction = if (event.action == KeyEvent.ACTION_DOWN) event.keyCode.toViewFocusDirection() else null
        val focused = if (direction != null) findFocus() else null
        val next = if (direction != null) focused?.focusSearch(direction) else null
        return next != null && next !== focused && isStrictDescendant(next) && next.requestFocus()
    }

    private fun isStrictDescendant(candidate: View): Boolean {
        var parent: ViewParent? = candidate.parent
        while (parent != null) {
            if (parent === this) return true
            parent = parent.parent
        }
        return false
    }
}

internal fun Int.toViewFocusDirection(): Int? = when (this) {
    KeyEvent.KEYCODE_DPAD_LEFT -> View.FOCUS_LEFT
    KeyEvent.KEYCODE_DPAD_RIGHT -> View.FOCUS_RIGHT
    KeyEvent.KEYCODE_DPAD_UP -> View.FOCUS_UP
    KeyEvent.KEYCODE_DPAD_DOWN -> View.FOCUS_DOWN
    else -> null
}

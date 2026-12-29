package nl.giejay.mediaslider.view

import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController

/**
 * Hides the status and navigation bar of the window this view is in; a swipe from the edge shows
 * them for a moment. A TV has no such bars, but phones and tablets do. Needs Android 11.
 */
internal fun View.hideSystemBars() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    windowInsetsController?.apply {
        systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsets.Type.systemBars())
    }
}

internal fun View.showSystemBars() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
    windowInsetsController?.show(WindowInsets.Type.systemBars())
}

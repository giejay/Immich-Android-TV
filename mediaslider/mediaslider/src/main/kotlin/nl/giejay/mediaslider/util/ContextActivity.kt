package nl.giejay.mediaslider.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/**
 * The activity behind this context, or null when there is none, as in the screensaver service.
 * Hilt hands fragments a wrapped context, so `this is Activity` alone misses it.
 */
internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

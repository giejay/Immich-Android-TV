package nl.giejay.android.tv.immich.screensaver

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.StringRes
import nl.giejay.android.tv.immich.R
import nl.giejay.mediaslider.view.MediaSliderView
import kotlin.random.Random

/**
 * Tells why the screensaver has no photos to show, instead of leaving the screen black.
 *
 * It can stay on screen for hours, so the picture and text keep moving to another spot to prevent
 * burn-in.
 */
@SuppressLint("ViewConstructor") // only created from code
internal class ScreenSaverErrorView(
    context: Context,
    private val random: Random = Random.Default,
) : FrameLayout(context) {
    private val content: View
    private val moveAndRepeat = Runnable {
        content.animate().alpha(0f).setDuration(FADE_MILLIS).withEndAction {
            moveToRandomSpot()
            content.animate().alpha(1f).setDuration(FADE_MILLIS)
            scheduleMove()
        }
    }

    init {
        id = R.id.screensaver_error
        setBackgroundColor(Color.BLACK)
        content = LayoutInflater.from(context).inflate(R.layout.screensaver_error, this, false)
        addView(content)
    }

    fun setMessage(@StringRes messageRes: Int) {
        findViewById<TextView>(R.id.screensaver_error_message).setText(messageRes)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (changed) moveToRandomSpot()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        scheduleMove()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(moveAndRepeat)
        content.animate().cancel()
        super.onDetachedFromWindow()
    }

    private fun scheduleMove() {
        if (isAttachedToWindow) postDelayed(moveAndRepeat, MOVE_INTERVAL_MILLIS)
    }

    private fun moveToRandomSpot() {
        content.translationX = random.nextFloat() * (width - content.width).coerceAtLeast(0)
        content.translationY = random.nextFloat() * (height - content.height).coerceAtLeast(0)
    }

    companion object {
        const val MOVE_INTERVAL_MILLIS = 20_000L
        const val FADE_MILLIS = 800L
    }
}

/** Covers the slider with [ScreenSaverErrorView], or changes the message if it is already there. */
internal fun MediaSliderView.showScreenSaverError(@StringRes messageRes: Int) {
    val errorView = findViewById<ScreenSaverErrorView>(R.id.screensaver_error)
        ?: ScreenSaverErrorView(context).also { addView(it, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
    errorView.setMessage(messageRes)
}

internal fun MediaSliderView.hideScreenSaverError() {
    findViewById<View>(R.id.screensaver_error)?.let(::removeView)
}

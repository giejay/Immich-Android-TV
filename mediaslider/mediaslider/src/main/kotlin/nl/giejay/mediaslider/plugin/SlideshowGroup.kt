package nl.giejay.mediaslider.plugin

import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.widget.LinearLayout
import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import com.zeuskartik.mediaslider.R
import nl.giejay.mediaslider.overlay.SliderStyle
import nl.giejay.mediaslider.view.SlideshowDirection

private const val GROUP_FILL_ALPHA = 26
private const val LABEL_MARGIN_DP = 7

/**
 * The "◀ Slideshow ▶" part of the controls bar (#378). The side the slideshow runs in is filled with
 * the accent colour and stops it; the other side starts it or turns it around.
 */
internal class SlideshowGroup(private val context: Context, style: SliderStyle, buttons: PillButtonFactory) {

    private val backward = buttons.iconButton(
        PillButtonSpec(
            R.id.slider_ctrl_slideshow_backward, R.drawable.ic_slider_play_backward,
            "slider_ctrl_slideshow_backward", R.string.slider_controls_slideshow_backward,
        ),
    )
    private val forward = buttons.iconButton(
        PillButtonSpec(
            R.id.slider_ctrl_slideshow_forward, R.drawable.ic_slider_play,
            "slider_ctrl_slideshow_forward", R.string.slider_controls_slideshow_forward,
        ),
    )

    val backwardButton: LinearLayout = backward.view
    val forwardButton: LinearLayout = forward.view

    val root: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
        addView(backwardButton)
        addView(
            barText(context, style, context.getString(R.string.slideshow)).apply { maxLines = 1 },
            wrapContent().apply {
                marginStart = context.dp(LABEL_MARGIN_DP)
                marginEnd = context.dp(LABEL_MARGIN_DP)
            },
        )
        addView(forwardButton)
    }

    fun show(style: SliderStyle, running: SlideshowDirection?) {
        root.background = roundedFill(context, ColorUtils.setAlphaComponent(style.primaryTextColor, GROUP_FILL_ALPHA))
        showButton(
            backward, style, running == SlideshowDirection.BACKWARD,
            R.drawable.ic_slider_play_backward, R.string.slider_controls_slideshow_backward,
        )
        showButton(
            forward, style, running == SlideshowDirection.FORWARD,
            R.drawable.ic_slider_play, R.string.slider_controls_slideshow_forward,
        )
    }

    private fun showButton(
        button: PillButton,
        style: SliderStyle,
        isRunning: Boolean,
        idleIcon: Int,
        @StringRes idleDescription: Int,
    ) {
        button.icon.setImageResource(if (isRunning) R.drawable.ic_slider_pause else idleIcon)
        button.icon.imageTintList =
            ColorStateList.valueOf(if (isRunning) style.onAccentColor else style.primaryTextColor)
        button.view.background =
            if (isRunning) accentPillDrawable(context, style) else pillDrawable(context, style)
        button.view.contentDescription =
            context.getString(if (isRunning) R.string.slider_controls_slideshow_stop else idleDescription)
    }
}

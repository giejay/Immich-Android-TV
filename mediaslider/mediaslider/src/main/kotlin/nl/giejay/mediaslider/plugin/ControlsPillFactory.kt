package nl.giejay.mediaslider.plugin

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import androidx.core.graphics.ColorUtils
import com.zeuskartik.mediaslider.R
import nl.giejay.mediaslider.overlay.SliderStyle
import kotlin.math.roundToInt

private const val FULL_PILL_RADIUS_DP = 999f
private const val BAR_PADDING_DP = 4
private const val BAR_ITEM_GAP_DP = 3
private const val BUTTON_SIZE_DP = 32
private const val BUTTON_PAD_H_DP = 11
private const val ICON_SIZE_DP = 13
private const val LABEL_TEXT_SP = 10f
private const val LABEL_GAP_DP = 5
private const val DIVIDER_WIDTH_DP = 1
private const val DIVIDER_HEIGHT_DP = 15
private const val DIVIDER_MARGIN_H_DP = 4
private const val FOCUS_STROKE_DP = 2
private const val BAR_BORDER_DP = 1
private const val GLASS_ALPHA = 204
private const val FOCUSED_FILL_ALPHA = 48
private const val ACTIVE_FILL_ALPHA = 40
private const val TRACK_ALPHA = 36
private const val DIVIDER_COLOR = 0x33FFFFFF
private const val DEFAULT_SEEK_MAX = 100
private const val FOCUSED_SCALE = 1.06f
private const val IDLE_SCALE = 1.0f

internal class ControlsBarViews(
    val rootContainer: LinearLayout,
    val videoProgressRow: LinearLayout,
    val seekBar: SeekBar,
    val positionText: TextView,
    val durationText: TextView,
    val glassPillBar: LinearLayout,
    val previousButton: LinearLayout,
    val playPauseButton: LinearLayout,
    val playPauseIcon: ImageView,
    val nextButton: LinearLayout,
    val muteButton: LinearLayout,
    val muteIcon: ImageView,
    val externalPlayerButton: LinearLayout,
    val intervalButton: LinearLayout,
    val intervalLabel: TextView,
    val shuffleButton: LinearLayout,
    val detailsButton: LinearLayout,
    val favoriteButton: LinearLayout,
    val favoriteIcon: ImageView,
    val overlayButton: LinearLayout,
    val progressTrack: FrameLayout,
    val progressFill: View,
)

private data class ButtonBuildSpec(
    @IdRes val viewId: Int,
    @DrawableRes val iconRes: Int,
    val tag: String,
    @StringRes val contentDescriptionRes: Int,
    val label: String? = null,
    val isPrimary: Boolean = false,
)

/** Programmatically constructs Bento-styled glass controls and progress views without Compose dependencies. */
@Suppress("TooManyFunctions")
internal object ControlsPillFactory {

    fun build(
        context: Context,
        style: SliderStyle,
        onInteraction: () -> Unit,
    ): ControlsBarViews {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
            clipChildren = false
            clipToPadding = false
        }
        val seekRow = buildVideoSeekRow(context, style, onInteraction)
        root.addView(seekRow.row)

        val pillBar = LinearLayout(context).apply {
            id = R.id.slideshow_controls_bar
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            tag = "slideshow_controls_bar"
            val padPx = context.dp(BAR_PADDING_DP)
            setPadding(padPx, padPx, padPx, padPx)
            background = glassBackground(context, style)
            clipChildren = false
            clipToPadding = false
        }
        root.addView(pillBar)

        val track = FrameLayout(context).apply {
            setBackgroundColor(ColorUtils.setAlphaComponent(style.primaryTextColor, TRACK_ALPHA))
            visibility = View.GONE
        }
        val fill = View(context).apply { setBackgroundColor(style.accentColor) }
        track.addView(fill, FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT))

        val primary = buildPrimaryButtons(pillBar, style, onInteraction)
        addDivider(context, pillBar)
        val secondary = buildSecondaryButtons(pillBar, style, onInteraction)

        return ControlsBarViews(
            rootContainer = root,
            videoProgressRow = seekRow.row,
            seekBar = seekRow.seekBar,
            positionText = seekRow.positionText,
            durationText = seekRow.durationText,
            glassPillBar = pillBar,
            previousButton = primary.prev,
            playPauseButton = primary.playPause,
            playPauseIcon = primary.playIcon,
            nextButton = primary.next,
            muteButton = primary.mute,
            muteIcon = primary.muteIcon,
            externalPlayerButton = primary.external,
            intervalButton = secondary.interval,
            intervalLabel = secondary.intervalLabel,
            shuffleButton = secondary.shuffle,
            detailsButton = secondary.details,
            favoriteButton = secondary.favorite,
            favoriteIcon = secondary.favoriteIcon,
            overlayButton = secondary.overlay,
            progressTrack = track,
            progressFill = fill,
        )
    }

    private fun buildPrimaryButtons(
        pillBar: LinearLayout,
        style: SliderStyle,
        onInteraction: () -> Unit,
    ): PrimaryButtonsTuple {
        val (prevBtn, _) = addButton(
            pillBar, style, onInteraction,
            ButtonBuildSpec(
                R.id.slider_ctrl_prev, R.drawable.ic_slider_prev,
                "slider_ctrl_prev", R.string.image_controller_previous,
            ),
        )
        val (playBtn, playIcon) = addButton(
            pillBar, style, onInteraction,
            ButtonBuildSpec(
                R.id.slider_ctrl_play_pause, R.drawable.ic_slider_play,
                "slider_ctrl_play_pause", R.string.media_play, isPrimary = true,
            ),
        )
        val (nextBtn, _) = addButton(
            pillBar, style, onInteraction,
            ButtonBuildSpec(
                R.id.slider_ctrl_next, R.drawable.ic_slider_next,
                "slider_ctrl_next", R.string.image_controller_next,
            ),
        )
        val (muteBtn, muteIcon) = addButton(
            pillBar, style, onInteraction,
            ButtonBuildSpec(
                R.id.slider_ctrl_mute, R.drawable.ic_slider_unmute,
                "slider_ctrl_mute", R.string.media_mute,
            ),
        )
        muteBtn.visibility = View.GONE
        val (extBtn, _) = addButton(
            pillBar, style, onInteraction,
            ButtonBuildSpec(
                R.id.slider_ctrl_external, R.drawable.ic_open_external,
                "slider_ctrl_external", R.string.open_in_external_player,
            ),
        )
        extBtn.visibility = View.GONE
        return PrimaryButtonsTuple(prevBtn, playBtn, playIcon, nextBtn, muteBtn, muteIcon, extBtn)
    }

    private fun buildSecondaryButtons(
        pillBar: LinearLayout,
        style: SliderStyle,
        onInteraction: () -> Unit,
    ): SecondaryButtonsTuple {
        val context = pillBar.context
        val (intervalBtn, intervalLbl) = addLabeledButton(
            pillBar, style, onInteraction,
            ButtonBuildSpec(
                R.id.slider_ctrl_interval, R.drawable.ic_slider_clock,
                "slider_ctrl_interval", R.string.slider_controls_interval, "6 s",
            ),
        )
        val (shuffleBtn, _) = addLabeledButton(
            pillBar, style, onInteraction,
            ButtonBuildSpec(
                R.id.slider_ctrl_shuffle, R.drawable.ic_slider_shuffle,
                "slider_ctrl_shuffle", R.string.slider_controls_shuffle,
                context.getString(R.string.slider_controls_shuffle),
            ),
        )
        val (detailsBtn, _) = addLabeledButton(
            pillBar, style, onInteraction,
            ButtonBuildSpec(
                R.id.slider_ctrl_details, R.drawable.ic_slider_details,
                "slider_ctrl_details", R.string.slider_controls_details,
                context.getString(R.string.slider_controls_details),
            ),
        )
        val (favBtn, favIcon) = addButton(
            pillBar, style, onInteraction,
            ButtonBuildSpec(
                R.id.slider_ctrl_favorite, R.drawable.ic_favorite_border,
                "slider_ctrl_favorite", R.string.favorite,
            ),
        )
        val (overlayBtn, _) = addLabeledButton(
            pillBar, style, onInteraction,
            ButtonBuildSpec(
                R.id.slider_ctrl_overlay, R.drawable.ic_slider_overlay,
                "slider_ctrl_overlay", R.string.slider_controls_overlay,
                context.getString(R.string.slider_controls_overlay),
            ),
        )
        return SecondaryButtonsTuple(intervalBtn, intervalLbl, shuffleBtn, detailsBtn, favBtn, favIcon, overlayBtn)
    }

    fun applyStyle(views: ControlsBarViews, style: SliderStyle, isShuffleActive: Boolean, isFavorite: Boolean) {
        views.glassPillBar.background = glassBackground(views.glassPillBar.context, style)
        views.progressTrack.setBackgroundColor(ColorUtils.setAlphaComponent(style.primaryTextColor, TRACK_ALPHA))
        views.progressFill.setBackgroundColor(style.accentColor)
        views.playPauseButton.background = accentCircleDrawable(views.playPauseButton.context, style)
        views.playPauseIcon.imageTintList = ColorStateList.valueOf(style.onAccentColor)

        listOf(
            views.previousButton,
            views.nextButton,
            views.muteButton,
            views.externalPlayerButton,
            views.intervalButton,
            views.detailsButton,
            views.overlayButton,
        ).forEach { it.background = secondaryPillDrawable(it.context, style, highlighted = false) }

        views.shuffleButton.background = secondaryPillDrawable(views.shuffleButton.context, style, isShuffleActive)
        views.favoriteButton.background = secondaryPillDrawable(views.favoriteButton.context, style, isFavorite)
        views.favoriteIcon.imageTintList = ColorStateList.valueOf(
            if (isFavorite) style.accentColor else style.primaryTextColor,
        )
        views.seekBar.progressTintList = ColorStateList.valueOf(style.accentColor)
        views.seekBar.thumbTintList = ColorStateList.valueOf(style.accentColor)
    }

    private fun buildVideoSeekRow(
        context: Context,
        style: SliderStyle,
        onInteraction: () -> Unit,
    ): SeekRowTuple {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            background = glassBackground(context, style)
            val padH = context.dp(BUTTON_PAD_H_DP)
            val padV = context.dp(BAR_PADDING_DP)
            setPadding(padH, padV, padH, padV)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = context.dp(LABEL_GAP_DP) }
        }
        val posText = timeText(context, style)
        val durText = timeText(context, style)
        val seekBar = SeekBar(context).apply {
            id = R.id.slider_ctrl_seekbar
            max = DEFAULT_SEEK_MAX
            isFocusable = true
            isFocusableInTouchMode = false
            progressTintList = ColorStateList.valueOf(style.accentColor)
            thumbTintList = ColorStateList.valueOf(style.accentColor)
            setOnFocusChangeListener { _, hasFocus -> if (hasFocus) onInteraction() }
        }
        row.addView(posText)
        row.addView(
            seekBar,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = context.dp(LABEL_GAP_DP)
                marginEnd = context.dp(LABEL_GAP_DP)
            },
        )
        row.addView(durText)
        return SeekRowTuple(row, seekBar, posText, durText)
    }

    private fun timeText(context: Context, style: SliderStyle): TextView = TextView(context).apply {
        text = "0:00"
        setTextColor(style.primaryTextColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, LABEL_TEXT_SP)
        includeFontPadding = false
    }

    private fun addDivider(context: Context, parent: LinearLayout) {
        val divider = View(context).apply { setBackgroundColor(DIVIDER_COLOR) }
        val params = LinearLayout.LayoutParams(context.dp(DIVIDER_WIDTH_DP), context.dp(DIVIDER_HEIGHT_DP)).apply {
            marginStart = context.dp(DIVIDER_MARGIN_H_DP)
            marginEnd = context.dp(DIVIDER_MARGIN_H_DP)
        }
        parent.addView(divider, params)
    }

    private fun addButton(
        parent: LinearLayout,
        style: SliderStyle,
        onInteraction: () -> Unit,
        spec: ButtonBuildSpec,
    ): Pair<LinearLayout, ImageView> {
        val context = parent.context
        val btn = basePillButton(context, style, spec, onInteraction)
        val iconTint = if (spec.isPrimary) style.onAccentColor else style.primaryTextColor
        val icon = iconView(context, spec.iconRes, iconTint)
        btn.addView(icon)
        val sizePx = context.dp(BUTTON_SIZE_DP)
        parent.addView(btn, pillParams(context, sizePx, sizePx))
        return btn to icon
    }

    private fun addLabeledButton(
        parent: LinearLayout,
        style: SliderStyle,
        onInteraction: () -> Unit,
        spec: ButtonBuildSpec,
    ): Pair<LinearLayout, TextView> {
        val context = parent.context
        val btn = basePillButton(context, style, spec, onInteraction)
        val padH = context.dp(BUTTON_PAD_H_DP)
        btn.setPadding(padH, 0, padH, 0)
        val icon = iconView(context, spec.iconRes, style.primaryTextColor)
        val tv = TextView(context).apply {
            text = spec.label.orEmpty()
            setTextColor(style.primaryTextColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, LABEL_TEXT_SP)
            includeFontPadding = false
            maxLines = 1
        }
        btn.addView(icon)
        btn.addView(
            tv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { marginStart = context.dp(LABEL_GAP_DP) },
        )
        parent.addView(btn, pillParams(context, LinearLayout.LayoutParams.WRAP_CONTENT, context.dp(BUTTON_SIZE_DP)))
        return btn to tv
    }

    private fun basePillButton(
        context: Context,
        style: SliderStyle,
        spec: ButtonBuildSpec,
        onInteraction: () -> Unit,
    ): LinearLayout = LinearLayout(context).apply {
        id = spec.viewId
        tag = spec.tag
        contentDescription = context.getString(spec.contentDescriptionRes)
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        isFocusable = true
        isClickable = true
        background = if (spec.isPrimary) {
            accentCircleDrawable(context, style)
        } else {
            secondaryPillDrawable(context, style, highlighted = false)
        }
        setOnFocusChangeListener { view, hasFocus ->
            val scale = if (hasFocus) FOCUSED_SCALE else IDLE_SCALE
            view.scaleX = scale
            view.scaleY = scale
            if (hasFocus) onInteraction()
        }
    }

    private fun iconView(context: Context, @DrawableRes iconRes: Int, tint: Int): ImageView =
        ImageView(context).apply {
            val sizePx = context.dp(ICON_SIZE_DP)
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            setImageResource(iconRes)
            imageTintList = ColorStateList.valueOf(tint)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }

    private fun pillParams(context: Context, width: Int, height: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(width, height).apply { marginEnd = context.dp(BAR_ITEM_GAP_DP) }

    private fun glassBackground(context: Context, style: SliderStyle): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = context.dpF(FULL_PILL_RADIUS_DP)
            setColor(ColorUtils.setAlphaComponent(style.surfaceColor, GLASS_ALPHA))
            setStroke(context.dp(BAR_BORDER_DP), style.borderColor)
        }

    private fun accentCircleDrawable(context: Context, style: SliderStyle): StateListDrawable {
        val focused = GradientDrawable().apply {
            cornerRadius = context.dpF(FULL_PILL_RADIUS_DP)
            setColor(style.accentColor)
            setStroke(context.dp(FOCUS_STROKE_DP), style.primaryTextColor)
        }
        val idle = GradientDrawable().apply {
            cornerRadius = context.dpF(FULL_PILL_RADIUS_DP)
            setColor(style.accentColor)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(), idle)
        }
    }

    private fun secondaryPillDrawable(
        context: Context,
        style: SliderStyle,
        highlighted: Boolean,
    ): StateListDrawable {
        val focused = GradientDrawable().apply {
            cornerRadius = context.dpF(FULL_PILL_RADIUS_DP)
            setColor(ColorUtils.setAlphaComponent(style.primaryTextColor, FOCUSED_FILL_ALPHA))
            setStroke(context.dp(FOCUS_STROKE_DP), style.accentColor)
        }
        val idle = GradientDrawable().apply {
            cornerRadius = context.dpF(FULL_PILL_RADIUS_DP)
            val fill = if (highlighted) {
                ColorUtils.setAlphaComponent(style.primaryTextColor, ACTIVE_FILL_ALPHA)
            } else {
                Color.TRANSPARENT
            }
            setColor(fill)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(), idle)
        }
    }

    private data class SeekRowTuple(
        val row: LinearLayout,
        val seekBar: SeekBar,
        val positionText: TextView,
        val durationText: TextView,
    )

    private data class PrimaryButtonsTuple(
        val prev: LinearLayout,
        val playPause: LinearLayout,
        val playIcon: ImageView,
        val next: LinearLayout,
        val mute: LinearLayout,
        val muteIcon: ImageView,
        val external: LinearLayout,
    )

    private data class SecondaryButtonsTuple(
        val interval: LinearLayout,
        val intervalLabel: TextView,
        val shuffle: LinearLayout,
        val details: LinearLayout,
        val favorite: LinearLayout,
        val favoriteIcon: ImageView,
        val overlay: LinearLayout,
    )
}

private fun Context.dp(dp: Int): Int = (dp * resources.displayMetrics.density).roundToInt()

private fun Context.dpF(dp: Float): Float = dp * resources.displayMetrics.density
